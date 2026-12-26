/**
 * Matrix Wave Player — Premium App-Theme Bottom Liquid Glass Auto-Update Panel,
 * Centered Matrix Wave Orbital Download Meter, Internal Wave-Style Download Button & OTA Diagrams (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.component

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.beatwave.music.BuildConfig
import com.beatwave.music.R
import com.beatwave.music.ui.theme.rememberGlobalAccentColors
import com.beatwave.music.vivimusic.updater.ChangelogSection
import com.beatwave.music.vivimusic.updater.MatrixAutoUpdateCoordinator
import com.beatwave.music.vivimusic.updater.MatrixAutoUpdateEngine
import com.beatwave.music.vivimusic.updater.MatrixUpdateReleaseInfo
import com.beatwave.music.vivimusic.updater.UpdateDownloadTelemetry
import com.beatwave.music.vivimusic.updater.UpdatePipelineStage
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val UpdateMint = Color(0xFF34D399)
private val UpdateRose = Color(0xFFFB7185)

/**
 * Startup / global app-theme-based bottom-style Apple-grade Liquid Glass update overlay.
 * Appears automatically on app open whenever a newer GitHub build/release is pushed.
 */
@Composable
fun MatrixAutoUpdateBottomSheet(
    release: MatrixUpdateReleaseInfo?,
    onDismiss: () -> Unit,
    onOpenFullScreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val telemetry by MatrixAutoUpdateCoordinator.telemetry.collectAsState()
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    AnimatedVisibility(
        visible = release != null,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(180)),
        modifier = modifier,
    ) {
        val activeRelease = release ?: return@AnimatedVisibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (isDark) 0.52f else 0.36f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        if (!telemetry.isDownloading) onDismiss()
                    },
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            BackHandler(enabled = !telemetry.isDownloading, onBack = onDismiss)

            AnimatedVisibility(
                visible = true,
                enter = slideInVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    initialOffsetY = { it },
                ) + fadeIn(tween(240)),
                exit = slideOutVertically(
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    targetOffsetY = { it },
                ) + fadeOut(tween(180)),
            ) {
                MatrixUpdateBottomGlassPanel(
                    release = activeRelease,
                    telemetry = telemetry,
                    isChecking = false,
                    showFullScreenButton = true,
                    onDownloadClick = {
                        MatrixAutoUpdateCoordinator.startDownload(context, activeRelease)
                    },
                    onCancelDownload = {
                        MatrixAutoUpdateCoordinator.cancelDownload(context)
                    },
                    onInstallClick = {
                        telemetry.downloadedFilePath?.let { path ->
                            MatrixAutoUpdateCoordinator.launchInstaller(context, path)
                        }
                    },
                    onDismissOrLater = {
                        MatrixAutoUpdateEngine.markTagDismissed(context, activeRelease.tag)
                        onDismiss()
                    },
                    onOpenFullScreen = onOpenFullScreen,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .heightIn(max = 680.dp),
                )
            }
        }
    }
}

/**
 * Reusable App-Theme-Based Bottom-Style Apple-Grade Liquid Glass Update Panel.
 * Used BOTH inside the startup auto-update overlay AND docked inside the full [UpdateScreen].
 */
