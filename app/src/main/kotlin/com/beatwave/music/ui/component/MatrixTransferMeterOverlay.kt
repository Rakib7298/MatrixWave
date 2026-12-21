/**
 * Matrix Wave — Apple-Grade Liquid Glass Download & Audio Export Meter HUD (C) 2026
 * Licensed under GPL-3.0
 */

@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.beatwave.music.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import com.beatwave.music.playback.ActiveDownloadTelemetry
import com.beatwave.music.playback.AudioExportCoordinator
import com.beatwave.music.playback.AudioExportUiState
import com.beatwave.music.playback.DownloadBatchSnapshot
import com.beatwave.music.playback.DownloadUtil
import com.beatwave.music.playback.TransferStatus
import com.beatwave.music.ui.component.shapes.ContinuousRoundedRectangle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private val MeterCyan = Color(0xFF38BDF8)
private val MeterIndigo = Color(0xFF818CF8)
private val MeterMint = Color(0xFF34D399)
private val MeterCoral = Color(0xFFFB7185)

/**
 * Global floating Apple-Grade Backdrop-Reflecting Liquid Glass Transfer Meter HUD.
 * Clones Home's bottom panel real-time liquid-glass lens refraction & specular rim
 * so underlying album artwork & UI colors reflect live through the top download bar
 * while keeping downloading details, circular meter, and live wave seekbar razor-sharp.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun MatrixTransferMeterOverlay(
    downloadUtil: DownloadUtil,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val downloadSnapshot by downloadUtil.transferSnapshot.collectAsState()
    val exportState by AudioExportCoordinator.state.collectAsState()
    val downloadTasks by AudioExportCoordinator.tasks.collectAsState()
    val downloadHistory by AudioExportCoordinator.history.collectAsState()

    val hasAnyTransfer = downloadSnapshot != null || exportState != null
    var isMinimized by remember { mutableStateOf(false) }

    val isAnythingRunning = (downloadSnapshot?.status == TransferStatus.RUNNING) ||
        (exportState?.status == TransferStatus.RUNNING && exportState?.isPaused != true)
    if (!hasAnyTransfer && isMinimized) {
        isMinimized = false
    }

    AnimatedVisibility(
        visible = hasAnyTransfer,
        enter = slideInVertically(
            initialOffsetY = { -it },
            animationSpec = tween(280, easing = FastOutSlowInEasing),
        ) + fadeIn(tween(220)),
        exit = slideOutVertically(
            targetOffsetY = { -it },
            animationSpec = tween(240, easing = FastOutSlowInEasing),
        ) + fadeOut(tween(180)),
        modifier = modifier
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        if (isMinimized && isAnythingRunning) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterEnd,
            ) {
                MinimizedTransferPill(
                    downloadSnapshot = downloadSnapshot,
                    exportState = exportState,
                    onExpand = { isMinimized = false },
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                exportState?.let { exp ->
                    AudioExportMeterCard(
                        state = exp,
                        tasks = downloadTasks,
                        history = downloadHistory,
                        onMinimize = { isMinimized = true },
                        onPauseOrResume = {
                            val tid = exp.taskId ?: return@AudioExportMeterCard
                            if (exp.isPaused) {
                                AudioExportCoordinator.resumeTask(context, tid, downloadUtil)
                            } else {
                                AudioExportCoordinator.pauseTask(context, tid)
                            }
                        },
                        onRetry = {
                            val tid = exp.taskId ?: return@AudioExportMeterCard
                            AudioExportCoordinator.retryTask(context, tid, downloadUtil)
                        },
                        onCancelOrDismiss = { AudioExportCoordinator.cancelOrDismiss(context) },
                    )
                }
                downloadSnapshot?.let { dl ->
                    OnlineDownloadMeterCard(
                        snapshot = dl,
                        onMinimize = { isMinimized = true },
                        onCancelItem = { id -> downloadUtil.cancelActiveDownload(id) },
                        onCancelOrDismiss = {
                            if (dl.status == TransferStatus.RUNNING) {
                                downloadUtil.cancelAllActiveDownloads()
                            } else {
                                downloadUtil.dismissTransferSummary()
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MinimizedTransferPill(
    downloadSnapshot: DownloadBatchSnapshot?,
    exportState: AudioExportUiState?,
    onExpand: () -> Unit,
) {
    val glassConfig = LocalGlassEffectConfig.current
    val appBackdrop = LocalAppBackdrop.current
    val useLiveGlass = glassConfig.isEnabledFor(GlassComponent.NAV_BAR) && isGlassAllowed() && appBackdrop != null
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val activeExport = exportState?.takeIf { it.status == TransferStatus.RUNNING }
    val activeDownload = downloadSnapshot?.takeIf { it.status == TransferStatus.RUNNING }

    val (icon, accent, primaryLabel, detailLabel) = when {
        activeExport != null -> {
            val pct = (activeExport.progress * 100f).roundToInt().coerceIn(0, 100)
            TransferPillSpec(
                Icons.Rounded.Download,
                MeterIndigo,
                if (activeExport.isPaused) "Paused $pct%" else "Download $pct%",
                if (activeExport.speedBytesPerSec > 0L) formatTransferSpeed(activeExport.speedBytesPerSec) else activeExport.formatDetail.substringBefore(" ·"),
            )
        }

        activeDownload != null -> {
            val pctText = if (activeDownload.overallProgress >= 0f) {
                "${(activeDownload.overallProgress * 100f).roundToInt().coerceIn(0, 100)}%"
            } else {
                "…"
            }
            TransferPillSpec(
                Icons.Rounded.Download,
                MeterCyan,
                if (activeDownload.totalInBatch > 1) {
                    "${activeDownload.completedInBatch + 1}/${activeDownload.totalInBatch} · $pctText"
                } else {
                    "DL $pctText"
                },
                if (activeDownload.aggregateSpeedBytesPerSec > 0L) {
                    formatTransferSpeed(activeDownload.aggregateSpeedBytesPerSec)
                } else {
                    "Active"
                },
            )
        }

        else -> TransferPillSpec(Icons.Rounded.Download, MeterCyan, "Transfer", "")
    }

    val pillShape = ContinuousRoundedRectangle(percent = 50)
    val textPrimary = if (isDark) Color.White else Color(0xFF0F172A)

    Box(
        modifier = Modifier
            .shadow(elevation = 12.dp, shape = pillShape)
            .clip(pillShape)
            .then(
                if (useLiveGlass) {
                    Modifier
                        .liquidGlass(
                            config = glassConfig,
                            shape = pillShape,
                            highlightAlpha = 0.36f,
                        )
                        .background(
                            if (isDark) Color.Black.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.34f),
                        )
                } else {
                    Modifier.background(
                        if (isDark) Color(0xE011141C) else Color(0xEBF8FAFC),
                    )
                },
            )
            .border(0.8.dp, Color.White.copy(alpha = if (isDark) 0.24f else 0.55f), pillShape)
            .clickable(onClick = onExpand)
            .padding(horizontal = 13.dp, vertical = 8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = primaryLabel,
                color = textPrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
            )
            if (detailLabel.isNotBlank()) {
                Text(
                    text = "• $detailLabel",
                    color = accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun OnlineDownloadMeterCard(
    snapshot: DownloadBatchSnapshot,
    onMinimize: () -> Unit,
    onCancelItem: (String) -> Unit,
    onCancelOrDismiss: () -> Unit,
) {
    var expandedQueue by remember { mutableStateOf(false) }

    val primaryAccent = when (snapshot.status) {
        TransferStatus.RUNNING -> MeterCyan
        TransferStatus.COMPLETED -> MeterMint
        TransferStatus.FAILED -> MeterCoral
    }
    val secondaryAccent = when (snapshot.status) {
        TransferStatus.RUNNING -> MeterIndigo
        TransferStatus.COMPLETED -> MeterCyan
        TransferStatus.FAILED -> MeterCoral
    }

    val isIndeterminate = snapshot.status == TransferStatus.RUNNING && snapshot.overallProgress < 0f
    val progressValue = when (snapshot.status) {
        TransferStatus.COMPLETED -> 1f
        TransferStatus.FAILED -> 0f
        TransferStatus.RUNNING -> snapshot.overallProgress.coerceIn(0f, 1f)
    }

    val badgeLabel = when (snapshot.status) {
        TransferStatus.RUNNING -> if (snapshot.speedBadge.isNotBlank()) {
            "ONLINE DOWNLOAD · ⚡ ${snapshot.speedBadge}"
        } else {
            "ONLINE DOWNLOAD"
        }
        TransferStatus.COMPLETED -> "DOWNLOAD COMPLETE"
        TransferStatus.FAILED -> "DOWNLOAD FAILED"
    }

    val telemetryLine = when (snapshot.status) {
        TransferStatus.RUNNING -> {
            val parts = buildList {
                if (snapshot.aggregateSpeedBytesPerSec > 0L) {
                    add(formatTransferSpeed(snapshot.aggregateSpeedBytesPerSec))
                } else {
                    add("Connecting…")
                }
                if (snapshot.totalContentLength > 0L) {
                    add("${formatBytesCompact(snapshot.totalBytesDownloaded)} / ${formatBytesCompact(snapshot.totalContentLength)}")
                } else if (snapshot.totalBytesDownloaded > 0L) {
                    add(formatBytesCompact(snapshot.totalBytesDownloaded))
                }
                snapshot.etaSeconds?.let { eta ->
                    add("~${formatEtaCompact(eta)} left")
                }
            }
            parts.joinToString("  •  ")
        }

        TransferStatus.COMPLETED -> {
            if (snapshot.failedInBatch > 0) {
                "${snapshot.completedInBatch} saved offline · ${snapshot.failedInBatch} failed"
            } else {
                "Ready for offline playback"
            }
        }

        TransferStatus.FAILED -> snapshot.errorMessage ?: "Could not complete download"
    }

    val batchChip = if (snapshot.totalInBatch > 1) {
        "${(snapshot.completedInBatch + snapshot.activeItems.count { it.state == Download.STATE_DOWNLOADING }).coerceAtMost(snapshot.totalInBatch)}/${snapshot.totalInBatch}"
    } else {
        null
    }

    TransferMeterGlassCard(
        badgeLabel = badgeLabel,
        badgeIcon = Icons.Rounded.Download,
        batchChip = batchChip,
        title = snapshot.summaryTitle.ifBlank { "Online Track" },
        telemetryLine = telemetryLine,
        progress = progressValue,
        indeterminate = isIndeterminate,
        status = snapshot.status,
        primaryAccent = primaryAccent,
        secondaryAccent = secondaryAccent,
        canMinimize = snapshot.status == TransferStatus.RUNNING,
        canExpandQueue = snapshot.activeItems.size > 1 && snapshot.status == TransferStatus.RUNNING,
        isQueueExpanded = expandedQueue,
        onToggleQueue = { expandedQueue = !expandedQueue },
        onMinimize = onMinimize,
        onCancelOrDismiss = onCancelOrDismiss,
        expandedContent = {
            if (expandedQueue && snapshot.activeItems.size > 1) {
                HorizontalDivider(
                    thickness = 0.6.dp,
                    color = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier.padding(vertical = 8.dp),
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 160.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(snapshot.activeItems, key = { it.id }) { item ->
                        DownloadQueueMiniRow(
                            item = item,
                            onCancel = { onCancelItem(item.id) },
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun DownloadQueueMiniRow(
    item: ActiveDownloadTelemetry,
    onCancel: () -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val textPrimary = if (isDark) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDark) Color.White.copy(alpha = 0.72f) else Color(0xFF334155)
    val itemProgress = if (item.percent >= 0f) (item.percent / 100f).coerceIn(0f, 1f) else 0f
    val statusText = when {
        item.state == Download.STATE_QUEUED -> "Queued"
        item.percent >= 0f -> "${item.percent.roundToInt()}%"
        else -> "…"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isDark) Color.Black.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.34f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.title,
                    color = textPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = buildString {
                        append(statusText)
                        if (item.speedBytesPerSec > 0L) {
                            append(" · ")
                            append(formatTransferSpeed(item.speedBytesPerSec))
                        }
                    },
                    color = if (item.state == Download.STATE_DOWNLOADING) MeterCyan else textSecondary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            DownloadingWaveSeekbar(
                progress = itemProgress,
                indeterminate = item.state == Download.STATE_DOWNLOADING && item.percent < 0f,
                primaryAccent = MeterCyan,
                secondaryAccent = MeterIndigo,
                isDark = isDark,
                height = 10.dp,
                waveAmplitudeDp = 2.dp,
                strokeWidthDp = 2.dp,
                showHeadGlow = false,
            )
        }
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f))
                .clickable(onClick = onCancel),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Cancel",
                tint = textSecondary,
                modifier = Modifier.size(13.dp),
            )
        }
    }
}

@Composable
private fun AudioExportMeterCard(
    state: AudioExportUiState,
    tasks: List<com.beatwave.music.video.data.DownloadTaskEntity>,
    history: List<com.beatwave.music.video.data.DownloadHistoryEntity>,
    onMinimize: () -> Unit,
    onPauseOrResume: () -> Unit,
    onRetry: () -> Unit,
    onCancelOrDismiss: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val primaryAccent = when (state.status) {
        TransferStatus.RUNNING -> MeterCyan
        TransferStatus.COMPLETED -> MeterMint
        TransferStatus.FAILED -> MeterCoral
    }
    val secondaryAccent = when (state.status) {
        TransferStatus.RUNNING -> MeterIndigo
        TransferStatus.COMPLETED -> MeterCyan
        TransferStatus.FAILED -> MeterCoral
    }

    val badgeLabel = when {
        state.status == TransferStatus.RUNNING && state.isPaused -> "PAUSED · ${state.formatDetail.uppercase(Locale.ROOT)}"
        state.status == TransferStatus.RUNNING -> buildString {
            append("DOWNLOAD · ")
            append(state.formatDetail.uppercase(Locale.ROOT))
            if (state.speedBadge.isNotBlank()) {
                append(" · ⚡ ")
                append(state.speedBadge)
            }
        }
        state.status == TransferStatus.COMPLETED -> "DOWNLOADED · ${state.formatDetail.uppercase(Locale.ROOT)}"
        else -> "DOWNLOAD FAILED"
    }

    val telemetryLine = when (state.status) {
        TransferStatus.RUNNING -> {
            val parts = buildList {
                add(state.stage)
                if (state.speedBytesPerSec > 0L && !state.isPaused) {
                    add(formatTransferSpeed(state.speedBytesPerSec))
                }
                if (state.totalBytes > 0L) {
                    add("${formatBytesCompact(state.bytesProcessed)} / ${formatBytesCompact(state.totalBytes)}")
                }
            }
            parts.joinToString("  •  ")
        }

        TransferStatus.COMPLETED -> {
            if (state.totalBytes > 0L) {
                "${state.stage}  •  ${formatBytesCompact(state.totalBytes)}"
            } else {
                state.stage
            }
        }

        TransferStatus.FAILED -> state.errorMessage ?: "Download failed"
    }

    val activeOrFailedTasks = tasks.take(4)
    val recentHistory = history.take(3)
    val hasDrawerContent = activeOrFailedTasks.isNotEmpty() || recentHistory.isNotEmpty()

    TransferMeterGlassCard(
        badgeLabel = badgeLabel,
        badgeIcon = Icons.Rounded.Download,
        batchChip = state.queueCount.takeIf { it > 1 }?.let { "$it queued" },
        title = if (state.artist.isNotBlank()) "${state.title} — ${state.artist}" else state.title,
        telemetryLine = telemetryLine,
        progress = state.progress.coerceIn(0f, 1f),
        indeterminate = false,
        status = state.status,
        primaryAccent = primaryAccent,
        secondaryAccent = secondaryAccent,
        canMinimize = state.status == TransferStatus.RUNNING,
        canExpandQueue = hasDrawerContent,
        isQueueExpanded = expanded,
        onToggleQueue = { expanded = !expanded },
        onMinimize = onMinimize,
        onCancelOrDismiss = onCancelOrDismiss,
        extraActionContent = {
            if (state.status == TransferStatus.RUNNING && state.taskId != null) {
                MeterMiniActionCircle(
                    icon = if (state.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = if (state.isPaused) "Resume" else "Pause",
                    tint = primaryAccent,
                    isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f,
                    onClick = onPauseOrResume,
                )
            } else if (state.status == TransferStatus.FAILED && state.taskId != null) {
                MeterMiniActionCircle(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Retry",
                    tint = primaryAccent,
                    isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f,
                    onClick = onRetry,
                )
            }
        },
        expandedContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                if (activeOrFailedTasks.isNotEmpty()) {
                    Text(
                        text = "Queue (${activeOrFailedTasks.size})",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = primaryAccent,
                    )
                    activeOrFailedTasks.forEach { t ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${t.title} (${t.format} ${t.bitrateKbps}k)",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = t.status,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = primaryAccent,
                            )
                        }
                    }
                }
                if (recentHistory.isNotEmpty()) {
                    Text(
                        text = "Recent Verified Downloads (${recentHistory.size})",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MeterMint,
                    )
                    recentHistory.forEach { h ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (h.integrityVerified) {
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = "Verified",
                                    tint = MeterMint,
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                            Text(
                                text = "${h.title} • ${h.format}",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun TransferMeterGlassCard(
    badgeLabel: String,
    badgeIcon: ImageVector,
    batchChip: String?,
    title: String,
    telemetryLine: String,
    progress: Float,
    indeterminate: Boolean,
    status: TransferStatus,
    primaryAccent: Color,
    secondaryAccent: Color,
    canMinimize: Boolean,
    canExpandQueue: Boolean,
    isQueueExpanded: Boolean,
    onToggleQueue: () -> Unit,
    onMinimize: () -> Unit,
    onCancelOrDismiss: () -> Unit,
    extraActionContent: @Composable () -> Unit = {},
    expandedContent: @Composable () -> Unit,
) {
    val glassConfig = LocalGlassEffectConfig.current
    val appBackdrop = LocalAppBackdrop.current
    val useLiveGlass = glassConfig.isEnabledFor(GlassComponent.NAV_BAR) && isGlassAllowed() && appBackdrop != null
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val cardShape = ContinuousRoundedRectangle(26.dp)
    val textPrimary by animateColorAsState(
        targetValue = if (isDark) Color.White else Color(0xFF0F172A),
        label = "transferTextPrimary",
    )
    val textSecondary = if (isDark) Color.White.copy(alpha = 0.78f) else Color(0xFF334155)

    // Apple-Grade Bottom-Object-Color-Reflecting Liquid Glass Container (Clone of Home's Bottom Panel)
    val glassModifier = if (useLiveGlass) {
        Modifier
            .fillMaxWidth()
            .shadow(elevation = 16.dp, shape = cardShape)
            .clip(cardShape)
            .liquidGlass(
                config = glassConfig,
                shape = cardShape,
                highlightAlpha = 0.38f,
            )
            // Subtle adaptive contrast veil so reflected colors shine through while keeping all text & meter razor-sharp
            .background(
                Brush.verticalGradient(
                    if (isDark) {
                        listOf(
                            Color.Black.copy(alpha = 0.34f),
                            Color.Black.copy(alpha = 0.44f),
                        )
                    } else {
                        listOf(
                            Color.White.copy(alpha = 0.42f),
                            Color.White.copy(alpha = 0.52f),
                        )
                    },
                ),
            )
            .border(
                width = 0.9.dp,
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = if (isDark) 0.34f else 0.75f),
                        primaryAccent.copy(alpha = 0.36f),
                        Color.White.copy(alpha = if (isDark) 0.16f else 0.45f),
                    ),
                ),
                shape = cardShape,
            )
    } else {
        Modifier
            .fillMaxWidth()
            .shadow(elevation = 14.dp, shape = cardShape)
            .clip(cardShape)
            .background(if (isDark) Color(0xE614161D) else Color(0xF0F8FAFC))
            .border(
                width = 0.9.dp,
                color = if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.10f),
                shape = cardShape,
            )
    }

    Box(modifier = glassModifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PrecisionCircularGauge(
                    progress = progress,
                    indeterminate = indeterminate,
                    status = status,
                    primaryAccent = primaryAccent,
                    secondaryAccent = secondaryAccent,
                    textPrimary = textPrimary,
                    isDark = isDark,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = badgeIcon,
                            contentDescription = null,
                            tint = primaryAccent,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = badgeLabel,
                            color = primaryAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.55.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (batchChip != null) {
                            Surface(
                                color = primaryAccent.copy(alpha = 0.22f),
                                shape = CircleShape,
                                border = BorderStroke(0.5.dp, primaryAccent.copy(alpha = 0.50f)),
                            ) {
                                Text(
                                    text = batchChip,
                                    color = textPrimary,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }

                    Text(
                        text = title,
                        color = textPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Text(
                        text = telemetryLine,
                        color = if (status == TransferStatus.FAILED) MeterCoral else textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    extraActionContent()
                    if (canExpandQueue) {
                        MeterMiniActionCircle(
                            icon = if (isQueueExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Toggle queue",
                            tint = textPrimary,
                            isDark = isDark,
                            onClick = onToggleQueue,
                        )
                    } else if (canMinimize) {
                        MeterMiniActionCircle(
                            icon = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Minimize meter",
                            tint = textSecondary,
                            isDark = isDark,
                            onClick = onMinimize,
                        )
                    }
                    MeterMiniActionCircle(
                        icon = Icons.Rounded.Close,
                        contentDescription = if (status == TransferStatus.RUNNING) "Cancel" else "Dismiss",
                        tint = if (status == TransferStatus.RUNNING) MeterCoral else textSecondary,
                        isDark = isDark,
                        onClick = onCancelOrDismiss,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Live Animated Downloading Neon Wave Seekbar (Always clearly visible!)
            DownloadingWaveSeekbar(
                progress = progress,
                indeterminate = indeterminate,
                primaryAccent = primaryAccent,
                secondaryAccent = secondaryAccent,
                isDark = isDark,
                height = 14.dp,
                waveAmplitudeDp = 3.2.dp,
                strokeWidthDp = 2.6.dp,
                showHeadGlow = status == TransferStatus.RUNNING,
            )

            AnimatedVisibility(
                visible = isQueueExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                expandedContent()
            }
        }
    }
}

@Composable
private fun MeterMiniActionCircle(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    isDark: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f))
            .border(0.6.dp, Color.White.copy(alpha = if (isDark) 0.24f else 0.45f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun PrecisionCircularGauge(
    progress: Float,
    indeterminate: Boolean,
    status: TransferStatus,
    primaryAccent: Color,
    secondaryAccent: Color,
    textPrimary: Color,
    isDark: Boolean,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "gaugeProgress",
    )
    val infiniteTransition = rememberInfiniteTransition(label = "gaugeSpin")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "spinAngle",
    )

    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(if (isDark) Color.Black.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.35f)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 3.8.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.12f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )

            val sweep = when {
                status == TransferStatus.COMPLETED -> 360f
                status == TransferStatus.FAILED -> 360f
                indeterminate -> 110f
                else -> (animatedProgress * 360f).coerceAtLeast(10f)
            }
            val start = if (indeterminate && status == TransferStatus.RUNNING) spinAngle - 90f else -90f

            drawArc(
                brush = Brush.sweepGradient(
                    listOf(primaryAccent, secondaryAccent, MeterMint, primaryAccent),
                ),
                startAngle = start,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
        }

        when (status) {
            TransferStatus.COMPLETED -> {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Complete",
                    tint = MeterMint,
                    modifier = Modifier.size(20.dp),
                )
            }

            TransferStatus.FAILED -> {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = "Failed",
                    tint = MeterCoral,
                    modifier = Modifier.size(20.dp),
                )
            }

            TransferStatus.RUNNING -> {
                val pctLabel = if (indeterminate) "•••" else "${(animatedProgress * 100f).roundToInt()}%"
                Text(
                    text = pctLabel,
                    color = textPrimary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Live flowing sinusoidal Neon Wave Downloading Seekbar.
 * Active downloaded portion flows as a crisp luminous sine wave with a glowing tip orb;
 * remaining portion renders as a subtle clean frosted track.
 */
