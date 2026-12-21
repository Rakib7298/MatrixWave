/**
 * Matrix Wave Player — Unit Tests for Auto-Scrolling Upcoming Songs Bar Logic (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.player

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpcomingSongsTickerTest {

    private val queue = listOf("Track A", "Track B", "Track C", "Track D", "Track E")

    @Test
    fun `extractUpcomingItems returns tracks strictly after current index in normal mode`() {
        val upcoming = extractUpcomingItems(
            items = queue,
            currentIndex = 1,
            repeatMode = Player.REPEAT_MODE_OFF,
        )
        assertEquals(listOf("Track C", "Track D", "Track E"), upcoming)
    }

    @Test
    fun `extractUpcomingItems wraps around to start when repeat all is active`() {
        val upcoming = extractUpcomingItems(
            items = queue,
            currentIndex = 3,
            repeatMode = Player.REPEAT_MODE_ALL,
        )
        assertEquals(listOf("Track E", "Track A", "Track B", "Track C"), upcoming)
    }

    @Test
    fun `extractUpcomingItems returns empty at end of queue when repeat off`() {
        val upcoming = extractUpcomingItems(
            items = queue,
            currentIndex = 4,
            repeatMode = Player.REPEAT_MODE_OFF,
        )
        assertTrue(upcoming.isEmpty())
    }

    @Test
    fun `extractUpcomingItems handles empty queue or out of range index safely`() {
        assertTrue(extractUpcomingItems(emptyList<String>(), 0, Player.REPEAT_MODE_OFF).isEmpty())
        assertTrue(extractUpcomingItems(queue, -1, Player.REPEAT_MODE_ALL).isEmpty())
        assertTrue(extractUpcomingItems(queue, 10, Player.REPEAT_MODE_ALL).isEmpty())
    }

    @Test
    fun `extractUpcomingItems respects maxCount cap`() {
        val bigQueue = (1..50).map { "Song $it" }
        val upcoming = extractUpcomingItems(
            items = bigQueue,
            currentIndex = 0,
            repeatMode = Player.REPEAT_MODE_OFF,
            maxCount = 12,
        )
        assertEquals(12, upcoming.size)
        assertEquals("Song 2", upcoming.first())
        assertEquals("Song 13", upcoming.last())
    }
}
