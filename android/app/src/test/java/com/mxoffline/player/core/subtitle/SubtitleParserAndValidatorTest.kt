package com.mxoffline.player.core.subtitle

import com.mxoffline.player.core.model.SubtitleFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

class SubtitleParserAndValidatorTest {

    @Test
    fun parsesValidSrtAndAppliesSyncOffset() {
        val srt = """
            1
            00:00:01,000 --> 00:00:03,500
            <i>Hello</i> world!

            2
            00:00:05,000 --> 00:00:07,000
            Second line
        """.trimIndent()

        val result = SubtitleParserAndValidator.validateAndParse(
            rawBytes = srt.toByteArray(StandardCharsets.UTF_8),
            fileName = "movie.srt",
        )
        assertTrue(result.isSuccess)
        val doc = result.getOrThrow()
        assertEquals(SubtitleFormat.SRT, doc.format)
        assertEquals(2, doc.cues.size)
        assertEquals("Hello world!", doc.cues[0].text)

        // At 1500ms with 0 offset -> cue 1
        assertEquals("Hello world!", SubtitleParserAndValidator.findActiveCueText(doc.cues, 1500L, 0L))
        // Delay subtitle by +1000ms -> at 1500ms effective cue time is 500ms -> nothing yet
        assertNull(SubtitleParserAndValidator.findActiveCueText(doc.cues, 1500L, 1000L))
        // At 2500ms with +1000ms offset -> effective cue time is 1500ms -> cue 1!
        assertEquals("Hello world!", SubtitleParserAndValidator.findActiveCueText(doc.cues, 2500L, 1000L))
    }

    @Test
    fun parsesValidWebVttWithShortTimestampsAndHeaders() {
        val vtt = """
            WEBVTT

            NOTE comment block

            00:02.500 --> 00:05.000
            Welcome to WebVTT
        """.trimIndent()

        val result = SubtitleParserAndValidator.validateAndParse(
            rawBytes = vtt.toByteArray(StandardCharsets.UTF_8),
            fileName = "episode.vtt",
        )
        assertTrue(result.isSuccess)
        val doc = result.getOrThrow()
        assertEquals(SubtitleFormat.VTT, doc.format)
        assertEquals(1, doc.cues.size)
        assertEquals(2500L, doc.cues[0].startMs)
        assertEquals(5000L, doc.cues[0].endMs)
        assertEquals("Welcome to WebVTT", doc.cues[0].text)
    }

    @Test
    fun decodesWindows1252AndRejectsInvalidOrOversizedSubtitles() {
        val win1252 = "1\r\n00:00:01,000 --> 00:00:02,000\r\nCafé\r\n".toByteArray(charset("windows-1252"))
        val decoded = SubtitleParserAndValidator.validateAndParse(win1252, "test.srt").getOrThrow()
        assertEquals("Café", decoded.cues[0].text)

        val invalid = SubtitleParserAndValidator.validateAndParse("not a subtitle".toByteArray(), "bad.txt")
        assertTrue(invalid.isFailure)

        val empty = SubtitleParserAndValidator.validateAndParse(ByteArray(0), "empty.srt")
        assertTrue(empty.isFailure)

        val oversized = ByteArray(SubtitleParserAndValidator.MAX_SUBTITLE_BYTES + 1) { 'a'.code.toByte() }
        assertTrue(SubtitleParserAndValidator.validateAndParse(oversized, "big.srt").isFailure)
    }
}
