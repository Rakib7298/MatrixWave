package com.beatwave.music.video.sync

import com.beatwave.music.video.data.ChannelHealthStates
import com.beatwave.music.video.data.IptvChannelEntity
import com.beatwave.music.video.data.IptvPlaylistEntity
import com.beatwave.music.video.data.IptvSourceTypes
import com.beatwave.music.video.iptv.IptvPlaylistParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistSyncDiffTest {

    @Test
    fun smartDiffPreservesFavoritesTelemetryAndCustomOrderWhileUpdatingAndAdding() {
        val playlist = IptvPlaylistEntity(
            id = "pl-1",
            name = "World IPTV",
            sourceUrl = "https://example.com/world.m3u",
            sourceType = IptvSourceTypes.M3U_URL,
        )

        val existing = listOf(
            IptvChannelEntity(
                id = "c1",
                playlistId = "pl-1",
                name = "News Old Name",
                streamUrl = "https://stream.example.com/news.m3u8",
                isFavorite = true,
                customOrder = 5,
                healthStatus = ChannelHealthStates.ONLINE,
                connectTimeMs = 90L,
                successCount = 7,
            ),
            IptvChannelEntity(
                id = "c2",
                playlistId = "pl-1",
                name = "Removed NonFav",
                streamUrl = "https://stream.example.com/dead.m3u8",
                isFavorite = false,
                customOrder = 6,
            ),
            IptvChannelEntity(
                id = "c3",
                playlistId = "pl-1",
                name = "Pinned Favorite Dropped Upstream",
                streamUrl = "https://stream.example.com/pinned.m3u8",
                isFavorite = true,
                customOrder = 7,
            ),
        )

        val fresh = listOf(
            IptvPlaylistParser.ParsedChannel(
                name = "News HD Renamed",
                streamUrl = "https://stream.example.com/news.m3u8",
                groupTitle = "World News",
            ),
            IptvPlaylistParser.ParsedChannel(
                name = "Brand New Sports",
                streamUrl = "https://stream.example.com/sports.m3u8",
                groupTitle = "Sports",
            ),
        )

        val diff = PlaylistSyncEngine.computeChannelDiff(playlist, existing, fresh)

        assertEquals(1, diff.addedCount)
        assertEquals(1, diff.updatedCount)
        assertEquals(2, diff.removedCount)
        assertEquals(emptyList<String>(), diff.channelIdsToRemove)
        assertEquals(1, diff.preservedFavoritesCount)

        val markedMissing = diff.channelsToUpsert.first { it.id == "c2" }
        assertTrue(markedMissing.isMissing)

        val mergedNews = diff.channelsToUpsert.first { it.id == "c1" }
        assertEquals("News HD Renamed", mergedNews.name)
        assertEquals("World News", mergedNews.groupTitle)
        assertTrue(mergedNews.isFavorite)
        assertEquals(5, mergedNews.customOrder)
        assertEquals(90L, mergedNews.connectTimeMs)
        assertEquals(7, mergedNews.successCount)
        assertTrue(mergedNews.persistentNumber > 0)

        val newSports = diff.channelsToUpsert.first { it.streamUrl == "https://stream.example.com/sports.m3u8" }
        assertEquals(8, newSports.customOrder)
        assertTrue(newSports.persistentNumber > 0)
    }
}
