/**
 * Matrix Wave (BeatWave Derivative) (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.component.visualizer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.beatwave.music.playback.audio.MatrixVisualizerBus
import com.beatwave.music.playback.audio.VisualizerFrame
import com.beatwave.music.ui.theme.LocalMatrixPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 10 distinct real-audio visualizer styles driven exclusively by live PCM FFT / waveform
 * frames from [MatrixVisualizerBus]. Never fakes audio energy when paused or silent.
 */
enum class MatrixVisualizerStyle(val displayName: String) {
    NEON_BARS("Neon Bars"),
    MIRROR_WAVE("Mirror Wave"),
    RADIAL_HALO("Radial Halo"),
    CRYSTAL_WAVEFORM("Crystal Wave"),
    LIQUID_ORB("Liquid Orb"),
    MATRIX_DOTS("Matrix Dots"),
    FREQUENCY_RINGS("Freq Rings"),
    SPECTRUM_ARC("Spectrum Arc"),
    AURORA_RIBBONS("Aurora Ribbons"),
    DUAL_VU_METERS("Dual VU"),
    ;

    companion object {
        fun fromNameOrDefault(raw: String?): MatrixVisualizerStyle =
            entries.firstOrNull { it.name == raw } ?: NEON_BARS
    }
}

@Composable
fun MatrixAudioVisualizer(
    style: MatrixVisualizerStyle,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    dynamicColors: List<Color> = emptyList(),
) {
    val palette = LocalMatrixPalette.current
    val baseDynamic = dynamicColors.firstOrNull()
    val secondaryDynamic = dynamicColors.getOrNull(1)
    val primary = if (baseDynamic != null) {
        lerp(baseDynamic, Color.White, 0.36f)
    } else {
        palette.primaryAccent
    }
    val secondary = if (baseDynamic != null) {
        lerp(secondaryDynamic ?: baseDynamic, Color.White, 0.58f)
    } else {
        palette.secondaryAccent
    }
    val tertiary = if (baseDynamic != null) {
        lerp(baseDynamic, Color.White, 0.20f)
    } else {
        palette.visualizerColors.getOrElse(2) { primary.copy(alpha = 0.75f) }
    }

    // Acquire real PCM FFT stream ONLY while this visualizer is active in composition.
    DisposableEffect(Unit) {
        MatrixVisualizerBus.acquire()
        onDispose { MatrixVisualizerBus.release() }
    }

    val liveFrame by MatrixVisualizerBus.frames.collectAsState()
    val frame = if (isPlaying) liveFrame else VisualizerFrame.SILENT
    val peakCaps = remember(style) { FloatArray(VisualizerFrame.BAND_COUNT) }

    Canvas(modifier = modifier.fillMaxSize()) {
        // Subtle audio-reactive wave light reflection cast across the glass surface
        val energy = ((frame.bassEnergy * 0.55f) + (frame.midEnergy * 0.30f) + (frame.trebleEnergy * 0.15f))
            .coerceIn(0f, 1f)
        if (energy > 0.01f) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primary.copy(alpha = 0.10f + energy * 0.24f),
                        secondary.copy(alpha = 0.04f + energy * 0.10f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                    radius = size.width * (0.48f + energy * 0.22f),
                ),
            )
            // Top & bottom glass edge light bounce reflecting the live wave
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(
                        Color.Transparent,
                        secondary.copy(alpha = 0.14f + energy * 0.38f),
                        Color.White.copy(alpha = 0.16f + energy * 0.35f),
                        primary.copy(alpha = 0.14f + energy * 0.38f),
                        Color.Transparent,
                    ),
                ),
                start = Offset(size.width * 0.06f, 1f),
                end = Offset(size.width * 0.94f, 1f),
                strokeWidth = 1.6f,
                cap = StrokeCap.Round,
            )
        }

        when (style) {
            MatrixVisualizerStyle.NEON_BARS -> drawNeonBars(frame, peakCaps, primary, secondary)
            MatrixVisualizerStyle.MIRROR_WAVE -> drawMirrorWave(frame, primary, secondary)
            MatrixVisualizerStyle.RADIAL_HALO -> drawRadialHalo(frame, primary, secondary, tertiary)
            MatrixVisualizerStyle.CRYSTAL_WAVEFORM -> drawCrystalWaveform(frame, primary, secondary)
            MatrixVisualizerStyle.LIQUID_ORB -> drawLiquidOrb(frame, primary, secondary, tertiary)
            MatrixVisualizerStyle.MATRIX_DOTS -> drawMatrixDots(frame, primary, secondary)
            MatrixVisualizerStyle.FREQUENCY_RINGS -> drawFrequencyRings(frame, primary, secondary, tertiary)
            MatrixVisualizerStyle.SPECTRUM_ARC -> drawSpectrumArc(frame, primary, secondary)
            MatrixVisualizerStyle.AURORA_RIBBONS -> drawAuroraRibbons(frame, primary, secondary, tertiary)
            MatrixVisualizerStyle.DUAL_VU_METERS -> drawDualVuMeters(frame, primary, secondary)
        }
    }
}

