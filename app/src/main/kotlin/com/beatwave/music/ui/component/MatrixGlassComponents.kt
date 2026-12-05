/**
 * Matrix Wave (BeatWave Derivative) (C) 2026
 * Licensed under GPL-3.0 | Built atop BeatWave's Kyant0/backdrop Liquid Glass engine
 */

package com.beatwave.music.ui.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.beatwave.music.ui.theme.LocalMatrixPalette
import com.beatwave.music.utils.MediaSourceType

/**
 * Reusable "Super Crystal Liquid Glass" surface card that harmonizes with
 * [LocalMatrixPalette] and gracefully degrades on lower performance tiers
 * without overusing expensive multi-pass blurs.
 */
@Composable
fun MatrixGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    borderWidth: Dp = 1.dp,
    alpha: Float = 0.68f,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalMatrixPalette.current
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            palette.glassRimHighlight,
            palette.primaryAccent.copy(alpha = 0.18f),
            palette.secondaryAccent.copy(alpha = 0.30f),
        ),
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        palette.surfaceElevated.copy(alpha = alpha),
                        palette.glassSurfaceTint.copy(alpha = (alpha + 0.12f).coerceAtMost(0.92f)),
                    ),
                ),
            )
            .border(width = borderWidth, brush = borderBrush, shape = shape),
        content = content,
    )
}

/**
 * Floating circular glass playback control with accessible >= 48dp touch target.
 */
@Composable
fun MatrixFloatingControlButton(
    icon: ImageVector,
    contentDescriptionText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    iconSize: Dp = 24.dp,
    highlighted: Boolean = false,
) {
    val palette = LocalMatrixPalette.current
    val bgBrush = if (highlighted) {
        Brush.linearGradient(
            colors = listOf(
                palette.primaryAccent.copy(alpha = 0.90f),
                palette.secondaryAccent.copy(alpha = 0.78f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                palette.surfaceElevated.copy(alpha = 0.72f),
                palette.glassSurfaceTint.copy(alpha = 0.84f),
            ),
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .size(size)
            .clip(CircleShape)
            .background(bgBrush)
            .border(
                width = 1.dp,
                color = if (highlighted) Color.White.copy(alpha = 0.55f) else palette.glassRimHighlight,
                shape = CircleShape,
            )
            .semantics { contentDescription = contentDescriptionText }
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlighted) Color.White else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Ambient artwork halo layer designed to sit behind album art in the full-screen player.
 * Automatically respects [reducedMotion] and low performance tiers to save battery.
 */
@Composable
fun MatrixAlbumHalo(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = false,
) {
    val palette = LocalMatrixPalette.current
    val tier = rememberDevicePerformanceTier()
    val shouldAnimate = isPlaying && !reducedMotion && tier != DevicePerformanceTier.LOW

    val pulse = if (shouldAnimate) {
        val transition = rememberInfiniteTransition(label = "matrixAlbumHalo")
        val value by transition.animateFloat(
            initialValue = 0.72f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "haloPulse",
        )
        value
    } else {
        if (isPlaying) 0.85f else 0.55f
    }

    Box(
        modifier = modifier.background(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.haloGlowPrimary.copy(alpha = palette.haloGlowPrimary.alpha * pulse),
                    palette.haloGlowSecondary.copy(alpha = palette.haloGlowSecondary.alpha * pulse),
                    Color.Transparent,
                ),
            ),
            shape = CircleShape,
        ),
    )
}

/**
 * Unambiguous badge separating on-device local files, verified offline downloads,
 * temporary cached audio, and online-only tracks.
 */
@Composable
fun MediaSourceBadge(
    sourceType: MediaSourceType,
    modifier: Modifier = Modifier,
    isOffline: Boolean = false,
) {
    val palette = LocalMatrixPalette.current
    val (label, accent) = when (sourceType) {
        MediaSourceType.LOCAL_FILE -> "Local" to Color(0xFF34D399)
        MediaSourceType.OFFLINE_DOWNLOAD -> "Downloaded" to Color(0xFF38BDF8)
        MediaSourceType.CACHED -> "Cached" to Color(0xFFFBBF24)
        MediaSourceType.ONLINE_ONLY -> {
            if (isOffline) "Online (Offline)" to Color(0xFFF87171)
            else "Online" to palette.primaryAccent
        }
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.50f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            Text(
                text = label,
                color = accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}
