/**
 * Matrix Wave (BeatWave Derivative) (C) 2026
 * Licensed under GPL-3.0
 */

@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.beatwave.music.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.offline.Download
import androidx.navigation.NavController
import com.beatwave.music.LocalDownloadUtil
import com.beatwave.music.constants.MatrixBassBoostStrengthKey
import com.beatwave.music.constants.MatrixVisualizerEnabledKey
import com.beatwave.music.constants.MatrixVisualizerStyleKey
import com.beatwave.music.playback.PlayerConnection
import com.beatwave.music.ui.component.MatrixGlassCard
import com.beatwave.music.ui.component.MediaSourceBadge
import com.beatwave.music.ui.component.visualizer.MatrixAudioVisualizer
import com.beatwave.music.ui.component.visualizer.MatrixVisualizerStyle
import com.beatwave.music.ui.theme.LocalMatrixPalette
import com.beatwave.music.utils.MediaSourceResolver
import com.beatwave.music.utils.rememberPreference
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Unified Matrix Audio Tools bottom sheet:
 * - Real-time 10-style PCM Audio Visualizer toggle & picker (with live preview)
 * - Dedicated DSP Low-Shelf Bass Boost (0..100%)
 * - Playback Speed (0.5x..2.0x) and Pitch (0.5x..2.0x)
 * - Direct launcher to BeatWave's 10+ band Parametric Equalizer
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatrixAudioToolsSheet(
    playerConnection: PlayerConnection,
    isPlaying: Boolean,
    onOpenEqualizer: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val palette = LocalMatrixPalette.current

    var bassBoostStrength by rememberPreference(MatrixBassBoostStrengthKey, defaultValue = 0f)
    var visualizerEnabled by rememberPreference(MatrixVisualizerEnabledKey, defaultValue = true)
    var visualizerStyleName by rememberPreference(
        MatrixVisualizerStyleKey,
        defaultValue = MatrixVisualizerStyle.NEON_BARS.name,
    )
    val selectedStyle = remember(visualizerStyleName) {
        MatrixVisualizerStyle.fromNameOrDefault(visualizerStyleName)
    }

    val currentParams = playerConnection.player.playbackParameters
    var speed by remember(currentParams.speed) { mutableFloatStateOf(currentParams.speed.coerceIn(0.5f, 2.0f)) }
    var pitch by remember(currentParams.pitch) { mutableFloatStateOf(currentParams.pitch.coerceIn(0.5f, 2.0f)) }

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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = palette.primaryAccent,
                    )
                    Text(
                        text = "Matrix Audio Tools",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenEqualizer()
                    },
                ) {
                    Icon(imageVector = Icons.Rounded.Tune, contentDescription = null)
                    Spacer(Modifier.padding(horizontal = 3.dp))
                    Text("Parametric EQ")
                }
            }

            // 1. Real-Time 10-Style Visualizer Section
            MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Real-Time Audio Visualizer",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Live PCM FFT • 10 styles • Zero mic permission",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = visualizerEnabled,
                            onCheckedChange = { visualizerEnabled = it },
                        )
                    }

                    if (visualizerEnabled) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(88.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = palette.backgroundBase.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, palette.glassRimHighlight.copy(alpha = 0.35f)),
                        ) {
                            Box(modifier = Modifier.padding(8.dp)) {
                                MatrixAudioVisualizer(
                                    style = selectedStyle,
                                    isPlaying = isPlaying,
                                )
                            }
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 2.dp),
                        ) {
                            items(MatrixVisualizerStyle.entries) { style ->
                                FilterChip(
                                    selected = style == selectedStyle,
                                    onClick = { visualizerStyleName = style.name },
                                    label = { Text(style.displayName) },
                                )
                            }
                        }
                    }
                }
            }

            // 2. Bass Boost DSP Section
            MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Bass Boost (85 Hz Low-Shelf DSP)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${(bassBoostStrength * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.primaryAccent,
                        )
                    }
                    Slider(
                        value = bassBoostStrength.coerceIn(0f, 1f),
                        onValueChange = { bassBoostStrength = it },
                        valueRange = 0f..1f,
                    )
                }
            }

            // 3. Playback Speed & Pitch Controls
            MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Tempo & Pitch",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = palette.primaryAccent.copy(alpha = 0.16f),
                            modifier = Modifier.clickable {
                                speed = 1.0f
                                pitch = 1.0f
                                playerConnection.player.playbackParameters = PlaybackParameters(1.0f, 1.0f)
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(imageVector = Icons.Rounded.Refresh, contentDescription = null)
                                Text("Reset", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Speed", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = String.format(Locale.US, "%.2fx", speed),
                            color = palette.primaryAccent,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Slider(
                        value = speed,
                        onValueChange = {
                            speed = it
                            playerConnection.player.playbackParameters = PlaybackParameters(speed, pitch)
                        },
                        valueRange = 0.5f..2.0f,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Pitch", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = String.format(Locale.US, "%.2fx", pitch),
                            color = palette.secondaryAccent,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Slider(
                        value = pitch,
                        onValueChange = {
                            pitch = it
                            playerConnection.player.playbackParameters = PlaybackParameters(speed, pitch)
                        },
                        valueRange = 0.5f..2.0f,
                    )
                }
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Done")
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

/**
 * Compact Matrix Player strip dropped cleanly into both classic Player and PlayerV2:
 * - Unambiguous source badge (`Local` / `Downloaded` / `Cached` / `Online`)
 * - 1-tap Audio Tools & Visualizer sheet launcher (showing live Bass Boost % when active)
 * - Optional real-time 10-style PCM audio visualizer bar (tap to cycle style)
 */
@Composable
fun MatrixPlayerStrip(
    playerConnection: PlayerConnection,
    mediaId: String,
    isLocal: Boolean,
    isDownloadedInDb: Boolean,
    isPlaying: Boolean,
    navController: NavController,
    onCollapsePlayer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMatrixPalette.current
    val download by LocalDownloadUtil.current.getDownload(mediaId).collectAsState(initial = null)
    val isDownloaded = isDownloadedInDb || download?.state == Download.STATE_COMPLETED
    val isCached = remember(mediaId, isLocal, isDownloaded) {
        if (isLocal || isDownloaded || mediaId.isBlank()) false
        else runCatching {
            playerConnection.service.playerCache.getCachedBytes(mediaId, 0L, Long.MAX_VALUE) > 0L
        }.getOrDefault(false)
    }
    val sourceType = remember(mediaId, isLocal, isDownloaded, isCached) {
        MediaSourceResolver.resolve(
            id = mediaId,
            isLocal = isLocal,
            isDownloaded = isDownloaded,
            isCached = isCached,
        )
    }

    val (visualizerEnabled) = rememberPreference(MatrixVisualizerEnabledKey, defaultValue = true)
    var visualizerStyleName by rememberPreference(
        MatrixVisualizerStyleKey,
        defaultValue = MatrixVisualizerStyle.NEON_BARS.name,
    )
    val (bassBoostStrength) = rememberPreference(MatrixBassBoostStrengthKey, defaultValue = 0f)
    val selectedStyle = remember(visualizerStyleName) {
        MatrixVisualizerStyle.fromNameOrDefault(visualizerStyleName)
    }
    var showAudioTools by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MediaSourceBadge(sourceType = sourceType)

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = palette.surfaceElevated.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, palette.glassRimHighlight.copy(alpha = 0.55f)),
                modifier = Modifier.clickable { showAudioTools = true },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = "Audio Tools",
                        tint = palette.secondaryAccent,
                        modifier = Modifier.size(14.dp),
                    )
                    val bassPct = (bassBoostStrength * 100).roundToInt()
                    Text(
                        text = if (bassPct > 0) "Audio • Bass $bassPct%" else "Audio • ${selectedStyle.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
            }
        }

        if (visualizerEnabled) {
            MatrixGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clickable {
                        val all = MatrixVisualizerStyle.entries
                        val nextIdx = (all.indexOf(selectedStyle) + 1) % all.size
                        visualizerStyleName = all[nextIdx].name
                    },
                shape = RoundedCornerShape(14.dp),
                alpha = 0.45f,
            ) {
                Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    MatrixAudioVisualizer(
                        style = selectedStyle,
                        isPlaying = isPlaying,
                    )
                }
            }
        }
    }

    if (showAudioTools) {
        MatrixAudioToolsSheet(
            playerConnection = playerConnection,
            isPlaying = isPlaying,
            onOpenEqualizer = {
                onCollapsePlayer()
                navController.navigate("equalizer") { launchSingleTop = true }
            },
            onDismiss = { showAudioTools = false },
        )
    }
}
