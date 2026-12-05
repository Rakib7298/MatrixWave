package com.beatwave.music.video.iptv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IptvPlaylistParserTest {

    @Test
    fun parsesFullExtinfAttributesAndSkipsUnsafeUrls() {
        val sample = """
            #EXTM3U
            #EXTINF:-1 tvg-id="cnn.us" tvg-name="CNN" tvg-logo="https://cdn.example.com/cnn.png" group-title="News" tvg-country="US" tvg-language="English" tvg-chno="101",CNN International
            https://stream.example.com/live/cnn.m3u8
            #EXTINF:-1 group-title="Bad",Unsafe Script
            javascript:alert(1)
            #EXTINF:-1 group-title="BadLocal",Local Traversal
            file:///etc/passwd
            #EXTINF:-1,Sports One
            #EXTGRP:Sports
            https://stream.example.com/live/sports.ts
        """.trimIndent()

        val report = IptvPlaylistParser.parse(sample, sourceUrl = "https://example.com/list.m3u")

        assertEquals(IptvPlaylistParser.DetectedPlaylistKind.IPTV_M3U, report.kind)
        assertEquals(2, report.channels.size)
        assertEquals(2, report.invalidEntryCount)

        val cnn = report.channels[0]
        assertEquals("CNN International", cnn.name)
        assertEquals("https://stream.example.com/live/cnn.m3u8", cnn.streamUrl)
        assertEquals("https://cdn.example.com/cnn.png", cnn.logoUrl)
        assertEquals("News", cnn.groupTitle)
        assertEquals("US", cnn.country)
        assertEquals("English", cnn.language)
        assertEquals(101, cnn.channelNumber)
        assertEquals("cnn.us", cnn.tvgId)
        assertTrue(cnn.isLiveStream)

        val sports = report.channels[1]
        assertEquals("Sports One", sports.name)
        assertEquals("Sports", sports.groupTitle)
    }

    @Test
    fun differentiatesDirectHlsManifestFromIptvChannelList() {
        val hlsMedia = """
            #EXTM3U
            #EXT-X-VERSION:3
            #EXT-X-TARGETDURATION:6
            #EXT-X-MEDIA-SEQUENCE:100
            #EXTINF:6.0,
            segment100.ts
            #EXTINF:6.0,
            segment101.ts
        """.trimIndent()

        val report = IptvPlaylistParser.parse(
            rawContent = hlsMedia,
            sourceUrl = "https://cdn.example.com/live/channel.m3u8",
            playlistNameFallback = "Direct News Live",
        )

        assertEquals(IptvPlaylistParser.DetectedPlaylistKind.HLS_DIRECT_STREAM, report.kind)
        assertEquals(1, report.channels.size)
        assertEquals("Direct News Live", report.channels.first().name)
        assertEquals("https://cdn.example.com/live/channel.m3u8", report.channels.first().streamUrl)
        assertTrue(report.channels.first().isLiveStream)
    }

    @Test
    fun detectsVodHlsManifestWithEndlistAsNonLive() {
        val hlsVod = """
            #EXTM3U
            #EXT-X-TARGETDURATION:10
            #EXTINF:10.0,
            part1.ts
            #EXT-X-ENDLIST
        """.trimIndent()

        val report = IptvPlaylistParser.parse(
            rawContent = hlsVod,
            sourceUrl = "https://cdn.example.com/vod/movie.m3u8",
            playlistNameFallback = "VOD Clip",
        )

        assertEquals(IptvPlaylistParser.DetectedPlaylistKind.HLS_DIRECT_STREAM, report.kind)
        assertEquals(1, report.channels.size)
        assertFalse(report.channels.first().isLiveStream)
    }

    @Test
    fun parsesPlsPlaylistEntries() {
        val pls = """
            [playlist]
            File1=https://stream.example.com/ch1.m3u8
            Title1=Matrix News HD
            File2=https://stream.example.com/ch2.m3u8
            Title2=Matrix Movies
            NumberOfEntries=2
        """.trimIndent()

        val report = IptvPlaylistParser.parse(pls, sourceUrl = "https://example.com/channels.pls")

        assertEquals(IptvPlaylistParser.DetectedPlaylistKind.PLS_LIST, report.kind)
        assertEquals(2, report.channels.size)
        assertEquals("Matrix News HD", report.channels[0].name)
        assertEquals("Matrix Movies", report.channels[1].name)
    }

    @Test
    fun resolvesGitHubAndGitLabUrlsSafely() {
        val ghBlob = IptvPlaylistParser.GitPlaylistResolver.resolve(
            "https://github.com/iptv-org/iptv/blob/master/streams/us.m3u",
        )
        assertEquals(
            "https://raw.githubusercontent.com/iptv-org/iptv/master/streams/us.m3u",
            ghBlob.directRawUrl,
        )
        assertNull(ghBlob.githubRepoOwner)

        val ghRepo = IptvPlaylistParser.GitPlaylistResolver.resolve("https://github.com/iptv-org/iptv")
        assertNull(ghRepo.directRawUrl)
        assertEquals("iptv-org", ghRepo.githubRepoOwner)
        assertEquals("iptv", ghRepo.githubRepoName)

        val glBlob = IptvPlaylistParser.GitPlaylistResolver.resolve(
            "https://gitlab.com/team/tv/-/blob/main/world.m3u8",
        )
        assertEquals("https://gitlab.com/team/tv/-/raw/main/world.m3u8", glBlob.directRawUrl)

        val unsafe = IptvPlaylistParser.GitPlaylistResolver.resolve("javascript:void(0)")
        assertNull(unsafe.directRawUrl)
    }
}