private fun DrawScope.drawNeonBars(
    frame: VisualizerFrame,
    peakCaps: FloatArray,
    primary: Color,
    secondary: Color,
) {
    val count = frame.bands.size
    val gap = size.width * 0.012f
    val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
    val brush = Brush.verticalGradient(colors = listOf(secondary, primary, primary.copy(alpha = 0.25f)))

    for (i in 0 until count) {
        val level = frame.bands[i].coerceIn(0f, 1f)
        peakCaps[i] = if (level >= peakCaps[i]) level else (peakCaps[i] - 0.018f).coerceAtLeast(0f)

        val x = i * (barWidth + gap)
        val barH = (level * size.height * 0.90f).coerceAtLeast(3f)
        drawRoundRect(
            brush = brush,
            topLeft = Offset(x, size.height - barH),
            size = Size(barWidth, barH),
            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
        )

        val capY = size.height - (peakCaps[i] * size.height * 0.92f).coerceAtLeast(4f)
        drawRoundRect(
            color = Color.White.copy(alpha = 0.85f),
            topLeft = Offset(x, (capY - 3f).coerceAtLeast(0f)),
            size = Size(barWidth, 3f),
            cornerRadius = CornerRadius(1.5f, 1.5f),
        )
    }
}

private fun DrawScope.drawMirrorWave(
    frame: VisualizerFrame,
    primary: Color,
    secondary: Color,
) {
    val count = frame.bands.size
    val gap = size.width * 0.012f
    val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
    val centerY = size.height / 2f
    val brush = Brush.verticalGradient(colors = listOf(secondary, primary, secondary))

    for (i in 0 until count) {
        val halfH = (frame.bands[i].coerceIn(0f, 1f) * centerY * 0.92f).coerceAtLeast(2f)
        val x = i * (barWidth + gap)
        drawRoundRect(
            brush = brush,
            topLeft = Offset(x, centerY - halfH),
            size = Size(barWidth, halfH * 2f),
            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
        )
    }
}

