/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */
package com.beatwave.music.ui.component

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.beatwave.music.LocalPlayerAwareWindowInsets

/**
 * Apple-grade Crystal Liquid Glass floating overlay menu host matching the app's
 * bottom navigation bar (`FloatingTabBar` / `liquidGlass`).
 *
 * Samples the live sibling backdrop (`LocalAppBackdrop`) with real hardware blur,
 * vibrancy, lens refraction, vertical crystal sheen, and specular rim highlight,
 * while guaranteeing crisp text/icon legibility in both dark and light themes.
 */
@Composable
fun OverlayMenu(
    state: MenuState,
    modifier: Modifier = Modifier,
    background: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    val focusManager = LocalFocusManager.current
    val glassConfig = LocalGlassEffectConfig.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val useLiveGlass = glassConfig.isEnabledFor(GlassComponent.NAV_BAR) &&
        isGlassAllowed() &&
        LocalAppBackdrop.current != null

    fun dismiss() {
        focusManager.clearFocus()
        state.isVisible = false
    }

    AnimatedVisibility(
        visible = state.isVisible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (isDark) ScrimColorDark else ScrimColorLight)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = ::dismiss,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            BackHandler(onBack = ::dismiss)

            AnimatedVisibility(
                visible = state.isVisible,
                enter = slideInVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    initialOffsetY = { it },
                ) + fadeIn(),
                exit = slideOutVertically(
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    targetOffsetY = { it },
                ) + fadeOut(),
            ) {
                val menuShape = RoundedCornerShape(30.dp)
                val menuGlassConfig = remember(glassConfig, isDark) {
                    glassConfig.copy(
                        surfaceTintColor = if (isDark) Color(0xFF10131C) else Color(0xFFF6F8FC),
                        surfaceOpacity = if (isDark) 0.64f else 0.72f,
                        highlightOpacity = (glassConfig.highlightOpacity).coerceAtLeast(0.50f),
                    )
                }

                val glassSurfaceModifier = if (useLiveGlass) {
                    Modifier.liquidGlass(
                        config = menuGlassConfig,
                        shape = menuShape,
                        applyEdgeEffects = true,
                        blurRadiusDp = (glassConfig.blurRadius * 4.5f).coerceIn(14f, 28f),
                        highlightAlpha = 0.52f,
                    )
                } else {
                    Modifier
                        .clip(menuShape)
                        .background(
                            brush = if (isDark) {
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF1A1E2B).copy(alpha = 0.90f),
                                        Color(0xFF0F121B).copy(alpha = 0.95f),
                                    ),
                                )
                            } else {
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFFFCFDFF).copy(alpha = 0.92f),
                                        Color(0xFFEFF3FA).copy(alpha = 0.96f),
                                    ),
                                )
                            },
                            shape = menuShape,
                        )
                }

                val sheenBrush = if (isDark) {
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.14f),
                            Color.White.copy(alpha = 0.03f),
                            Color.Black.copy(alpha = 0.14f),
                        ),
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.45f),
                            Color.White.copy(alpha = 0.12f),
                            Color.Transparent,
                        ),
                    )
                }

                val rimBrush = if (isDark) {
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.48f),
                            Color.White.copy(alpha = 0.14f),
                            Color.White.copy(alpha = 0.30f),
                        ),
                    )
                } else {
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.92f),
                            Color.Black.copy(alpha = 0.09f),
                            Color.White.copy(alpha = 0.72f),
                        ),
                    )
                }

                val contentColor = if (isDark) Color.White else Color(0xFF12141A)

                Column(
                    modifier = Modifier
                        .windowInsetsPadding(LocalPlayerAwareWindowInsets.current)
                        .imePadding()
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .widthIn(max = MenuMaxWidth)
                        .fillMaxWidth()
                        .then(glassSurfaceModifier)
                        .clip(menuShape)
                        .background(sheenBrush)
                        .border(width = 1.dp, brush = rimBrush, shape = menuShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        )
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    // Apple-grade glass grabber pill
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(top = 2.dp, bottom = 10.dp)
                            .size(width = 40.dp, height = 4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (isDark) Color.White.copy(alpha = 0.32f)
                                else Color.Black.copy(alpha = 0.18f),
                            ),
                    )

                    CompositionLocalProvider(
                        LocalAppleGlassMenu provides true,
                        LocalContentColor provides contentColor,
                    ) {
                        state.content(this@Column)
                    }
                }
            }
        }
    }
}

private val ScrimColorDark = Color.Black.copy(alpha = 0.46f)
private val ScrimColorLight = Color.Black.copy(alpha = 0.32f)
private val MenuMaxWidth = 560.dp