@Composable
fun MatrixUpdateBottomGlassPanel(
    release: MatrixUpdateReleaseInfo?,
    telemetry: UpdateDownloadTelemetry,
    isChecking: Boolean,
    showFullScreenButton: Boolean,
    onDownloadClick: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallClick: () -> Unit,
    onDismissOrLater: (() -> Unit)? = null,
    onOpenFullScreen: (() -> Unit)? = null,
    onCheckAgain: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val glassConfig = LocalGlassEffectConfig.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val useLiveGlass = glassConfig.isEnabledFor(GlassComponent.NAV_BAR) &&
        isGlassAllowed() &&
        LocalAppBackdrop.current != null

    val (globalAccent, _) = rememberGlobalAccentColors()
    val primaryAccent = if (globalAccent != Color.Unspecified) globalAccent else MaterialTheme.colorScheme.primary
    val secondaryAccent = MaterialTheme.colorScheme.secondary
    val tertiaryAccent = MaterialTheme.colorScheme.tertiary
    val textPrimary = if (isDark) Color.White else Color(0xFF0F141F)
    val textSecondary = if (isDark) Color.White.copy(alpha = 0.72f) else Color(0xFF4C5566)

    val panelShape = RoundedCornerShape(32.dp)
    val themeTintedGlassBase = if (isDark) {
        Color(0xFF101420)
    } else {
        Color(0xFFF6F8FD)
    }

    val panelGlassConfig = remember(glassConfig, isDark, themeTintedGlassBase) {
        glassConfig.copy(
            surfaceTintColor = themeTintedGlassBase,
            surfaceOpacity = if (isDark) 0.68f else 0.78f,
            highlightOpacity = glassConfig.highlightOpacity.coerceAtLeast(0.52f),
        )
    }

    val surfaceModifier = if (useLiveGlass) {
        Modifier.liquidGlass(
            config = panelGlassConfig,
            shape = panelShape,
            applyEdgeEffects = true,
            blurRadiusDp = (glassConfig.blurRadius * 4.5f).coerceIn(14f, 28f),
            highlightAlpha = 0.52f,
        )
    } else {
        Modifier
            .clip(panelShape)
            .background(
                brush = Brush.verticalGradient(
                    colors = if (isDark) {
                        listOf(
                            primaryAccent.copy(alpha = 0.16f),
                            Color(0xFF131724).copy(alpha = 0.94f),
                            Color(0xFF0C0F18).copy(alpha = 0.97f),
                        )
                    } else {
                        listOf(
                            Color(0xFFFEFFFF).copy(alpha = 0.95f),
                            Color(0xFFF0F4FC).copy(alpha = 0.97f),
                        )
                    },
                ),
                shape = panelShape,
            )
    }

    val rimBrush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(
                primaryAccent.copy(alpha = 0.62f),
                Color.White.copy(alpha = 0.24f),
                secondaryAccent.copy(alpha = 0.45f),
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.94f),
                primaryAccent.copy(alpha = 0.30f),
                Color.White.copy(alpha = 0.80f),
            )
        },
    )

    val topGlowSheen = Brush.verticalGradient(
        colors = listOf(
            primaryAccent.copy(alpha = if (isDark) 0.18f else 0.10f),
            Color.Transparent,
            Color.Black.copy(alpha = if (isDark) 0.16f else 0.02f),
        ),
    )

    val isUpdateAvailable = release?.isAvailable == true
    val effectiveStage = when {
        isChecking -> UpdatePipelineStage.GITHUB_SYNC
        telemetry.stage == UpdatePipelineStage.READY_TO_INSTALL && telemetry.isReadyToInstall -> UpdatePipelineStage.READY_TO_INSTALL
        telemetry.stage == UpdatePipelineStage.DOWNLOADING -> UpdatePipelineStage.DOWNLOADING
        telemetry.stage == UpdatePipelineStage.VERIFYING -> UpdatePipelineStage.VERIFYING
        telemetry.stage == UpdatePipelineStage.ERROR -> UpdatePipelineStage.ERROR
        else -> UpdatePipelineStage.GITHUB_SYNC
    }

    Column(
        modifier = modifier
            .then(surfaceModifier)
            .clip(panelShape)
            .background(topGlowSheen)
            .border(width = 1.1.dp, brush = rimBrush, shape = panelShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Apple glass grabber pill
        Box(
            modifier = Modifier
                .padding(bottom = 10.dp)
                .size(width = 42.dp, height = 4.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(if (isDark) Color.White.copy(alpha = 0.34f) else Color.Black.copy(alpha = 0.18f)),
        )

        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(primaryAccent.copy(alpha = 0.20f))
                        .border(0.8.dp, primaryAccent.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = primaryAccent,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = when {
                                isChecking -> "SYNCING"
                                isUpdateAvailable -> "GITHUB UPDATE"
                                else -> "UP TO DATE"
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.6.sp,
                            color = primaryAccent,
                        )
                    }
                }
                Text(
                    text = release?.tag ?: "v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (showFullScreenButton && onOpenFullScreen != null) {
                    GlassHeaderMiniButton(
                        icon = Icons.Rounded.OpenInFull,
                        contentDescription = "Full Update Screen",
                        tint = textPrimary,
                        isDark = isDark,
                        onClick = onOpenFullScreen,
                    )
                }
                if (onDismissOrLater != null) {
                    GlassHeaderMiniButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Dismiss",
                        tint = textSecondary,
                        isDark = isDark,
                        enabled = !telemetry.isDownloading,
                        onClick = onDismissOrLater,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Scrollable body inside bottom glass panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // DIAGRAM 1: Version Upgrade Flow Diagram (Current -> Latest)
            if (release != null) {
                VersionUpgradeDiagram(
                    currentVersion = BuildConfig.VERSION_NAME,
                    currentBuild = BuildConfig.NIGHTLY_RUN,
                    targetVersion = release.versionName,
                    targetBuild = release.buildNumber,
                    targetSha = release.commitSha,
                    primaryAccent = primaryAccent,
                    secondaryAccent = secondaryAccent,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    isDark = isDark,
                )
                Spacer(Modifier.height(14.dp))
            }

            // CENTERPIECE: Matrix Wave Icon Centered Orbital Wave Download Meter
            MatrixUpdateOrbitalWaveMeter(
                stage = effectiveStage,
                progress = telemetry.progress,
                isChecking = isChecking,
                isUpdateAvailable = isUpdateAvailable,
                primaryAccent = primaryAccent,
                secondaryAccent = secondaryAccent,
                tertiaryAccent = tertiaryAccent,
                textPrimary = textPrimary,
                isDark = isDark,
            )

            Spacer(Modifier.height(14.dp))

            // CENTERED WAVE-STYLE DOWNLOAD / INSTALL BUTTON (Internal DownloadingWaveSeekbar Style!)
            MatrixWaveDownloadActionButton(
                release = release,
                telemetry = telemetry,
                isChecking = isChecking,
                primaryAccent = primaryAccent,
                secondaryAccent = secondaryAccent,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                isDark = isDark,
                onDownloadClick = onDownloadClick,
                onCancelClick = onCancelDownload,
                onInstallClick = onInstallClick,
                onCheckAgainClick = onCheckAgain,
            )

            Spacer(Modifier.height(14.dp))

            // DIAGRAM 2: 4-Stage OTA Pipeline Stepper Diagram
            UpdatePipelineDiagram(
                stage = effectiveStage,
                isUpdateAvailable = isUpdateAvailable,
                primaryAccent = primaryAccent,
                secondaryAccent = secondaryAccent,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                isDark = isDark,
            )

            Spacer(Modifier.height(12.dp))

            // DIAGRAM 3: Live Speed Waveform Sparkline & Package Telemetry Grid
            if (release != null) {
                UpdateTelemetryDiagramCard(
                    release = release,
                    telemetry = telemetry,
                    primaryAccent = primaryAccent,
                    secondaryAccent = secondaryAccent,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    isDark = isDark,
                )
                Spacer(Modifier.height(12.dp))
            }

            // DIAGRAM 4: Categorized Changelog Cards
            if (release != null && release.changelog.isNotEmpty()) {
                UpdateChangelogGlassSection(
                    sections = release.changelog,
                    releaseDate = release.releaseDate,
                    primaryAccent = primaryAccent,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    isDark = isDark,
                )
            }
        }

        // Subtle Footer Action Row
        if (onDismissOrLater != null && isUpdateAvailable && !telemetry.isDownloading && !telemetry.isReadyToInstall) {
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.04f))
                    .border(
                        0.7.dp,
                        if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f),
                        RoundedCornerShape(16.dp),
                    )
                    .clickable(onClick = onDismissOrLater)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Remind Me Later",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = textSecondary,
                )
            }
        }
    }
}

