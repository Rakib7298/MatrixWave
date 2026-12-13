/**
 * Matrix Wave Player — Privacy-First AI Subtitle Transcription & Translation Engine (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.video.subtitle

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import androidx.datastore.preferences.core.edit
import com.beatwave.music.api.DeepLService
import com.beatwave.music.api.MistralService
import com.beatwave.music.api.OpenRouterService
import com.beatwave.music.constants.AiProviderKey
import com.beatwave.music.constants.DeeplApiKey
import com.beatwave.music.constants.DeeplFormalityKey
import com.beatwave.music.constants.LanguageCodeToName
import com.beatwave.music.constants.OpenRouterApiKey
import com.beatwave.music.constants.OpenRouterBaseUrlKey
import com.beatwave.music.constants.OpenRouterModelKey
import com.beatwave.music.constants.SubtitleAiSttApiKey
import com.beatwave.music.constants.SubtitleAiSttBaseUrlKey
import com.beatwave.music.constants.SubtitleAiSttModelKey
import com.beatwave.music.constants.SubtitleAiSttProviderKey
import com.beatwave.music.constants.SubtitleAiTotalRequestsKey
import com.beatwave.music.constants.SubtitleAiTotalTokensKey
import com.beatwave.music.constants.TranslateLanguageKey
import com.beatwave.music.di.MediaSystemV2EntryPoint
import com.beatwave.music.ui.screens.video.MatrixSubtitleParser
import com.beatwave.music.utils.dataStore
import com.beatwave.music.video.data.SubtitleSourceTypes
import com.beatwave.music.video.data.SubtitleTranslationEntity
import com.beatwave.music.video.vault.VaultMediaLocker
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import timber.log.Timber
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class SubtitleSttProvider(
    val key: String,
    val label: String,
    val defaultUrl: String,
    val defaultModel: String,
) {
    OPENAI_WHISPER(
        key = "OPENAI_WHISPER",
        label = "OpenAI Whisper",
        defaultUrl = "https://api.openai.com/v1/audio/transcriptions",
        defaultModel = "whisper-1",
    ),
    GROQ_WHISPER(
        key = "GROQ_WHISPER",
        label = "Groq Whisper Turbo",
        defaultUrl = "https://api.groq.com/openai/v1/audio/transcriptions",
        defaultModel = "whisper-large-v3-turbo",
    ),
    LOCAL_WHISPER(
        key = "LOCAL_WHISPER",
        label = "Local Whisper Server",
        defaultUrl = "http://127.0.0.1:8080/inference",
        defaultModel = "base",
    ),
    CUSTOM(
        key = "CUSTOM",
        label = "Custom Whisper Endpoint",
        defaultUrl = "",
        defaultModel = "whisper-1",
    );

    companion object {
        fun fromKey(raw: String?): SubtitleSttProvider =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: OPENAI_WHISPER
    }
}

object SubtitleAiEngine {

    private const val MAX_STT_AUDIO_BYTES = 24 * 1024 * 1024L // 24 MB Whisper cap

    private val sttClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    private fun v2Dao(context: Context) = runCatching {
        EntryPointAccessors.fromApplication(context.applicationContext, MediaSystemV2EntryPoint::class.java)
            .mediaSystemV2Dao()
    }.getOrNull()

    /**
     * Extracts audio track from a local video, music file, or unlocked Vault item
     * into a compact 16 kHz mono 16-bit PCM WAV file suitable for speech-to-text transcription.
     */
    suspend fun extractAudioToWav(
        context: Context,
        uriString: String,
        maxDurationMs: Long = 12 * 60_000L,
        onProgress: (String) -> Unit = {},
    ): File? = withContext(Dispatchers.IO) {
        val outFile = File(context.cacheDir, "ai_sub_${System.currentTimeMillis()}.wav")
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        var vaultMds: android.media.MediaDataSource? = null

        try {
            onProgress("Extracting audio track…")
            if (VaultMediaLocker.isVaultUri(uriString)) {
                vaultMds = VaultMediaLocker.createAndroidMediaDataSource(context, uriString)
                    ?: return@withContext null
                extractor.setDataSource(vaultMds)
            } else {
                extractor.setDataSource(context, Uri.parse(uriString), null)
            }

            var audioTrackIdx = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIdx = i
                    audioFormat = fmt
                    break
                }
            }
            if (audioTrackIdx < 0 || audioFormat == null) return@withContext null

            extractor.selectTrack(audioTrackIdx)
            val mime = audioFormat.getString(MediaFormat.KEY_MIME) ?: return@withContext null
            val sampleRate = audioFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
            val channels = audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 2)

            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(audioFormat, null, null, 0)
                start()
            }

            RandomAccessFile(outFile, "rw").use { raf ->
                raf.write(ByteArray(44)) // WAV header placeholder
                val info = MediaCodec.BufferInfo()
                var eosInput = false
                var eosOutput = false
                var writtenPcmBytes = 0L
                val maxTimeUs = maxDurationMs * 1000L

                while (!eosOutput) {
                    currentCoroutineContext().ensureActive()
                    if (!eosInput) {
                        val inIdx = codec.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)!!
                            val size = extractor.readSampleData(inBuf, 0)
                            val pts = extractor.sampleTime
                            if (size < 0 || pts > maxTimeUs || writtenPcmBytes >= MAX_STT_AUDIO_BYTES) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                eosInput = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, size, pts, 0)
                                extractor.advance()
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(info, 10_000L)
                    if (outIdx >= 0) {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            val chunk = ByteArray(info.size)
                            outBuf.position(info.offset)
                            outBuf.get(chunk)
                            // Downmix stereo -> mono to fit maximum speech duration within API limit
                            val monoChunk = if (channels == 2) downmixStereo16Bit(chunk) else chunk
                            raf.write(monoChunk)
                            writtenPcmBytes += monoChunk.size
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            eosOutput = true
                        }
                    }
                }

                // Write standard PCM WAV header
                raf.seek(0L)
                raf.write(buildWavHeader(writtenPcmBytes, sampleRate, 1))
            }

            if (outFile.length() <= 44L) {
                outFile.delete()
                null
            } else {
                outFile
            }
        } catch (ce: CancellationException) {
            outFile.delete()
            throw ce
        } catch (e: Exception) {
            Timber.w(e, "Audio extraction for AI subtitle failed")
            outFile.delete()
            null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
            runCatching { vaultMds?.close() }
        }
    }

    private fun downmixStereo16Bit(stereo: ByteArray): ByteArray {
        val samples = stereo.size / 4
        val mono = ByteArray(samples * 2)
        val inBuf = ByteBuffer.wrap(stereo).order(ByteOrder.LITTLE_ENDIAN)
        val outBuf = ByteBuffer.wrap(mono).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until samples) {
            val left = inBuf.short.toInt()
            val right = inBuf.short.toInt()
            outBuf.putShort(((left + right) / 2).toShort())
        }
        return mono
    }

    private fun buildWavHeader(pcmBytes: Long, sampleRate: Int, channels: Int): ByteArray {
        val byteRate = sampleRate * channels * 2L
        val totalDataLen = pcmBytes + 36L
        return ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen.toInt())
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1.toShort())
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate.toInt())
            putShort((channels * 2).toShort())
            putShort(16.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmBytes.toInt())
        }.array()
    }

    /**
     * Runs Speech-to-Text on [uriString] (only after explicit user consent), generates timestamped SRT,
     * optionally translates into [targetLanguage] if requested, and saves locally.
     */
    suspend fun generateAiSubtitles(
        context: Context,
        mediaKey: String,
        uriString: String,
        title: String,
        sourceLangHint: String? = null,
        translateToLanguage: String? = null,
        onProgress: (String) -> Unit = {},
    ): Result<LoadedSubtitleBundle> = withContext(Dispatchers.IO) {
        var wavFile: File? = null
        try {
            val prefs = context.dataStore.data.first()
            val sttProvider = SubtitleSttProvider.fromKey(prefs[SubtitleAiSttProviderKey])
            val baseUrl = prefs[SubtitleAiSttBaseUrlKey]?.takeIf { it.isNotBlank() } ?: sttProvider.defaultUrl
            val apiKey = prefs[SubtitleAiSttApiKey]?.takeIf { it.isNotBlank() }
                ?: prefs[OpenRouterApiKey]?.takeIf { it.isNotBlank() }
                ?: ""
            val model = prefs[SubtitleAiSttModelKey]?.takeIf { it.isNotBlank() } ?: sttProvider.defaultModel

            if (baseUrl.isBlank()) {
                error("Speech-to-Text endpoint URL is not configured in Video / AI Settings.")
            }
            if (sttProvider != SubtitleSttProvider.LOCAL_WHISPER && apiKey.isBlank()) {
                error("Configure a Whisper / Groq API key in Video / AI Settings (or switch to Local Whisper Server).")
            }

            wavFile = extractAudioToWav(context, uriString, onProgress = onProgress)
                ?: error("Could not extract audio stream for speech transcription.")

            currentCoroutineContext().ensureActive()
            onProgress("Transcribing speech with ${sttProvider.label}…")

            val formBuilder = MultipartBody.Builder().setType(MultipartBody.FORM)
                .addFormDataPart(
                    "file",
                    "audio.wav",
                    wavFile.asRequestBody("audio/wav".toMediaType()),
                )
                .addFormDataPart("model", model)
                .addFormDataPart("response_format", "srt")
            if (!sourceLangHint.isNullOrBlank() && sourceLangHint != "auto") {
                formBuilder.addFormDataPart("language", sourceLangHint.lowercase(Locale.US))
            }

            val reqBuilder = Request.Builder()
                .url(baseUrl)
                .post(formBuilder.build())
            if (apiKey.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer $apiKey")
            }

            val rawSrt = sttClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val errBody = resp.body?.string()?.take(200).orEmpty()
                    error("${sttProvider.label} HTTP ${resp.code}: $errBody")
                }
                resp.body?.string().orEmpty()
            }

            val transcribedCues = MatrixSubtitleParser.parse(rawSrt, "ai.srt")
            if (transcribedCues.isEmpty()) {
                error("No speech segments detected in this audio.")
            }

            recordAiUsage(context, requests = 1, tokens = (transcribedCues.sumOf { it.text.length } / 3L).coerceAtLeast(50L))

            val savedOrig = SubtitleDiscoveryManager.saveSubtitleLocally(
                context = context,
                mediaKey = mediaKey,
                title = "$title (AI)",
                languageCode = sourceLangHint ?: "auto",
                languageLabel = "AI Transcribed",
                cues = transcribedCues,
                sourceType = SubtitleSourceTypes.AI_GENERATED,
                providerName = sttProvider.label,
            )

            if (!translateToLanguage.isNullOrBlank() && !translateToLanguage.equals(sourceLangHint, ignoreCase = true)) {
                onProgress("Translating subtitles to ${LanguageCodeToName[translateToLanguage] ?: translateToLanguage}…")
                val translated = translateCues(
                    context = context,
                    mediaKey = mediaKey,
                    cues = transcribedCues,
                    targetLanguageCode = translateToLanguage,
                ).getOrNull()
                if (!translated.isNullOrEmpty()) {
                    val langName = LanguageCodeToName[translateToLanguage] ?: translateToLanguage.uppercase(Locale.US)
                    val savedTr = SubtitleDiscoveryManager.saveSubtitleLocally(
                        context = context,
                        mediaKey = mediaKey,
                        title = "$title ($langName AI)",
                        languageCode = translateToLanguage,
                        languageLabel = langName,
                        cues = translated,
                        sourceType = SubtitleSourceTypes.AI_GENERATED,
                        providerName = sttProvider.label,
                        isTranslated = true,
                    )
                    return@withContext Result.success(
                        LoadedSubtitleBundle(
                            title = "AI ($langName)",
                            languageCode = translateToLanguage,
                            format = "SRT",
                            sourceType = SubtitleSourceTypes.AI_GENERATED,
                            cues = translated,
                            localFilePath = savedTr.localFilePath,
                            trackId = savedTr.id,
                        ),
                    )
                }
            }

            Result.success(
                LoadedSubtitleBundle(
                    title = "AI Generated Subtitles",
                    languageCode = sourceLangHint ?: "auto",
                    format = "SRT",
                    sourceType = SubtitleSourceTypes.AI_GENERATED,
                    cues = transcribedCues,
                    localFilePath = savedOrig.localFilePath,
                    trackId = savedOrig.id,
                ),
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            wavFile?.delete()
        }
    }

    /**
     * Translates subtitle [cues] into [targetLanguageCode] using the user's configured AI provider,
     * with full Room caching (`subtitle_translations`) and API token usage tracking.
     */
    suspend fun translateCues(
        context: Context,
        mediaKey: String,
        cues: List<MatrixSubtitleParser.Cue>,
        targetLanguageCode: String,
    ): Result<List<MatrixSubtitleParser.Cue>> = withContext(Dispatchers.IO) {
        runCatching {
            if (cues.isEmpty()) return@runCatching emptyList()
            val dao = v2Dao(context)
            val cached = dao?.findCachedTranslation(mediaKey, targetLanguageCode)
            if (cached != null && cached.cueCount == cues.size) {
                val parsed = MatrixSubtitleParser.parse(cached.translatedContent, "cached.srt")
                if (parsed.size == cues.size) return@runCatching parsed
            }

            val prefs = context.dataStore.data.first()
            val provider = prefs[AiProviderKey] ?: "OpenRouter"
            val apiKey = prefs[OpenRouterApiKey].orEmpty()
            val deeplKey = prefs[DeeplApiKey].orEmpty()
            val baseUrl = prefs[OpenRouterBaseUrlKey] ?: "https://openrouter.ai/api/v1/chat/completions"
            val model = prefs[OpenRouterModelKey] ?: "google/gemini-2.5-flash-lite"
            val formality = prefs[DeeplFormalityKey] ?: "default"
            val targetName = LanguageCodeToName[targetLanguageCode] ?: targetLanguageCode

            if (provider == "DeepL" && deeplKey.isBlank()) {
                error("Configure DeepL API key in AI Settings")
            } else if (provider != "DeepL" && apiKey.isBlank()) {
                error("Configure AI API key in Settings -> AI Settings")
            }

            val translatedTexts = mutableListOf<String>()
            val batchSize = 35
            val chunks = cues.chunked(batchSize)

            for (chunk in chunks) {
                currentCoroutineContext().ensureActive()
                val joined = chunk.joinToString("\n") { it.text.replace("\n", " | ") }
                val res = when (provider) {
                    "DeepL" -> DeepLService.translate(
                        text = joined,
                        targetLanguage = targetLanguageCode,
                        apiKey = deeplKey,
                        formality = formality,
                    )
                    "Mistral" -> MistralService.translate(
                        text = joined,
                        targetLanguage = targetName,
                        apiKey = apiKey,
                        model = model,
                        mode = "Literal",
                    )
                    else -> OpenRouterService.translate(
                        text = joined,
                        targetLanguage = targetName,
                        apiKey = apiKey,
                        baseUrl = baseUrl,
                        model = model,
                        mode = "Literal",
                    )
                }.getOrThrow()

                val lines = res.lines()
                for (i in chunk.indices) {
                    val trLine = lines.getOrNull(i)?.replace(" | ", "\n")?.trim()
                        ?.takeIf { it.isNotEmpty() } ?: chunk[i].text
                    translatedTexts.add(trLine)
                }
            }

            val outCues = cues.mapIndexed { idx, cue ->
                cue.copy(text = translatedTexts.getOrElse(idx) { cue.text })
            }

            val originalSrt = MatrixSubtitleParser.toSrtString(cues)
            val translatedSrt = MatrixSubtitleParser.toSrtString(outCues)
            val estTokens = ((originalSrt.length + translatedSrt.length) / 4L).coerceAtLeast(100L)

            dao?.upsertSubtitleTranslation(
                SubtitleTranslationEntity(
                    mediaKey = mediaKey,
                    sourceLanguage = "auto",
                    targetLanguage = targetLanguageCode,
                    providerName = provider,
                    modelName = model,
                    originalContent = originalSrt,
                    translatedContent = translatedSrt,
                    cueCount = outCues.size,
                    estimatedTokens = estTokens,
                ),
            )
            recordAiUsage(context, requests = chunks.size, tokens = estTokens)
            outCues
        }
    }

    private suspend fun recordAiUsage(context: Context, requests: Int, tokens: Long) {
        context.dataStore.edit { prefs ->
            prefs[SubtitleAiTotalRequestsKey] = (prefs[SubtitleAiTotalRequestsKey] ?: 0) + requests
            prefs[SubtitleAiTotalTokensKey] = (prefs[SubtitleAiTotalTokensKey] ?: 0L) + tokens
        }
    }
}
