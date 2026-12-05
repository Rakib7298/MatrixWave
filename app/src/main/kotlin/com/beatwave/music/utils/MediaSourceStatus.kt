/**
 * Matrix Wave (BeatWave Derivative) (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.utils

/**
 * Unambiguous playback source classification.
 * Ensures online-only tracks are never misrepresented as guaranteed offline downloads.
 */
enum class MediaSourceType {
    LOCAL_FILE,
    OFFLINE_DOWNLOAD,
    CACHED,
    ONLINE_ONLY,
}

object MediaSourceResolver {

    /**
     * Resolves a track's source state deterministically.
     *
     * @param id Song ID or URI (local device tracks use `content://` or `file://` URIs)
     * @param isLocal Room `SongEntity.isLocal` flag
     * @param isDownloaded True only when verified downloaded in ExoDownload / Room `isDownloaded`
     * @param isCached True when audio bytes are present in ExoPlayer's temporary `playerCache`
     */
    fun resolve(
        id: String,
        isLocal: Boolean,
        isDownloaded: Boolean,
        isCached: Boolean = false,
    ): MediaSourceType = when {
        isLocal || id.startsWith("content://") || id.startsWith("file://") -> MediaSourceType.LOCAL_FILE
        isDownloaded -> MediaSourceType.OFFLINE_DOWNLOAD
        isCached -> MediaSourceType.CACHED
        else -> MediaSourceType.ONLINE_ONLY
    }

    fun isPlayableOffline(type: MediaSourceType): Boolean =
        type == MediaSourceType.LOCAL_FILE ||
            type == MediaSourceType.OFFLINE_DOWNLOAD ||
            type == MediaSourceType.CACHED
}
