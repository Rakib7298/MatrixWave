package com.beatwave.music.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaSourceStatusTest {

    @Test
    fun localContentUri_alwaysResolvesToLocalFile() {
        val result = MediaSourceResolver.resolve(
            id = "content://media/external/audio/media/123",
            isLocal = false,
            isDownloaded = false,
            isCached = false,
        )
        assertEquals(MediaSourceType.LOCAL_FILE, result)
        assertTrue(MediaSourceResolver.isPlayableOffline(result))
    }

    @Test
    fun downloadedOnlineSong_resolvesToOfflineDownload() {
        val result = MediaSourceResolver.resolve(
            id = "dQw4w9WgXcQ",
            isLocal = false,
            isDownloaded = true,
            isCached = true,
        )
        assertEquals(MediaSourceType.OFFLINE_DOWNLOAD, result)
        assertTrue(MediaSourceResolver.isPlayableOffline(result))
    }

    @Test
    fun cachedOnlineSong_distinguishedFromGuaranteedDownload() {
        val result = MediaSourceResolver.resolve(
            id = "dQw4w9WgXcQ",
            isLocal = false,
            isDownloaded = false,
            isCached = true,
        )
        assertEquals(MediaSourceType.CACHED, result)
        assertTrue(MediaSourceResolver.isPlayableOffline(result))
    }

    @Test
    fun onlineOnlyTrack_neverReportedAsOfflineDownload() {
        val result = MediaSourceResolver.resolve(
            id = "dQw4w9WgXcQ",
            isLocal = false,
            isDownloaded = false,
            isCached = false,
        )
        assertEquals(MediaSourceType.ONLINE_ONLY, result)
        assertFalse(MediaSourceResolver.isPlayableOffline(result))
    }
}
