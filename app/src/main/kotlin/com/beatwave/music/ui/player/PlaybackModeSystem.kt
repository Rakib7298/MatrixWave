/**
 * Matrix Wave Player — Advanced Audio Playback Mode System (Normal / Shuffle / Repeat All / Repeat One) (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.player

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.beatwave.music.R

/**
 * Unified playback mode state machine representing Normal (sequential), Shuffle,
 * Repeat All (playlist loop), Repeat One (single track loop), and combined Shuffle + Repeat All.
 */
enum class AudioPlaybackMode(
    val label: String,
    val shortLabel: String,
    val shuffleEnabled: Boolean,
    val repeatMode: Int,
) {
    NORMAL(
        label = "Normal",
        shortLabel = "Normal",
        shuffleEnabled = false,
        repeatMode = Player.REPEAT_MODE_OFF,
    ),
    SHUFFLE(
        label = "Shuffle",
        shortLabel = "Shuffle",
        shuffleEnabled = true,
        repeatMode = Player.REPEAT_MODE_OFF,
    ),
    REPEAT_ALL(
        label = "Repeat All",
        shortLabel = "Repeat",
        shuffleEnabled = false,
        repeatMode = Player.REPEAT_MODE_ALL,
    ),
    REPEAT_ONE(
        label = "Repeat One",
        shortLabel = "Repeat 1",
        shuffleEnabled = false,
        repeatMode = Player.REPEAT_MODE_ONE,
    ),
    SHUFFLE_REPEAT_ALL(
        label = "Shuffle + Repeat",
        shortLabel = "Shuf+Rep",
        shuffleEnabled = true,
        repeatMode = Player.REPEAT_MODE_ALL,
    ),
    ;

    fun nextCycleMode(): AudioPlaybackMode = when (this) {
        NORMAL -> REPEAT_ONE
        REPEAT_ONE -> REPEAT_ALL
        REPEAT_ALL -> SHUFFLE
        SHUFFLE -> NORMAL
        SHUFFLE_REPEAT_ALL -> NORMAL
    }

    fun applyToPlayer(player: Player) {
        player.shuffleModeEnabled = shuffleEnabled
        player.repeatMode = repeatMode
    }

    companion object {
        fun fromPlayerState(shuffleEnabled: Boolean, repeatMode: Int): AudioPlaybackMode = when {
            repeatMode == Player.REPEAT_MODE_ONE -> REPEAT_ONE
            shuffleEnabled && repeatMode == Player.REPEAT_MODE_ALL -> SHUFFLE_REPEAT_ALL
            shuffleEnabled -> SHUFFLE
            repeatMode == Player.REPEAT_MODE_ALL -> REPEAT_ALL
            else -> NORMAL
        }

        /**
         * First tap immediately activates Repeat One (loop current track), second tap switches
         * to Repeat All (loop playlist), third tap returns to Normal (Off).
         */
        fun nextRepeatMode(currentRepeatMode: Int): Int = when (currentRepeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ONE
            Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_ALL
            else -> Player.REPEAT_MODE_OFF
        }

        fun resetToNormal(player: Player) {
            NORMAL.applyToPlayer(player)
        }
    }
}

/**
 * Compact, Apple-grade 4-way segmented playback mode bar:
 * [ Normal | Shuffle | Repeat | Repeat 1 ]
 *
 * - Tapping **Normal** clears both Shuffle & Repeat immediately.
 * - Tapping **Shuffle** toggles Shuffle (works standalone or combined with Repeat All).
 * - Tapping **Repeat** toggles Repeat All (playlist loop).
 * - Tapping **Repeat 1** enables single-track repeat (disabling Shuffle for deterministic single-track loop).
 */