/**
 * Centerpiece Animated Orbital Wave Download Meter with the **Matrix Wave Icon** at the exact center,
 * surrounded by animated sonar pulses and a 360° sinusoidal liquid wave progress ring.
 */
@Composable
fun MatrixUpdateOrbitalWaveMeter(
    stage: UpdatePipelineStage,
    progress: Float,
    isChecking: Boolean,
    isUpdateAvailable: Boolean,
    primaryAccent: Color,
    secondaryAccent: Color,
    tertiaryAccent: Color,
    textPrimary: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = when (stage) {
            UpdatePipelineStage.READY_TO_INSTALL -> 1f
            UpdatePipelineStage.VERIFYING -> 1f
            UpdatePipelineStage.DOWNLOADING -> progress.coerceIn(0f, 1f)
            else -> if (isUpdateAvailable) 0.18f else 1f
        },
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "orbitalProgress",
    )

    val infiniteTransition = rememberInfiniteTransition(label = "matrixUpdateOrbital")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbitalWavePhase",
    )
    val sonarPulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sonarPulse",
    )
    val iconBreath by infiniteTransition.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.035f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "iconBreath",
    )
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "indeterminateSpin",
    )

    val activeAccent by animateColorAsState(
        targetValue = when (stage) {
            UpdatePipelineStage.READY_TO_INSTALL -> UpdateMint
            UpdatePipelineStage.ERROR -> UpdateRose
            else -> primaryAccent
        },
        animationSpec = tween(300),
        label = "orbitalAccent",
    )

    val isAnimatedActive = isChecking || stage == UpdatePipelineStage.DOWNLOADING || stage == UpdatePipelineStage.VERIFYING
    val indeterminate = isChecking || stage == UpdatePipelineStage.VERIFYING ||
        (stage == UpdatePipelineStage.DOWNLOADING && progress <= 0.005f)

    Box(
        modifier = modifier.size(196.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Canvas layer: aurora glow, sonar rings, bezel ticks, and 360° sinusoidal liquid wave ring
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f
            val baseOrbitR = maxR * 0.72f
            val strokePx = 4.2.dp.toPx()

            // 1. Soft app-theme radial aurora halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        activeAccent.copy(alpha = if (isDark) 0.30f else 0.20f),
                        secondaryAccent.copy(alpha = if (isDark) 0.12f else 0.08f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = maxR,
                ),
                radius = maxR,
                center = center,
            )

            // 2. Animated sonar ripple waves radiating from center Matrix Wave icon
            if (isAnimatedActive || isUpdateAvailable) {
                for (ring in 0..1) {
                    val p = (sonarPulse + ring * 0.5f) % 1f
                    val rippleR = baseOrbitR * (0.68f + p * 0.42f)
                    val alpha = (1f - p) * if (isAnimatedActive) 0.42f else 0.22f
                    drawCircle(
                        color = activeAccent.copy(alpha = alpha.coerceIn(0f, 1f)),
                        radius = rippleR,
                        center = center,
                        style = Stroke(width = 1.4.dp.toPx()),
                    )
                }
            }

            // 3. Outer precision radar tick marks (36 ticks)
            val tickInnerR = maxR * 0.87f
            val tickOuterR = maxR * 0.93f
            for (i in 0 until 36) {
                val deg = i * 10f - 90f
                val rad = Math.toRadians(deg.toDouble())
                val normalizedTick = i / 36f
                val lit = !indeterminate && normalizedTick <= animatedProgress
                val tickColor = if (lit) {
                    activeAccent.copy(alpha = 0.75f)
                } else {
                    if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)
                }
                val start = Offset(
                    center.x + (tickInnerR * cos(rad)).toFloat(),
                    center.y + (tickInnerR * sin(rad)).toFloat(),
                )
                val end = Offset(
                    center.x + (tickOuterR * cos(rad)).toFloat(),
                    center.y + (tickOuterR * sin(rad)).toFloat(),
                )
                drawLine(
                    color = tickColor,
                    start = start,
                    end = end,
                    strokeWidth = if (i % 3 == 0) 1.8.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // 4. Frosted base track ring
            drawCircle(
                color = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f),
                radius = baseOrbitR,
                center = center,
                style = Stroke(width = strokePx * 0.8f),
            )

            // 5. 360° Orbital Sinusoidal Liquid Wave Progress Ring (matching internal wave meter!)
            val startDeg = if (indeterminate) spinAngle - 90f else -90f
            val sweepDeg = when {
                indeterminate -> 130f
                stage == UpdatePipelineStage.READY_TO_INSTALL -> 360f
                else -> (animatedProgress * 360f).coerceAtLeast(14f)
            }

            val waveAmpPx = if (isAnimatedActive) 3.4.dp.toPx() else 1.6.dp.toPx()
            val waveCount = 12f
            val steps = (sweepDeg / 2f).roundToInt().coerceIn(24, 180)
            val wavePath = Path()
            var tipOffset = Offset(center.x, center.y - baseOrbitR)

            for (s in 0..steps) {
                val frac = s.toFloat() / steps.toFloat()
                val deg = startDeg + frac * sweepDeg
                val rad = Math.toRadians(deg.toDouble())
                val edgeTaper = if (sweepDeg >= 359f) 1f else {
                    (frac / 0.10f).coerceIn(0.25f, 1f) * ((1f - frac) / 0.10f).coerceIn(0.35f, 1f)
                }
                val r = baseOrbitR + sin(frac * waveCount * (2.0 * PI) * (sweepDeg / 360.0) - wavePhase).toFloat() * waveAmpPx * edgeTaper
                val px = center.x + (r * cos(rad)).toFloat()
                val py = center.y + (r * sin(rad)).toFloat()
                if (s == 0) wavePath.moveTo(px, py) else wavePath.lineTo(px, py)
                tipOffset = Offset(px, py)
            }

            val waveBrush = Brush.sweepGradient(
                colors = listOf(activeAccent, secondaryAccent, UpdateMint, tertiaryAccent, activeAccent),
                center = center,
            )

            // Soft neon wave glow under-stroke
            drawPath(
                path = wavePath,
                brush = waveBrush,
                alpha = 0.34f,
                style = Stroke(width = strokePx * 2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            // Crisp liquid wave core
            drawPath(
                path = wavePath,
                brush = waveBrush,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            // Glowing live tip orb at progress head
            if (sweepDeg < 358f && (isAnimatedActive || isUpdateAvailable)) {
                drawCircle(
                    color = activeAccent.copy(alpha = 0.42f),
                    radius = strokePx * 2.3f,
                    center = tipOffset,
                )
                drawCircle(
                    color = Color.White,
                    radius = strokePx * 1.05f,
                    center = tipOffset,
                )
            }
        }

        // CENTER: Matrix Wave Icon inside Apple-Grade Crystal Glass Medallion
        Box(
            modifier = Modifier
                .size(92.dp)
                .scale(if (isAnimatedActive) iconBreath else 1f)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = if (isDark) {
                            listOf(
                                activeAccent.copy(alpha = 0.28f),
                                Color(0xFF141828).copy(alpha = 0.92f),
                            )
                        } else {
                            listOf(
                                Color.White,
                                activeAccent.copy(alpha = 0.14f),
                            )
                        },
                    ),
                )
                .border(
                    width = 1.4.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.60f else 0.95f),
                            activeAccent.copy(alpha = 0.65f),
                            Color.White.copy(alpha = 0.22f),
                        ),
                    ),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.beatwave_logo),
                contentDescription = "Matrix Wave",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape),
            )
        }

        // Bottom rim live badge pill (percentage / status)
        val badgeLabel = when {
            isChecking -> "Checking…"
            stage == UpdatePipelineStage.DOWNLOADING && progress > 0f -> "${(animatedProgress * 100f).roundToInt()}%"
            stage == UpdatePipelineStage.DOWNLOADING -> "Connecting…"
            stage == UpdatePipelineStage.VERIFYING -> "Verifying…"
            stage == UpdatePipelineStage.READY_TO_INSTALL -> "Ready ✓"
            stage == UpdatePipelineStage.ERROR -> "Retry"
            isUpdateAvailable -> "New Update"
            else -> "Latest ✓"
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .clip(RoundedCornerShape(999.dp))
                .background(
                    if (isDark) Color(0xFF101524).copy(alpha = 0.92f)
                    else Color.White.copy(alpha = 0.94f),
                )
                .border(1.dp, activeAccent.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                .padding(horizontal = 12.dp, vertical = 4.dp),
        ) {
            Text(
                text = badgeLabel,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (stage == UpdatePipelineStage.READY_TO_INSTALL) UpdateMint else textPrimary,
            )
        }
    }
}

