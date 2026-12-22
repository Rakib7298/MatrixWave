/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.ui.component

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/**
 * Set to true by [OverlayMenu] and [BottomSheetMenu] so menu groups and action grids
 * adopt the unified Apple-grade translucent crystal liquid glass surface matching the
 * bottom navigation bar.
 */
val LocalAppleGlassMenu = compositionLocalOf { false }

@Composable
fun Material3MenuGroup(
    items: List<Material3MenuItemData>
) {
    val appleGlass = LocalAppleGlassMenu.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (appleGlass) 3.dp else 4.dp)
    ) {
        items.forEachIndexed { index, item ->
            val outerRadius = if (appleGlass) 22.dp else 24.dp
            val innerRadius = if (appleGlass) 7.dp else 6.dp
            val shape = when {
                items.size == 1 -> RoundedCornerShape(outerRadius)
                index == 0 -> RoundedCornerShape(
                    topStart = outerRadius,
                    topEnd = outerRadius,
                    bottomStart = innerRadius,
                    bottomEnd = innerRadius,
                )
                index == items.size - 1 -> RoundedCornerShape(
                    topStart = innerRadius,
                    topEnd = innerRadius,
                    bottomStart = outerRadius,
                    bottomEnd = outerRadius,
                )
                else -> RoundedCornerShape(innerRadius)
            }

            val defaultColors = if (appleGlass) {
                CardDefaults.cardColors(
                    containerColor = if (isDark) {
                        Color.White.copy(alpha = 0.085f)
                    } else {
                        Color.White.copy(alpha = 0.68f)
                    },
                    contentColor = if (isDark) Color.White else Color(0xFF12141A),
                )
            } else {
                CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                )
            }

            val glassBorder = if (appleGlass && item.cardColors == null) {
                BorderStroke(
                    width = 0.75.dp,
                    brush = if (isDark) {
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.24f),
                                Color.White.copy(alpha = 0.07f),
                                Color.White.copy(alpha = 0.16f),
                            ),
                        )
                    } else {
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.90f),
                                Color.Black.copy(alpha = 0.06f),
                                Color.White.copy(alpha = 0.72f),
                            ),
                        )
                    },
                )
            } else {
                null
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(),
                shape = shape,
                colors = item.cardColors ?: defaultColors,
                border = glassBorder,
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Material3MenuItemRow(item = item)
            }
        }
    }
}

@Composable
private fun Material3MenuItemRow(
    item: Material3MenuItemData
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                enabled = item.onClick != null,
                onClick = { item.onClick?.invoke() }
            )
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item.icon?.let { icon ->
            icon()
            Spacer(modifier = Modifier.width(16.dp))
        }

        Column(
            modifier = Modifier.weight(1f)
        ) {
            ProvideTextStyle(MaterialTheme.typography.titleMedium) {
                item.title()
            }

            item.description?.let { desc ->
                Spacer(modifier = Modifier.height(2.dp))
                ProvideTextStyle(
                    MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    desc()
                }
            }
        }
        item.trailingContent?.let { trailing ->
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

data class Material3MenuItemData(
    val icon: (@Composable () -> Unit)? = null,
    val title: @Composable () -> Unit,
    val description: (@Composable () -> Unit)? = null,
    val onClick: (() -> Unit)? = null,
    val cardColors: CardColors? = null,
    val trailingContent: (@Composable () -> Unit)? = null
)
