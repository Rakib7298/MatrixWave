/**
 * BeatWave / Matrix Wave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.utils

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.getSystemService
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.ContentMetadata
import com.beatwave.music.constants.AudioQuality
import de.sciss.jump3r.mp3.BitStream
import de.sciss.jump3r.mp3.GainAnalysis
import de.sciss.jump3r.mp3.GetAudio
import de.sciss.jump3r.mp3.ID3Tag
import de.sciss.jump3r.mp3.Lame
import de.sciss.jump3r.mp3.MPEGMode
import de.sciss.jump3r.mp3.Parse
import de.sciss.jump3r.mp3.Presets
import de.sciss.jump3r.mp3.Quantize
import de.sciss.jump3r.mp3.QuantizePVT
import de.sciss.jump3r.mp3.Reservoir
import de.sciss.jump3r.mp3.Takehiro
import de.sciss.jump3r.mp3.VBRTag
import de.sciss.jump3r.mp3.VbrMode
import de.sciss.jump3r.mp3.Version
import de.sciss.jump3r.mpg.Common
import de.sciss.jump3r.mpg.Interface
import de.sciss.jump3r.mpg.MPGLib
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

enum class ExportAudioFormat(
    val extension: String,
    val mimeType: String,
    val displayName: String,
    val supportsBitrate: Boolean,
) {
    MP3(
        extension = "mp3",
        mimeType = "audio/mpeg",
        displayName = "MP3",
        supportsBitrate = true,
    ),
    M4A(
        extension = "m4a",
        mimeType = "audio/mp4",
        displayName = "M4A",
        supportsBitrate = true,
    ),
    WAV(
        extension = "wav",
        mimeType = "audio/wav",
        displayName = "WAV",
        supportsBitrate = false,
    ),
    ;

    companion object {
        fun fromStored(value: String?): ExportAudioFormat =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: MP3
    }
}

/**
 * Downloads/exports any online or cached song to local storage in the user's chosen
 * format (MP3 via pure-Java LAME, M4A/AAC, or Lossless WAV) and bitrate (128/192/256/320 kbps).
 *
 * Defaults to local storage `Music/Matrix Wave`, while allowing any custom SAF folder URI.
 */
@UnstableApi
object SongExporter {

    const val DEFAULT_SUBFOLDER = "Matrix Wave"
    const val DEFAULT_DISPLAY_PATH = "Music / Matrix Wave"

    /** Kept for compatibility with existing references. */
    const val EXTENSION = "mp3"
    const val MIME_TYPE = "audio/mp4a-latm"

    val SUPPORTED_BITRATES_KBPS = listOf(128, 192, 256, 320)

    private const val TIMEOUT_US = 10_000L

    data class ExportProgress(
        val fraction: Float,
        val stage: String,
        val bytesProcessed: Long = 0L,
        val totalBytes: Long = 0L,
        val speedBytesPerSec: Long = 0L,
        val formatDetail: String = "MP3 · 320 kbps",
    )

    sealed interface Result {
        data class Success(
            val savedLocationLabel: String = DEFAULT_DISPLAY_PATH,
            val savedUri: String? = null,
            val fileSizeBytes: Long = 0L,
            val sha256Checksum: String? = null,
        ) : Result
        data class Failure(val message: String) : Result
    }

    fun formatLabel(format: ExportAudioFormat, bitrateKbps: Int): String =
        if (format.supportsBitrate) "${format.displayName} · ${bitrateKbps} kbps"
        else "${format.displayName} · Lossless PCM"

