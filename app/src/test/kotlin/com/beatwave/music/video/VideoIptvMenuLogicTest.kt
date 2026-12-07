package com.beatwave.music.video

import com.beatwave.music.ui.component.formatFileSize
import com.beatwave.music.ui.component.formatVideoDuration
import com.beatwave.music.ui.screens.video.DailyHealthCheckSummary
import com.beatwave.music.ui.screens.video.ParentalControlState
import com.beatwave.music.video.local.LocalVideoItem
import com.beatwave.music.video.local.LocalVideoScanner
import com.beatwave.music.video.local.LocalVideoSortMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoIptvMenuLogicTest {

    @Test
    fun parentalControlBlocksMatchingCategoriesOnlyWhenEnabled() {
        val disabled = ParentalControlState(
            enabled = false,
            hasPin = true,
            blockedCategories = setOf("Adult", "18+"),
        )
        assertFalse(disabled.isCategoryBlocked("Adult Movies"))
        assertFalse(disabled.isCategoryBlocked("18+ Channels"))

        val enabled = disabled.copy(enabled = true)
        assertTrue(enabled.isCategoryBlocked("Adult Movies"))
        assertTrue(enabled.isCategoryBlocked("18+ Channels"))
        assertFalse(enabled.isCategoryBlocked("Sports"))
        assertFalse(enabled.isCategoryBlocked("Kids"))
    }

    @Test
    fun recentlyPlayedSortOrdersMostRecentFirst() {
        val v1 = sampleVideo("uri://1", "Alpha", dateAdded = 100L)
        val v2 = sampleVideo("uri://2", "Beta", dateAdded = 200L)
        val v3 = sampleVideo("uri://3", "Gamma", dateAdded = 300L)

        val sorted = LocalVideoScanner.sortVideos(
            videos = listOf(v1, v2, v3),
            mode = LocalVideoSortMode.RECENTLY_PLAYED,
            playedAtByUri = mapOf("uri://2" to 5000L, "uri://1" to 9000L),
        )
        assertEquals(listOf("uri://1", "uri://2", "uri://3"), sorted.map { it.uri })
    }

    @Test
    fun formattingHelpersProduceCleanDurationAndSizes() {
        assertEquals("03:39", formatVideoDuration(219_000L))
        assertEquals("1:02:05", formatVideoDuration(3_725_000L))
        assertEquals("00:00", formatVideoDuration(0L))
        assertEquals("1.5 MB", formatFileSize((1.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun privateVaultSessionHolderOpensEntriesWithPrivateFlag() {
        val holder = VideoSessionHolder()
        val entries = listOf(
            PlayableVideoEntry(
                mediaKey = "vault:1",
                title = "Secret Clip",
                uri = "content://media/video/1",
                isPrivateVault = true,
            ),
            PlayableVideoEntry(
                mediaKey = "vault:2",
                title = "Private TV",
                uri = "https://example.com/live.m3u8",
                isLiveIptv = true,
                isPrivateVault = true,
            ),
        )
        holder.openEntries(entries, startIndex = 1)
        assertEquals(1, holder.session.value.currentIndex)
        assertEquals("Private TV", holder.session.value.current?.title)
        assertTrue(holder.session.value.current?.isPrivateVault == true)
    }

    @Test
    fun dailyHealthCheckSummaryDefaultsToEnabled() {
        val summary = DailyHealthCheckSummary()
        assertTrue(summary.enabled)
        assertFalse(summary.hasPendingDeadAlert)
        assertEquals(0, summary.deadCount)
    }

    private fun sampleVideo(uri: String, title: String, dateAdded: Long) = LocalVideoItem(
        uri = uri,
        mediaStoreId = 1L,
        title = title,
        displayName = "$title.mp4",
        durationMs = 120_000L,
        sizeBytes = 1024L * 1024L,
        dateAddedSec = dateAdded,
        dateModifiedSec = dateAdded,
        width = 1920,
        height = 1080,
        mimeType = "video/mp4",
        folderPath = "Movies",
        folderName = "Movies",
    )
}
