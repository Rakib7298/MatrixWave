/**
 * BeatWave / Matrix Wave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.ui.menu

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.beatwave.music.LocalDownloadUtil
import com.beatwave.music.R
import com.beatwave.music.constants.EightDDepthKey
import com.beatwave.music.constants.EightDEnabledKey
import com.beatwave.music.constants.EightDRotationHzKey
import com.beatwave.music.constants.ExportAudioBitrateKbpsKey
import com.beatwave.music.constants.ExportAudioFormatKey
import com.beatwave.music.models.MediaMetadata
import com.beatwave.music.playback.AudioExportCoordinator
import com.beatwave.music.playback.TransferStatus
import com.beatwave.music.playback.audio.EightDAudioProcessor
import com.beatwave.music.ui.component.AudioExportOptionsDialog
import com.beatwave.music.ui.component.EightDDialog
import com.beatwave.music.ui.component.Material3MenuItemData
import com.beatwave.music.utils.ExportAudioFormat
import com.beatwave.music.utils.rememberPreference

/**
 * The "export this track" (MP3/M4A/WAV with bitrate & folder picker) and "8D audio"
 * menu rows shared between [PlayerMenu] and [OldPlayerMenu].
 */
@Composable
fun rememberAudioToolsMenuItems(
    mediaMetadata: MediaMetadata,
): List<Material3MenuItemData> {
    val downloadUtil = LocalDownloadUtil.current

    val exportUiState by AudioExportCoordinator.state.collectAsState()
    val isExporting = exportUiState?.status == TransferStatus.RUNNING
    val (storedFormat) = rememberPreference(ExportAudioFormatKey, ExportAudioFormat.MP3.name)
    val (storedBitrate) = rememberPreference(ExportAudioBitrateKbpsKey, 320)
    val currentFormat = ExportAudioFormat.fromStored(storedFormat)
    var showExportDialog by rememberSaveable { mutableStateOf(false) }

    if (showExportDialog) {
        AudioExportOptionsDialog(
            songId = mediaMetadata.id,
            title = mediaMetadata.title,
            artist = mediaMetadata.artists.joinToString { it.name },
            downloadUtil = downloadUtil,
            onDismiss = { showExportDialog = false },
        )
    }

    val (eightDEnabled, onEightDEnabledChange) = rememberPreference(
        EightDEnabledKey,
        defaultValue = false,
    )
    val (eightDRotationHz, onEightDRotationHzChange) = rememberPreference(
        EightDRotationHzKey,
        defaultValue = 0.125f,
    )
    val (eightDDepth, onEightDDepthChange) = rememberPreference(
        EightDDepthKey,
        defaultValue = EightDAudioProcessor.DEFAULT_DEPTH,
    )
    var showEightDDialog by rememberSaveable { mutableStateOf(false) }

    if (showEightDDialog) {
        EightDDialog(
            enabled = eightDEnabled,
            rotationHz = eightDRotationHz,
            depth = eightDDepth,
            onEnabledChange = onEightDEnabledChange,
            onRotationHzChange = onEightDRotationHzChange,
            onDepthChange = onEightDDepthChange,
            onDismiss = { showEightDDialog = false },
        )
    }

    val formatSummary = if (currentFormat.supportsBitrate) {
        "${currentFormat.displayName} · ${storedBitrate} kbps · Music/Matrix Wave"
    } else {
        "${currentFormat.displayName} Lossless · Music/Matrix Wave"
    }

    return listOf(
        Material3MenuItemData(
            title = {
                Text(
                    text = if (isExporting) {
                        stringResource(R.string.export_audio_in_progress)
                    } else {
                        stringResource(R.string.export_audio)
                    }
                )
            },
            description = { Text(text = formatSummary) },
            icon = {
                Icon(
                    painter = painterResource(R.drawable.download),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            },
            onClick = {
                if (!isExporting) {
                    showExportDialog = true
                }
            },
        ),
        Material3MenuItemData(
            title = { Text(text = stringResource(R.string.eight_d_audio)) },
            description = {
                Text(
                    text = if (eightDEnabled) {
                        stringResource(R.string.eight_d_audio_on)
                    } else {
                        stringResource(R.string.eight_d_audio_desc)
                    }
                )
            },
            icon = {
                Icon(
                    painter = painterResource(R.drawable.spatial_tracking_apple),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            },
            trailingContent = {
                Switch(checked = eightDEnabled, onCheckedChange = onEightDEnabledChange)
            },
            onClick = { showEightDDialog = true },
        ),
    )
}
