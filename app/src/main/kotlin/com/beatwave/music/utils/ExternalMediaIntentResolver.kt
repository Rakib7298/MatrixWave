/**
 * Matrix Wave — External Audio & Video Intent Resolver (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.utils

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.IntentCompat
import androidx.media3.common.MediaItem
import com.beatwave.music.extensions.toMediaItem
import com.beatwave.music.models.MediaMetadata
import com.beatwave.music.video.PlayableVideoEntry
import com.beatwave.music.video.local.LocalVideoScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.util.Locale

sealed interface ExternalMediaTarget {
    data class Audio(
        val uri: Uri,
        val mediaItem: MediaItem,
        val title: String,
    ) : ExternalMediaTarget

    data class Video(
        val uri: Uri,
        val entry: PlayableVideoEntry,
    ) : ExternalMediaTarget

    data object None : ExternalMediaTarget
}

/**
 * Resolves incoming ACTION_VIEW / ACTION_SEND intents from File Managers,
 * Downloads, Gallery, Messaging apps, and Browsers into either an audio
 * MediaItem for MusicService or a PlayableVideoEntry for MatrixVideoPlayerScreen.
 */
object ExternalMediaIntentResolver {

    private val audioExtensions = setOf(
        "mp3", "m4a", "flac", "wav", "ogg", "opus", "aac", "wma",
        "amr", "awb", "mid", "midi", "mka", "alac", "aiff", "aif",
    )

    private val videoExtensions = setOf(
        "mp4", "mkv", "webm", "avi", "mov", "m4v", "3gp", "3gpp",
        "ts", "mts", "m2ts", "flv", "wmv", "asf", "rmvb", "vob",
        "m3u8", "m3u",
    )

    private val appDeepLinkHosts = setOf(
        "youtube.com",
        "www.youtube.com",
        "m.youtube.com",
        "music.youtube.com",
        "youtu.be",
        "beatwave.de5.net",
        "beatwave.app",
        "vivimusic-listen-together.onrender.com",
        "sync",
        "listen",
    )

