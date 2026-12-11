package com.example.domain.subtitle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleParserTest {

    @Test
    fun `parses SRT cues and strips basic html formatting tags`() {
        val srt = """
            1
            00:00:01,500 --> 00:00:04,000
            <i>Hello</i>, ClearPlay!

            2
            00:01:02,250 --> 00:01:05,750
            Line one
            Line two
        """.trimIndent()

        val track = SubtitleParser.parse(srt, "movie.srt")
        assertEquals(SubtitleFormat.SRT, track.format)
        assertEquals(2, track.cues.size)
        assertEquals(1_500L, track.cues[0].startMs)
        assertEquals(4_000L, track.cues[0].endMs)
        assertEquals("Hello, ClearPlay!", track.cues[0].text)
        assertEquals("Line one\nLine two", track.cues[1].text)
    }

    @Test
    fun `parses WebVTT cues with short and full timestamps and ignores NOTE blocks`() {
        val vtt = """
            WEBVTT

            NOTE This is a comment

            00:05.200 --> 00:08.500
            Short timestamp line

            01:00:10.000 --> 01:00:12.500
            Full hour timestamp
        """.trimIndent()

        val track = SubtitleParser.parse(vtt, "stream.vtt")
        assertEquals(SubtitleFormat.VTT, track.format)
        assertEquals(2, track.cues.size)
        assertEquals(5_200L, track.cues[0].startMs)
        assertEquals("Short timestamp line", track.cues[0].text)
        assertEquals(3_610_000L, track.cues[1].startMs)
    }

    @Test
    fun `parses ASS dialogue lines strips override tags and converts line breaks`() {
        val ass = """
            [Script Info]
            Title: Sample Anime

            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:10.50,0:00:13.25,Default,,0,0,0,,{\pos(320,240)}First line\NSecond, with comma
        """.trimIndent()

        val track = SubtitleParser.parse(ass, "episode.ass")
        assertEquals(SubtitleFormat.ASS, track.format)
        assertEquals(1, track.cues.size)
        assertEquals(10_500L, track.cues[0].startMs)
        assertEquals(13_250L, track.cues[0].endMs)
        assertEquals("First line\nSecond, with comma", track.cues[0].text)
    }

    @Test
    fun `applies positive and negative subtitle delay accurately`() {
        val track = SubtitleTrackData(
            fileName = "test.srt",
            format = SubtitleFormat.SRT,
            cues = listOf(SubtitleCue(startMs = 10_000L, endMs = 12_000L, text = "Sync line")),
        )

        // With no delay, active at 10.5s
        assertEquals(1, track.activeCuesAt(10_500L, delayMs = 0L).size)

        // With +1000ms delay (subtitles appear 1s later: 11s..13s), not yet active at 10.5s, active at 12.5s
        assertTrue(track.activeCuesAt(10_500L, delayMs = 1_000L).isEmpty())
        assertEquals(1, track.activeCuesAt(12_500L, delayMs = 1_000L).size)

        // With -1000ms delay (subtitles appear 1s earlier: 9s..11s), active at 9.5s
        assertEquals(1, track.activeCuesAt(9_500L, delayMs = -1_000L).size)
    }
}
