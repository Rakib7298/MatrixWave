/**
 * Matrix Wave Player — Apple-Grade Crystal Liquid Glass Controls, 8D Button & Auto-Scrolling Upcoming Songs Bar (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.player

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import com.beatwave.music.R
import com.beatwave.music.extensions.metadata
import com.beatwave.music.playback.PlayerConnection
import com.beatwave.music.ui.component.GlassComponent
import com.beatwave.music.ui.component.LocalGlassEffectConfig
import com.beatwave.music.ui.component.isGlassAllowed
import com.beatwave.music.ui.component.liquidGlass
import com.beatwave.music.ui.utils.resize
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private val CrystalCyan = Color(0xFF38BDF8)
private val CrystalIndigo = Color(0xFF818CF8)

/**
 * Apple-grade Crystal Liquid Glass surface modifier matching the app's bottom navigation bar.
 * Samples [com.beatwave.music.ui.component.LocalAppBackdrop] through [liquidGlass] with a crisp
 * crystal specular rim gradient and translucent sheen; degrades smoothly when glass is disabled.
 */
@Composable
fun Modifier.playerCrystalGlass(
    shape: CornerBasedShape,
    accentColor: Color = Color.Unspecified,
    isActive: Boolean = false,
    highlightAlpha: Float = 0.40f,
    borderWidth: Dp = 0.85.dp,
): Modifier {
    val glassConfig = LocalGlassEffectConfig.current
    val useLiveGlass = glassConfig.isEnabledFor(GlassComponent.NAV_BAR) && isGlassAllowed()
    val hasAccent = isActive && accentColor.isSpecified

    val sheenBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isActive) 0.24f else 0.14f),
            Color.White.copy(alpha = if (isActive) 0.08f else 0.04f),
            Color.Black.copy(alpha = if (useLiveGlass) 0.06f else 0.14f),
        ),
    )

    val rimBrush = if (hasAccent) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.62f),
                accentColor.copy(alpha = 0.68f),
                Color.White.copy(alpha = 0.28f),
            ),
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isActive) 0.56f else 0.36f),
                Color.White.copy(alpha = if (isActive) 0.22f else 0.10f),
                Color.White.copy(alpha = if (isActive) 0.42f else 0.26f),
            ),
        )
    }

    val baseSurface = if (useLiveGlass) {
        Modifier.liquidGlass(
            config = glassConfig,
            shape = shape,
            highlightAlpha = highlightAlpha,
        )
    } else {
        Modifier
            .clip(shape)
            .background(Color.White.copy(alpha = if (isActive) 0.18f else 0.10f))
    }

    return this
        .then(baseSurface)
        .clip(shape)
        .background(sheenBrush)
        .then(
            if (hasAccent) {
                Modifier.background(accentColor.copy(alpha = 0.22f))
            } else {
                Modifier
            },
        )
        .border(width = borderWidth, brush = rimBrush, shape = shape)
}

/**
 * Circular Apple-grade Crystal Liquid Glass **8D Audio** button placed beside Favorite & Download.
 * - Single tap toggles 8D spatial orbit live.
 * - Long press opens the full 8D Audio tuning dialog (presets, orbit speed, depth).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EightDCrystalButton(
    enabled: Boolean,
    primaryColor: Color,
    onToggle: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
) {
    val view = LocalView.current
    val textColor by animateColorAsState(
        targetValue = if (enabled) Color.White else primaryColor,
        animationSpec = tween(180),
        label = "eightDTextColor",
    )

    Box(
        modifier = modifier
            .size(size)
            .playerCrystalGlass(
                shape = CircleShape,
                accentColor = CrystalCyan,
                isActive = enabled,
                highlightAlpha = if (enabled) 0.52f else 0.38f,
            )
            .combinedClickable(
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onToggle()
                },
                onLongClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    onOpenSettings()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "8D",
            color = textColor,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.2).sp,
            maxLines = 1,
        )
        if (enabled) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp)
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(CrystalCyan),
            )
        }
    }
}

/**
 * Pure model for an upcoming queue track displayed inside [AutoScrollingUpcomingSongsBar].
 */
data class UpcomingTickerTrack(
    val id: String,
    val windowIndex: Int,
    val queuePosition: Int, // 1-based ("#1" next, "#2", ...)
    val title: String,
    val artist: String,
    val thumbnailUrl: String?,
)

/**
 * Pure, testable extractor that returns the ordered list of upcoming tracks after [currentIndex].
 * When [repeatMode] is [Player.REPEAT_MODE_ALL] and tracks exist before [currentIndex], they are
 * appended at the tail so the ticker seamlessly previews the wrap-around loop.
 */
fun <T> extractUpcomingItems(
    items: List<T>,
    currentIndex: Int,
    repeatMode: Int,
    maxCount: Int = 20,
): List<T> {
    if (items.isEmpty() || currentIndex !in items.indices) return emptyList()
    val safeMax = maxCount.coerceAtLeast(1)
    val after = items.drop(currentIndex + 1)
    val combined = if (repeatMode == Player.REPEAT_MODE_ALL && currentIndex > 0) {
        after + items.take(currentIndex)
    } else {
        after
    }
    return combined.take(safeMax)
}

/**
 * Apple-grade Crystal Liquid Glass auto-scrolling ticker bar displaying upcoming songs in the queue.
 * - Autonomously scrolls horizontally at a smooth, calm reading pace.
 * - Pauses automatically while the user manually drags it, then resumes cleanly after release.
 * - Tapping any upcoming track immediately jumps playback to that track.
 * - Tapping the leading "UP NEXT" glass badge opens the Queue view.
 */