/**
 * Centered Download / Install Action Button styled directly after the app's internal
 * `DownloadingWaveSeekbar` (`MatrixTransferMeterOverlay.kt`) wave meter aesthetic!
 */
@Composable
fun MatrixWaveDownloadActionButton(
    release: MatrixUpdateReleaseInfo?,
    telemetry: UpdateDownloadTelemetry,
    isChecking: Boolean,
    primaryAccent: Color,
    secondaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    isDark: Boolean,
    onDownloadClick: () -> Unit,
    onCancelClick: () -> Unit,
    onInstallClick: () -> Unit,
    onCheckAgainClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val capsuleShape = RoundedCornerShape(24.dp)
    val isDownloading = telemetry.stage == UpdatePipelineStage.DOWNLOADING
    val isVerifying = telemetry.stage == UpdatePipelineStage.VERIFYING
    val isReady = telemetry.isReadyToInstall
    val isError = telemetry.stage == UpdatePipelineStage.ERROR
    val isUpdateAvailable = release?.isAvailable == true

    val activeAccent = when {
        isReady -> UpdateMint
        isError -> UpdateRose
        else -> primaryAccent
    }

    val buttonBg = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                activeAccent.copy(alpha = if (isDownloading || isVerifying) 0.16f else 0.28f),
                Color(0xFF141827).copy(alpha = 0.88f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                activeAccent.copy(alpha = if (isDownloading || isVerifying) 0.14f else 0.22f),
                Color.White.copy(alpha = 0.92f),
            ),
        )
    }

    val rimBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isDark) 0.52f else 0.92f),
            activeAccent.copy(alpha = 0.72f),
            secondaryAccent.copy(alpha = 0.45f),
        ),
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(capsuleShape)
            .background(buttonBg)
            .border(1.1.dp, rimBrush, capsuleShape)
            .clickable(enabled = !isChecking && !isDownloading && !isVerifying) {
                when {
                    isReady -> onInstallClick()
                    isUpdateAvailable -> onDownloadClick()
                    else -> onCheckAgainClick?.invoke()
                }
            }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            val icon = when {
                isChecking -> Icons.Rounded.Refresh
                isReady -> Icons.Rounded.InstallMobile
                isVerifying -> Icons.Rounded.Security
                isDownloading -> Icons.Rounded.Download
                isUpdateAvailable -> Icons.Rounded.Download
                else -> Icons.Rounded.CloudDone
            }
            val label = when {
                isChecking -> "Checking GitHub Releases…"
                isReady -> "Install Update Now"
                isVerifying -> "Verifying Package Integrity…"
                isDownloading -> {
                    val pct = (telemetry.progress * 100f).roundToInt().coerceIn(0, 100)
                    if (telemetry.progress > 0f) "Downloading from GitHub · $pct%"
                    else "Connecting to GitHub CDN…"
                }
                isError -> "Retry Download from GitHub"
                isUpdateAvailable -> {
                    val sizePart = release?.sizeLabel?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                    "Download Update$sizePart"
                }
                else -> "Check GitHub for Updates"
            }

            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = activeAccent,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )

            if (isDownloading) {
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(UpdateRose.copy(alpha = 0.18f))
                        .border(0.75.dp, UpdateRose.copy(alpha = 0.55f), CircleShape)
                        .clickable(onClick = onCancelClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cancel Download",
                        tint = UpdateRose,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Internal Download Meter Wave Seekbar (exact flowing neon sinusoidal wave style!)
        UpdateInternalWaveSeekbar(
            progress = when {
                isReady -> 1f
                isDownloading -> telemetry.progress
                isUpdateAvailable -> 1f
                else -> 1f
            },
            indeterminate = isChecking || isVerifying || (isDownloading && telemetry.progress <= 0.005f),
            primaryAccent = activeAccent,
            secondaryAccent = secondaryAccent,
            isDark = isDark,
            height = 14.dp,
            waveAmplitudeDp = if (isDownloading || isVerifying || isChecking) 3.4.dp else 2.2.dp,
            showHeadGlow = isDownloading,
        )

        // Live telemetry subtitle (speed, downloaded / total, ETA, or error reason)
        val subLine = when {
            isDownloading -> buildList {
                if (telemetry.speedBytesPerSec > 0L) add(MatrixAutoUpdateEngine.formatSpeed(telemetry.speedBytesPerSec))
                if (telemetry.downloadedBytes > 0L && telemetry.totalBytes > 0L) {
                    add("${MatrixAutoUpdateEngine.formatSizeMb(telemetry.downloadedBytes)} / ${MatrixAutoUpdateEngine.formatSizeMb(telemetry.totalBytes)}")
                }
                if (telemetry.etaSeconds >= 0L) add(MatrixAutoUpdateEngine.formatEta(telemetry.etaSeconds))
            }.joinToString("  •  ").ifBlank { "Starting secure GitHub download stream…" }

            isVerifying -> "Validating APK archive & SHA-256 signature"
            isReady -> if (telemetry.sha256Verified) "SHA-256 Verified ✓ · Tap to install smoothly" else "Download complete · Tap to install"
            isError -> telemetry.errorMessage ?: "Download interrupted · Tap to retry"
            isUpdateAvailable -> "Direct signed release from GitHub · Keeps all playlists & data"
            else -> "Running Matrix Wave v${BuildConfig.VERSION_NAME} (Build #${BuildConfig.NIGHTLY_RUN})"
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = subLine,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = if (isError) UpdateRose else textSecondary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Flowing sinusoidal Neon Wave Seekbar matching the app's internal `DownloadingWaveSeekbar`
 * (`MatrixTransferMeterOverlay.kt`) with soft neon halo and glowing tip orb.
 */
@Composable
fun UpdateInternalWaveSeekbar(
    progress: Float,
    indeterminate: Boolean,
    primaryAccent: Color,
    secondaryAccent: Color,
    isDark: Boolean,
    height: Dp = 14.dp,
    waveAmplitudeDp: Dp = 3.2.dp,
    strokeWidthDp: Dp = 2.6.dp,
    showHeadGlow: Boolean = true,
) {
    val animatedFill by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "updateWaveFill",
    )
    val waveTransition = rememberInfiniteTransition(label = "updateWaveMotion")
    val wavePhase by waveTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 920, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "updateWavePhase",
    )
    val indetOffset by waveTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1320, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "updateIndetOffset",
    )

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(height),
    ) {
        val centerY = size.height / 2f
        val strokePx = strokeWidthDp.toPx()
        val ampPx = waveAmplitudeDp.toPx().coerceAtMost((size.height - strokePx) * 0.44f)
        val wavelengthPx = 18.dp.toPx()
        val trackColor = if (isDark) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.14f)

        val startX: Float
        val endX: Float
        if (indeterminate) {
            val segW = size.width * 0.40f
            val travel = size.width + segW
            val rawStart = indetOffset * travel - segW
            startX = rawStart.coerceIn(0f, size.width)
            endX = (rawStart + segW).coerceIn(0f, size.width)
        } else {
            startX = 0f
            endX = (size.width * animatedFill).coerceIn(0f, size.width)
        }

        drawLine(
            color = trackColor,
            start = Offset(0f, centerY),
            end = Offset(size.width, centerY),
            strokeWidth = strokePx * 0.72f,
            cap = StrokeCap.Round,
        )

        if (endX - startX > 2f) {
            val path = Path()
            val stepPx = 2.5f
            var x = startX
            var first = true
            var lastY = centerY
            while (x <= endX) {
                val edgeTaper = ((x - startX) / 14f).coerceIn(0f, 1f) *
                    ((endX - x) / 10f).coerceIn(0.35f, 1f)
                val angle = ((x / wavelengthPx) * 2f * PI.toFloat()) - wavePhase
                val y = centerY + sin(angle) * ampPx * edgeTaper
                if (first) {
                    path.moveTo(x, y)
                    first = false
                } else {
                    path.lineTo(x, y)
                }
                lastY = y
                x += stepPx
            }

            val waveBrush = Brush.horizontalGradient(
                colors = listOf(secondaryAccent, primaryAccent, UpdateMint),
                startX = 0f,
                endX = size.width,
            )

            drawPath(
                path = path,
                brush = waveBrush,
                alpha = 0.30f,
                style = Stroke(width = strokePx * 2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(
                path = path,
                brush = waveBrush,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            if (showHeadGlow && !indeterminate && animatedFill in 0.02f..0.99f) {
                drawCircle(
                    color = UpdateMint.copy(alpha = 0.38f),
                    radius = strokePx * 2.4f,
                    center = Offset(endX, lastY),
                )
                drawCircle(
                    color = Color.White,
                    radius = strokePx * 1.15f,
                    center = Offset(endX, lastY),
                )
            }
        }
    }
}

/**
 * DIAGRAM 1: Premium Version Upgrade Node Flow Diagram (`Current Build` ━━▶ `Target GitHub Release`).
 */
@Composable
fun VersionUpgradeDiagram(
    currentVersion: String,
    currentBuild: Int,
    targetVersion: String,
    targetBuild: Int,
    targetSha: String,
    primaryAccent: Color,
    secondaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    isDark: Boolean,
) {
    val flowTransition = rememberInfiniteTransition(label = "versionArrowFlow")
    val dotPhase by flowTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "arrowDotPhase",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.035f))
            .border(
                0.75.dp,
                if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f),
                RoundedCornerShape(18.dp),
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left Node: Installed version
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = "INSTALLED",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = textSecondary,
            )
            Text(
                text = "v$currentVersion",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = textPrimary,
            )
            Text(
                text = if (currentBuild > 0) "Build #$currentBuild" else "Local Build",
                fontSize = 10.5.sp,
                color = textSecondary,
            )
        }

        // Animated Flow Connector Diagram
        Box(
            modifier = Modifier
                .width(74.dp)
                .height(26.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val midY = size.height / 2f
                drawLine(
                    brush = Brush.horizontalGradient(listOf(textSecondary.copy(alpha = 0.25f), primaryAccent)),
                    start = Offset(4.dp.toPx(), midY),
                    end = Offset(size.width - 14.dp.toPx(), midY),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                for (i in 0..2) {
                    val p = (dotPhase + i * 0.33f) % 1f
                    val x = 6.dp.toPx() + p * (size.width - 22.dp.toPx())
                    drawCircle(
                        color = primaryAccent.copy(alpha = (1f - kotlin.math.abs(p - 0.5f) * 1.4f).coerceIn(0.2f, 1f)),
                        radius = 2.6.dp.toPx(),
                        center = Offset(x, midY),
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = primaryAccent,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(16.dp),
            )
        }

        // Right Node: Latest GitHub version
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.End,
        ) {
            Text(
                text = "GITHUB LATEST",
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.6.sp,
                color = primaryAccent,
            )
            Text(
                text = "v$targetVersion",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = textPrimary,
            )
            Text(
                text = buildString {
                    if (targetBuild > 0) append("Build #$targetBuild")
                    if (targetSha.isNotBlank()) {
                        if (isNotEmpty()) append(" · ")
                        append(targetSha.take(7))
                    }
                    if (isEmpty()) append("Signed APK")
                },
                fontSize = 10.5.sp,
                color = secondaryAccent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * DIAGRAM 2: 4-Stage OTA Pipeline Stepper Diagram (`GitHub` -> `Download` -> `Verify` -> `Install`).
 */
@Composable
fun UpdatePipelineDiagram(
    stage: UpdatePipelineStage,
    isUpdateAvailable: Boolean,
    primaryAccent: Color,
    secondaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    isDark: Boolean,
) {
    val activeIndex = when (stage) {
        UpdatePipelineStage.GITHUB_SYNC -> if (isUpdateAvailable) 1 else 0
        UpdatePipelineStage.DOWNLOADING -> 1
        UpdatePipelineStage.VERIFYING -> 2
        UpdatePipelineStage.READY_TO_INSTALL -> 3
        UpdatePipelineStage.ERROR -> 1
    }

    val steps = listOf(
        "GitHub" to Icons.Rounded.CloudDone,
        "Download" to Icons.Rounded.Download,
        "Verify" to Icons.Rounded.Security,
        "Install" to Icons.Rounded.InstallMobile,
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (isDark) Color.White.copy(alpha = 0.055f) else Color.Black.copy(alpha = 0.03f))
            .border(
                0.75.dp,
                if (isDark) Color.White.copy(alpha = 0.13f) else Color.Black.copy(alpha = 0.07f),
                RoundedCornerShape(18.dp),
            )
            .padding(horizontal = 12.dp, vertical = 11.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            steps.forEachIndexed { idx, (label, icon) ->
                val isCompleted = idx < activeIndex || (stage == UpdatePipelineStage.READY_TO_INSTALL && idx < 3)
                val isCurrent = idx == activeIndex
                val nodeColor = when {
                    isCompleted -> UpdateMint
                    isCurrent && stage == UpdatePipelineStage.ERROR -> UpdateRose
                    isCurrent -> primaryAccent
                    else -> textSecondary.copy(alpha = 0.35f)
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(56.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(nodeColor.copy(alpha = if (isCompleted || isCurrent) 0.22f else 0.08f))
                            .border(
                                width = if (isCurrent) 1.3.dp else 0.8.dp,
                                color = nodeColor,
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isCompleted) Icons.Rounded.Check else icon,
                            contentDescription = label,
                            tint = if (isCompleted || isCurrent) nodeColor else textSecondary.copy(alpha = 0.6f),
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = label,
                        fontSize = 10.sp,
                        fontWeight = if (isCurrent || isCompleted) FontWeight.Bold else FontWeight.Medium,
                        color = if (isCurrent || isCompleted) textPrimary else textSecondary,
                        maxLines = 1,
                    )
                }

                if (idx < steps.lastIndex) {
                    val connectorFilled = idx < activeIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = 14.dp)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (connectorFilled) {
                                    Brush.horizontalGradient(listOf(UpdateMint, primaryAccent))
                                } else {
                                    Brush.horizontalGradient(
                                        listOf(
                                            textSecondary.copy(alpha = 0.20f),
                                            textSecondary.copy(alpha = 0.14f),
                                        ),
                                    )
                                },
                            ),
                    )
                }
            }
        }
    }
}

