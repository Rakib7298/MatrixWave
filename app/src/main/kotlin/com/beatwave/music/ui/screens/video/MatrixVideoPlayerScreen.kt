/**
 * Matrix Wave (BeatWave Derivative) (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.screens.video

import android.net.Uri
import android.provider.OpenableColumns
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.navigation.NavController
import com.beatwave.music.LocalPlayerConnection
import com.beatwave.music.ui.component.MatrixFloatingControlButton
import com.beatwave.music.ui.component.MatrixGlassCard
import com.beatwave.music.ui.theme.LocalMatrixPalette
import com.beatwave.music.utils.playlist.PlaylistFileCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL
import java.util.Locale
import kotlin.math.roundToInt

private enum class CaptionPreset(
    val label: String,
    val textColor: Color,
    val backgroundColor: Color,
) {
    CLASSIC_WHITE("Classic", Color.White, Color(0xAA000000)),
    CINEMA_YELLOW("Cinema", Color(0xFFFFE066), Color(0xB8000000)),
    MATRIX_CYAN("Matrix Cyan", Color(0xFF67E8F9), Color(0xC2061224)),
    HIGH_CONTRAST("High Contrast", Color.White, Color(0xE6000000)),
}

private data class VideoTrackOption(
    val label: String,
    val group: Tracks.Group,
    val trackIndex: Int,
)

/**
 * Isolated Matrix Video & Subtitles module built on an independent Media3 [ExoPlayer] instance.
 *
 * - Never touches [com.beatwave.music.playback.MusicService] state (only pauses music when starting video).
 * - Supports device video files, validated network streams & M3U/M3U8/PLS playlists,
 *   external SRT/VTT/ASS/SSA subtitles with ms sync delay & custom styling, and embedded audio/text track switching.
 * - Codec support depends on Android Media3 extractors and device hardware MediaCodec.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatrixVideoPlayerScreen(
    navController: NavController,
) {
    val context = LocalContext.current
    val musicConnection = LocalPlayerConnection.current
    val palette = LocalMatrixPalette.current
    val scope = rememberCoroutineScope()

    // Dedicated, self-contained ExoPlayer released when leaving this screen
    val videoPlayer = remember(context) {
        ExoPlayer.Builder(context)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    var currentTitle by remember { mutableStateOf("No video loaded") }
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // External parsed subtitles + sync & style
    var externalCues by remember { mutableStateOf<List<MatrixSubtitleParser.Cue>>(emptyList()) }
    var externalSubtitleName by remember { mutableStateOf<String?>(null) }
    var subtitlesVisible by remember { mutableStateOf(true) }
    var subtitleDelayMs by remember { mutableLongStateOf(0L) }
    var subtitleFontSizeSp by remember { mutableFloatStateOf(18f) }
    var captionPreset by remember { mutableStateOf(CaptionPreset.CLASSIC_WHITE) }

    // Embedded audio/text track options
    var audioTracks by remember { mutableStateOf<List<VideoTrackOption>>(emptyList()) }
    var textTracks by remember { mutableStateOf<List<VideoTrackOption>>(emptyList()) }
    var showTracksDialog by remember { mutableStateOf(false) }

    // Network stream / M3U / PLS playlist items
    var streamEntries by remember { mutableStateOf<List<PlaylistFileCodec.Entry>>(emptyList()) }
    var activeStreamIndex by remember { mutableIntStateOf(-1) }
    var showStreamDialog by remember { mutableStateOf(false) }
    var streamUrlInput by remember { mutableStateOf("") }

    fun playMediaUri(uri: Uri, title: String) {
        errorMessage = null
        // Pause background music cleanly so audio streams never overlap
        runCatching {
            if (musicConnection?.player?.isPlaying == true) {
                musicConnection.player.pause()
            }
        }
        currentTitle = title
        videoPlayer.setMediaItem(MediaItem.fromUri(uri))
        videoPlayer.prepare()
        videoPlayer.playWhenReady = true
    }

    DisposableEffect(videoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onTracksChanged(tracks: Tracks) {
                val foundAudio = mutableListOf<VideoTrackOption>()
                val foundText = mutableListOf<VideoTrackOption>()
                for (group in tracks.groups) {
                    for (i in 0 until group.length) {
                        if (!group.isTrackSupported(i)) continue
                        val fmt = group.getTrackFormat(i)
                        val label = listOfNotNull(
                            fmt.label?.takeIf { it.isNotBlank() },
                            fmt.language?.takeIf { it.isNotBlank() }?.uppercase(Locale.US),
                            fmt.sampleMimeType?.substringAfter('/'),
                        ).joinToString(" • ").ifBlank { "Track ${i + 1}" }
                        when (group.type) {
                            C.TRACK_TYPE_AUDIO -> foundAudio.add(VideoTrackOption(label, group, i))
                            C.TRACK_TYPE_TEXT -> foundText.add(VideoTrackOption(label, group, i))
                        }
                    }
                }
                audioTracks = foundAudio
                textTracks = foundText
            }

            override fun onPlayerError(error: PlaybackException) {
                errorMessage = "Playback error (${error.errorCodeName}): ${error.message ?: "Unsupported format or unreachable stream"}"
            }
        }
        videoPlayer.addListener(listener)
        onDispose {
            videoPlayer.removeListener(listener)
            videoPlayer.release()
        }
    }

    // Position ticker (updates progress bar & external subtitle overlay)
    LaunchedEffect(videoPlayer) {
        while (true) {
            positionMs = videoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = videoPlayer.duration.coerceAtLeast(0L)
            delay(120L)
        }
    }

    val pickVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val name = resolveFileName(context, uri) ?: "Local Video"
            streamEntries = emptyList()
            activeStreamIndex = -1
            playMediaUri(uri, name)
        }
    }

    val pickSubtitleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val loaded = withContext(Dispatchers.IO) {
                    runCatching {
                        val name = resolveFileName(context, uri)
                        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: error("Could not read subtitle file")
                        name to MatrixSubtitleParser.parse(bytes.toString(Charsets.UTF_8), name)
                    }
                }
                loaded.onSuccess { (name, cues) ->
                    externalSubtitleName = name ?: "External Subtitles"
                    externalCues = cues
                    subtitlesVisible = true
                    errorMessage = if (cues.isEmpty()) "No subtitle cues found in file." else null
                }.onFailure { err ->
                    errorMessage = err.message ?: "Could not parse subtitle file"
                }
            }
        }
    }

    val activeSubtitleText = remember(externalCues, positionMs, subtitleDelayMs, subtitlesVisible) {
        if (!subtitlesVisible) null else MatrixSubtitleParser.activeTextAt(externalCues, positionMs, subtitleDelayMs)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Matrix Video & Subtitles",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showTracksDialog = true }) {
                        Icon(imageVector = Icons.Rounded.Audiotrack, contentDescription = "Tracks")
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
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Video Viewport + External Subtitle Overlay
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black),
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = videoPlayer
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                if (!activeSubtitleText.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(captionPreset.backgroundColor)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = activeSubtitleText,
                            color = captionPreset.textColor,
                            fontSize = subtitleFontSizeSp.sp,
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            // Title & Error Status
            Text(
                text = currentTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            errorMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0x33F87171),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = msg,
                        color = Color(0xFFFCA5A5),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            // Seek Bar & Transport Controls
            MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val safeDuration = durationMs.coerceAtLeast(1L)
                    Slider(
                        value = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f),
                        onValueChange = { frac ->
                            videoPlayer.seekTo((frac * safeDuration).toLong())
                        },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(formatTime(positionMs), style = MaterialTheme.typography.labelSmall)
                        Text(formatTime(durationMs), style = MaterialTheme.typography.labelSmall)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MatrixFloatingControlButton(
                            icon = Icons.Rounded.Replay10,
                            contentDescriptionText = "Rewind 10 seconds",
                            onClick = { videoPlayer.seekTo((videoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) },
                        )
                        MatrixFloatingControlButton(
                            icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescriptionText = if (isPlaying) "Pause" else "Play",
                            size = 60.dp,
                            iconSize = 30.dp,
                            highlighted = true,
                            onClick = {
                                if (videoPlayer.isPlaying) videoPlayer.pause() else videoPlayer.play()
                            },
                        )
                        MatrixFloatingControlButton(
                            icon = Icons.Rounded.Forward10,
                            contentDescriptionText = "Forward 10 seconds",
                            onClick = { videoPlayer.seekTo(videoPlayer.currentPosition + 10_000L) },
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Speed: ${String.format(Locale.US, "%.2fx", playbackSpeed)}", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
                                FilterChip(
                                    selected = playbackSpeed == spd,
                                    onClick = {
                                        playbackSpeed = spd
                                        videoPlayer.playbackParameters = PlaybackParameters(spd)
                                    },
                                    label = { Text("${spd}x") },
                                )
                            }
                        }
                    }
                }
            }

            // Source Picker Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { pickVideoLauncher.launch(arrayOf("video/*", "*/*")) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(imageVector = Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.padding(horizontal = 3.dp))
                    Text("Local Video")
                }
                OutlinedButton(
                    onClick = { showStreamDialog = true },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(imageVector = Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.padding(horizontal = 3.dp))
                    Text("URL / M3U")
                }
            }

            // Stream Playlist Selector (when M3U/M3U8/PLS loaded)
            if (streamEntries.isNotEmpty()) {
                MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Playlist Streams (${streamEntries.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 2.dp),
                        ) {
                            itemsIndexed(streamEntries) { idx, entry ->
                                FilterChip(
                                    selected = idx == activeStreamIndex,
                                    onClick = {
                                        activeStreamIndex = idx
                                        playMediaUri(
                                            Uri.parse(entry.location),
                                            entry.title ?: "Stream ${idx + 1}",
                                        )
                                    },
                                    label = { Text(entry.title ?: "Stream ${idx + 1}", maxLines = 1) },
                                )
                            }
                        }
                    }
                }
            }

            // Subtitles Controls (SRT / VTT / ASS / SSA)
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
                                text = "Subtitles (SRT / VTT / ASS / SSA)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = externalSubtitleName?.let { "$it (${externalCues.size} cues)" }
                                    ?: "Load external subtitle or switch embedded tracks",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(
                            onClick = { pickSubtitleLauncher.launch(arrayOf("*/*")) },
                        ) {
                            Icon(imageVector = Icons.Rounded.Subtitles, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.padding(horizontal = 3.dp))
                            Text("Load")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Sync Delay: ${subtitleDelayMs} ms", style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { subtitleDelayMs = 0L }) { Text("Reset") }
                    }
                    Slider(
                        value = subtitleDelayMs.toFloat(),
                        onValueChange = { subtitleDelayMs = (it / 100f).roundToInt() * 100L },
                        valueRange = -5000f..5000f,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Text Size: ${subtitleFontSizeSp.roundToInt()} sp", style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { subtitlesVisible = !subtitlesVisible }) {
                            Text(if (subtitlesVisible) "Hide Captions" else "Show Captions")
                        }
                    }
                    Slider(
                        value = subtitleFontSizeSp,
                        onValueChange = { subtitleFontSizeSp = it },
                        valueRange = 14f..32f,
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(CaptionPreset.entries) { _, preset ->
                            FilterChip(
                                selected = captionPreset == preset,
                                onClick = { captionPreset = preset },
                                label = { Text(preset.label) },
                            )
                        }
                    }
                }
            }

            Text(
                text = "Note: Video container & codec playback uses Android Media3 + your device's hardware decoders. Exotic codecs not supported by the device MediaCodec are reported gracefully.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 24.dp),
            )
        }
    }

    // Network URL / M3U / PLS Dialog
    if (showStreamDialog) {
        AlertDialog(
            onDismissRequest = { showStreamDialog = false },
            title = { Text("Open Network Video or M3U/PLS") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter an http(s) direct stream URL or an M3U / M3U8 / PLS playlist URL.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = streamUrlInput,
                        onValueChange = { streamUrlInput = it },
                        placeholder = { Text("https://example.com/stream.m3u8") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = streamUrlInput.trim()
                        val validated = PlaylistFileCodec.validateLocation(trimmed)
                        if (validated == null || !validated.isNetwork) {
                            errorMessage = "Invalid or unsafe URL. Only valid http:// or https:// URLs are allowed."
                            showStreamDialog = false
                            return@TextButton
                        }
                        showStreamDialog = false
                        val lower = trimmed.lowercase()
                        if (lower.endsWith(".pls") || lower.endsWith(".m3u")) {
                            scope.launch {
                                val parsed = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val body = URL(trimmed).openConnection().apply {
                                            connectTimeout = 10_000
                                            readTimeout = 10_000
                                        }.getInputStream().bufferedReader().use { it.readText() }
                                        PlaylistFileCodec.parse(body, trimmed)
                                    }
                                }
                                parsed.onSuccess { res ->
                                    val netEntries = res.entries.filter { it.isNetworkUrl }
                                    if (netEntries.isEmpty()) {
                                        errorMessage = "No valid network stream entries found in playlist."
                                    } else {
                                        streamEntries = netEntries
                                        activeStreamIndex = 0
                                        val first = netEntries.first()
                                        playMediaUri(Uri.parse(first.location), first.title ?: "Network Stream")
                                    }
                                }.onFailure { err ->
                                    errorMessage = "Could not load playlist: ${err.message}"
                                }
                            }
                        } else {
                            streamEntries = emptyList()
                            activeStreamIndex = -1
                            playMediaUri(Uri.parse(trimmed), trimmed.substringAfterLast('/').ifBlank { "Network Stream" })
                        }
                    },
                ) {
                    Text("Play")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStreamDialog = false }) { Text("Cancel") }
            },
        )
    }

    // Embedded Audio & Subtitle Track Switcher Dialog
    if (showTracksDialog) {
        AlertDialog(
            onDismissRequest = { showTracksDialog = false },
            title = { Text("Audio & Embedded Subtitles") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Audio Tracks", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (audioTracks.isEmpty()) {
                        Text("No alternate audio tracks detected.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        audioTracks.forEach { opt ->
                            Text(
                                text = "• ${opt.label}",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        videoPlayer.trackSelectionParameters = videoPlayer.trackSelectionParameters
                                            .buildUpon()
                                            .setOverrideForType(
                                                TrackSelectionOverride(opt.group.mediaTrackGroup, opt.trackIndex),
                                            )
                                            .build()
                                        showTracksDialog = false
                                    }
                                    .padding(vertical = 6.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text("Embedded Subtitle Tracks", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (textTracks.isEmpty()) {
                        Text("No embedded subtitle tracks detected.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        textTracks.forEach { opt ->
                            Text(
                                text = "• ${opt.label}",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        videoPlayer.trackSelectionParameters = videoPlayer.trackSelectionParameters
                                            .buildUpon()
                                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                            .setOverrideForType(
                                                TrackSelectionOverride(opt.group.mediaTrackGroup, opt.trackIndex),
                                            )
                                            .build()
                                        showTracksDialog = false
                                    }
                                    .padding(vertical = 6.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTracksDialog = false }) { Text("Close") }
            },
        )
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}

private fun resolveFileName(context: android.content.Context, uri: Uri): String? =
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
