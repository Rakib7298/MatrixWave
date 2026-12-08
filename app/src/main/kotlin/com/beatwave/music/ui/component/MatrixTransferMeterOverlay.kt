/**
 * Matrix Wave — Advanced Download & Audio Export Meter Overlay (C) 2026
 * Licensed under GPL-3.0
 */

@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.beatwave.music.ui.component

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import java.util.Locale
import kotlin.math.roundToInt

private val MeterSurfaceBg = Color(0xEB0A1120)
private val MeterCyan = Color(0xFF38BDF8)
private val MeterIndigo = Color(0xFF818CF8)
private val MeterMint = Color(0xFF34D399)
private val MeterCoral = Color(0xFFFB7185)
private val MeterTextPrimary = Color(0xFFF8FAFC)
private val MeterTextSecondary = Color(0xFF94A3B8)

/**
 * Global floating Crystal Liquid Glass Transfer Meter HUD for both:
 * 1) Online song / playlist downloads (DownloadUtil)
 * 2) Audio file exports (AudioExportCoordinator / SongExporter)
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun MatrixTransferMeterOverlay(
    downloadUtil: DownloadUtil,
    modifier: Modifier = Modifier,
) {
    val downloadSnapshot by downloadUtil.transferSnapshot.collectAsState()
    val exportState by AudioExportCoordinator.state.collectAsState()

    val hasAnyTransfer = downloadSnapshot != null || exportState != null
    var isMinimized by remember { mutableStateOf(false) }

    // Automatically re-expand if a brand new transfer starts while previously idle
    val isAnythingRunning = (downloadSnapshot?.status == TransferStatus.RUNNING) ||
        (exportState?.status == TransferStatus.RUNNING)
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
                        onMinimize = { isMinimized = true },
                        onCancelOrDismiss = { AudioExportCoordinator.cancelOrDismiss() },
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
    val activeExport = exportState?.takeIf { it.status == TransferStatus.RUNNING }
    val activeDownload = downloadSnapshot?.takeIf { it.status == TransferStatus.RUNNING }

    val (icon, accent, primaryLabel, detailLabel) = when {
        activeExport != null -> {
            val pct = (activeExport.progress * 100f).roundToInt().coerceIn(0, 100)
            TransferPillSpec(
                Icons.Rounded.AudioFile,
                MeterIndigo,
                "Export $pct%",
                if (activeExport.speedBytesPerSec > 0L) formatTransferSpeed(activeExport.speedBytesPerSec) else "M4A",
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

    Surface(
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onExpand),
        shape = CircleShape,
        color = MeterSurfaceBg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
        shadowElevation = 10.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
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
                color = MeterTextPrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
            )
            if (detailLabel.isNotBlank()) {
                Text(
                    text = "• $detailLabel",
                    color = accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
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
        TransferStatus.RUNNING -> "ONLINE DOWNLOAD"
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
                    color = Color.White.copy(alpha = 0.08f),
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
    val itemProgress = if (item.percent >= 0f) (item.percent / 100f).coerceIn(0f, 1f) else 0f
    val statusText = when {
        item.state == Download.STATE_QUEUED -> "Queued"
        item.percent >= 0f -> "${item.percent.roundToInt()}%"
        else -> "…"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.045f))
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
                    color = MeterTextPrimary.copy(alpha = 0.92f),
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
                    color = if (item.state == Download.STATE_DOWNLOADING) MeterCyan else MeterTextSecondary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            NeonMeterProgressBar(
                progress = itemProgress,
                indeterminate = item.state == Download.STATE_DOWNLOADING && item.percent < 0f,
                primaryAccent = MeterCyan,
                secondaryAccent = MeterIndigo,
                height = 3.5.dp,
            )
        }
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
                .clickable(onClick = onCancel),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Cancel",
                tint = MeterTextSecondary,
                modifier = Modifier.size(13.dp),
            )
        }
    }
}

@Composable
private fun AudioExportMeterCard(
    state: AudioExportUiState,
    onMinimize: () -> Unit,
    onCancelOrDismiss: () -> Unit,
) {
    val primaryAccent = when (state.status) {
        TransferStatus.RUNNING -> MeterIndigo
        TransferStatus.COMPLETED -> MeterMint
        TransferStatus.FAILED -> MeterCoral
    }
    val secondaryAccent = when (state.status) {
        TransferStatus.RUNNING -> MeterCyan
        TransferStatus.COMPLETED -> MeterCyan
        TransferStatus.FAILED -> MeterCoral
    }

    val badgeLabel = when (state.status) {
        TransferStatus.RUNNING -> "AUDIO EXPORT · ${state.formatDetail.uppercase(Locale.ROOT)}"
        TransferStatus.COMPLETED -> "AUDIO EXPORTED"
        TransferStatus.FAILED -> "EXPORT FAILED"
    }

    val telemetryLine = when (state.status) {
        TransferStatus.RUNNING -> {
            val parts = buildList {
                add(state.stage)
                if (state.speedBytesPerSec > 0L) {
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
                "${state.stage}  •  ${formatBytesCompact(state.totalBytes)} (${state.formatDetail})"
            } else {
                state.stage
            }
        }

        TransferStatus.FAILED -> state.errorMessage ?: "Export failed"
    }

    TransferMeterGlassCard(
        badgeLabel = badgeLabel,
        badgeIcon = Icons.Rounded.AudioFile,
        batchChip = null,
        title = if (state.artist.isNotBlank()) "${state.title} — ${state.artist}" else state.title,
        telemetryLine = telemetryLine,
        progress = state.progress.coerceIn(0f, 1f),
        indeterminate = false,
        status = state.status,
        primaryAccent = primaryAccent,
        secondaryAccent = secondaryAccent,
        canMinimize = state.status == TransferStatus.RUNNING,
        canExpandQueue = false,
        isQueueExpanded = false,
        onToggleQueue = {},
        onMinimize = onMinimize,
        onCancelOrDismiss = onCancelOrDismiss,
        expandedContent = {},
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
    expandedContent: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MeterSurfaceBg,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                listOf(
                    primaryAccent.copy(alpha = 0.65f),
                    secondaryAccent.copy(alpha = 0.30f),
                    Color.White.copy(alpha = 0.14f),
                ),
            ),
        ),
        shadowElevation = 14.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            primaryAccent.copy(alpha = 0.10f),
                            Color.Transparent,
                            secondaryAccent.copy(alpha = 0.08f),
                        ),
                    ),
                )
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
                            letterSpacing = 0.6.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (batchChip != null) {
                            Surface(
                                color = primaryAccent.copy(alpha = 0.18f),
                                shape = CircleShape,
                                border = BorderStroke(0.5.dp, primaryAccent.copy(alpha = 0.45f)),
                            ) {
                                Text(
                                    text = batchChip,
                                    color = primaryAccent,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }

                    Text(
                        text = title,
                        color = MeterTextPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Text(
                        text = telemetryLine,
                        color = if (status == TransferStatus.FAILED) MeterCoral else MeterTextSecondary,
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
                    if (canExpandQueue) {
                        MeterMiniActionCircle(
                            icon = if (isQueueExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Toggle queue",
                            tint = MeterTextPrimary,
                            onClick = onToggleQueue,
                        )
                    } else if (canMinimize) {
                        MeterMiniActionCircle(
                            icon = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Minimize meter",
                            tint = MeterTextSecondary,
                            onClick = onMinimize,
                        )
                    }
                    MeterMiniActionCircle(
                        icon = Icons.Rounded.Close,
                        contentDescription = if (status == TransferStatus.RUNNING) "Cancel" else "Dismiss",
                        tint = if (status == TransferStatus.RUNNING) MeterCoral else MeterTextSecondary,
                        onClick = onCancelOrDismiss,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            NeonMeterProgressBar(
                progress = progress,
                indeterminate = indeterminate,
                primaryAccent = primaryAccent,
                secondaryAccent = secondaryAccent,
                height = 5.5.dp,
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
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.075f))
            .border(0.6.dp, Color.White.copy(alpha = 0.14f), CircleShape)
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
        modifier = Modifier.size(46.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 3.8.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            val topLeft = Offset(inset, inset)

            // Base track ring
            drawArc(
                color = Color.White.copy(alpha = 0.10f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )

            // Active sweep arc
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
                    color = MeterTextPrimary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun NeonMeterProgressBar(
    progress: Float,
    indeterminate: Boolean,
    primaryAccent: Color,
    secondaryAccent: Color,
    height: androidx.compose.ui.unit.Dp,
) {
    val animatedFill by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "linearFill",
    )
    val shimmerTransition = rememberInfiniteTransition(label = "barShimmer")
    val shimmerPhase by shimmerTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerPhase",
    )

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape),
    ) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)

        // Track
        drawRoundRect(
            color = Color.White.copy(alpha = 0.11f),
            cornerRadius = radius,
        )

        if (indeterminate) {
            val segW = size.width * 0.34f
            val left = (shimmerPhase * size.width) - segW * 0.5f
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        primaryAccent,
                        secondaryAccent,
                        Color.Transparent,
                    ),
                    startX = left,
                    endX = left + segW,
                ),
                topLeft = Offset(left.coerceIn(0f, size.width), 0f),
                size = Size(segW.coerceAtMost(size.width), size.height),
                cornerRadius = radius,
            )
        } else if (animatedFill > 0f) {
            val fillW = (size.width * animatedFill).coerceAtLeast(size.height)
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(primaryAccent, secondaryAccent, MeterMint),
                    startX = 0f,
                    endX = size.width,
                ),
                topLeft = Offset.Zero,
                size = Size(fillW, size.height),
                cornerRadius = radius,
            )
            // Moving specular highlight inside filled bar
            if (animatedFill < 0.995f) {
                val glowW = (fillW * 0.28f).coerceAtLeast(18.dp.toPx())
                val glowLeft = (shimmerPhase * fillW) - glowW * 0.5f
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.45f),
                            Color.Transparent,
                        ),
                        startX = glowLeft,
                        endX = glowLeft + glowW,
                    ),
                    topLeft = Offset(glowLeft.coerceIn(0f, fillW), 0f),
                    size = Size(glowW.coerceAtMost(fillW), size.height),
                    cornerRadius = radius,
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
