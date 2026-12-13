package com.beatwave.music.video.health

import com.beatwave.music.video.data.ChannelHealthStates
import com.beatwave.music.video.data.IptvChannelEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelRankingTest {

    private fun ch(
        id: String,
        name: String,
        status: String = ChannelHealthStates.UNTESTED,
        connectMs: Long? = null,
        startupMs: Long? = null,
        favorite: Boolean = false,
        lastPlayedAt: Long? = null,
        customOrder: Int = 0,
    ) = IptvChannelEntity(
        id = id,
        playlistId = "pl1",
        name = name,
        streamUrl = "https://example.com/$id.m3u8",
        healthStatus = status,
        connectTimeMs = connectMs,
        startupTimeMs = startupMs,
        isFavorite = favorite,
        lastPlayedAt = lastPlayedAt,
        customOrder = customOrder,
    )

    @Test
    fun bestConnectionRanksVerifiedFastestOnlineAboveUntestedAndOffline() {
        val list = listOf(
            ch("offline", "Offline TV", status = ChannelHealthStates.UNREACHABLE),
            ch("untested", "Untested TV", status = ChannelHealthStates.UNTESTED),
            ch("slow", "Slow Online", status = ChannelHealthStates.ONLINE, connectMs = 420),
            ch("fast", "Fast Online", status = ChannelHealthStates.ONLINE, connectMs = 85),
            ch("timeout", "Timeout TV", status = ChannelHealthStates.TIMEOUT),
        )

        val sorted = ChannelRanking.sort(list, ChannelSortMode.BEST_CONNECTION)
        assertEquals(listOf("fast", "slow", "untested", "timeout", "offline"), sorted.map { it.id })
    }

    @Test
    fun bestConnectionPrefersMeasuredStartupTimeWhenAvailable() {
        val list = listOf(
            ch("a", "Channel A", status = ChannelHealthStates.ONLINE, connectMs = 50, startupMs = 900),
            ch("b", "Channel B", status = ChannelHealthStates.ONLINE, connectMs = 120, startupMs = 300),
        )

        val sorted = ChannelRanking.sort(list, ChannelSortMode.BEST_CONNECTION)
        assertEquals(listOf("b", "a"), sorted.map { it.id })
    }

    @Test
    fun recentlyActiveAndFavoritesAndCustomOrderSortAccurately() {
        val list = listOf(
            ch("1", "Zeta", favorite = false, lastPlayedAt = 1000L, customOrder = 2),
            ch("2", "Alpha", favorite = true, lastPlayedAt = 5000L, customOrder = 0),
            ch("3", "Beta", favorite = false, lastPlayedAt = null, customOrder = 1),
        )

        assertEquals(listOf("2", "1", "3"), ChannelRanking.sort(list, ChannelSortMode.RECENTLY_ACTIVE).map { it.id })
        assertEquals(listOf("2", "3", "1"), ChannelRanking.sort(list, ChannelSortMode.FAVORITES).map { it.id })
        assertEquals(listOf("2", "3", "1"), ChannelRanking.sort(list, ChannelSortMode.NAME).map { it.id })
        assertEquals(listOf("2", "3", "1"), ChannelRanking.sort(list, ChannelSortMode.CUSTOM_ORDER).map { it.id })
    }

    @Test
    fun healthUpdatesNeverChangeCustomOrderAndFavoritesStayPinned() {
        val initial = listOf(
            ch("c1", "Channel One", status = ChannelHealthStates.UNTESTED, favorite = false, customOrder = 0).copy(persistentNumber = 1),
            ch("c2", "Channel Two", status = ChannelHealthStates.UNTESTED, favorite = true, customOrder = 1).copy(persistentNumber = 2, favoriteOrder = 0),
            ch("c3", "Channel Three", status = ChannelHealthStates.UNTESTED, favorite = false, customOrder = 2).copy(persistentNumber = 3),
        )
        val afterHealthCheck = listOf(
            initial[0].copy(healthStatus = ChannelHealthStates.ERROR, connectTimeMs = 9999L),
            initial[1].copy(healthStatus = ChannelHealthStates.UNREACHABLE, connectTimeMs = null),
            initial[2].copy(healthStatus = ChannelHealthStates.ONLINE, connectTimeMs = 15L),
        )

        val beforeIds = ChannelRanking.sort(initial, ChannelSortMode.CUSTOM_ORDER).map { it.id }
        val afterIds = ChannelRanking.sort(afterHealthCheck, ChannelSortMode.CUSTOM_ORDER).map { it.id }
        assertEquals(listOf("c2", "c1", "c3"), beforeIds)
        assertEquals(beforeIds, afterIds)
    }

    @Test
    fun hlsInspectorValidatesManifestExtractsResolutionAndRejectsHtmlFake200() {
        val masterManifest = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=1500000,RESOLUTION=1280x720
            720p.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=4500000,RESOLUTION=1920x1080
            1080p.m3u8
        """.trimIndent()
        val ok = HlsManifestInspector.inspect(
            contentType = "application/vnd.apple.mpegurl",
            bodySnippet = masterManifest,
            expectHlsManifest = true,
        )
        assertTrue(ok.isPlayableManifest)
        assertFalse(ok.isHtmlErrorPage)
        assertEquals("1080p", ok.maxResolutionLabel)

        val fake200Html = HlsManifestInspector.inspect(
            contentType = "text/html; charset=utf-8",
            bodySnippet = "<!DOCTYPE html><html><body>Stream offline</body></html>",
            expectHlsManifest = true,
        )
        assertFalse(fake200Html.isPlayableManifest)
        assertTrue(fake200Html.isHtmlErrorPage)
    }

    @Test
    fun prioritizeUntestedAndStaleSweepsUntestedBeforeFreshlyChecked() {
        val now = 10_000_000L
        val fresh = ch("fresh", "Fresh", status = ChannelHealthStates.ONLINE).copy(lastTestedAt = now - 60_000L)
        val stale = ch("stale", "Stale", status = ChannelHealthStates.ONLINE).copy(lastTestedAt = now - 3_600_000L)
        val untested = ch("untested", "Untested", status = ChannelHealthStates.UNTESTED)

        val ordered = HlsManifestInspector.prioritizeUntestedAndStale(
            channels = listOf(fresh, stale, untested),
            nowMs = now,
        )
        assertEquals(listOf("untested", "stale"), ordered.map { it.id })
    }
}
