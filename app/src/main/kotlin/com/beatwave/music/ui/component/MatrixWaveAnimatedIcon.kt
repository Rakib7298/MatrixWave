/**
 * Matrix Wave — Animated Liquid Glass App Icon (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated version of the Matrix Wave liquid-glass purple play-wave icon.
 *
 * Renders the deep violet glossy squircle, soft continuously undulating insider neon
 * cyan-to-magenta wave with vertical equalizer columns, and the refractive translucent
 * glass play triangle overlaid on top so the glowing wave glides softly behind it.
 */
@Composable
fun MatrixWaveAnimatedIcon(
    modifier: Modifier = Modifier,
    animate: Boolean = true,
) {
    val transition = rememberInfiniteTransition(label = "matrixWaveIconTransition")
    val primaryPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhasePrimary",
    )
    val secondaryPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhaseSecondary",
    )
    val shimmerPulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glassShimmerPulse",
    )

    val phaseA = if (animate) primaryPhase else 0.55f
    val phaseB = if (animate) secondaryPhase else 1.2f
    val pulse = if (animate) shimmerPulse else 0.5f

    val shape = RoundedCornerShape(percent = 24)
    Box(
        modifier = modifier
            .shadow(
                elevation = 24.dp,
                shape = shape,
                ambientColor = Color(0xFF7C3AED),
                spotColor = Color(0xFF38BDF8),
            )
            .clip(shape),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val corner = CornerRadius(w * 0.24f, h * 0.24f)

            // 1. Deep glossy violet-indigo squircle interior
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF2B0A57),
                        Color(0xFF140533),
                        Color(0xFF0A031D),
                        Color(0xFF1F0A4A),
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h),
                ),
                cornerRadius = corner,
            )

            // Subtle upper-left violet sheen & lower-right cyan/purple bloom
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF9333EA).copy(alpha = 0.34f + 0.08f * pulse),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.16f, h * 0.16f),
                    radius = w * 0.52f,
                ),
                radius = w * 0.52f,
                center = Offset(w * 0.16f, h * 0.16f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF38BDF8).copy(alpha = 0.22f + 0.06f * (1f - pulse)),
                        Color(0xFF7C3AED).copy(alpha = 0.12f),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.55f, h * 0.66f),
                    radius = w * 0.60f,
                ),
                radius = w * 0.60f,
                center = Offset(w * 0.55f, h * 0.66f),
            )

            // Helper: soft moving insider wave curve y(xNorm)
            fun waveY(xNorm: Float, phaseShift: Float = 0f, ampScale: Float = 1f): Float {
                val baseY = h * 0.54f
                val main = sin(xNorm * 2.0 * PI - phaseA + phaseShift).toFloat() * (h * 0.085f * ampScale)
                val harmonic = cos(xNorm * 3.2 * PI + phaseB * 0.85f + phaseShift).toFloat() * (h * 0.032f * ampScale)
                val breath = sin(xNorm * PI).toFloat() * (h * 0.025f * (0.5f + 0.5f * pulse))
                return baseY - main - harmonic - breath
            }

            // 2. Soft moving neon gradient fill & vertical equalizer bars beneath wave
            val fillPath = Path().apply {
                moveTo(0f, h)
                val steps = 48
                for (i in 0..steps) {
                    val nx = i.toFloat() / steps
                    lineTo(nx * w, waveY(nx))
                }
                lineTo(w, h)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF38BDF8).copy(alpha = 0.34f),
                        Color(0xFF7C3AED).copy(alpha = 0.26f),
                        Color(0xFF2E1065).copy(alpha = 0.18f),
                        Color(0xFF0E0424).copy(alpha = 0.05f),
                    ),
                    startY = h * 0.40f,
                    endY = h,
                ),
            )

            // Crisp vertical equalizer lines rising up to the moving wave curve
            val barCount = 44
            val barStroke = (w / 115f).coerceAtLeast(1.1f)
            for (i in 1 until barCount) {
                val nx = i.toFloat() / barCount
                val x = nx * w
                val topY = waveY(nx) + h * 0.01f
                // Blend hue along x from electric cyan -> neon violet -> magenta -> cyan
                val colorWave = 0.5f + 0.5f * sin(nx * 2.4f * PI.toFloat() - phaseA * 0.5f)
                val barTopColor = Color(
                    red = 0.24f + 0.58f * colorWave,
                    green = 0.78f - 0.42f * colorWave,
                    blue = 1.0f,
                    alpha = 0.68f,
                )
                val barMidColor = Color(
                    red = 0.42f + 0.25f * colorWave,
                    green = 0.32f,
                    blue = 0.96f,
                    alpha = 0.38f,
                )
                drawLine(
                    brush = Brush.verticalGradient(
                        colors = listOf(barTopColor, barMidColor, Color.Transparent),
                        startY = topY,
                        endY = h * 0.96f,
                    ),
                    start = Offset(x, topY),
                    end = Offset(x, h * 0.96f),
                    strokeWidth = barStroke,
                    cap = StrokeCap.Round,
                )
            }

            // 3. Secondary soft echo glass wave behind main crest
            val echoPath = Path()
            val curveSteps = 64
            for (i in 0..curveSteps) {
                val nx = i.toFloat() / curveSteps
                val x = nx * w
                val y = waveY(nx, phaseShift = 0.7f, ampScale = 0.72f) + h * 0.016f
                if (i == 0) echoPath.moveTo(x, y) else echoPath.lineTo(x, y)
            }
            drawPath(
                path = echoPath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF38BDF8).copy(alpha = 0.38f),
                        Color(0xFFD946EF).copy(alpha = 0.45f),
                        Color(0xFF60A5FA).copy(alpha = 0.38f),
                    ),
                ),
                style = Stroke(width = w * 0.022f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            // 4. Primary glowing neon insider wave crest (bloom + bright specular core)
            val wavePath = Path()
            for (i in 0..curveSteps) {
                val nx = i.toFloat() / curveSteps
                val x = nx * w
                val y = waveY(nx)
                if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
            }
            // Outer neon halo
            drawPath(
                path = wavePath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF38BDF8).copy(alpha = 0.45f),
                        Color(0xFFA855F7).copy(alpha = 0.55f),
                        Color(0xFFE879F9).copy(alpha = 0.55f),
                        Color(0xFF38BDF8).copy(alpha = 0.45f),
                    ),
                ),
                style = Stroke(width = w * 0.048f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            // Crisp glowing neon core
            drawPath(
                path = wavePath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF7DD3FC),
                        Color(0xFFE0F2FE),
                        Color(0xFFF0ABFC),
                        Color(0xFF93C5FD),
                        Color(0xFF7DD3FC),
                    ),
                ),
                style = Stroke(width = w * 0.017f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            // 5. Refractive Glossy Transparent Glass Play Triangle overlaid on top
            drawRefractivePlayTriangle(w = w, h = h, pulse = pulse)

            // 6. Outer Liquid Glass Squircle Specular Bevel & Rim Reflections
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFE879F9).copy(alpha = 0.72f),
                        Color(0xFF818CF8).copy(alpha = 0.45f),
                        Color(0xFF7DD3FC).copy(alpha = 0.78f),
                        Color(0xFF6366F1).copy(alpha = 0.45f),
                        Color(0xFFC084FC).copy(alpha = 0.70f),
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h),
                ),
                topLeft = Offset(w * 0.016f, h * 0.016f),
                size = Size(w * 0.968f, h * 0.968f),
                cornerRadius = CornerRadius(w * 0.228f, h * 0.228f),
                style = Stroke(width = w * 0.028f),
            )
            // Inner razor-thin glass highlight
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.34f),
                        Color.Transparent,
                        Color(0xFF7DD3FC).copy(alpha = 0.26f),
                    ),
                ),
                topLeft = Offset(w * 0.042f, h * 0.042f),
                size = Size(w * 0.916f, h * 0.916f),
                cornerRadius = CornerRadius(w * 0.205f, h * 0.205f),
                style = Stroke(width = w * 0.010f),
            )
        }
    }
}

