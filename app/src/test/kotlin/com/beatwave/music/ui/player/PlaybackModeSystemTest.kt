/**
 * Matrix Wave Player — Unit Tests for Audio Playback Mode System (Normal / Shuffle / Repeat) (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.player

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackModeSystemTest {

    @Test
    fun `fromPlayerState maps every shuffle and repeat combination accurately`() {
        assertEquals(
            AudioPlaybackMode.NORMAL,
            AudioPlaybackMode.fromPlayerState(shuffleEnabled = false, repeatMode = Player.REPEAT_MODE_OFF),
        )
        assertEquals(
            AudioPlaybackMode.SHUFFLE,
            AudioPlaybackMode.fromPlayerState(shuffleEnabled = true, repeatMode = Player.REPEAT_MODE_OFF),
        )
        assertEquals(
            AudioPlaybackMode.REPEAT_ALL,
            AudioPlaybackMode.fromPlayerState(shuffleEnabled = false, repeatMode = Player.REPEAT_MODE_ALL),
        )
        assertEquals(
            AudioPlaybackMode.REPEAT_ONE,
            AudioPlaybackMode.fromPlayerState(shuffleEnabled = false, repeatMode = Player.REPEAT_MODE_ONE),
        )
        assertEquals(
            AudioPlaybackMode.REPEAT_ONE,
            AudioPlaybackMode.fromPlayerState(shuffleEnabled = true, repeatMode = Player.REPEAT_MODE_ONE),
        )
        assertEquals(
            AudioPlaybackMode.SHUFFLE_REPEAT_ALL,
            AudioPlaybackMode.fromPlayerState(shuffleEnabled = true, repeatMode = Player.REPEAT_MODE_ALL),
        )
    }

    @Test
    fun `nextCycleMode cycles cleanly through Normal RepeatOne RepeatAll Shuffle and back to Normal`() {
        assertEquals(AudioPlaybackMode.REPEAT_ONE, AudioPlaybackMode.NORMAL.nextCycleMode())
        assertEquals(AudioPlaybackMode.REPEAT_ALL, AudioPlaybackMode.REPEAT_ONE.nextCycleMode())
        assertEquals(AudioPlaybackMode.SHUFFLE, AudioPlaybackMode.REPEAT_ALL.nextCycleMode())
        assertEquals(AudioPlaybackMode.NORMAL, AudioPlaybackMode.SHUFFLE.nextCycleMode())
        assertEquals(AudioPlaybackMode.NORMAL, AudioPlaybackMode.SHUFFLE_REPEAT_ALL.nextCycleMode())
    }

    @Test
    fun `nextRepeatMode activates Repeat One first then Repeat All then Off`() {
        assertEquals(Player.REPEAT_MODE_ONE, AudioPlaybackMode.nextRepeatMode(Player.REPEAT_MODE_OFF))
        assertEquals(Player.REPEAT_MODE_ALL, AudioPlaybackMode.nextRepeatMode(Player.REPEAT_MODE_ONE))
        assertEquals(Player.REPEAT_MODE_OFF, AudioPlaybackMode.nextRepeatMode(Player.REPEAT_MODE_ALL))
    }

    @Test
    fun `mode flags match expected Media3 player settings`() {
        assertFalse(AudioPlaybackMode.NORMAL.shuffleEnabled)
        assertEquals(Player.REPEAT_MODE_OFF, AudioPlaybackMode.NORMAL.repeatMode)

        assertTrue(AudioPlaybackMode.SHUFFLE.shuffleEnabled)
        assertEquals(Player.REPEAT_MODE_OFF, AudioPlaybackMode.SHUFFLE.repeatMode)

        assertFalse(AudioPlaybackMode.REPEAT_ALL.shuffleEnabled)
        assertEquals(Player.REPEAT_MODE_ALL, AudioPlaybackMode.REPEAT_ALL.repeatMode)

        assertFalse(AudioPlaybackMode.REPEAT_ONE.shuffleEnabled)
        assertEquals(Player.REPEAT_MODE_ONE, AudioPlaybackMode.REPEAT_ONE.repeatMode)

        assertTrue(AudioPlaybackMode.SHUFFLE_REPEAT_ALL.shuffleEnabled)
        assertEquals(Player.REPEAT_MODE_ALL, AudioPlaybackMode.SHUFFLE_REPEAT_ALL.repeatMode)
    }
}