/**
 * DIAGRAM 3: Live Speed Waveform Sparkline Graph + 4-Chip Package Telemetry Matrix.
 */
@Composable
fun UpdateTelemetryDiagramCard(
    release: MatrixUpdateReleaseInfo,
    telemetry: UpdateDownloadTelemetry,
    primaryAccent: Color,
    secondaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    isDark: Boolean,
) {
    val sparkTransition = rememberInfiniteTransition(label = "sparkIdle")
    val idleShift by sparkTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "idleShift",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (isDark) Color.White.copy(alpha = 0.055f) else Color.Black.copy(alpha = 0.03f))
            .border(
                0.75.dp,
                if (isDark) Color.White.copy(alpha = 0.13f) else Color.Black.copy(alpha = 0.07f),
                RoundedCornerShape(18.dp),
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = null,
                    tint = primaryAccent,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = if (telemetry.speedHistoryMbps.isNotEmpty()) "LIVE THROUGHPUT WAVE" else "PACKAGE TELEMETRY",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp,
                    color = textSecondary,
                )
            }
            Text(
                text = when {
                    telemetry.speedBytesPerSec > 0L -> MatrixAutoUpdateEngine.formatSpeed(telemetry.speedBytesPerSec)
                    telemetry.isReadyToInstall -> "100% Verified"
                    else -> release.channelLabel
                },
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = primaryAccent,
            )
        }

        // Smooth Waveform Sparkline Canvas
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
        ) {
            val samples = telemetry.speedHistoryMbps
            val pointsCount = if (samples.size >= 2) samples.size else 24
            val maxVal = if (samples.size >= 2) samples.max().coerceAtLeast(0.5f) else 1f

            val linePath = Path()
            val fillPath = Path()

            for (i in 0 until pointsCount) {
                val x = (i.toFloat() / (pointsCount - 1).coerceAtLeast(1)) * size.width
                val normY = if (samples.size >= 2) {
                    (samples[i] / maxVal).coerceIn(0.08f, 1f)
                } else {
                    val t = i.toFloat() / pointsCount
                    (0.38f + 0.22f * sin(t * 4.5f * PI.toFloat() - idleShift) + 0.12f * cos(t * 9f * PI.toFloat() + idleShift)).coerceIn(0.12f, 0.90f)
                }
                val y = size.height * (1f - normY * 0.82f) - 2.dp.toPx()
                if (i == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, size.height)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(size.width, size.height)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        primaryAccent.copy(alpha = 0.30f),
                        secondaryAccent.copy(alpha = 0.08f),
                        Color.Transparent,
                    ),
                ),
            )
            drawPath(
                path = linePath,
                brush = Brush.horizontalGradient(listOf(secondaryAccent, primaryAccent, UpdateMint)),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        // 4 Compact Glass Spec Badges
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TelemetrySpecBadge(
                icon = Icons.Rounded.Download,
                label = "Size",
                value = release.sizeLabel.ifBlank { "Auto" },
                accent = primaryAccent,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                isDark = isDark,
                modifier = Modifier.weight(1f),
            )
            TelemetrySpecBadge(
                icon = Icons.Rounded.Memory,
                label = "ABI",
                value = release.architecture.uppercase(),
                accent = secondaryAccent,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                isDark = isDark,
                modifier = Modifier.weight(1f),
            )
            TelemetrySpecBadge(
                icon = Icons.Rounded.Verified,
                label = "Sign",
                value = if (telemetry.sha256Verified || !release.apkSha256.isNullOrBlank()) "SHA-256" else "Signed",
                accent = UpdateMint,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                isDark = isDark,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TelemetrySpecBadge(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    textPrimary: Color,
    textSecondary: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (isDark) Color.White.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.65f))
            .border(
                0.6.dp,
                if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f),
                RoundedCornerShape(12.dp),
            )
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(12.dp))
            Text(text = label, fontSize = 9.5.sp, color = textSecondary, maxLines = 1)
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun UpdateChangelogGlassSection(
    sections: List<ChangelogSection>,
    releaseDate: String,
    primaryAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    isDark: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (isDark) Color.White.copy(alpha = 0.055f) else Color.Black.copy(alpha = 0.03f))
            .border(
                0.75.dp,
                if (isDark) Color.White.copy(alpha = 0.13f) else Color.Black.copy(alpha = 0.07f),
                RoundedCornerShape(18.dp),
            )
            .padding(13.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "WHAT'S NEW",
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.7.sp,
                color = primaryAccent,
            )
            if (releaseDate.isNotBlank()) {
                Text(
                    text = releaseDate,
                    fontSize = 10.sp,
                    color = textSecondary,
                )
            }
        }

        sections.forEach { section ->
            if (section.title.isNotBlank()) {
                Text(
                    text = section.title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary,
                )
            }
            section.items.take(6).forEach { bullet ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(primaryAccent),
                    )
                    Text(
                        text = bullet,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = textSecondary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassHeaderMiniButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    isDark: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f))
            .border(
                0.7.dp,
                if (isDark) Color.White.copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.09f),
                CircleShape,
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else tint.copy(alpha = 0.35f),
            modifier = Modifier.size(16.dp),
        )
    }
}
