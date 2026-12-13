/**
 * Matrix Wave — Video & IPTV Module (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.screens.video

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.beatwave.music.constants.SubtitleAutoActivateKey
import com.beatwave.music.constants.SubtitleOpenSubtitlesApiKey
import com.beatwave.music.constants.SubtitlePreferredLanguageKey
import com.beatwave.music.constants.VideoAutoPipKey
import com.beatwave.music.constants.VideoAutoSyncEnabledKey
import com.beatwave.music.constants.VideoAutoSyncIntervalHoursKey
import com.beatwave.music.constants.VideoBackgroundAudioKey
import com.beatwave.music.constants.VideoDecoderModeKey
import com.beatwave.music.constants.VideoDefaultSortKey
import com.beatwave.music.constants.VideoGesturesEnabledKey
import com.beatwave.music.constants.VideoPlayerThemeIconColorKey
import com.beatwave.music.constants.VideoResumePlaybackKey
import com.beatwave.music.ui.component.MatrixGlassCard
import com.beatwave.music.utils.rememberPreference
import com.beatwave.music.video.engine.DeviceCodecCapabilities
import com.beatwave.music.video.engine.VideoDecoderMode
import com.beatwave.music.video.local.LocalVideoSortMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoSettingsScreen(
    navController: NavController,
    viewModel: VideoHubViewModel = hiltViewModel(),
) {
    var autoSyncEnabled by rememberPreference(VideoAutoSyncEnabledKey, defaultValue = true)
    var syncIntervalHours by rememberPreference(VideoAutoSyncIntervalHoursKey, defaultValue = 24)
    var resumePlayback by rememberPreference(VideoResumePlaybackKey, defaultValue = true)
    var gesturesEnabled by rememberPreference(VideoGesturesEnabledKey, defaultValue = true)
    var videoPlayerThemeIcons by rememberPreference(VideoPlayerThemeIconColorKey, defaultValue = true)
    var defaultSortName by rememberPreference(VideoDefaultSortKey, defaultValue = LocalVideoSortMode.DATE.name)
    var decoderModeKey by rememberPreference(VideoDecoderModeKey, defaultValue = VideoDecoderMode.AUTO.key)
    var backgroundAudio by rememberPreference(VideoBackgroundAudioKey, defaultValue = false)
    var autoPip by rememberPreference(VideoAutoPipKey, defaultValue = true)
    var subtitleAutoActivate by rememberPreference(SubtitleAutoActivateKey, defaultValue = true)
    var subtitlePreferredLang by rememberPreference(SubtitlePreferredLanguageKey, defaultValue = "en")
    var openSubtitlesKey by rememberPreference(SubtitleOpenSubtitlesApiKey, defaultValue = "")
    val ffmpegAvailable = remember { DeviceCodecCapabilities.isFfmpegAvailable() }

    val excludedFolders by viewModel.excludedFolders.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val dailyHealthSummary by viewModel.dailyHealthSummary.collectAsState()
    val isProbingHealth by viewModel.isProbingHealth.collectAsState()
    var confirmClearHistory by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Video & IPTV Settings") },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Automatic Playlist Synchronization
            MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Background IPTV Auto-Sync",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Refresh remote playlists via WorkManager when connected & battery is healthy",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = autoSyncEnabled,
                            onCheckedChange = {
                                autoSyncEnabled = it
                                viewModel.updateBackgroundSyncSchedule(it, syncIntervalHours)
                            },
                        )
                    }

                    if (autoSyncEnabled) {
                        Text(
                            text = "Synchronization Interval",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf(6, 12, 24, 48)) { hrs ->
                                FilterChip(
                                    selected = syncIntervalHours == hrs,
                                    onClick = {
                                        syncIntervalHours = hrs
                                        viewModel.updateBackgroundSyncSchedule(true, hrs)
                                    },
                                    label = { Text("Every ${hrs}h") },
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { viewModel.syncAllPlaylists() },
                        enabled = !isSyncing && playlists.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null)
                        Spacer(Modifier.padding(horizontal = 4.dp))
                        Text(if (isSyncing) "Syncing Playlists..." else "Sync All Auto-Enabled Playlists (${playlists.size})")
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Daily Automatic Channel Health Check",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "Scans all integrated IPTV channels daily & notifies you if dead channels are found",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = dailyHealthSummary.enabled,
                            onCheckedChange = { viewModel.setDailyHealthCheckEnabled(it) },
                        )
                    }

                    OutlinedButton(
                        onClick = { viewModel.runDailyHealthCheckSweepNow() },
                        enabled = !isProbingHealth,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.NetworkCheck, contentDescription = null)
                        Spacer(Modifier.padding(horizontal = 4.dp))
                        Text(if (isProbingHealth) "Checking Channels..." else "Run Daily Channel Health Check Now")
                    }
                }
            }

            // Private Vault Quick Shortcut
            MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Private Channel & Video Vault",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Hide & lock personal videos and private IPTV channels in PIN-protected categories.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = { navController.navigate("video/vault") },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null)
                        Spacer(Modifier.padding(horizontal = 4.dp))
                        Text("Open Private Vault")
                    }
                }
            }

            // Playback Preferences
            MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Player & Gestures",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Resume Local Videos", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Continue watching from your last saved position",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = resumePlayback, onCheckedChange = { resumePlayback = it })
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Swipe & Double-Tap Gestures", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Brightness (left), Volume (right), horizontal seek & ±10s double-tap",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = gesturesEnabled, onCheckedChange = { gesturesEnabled = it })
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Theme-Shifting Player Icons", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Tint all video player icons & neon wave seekbar to follow the active app theme",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = videoPlayerThemeIcons, onCheckedChange = { videoPlayerThemeIcons = it })
                    }

                    Text(
                        text = "Default Local Video Sort",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(LocalVideoSortMode.entries) { mode ->
                            FilterChip(
                                selected = defaultSortName == mode.name,
                                onClick = {
                                    defaultSortName = mode.name
                                    viewModel.setLocalSortMode(mode)
                                },
                                label = { Text(mode.label) },
                            )
                        }
                    }
                }
            }

            // Universal Video Engine & Decoder Fallback
            MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Universal Video Engine",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (ffmpegAvailable) {
                            "FFmpeg Software Extension: Active (HW + SW automatic fallback enabled)"
                        } else {
                            "System MediaCodec engine active"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(VideoDecoderMode.entries) { mode ->
                            FilterChip(
                                selected = decoderModeKey == mode.key,
                                onClick = { decoderModeKey = mode.key },
                                label = { Text(mode.label) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Background Audio Playback", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Keep playing video audio when app goes to background",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = backgroundAudio, onCheckedChange = { backgroundAudio = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto Picture-in-Picture", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Automatically enter PiP when leaving while playing",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = autoPip, onCheckedChange = { autoPip = it })
                    }
                }
            }

            // Subtitle Discovery & AI Settings
            MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Subtitles & AI Discovery",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Activate Local Subtitles", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Automatically match sidecar & cached subtitles when opening videos",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = subtitleAutoActivate, onCheckedChange = { subtitleAutoActivate = it })
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("en" to "English", "bn" to "Bengali", "hi" to "Hindi", "es" to "Spanish", "ar" to "Arabic")) { (code, name) ->
                            FilterChip(
                                selected = subtitlePreferredLang == code,
                                onClick = { subtitlePreferredLang = code },
                                label = { Text(name) },
                            )
                        }
                    }
                    androidx.compose.material3.OutlinedTextField(
                        value = openSubtitlesKey,
                        onValueChange = { openSubtitlesKey = it.trim() },
                        label = { Text("OpenSubtitles API Key (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = { navController.navigate("settings/ai") },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Configure AI Translation & Whisper STT")
                    }
                }
            }

            // Hidden / Excluded Local Video Folders
            MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Hidden Video Folders (${excludedFolders.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (excludedFolders.isEmpty()) {
                        Text(
                            text = "No folders hidden. Hide any folder from the Video Folder Browser.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        excludedFolders.forEach { path ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(path, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                TextButton(onClick = { viewModel.includeFolder(path) }) {
                                    Icon(Icons.Rounded.Visibility, contentDescription = null)
                                    Spacer(Modifier.padding(horizontal = 2.dp))
                                    Text("Restore")
                                }
                            }
                        }
                    }
                }
            }

            // History Management
            OutlinedButton(
                onClick = { confirmClearHistory = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = Color(0xFFF87171))
                Spacer(Modifier.padding(horizontal = 4.dp))
                Text("Clear Video & IPTV Playback History", color = Color(0xFFF87171))
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Clear Video History?") },
            text = { Text("This clears Continue Watching progress and video playback history. Saved IPTV playlists and local files are unaffected.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClearHistory = false
                        viewModel.clearPlaybackHistory()
                    },
                ) {
                    Text("Clear", color = Color(0xFFF87171))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) { Text("Cancel") }
            },
        )
    }
}