@Composable
fun PlaybackModeSelectorBar(
    shuffleEnabled: Boolean,
    repeatMode: Int,
    enabled: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    onSelectNormal: () -> Unit,
    onToggleShuffle: () -> Unit,
    onSelectRepeatAll: () -> Unit,
    onSelectRepeatOne: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val activeMode = AudioPlaybackMode.fromPlayerState(shuffleEnabled, repeatMode)

    val isNormal = activeMode == AudioPlaybackMode.NORMAL
    val isShuffle = shuffleEnabled && repeatMode != Player.REPEAT_MODE_ONE
    val isRepeatAll = repeatMode == Player.REPEAT_MODE_ALL
    val isRepeatOne = repeatMode == Player.REPEAT_MODE_ONE

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.42f),
        shape = RoundedCornerShape(18.dp),
        color = primaryColor.copy(alpha = 0.08f),
        border = BorderStroke(0.75.dp, primaryColor.copy(alpha = 0.14f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlaybackModeChip(
                label = "Normal",
                iconRes = R.drawable.playlist_play,
                selected = isNormal,
                enabled = enabled,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor,
                modifier = Modifier.weight(1f),
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onSelectNormal()
                },
            )
            PlaybackModeChip(
                label = "Shuffle",
                iconRes = if (isShuffle) R.drawable.shuffle_on else R.drawable.shuffle,
                selected = isShuffle,
                enabled = enabled,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor,
                modifier = Modifier.weight(1f),
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onToggleShuffle()
                },
            )
            PlaybackModeChip(
                label = "Repeat",
                iconRes = if (isRepeatAll) R.drawable.repeat_on else R.drawable.repeat,
                selected = isRepeatAll,
                enabled = enabled,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor,
                modifier = Modifier.weight(1f),
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onSelectRepeatAll()
                },
            )
            PlaybackModeChip(
                label = "1× Loop",
                iconRes = if (isRepeatOne) R.drawable.repeat_one_on else R.drawable.repeat_one,
                selected = isRepeatOne,
                enabled = enabled,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor,
                modifier = Modifier.weight(1f),
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onSelectRepeatOne()
                },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlaybackModeChip(
    label: String,
    iconRes: Int,
    selected: Boolean,
    enabled: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) primaryColor.copy(alpha = 0.22f) else Color.Transparent,
        animationSpec = tween(180),
        label = "modeChipBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) primaryColor else secondaryColor.copy(alpha = 0.80f),
        animationSpec = tween(180),
        label = "modeChipContent",
    )

    Box(
        modifier = modifier
            .height(30.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .combinedClickable(
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(13.dp),
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Deck-side Shuffle button with active glow + indicator dot.
 * Tap toggles Shuffle; long-press resets directly to Normal mode.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlayerShuffleDeckButton(
    shuffleEnabled: Boolean,
    enabled: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    onToggle: () -> Unit,
    onResetNormal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val tint by animateColorAsState(
        targetValue = if (shuffleEnabled) Color.White else secondaryColor.copy(alpha = 0.84f),
        animationSpec = tween(180),
        label = "shuffleDeckTint",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.alpha(if (enabled) 1f else 0.35f),
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .playerCrystalGlass(
                    shape = CircleShape,
                    accentColor = Color(0xFF38BDF8),
                    isActive = shuffleEnabled,
                    highlightAlpha = if (shuffleEnabled) 0.52f else 0.36f,
                )
                .combinedClickable(
                    enabled = enabled,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onToggle()
                    },
                    onLongClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        onResetNormal()
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(if (shuffleEnabled) R.drawable.shuffle_on else R.drawable.shuffle),
                contentDescription = if (shuffleEnabled) "Shuffle On" else "Shuffle Off",
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = if (shuffleEnabled) "Shuffle" else " ",
            color = if (shuffleEnabled) Color(0xFF38BDF8) else Color.Transparent,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

/**
 * Deck-side Repeat button (Off -> Repeat All -> Repeat One -> Off) with active glow + indicator dot.
 * Tap cycles Repeat mode; long-press resets directly to Normal mode.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlayerRepeatDeckButton(
    repeatMode: Int,
    enabled: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    onCycleRepeat: () -> Unit,
    onResetNormal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val isActive = repeatMode != Player.REPEAT_MODE_OFF
    val tint by animateColorAsState(
        targetValue = if (isActive) Color.White else secondaryColor.copy(alpha = 0.84f),
        animationSpec = tween(180),
        label = "repeatDeckTint",
    )
    val iconRes = when (repeatMode) {
        Player.REPEAT_MODE_ONE -> R.drawable.repeat_one_on
        Player.REPEAT_MODE_ALL -> R.drawable.repeat_on
        else -> R.drawable.repeat
    }
    val desc = when (repeatMode) {
        Player.REPEAT_MODE_ONE -> "Repeat One"
        Player.REPEAT_MODE_ALL -> "Repeat All"
        else -> "Repeat Off"
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.alpha(if (enabled) 1f else 0.35f),
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .playerCrystalGlass(
                    shape = CircleShape,
                    accentColor = if (repeatMode == Player.REPEAT_MODE_ONE) Color(0xFF38BDF8) else Color(0xFF818CF8),
                    isActive = isActive,
                    highlightAlpha = if (isActive) 0.52f else 0.36f,
                )
                .combinedClickable(
                    enabled = enabled,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onCycleRepeat()
                    },
                    onLongClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        onResetNormal()
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = desc,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        val modeCaption = when (repeatMode) {
            Player.REPEAT_MODE_ONE -> "1×"
            Player.REPEAT_MODE_ALL -> "All"
            else -> " "
        }
        Text(
            text = modeCaption,
            color = when (repeatMode) {
                Player.REPEAT_MODE_ONE -> Color(0xFF38BDF8)
                Player.REPEAT_MODE_ALL -> Color(0xFF818CF8)
                else -> Color.Transparent
            },
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}
