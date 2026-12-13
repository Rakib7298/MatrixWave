/**
 * Matrix Wave Player — Music Player Download Action Button (C) 2026
 * Licensed under GPL-3.0
 */

@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.beatwave.music.ui.component

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.beatwave.music.LocalDownloadUtil
import com.beatwave.music.models.MediaMetadata
import com.beatwave.music.playback.AudioExportCoordinator
import com.beatwave.music.playback.TransferStatus

/**
 * Dedicated Download button placed immediately beside the Favorite button.
 * Matches circular glass styling, supports local audio copy/export & authorized online downloads,
 * shows real-time progress / downloaded state, prevents duplicate downloads, and respects DRM restrictions.
 */
@Composable
fun TrackDownloadActionButton(
    mediaMetadata: MediaMetadata?,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    iconSize: Dp = 20.dp,
    showCircleFrame: Boolean = true,
) {
    val context = LocalContext.current
    val downloadUtil = LocalDownloadUtil.current
    val exportState by AudioExportCoordinator.state.collectAsState()
    val downloadHistory by AudioExportCoordinator.history.collectAsState()
    val downloadTasks by AudioExportCoordinator.tasks.collectAsState()

    var showOptionsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        AudioExportCoordinator.ensureObserving(context)
    }

    val songId = mediaMetadata?.id
    val isActiveForSong = songId != null && (
        (exportState?.songId == songId && exportState?.status == TransferStatus.RUNNING) ||
            downloadTasks.any { it.mediaId == songId && (it.status == "RUNNING" || it.status == "QUEUED") }
        )
    val activeProgress = if (exportState?.songId == songId && exportState?.status == TransferStatus.RUNNING) {
        exportState?.progress ?: 0f
    } else {
        0f
    }
    val isAlreadyDownloaded = songId != null && downloadHistory.any { it.mediaId == songId }

    val isDrmBlocked = songId?.lowercase()?.let {
        it.contains("widevine") || it.contains("playready") || it.contains(".wvm")
    } == true

    if (showOptionsDialog && mediaMetadata != null) {
        AudioExportOptionsDialog(
            songId = mediaMetadata.id,
            title = mediaMetadata.title,
            artist = mediaMetadata.artists.joinToString(", ") { it.name },
            downloadUtil = downloadUtil,
            onDismiss = { showOptionsDialog = false },
        )
    }

    val frameModifier = if (showCircleFrame) {
        val accent = when {
            isActiveForSong -> Color(0xFF38BDF8)
            isAlreadyDownloaded -> Color(0xFF34D399)
            else -> tint
        }
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(
                if (isActiveForSong || isAlreadyDownloaded) accent.copy(alpha = 0.20f)
                else tint.copy(alpha = 0.12f),
            )
            .border(
                width = 0.8.dp,
                color = if (isActiveForSong || isAlreadyDownloaded) accent.copy(alpha = 0.55f)
                else tint.copy(alpha = 0.20f),
                shape = CircleShape,
            )
    } else {
        Modifier.size(size)
    }

    Box(
        modifier = modifier.then(frameModifier),
        contentAlignment = Alignment.Center,
    ) {
        IconButton(
            onClick = {
                when {
                    mediaMetadata == null -> {
                        Toast.makeText(context, "No active track to download", Toast.LENGTH_SHORT).show()
                    }
                    isDrmBlocked -> {
                        Toast.makeText(context, "DRM-protected tracks cannot be downloaded", Toast.LENGTH_SHORT).show()
                    }
                    isActiveForSong -> {
                        Toast.makeText(context, "Download in progress…", Toast.LENGTH_SHORT).show()
                    }
                    else -> {
                        showOptionsDialog = true
                    }
                }
            },
        ) {
            when {
                isActiveForSong -> {
                    CircularProgressIndicator(
                        progress = { activeProgress.coerceIn(0.05f, 1f) },
                        modifier = Modifier.size(iconSize),
                        color = Color(0xFF38BDF8),
                        strokeWidth = 2.dp,
                    )
                }
                isAlreadyDownloaded -> {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Downloaded",
                        tint = Color(0xFF34D399),
                        modifier = Modifier.size(iconSize),
                    )
                }
                else -> {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = "Download",
                        tint = tint,
                        modifier = Modifier.size(iconSize),
                    )
                }
            }
        }
    }
}