private fun DrawScope.drawRefractivePlayTriangle(
    w: Float,
    h: Float,
    pulse: Float,
) {
    // Rounded play triangle matching Reference Image 1's glossy glass play emblem
    val leftX = w * 0.305f
    val topY = h * 0.205f
    val bottomY = h * 0.795f
    val rightX = w * 0.815f
    val midY = h * 0.50f
    val r = w * 0.072f

    // Compute smooth quadratic-rounded triangle path
    val pTop = Offset(leftX, topY)
    val pBot = Offset(leftX, bottomY)
    val pRight = Offset(rightX, midY)

    fun moveAlong(from: Offset, to: Offset, dist: Float): Offset {
        val dx = to.x - from.x
        val dy = to.y - from.y
        val len = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
        return Offset(from.x + dx / len * dist, from.y + dy / len * dist)
    }

    val topStart = moveAlong(pTop, pBot, r)
    val topEnd = moveAlong(pTop, pRight, r)
    val rightStart = moveAlong(pRight, pTop, r)
    val rightEnd = moveAlong(pRight, pBot, r)
    val botStart = moveAlong(pBot, pRight, r)
    val botEnd = moveAlong(pBot, pTop, r)

    val trianglePath = Path().apply {
        moveTo(topEnd.x, topEnd.y)
        lineTo(rightStart.x, rightStart.y)
        quadraticTo(pRight.x, pRight.y, rightEnd.x, rightEnd.y)
        lineTo(botStart.x, botStart.y)
        quadraticTo(pBot.x, pBot.y, botEnd.x, botEnd.y)
        lineTo(topStart.x, topStart.y)
        quadraticTo(pTop.x, pTop.y, topEnd.x, topEnd.y)
        close()
    }

    // Translucent smoky-glass fill letting the moving neon wave shine through
    drawPath(
        path = trianglePath,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF4C1D95).copy(alpha = 0.26f),
                Color(0xFF1E1B4B).copy(alpha = 0.16f),
                Color(0xFF38BDF8).copy(alpha = 0.18f + 0.06f * pulse),
            ),
            start = pTop,
            end = pRight,
        ),
    )

    // Soft outer glass bevel glow
    drawPath(
        path = trianglePath,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFC4B5FD).copy(alpha = 0.45f),
                Color(0xFF38BDF8).copy(alpha = 0.42f),
                Color(0xFFE879F9).copy(alpha = 0.46f),
            ),
            start = Offset(leftX, topY),
            end = Offset(rightX, bottomY),
        ),
        style = Stroke(width = w * 0.044f, join = StrokeJoin.Round, cap = StrokeCap.Round),
    )

    // Crisp glossy liquid-glass edge highlight
    drawPath(
        path = trianglePath,
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.90f),
                Color(0xFFC4B5FD).copy(alpha = 0.72f),
                Color(0xFF7DD3FC).copy(alpha = 0.92f),
                Color(0xFFE879F9).copy(alpha = 0.78f),
                Color.White.copy(alpha = 0.85f),
            ),
            start = Offset(leftX, topY),
            end = Offset(rightX, bottomY),
        ),
        style = Stroke(width = w * 0.017f, join = StrokeJoin.Round, cap = StrokeCap.Round),
    )
}