@Composable
private fun DownloadingWaveSeekbar(
    progress: Float,
    indeterminate: Boolean,
    primaryAccent: Color,
    secondaryAccent: Color,
    isDark: Boolean,
    height: Dp = 14.dp,
    waveAmplitudeDp: Dp = 3.dp,
    strokeWidthDp: Dp = 2.6.dp,
    showHeadGlow: Boolean = true,
) {
    val animatedFill by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "waveFill",
    )
    val waveTransition = rememberInfiniteTransition(label = "waveMotion")
    val wavePhase by waveTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhase",
    )
    val indetOffset by waveTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "indetOffset",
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
        val trackColor = if (isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.16f)

        val startX: Float
        val endX: Float
        if (indeterminate) {
            val segW = size.width * 0.38f
            val travel = size.width + segW
            val rawStart = indetOffset * travel - segW
            startX = rawStart.coerceIn(0f, size.width)
            endX = (rawStart + segW).coerceIn(0f, size.width)
        } else {
            startX = 0f
            endX = (size.width * animatedFill).coerceIn(0f, size.width)
        }

        // Unfilled baseline track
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
            if (x - stepPx < endX) {
                val angle = ((endX / wavelengthPx) * 2f * PI.toFloat()) - wavePhase
                lastY = centerY + sin(angle) * ampPx * 0.35f
                path.lineTo(endX, lastY)
            }

            val waveBrush = Brush.horizontalGradient(
                colors = listOf(secondaryAccent, primaryAccent, MeterMint),
                startX = 0f,
                endX = size.width,
            )

            // Soft luminous neon halo under wave
            drawPath(
                path = path,
                brush = waveBrush,
                alpha = 0.30f,
                style = Stroke(width = strokePx * 2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            // Crisp wave core
            drawPath(
                path = path,
                brush = waveBrush,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            // Glowing live tip orb at current progress edge
            if (showHeadGlow && !indeterminate && animatedFill in 0.02f..0.99f) {
                drawCircle(
                    color = MeterMint.copy(alpha = 0.35f),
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

private data class TransferPillSpec(
    val icon: ImageVector,
    val accent: Color,
    val primaryLabel: String,
    val detailLabel: String,
)

private fun formatTransferSpeed(bytesPerSec: Long): String {
    if (bytesPerSec <= 0L) return "0 KB/s"
    val kb = bytesPerSec / 1024.0
    return if (kb >= 1024.0) {
        String.format(Locale.US, "%.2f MB/s", kb / 1024.0)
    } else {
        String.format(Locale.US, "%.0f KB/s", kb.coerceAtLeast(1.0))
    }
}

private fun formatBytesCompact(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1024.0 -> String.format(Locale.US, "%.2f GB", mb / 1024.0)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$bytes B"
    }
}

private fun formatEtaCompact(seconds: Long): String {
    return when {
        seconds < 60L -> "${seconds}s"
        seconds < 3600L -> "${seconds / 60}m ${seconds % 60}s"
        else -> "${seconds / 3600}h ${(seconds % 3600) / 60}m"
    }
}
