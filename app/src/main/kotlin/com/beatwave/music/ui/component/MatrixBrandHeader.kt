/**
 * Matrix Wave Player — Shared Home & Video/IPTV Brand Header Component (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.beatwave.music.constants.AppBarHeight
import com.beatwave.music.ui.theme.LocalAccentTextColor
import com.beatwave.music.ui.theme.rememberBrandFontFamily

/**
 * Reusable Matrix Wave Player two-tone Home wordmark.
 * Shared verbatim by MainActivity's Home TopAppBar and Video/IPTV's GlassTopBar
 * so Home, Video, and IPTV headers share identical typography, weight, spacing,
 * and visual identity.
 */
@Composable
fun MatrixHomeBrandWordmark(
    modifier: Modifier = Modifier,
    sectionBadge: String? = null,
    primaryTextColor: Color = LocalAccentTextColor.current,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    showPlayerSuffix: Boolean = true,
) {
    val brandFont = rememberBrandFontFamily()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Matrix ",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = brandFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 23.sp,
                    letterSpacing = (-0.3).sp,
                ),
                color = primaryTextColor,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = "Wave",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = brandFont,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 23.sp,
                    letterSpacing = (-0.3).sp,
                ),
                color = accentColor,
                maxLines = 1,
                softWrap = false,
            )
            if (showPlayerSuffix && sectionBadge == null) {
                Text(
                    text = " Player",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = brandFont,
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp,
                        letterSpacing = 0.sp,
                    ),
                    color = primaryTextColor.copy(alpha = 0.72f),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        if (!sectionBadge.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(accentColor.copy(alpha = 0.16f))
                    .border(
                        width = 0.75.dp,
                        color = accentColor.copy(alpha = 0.36f),
                        shape = RoundedCornerShape(999.dp),
                    )
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    text = sectionBadge,
                    color = accentColor,
                    fontSize = 11.sp,
                    fontFamily = brandFont,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.3.sp,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/**
 * Full-bleed 5-stop Home top-bar vertical gradient scrim painted from y = 0 behind
 * the status bar, ensuring smooth separation without hard edges or clipped margins.
 */
@Composable
fun MatrixHomeTopBarScrim(
    modifier: Modifier = Modifier,
    height: Dp = AppBarHeight * 1.9f,
    alpha: Float = 1f,
) {
    val scrimColor = rememberAppBackgroundTint(MaterialTheme.colorScheme.background)
    if (alpha > 0.01f) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .graphicsLayer { this.alpha = alpha }
                .background(
                    Brush.verticalGradient(
                        0f to scrimColor.copy(alpha = 0.82f),
                        0.42f to scrimColor.copy(alpha = 0.70f),
                        0.68f to scrimColor.copy(alpha = 0.38f),
                        0.86f to scrimColor.copy(alpha = 0.14f),
                        1f to Color.Transparent,
                    ),
                ),
        )
    }
}