private fun DrawScope.drawRadialHalo(
    frame: VisualizerFrame,
    primary: Color,
    secondary: Color,
    tertiary: Color,
) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val baseRadius = min(size.width, size.height) * 0.26f
    val maxBar = min(size.width, size.height) * 0.22f
    val count = frame.bands.size

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                primary.copy(alpha = 0.28f + frame.bassEnergy * 0.25f),
                tertiary.copy(alpha = 0.12f),
                Color.Transparent,
            ),
            center = center,
            radius = baseRadius + maxBar,
        ),
        center = center,
        radius = baseRadius + maxBar,
    )

    for (i in 0 until count) {
        val angle = (2.0 * PI * i / count) - PI / 2.0
        val len = 6f + frame.bands[i].coerceIn(0f, 1f) * maxBar
        val start = Offset(
            x = center.x + (cos(angle) * baseRadius).toFloat(),
            y = center.y + (sin(angle) * baseRadius).toFloat(),
        )
        val end = Offset(
            x = center.x + (cos(angle) * (baseRadius + len)).toFloat(),
            y = center.y + (sin(angle) * (baseRadius + len)).toFloat(),
        )
        val color = if (i % 2 == 0) primary else secondary
        drawLine(color = color, start = start, end = end, strokeWidth = 4.5f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawCrystalWaveform(
    frame: VisualizerFrame,
    primary: Color,
    secondary: Color,
) {
    val samples = frame.waveform
    if (samples.isEmpty()) return
    val centerY = size.height / 2f
    val stepX = size.width / (samples.size - 1).coerceAtLeast(1)
    val energy = ((frame.bassEnergy * 0.6f) + (frame.midEnergy * 0.4f)).coerceIn(0f, 1f)

    // Smooth quadratic Bezier primary waveform
    val wavePath = Path()
    val fillPath = Path()
    val mirrorPath = Path()

    var prevX = 0f
    var prevY = centerY - samples[0].coerceIn(-1f, 1f) * (centerY * 0.84f)
    var prevMirrorY = centerY + (samples[0].coerceIn(-1f, 1f) * (centerY * 0.42f))
    wavePath.moveTo(prevX, prevY)
    mirrorPath.moveTo(prevX, prevMirrorY)
    fillPath.moveTo(0f, centerY)
    fillPath.lineTo(prevX, prevY)

    for (i in 1 until samples.size) {
        val x = i * stepX
        val y = centerY - samples[i].coerceIn(-1f, 1f) * (centerY * 0.84f)
        val mirrorY = centerY + samples[i].coerceIn(-1f, 1f) * (centerY * 0.42f)
        val midX = (prevX + x) * 0.5f
        val midY = (prevY + y) * 0.5f
        val midMirrorY = (prevMirrorY + mirrorY) * 0.5f
        wavePath.quadraticTo(prevX, prevY, midX, midY)
        mirrorPath.quadraticTo(prevX, prevMirrorY, midX, midMirrorY)
        fillPath.quadraticTo(prevX, prevY, midX, midY)
        prevX = x
        prevY = y
        prevMirrorY = mirrorY
    }
    wavePath.lineTo(prevX, prevY)
    mirrorPath.lineTo(prevX, prevMirrorY)
    fillPath.lineTo(prevX, prevY)
    fillPath.lineTo(size.width, centerY)
    fillPath.close()

    // Soft glass reflection fill beneath the wave
    drawPath(
        path = fillPath,
        brush = Brush.verticalGradient(
            colors = listOf(
                secondary.copy(alpha = 0.22f + energy * 0.16f),
                primary.copy(alpha = 0.06f),
                Color.Transparent,
            ),
        ),
    )

    // Subtle secondary harmonic mirror reflection inside the liquid glass
    drawPath(
        path = mirrorPath,
        brush = Brush.horizontalGradient(
            listOf(
                Color.Transparent,
                primary.copy(alpha = 0.26f + energy * 0.18f),
                secondary.copy(alpha = 0.30f + energy * 0.18f),
                Color.Transparent,
            ),
        ),
        style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    // Wide luminous wave aura
    drawPath(
        path = wavePath,
        brush = Brush.horizontalGradient(
            listOf(
                primary.copy(alpha = 0.24f + energy * 0.22f),
                secondary.copy(alpha = 0.42f + energy * 0.28f),
                Color.White.copy(alpha = 0.36f + energy * 0.26f),
                primary.copy(alpha = 0.24f + energy * 0.22f),
            ),
        ),
        style = Stroke(width = 11f + energy * 4f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    // Crisp luminous liquid-glass filament core
    drawPath(
        path = wavePath,
        brush = Brush.horizontalGradient(
            listOf(
                primary.copy(alpha = 0.88f),
                Color.White.copy(alpha = 0.96f),
                secondary.copy(alpha = 0.94f),
                Color.White.copy(alpha = 0.92f),
            ),
        ),
        style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

private fun DrawScope.drawLiquidOrb(
    frame: VisualizerFrame,
    primary: Color,
    secondary: Color,
    tertiary: Color,
) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val maxR = min(size.width, size.height) * 0.44f
    val outerR = maxR * (0.55f + frame.bassEnergy * 0.42f)
    val midR = maxR * (0.38f + frame.midEnergy * 0.35f)
    val coreR = maxR * (0.22f + frame.trebleEnergy * 0.25f)

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(primary.copy(alpha = 0.45f), tertiary.copy(alpha = 0.20f), Color.Transparent),
            center = center,
            radius = outerR,
        ),
        center = center,
        radius = outerR,
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(secondary.copy(alpha = 0.72f), primary.copy(alpha = 0.30f), Color.Transparent),
            center = center,
            radius = midR,
        ),
        center = center,
        radius = midR,
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.75f),
        center = center,
        radius = coreR,
        style = Stroke(width = 2.5f),
    )
}

private fun DrawScope.drawMatrixDots(
    frame: VisualizerFrame,
    primary: Color,
    secondary: Color,
) {
    val cols = 16
    val rows = 10
    val cellW = size.width / cols
    val cellH = size.height / rows
    val dotR = (min(cellW, cellH) * 0.30f).coerceAtLeast(2f)

    for (c in 0 until cols) {
        val bandVal = (frame.bands[c * 2] + frame.bands[c * 2 + 1]) * 0.5f
        val litRows = (bandVal * rows).toInt().coerceIn(0, rows)
        for (r in 0 until rows) {
            val isLit = r < litRows
            val cx = c * cellW + cellW / 2f
            val cy = size.height - (r * cellH + cellH / 2f)
            val color = when {
                !isLit -> Color.White.copy(alpha = 0.08f)
                r >= rows - 2 -> Color.White.copy(alpha = 0.92f)
                r >= rows / 2 -> secondary
                else -> primary
            }
            drawCircle(color = color, radius = dotR, center = Offset(cx, cy))
        }
    }
}

private fun DrawScope.drawFrequencyRings(
    frame: VisualizerFrame,
    primary: Color,
    secondary: Color,
    tertiary: Color,
) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val maxR = min(size.width, size.height) * 0.45f
    val specs = listOf(
        Triple(0.32f + frame.bassEnergy * 0.65f, primary, 6f),
        Triple(0.24f + frame.midEnergy * 0.55f, secondary, 4.5f),
        Triple(0.16f + frame.trebleEnergy * 0.48f, tertiary, 3f),
    )
    for ((fraction, color, stroke) in specs) {
        val radius = (maxR * fraction).coerceAtLeast(8f)
        drawCircle(
            color = color.copy(alpha = 0.82f),
            center = center,
            radius = radius,
            style = Stroke(width = stroke),
        )
    }
}

private fun DrawScope.drawSpectrumArc(
    frame: VisualizerFrame,
    primary: Color,
    secondary: Color,
) {
    val center = Offset(size.width / 2f, size.height * 0.92f)
    val radius = min(size.width * 0.38f, size.height * 0.55f)
    val maxLen = min(size.width, size.height) * 0.30f
    val count = frame.bands.size

    for (i in 0 until count) {
        val t = i.toFloat() / (count - 1).coerceAtLeast(1)
        val angle = PI + t * PI
        val len = 6f + frame.bands[i].coerceIn(0f, 1f) * maxLen
        val start = Offset(
            x = center.x + (cos(angle) * radius).toFloat(),
            y = center.y + (sin(angle) * radius).toFloat(),
        )
        val end = Offset(
            x = center.x + (cos(angle) * (radius + len)).toFloat(),
            y = center.y + (sin(angle) * (radius + len)).toFloat(),
        )
        val color = if (t < 0.5f) primary else secondary
        drawLine(color = color, start = start, end = end, strokeWidth = 5f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawAuroraRibbons(
    frame: VisualizerFrame,
    primary: Color,
    secondary: Color,
    tertiary: Color,
) {
    val bands = frame.bands
    val stepX = size.width / (bands.size - 1).coerceAtLeast(1)
    val layers = listOf(
        Triple(primary.copy(alpha = 0.55f), 0.85f, 0),
        Triple(secondary.copy(alpha = 0.45f), 0.65f, 3),
        Triple(tertiary.copy(alpha = 0.38f), 0.48f, 6),
    )

    for ((color, heightScale, offset) in layers) {
        val path = Path().apply {
            moveTo(0f, size.height)
            for (i in bands.indices) {
                val sample = bands[(i + offset) % bands.size].coerceIn(0f, 1f)
                val x = i * stepX
                val y = size.height - sample * size.height * heightScale - 6f
                lineTo(x, y)
            }
            lineTo(size.width, size.height)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.verticalGradient(colors = listOf(color, Color.Transparent)),
        )
    }
}

private fun DrawScope.drawDualVuMeters(
    frame: VisualizerFrame,
    primary: Color,
    secondary: Color,
) {
    val segments = 20
    val barHeight = (size.height * 0.24f).coerceAtLeast(12f)
    val leftY = size.height * 0.25f
    val rightY = size.height * 0.58f
    val gap = 4f
    val segW = ((size.width - gap * (segments - 1)) / segments).coerceAtLeast(4f)

    fun drawMeter(y: Float, level: Float, baseColor: Color) {
        val activeCount = (level.coerceIn(0f, 1f) * segments).toInt()
        for (i in 0 until segments) {
            val color = when {
                i >= activeCount -> Color.White.copy(alpha = 0.10f)
                i >= segments - 3 -> Color(0xFFF43F5E)
                i >= segments - 6 -> Color(0xFFFBBF24)
                else -> baseColor
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(i * (segW + gap), y),
                size = Size(segW, barHeight),
                cornerRadius = CornerRadius(4f, 4f),
            )
        }
    }

    drawMeter(leftY, frame.leftRms, primary)
    drawMeter(rightY, frame.rightRms, secondary)
}
