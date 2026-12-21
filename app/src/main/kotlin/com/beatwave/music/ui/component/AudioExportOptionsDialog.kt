/**
 * Matrix Wave — Audio Download Format, Bitrate & Save Path Picker Dialog (C) 2026
 * Licensed under GPL-3.0
 */

@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.beatwave.music.ui.component

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.beatwave.music.constants.DownloadParallelTracksKey
import com.beatwave.music.constants.DownloadSpeedProfileKey
import com.beatwave.music.constants.DownloadTurboSegmentsKey
import com.beatwave.music.constants.ExportAudioBitrateKbpsKey
import com.beatwave.music.constants.ExportAudioCustomFolderLabelKey
import com.beatwave.music.constants.ExportAudioCustomTreeUriKey
import com.beatwave.music.constants.ExportAudioFormatKey
import com.beatwave.music.playback.AudioExportCoordinator
import com.beatwave.music.playback.DownloadSpeedProfile
import com.beatwave.music.playback.DownloadUtil
import com.beatwave.music.utils.ExportAudioFormat
import com.beatwave.music.utils.SongExporter
import com.beatwave.music.utils.rememberPreference

@Composable
fun AudioExportOptionsDialog(
    songId: String,
    title: String,
    artist: String,
    downloadUtil: DownloadUtil,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme

    var storedFormat by rememberPreference(ExportAudioFormatKey, ExportAudioFormat.MP3.name)
    var selectedBitrate by rememberPreference(ExportAudioBitrateKbpsKey, 320)
    var customTreeUriStr by rememberPreference(ExportAudioCustomTreeUriKey, "")
    var customFolderLabel by rememberPreference(ExportAudioCustomFolderLabelKey, "")
    var storedSpeedProfile by rememberPreference(DownloadSpeedProfileKey, DownloadSpeedProfile.TURBO.name)
    var customParallelTracks by rememberPreference(DownloadParallelTracksKey, 0)
    var customTurboSegments by rememberPreference(DownloadTurboSegmentsKey, 0)
    var allowDuplicate by remember { mutableStateOf(false) }
    val selectedSpeedProfile = DownloadSpeedProfile.fromStored(storedSpeedProfile)

    LaunchedEffect(Unit) {
        AudioExportCoordinator.ensureObserving(context)
    }
    val downloadHistory by AudioExportCoordinator.history.collectAsState()
    val selectedFormat = ExportAudioFormat.fromStored(storedFormat)
    val existingDuplicate = remember(downloadHistory, songId, selectedFormat, selectedBitrate) {
        downloadHistory.firstOrNull {
            it.mediaId == songId && it.format == selectedFormat.name && it.bitrateKbps == selectedBitrate
        }
    }
    val hasCustomPath = customTreeUriStr.isNotBlank()
    val displayPath = if (hasCustomPath) {
        customFolderLabel.ifBlank {
            runCatching { SongExporter.readableTreeLabel(Uri.parse(customTreeUriStr)) }
                .getOrDefault("Custom Folder")
        }
    } else {
        SongExporter.DEFAULT_DISPLAY_PATH
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        if (treeUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            customTreeUriStr = treeUri.toString()
            customFolderLabel = SongExporter.readableTreeLabel(treeUri)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            shape = RoundedCornerShape(26.dp),
            color = scheme.surfaceContainerHigh,
            border = BorderStroke(0.8.dp, scheme.onSurface.copy(alpha = 0.12f)),
            tonalElevation = 8.dp,
            shadowElevation = 20.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(scheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AudioFile,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Download Audio File",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurface,
                            maxLines = 1,
                        )
                        Text(
                            text = if (artist.isNotBlank()) "$title — $artist" else title,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(scheme.onSurface.copy(alpha = 0.08f))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                HorizontalDivider(thickness = 0.6.dp, color = scheme.onSurface.copy(alpha = 0.09f))

                // 1. Format selector (MP3 / M4A / WAV)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Audio Format",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ExportAudioFormat.entries.forEach { fmt ->
                            val isSelected = fmt == selectedFormat
                            val sub = when (fmt) {
                                ExportAudioFormat.MP3 -> "Universal"
                                ExportAudioFormat.M4A -> "AAC Fast"
                                ExportAudioFormat.WAV -> "Lossless"
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { storedFormat = fmt.name },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) scheme.primary else scheme.surfaceContainer,
                                border = BorderStroke(
                                    width = if (isSelected) 1.dp else 0.7.dp,
                                    color = if (isSelected) scheme.primary else scheme.onSurface.copy(alpha = 0.12f),
                                ),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = fmt.displayName,
                                        color = if (isSelected) scheme.onPrimary else scheme.onSurface,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = sub,
                                        color = if (isSelected) {
                                            scheme.onPrimary.copy(alpha = 0.82f)
                                        } else {
                                            scheme.onSurfaceVariant
                                        },
                                        fontSize = 10.sp,
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Bitrate selector (for MP3 & M4A)
                if (selectedFormat.supportsBitrate) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Audio Bitrate",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onSurface,
                            )
                            Text(
                                text = when (selectedBitrate) {
                                    320 -> "Studio Quality"
                                    256 -> "High Quality"
                                    192 -> "Balanced"
                                    else -> "Compact Size"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = scheme.primary,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            SongExporter.SUPPORTED_BITRATES_KBPS.forEach { kbps ->
                                val isSelected = selectedBitrate == kbps
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { selectedBitrate = kbps },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) {
                                        scheme.primary.copy(alpha = 0.20f)
                                    } else {
                                        scheme.surfaceContainer
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 1.1.dp else 0.7.dp,
                                        color = if (isSelected) scheme.primary else scheme.onSurface.copy(alpha = 0.12f),
                                    ),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Text(
                                            text = "$kbps",
                                            color = if (isSelected) scheme.primary else scheme.onSurface,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "kbps",
                                            color = if (isSelected) scheme.primary.copy(alpha = 0.85f) else scheme.onSurfaceVariant,
                                            fontSize = 9.5.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2.5 Download Speed Engine (Balanced / Turbo / Ultra / Auto)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Download Speed",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                        )
                        Text(
                            text = "${selectedSpeedProfile.defaultSegmentsPerFile}× multi-thread",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = scheme.primary,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        DownloadSpeedProfile.entries.forEach { profile ->
                            val isSelected = profile == selectedSpeedProfile
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        storedSpeedProfile = profile.name
                                        customParallelTracks = 0
                                        customTurboSegments = 0
                                    },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) {
                                    scheme.primary.copy(alpha = 0.20f)
                                } else {
                                    scheme.surfaceContainer
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.1.dp else 0.7.dp,
                                    color = if (isSelected) scheme.primary else scheme.onSurface.copy(alpha = 0.12f),
                                ),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 7.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = profile.displayName,
                                        color = if (isSelected) scheme.primary else scheme.onSurface,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = if (profile == DownloadSpeedProfile.ADAPTIVE) "Smart" else "${profile.defaultSegmentsPerFile}×",
                                        color = if (isSelected) scheme.primary.copy(alpha = 0.85f) else scheme.onSurfaceVariant,
                                        fontSize = 9.5.sp,
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Save Folder Location (Default: Music / Matrix Wave + Custom Folder Picker)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Save Location",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(15.dp),
                        color = scheme.surfaceContainer,
                        border = BorderStroke(0.7.dp, scheme.onSurface.copy(alpha = 0.10f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayPath,
                                    color = scheme.onSurface,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (hasCustomPath) "Custom folder" else "Default local storage folder",
                                    color = scheme.onSurfaceVariant,
                                    fontSize = 10.5.sp,
                                )
                            }
                            if (hasCustomPath) {
                                Surface(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            customTreeUriStr = ""
                                            customFolderLabel = ""
                                        },
                                    shape = CircleShape,
                                    color = scheme.onSurface.copy(alpha = 0.08f),
                                ) {
                                    Box(
                                        modifier = Modifier.size(28.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.RestartAlt,
                                            contentDescription = "Reset to Music/Matrix Wave",
                                            tint = scheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { folderPickerLauncher.launch(null) },
                                shape = RoundedCornerShape(999.dp),
                                color = scheme.primary.copy(alpha = 0.15f),
                                border = BorderStroke(0.7.dp, scheme.primary.copy(alpha = 0.45f)),
                            ) {
                                Text(
                                    text = "Change",
                                    color = scheme.primary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }

                if (existingDuplicate != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = scheme.tertiaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { allowDuplicate = !allowDuplicate }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (allowDuplicate) {
                                    "Duplicate allowed — will save another copy"
                                } else {
                                    "Already downloaded (${existingDuplicate.filePath}). Tap to re-download anyway."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onTertiaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))

                // Primary Action Button
                val ctaLabel = if (selectedFormat.supportsBitrate) {
                    "Download ${selectedFormat.displayName} · ${selectedBitrate} kbps"
                } else {
                    "Download ${selectedFormat.displayName} (Lossless)"
                }

                Button(
                    onClick = {
                        val treeUri = customTreeUriStr.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
                        AudioExportCoordinator.startExport(
                            context = context,
                            songId = songId,
                            title = title,
                            artist = artist,
                            format = selectedFormat,
                            bitrateKbps = selectedBitrate,
                            customTreeUri = treeUri,
                            customFolderLabel = customFolderLabel.takeIf { it.isNotBlank() },
                            downloadUtil = downloadUtil,
                            allowDuplicate = allowDuplicate,
                        )
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = scheme.primary,
                        contentColor = scheme.onPrimary,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = ctaLabel,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                    )
                }
            }
        }
    }
}
