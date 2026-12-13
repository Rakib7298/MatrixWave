/**
 * Matrix Wave Player — Subtitle Discovery, Hash Matching & Local Cache Manager (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.video.subtitle

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.runtime.Immutable
import com.beatwave.music.db.entities.LyricsEntity
import com.beatwave.music.di.LyricsHelperEntryPoint
import com.beatwave.music.di.MediaSystemV2EntryPoint
import com.beatwave.music.lyrics.LyricsUtils
import com.beatwave.music.models.MediaMetadata
import com.beatwave.music.ui.screens.video.MatrixSubtitleParser
import com.beatwave.music.video.data.SubtitleCacheEntity
import com.beatwave.music.video.data.SubtitleSourceTypes
import com.beatwave.music.video.data.SubtitleTrackEntity
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import org.json.JSONObject
import timber.log.Timber
import java.io.File
import java.io.FileInputStream
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.TimeUnit

@Immutable
data class SubtitleSearchCandidate(
    val id: String,
    val fileId: Long?,
    val title: String,
    val languageCode: String,
    val format: String,
    val providerName: String,
    val matchScore: Int,
    val matchedByHash: Boolean = false,
    val downloadUrl: String? = null,
    val rawContent: String? = null,
)

@Immutable
data class LoadedSubtitleBundle(
    val title: String,
    val languageCode: String,
    val format: String,
    val sourceType: String,
    val cues: List<MatrixSubtitleParser.Cue>,
    val localFilePath: String? = null,
    val trackId: String? = null,
)

object SubtitleDiscoveryManager {

    private const val SUBTITLE_DIR = "matrix_subtitles"
    private const val OPENSUBTITLES_BASE = "https://api.opensubtitles.com/api/v1"

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private fun v2EntryPoint(context: Context): MediaSystemV2EntryPoint? = runCatching {
        EntryPointAccessors.fromApplication(context.applicationContext, MediaSystemV2EntryPoint::class.java)
    }.getOrNull()

    fun subtitleStorageDir(context: Context): File =
        File(context.applicationContext.filesDir, SUBTITLE_DIR).apply { if (!exists()) mkdirs() }

    /**
     * Saves parsed cues locally as SRT inside app storage and registers a [SubtitleTrackEntity].
     */
    suspend fun saveSubtitleLocally(
        context: Context,
        mediaKey: String,
        title: String,
        languageCode: String,
        languageLabel: String,
        cues: List<MatrixSubtitleParser.Cue>,
        sourceType: String,
        providerName: String? = null,
        isTranslated: Boolean = false,
        delayMs: Long = 0L,
    ): SubtitleTrackEntity = withContext(Dispatchers.IO) {
        val keyHash = mediaKey.hashCode().toUInt().toString(16)
        val outFile = File(subtitleStorageDir(context), "${keyHash}_${languageCode.lowercase(Locale.US)}_${System.currentTimeMillis()}.srt")
        outFile.writeText(MatrixSubtitleParser.toSrtString(cues), Charsets.UTF_8)

        val entity = SubtitleTrackEntity(
            mediaKey = mediaKey,
            languageCode = languageCode.lowercase(Locale.US),
            languageLabel = languageLabel.ifBlank { languageCode.uppercase(Locale.US) },
            format = "SRT",
            sourceType = sourceType,
            providerName = providerName,
            localFilePath = outFile.absolutePath,
            isTranslated = isTranslated,
            delayMs = delayMs,
            isDefault = true,
        )
        v2EntryPoint(context)?.mediaSystemV2Dao()?.upsertSubtitleTrack(entity)
        entity
    }

    /**
     * Automatic local & cached subtitle lookup (never activates unrelated files).
     */
    suspend fun findLocalOrCachedSubtitle(
        context: Context,
        mediaKey: String,
        uriString: String,
        preferredLang: String = "en",
    ): LoadedSubtitleBundle? = withContext(Dispatchers.IO) {
        val dao = v2EntryPoint(context)?.mediaSystemV2Dao()
        val savedTracks = dao?.getSubtitleTracks(mediaKey).orEmpty()
        val preferredTrack = savedTracks.firstOrNull {
            it.languageCode.equals(preferredLang, ignoreCase = true) && !it.localFilePath.isNullOrBlank()
        } ?: savedTracks.firstOrNull { !it.localFilePath.isNullOrBlank() }

        if (preferredTrack != null) {
            val file = File(preferredTrack.localFilePath!!)
            if (file.exists() && file.length() > 0L) {
                val cues = runCatching {
                    val raw = MatrixSubtitleParser.decodeBytes(file.readBytes())
                    MatrixSubtitleParser.parse(raw, file.name)
                }.getOrNull()
                if (!cues.isNullOrEmpty()) {
                    return@withContext LoadedSubtitleBundle(
                        title = "${preferredTrack.languageLabel} (${preferredTrack.sourceType.lowercase()})",
                        languageCode = preferredTrack.languageCode,
                        format = preferredTrack.format,
                        sourceType = preferredTrack.sourceType,
                        cues = cues,
                        localFilePath = file.absolutePath,
                        trackId = preferredTrack.id,
                    )
                }
            }
        }

        // Check sidecar file if uriString is a local file:// path
        if (uriString.startsWith("file://")) {
            val videoFile = Uri.parse(uriString).path?.let(::File)
            val parent = videoFile?.parentFile
            val stem = videoFile?.nameWithoutExtension
            if (parent != null && parent.isDirectory && !stem.isNullOrBlank()) {
                val exts = listOf("srt", "vtt", "ass", "ssa", "ttml")
                for (ext in exts) {
                    val sidecar = File(parent, "$stem.$ext")
                    if (sidecar.exists() && sidecar.length() in 1L..MatrixSubtitleParser.MAX_SUBTITLE_BYTES) {
                        val cues = runCatching {
                            MatrixSubtitleParser.parse(MatrixSubtitleParser.decodeBytes(sidecar.readBytes()), sidecar.name)
                        }.getOrNull()
                        if (!cues.isNullOrEmpty()) {
                            return@withContext LoadedSubtitleBundle(
                                title = sidecar.name,
                                languageCode = preferredLang,
                                format = ext.uppercase(Locale.US),
                                sourceType = SubtitleSourceTypes.LOCAL_SIDECAR,
                                cues = cues,
                                localFilePath = sidecar.absolutePath,
                            )
                        }
                    }
                }
            }
        }

        // Check cached online subtitle downloads
        val caches = dao?.getSubtitleCachesForMedia(mediaKey).orEmpty()
        val cacheHit = caches.firstOrNull { it.languageCode.equals(preferredLang, ignoreCase = true) } ?: caches.firstOrNull()
        if (cacheHit != null) {
            val cues = runCatching {
                MatrixSubtitleParser.parse(cacheHit.rawContent, "cached.${cacheHit.format.lowercase(Locale.US)}")
            }.getOrNull()
            if (!cues.isNullOrEmpty()) {
                return@withContext LoadedSubtitleBundle(
                    title = cacheHit.title,
                    languageCode = cacheHit.languageCode,
                    format = cacheHit.format,
                    sourceType = SubtitleSourceTypes.PROVIDER,
                    cues = cues,
                )
            }
        }

        null
    }

    /**
     * Computes standard 64-bit OpenSubtitles movie hash (filesize + first 64KB + last 64KB).
     */
    suspend fun computeOpenSubtitlesHash(context: Context, uriString: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(uriString)
            val pfd: ParcelFileDescriptor = context.contentResolver.openFileDescriptor(uri, "r") ?: return@withContext null
            pfd.use { fd ->
                val size = fd.statSize
                if (size < 131_072L) return@withContext null
                FileInputStream(fd.fileDescriptor).use { fis ->
                    val ch = fis.channel
                    var hash = size
                    val buf = ByteBuffer.allocate(65_536).order(ByteOrder.LITTLE_ENDIAN)

                    ch.position(0L)
                    while (buf.hasRemaining()) {
                        if (ch.read(buf) <= 0) break
                    }
                    buf.flip()
                    while (buf.remaining() >= 8) {
                        hash += buf.long
                    }

                    buf.clear()
                    ch.position((size - 65_536L).coerceAtLeast(0L))
                    while (buf.hasRemaining()) {
                        if (ch.read(buf) <= 0) break
                    }
                    buf.flip()
                    while (buf.remaining() >= 8) {
                        hash += buf.long
                    }

                    String.format(Locale.US, "%016x", hash)
                }
            }
        }.getOrNull()
    }

    /**
     * Searches configured OpenSubtitles v1 provider by movie hash + clean title query + language.
     * Requires an OpenSubtitles API key configured in Video/AI settings.
     */
    suspend fun searchOnlineSubtitles(
        context: Context,
        mediaKey: String,
        uriString: String,
        title: String,
        languageCode: String,
        apiKey: String,
    ): Result<List<SubtitleSearchCandidate>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                error("Configure OpenSubtitles API key in Video / AI Settings to search online subtitles.")
            }

            val movieHash = computeOpenSubtitlesHash(context, uriString)
            val cleanQuery = title
                .replace(Regex("""\.[a-zA-Z0-9]{2,4}$"""), "")
                .replace(Regex("""[._]+"""), " ")
                .trim()

            val urlBuilder = StringBuilder("$OPENSUBTITLES_BASE/subtitles?languages=${URLEncoder.encode(languageCode.lowercase(Locale.US), "UTF-8")}")
            if (cleanQuery.isNotBlank()) {
                urlBuilder.append("&query=").append(URLEncoder.encode(cleanQuery, "UTF-8"))
            }
            if (!movieHash.isNullOrBlank()) {
                urlBuilder.append("&moviehash=").append(movieHash)
            }

            val req = Request.Builder()
                .url(urlBuilder.toString())
                .header("Api-Key", cleanKey)
                .header("User-Agent", "MatrixWavePlayer v2.0")
                .header("Accept", "application/json")
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("OpenSubtitles returned HTTP ${resp.code}")
                }
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                val data = json.optJSONArray("data") ?: return@use emptyList()
                val candidates = mutableListOf<SubtitleSearchCandidate>()
                for (i in 0 until data.length()) {
                    val item = data.optJSONObject(i) ?: continue
                    val attrs = item.optJSONObject("attributes") ?: continue
                    val files = attrs.optJSONArray("files")
                    val firstFile = files?.optJSONObject(0)
                    val fileId = firstFile?.optLong("file_id", -1L)?.takeIf { it > 0L } ?: continue
                    val fileName = firstFile.optString("file_name").ifBlank { attrs.optString("release", title) }
                    val hashMatch = attrs.optBoolean("moviehash_match", false)
                    val lang = attrs.optString("language", languageCode)
                    val dlCount = attrs.optInt("download_count", 0)
                    val score = (if (hashMatch) 1000 else 0) + minOf(dlCount, 500)
                    val ext = fileName.substringAfterLast('.', "srt").uppercase(Locale.US)

                    candidates.add(
                        SubtitleSearchCandidate(
                            id = item.optString("id", fileId.toString()),
                            fileId = fileId,
                            title = fileName,
                            languageCode = lang,
                            format = ext,
                            providerName = "OpenSubtitles",
                            matchScore = score,
                            matchedByHash = hashMatch,
                        ),
                    )
                }
                candidates.sortedByDescending { it.matchScore }
            }
        }
    }

    suspend fun downloadAndActivateCandidate(
        context: Context,
        mediaKey: String,
        candidate: SubtitleSearchCandidate,
        apiKey: String,
    ): Result<LoadedSubtitleBundle> = withContext(Dispatchers.IO) {
        runCatching {
            val fileId = candidate.fileId ?: error("Missing subtitle file_id")
            val cleanKey = apiKey.trim()
            val payload = JSONObject().put("file_id", fileId).toString()
            val dlReq = Request.Builder()
                .url("$OPENSUBTITLES_BASE/download")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .header("Api-Key", cleanKey)
                .header("User-Agent", "MatrixWavePlayer v2.0")
                .header("Accept", "application/json")
                .build()

            val link = httpClient.newCall(dlReq).execute().use { resp ->
                if (!resp.isSuccessful) error("Subtitle download token HTTP ${resp.code}")
                val obj = JSONObject(resp.body?.string().orEmpty())
                obj.optString("link").takeIf { it.startsWith("http") } ?: error("No download link returned")
            }

            val rawSub = httpClient.newCall(Request.Builder().url(link).build()).execute().use { resp ->
                if (!resp.isSuccessful) error("Subtitle fetch HTTP ${resp.code}")
                val bytes = resp.body?.bytes() ?: error("Empty subtitle file")
                MatrixSubtitleParser.decodeBytes(bytes)
            }

            val cues = MatrixSubtitleParser.parse(rawSub, candidate.title)
            if (cues.isEmpty()) error("Downloaded subtitle contains no valid cues")

            val dao = v2EntryPoint(context)?.mediaSystemV2Dao()
            dao?.upsertSubtitleCache(
                SubtitleCacheEntity(
                    cacheKey = "${mediaKey}_${candidate.providerName}_${candidate.id}",
                    mediaKey = mediaKey,
                    providerName = candidate.providerName,
                    languageCode = candidate.languageCode,
                    title = candidate.title,
                    format = candidate.format,
                    rawContent = rawSub,
                ),
            )

            val savedTrack = saveSubtitleLocally(
                context = context,
                mediaKey = mediaKey,
                title = candidate.title,
                languageCode = candidate.languageCode,
                languageLabel = candidate.languageCode.uppercase(Locale.US),
                cues = cues,
                sourceType = SubtitleSourceTypes.PROVIDER,
                providerName = candidate.providerName,
            )

            LoadedSubtitleBundle(
                title = candidate.title,
                languageCode = candidate.languageCode,
                format = candidate.format,
                sourceType = SubtitleSourceTypes.PROVIDER,
                cues = cues,
                localFilePath = savedTrack.localFilePath,
                trackId = savedTrack.id,
            )
        }
    }

    /**
     * Discovers synchronized lyrics for Music tracks using Matrix Wave's 9-provider [LyricsHelper]
     * and converts LRC entries into timestamped [MatrixSubtitleParser.Cue]s.
     */
    suspend fun discoverMusicLyricsAsCues(
        context: Context,
        songId: String,
        title: String,
        artist: String,
        durationSec: Int,
        album: String? = null,
    ): List<MatrixSubtitleParser.Cue> = withContext(Dispatchers.IO) {
        val ep = runCatching {
            EntryPointAccessors.fromApplication(context.applicationContext, LyricsHelperEntryPoint::class.java)
        }.getOrNull() ?: return@withContext emptyList()

        val meta = MediaMetadata(
            id = songId,
            title = title,
            artists = listOf(MediaMetadata.Artist(id = null, name = artist)),
            duration = durationSec,
            album = album?.takeIf { it.isNotBlank() }?.let { MediaMetadata.Album(id = "", title = it) },
        )
        val rawLyrics = runCatching {
            ep.lyricsHelper().getLyrics(meta).lyrics
        }.getOrNull() ?: return@withContext emptyList()

        if (rawLyrics == LyricsEntity.LYRICS_NOT_FOUND || rawLyrics.isBlank()) {
            return@withContext emptyList()
        }

        val entries = LyricsUtils.parseLyrics(rawLyrics)
        if (entries.isEmpty()) return@withContext emptyList()

        entries.mapIndexedNotNull { idx, entry ->
            val text = entry.text.trim()
            if (text.isEmpty()) return@mapIndexedNotNull null
            val start = entry.time.coerceAtLeast(0L)
            val nextStart = entries.getOrNull(idx + 1)?.time ?: (start + 4500L)
            val end = maxOf(start + 800L, nextStart)
            MatrixSubtitleParser.Cue(startMs = start, endMs = end, text = text)
        }
    }
}