    fun extractExternalMediaUri(intent: Intent): Uri? {
        return when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            else -> null
        }
    }

    /**
     * Fast check on main thread to decide whether this intent is a media file/stream
     * rather than a YouTube / BeatWave Sync / Listen Together link.
     */
    fun isExternalMediaIntent(context: Context, intent: Intent): Boolean {
        val uri = extractExternalMediaUri(intent) ?: return false
        val scheme = uri.scheme?.lowercase(Locale.ROOT).orEmpty()
        val host = uri.host?.lowercase(Locale.ROOT).orEmpty()

        // Let BeatWave Sync, Listen Together, and YouTube links go through existing handlers
        if (scheme == "beatwave" || scheme == "vivimusic" || scheme == "vnd.youtube" || scheme == "vnd.youtube.launch") {
            return false
        }
        if ((scheme == "http" || scheme == "https") && host in appDeepLinkHosts) {
            return false
        }

        val mime = (intent.type ?: runCatching { context.contentResolver.getType(uri) }.getOrNull())
            ?.lowercase(Locale.ROOT)
            .orEmpty()

        if (isAudioMime(mime) || isVideoMime(mime)) return true
        if (scheme == "rtsp" || scheme == "rtmp") return true

        val ext = guessExtension(context, uri)
        if (ext in audioExtensions || ext in videoExtensions) return true

        // Local file/content URIs with explicit non-text intents
        if (scheme == "content" || scheme == "file") {
            if (mime.isNotBlank() && !mime.startsWith("text/")) {
                return mime == "application/octet-stream" || mime.contains("media")
            }
        }
        return false
    }

    suspend fun resolve(context: Context, intent: Intent): ExternalMediaTarget = withContext(Dispatchers.IO) {
        val uri = extractExternalMediaUri(intent) ?: return@withContext ExternalMediaTarget.None
        if (!isExternalMediaIntent(context, intent)) return@withContext ExternalMediaTarget.None

        // Preserve read access if the caller granted a persistable URI permission
        if (uri.scheme.equals("content", ignoreCase = true) &&
            (intent.flags and Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) != 0
        ) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
        }

        val mime = (intent.type ?: runCatching { context.contentResolver.getType(uri) }.getOrNull())
            ?.lowercase(Locale.ROOT)
            .orEmpty()
        val ext = guessExtension(context, uri)
        val scheme = uri.scheme?.lowercase(Locale.ROOT).orEmpty()

        var hasVideoTrack: Boolean? = null
        var metaTitle: String? = null
        var metaArtist: String? = null
        var metaAlbum: String? = null
        var durationMs: Long = 0L

        if (scheme == "content" || scheme == "file") {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                hasVideoTrack = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)
                    ?.equals("yes", ignoreCase = true)
                metaTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.trim()?.takeIf { it.isNotBlank() }
                metaArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.trim()?.takeIf { it.isNotBlank() }
                metaAlbum = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                    ?.trim()?.takeIf { it.isNotBlank() }
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
            } catch (e: Exception) {
                Timber.w(e, "MediaMetadataRetriever inspection failed for %s", uri)
            } finally {
                runCatching { retriever.release() }
            }
        }

        val isVideo = when {
            isVideoMime(mime) -> true
            scheme == "rtsp" || scheme == "rtmp" -> true
            ext in videoExtensions -> true
            isAudioMime(mime) -> false
            ext in audioExtensions -> false
            hasVideoTrack == true -> true
            else -> false
        }

        val fallbackName = queryDisplayName(context, uri)
            ?.substringBeforeLast('.')
            ?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
            ?: if (isVideo) "Video" else "Audio Track"

        if (isVideo) {
            val isLiveStream = ext == "m3u8" || ext == "m3u" || scheme == "rtsp" || scheme == "rtmp"
            val scanned = if (scheme == "content") {
                runCatching { LocalVideoScanner.inspectSafUri(context, uri) }.getOrNull()
            } else {
                null
            }
            val title = metaTitle ?: scanned?.title?.takeIf { it.isNotBlank() } ?: fallbackName
            val finalDuration = if (durationMs > 0L) durationMs else (scanned?.durationMs ?: 0L)
            val subtitle = when {
                isLiveStream -> "Live Stream"
                !scanned?.resolutionLabel.isNullOrBlank() -> scanned!!.resolutionLabel
                else -> "External Video"
            }
            ExternalMediaTarget.Video(
                uri = uri,
                entry = PlayableVideoEntry(
                    mediaKey = uri.toString(),
                    title = title,
                    uri = uri.toString(),
                    subtitle = subtitle,
                    isLiveIptv = isLiveStream,
                    durationMs = finalDuration,
                    resumePositionMs = 0L,
                ),
            )
        } else {
            val title = metaTitle ?: fallbackName
            val artistName = metaArtist ?: "Local Audio"
            val durationSec = if (durationMs > 0L) (durationMs / 1000L).toInt() else -1
            val uriString = uri.toString()
            val metadata = MediaMetadata(
                id = uriString,
                title = title,
                artists = listOf(MediaMetadata.Artist(id = null, name = artistName)),
                duration = durationSec,
                album = metaAlbum?.let { MediaMetadata.Album(id = "", title = it) },
            )
            ExternalMediaTarget.Audio(
                uri = uri,
                mediaItem = metadata.toMediaItem(),
                title = title,
            )
        }
    }

    private fun isAudioMime(mime: String): Boolean {
        if (mime.isBlank()) return false
        return mime.startsWith("audio/") ||
            mime == "application/ogg" ||
            mime == "application/x-ogg" ||
            mime == "application/itunes" ||
            mime == "application/flac" ||
            mime == "application/x-flac"
    }

    private fun isVideoMime(mime: String): Boolean {
        if (mime.isBlank()) return false
        return mime.startsWith("video/") ||
            mime == "application/mp4" ||
            mime == "application/x-matroska" ||
            mime == "application/vnd.rn-realmedia" ||
            mime == "application/vnd.apple.mpegurl" ||
            mime == "application/x-mpegurl"
    }

    private fun guessExtension(context: Context, uri: Uri): String {
        val display = queryDisplayName(context, uri)
        val candidate = display ?: uri.lastPathSegment ?: uri.toString()
        val ext = candidate.substringBefore('?').substringAfterLast('.', "")
        return ext.lowercase(Locale.ROOT)
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        if (!uri.scheme.equals("content", ignoreCase = true)) return null
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else {
                        null
                    }
                }
        }.getOrNull()
    }
}