    /**
     * Exports [songId] in [format] at [bitrateKbps] either into:
     * - [explicitDestinationUri] (legacy single-file SAF URI), OR
     * - [customTreeUri] (user-picked folder via OpenDocumentTree), OR
     * - Default local storage folder `Music/Matrix Wave`.
     */
    suspend fun export(
        context: Context,
        songId: String,
        title: String = "",
        artist: String = "",
        format: ExportAudioFormat = ExportAudioFormat.MP3,
        bitrateKbps: Int = 320,
        customTreeUri: Uri? = null,
        customFolderLabel: String? = null,
        explicitDestinationUri: Uri? = null,
        playerCache: Cache,
        downloadCache: Cache,
        onProgress: (Float, String) -> Unit = { _, _ -> },
        onTelemetry: (ExportProgress) -> Unit = {},
    ): Result = withContext(Dispatchers.IO) {
        val safeBitrate = bitrateKbps.coerceIn(96, 320)
        val badgeFormat = formatLabel(format, safeBitrate)
        val workDir = File(context.cacheDir, "export").apply { mkdirs() }
        val safeIdHash = songId.hashCode().toUInt().toString(16)
        val sourceFile = File(workDir, "src_${safeIdHash}.part")
        val convertedFile = File(workDir, "out_${safeIdHash}_${System.currentTimeMillis()}.${format.extension}")
        var keepPartForResume = false

        fun emit(
            fraction: Float,
            stage: String,
            bytesProcessed: Long = 0L,
            totalBytes: Long = 0L,
            speedBytesPerSec: Long = 0L,
            formatDetail: String = badgeFormat,
        ) {
            val clamped = fraction.coerceIn(0f, 1f)
            onProgress(clamped, stage)
            onTelemetry(
                ExportProgress(
                    fraction = clamped,
                    stage = stage,
                    bytesProcessed = bytesProcessed,
                    totalBytes = totalBytes,
                    speedBytesPerSec = speedBytesPerSec,
                    formatDetail = formatDetail,
                ),
            )
        }

        try {
            currentCoroutineContext().ensureActive()
            emit(0.03f, "Locating audio stream…")

            val lowerId = songId.lowercase()
            if (lowerId.contains(".wvm") || lowerId.contains("widevine") || lowerId.contains("playready")) {
                return@withContext Result.Failure("DRM-protected stream cannot be downloaded")
            }

            val isLocalUri = songId.startsWith("content://") || songId.startsWith("file://")
            val gotFromLocal = if (isLocalUri) {
                readFromLocalUri(context, songId, sourceFile) { written, total, speed ->
                    val frac = if (total > 0L) (written.toFloat() / total).coerceIn(0f, 1f) else 0.5f
                    emit(
                        fraction = 0.04f + frac * 0.42f,
                        stage = "Reading local track…",
                        bytesProcessed = written,
                        totalBytes = total,
                        speedBytesPerSec = speed,
                    )
                }
            } else false

            val gotFromCache = !gotFromLocal && readFromCache(songId, playerCache, downloadCache, sourceFile) { written, total, speed ->
                val frac = if (total > 0L) (written.toFloat() / total).coerceIn(0f, 1f) else 0.5f
                emit(
                    fraction = 0.04f + frac * 0.42f,
                    stage = "Reading offline cache…",
                    bytesProcessed = written,
                    totalBytes = total,
                    speedBytesPerSec = speed,
                )
            }
            val gotBytes = gotFromLocal || gotFromCache ||
                downloadSource(context, songId, sourceFile) { written, total, speed ->
                    val frac = if (total > 0L) (written.toFloat() / total).coerceIn(0f, 1f) else 0.35f
                    emit(
                        fraction = 0.04f + frac * 0.48f,
                        stage = "Downloading audio…",
                        bytesProcessed = written,
                        totalBytes = total,
                        speedBytesPerSec = speed,
                    )
                }

            currentCoroutineContext().ensureActive()
            if (!gotBytes || sourceFile.length() == 0L) {
                return@withContext Result.Failure("Could not read the audio for this song")
            }

            val srcBytes = sourceFile.length()
            val converted = when (format) {
                ExportAudioFormat.MP3 -> {
                    emit(0.54f, "Encoding MP3 ${safeBitrate} kbps…", bytesProcessed = 0L, totalBytes = srcBytes)
                    transcodeToMp3(
                        source = sourceFile,
                        destination = convertedFile,
                        bitrateKbps = safeBitrate,
                        title = title,
                        artist = artist,
                    ) { frac ->
                        emit(
                            fraction = 0.54f + frac.coerceIn(0f, 1f) * 0.36f,
                            stage = "Encoding MP3 ${safeBitrate} kbps…",
                            bytesProcessed = (srcBytes * frac.coerceIn(0f, 1f)).toLong(),
                            totalBytes = srcBytes,
                            formatDetail = "MP3 · $safeBitrate kbps",
                        )
                    }
                }

                ExportAudioFormat.M4A -> {
                    emit(0.54f, "Preparing M4A (${safeBitrate} kbps)…", bytesProcessed = 0L, totalBytes = srcBytes)
                    writeM4a(sourceFile, convertedFile, safeBitrate * 1000) { frac, detail ->
                        emit(
                            fraction = 0.54f + frac.coerceIn(0f, 1f) * 0.36f,
                            stage = detail,
                            bytesProcessed = (srcBytes * frac.coerceIn(0f, 1f)).toLong(),
                            totalBytes = srcBytes,
                            formatDetail = if (detail.contains("Lossless", ignoreCase = true)) {
                                "M4A · Lossless Remux"
                            } else {
                                "M4A · $safeBitrate kbps"
                            },
                        )
                    }
                }

                ExportAudioFormat.WAV -> {
                    emit(0.54f, "Decoding Lossless WAV…", bytesProcessed = 0L, totalBytes = srcBytes)
                    transcodeToWav(sourceFile, convertedFile) { frac ->
                        emit(
                            fraction = 0.54f + frac.coerceIn(0f, 1f) * 0.36f,
                            stage = "Writing Lossless WAV…",
                            bytesProcessed = (srcBytes * frac.coerceIn(0f, 1f)).toLong(),
                            totalBytes = srcBytes,
                            formatDetail = "WAV · Lossless PCM",
                        )
                    }
                }
            }

            currentCoroutineContext().ensureActive()
            if (!converted || convertedFile.length() == 0L) {
                return@withContext Result.Failure("Could not convert track to ${format.displayName}")
            }

            val outBytes = convertedFile.length()
            val fileName = suggestedFileName(title = title.ifBlank { songId }, artist = artist, format = format)
            val targetDisplayPath = when {
                explicitDestinationUri != null -> "Selected location"
                customTreeUri != null -> customFolderLabel?.takeIf { it.isNotBlank() } ?: readableTreeLabel(customTreeUri)
                else -> DEFAULT_DISPLAY_PATH
            }

            emit(0.92f, "Verifying & saving to $targetDisplayPath…", bytesProcessed = outBytes, totalBytes = outBytes)
            val sha256 = computeSha256(convertedFile)

            val savedResult = saveOutputFile(
                context = context,
                convertedFile = convertedFile,
                fileName = fileName,
                format = format,
                explicitDestinationUri = explicitDestinationUri,
                customTreeUri = customTreeUri,
                customFolderLabel = customFolderLabel,
            ) ?: return@withContext Result.Failure("Could not write file to $targetDisplayPath")

            emit(1f, "Downloaded to ${savedResult.first}", bytesProcessed = outBytes, totalBytes = outBytes)
            Result.Success(
                savedLocationLabel = savedResult.first,
                savedUri = savedResult.second,
                fileSizeBytes = outBytes,
                sha256Checksum = sha256,
            )
        } catch (ce: CancellationException) {
            keepPartForResume = true
            throw ce
        } catch (e: Exception) {
            Timber.e(e, "Download failed for %s", songId)
            Result.Failure(e.message ?: "Download failed")
        } finally {
            if (!keepPartForResume) {
                sourceFile.delete()
            }
            convertedFile.delete()
        }
    }