@Composable
fun AutoScrollingUpcomingSongsBar(
    playerConnection: PlayerConnection,
    repeatMode: Int,
    isListenTogetherGuest: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val queueWindows by playerConnection.queueWindows.collectAsState()
    val currentWindowIndex by playerConnection.currentWindowIndex.collectAsState()

    val upcomingTracks = remember(queueWindows, currentWindowIndex, repeatMode) {
        val orderedWindows = extractUpcomingItems(
            items = queueWindows,
            currentIndex = currentWindowIndex,
            repeatMode = repeatMode,
            maxCount = 24,
        )
        orderedWindows.mapIndexedNotNull { idx, window ->
            val meta = window.mediaItem.metadata ?: return@mapIndexedNotNull null
            UpcomingTickerTrack(
                id = "${meta.id}_${window.firstPeriodIndex}_$idx",
                windowIndex = window.firstPeriodIndex,
                queuePosition = idx + 1,
                title = meta.title.ifBlank { "Unknown Track" },
                artist = meta.artists.joinToString(", ") { it.name }.ifBlank { "" },
                thumbnailUrl = meta.thumbnailUrl,
            )
        }
    }

    val barShape = RoundedCornerShape(21.dp)
    val listState = rememberLazyListState()
    val isDragged by listState.interactionSource.collectIsDraggedAsState()
    val density = LocalDensity.current
    val pixelsPerSecond = with(density) { 38.dp.toPx() }

    // Continuous autonomous smooth scrolling; pauses on user drag & resumes cleanly
    LaunchedEffect(upcomingTracks, isDragged) {
        if (upcomingTracks.isEmpty() || isDragged) return@LaunchedEffect
        delay(650L)
        var lastFrameNanos = 0L
        while (isActive) {
            var stepPx = 0f
            withFrameNanos { frameNanos ->
                if (lastFrameNanos != 0L) {
                    val deltaSec = ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    stepPx = pixelsPerSecond * deltaSec
                }
                lastFrameNanos = frameNanos
            }
            if (stepPx > 0f) {
                val consumed = listState.scrollBy(stepPx)
                if (consumed < stepPx * 0.25f) {
                    listState.scrollToItem(0)
                }
            }
        }
    }

    // Reset ticker smoothly to start when the current song changes
    LaunchedEffect(currentWindowIndex, upcomingTracks.firstOrNull()?.id) {
        if (upcomingTracks.isNotEmpty()) {
            runCatching { listState.scrollToItem(0) }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .playerCrystalGlass(
                shape = barShape,
                accentColor = CrystalIndigo,
                isActive = false,
                highlightAlpha = 0.44f,
            )
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Leading crystal badge: UP NEXT (tap opens Queue)
            Row(
                modifier = Modifier
                    .height(30.dp)
                    .playerCrystalGlass(
                        shape = RoundedCornerShape(15.dp),
                        accentColor = CrystalCyan,
                        isActive = upcomingTracks.isNotEmpty(),
                        highlightAlpha = 0.45f,
                        borderWidth = 0.7.dp,
                    )
                    .clickable(onClick = onOpenQueue)
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (upcomingTracks.isNotEmpty()) CrystalCyan else secondaryColor.copy(alpha = 0.5f)),
                )
                Text(
                    text = "UP NEXT",
                    color = primaryColor,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                )
            }

            if (upcomingTracks.isEmpty()) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(onClick = onOpenQueue)
                        .padding(end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (repeatMode == Player.REPEAT_MODE_ONE) {
                            "Looping current song • Tap to open Queue"
                        } else {
                            "End of Queue • Tap to explore Up Next"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = secondaryColor.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        painter = painterResource(R.drawable.apple_queue),
                        contentDescription = "Queue",
                        tint = secondaryColor.copy(alpha = 0.8f),
                        modifier = Modifier.size(14.dp),
                    )
                }
            } else {
                // Repeat items infinitely in the LazyRow for seamless endless autonomous scrolling
                val loopMultiplier = if (upcomingTracks.size == 1) 4 else 50
                val virtualCount = upcomingTracks.size * loopMultiplier

                LazyRow(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(
                        count = virtualCount,
                        key = { index -> "${upcomingTracks[index % upcomingTracks.size].id}_$index" },
                    ) { index ->
                        val track = upcomingTracks[index % upcomingTracks.size]
                        UpcomingTrackPillItem(
                            track = track,
                            primaryColor = primaryColor,
                            secondaryColor = secondaryColor,
                            clickable = !isListenTogetherGuest,
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                runCatching {
                                    playerConnection.player.seekToDefaultPosition(track.windowIndex)
                                    playerConnection.player.playWhenReady = true
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UpcomingTrackPillItem(
    track: UpcomingTickerTrack,
    primaryColor: Color,
    secondaryColor: Color,
    clickable: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(0.6.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(15.dp))
            .clickable(
                enabled = clickable,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(start = 3.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (!track.thumbnailUrl.isNullOrBlank()) {
            AsyncImage(
                model = track.thumbnailUrl.resize(96, 96),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .border(0.6.dp, Color.White.copy(alpha = 0.28f), CircleShape),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(primaryColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${track.queuePosition}",
                    color = primaryColor,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Text(
            text = track.title,
            color = primaryColor,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )

        if (track.artist.isNotBlank()) {
            Text(
                text = "· ${track.artist}",
                color = secondaryColor.copy(alpha = 0.78f),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
            )
        }
    }
}
