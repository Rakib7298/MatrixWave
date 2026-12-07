/**
 * Matrix Wave — Video & IPTV Module (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.screens.video

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.beatwave.music.ui.component.MatrixGlassCard
import com.beatwave.music.ui.theme.LocalMatrixPalette
import com.beatwave.music.video.data.ChannelHealthStates
import com.beatwave.music.video.data.IptvChannelEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Advanced IPTV Channel Details Sheet.
 * Displays ONLY real parsed or actually measured metadata — never fabricates missing fields.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IptvChannelDetailsSheet(
    channel: IptvChannelEntity,
    playlistName: String,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onProbeHealth: () -> Unit,
    onDeleteChannel: () -> Unit,
    onDismiss: () -> Unit,
    onMoveToVault: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val palette = LocalMatrixPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirmDelete by remember { mutableStateOf(false) }

    val dateFormatter = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surfaceDeep,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header with logo, title, category, real health badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surfaceCard),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!channel.logoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = channel.logoUrl,
                            contentDescription = channel.name,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Fit,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.LiveTv,
                            contentDescription = null,
                            tint = palette.secondaryAccent,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = listOfNotNull(
                            channel.groupTitle,
                            channel.country,
                            channel.language,
                        ).joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ChannelHealthPill(
                    status = channel.healthStatus,
                    connectTimeMs = channel.connectTimeMs,
                )
            }

            // Primary Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        onDismiss()
                        onPlay()
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.padding(horizontal = 3.dp))
                    Text("Play Channel")
                }
                OutlinedButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (channel.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = if (channel.isFavorite) Color(0xFFF43F5E) else MaterialTheme.colorScheme.primary,
                    )
                }
                OutlinedButton(onClick = onProbeHealth) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Check Health")
                }
                if (onMoveToVault != null) {
                    OutlinedButton(
                        onClick = {
                            onMoveToVault()
                            onDismiss()
                        },
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = "Move to Private Vault")
                    }
                }
            }

            // Stream & Source Details
            MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Channel & Stream Info",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    DetailRow("Source Playlist", playlistName)
                    DetailRow("Stream Format", detectStreamFormatLabel(channel.streamUrl))
                    DetailRow("Stream Type", if (channel.isLiveStream) "Live IPTV" else "On-Demand / VOD")
                    channel.channelNumber?.let { DetailRow("Channel Number", "#$it") }
                    channel.tvgId?.let { DetailRow("EPG ID", it) }
                    channel.epgTitle?.let { DetailRow("Now Playing (EPG)", it) }
                    channel.epgNextTitle?.let { DetailRow("Up Next (EPG)", it) }
                }
            }

            // Real Measured Connection & Codec Telemetry (Only shown when actually measured)
            MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Measured Connection & Playback Telemetry",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    DetailRow("Availability", channel.healthStatus)
                    DetailRow(
                        "HTTP Connect Time",
                        channel.connectTimeMs?.let { "$it ms (probe)" } ?: "Untested",
                    )
                    DetailRow(
                        "Stream Startup Time",
                        channel.startupTimeMs?.let { "$it ms (player)" } ?: "Not measured yet",
                    )
                    DetailRow(
                        "Last Tested",
                        channel.lastTestedAt?.let { dateFormatter.format(Date(it)) } ?: "Never",
                    )
                    DetailRow(
                        "Last Successful Play",
                        channel.lastPlayedAt?.let { dateFormatter.format(Date(it)) } ?: "Never",
                    )
                    DetailRow("Success / Failures", "${channel.successCount} / ${channel.failureCount}")
                    if (channel.resolution != null || channel.videoCodec != null || channel.audioCodec != null || channel.bitrateKbps != null) {
                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                        channel.resolution?.let { DetailRow("Observed Resolution", it) }
                        channel.videoCodec?.let { DetailRow("Video Codec", it) }
                        channel.audioCodec?.let { DetailRow("Audio Codec", it) }
                        channel.bitrateKbps?.let { DetailRow("Observed Bitrate", "$it kbps") }
                    }
                }
            }

            // Secondary Actions (Copy URL / Remove Channel)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Stream URL", channel.streamUrl))
                        Toast.makeText(context, "Stream URL copied", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.padding(horizontal = 3.dp))
                    Text("Copy URL")
                }
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = Color(0xFFF87171),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.padding(horizontal = 3.dp))
                    Text("Remove", color = Color(0xFFF87171))
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Remove Channel?") },
            text = { Text("Delete \"${channel.name}\" from your saved IPTV channels?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDismiss()
                        onDeleteChannel()
                    },
                ) {
                    Text("Remove", color = Color(0xFFF87171))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
fun ChannelHealthPill(
    status: String,
    connectTimeMs: Long?,
    modifier: Modifier = Modifier,
) {
    val (label, color) = when (status) {
        ChannelHealthStates.ONLINE -> (connectTimeMs?.let { "${it}ms" } ?: "Online") to Color(0xFF34D399)
        ChannelHealthStates.TIMEOUT -> "Timeout" to Color(0xFFFBBF24)
        ChannelHealthStates.UNREACHABLE,
        ChannelHealthStates.ERROR,
        -> "Offline" to Color(0xFFF87171)
        else -> "Untested" to Color(0xFF94A3B8)
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
    ) {
        Text(
            text = label,
            color = color,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun detectStreamFormatLabel(url: String): String {
    val lower = url.lowercase().substringBefore('?')
    return when {
        lower.endsWith(".m3u8") -> "HLS (.m3u8)"
        lower.endsWith(".mpd") -> "MPEG-DASH (.mpd)"
        lower.endsWith(".ts") -> "MPEG-TS (.ts)"
        lower.endsWith(".mp4") -> "MP4"
        lower.endsWith(".mkv") -> "Matroska (.mkv)"
        lower.startsWith("rtsp://") -> "RTSP"
        else -> "HTTP Stream"
    }
}