    private fun saveOutputFile(
        context: Context,
        convertedFile: File,
        fileName: String,
        format: ExportAudioFormat,
        explicitDestinationUri: Uri?,
        customTreeUri: Uri?,
        customFolderLabel: String?,
    ): Pair<String, String?>? {
        if (explicitDestinationUri != null) {
            context.contentResolver.openFileDescriptor(explicitDestinationUri, "w")?.use { pfd ->
                writeTruncated(pfd, convertedFile)
                return "Selected location" to explicitDestinationUri.toString()
            }
            return null
        }

        // User-selected custom SAF folder
        if (customTreeUri != null) {
            var createdUriStr: String? = null
            val savedCustom = runCatching {
                val treeDocId = DocumentsContract.getTreeDocumentId(customTreeUri)
                val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(customTreeUri, treeDocId)
                val docUri = DocumentsContract.createDocument(
                    context.contentResolver,
                    parentDocUri,
                    format.mimeType,
                    fileName,
                ) ?: return@runCatching false

                context.contentResolver.openFileDescriptor(docUri, "w")?.use { pfd ->
                    writeTruncated(pfd, convertedFile)
                    createdUriStr = docUri.toString()
                    true
                } ?: false
            }.onFailure {
                Timber.w(it, "Custom SAF folder write failed, falling back to Music/Matrix Wave")
            }.getOrDefault(false)

            if (savedCustom) {
                val label = customFolderLabel?.takeIf { it.isNotBlank() } ?: readableTreeLabel(customTreeUri)
                return label to createdUriStr
            }
        }

        // Default local storage path: Music/Matrix Wave
        return saveToDefaultMusicMatrixWave(context, convertedFile, fileName, format)
    }

