package com.beatwave.music.utils.playlist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistFileCodecTest {

    @Test
    fun parseM3u8_extractsMetadataAndEntries() {
        val sample = """
            #EXTM3U
            #EXTINF:215,Daft Punk - Digital Love
            content://media/external/audio/media/42
            #EXTINF:180,Midnight City
            https://stream.example.org/radio/live.m3u8
        """.trimIndent()

        val result = PlaylistFileCodec.parse(sample, "favorites.m3u8")

        assertEquals(PlaylistFileCodec.Format.M3U8, result.format)
        assertEquals(0, result.skippedInvalidCount)
        assertEquals(2, result.entries.size)

        assertEquals("Daft Punk", result.entries[0].artist)
        assertEquals("Digital Love", result.entries[0].title)
        assertEquals(215, result.entries[0].durationSeconds)
        assertFalse(result.entries[0].isNetworkUrl)

        assertNull(result.entries[1].artist)
        assertEquals("Midnight City", result.entries[1].title)
        assertTrue(result.entries[1].isNetworkUrl)
    }

    @Test
    fun parsePls_extractsSortedEntries() {
        val sample = """
            [playlist]
            File2=https://example.com/two.mp3
            Title2=Artist Two - Song Two
            Length2=240
            File1=content://media/external/audio/media/10
            Title1=Artist One - Song One
            Length1=195
            NumberOfEntries=2
            Version=2
        """.trimIndent()

        val result = PlaylistFileCodec.parse(sample, "mix.pls")

        assertEquals(PlaylistFileCodec.Format.PLS, result.format)
        assertEquals(2, result.entries.size)
        assertEquals("Song One", result.entries[0].title)
        assertEquals("Artist One", result.entries[0].artist)
        assertEquals(195, result.entries[0].durationSeconds)
        assertEquals("Song Two", result.entries[1].title)
        assertTrue(result.entries[1].isNetworkUrl)
    }

    @Test
    fun parse_rejectsTraversalAndUnsafeSchemes() {
        val malicious = """
            #EXTM3U
            ../../etc/passwd
            javascript:alert(1)
            data:text/html,<script>bad()</script>
            http:///missing-host
            content://media/external/audio/media/99
        """.trimIndent()

        val result = PlaylistFileCodec.parse(malicious, "bad.m3u8")

        assertEquals(1, result.entries.size)
        assertEquals(4, result.skippedInvalidCount)
        assertEquals("content://media/external/audio/media/99", result.entries.first().location)
    }

    @Test
    fun roundTrip_m3u8AndPlsPreserveTracks() {
        val original = listOf(
            PlaylistFileCodec.Entry(
                location = "content://media/external/audio/media/7",
                title = "Crystal Horizon",
                artist = "Matrix Synth",
                durationSeconds = 204,
            ),
            PlaylistFileCodec.Entry(
                location = "https://cdn.example.com/audio/stream.aac",
                title = "Deep Ocean",
                artist = null,
                durationSeconds = -1,
                isNetworkUrl = true,
            ),
        )

        val m3uText = PlaylistFileCodec.serializeToM3u8(original)
        val parsedM3u = PlaylistFileCodec.parse(m3uText, "out.m3u8")
        assertEquals(2, parsedM3u.entries.size)
        assertEquals("Crystal Horizon", parsedM3u.entries[0].title)
        assertEquals("Matrix Synth", parsedM3u.entries[0].artist)

        val plsText = PlaylistFileCodec.serializeToPls(original)
        val parsedPls = PlaylistFileCodec.parse(plsText, "out.pls")
        assertEquals(2, parsedPls.entries.size)
        assertEquals("Deep Ocean", parsedPls.entries[1].title)
        assertTrue(parsedPls.entries[1].isNetworkUrl)
    }
}
