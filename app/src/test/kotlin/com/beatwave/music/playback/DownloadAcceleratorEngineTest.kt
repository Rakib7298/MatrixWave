/**
 * Matrix Wave Player — Unit Tests for Download Accelerator Engine & Config (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadAcceleratorEngineTest {

    @Test
    fun `computeSegments covers entire file contiguously with zero gaps or overlaps`() {
        val total = 5_000_003L // non-divisible prime-like byte length
        val segments = DownloadAcceleratorEngine.computeSegments(totalBytes = total, requestedSegments = 8)

        assertEquals(8, segments.size)
        assertEquals(0L, segments.first().start)
        assertEquals(total - 1L, segments.last().end)
        for (i in 1 until segments.size) {
            assertEquals(segments[i - 1].end + 1L, segments[i].start)
        }
        assertEquals(total, segments.sumOf { it.totalBytes })
    }

    @Test
    fun `computeSegments clamps thread count for small files`() {
        val smallFile = 400L * 1024L // 400 KB (< 2 * 256 KB)
        val segments = DownloadAcceleratorEngine.computeSegments(totalBytes = smallFile, requestedSegments = 8)

        assertEquals(1, segments.size)
        assertEquals(0L, segments[0].start)
        assertEquals(smallFile - 1L, segments[0].end)
    }

    @Test
    fun `stripRangeQueryParam removes existing range parameter cleanly`() {
        val raw = "https://rr1---sn-abc.googlevideo.com/videoplayback?expire=12345&range=0-999999&itag=251"
        val cleaned = DownloadAcceleratorEngine.stripRangeQueryParam(raw)
        assertEquals(
            "https://rr1---sn-abc.googlevideo.com/videoplayback?expire=12345&itag=251",
            cleaned,
        )
    }

    @Test
    fun `parseTotalFromContentRange extracts authoritative total size`() {
        assertEquals(8_421_376L, DownloadAcceleratorEngine.parseTotalFromContentRange("bytes 0-0/8421376"))
        assertEquals(1024L, DownloadAcceleratorEngine.parseTotalFromContentRange("bytes 0-511/1024"))
        assertEquals(-1L, DownloadAcceleratorEngine.parseTotalFromContentRange("bytes 0-511/*"))
        assertEquals(-1L, DownloadAcceleratorEngine.parseTotalFromContentRange(null))
    }

    @Test
    fun `segment metadata serializes and parses round-trip for pause and resume`() {
        val total = 4L * 1024L * 1024L
        val segments = DownloadAcceleratorEngine.computeSegments(total, requestedSegments = 4)
        segments[0].written = 512L * 1024L
        segments[2].written = segments[2].totalBytes

        val serialized = DownloadAcceleratorEngine.serializeSegmentMeta(total, segments)
        val restored = DownloadAcceleratorEngine.parseSegmentMeta(serialized, expectedTotalBytes = total)

        assertNotNull(restored)
        assertEquals(4, restored!!.size)
        assertEquals(512L * 1024L, restored[0].written)
        assertTrue(restored[2].isComplete)
        assertNull(DownloadAcceleratorEngine.parseSegmentMeta(serialized, expectedTotalBytes = total + 100L))
    }

    @Test
    fun `adaptive profile scales cleanly across wifi 5g and slow cellular`() {
        val wifiUltra = DownloadAcceleratorConfig.resolvePure(
            selectedProfile = DownloadSpeedProfile.ADAPTIVE,
            isUnmeteredWifi = true,
            downstreamBandwidthKbps = 80_000,
        )
        assertEquals(DownloadSpeedProfile.ULTRA, wifiUltra.effectiveProfile)
        assertEquals(8, wifiUltra.maxParallelTracks)
        assertEquals(8, wifiUltra.segmentsPerFile)

        val fastCellular = DownloadAcceleratorConfig.resolvePure(
            selectedProfile = DownloadSpeedProfile.ADAPTIVE,
            isUnmeteredWifi = false,
            downstreamBandwidthKbps = 25_000,
        )
        assertEquals(DownloadSpeedProfile.TURBO, fastCellular.effectiveProfile)
        assertEquals(6, fastCellular.maxParallelTracks)

        val slowCellular = DownloadAcceleratorConfig.resolvePure(
            selectedProfile = DownloadSpeedProfile.ADAPTIVE,
            isUnmeteredWifi = false,
            downstreamBandwidthKbps = 4_000,
        )
        assertEquals(DownloadSpeedProfile.BALANCED, slowCellular.effectiveProfile)
        assertEquals(3, slowCellular.maxParallelTracks)
    }

    @Test
    fun `custom overrides take precedence over profile defaults`() {
        val custom = DownloadAcceleratorConfig.resolvePure(
            selectedProfile = DownloadSpeedProfile.BALANCED,
            customParallelTracks = 7,
            customSegmentsPerFile = 6,
        )
        assertEquals(7, custom.maxParallelTracks)
        assertEquals(6, custom.segmentsPerFile)
        assertEquals("BALANCED · 6×", custom.badgeText)
    }
}