    private fun saveToDefaultMusicMatrixWave(
        context: Context,
        convertedFile: File,
        fileName: String,
        format: ExportAudioFormat,
    ): Pair<String, String?>? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val relativePath = "${Environment.DIRECTORY_MUSIC}/$DEFAULT_SUBFOLDER"
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Audio.Media.MIME_TYPE, format.mimeType)
                put(MediaStore.Audio.Media.RELATIVE_PATH, relativePath)
                put(MediaStore.Audio.Media.IS_MUSIC, 1)
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val itemUri = resolver.insert(collection, values) ?: return null
            return try {
                resolver.openOutputStream(itemUri)?.use { out ->
                    convertedFile.inputStream().use { it.copyTo(out) }
                } ?: throw IllegalStateException("Could not open MediaStore output stream")

                val doneValues = ContentValues().apply {
                    put(MediaStore.Audio.Media.IS_PENDING, 0)
                }
                resolver.update(itemUri, doneValues, null, null)
                DEFAULT_DISPLAY_PATH to itemUri.toString()
            } catch (e: Exception) {
                runCatching { resolver.delete(itemUri, null, null) }
                Timber.e(e, "MediaStore save failed for %s", fileName)
                null
            }
        } else {
            val musicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
            val targetDir = File(musicDir, DEFAULT_SUBFOLDER).apply { mkdirs() }
            val outFile = uniqueFile(targetDir, fileName)
            return runCatching {
                convertedFile.inputStream().use { input ->
                    FileOutputStream(outFile).use { out -> input.copyTo(out) }
                }
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(outFile.absolutePath),
                    arrayOf(format.mimeType),
                    null,
                )
                DEFAULT_DISPLAY_PATH to Uri.fromFile(outFile).toString()
            }.onFailure {
                Timber.e(it, "Legacy file save failed for %s", fileName)
            }.getOrNull()
        }
    }

    private fun uniqueFile(dir: File, fileName: String): File {
        var candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val stem = fileName.substringBeforeLast('.')
        val ext = fileName.substringAfterLast('.', "")
        var index = 1
        while (candidate.exists()) {
            val numbered = if (ext.isNotBlank()) "$stem ($index).$ext" else "$stem ($index)"
            candidate = File(dir, numbered)
            index++
        }
        return candidate
    }

    /** Opening with "w" alone leaves trailing bytes when replacing a longer file. */
    private fun writeTruncated(pfd: ParcelFileDescriptor, source: File) {
        FileOutputStream(pfd.fileDescriptor).use { out ->
            out.channel.truncate(0)
            source.inputStream().use { it.copyTo(out) }
        }
    }

    private fun readFromLocalUri(
        context: Context,
        uriString: String,
        destination: File,
        onByteProgress: (written: Long, total: Long, speedBytesPerSec: Long) -> Unit,
    ): Boolean {
        val uri = Uri.parse(uriString)
        val total = runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
        }.getOrDefault(0L)
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                destination.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    var written = 0L
                    val startedAt = System.currentTimeMillis()
                    var lastEmit = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        out.write(buffer, 0, read)
                        written += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 120L || (total > 0L && written >= total)) {
                            lastEmit = now
                            val elapsedMs = (now - startedAt).coerceAtLeast(1L)
                            onByteProgress(written, total.coerceAtLeast(written), (written * 1000L) / elapsedMs)
                        }
                    }
                }
            } ?: return false
            destination.length() > 0L
        }.onFailure {
            Timber.w(it, "Local URI read failed for %s", uriString)
            destination.delete()
        }.getOrDefault(false)
    }

    private fun computeSha256(file: File): String? = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(64 * 1024)
        file.inputStream().use { input ->
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    fun deletePartialDownload(context: Context, songId: String) {
        val workDir = File(context.cacheDir, "export")
        val safeIdHash = songId.hashCode().toUInt().toString(16)
        File(workDir, "src_${safeIdHash}.part").delete()
    }

    private fun readFromCache(
        songId: String,
        playerCache: Cache,
        downloadCache: Cache,
        destination: File,
        onByteProgress: (written: Long, total: Long, speedBytesPerSec: Long) -> Unit = { _, _, _ -> },
    ): Boolean {
        for (cache in listOf(downloadCache, playerCache)) {
            val length = ContentMetadata.getContentLength(cache.getContentMetadata(songId))
            if (length <= 0L || !cache.isCached(songId, 0L, length)) continue

            val source: DataSource = CacheDataSource.Factory()
                .setCache(cache)
                .setCacheWriteDataSinkFactory(null)
                .createDataSource()

            val copied = runCatching {
                source.open(
                    DataSpec.Builder()
                        .setUri(Uri.parse("beatwave://cache/$songId"))
                        .setKey(songId)
                        .setPosition(0)
                        .setLength(length)
                        .build()
                )
                destination.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    var written = 0L
                    val startedAt = System.currentTimeMillis()
                    var lastEmit = 0L
                    while (true) {
                        val read = source.read(buffer, 0, buffer.size)
                        if (read == androidx.media3.common.C.RESULT_END_OF_INPUT) break
                        out.write(buffer, 0, read)
                        written += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 120L || written >= length) {
                            lastEmit = now
                            val elapsedMs = (now - startedAt).coerceAtLeast(1L)
                            onByteProgress(written, length, (written * 1000L) / elapsedMs)
                        }
                    }
                }
                true
            }.onFailure {
                Timber.w(it, "Cache read failed for %s", songId)
                destination.delete()
            }.getOrDefault(false)

            runCatching { source.close() }
            if (copied) return true
        }
        return false
    }

    private suspend fun downloadSource(
        context: Context,
        songId: String,
        destination: File,
        onByteProgress: (written: Long, total: Long, speedBytesPerSec: Long) -> Unit,
    ): Boolean {
        val connectivityManager = context.getSystemService<ConnectivityManager>() ?: return false

        val streamUrl = runCatching {
            YTPlayerUtils.playerResponseForPlayback(
                videoId = songId,
                audioQuality = AudioQuality.HIGH,
                connectivityManager = connectivityManager,
                context = context,
                allowLossless = false,
            ).getOrNull()?.streamUrl
        }.getOrNull() ?: return false

        return runCatching {
            val existingBytes = if (destination.exists()) destination.length() else 0L
            val conn = (java.net.URL(streamUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 25_000
                instanceFollowRedirects = true
                if (existingBytes > 0L) {
                    setRequestProperty("Range", "bytes=$existingBytes-")
                }
            }
            conn.connect()
            val responseCode = conn.responseCode
            val isPartial = responseCode == HttpURLConnection.HTTP_PARTIAL && existingBytes > 0L
            val baseBytes = if (isPartial) existingBytes else 0L
            val contentLen = conn.contentLengthLong
            val total = if (contentLen > 0L) baseBytes + contentLen else 0L

            conn.inputStream.use { input ->
                FileOutputStream(destination, isPartial).use { out ->
                    val buffer = ByteArray(64 * 1024)
                    var written = baseBytes
                    var lastEmit = System.currentTimeMillis()
                    var lastBytes = baseBytes
                    var smoothedSpeed = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        out.write(buffer, 0, read)
                        written += read
                        val now = System.currentTimeMillis()
                        val dt = now - lastEmit
                        if (dt >= 180L || (total > 0L && written >= total)) {
                            val instantSpeed = if (dt > 0L) ((written - lastBytes) * 1000L) / dt else 0L
                            smoothedSpeed = if (smoothedSpeed == 0L) instantSpeed else ((smoothedSpeed * 7 + instantSpeed * 3) / 10)
                            lastEmit = now
                            lastBytes = written
                            onByteProgress(written, total.coerceAtLeast(0L), smoothedSpeed)
                        }
                    }
                }
            }
            true
        }.onFailure {
            if (it is CancellationException) throw it
            Timber.w(it, "Stream download failed for %s", songId)
            destination.delete()
        }.getOrDefault(false)
    }

    /**
     * Decodes [source] via MediaCodec to 16-bit PCM and encodes a genuine CBR MP3
     * with ID3v2.3 metadata using the pure-Java LAME engine (jump3r).
     */
    private suspend fun transcodeToMp3(
        source: File,
        destination: File,
        bitrateKbps: Int,
        title: String,
        artist: String,
        onProgress: (Float) -> Unit,
    ): Boolean {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        var lame: Lame? = null
        var gfp: de.sciss.jump3r.mp3.LameGlobalFlags? = null

        return try {
            extractor.setDataSource(source.absolutePath)
            val trackIndex = (0 until extractor.trackCount).firstOrNull { i ->
                extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return false

            extractor.selectTrack(trackIndex)
            val inputFormat = extractor.getTrackFormat(trackIndex)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME).orEmpty()
            val durationUs = inputFormat.takeIf { it.containsKey(MediaFormat.KEY_DURATION) }
                ?.getLong(MediaFormat.KEY_DURATION) ?: 0L
            var sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 2)

            decoder = MediaCodec.createDecoderByType(mime).apply {
                configure(inputFormat, null, null, 0)
                start()
            }

            fun initLameIfNeeded(sr: Int, ch: Int) {
                if (gfp != null) return
                val effectiveBitrate = if (sr < 32_000 && bitrateKbps > 160) 160 else bitrateKbps
                val l = Lame()
                val gaud = GetAudio()
                val ga = GainAnalysis()
                val bs = BitStream()
                val p = Presets()
                val qupvt = QuantizePVT()
                val qu = Quantize()
                val vbr = VBRTag()
                val ver = Version()
                val id3 = ID3Tag()
                val rv = Reservoir()
                val tak = Takehiro()
                val parse = Parse()
                val mpg = MPGLib()
                val intf = Interface()
                val common = Common()

                l.setModules(ga, bs, p, qupvt, qu, vbr, ver, id3, mpg)
                bs.setModules(ga, mpg, ver, vbr)
                id3.setModules(bs, ver)
                p.setModules(l)
                qu.setModules(bs, rv, qupvt, tak)
                qupvt.setModules(tak, rv, l.enc.psy)
                rv.setModules(bs)
                tak.setModules(qupvt)
                vbr.setModules(l, bs, ver)
                gaud.setModules(parse, mpg)
                parse.setModules(ver, id3, p)
                mpg.setModules(intf, common)
                intf.setModules(vbr, common)

                val flags = l.lame_init()
                flags.num_channels = ch
                flags.in_samplerate = sr
                flags.out_samplerate = sr
                flags.mode = if (ch == 1) MPEGMode.MONO else MPEGMode.JOINT_STEREO
                flags.VBR = VbrMode.vbr_off
                flags.brate = effectiveBitrate
                flags.quality = 2
                id3.id3tag_init(flags)
                flags.write_id3tag_automatic = false
                flags.findReplayGain = false
                val rc = l.lame_init_params(flags)
                if (rc < 0) error("LAME init failed with code $rc")
                lame = l
                gfp = flags
            }

            val decodeInfo = MediaCodec.BufferInfo()
            var extractorDone = false
            var decoderDone = false
            var lastEmit = 0L
            var pcmTemp = ByteArray(64 * 1024)
            var leftBuf = IntArray(16 * 1024)
            var rightBuf = IntArray(16 * 1024)
            val mp3Buf = ByteArray(128 * 1024)

            FileOutputStream(destination).use { out ->
                // Write ID3v2.3 metadata header first so players show Song Title & Artist cleanly
                val id3Header = buildId3v2Header(title = title, artist = artist)
                if (id3Header.isNotEmpty()) {
                    out.write(id3Header)
                }

                while (!decoderDone) {
                    currentCoroutineContext().ensureActive()

                    if (!extractorDone) {
                        val inIndex = decoder.dequeueInputBuffer(TIMEOUT_US)
                        if (inIndex >= 0) {
                            val inBuf = decoder.getInputBuffer(inIndex)!!
                            val size = extractor.readSampleData(inBuf, 0)
                            if (size < 0) {
                                decoder.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                extractorDone = true
                            } else {
                                val ptsUs = extractor.sampleTime
                                decoder.queueInputBuffer(inIndex, 0, size, ptsUs, 0)
                                if (durationUs > 0L) {
                                    val now = System.currentTimeMillis()
                                    if (now - lastEmit >= 160L) {
                                        lastEmit = now
                                        onProgress((ptsUs.toFloat() / durationUs).coerceIn(0f, 0.98f))
                                    }
                                }
                                extractor.advance()
                            }
                        }
                    }

                    when (val outIndex = decoder.dequeueOutputBuffer(decodeInfo, TIMEOUT_US)) {
                        MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val fmt = decoder.outputFormat
                            if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                sampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            }
                            if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 2)
                            }
                        }

                        MediaCodec.INFO_TRY_AGAIN_LATER,
                        MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED,
                        -> Unit

                        else -> if (outIndex >= 0) {
                            val outBuf = decoder.getOutputBuffer(outIndex)!!
                            val endOfStream = (decodeInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0

                            if (decodeInfo.size > 0) {
                                initLameIfNeeded(sampleRate, channels)
                                val byteLen = decodeInfo.size
                                if (pcmTemp.size < byteLen) {
                                    pcmTemp = ByteArray(byteLen)
                                }
                                outBuf.position(decodeInfo.offset)
                                outBuf.limit(decodeInfo.offset + byteLen)
                                outBuf.get(pcmTemp, 0, byteLen)

                                val bytesPerFrame = 2 * channels
                                val frameCount = byteLen / bytesPerFrame
                                if (frameCount > 0) {
                                    if (leftBuf.size < frameCount) {
                                        leftBuf = IntArray(frameCount)
                                        rightBuf = IntArray(frameCount)
                                    }
                                    if (channels == 2) {
                                        var idx = 0
                                        for (f in 0 until frameCount) {
                                            val lSample = ((pcmTemp[idx].toInt() and 0xff) shl 16) or
                                                ((pcmTemp[idx + 1].toInt() and 0xff) shl 24)
                                            val rSample = ((pcmTemp[idx + 2].toInt() and 0xff) shl 16) or
                                                ((pcmTemp[idx + 3].toInt() and 0xff) shl 24)
                                            leftBuf[f] = lSample
                                            rightBuf[f] = rSample
                                            idx += 4
                                        }
                                    } else {
                                        var idx = 0
                                        for (f in 0 until frameCount) {
                                            val sample = ((pcmTemp[idx].toInt() and 0xff) shl 16) or
                                                ((pcmTemp[idx + 1].toInt() and 0xff) shl 24)
                                            leftBuf[f] = sample
                                            rightBuf[f] = sample
                                            idx += 2
                                        }
                                    }

                                    val encodedBytes = lame!!.lame_encode_buffer_int(
                                        gfp!!,
                                        leftBuf,
                                        rightBuf,
                                        frameCount,
                                        mp3Buf,
                                        0,
                                        mp3Buf.size,
                                    )
                                    if (encodedBytes > 0) {
                                        out.write(mp3Buf, 0, encodedBytes)
                                    }
                                }
                            }

                            decoder.releaseOutputBuffer(outIndex, false)
                            if (endOfStream) decoderDone = true
                        }
                    }
                }

                // Flush remaining MP3 frames from LAME
                val l = lame
                val flags = gfp
                if (l != null && flags != null) {
                    val flushed = l.lame_encode_flush(flags, mp3Buf, 0, mp3Buf.size)
                    if (flushed > 0) {
                        out.write(mp3Buf, 0, flushed)
                    }
                }
            }

            onProgress(1f)
            destination.length() > 0L
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Timber.e(e, "MP3 transcode failed")
            false
        } finally {
            runCatching {
                val l = lame
                val flags = gfp
                if (l != null && flags != null) l.lame_close(flags)
            }
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { extractor.release() }
        }
    }

    /** Builds a lightweight standards-compliant ID3v2.3 header with UTF-16LE Title & Artist frames. */
    private fun buildId3v2Header(title: String, artist: String): ByteArray {
        val frames = ByteArrayOutputStream()
        fun addTextFrame(frameId: String, text: String) {
            if (text.isBlank()) return
            val encoded = text.toByteArray(Charsets.UTF_16LE)
            // Encoding byte 0x01 (UTF-16 with BOM) + 2-byte LE BOM (FF FE) + payload
            val frameSize = 1 + 2 + encoded.size
            frames.write(frameId.toByteArray(Charsets.US_ASCII))
            frames.write((frameSize ushr 24) and 0xFF)
            frames.write((frameSize ushr 16) and 0xFF)
            frames.write((frameSize ushr 8) and 0xFF)
            frames.write(frameSize and 0xFF)
            frames.write(0)
            frames.write(0)
            frames.write(0x01)
            frames.write(0xFF)
            frames.write(0xFE)
            frames.write(encoded)
        }
        addTextFrame("TIT2", title)
        addTextFrame("TPE1", artist)
        val body = frames.toByteArray()
        if (body.isEmpty()) return ByteArray(0)

        val size = body.size
        val out = ByteArrayOutputStream(10 + size)
        out.write("ID3".toByteArray(Charsets.US_ASCII))
        out.write(3) // ID3v2.3
        out.write(0) // revision
        out.write(0) // flags
        // Syncsafe 28-bit size
        out.write((size ushr 21) and 0x7F)
        out.write((size ushr 14) and 0x7F)
        out.write((size ushr 7) and 0x7F)
        out.write(size and 0x7F)
        out.write(body)
        return out.toByteArray()
    }

    /** Decodes [source] via MediaCodec and writes an uncompressed 16-bit PCM WAV file. */
    private suspend fun transcodeToWav(
        source: File,
        destination: File,
        onProgress: (Float) -> Unit,
    ): Boolean {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        return try {
            extractor.setDataSource(source.absolutePath)
            val trackIndex = (0 until extractor.trackCount).firstOrNull { i ->
                extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return false

            extractor.selectTrack(trackIndex)
            val inputFormat = extractor.getTrackFormat(trackIndex)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME).orEmpty()
            val durationUs = inputFormat.takeIf { it.containsKey(MediaFormat.KEY_DURATION) }
                ?.getLong(MediaFormat.KEY_DURATION) ?: 0L
            var sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 2)

            decoder = MediaCodec.createDecoderByType(mime).apply {
                configure(inputFormat, null, null, 0)
                start()
            }

            val decodeInfo = MediaCodec.BufferInfo()
            var extractorDone = false
            var decoderDone = false
            var lastEmit = 0L
            var totalPcmBytes = 0L
            var pcmTemp = ByteArray(64 * 1024)

            FileOutputStream(destination).use { out ->
                // Reserve 44-byte RIFF/WAVE header, backfilled after PCM write
                out.write(ByteArray(44))

                while (!decoderDone) {
                    currentCoroutineContext().ensureActive()
                    if (!extractorDone) {
                        val inIndex = decoder.dequeueInputBuffer(TIMEOUT_US)
                        if (inIndex >= 0) {
                            val inBuf = decoder.getInputBuffer(inIndex)!!
                            val size = extractor.readSampleData(inBuf, 0)
                            if (size < 0) {
                                decoder.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                extractorDone = true
                            } else {
                                val ptsUs = extractor.sampleTime
                                decoder.queueInputBuffer(inIndex, 0, size, ptsUs, 0)
                                if (durationUs > 0L) {
                                    val now = System.currentTimeMillis()
                                    if (now - lastEmit >= 160L) {
                                        lastEmit = now
                                        onProgress((ptsUs.toFloat() / durationUs).coerceIn(0f, 0.98f))
                                    }
                                }
                                extractor.advance()
                            }
                        }
                    }

                    when (val outIndex = decoder.dequeueOutputBuffer(decodeInfo, TIMEOUT_US)) {
                        MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val fmt = decoder.outputFormat
                            if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                sampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            }
                            if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 2)
                            }
                        }

                        MediaCodec.INFO_TRY_AGAIN_LATER,
                        MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED,
                        -> Unit

                        else -> if (outIndex >= 0) {
                            val outBuf = decoder.getOutputBuffer(outIndex)!!
                            val endOfStream = (decodeInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                            if (decodeInfo.size > 0) {
                                if (pcmTemp.size < decodeInfo.size) pcmTemp = ByteArray(decodeInfo.size)
                                outBuf.position(decodeInfo.offset)
                                outBuf.limit(decodeInfo.offset + decodeInfo.size)
                                outBuf.get(pcmTemp, 0, decodeInfo.size)
                                out.write(pcmTemp, 0, decodeInfo.size)
                                totalPcmBytes += decodeInfo.size
                            }
                            decoder.releaseOutputBuffer(outIndex, false)
                            if (endOfStream) decoderDone = true
                        }
                    }
                }
            }

            // Backfill proper 44-byte RIFF/WAVE header
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                val byteRate = sampleRate * channels * 2
                val blockAlign = (channels * 2).toShort()
                val dataChunkSize = totalPcmBytes.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt(36 + dataChunkSize)
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16) // PCM fmt chunk size
                putShort(1) // PCM format
                putShort(channels.toShort())
                putInt(sampleRate)
                putInt(byteRate)
                putShort(blockAlign)
                putShort(16) // bits per sample
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(dataChunkSize)
            }.array()

            RandomAccessFile(destination, "rw").use { raf ->
                raf.seek(0)
                raf.write(header)
            }
            onProgress(1f)
            totalPcmBytes > 0L
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Timber.e(e, "WAV transcode failed")
            false
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { extractor.release() }
        }
    }

    /**
     * Writes [source] into an M4A at [destination]: a straight stream-copy when
     * the source is already AAC and matches/exceeds bitrate, or AAC encode at [targetBitrateBps].
     */
    private fun writeM4a(
        source: File,
        destination: File,
        targetBitrateBps: Int,
        onConvertProgress: (fraction: Float, detail: String) -> Unit = { _, _ -> },
    ): Boolean {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(source.absolutePath)
            val trackIndex = (0 until extractor.trackCount).firstOrNull { i ->
                extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return false

            extractor.selectTrack(trackIndex)
            val inputFormat = extractor.getTrackFormat(trackIndex)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME).orEmpty()

            if (mime == MIME_TYPE) {
                remux(extractor, inputFormat, destination) { frac ->
                    onConvertProgress(frac, "Remuxing Lossless M4A…")
                }
            } else {
                transcodeToAac(extractor, inputFormat, destination, targetBitrateBps) { frac ->
                    onConvertProgress(frac, "Encoding AAC ${targetBitrateBps / 1000} kbps…")
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "M4A conversion failed")
            false
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun remux(
        extractor: MediaExtractor,
        format: MediaFormat,
        destination: File,
        onProgress: (Float) -> Unit = {},
    ): Boolean {
        val muxer = MediaMuxer(destination.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        return try {
            val outTrack = muxer.addTrack(format)
            muxer.start()

            val durationUs = format.takeIf { it.containsKey(MediaFormat.KEY_DURATION) }
                ?.getLong(MediaFormat.KEY_DURATION) ?: 0L
            val maxSize = format.takeIf { it.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE) }
                ?.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) ?: (256 * 1024)
            val buffer = ByteBuffer.allocate(maxSize)
            val info = MediaCodec.BufferInfo()
            var lastEmit = 0L

            while (true) {
                val size = extractor.readSampleData(buffer, 0)
                if (size < 0) break
                info.offset = 0
                info.size = size
                info.presentationTimeUs = extractor.sampleTime
                info.flags = extractor.sampleFlags
                muxer.writeSampleData(outTrack, buffer, info)
                if (durationUs > 0L) {
                    val now = System.currentTimeMillis()
                    if (now - lastEmit >= 120L) {
                        lastEmit = now
                        onProgress((info.presentationTimeUs.toFloat() / durationUs).coerceIn(0f, 1f))
                    }
                }
                extractor.advance()
            }
            onProgress(1f)
            true
        } catch (e: Exception) {
            Timber.e(e, "Remux failed")
            false
        } finally {
            runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }

    private fun transcodeToAac(
        extractor: MediaExtractor,
        inputFormat: MediaFormat,
        destination: File,
        targetBitrateBps: Int,
        onProgress: (Float) -> Unit = {},
    ): Boolean {
        val sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        val channels = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        val durationUs = inputFormat.takeIf { it.containsKey(MediaFormat.KEY_DURATION) }
            ?.getLong(MediaFormat.KEY_DURATION) ?: 0L
        var lastEmit = 0L

        val decoder = MediaCodec.createDecoderByType(
            inputFormat.getString(MediaFormat.KEY_MIME).orEmpty()
        )
        val encoder = MediaCodec.createEncoderByType(MIME_TYPE)
        val muxer = MediaMuxer(destination.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

        var muxerStarted = false
        var outTrack = -1

        return try {
            decoder.configure(inputFormat, null, null, 0)
            decoder.start()

            encoder.configure(
                MediaFormat.createAudioFormat(MIME_TYPE, sampleRate, channels).apply {
                    setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                    setInteger(MediaFormat.KEY_BIT_RATE, targetBitrateBps)
                    setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 64 * 1024)
                },
                null, null, MediaCodec.CONFIGURE_FLAG_ENCODE,
            )
            encoder.start()

            val decodeInfo = MediaCodec.BufferInfo()
            val encodeInfo = MediaCodec.BufferInfo()
            var extractorDone = false
            var decoderDone = false
            var encoderDone = false
            var encodedFrames = 0L

            while (!encoderDone) {
                if (!extractorDone) {
                    val inIndex = decoder.dequeueInputBuffer(TIMEOUT_US)
                    if (inIndex >= 0) {
                        val buffer = decoder.getInputBuffer(inIndex)!!
                        val size = extractor.readSampleData(buffer, 0)
                        if (size < 0) {
                            decoder.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            extractorDone = true
                        } else {
                            val sampleTimeUs = extractor.sampleTime
                            decoder.queueInputBuffer(inIndex, 0, size, sampleTimeUs, 0)
                            if (durationUs > 0L) {
                                val now = System.currentTimeMillis()
                                if (now - lastEmit >= 160L) {
                                    lastEmit = now
                                    onProgress((sampleTimeUs.toFloat() / durationUs).coerceIn(0f, 1f))
                                }
                            }
                            extractor.advance()
                        }
                    }
                }

                if (!decoderDone) {
                    when (val outIndex = decoder.dequeueOutputBuffer(decodeInfo, TIMEOUT_US)) {
                        MediaCodec.INFO_TRY_AGAIN_LATER, MediaCodec.INFO_OUTPUT_FORMAT_CHANGED,
                        MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED -> Unit

                        else -> if (outIndex >= 0) {
                            val pcm = decoder.getOutputBuffer(outIndex)!!
                            val endOfStream = decodeInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0

                            if (decodeInfo.size > 0) {
                                val encIndex = encoder.dequeueInputBuffer(TIMEOUT_US)
                                if (encIndex >= 0) {
                                    val encBuffer = encoder.getInputBuffer(encIndex)!!
                                    encBuffer.clear()
                                    pcm.position(decodeInfo.offset)
                                    pcm.limit(decodeInfo.offset + decodeInfo.size)
                                    val copy = minOf(encBuffer.remaining(), pcm.remaining())
                                    val slice = pcm.slice().apply { limit(copy) }
                                    encBuffer.put(slice)

                                    val ptsUs = encodedFrames * 1_000_000L / sampleRate
                                    encoder.queueInputBuffer(encIndex, 0, copy, ptsUs, 0)
                                    encodedFrames += copy / (2L * channels)
                                }
                            }

                            decoder.releaseOutputBuffer(outIndex, false)

                            if (endOfStream) {
                                decoderDone = true
                                val encIndex = encoder.dequeueInputBuffer(TIMEOUT_US)
                                if (encIndex >= 0) {
                                    encoder.queueInputBuffer(
                                        encIndex, 0, 0,
                                        encodedFrames * 1_000_000L / sampleRate,
                                        MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                                    )
                                }
                            }
                        }
                    }
                }

                when (val encIndex = encoder.dequeueOutputBuffer(encodeInfo, TIMEOUT_US)) {
                    MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (!muxerStarted) {
                            outTrack = muxer.addTrack(encoder.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                    }

                    MediaCodec.INFO_TRY_AGAIN_LATER, MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED -> Unit

                    else -> if (encIndex >= 0) {
                        val encoded = encoder.getOutputBuffer(encIndex)!!
                        val isConfig = encodeInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                        if (encodeInfo.size > 0 && muxerStarted && !isConfig) {
                            encoded.position(encodeInfo.offset)
                            encoded.limit(encodeInfo.offset + encodeInfo.size)
                            muxer.writeSampleData(outTrack, encoded, encodeInfo)
                        }
                        encoder.releaseOutputBuffer(encIndex, false)
                        if (encodeInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) encoderDone = true
                    }
                }
            }
            muxerStarted
        } catch (e: Exception) {
            Timber.e(e, "AAC transcode failed")
            false
        } finally {
            runCatching { decoder.stop() }
            runCatching { decoder.release() }
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            if (muxerStarted) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }

    /** Extracts a human-friendly folder path from a SAF tree URI. */
    fun readableTreeLabel(treeUri: Uri): String {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: treeUri.lastPathSegment
            ?: "Custom Folder"
        val clean = docId.substringAfter(':', docId).trim('/')
        return if (clean.isBlank()) "Internal Storage" else clean.replace("/", " / ")
    }

    /** Filesystem-safe "Artist - Title.<ext>". */
    fun suggestedFileName(
        title: String,
        artist: String?,
        format: ExportAudioFormat = ExportAudioFormat.MP3,
    ): String {
        val base = listOfNotNull(artist?.takeIf { it.isNotBlank() }, title.takeIf { it.isNotBlank() })
            .joinToString(" - ")
            .ifBlank { "audio" }
        return base.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(120) + ".${format.extension}"
    }
}
