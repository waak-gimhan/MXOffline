package com.mxoffline.player.core.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackProgressCalculatorTest {

    @Test
    fun computesProgressAndCompletionThresholdsCorrectly() {
        assertEquals(0f, PlaybackProgressCalculator.computeProgressPercent(0L, 0L), 0.001f)
        assertEquals(0.5f, PlaybackProgressCalculator.computeProgressPercent(50_000L, 100_000L), 0.001f)
        assertFalse(PlaybackProgressCalculator.isPlaybackCompleted(90_000L, 100_000L))
        assertTrue(PlaybackProgressCalculator.isPlaybackCompleted(95_000L, 100_000L))
        assertTrue(PlaybackProgressCalculator.isPlaybackCompleted(996_000L, 1_000_000L))
    }

    @Test
    fun resumeCheckRespectsThresholdsAndCompletionFlag() {
        assertFalse(PlaybackProgressCalculator.shouldResumeFromPosition(2_000L, 100_000L, false, true))
        assertTrue(PlaybackProgressCalculator.shouldResumeFromPosition(30_000L, 100_000L, false, true))
        assertFalse(PlaybackProgressCalculator.shouldResumeFromPosition(30_000L, 100_000L, true, true))
        assertFalse(PlaybackProgressCalculator.shouldResumeFromPosition(30_000L, 100_000L, false, false))
        assertFalse(PlaybackProgressCalculator.shouldResumeFromPosition(97_000L, 100_000L, false, true))
    }

    @Test
    fun findsPreviousAndNextEpisodeAcrossOrderedList() {
        val ordered = listOf(10L, 20L, 30L)
        val first = PlaybackProgressCalculator.findAdjacentEpisodeIds(ordered, 10L)
        assertNull(first.first)
        assertEquals(20L, first.second)

        val middle = PlaybackProgressCalculator.findAdjacentEpisodeIds(ordered, 20L)
        assertEquals(10L, middle.first)
        assertEquals(30L, middle.second)

        val last = PlaybackProgressCalculator.findAdjacentEpisodeIds(ordered, 30L)
        assertEquals(20L, last.first)
        assertNull(last.second)
    }
}
