package com.beatwave.music.ui.screens.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MatrixSubtitleParserTest {

    @Test
    fun parseSrt_extractsCuesAndAppliesSyncDelay() {
        val srt = """
            1
            00:00:01,500 --> 00:00:04,000
            <i>Hello</i> Matrix Wave!

            2
            00:00:05,000 --> 00:00:08,250
            Line one
            Line two
        """.trimIndent()

        val cues = MatrixSubtitleParser.parse(srt, "movie.srt")
        assertEquals(2, cues.size)
        assertEquals(1500L, cues[0].startMs)
        assertEquals(4000L, cues[0].endMs)
        assertEquals("Hello Matrix Wave!", cues[0].text)

        assertEquals("Hello Matrix Wave!", MatrixSubtitleParser.activeTextAt(cues, positionMs = 2000L, delayMs = 0L))
        // +1000ms delay shifts cue to appear at 2500..5000ms
        assertNull(MatrixSubtitleParser.activeTextAt(cues, positionMs = 2000L, delayMs = 1000L))
        assertEquals("Hello Matrix Wave!", MatrixSubtitleParser.activeTextAt(cues, positionMs = 3000L, delayMs = 1000L))
    }

    @Test
    fun parseVtt_supportsShortMmSsTimestamps() {
        val vtt = """
            WEBVTT

            00:02.000 --> 00:04.500 align:center
            WebVTT caption
        """.trimIndent()

        val cues = MatrixSubtitleParser.parse(vtt, "clip.vtt")
        assertEquals(1, cues.size)
        assertEquals(2000L, cues[0].startMs)
        assertEquals(4500L, cues[0].endMs)
        assertEquals("WebVTT caption", cues[0].text)
    }

    @Test
    fun parseAss_stripsOverrideTagsAndParsesCentiseconds() {
        val ass = """
            [Script Info]
            Title: Sample

            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:10.50,0:00:13.25,Default,,0,0,0,,{\pos(320,240)}First line\NSecond line
        """.trimIndent()

        val cues = MatrixSubtitleParser.parse(ass, "anime.ass")
        assertEquals(1, cues.size)
        assertEquals(10_500L, cues[0].startMs)
        assertEquals(13_250L, cues[0].endMs)
        assertEquals("First line\nSecond line", cues[0].text)
    }

    @Test
    fun parseTtml_andRoundTripToSrt_workCorrectly() {
        val ttml = """
            <?xml version="1.0" encoding="utf-8"?>
            <tt xmlns="http://www.w3.org/ns/ttml">
              <body><div>
                <p begin="00:00:01.200" end="00:00:03.700">Hello<br/>TTML</p>
              </div></body>
            </tt>
        """.trimIndent()

        val cues = MatrixSubtitleParser.parse(ttml, "movie.ttml")
        assertEquals(1, cues.size)
        assertEquals(1200L, cues[0].startMs)
        assertEquals(3700L, cues[0].endMs)
        assertEquals("Hello\nTTML", cues[0].text)

        val serialized = MatrixSubtitleParser.toSrtString(cues)
        val reparsed = MatrixSubtitleParser.parse(serialized, "out.srt")
        assertEquals(cues, reparsed)
    }
}
