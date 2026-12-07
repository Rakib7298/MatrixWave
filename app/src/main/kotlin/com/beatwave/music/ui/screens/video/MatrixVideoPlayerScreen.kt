/**
 * Matrix Wave — Unified Local Video & IPTV Cinema Player (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.screens.video

import com.beatwave.music.ui.component.formatVideoDuration
import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.OpenableColumns
import android.util.Rational
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.beatwave.music.LocalPlayerConnection
import com.beatwave.music.constants.VideoGesturesEnabledKey
import com.beatwave.music.constants.VideoPlayerThemeIconColorKey
import com.beatwave.music.constants.VideoResumePlaybackKey
import com.beatwave.music.ui.theme.LocalMatrixPalette
import com.beatwave.music.utils.rememberPreference
import com.beatwave.music.video.PlayableVideoEntry
import com.beatwave.music.video.data.ChannelHealthStates
import com.beatwave.music.video.data.VideoMediaTypes
import com.beatwave.music.video.data.VideoPlaybackHistoryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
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

private enum class AspectResizeMode(val label: String, val mode: Int) {
    FIT("Fit", AspectRatioFrameLayout.RESIZE_MODE_FIT),
    ZOOM("Zoom", AspectRatioFrameLayout.RESIZE_MODE_ZOOM),
    FILL("Fill", AspectRatioFrameLayout.RESIZE_MODE_FILL),
}

private data class VideoTrackOption(
    val label: String,
    val group: Tracks.Group,
    val trackIndex: Int,
)

private val FrostedCapsuleColor = Color(0xA6161922)
private val FrostedCapsuleBorder = Color.White.copy(alpha = 0.16f)

/**
 * Full-screen Cinematic Liquid Glass Video & IPTV Player.
 *
 * Visual layout follows the supplied cinema player reference:
 * - Edge-to-edge full-screen playback surface with floating frosted glass control capsules.
 * - Top-left: Back + Title (+ Channel logo & LIVE badge for IPTV).
 * - Top-right: Frosted glass capsule (Audio/Tracks · CC · More).
 * - Center: Floating white transport controls (Previous · Play/Pause · Next).
 * - Lower bar: Clean white timeline with elapsed & total duration (or LIVE telemetry bar for non-seekable live IPTV).
 * - Bottom-left glass capsule: Aspect Ratio · Queue/Channels · Favorite.
 * - Bottom-right glass capsule: Rotate/Fullscreen · PiP · Playback Speed · Retry · Screen Lock.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatrixVideoPlayerScreen(
    navController: NavController,
    viewModel: VideoHubViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(context) { context.findActivity() }
    val musicConnection = LocalPlayerConnection.current
    val palette = LocalMatrixPalette.current
    val scope = rememberCoroutineScope()

    val session by viewModel.sessionHolder.session.collectAsState()
    val allChannels by viewModel.allChannels.collectAsState()
    val localFavoriteUris by viewModel.localFavoriteUris.collectAsState()

    val resumeEnabled by rememberPreference(VideoResumePlaybackKey, defaultValue = true)
    val gesturesEnabled by rememberPreference(VideoGesturesEnabledKey, defaultValue = true)
    val themeIconColorsEnabled by rememberPreference(VideoPlayerThemeIconColorKey, defaultValue = true)

    // Dynamic theme-shifting player icon & neon wave palette (controlled in App Appearance)
    val colorScheme = MaterialTheme.colorScheme
    val rawPrimaryNeon = if (themeIconColorsEnabled) palette.primaryAccent else Color(0xFF38BDF8)
    val rawSecondaryNeon = if (themeIconColorsEnabled) palette.secondaryAccent else Color.White
    val rawIconTint = if (themeIconColorsEnabled) {
        // Blend white with active theme accent so every icon shifts clearly with the theme
        // while remaining ultra-crisp against both bright and dark video scenes.
        lerp(Color.White, lerp(palette.secondaryAccent, colorScheme.primary, 0.45f), 0.48f)
    } else {
        Color.White
    }
    val rawCapsuleBg = if (themeIconColorsEnabled) {
        lerp(FrostedCapsuleColor, palette.surfaceDeep.copy(alpha = 0.78f), 0.55f)
    } else {
        FrostedCapsuleColor
    }
    val rawCapsuleBorder = if (themeIconColorsEnabled) {
        lerp(palette.primaryAccent, palette.secondaryAccent, 0.5f).copy(alpha = 0.42f)
    } else {
        FrostedCapsuleBorder
    }

    val playerIconColor by animateColorAsState(rawIconTint, tween(320), label = "videoIconColor")
    val playerPrimaryNeon by animateColorAsState(rawPrimaryNeon, tween(320), label = "videoNeonPrimary")
    val playerSecondaryNeon by animateColorAsState(rawSecondaryNeon, tween(320), label = "videoNeonSecondary")
    val playerCapsuleBg by animateColorAsState(rawCapsuleBg, tween(320), label = "videoCapsuleBg")
    val playerCapsuleBorder by animateColorAsState(rawCapsuleBorder, tween(320), label = "videoCapsuleBorder")

    // Dedicated ExoPlayer with OkHttp redirect-following HTTP datasource for reliable IPTV + local playback
    val videoPlayer = remember(context) {
        val okClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
        val httpFactory = OkHttpDataSource.Factory(okClient)
            .setUserAgent("MatrixWave/1.0.2")
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)

        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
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

    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var bufferedPositionMs by remember { mutableLongStateOf(0L) }
    var isCurrentStreamLive by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var aspectMode by remember { mutableStateOf(AspectResizeMode.FIT) }
    var isLooping by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var sleepTimerMinutes by remember { mutableIntStateOf(0) }
    var sleepTimerRemainingSec by remember { mutableIntStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val configuration = LocalConfiguration.current
    val hasFloatingSideRail = configuration.screenWidthDp >= 840
    val hudStartClearance = if (hasFloatingSideRail) 58.dp else 14.dp

    // Observed real stream telemetry from ExoPlayer
    var observedResolution by remember { mutableStateOf<String?>(null) }
    var observedVideoCodec by remember { mutableStateOf<String?>(null) }
    var observedAudioCodec by remember { mutableStateOf<String?>(null) }
    var observedBitrateKbps by remember { mutableStateOf<Int?>(null) }
    var loadStartElapsedMs by remember { mutableLongStateOf(0L) }
    var recordedSuccessForCurrentLoad by remember { mutableStateOf(false) }

    // HUD, Lock & Gesture Overlays
    var hudVisible by remember { mutableStateOf(true) }
    var hudInteractionTick by remember { mutableIntStateOf(0) }
    var isLocked by remember { mutableStateOf(false) }
    var isLandscape by remember { mutableStateOf(false) }
    var gestureBannerText by remember { mutableStateOf<String?>(null) }
    var gestureBannerIcon by remember { mutableStateOf<String?>(null) } // BRIGHTNESS, VOLUME, SEEK
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPreviewMs by remember { mutableLongStateOf(0L) }

    // Real countdown sleep timer: pauses playback cleanly when elapsed
    LaunchedEffect(sleepTimerMinutes) {
        if (sleepTimerMinutes <= 0) {
            sleepTimerRemainingSec = 0
            return@LaunchedEffect
        }
        sleepTimerRemainingSec = sleepTimerMinutes * 60
        while (sleepTimerRemainingSec > 0) {
            delay(1_000L)
            sleepTimerRemainingSec--
        }
        if (videoPlayer.isPlaying) {
            videoPlayer.pause()
        }
        sleepTimerMinutes = 0
        gestureBannerIcon = null
        gestureBannerText = "Sleep timer finished — playback paused"
        hudVisible = true
    }

    // Sheets & Menus
    var showTracksSheet by remember { mutableStateOf(false) }
    var showSubtitleSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }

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

    val activeEntry: PlayableVideoEntry? = session.current
    val activeChannelEntity = remember(activeEntry, allChannels) {
        activeEntry?.channelId?.let { cid -> allChannels.firstOrNull { it.id == cid } }
    }
    val isCurrentFavorite = remember(activeEntry, activeChannelEntity, localFavoriteUris) {
        when {
            activeChannelEntity != null -> activeChannelEntity.isFavorite
            activeEntry != null -> activeEntry.uri in localFavoriteUris
            else -> false
        }
    }

    fun persistCurrentProgress() {
        val entry = activeEntry ?: return
        if (entry.isPrivateVault) return
        val pos = videoPlayer.currentPosition.coerceAtLeast(0L)
        val dur = videoPlayer.duration.coerceAtLeast(entry.durationMs)
        scope.launch {
            viewModel.repository.savePlaybackProgress(
                VideoPlaybackHistoryEntity(
                    mediaKey = entry.mediaKey,
                    mediaType = if (entry.channelId != null) VideoMediaTypes.IPTV_CHANNEL else VideoMediaTypes.LOCAL_VIDEO,
                    title = entry.title,
                    uri = entry.uri,
                    subtitle = entry.subtitle,
                    logoOrThumbUrl = entry.logoUrl,
                    positionMs = if (entry.isLiveIptv || isCurrentStreamLive) 0L else pos,
                    durationMs = if (entry.isLiveIptv || isCurrentStreamLive) 0L else dur,
                    playedAt = System.currentTimeMillis(),
                    isLive = entry.isLiveIptv || isCurrentStreamLive,
                    channelId = entry.channelId,
                ),
            )
        }
    }

    fun loadEntryIntoPlayer(entry: PlayableVideoEntry) {
        errorMessage = null
        isBuffering = true
        observedResolution = null
        observedVideoCodec = null
        observedAudioCodec = null
        observedBitrateKbps = null
        recordedSuccessForCurrentLoad = false
        loadStartElapsedMs = SystemClock.elapsedRealtime()

        // Pause background music cleanly so audio streams never overlap
        runCatching {
            if (musicConnection?.player?.isPlaying == true) {
                musicConnection.player.pause()
            }
        }

        val mediaItem = MediaItem.fromUri(Uri.parse(entry.uri))
        videoPlayer.setMediaItem(mediaItem)
        videoPlayer.prepare()
        if (!entry.isLiveIptv && resumeEnabled && entry.resumePositionMs > 2_000L) {
            videoPlayer.seekTo(entry.resumePositionMs)
        }
        videoPlayer.playWhenReady = true
        hudInteractionTick++
    }

    // Load whenever the active entry in VideoSessionHolder changes
    LaunchedEffect(activeEntry?.mediaKey, activeEntry?.uri) {
        val entry = activeEntry
        if (entry != null) {
            loadEntryIntoPlayer(entry)
        }
    }

    // Immersive full-screen system bars handling + restore on exit
    DisposableEffect(activity, view) {
        val window = activity?.window
        val controller = if (window != null) WindowCompat.getInsetsController(window, view) else null
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            // Restore normal orientation cleanly so user is never stuck in landscape
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Toggle system bars along with HUD visibility
    LaunchedEffect(hudVisible, isLocked) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        if (hudVisible && !isLocked) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Auto-hide HUD after 4 seconds while playing
    LaunchedEffect(hudVisible, hudInteractionTick, isPlaying, isLocked, showQueueSheet, showTracksSheet, showSubtitleSheet) {
        if (hudVisible && isPlaying && !isLocked && !showQueueSheet && !showTracksSheet && !showSubtitleSheet) {
            delay(4_000L)
            hudVisible = false
        }
    }

    // ExoPlayer listener + real telemetry recording + clean release
    DisposableEffect(videoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    isCurrentStreamLive = videoPlayer.isCurrentMediaItemLive || (activeEntry?.isLiveIptv == true && videoPlayer.duration <= 0L)
                    if (!recordedSuccessForCurrentLoad) {
                        recordedSuccessForCurrentLoad = true
                        val startupMs = (SystemClock.elapsedRealtime() - loadStartElapsedMs).coerceAtLeast(1L)
                        val cid = activeEntry?.channelId
                        if (cid != null) {
                            scope.launch {
                                viewModel.repository.recordChannelPlaybackSuccess(
                                    channelId = cid,
                                    startupMs = startupMs,
                                    resolution = observedResolution,
                                    videoCodec = observedVideoCodec,
                                    audioCodec = observedAudioCodec,
                                    bitrateKbps = observedBitrateKbps,
                                )
                            }
                        }
                        persistCurrentProgress()
                    }
                } else if (playbackState == Player.STATE_ENDED) {
                    persistCurrentProgress()
                    // Auto-advance for local video queues (not live IPTV)
                    val cur = activeEntry
                    if (cur != null && !cur.isLiveIptv && session.currentIndex + 1 < session.queue.size) {
                        viewModel.sessionHolder.selectIndex(session.currentIndex + 1)
                    }
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                val foundAudio = mutableListOf<VideoTrackOption>()
                val foundText = mutableListOf<VideoTrackOption>()
                var res: String? = null
                var vCodec: String? = null
                var aCodec: String? = null
                var bitrate: Int? = null

                for (group in tracks.groups) {
                    for (i in 0 until group.length) {
                        val fmt = group.getTrackFormat(i)
                        if (group.type == C.TRACK_TYPE_VIDEO && group.isTrackSelected(i)) {
                            if (fmt.width > 0 && fmt.height > 0) {
                                res = "${fmt.width}x${fmt.height}"
                            }
                            vCodec = fmt.sampleMimeType?.substringAfter('/')?.uppercase(Locale.US)
                            if (fmt.bitrate > 0) bitrate = fmt.bitrate / 1000
                        }
                        if (group.type == C.TRACK_TYPE_AUDIO && group.isTrackSelected(i)) {
                            aCodec = fmt.sampleMimeType?.substringAfter('/')?.uppercase(Locale.US)
                        }
                        if (!group.isTrackSupported(i)) continue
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
                if (res != null) observedResolution = res
                if (vCodec != null) observedVideoCodec = vCodec
                if (aCodec != null) observedAudioCodec = aCodec
                if (bitrate != null) observedBitrateKbps = bitrate

                // Update channel metadata in Room if we already succeeded
                val cid = activeEntry?.channelId
                if (cid != null && recordedSuccessForCurrentLoad && (res != null || vCodec != null)) {
                    scope.launch {
                        viewModel.repository.recordChannelPlaybackSuccess(
                            channelId = cid,
                            startupMs = null,
                            resolution = observedResolution,
                            videoCodec = observedVideoCodec,
                            audioCodec = observedAudioCodec,
                            bitrateKbps = observedBitrateKbps,
                        )
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                errorMessage = "Playback failed (${error.errorCodeName}): ${error.localizedMessage ?: "Stream unreachable or unsupported codec"}"
                hudVisible = true
                val cid = activeEntry?.channelId
                if (cid != null) {
                    scope.launch {
                        viewModel.repository.recordChannelPlaybackFailure(cid, ChannelHealthStates.ERROR)
                    }
                }
            }
        }
        videoPlayer.addListener(listener)
        onDispose {
            persistCurrentProgress()
            videoPlayer.removeListener(listener)
            videoPlayer.release()
        }
    }

    // Position ticker + periodic resume save
    LaunchedEffect(videoPlayer) {
        var tick = 0
        while (true) {
            if (!isScrubbing) {
                positionMs = videoPlayer.currentPosition.coerceAtLeast(0L)
            }
            bufferedPositionMs = videoPlayer.bufferedPosition.coerceAtLeast(0L)
            val dur = videoPlayer.duration
            durationMs = if (dur != C.TIME_UNSET && dur > 0L) dur else (activeEntry?.durationMs ?: 0L)
            tick++
            if (tick % 40 == 0 && isPlaying) {
                persistCurrentProgress()
            }
            delay(150L)
        }
    }

    // File pickers for Quick Open Video & External Subtitles
    val pickVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.openSafVideo(context, uri) {}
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
                }
            }
        }
    }

    val activeSubtitleText = remember(externalCues, positionMs, subtitleDelayMs, subtitlesVisible) {
        if (!subtitlesVisible) null else MatrixSubtitleParser.activeTextAt(externalCues, positionMs, subtitleDelayMs)
    }

    val isEffectivelyLive = isCurrentStreamLive || (activeEntry?.isLiveIptv == true && durationMs <= 0L)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // 1. Full-screen Video Surface
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = videoPlayer
                    useController = false
                    keepScreenOn = true
                    resizeMode = aspectMode.mode
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            update = { playerView ->
                playerView.resizeMode = aspectMode.mode
            },
            modifier = Modifier.fillMaxSize(),
        )

        // 2. Gesture Capture Layer (Safely inset from edges; handles tap, double-tap, brightness, volume, seek)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isLocked, gesturesEnabled, isEffectivelyLive) {
                    detectTapGestures(
                        onTap = {
                            hudVisible = !hudVisible
                            hudInteractionTick++
                        },
                        onDoubleTap = { offset ->
                            if (isLocked || !gesturesEnabled) return@detectTapGestures
                            val third = size.width / 3f
                            when {
                                !isEffectivelyLive && offset.x < third -> {
                                    val target = (videoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                    videoPlayer.seekTo(target)
                                    gestureBannerIcon = "SEEK"
                                    gestureBannerText = "-10s • ${formatVideoDuration(target)}"
                                }
                                !isEffectivelyLive && offset.x > third * 2f -> {
                                    val maxDur = videoPlayer.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                                    val target = (videoPlayer.currentPosition + 10_000L).coerceAtMost(maxDur)
                                    videoPlayer.seekTo(target)
                                    gestureBannerIcon = "SEEK"
                                    gestureBannerText = "+10s • ${formatVideoDuration(target)}"
                                }
                                else -> {
                                    if (videoPlayer.isPlaying) videoPlayer.pause() else videoPlayer.play()
                                }
                            }
                            hudInteractionTick++
                        },
                    )
                }
                .pointerInput(isLocked, gesturesEnabled, isEffectivelyLive, durationMs) {
                    var dragMode = 0 // 0=none, 1=brightness, 2=volume, 3=seek
                    var startBrightness = 0.5f
                    var startVolume = 0
                    var maxVolume = 15
                    var startPos = 0L
                    var accX = 0f
                    var accY = 0f

                    detectDragGestures(
                        onDragStart = { startOffset ->
                            if (isLocked || !gesturesEnabled) {
                                dragMode = 0
                                return@detectDragGestures
                            }
                            // Inset 40px from screen borders to avoid fighting Android system edge gestures
                            val edgeInset = 40f
                            if (startOffset.x < edgeInset || startOffset.x > size.width - edgeInset ||
                                startOffset.y < edgeInset || startOffset.y > size.height - edgeInset
                            ) {
                                dragMode = 0
                                return@detectDragGestures
                            }
                            dragMode = -1 // undecided
                            accX = 0f
                            accY = 0f
                            startPos = videoPlayer.currentPosition.coerceAtLeast(0L)
                            val win = activity?.window
                            val curB = win?.attributes?.screenBrightness ?: -1f
                            startBrightness = if (curB in 0f..1f) curB else 0.5f
                            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                            maxVolume = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                            startVolume = am.getStreamVolume(AudioManager.STREAM_MUSIC)
                        },
                        onDrag = { change, dragAmount ->
                            if (dragMode == 0) return@detectDragGestures
                            accX += dragAmount.x
                            accY += dragAmount.y
                            if (dragMode == -1) {
                                if (abs(accX) > 20f || abs(accY) > 20f) {
                                    dragMode = if (abs(accX) > abs(accY) && !isEffectivelyLive && durationMs > 0L) {
                                        isScrubbing = true
                                        3
                                    } else if (change.position.x < size.width / 2f) {
                                        1
                                    } else {
                                        2
                                    }
                                }
                            }
                            when (dragMode) {
                                1 -> { // Brightness
                                    val delta = -accY / (size.height * 0.7f)
                                    val newB = (startBrightness + delta).coerceIn(0.05f, 1f)
                                    activity?.window?.let { win ->
                                        val lp = win.attributes
                                        lp.screenBrightness = newB
                                        win.attributes = lp
                                    }
                                    gestureBannerIcon = "BRIGHTNESS"
                                    gestureBannerText = "Brightness ${(newB * 100).roundToInt()}%"
                                }
                                2 -> { // Volume
                                    val delta = -accY / (size.height * 0.7f)
                                    val targetVol = (startVolume + delta * maxVolume).roundToInt().coerceIn(0, maxVolume)
                                    val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                                    am.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                    val pct = ((targetVol.toFloat() / maxVolume.toFloat()) * 100f).roundToInt()
                                    gestureBannerIcon = "VOLUME"
                                    gestureBannerText = "Volume $pct%"
                                }
                                3 -> { // Horizontal seek
                                    val deltaMs = ((accX / size.width.coerceAtLeast(1)) * 90_000f).toLong()
                                    val target = (startPos + deltaMs).coerceIn(0L, durationMs.coerceAtLeast(1L))
                                    scrubPreviewMs = target
                                    positionMs = target
                                    gestureBannerIcon = "SEEK"
                                    gestureBannerText = "${formatVideoDuration(target)} / ${formatVideoDuration(durationMs)}"
                                }
                            }
                        },
                        onDragEnd = {
                            if (dragMode == 3) {
                                videoPlayer.seekTo(scrubPreviewMs)
                                isScrubbing = false
                            }
                            dragMode = 0
                            gestureBannerText = null
                            gestureBannerIcon = null
                        },
                        onDragCancel = {
                            isScrubbing = false
                            dragMode = 0
                            gestureBannerText = null
                            gestureBannerIcon = null
                        },
                    )
                },
        )

        // Clear double-tap gesture banner automatically after 900ms
        LaunchedEffect(gestureBannerText, isScrubbing) {
            if (gestureBannerText != null && !isScrubbing) {
                delay(900L)
                gestureBannerText = null
                gestureBannerIcon = null
            }
        }

        // 3. External Subtitle Overlay (SRT / VTT / ASS / SSA)
        if (!activeSubtitleText.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp, vertical = if (hudVisible && !isLocked) 118.dp else 32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(captionPreset.backgroundColor)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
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

        // 4. Gesture HUD Indicator (Brightness / Volume / Seek)
        gestureBannerText?.let { banner ->
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = playerCapsuleBg,
                border = BorderStroke(1.dp, playerCapsuleBorder),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when (gestureBannerIcon) {
                        "BRIGHTNESS" -> Icon(Icons.Rounded.Brightness6, null, tint = playerIconColor, modifier = Modifier.size(18.dp))
                        "VOLUME" -> Icon(Icons.Rounded.VolumeUp, null, tint = playerIconColor, modifier = Modifier.size(18.dp))
                    }
                    Text(banner, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // 5. Buffering Spinner
        if (isBuffering && errorMessage == null) {
            Box(
                modifier = Modifier.align(Alignment.Center),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = playerCapsuleBg,
                    border = BorderStroke(1.dp, playerCapsuleBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = playerSecondaryNeon,
                            strokeWidth = 2.5.dp,
                        )
                        Text(
                            text = if (activeEntry?.channelId != null) "Connecting stream..." else "Buffering...",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }

        // 6. Error Recovery Card (Retry / Next Channel / Open File)
        errorMessage?.let { err ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xD9121620),
                border = BorderStroke(1.dp, Color(0x88F87171)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Stream / Video Unavailable", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(err, color = Color(0xFFFCA5A5), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { activeEntry?.let(::loadEntryIntoPlayer) },
                        ) {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Retry")
                        }
                        if (session.currentIndex + 1 < session.queue.size) {
                            OutlinedButton(
                                onClick = { viewModel.sessionHolder.selectIndex(session.currentIndex + 1) },
                            ) {
                                Text("Next", color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // 7. Empty State (if player opened directly with no active video)
        if (activeEntry == null) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = FrostedCapsuleColor,
                border = BorderStroke(1.dp, FrostedCapsuleBorder),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("No Video Selected", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { pickVideoLauncher.launch(arrayOf("video/*")) }) {
                            Icon(Icons.Rounded.FolderOpen, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pick Video")
                        }
                        OutlinedButton(onClick = { navController.navigateUp() }) {
                            Text("Back to Video Hub", color = Color.White)
                        }
                    }
                }
            }
        }

        // 8. Lock-Only Unlock Pill (when screen is locked and user taps)
        AnimatedVisibility(
            visible = isLocked && hudVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(16.dp),
        ) {
            Surface(
                onClick = {
                    isLocked = false
                    hudVisible = true
                    hudInteractionTick++
                },
                shape = CircleShape,
                color = playerCapsuleBg,
                border = BorderStroke(1.dp, playerCapsuleBorder),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = "Unlock", tint = playerIconColor, modifier = Modifier.size(18.dp))
                    Text("Unlock", color = playerIconColor, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // 9. Reference-Matched Liquid Glass Cinema HUD Overlay
        AnimatedVisibility(
            visible = hudVisible && !isLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Subtle cinema top & bottom gradient scrims for effortless white-icon contrast
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent),
                            ),
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.80f)),
                            ),
                        ),
                )

                // TOP BAR: Title on Left · Floating Dark Frosted Capsule (Audio · CC · ⋮) on Right
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(start = hudStartClearance, end = 14.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconButton(onClick = { navController.navigateUp() }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = playerIconColor)
                        }
                        if (!activeEntry?.logoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = activeEntry?.logoUrl,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Fit,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeEntry?.title ?: "Matrix Wave Video",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val sub = listOfNotNull(
                                activeEntry?.subtitle?.takeIf { it.isNotBlank() },
                                observedResolution,
                                observedVideoCodec,
                            ).joinToString(" • ")
                            if (sub.isNotBlank()) {
                                Text(
                                    text = sub,
                                    color = Color.White.copy(alpha = 0.74f),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    // Reference Top-Right Frosted Glass Capsule Pill
                    Surface(
                        shape = CircleShape,
                        color = playerCapsuleBg,
                        border = BorderStroke(1.dp, playerCapsuleBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = {
                                    showTracksSheet = true
                                    hudInteractionTick++
                                },
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(Icons.Rounded.Audiotrack, contentDescription = "Audio Tracks", tint = playerIconColor, modifier = Modifier.size(20.dp))
                            }
                            IconButton(
                                onClick = {
                                    showSubtitleSheet = true
                                    hudInteractionTick++
                                },
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.ClosedCaption,
                                    contentDescription = "Subtitles",
                                    tint = if (subtitlesVisible && externalCues.isNotEmpty()) playerSecondaryNeon else playerIconColor,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = {
                                        showMoreMenu = true
                                        hudInteractionTick++
                                    },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = "More", tint = playerIconColor, modifier = Modifier.size(20.dp))
                                }
                                DropdownMenu(
                                    expanded = showMoreMenu,
                                    onDismissRequest = { showMoreMenu = false },
                                ) {
                                    if (!isEffectivelyLive) {
                                        DropdownMenuItem(
                                            text = { Text(if (isLooping) "Loop Video: On" else "Loop Video: Off") },
                                            leadingIcon = {
                                                Icon(
                                                    if (isLooping) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                                    null,
                                                )
                                            },
                                            onClick = {
                                                isLooping = !isLooping
                                                videoPlayer.repeatMode = if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                                                gestureBannerIcon = null
                                                gestureBannerText = if (isLooping) "Loop enabled" else "Loop disabled"
                                                showMoreMenu = false
                                            },
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text(if (isMuted) "Unmute Audio" else "Mute Audio") },
                                        leadingIcon = {
                                            Icon(
                                                if (isMuted) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                                                null,
                                            )
                                        },
                                        onClick = {
                                            isMuted = !isMuted
                                            videoPlayer.volume = if (isMuted) 0f else 1f
                                            gestureBannerIcon = "VOLUME"
                                            gestureBannerText = if (isMuted) "Audio Muted" else "Audio Unmuted"
                                            showMoreMenu = false
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            val label = if (sleepTimerRemainingSec > 0) {
                                                val mins = (sleepTimerRemainingSec + 59) / 60
                                                "Sleep Timer (${mins}m left)"
                                            } else {
                                                "Sleep Timer: Off"
                                            }
                                            Text(label)
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.Timer, null) },
                                        onClick = {
                                            val options = listOf(0, 15, 30, 60)
                                            val next = options[(options.indexOf(sleepTimerMinutes) + 1) % options.size]
                                            sleepTimerMinutes = next
                                            gestureBannerIcon = null
                                            gestureBannerText = if (next > 0) "Sleep timer: ${next} min" else "Sleep timer off"
                                            showMoreMenu = false
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Open Local Video File") },
                                        leadingIcon = { Icon(Icons.Rounded.FolderOpen, null) },
                                        onClick = {
                                            showMoreMenu = false
                                            pickVideoLauncher.launch(arrayOf("video/*"))
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Stream & Codec Details") },
                                        leadingIcon = { Icon(Icons.Rounded.Info, null) },
                                        onClick = {
                                            showMoreMenu = false
                                            showInfoDialog = true
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // CENTER: Pure Floating White Transport Controls (Previous · Play/Pause · Next)
                if (!isBuffering && errorMessage == null && activeEntry != null) {
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(42.dp),
                    ) {
                        IconButton(
                            onClick = {
                                if (session.currentIndex > 0) {
                                    persistCurrentProgress()
                                    viewModel.sessionHolder.selectIndex(session.currentIndex - 1)
                                } else if (!isEffectivelyLive) {
                                    videoPlayer.seekTo((videoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                }
                                hudInteractionTick++
                            },
                            modifier = Modifier.size(54.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = "Previous",
                                tint = playerIconColor,
                                modifier = Modifier.size(38.dp),
                            )
                        }

                        IconButton(
                            onClick = {
                                if (videoPlayer.isPlaying) videoPlayer.pause() else videoPlayer.play()
                                hudInteractionTick++
                            },
                            modifier = Modifier.size(68.dp),
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = playerIconColor,
                                modifier = Modifier.size(52.dp),
                            )
                        }

                        IconButton(
                            onClick = {
                                if (session.currentIndex + 1 < session.queue.size) {
                                    persistCurrentProgress()
                                    viewModel.sessionHolder.selectIndex(session.currentIndex + 1)
                                } else if (!isEffectivelyLive) {
                                    videoPlayer.seekTo(videoPlayer.currentPosition + 10_000L)
                                }
                                hudInteractionTick++
                            },
                            modifier = Modifier.size(54.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Next",
                                tint = playerIconColor,
                                modifier = Modifier.size(38.dp),
                            )
                        }
                    }
                }

                // BOTTOM STACK: Clean White Timeline (or LIVE badge bar) + Dual Floating Frosted Glass Capsules
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = hudStartClearance, end = 18.dp, top = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (isEffectivelyLive) {
                        // Honest Live IPTV Bar (no broken seekbar!)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(0xFFDC2626),
                                ) {
                                    Text(
                                        text = "● LIVE",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                    )
                                }
                                val techLine = listOfNotNull(
                                    observedResolution,
                                    observedVideoCodec,
                                    observedAudioCodec,
                                    observedBitrateKbps?.let { "${it} kbps" },
                                ).joinToString(" • ")
                                if (techLine.isNotBlank()) {
                                    Text(
                                        text = techLine,
                                        color = Color.White.copy(alpha = 0.85f),
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                            Text(
                                text = "${session.currentIndex + 1} / ${session.queue.size.coerceAtLeast(1)}",
                                color = Color.White.copy(alpha = 0.78f),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    } else {
                        // Slim Clean Neon Wave Seekbar with Live Frame & Timestamp Preview on Drag
                        NeonWaveVideoSeekbar(
                            videoUri = activeEntry?.uri.orEmpty(),
                            positionMs = positionMs,
                            durationMs = durationMs,
                            bufferedPositionMs = bufferedPositionMs,
                            isPlaying = isPlaying,
                            neonPrimary = playerPrimaryNeon,
                            neonSecondary = playerSecondaryNeon,
                            timestampColor = playerIconColor,
                            onScrubStart = {
                                isScrubbing = true
                                hudInteractionTick++
                            },
                            onScrubPositionChange = { targetMs ->
                                positionMs = targetMs
                                hudInteractionTick++
                            },
                            onScrubFinish = { targetMs ->
                                positionMs = targetMs
                                videoPlayer.seekTo(targetMs)
                                isScrubbing = false
                                hudInteractionTick++
                            },
                        )
                    }

                    // Dual Bottom Frosted Glass Capsules matching the reference image
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // Bottom-Left Frosted Capsule: Aspect Ratio · Queue/Channels · Favorite
                        Surface(
                            shape = CircleShape,
                            color = playerCapsuleBg,
                            border = BorderStroke(1.dp, playerCapsuleBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(
                                    onClick = {
                                        val nextIdx = (aspectMode.ordinal + 1) % AspectResizeMode.entries.size
                                        aspectMode = AspectResizeMode.entries[nextIdx]
                                        gestureBannerIcon = null
                                        gestureBannerText = "Aspect: ${aspectMode.label}"
                                        hudInteractionTick++
                                    },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(Icons.Rounded.AspectRatio, contentDescription = "Aspect Ratio", tint = playerIconColor, modifier = Modifier.size(20.dp))
                                }
                                IconButton(
                                    onClick = {
                                        showQueueSheet = true
                                        hudInteractionTick++
                                    },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(
                                        imageVector = if (activeEntry?.channelId != null) Icons.Rounded.LiveTv else Icons.AutoMirrored.Rounded.QueueMusic,
                                        contentDescription = "Channels / Queue",
                                        tint = playerIconColor,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val ch = activeChannelEntity
                                        val cur = activeEntry
                                        if (ch != null) {
                                            viewModel.toggleChannelFavorite(ch)
                                        } else if (cur != null) {
                                            scope.launch {
                                                viewModel.repository.toggleLocalVideoFavorite(
                                                    cur.uri,
                                                    cur.title,
                                                    cur.uri in localFavoriteUris,
                                                )
                                            }
                                        }
                                        hudInteractionTick++
                                    },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(
                                        imageVector = if (isCurrentFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = "Favorite",
                                        tint = if (isCurrentFavorite) Color(0xFFF43F5E) else playerIconColor,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }

                        // Bottom-Right Frosted Capsule: Rotate · PiP · Speed · Retry · Lock
                        Surface(
                            shape = CircleShape,
                            color = playerCapsuleBg,
                            border = BorderStroke(1.dp, playerCapsuleBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // Fullscreen / Rotate
                                IconButton(
                                    onClick = {
                                        isLandscape = !isLandscape
                                        activity?.requestedOrientation = if (isLandscape) {
                                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                        } else {
                                            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                        }
                                        hudInteractionTick++
                                    },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(Icons.Rounded.ScreenRotation, contentDescription = "Rotate", tint = playerIconColor, modifier = Modifier.size(19.dp))
                                }

                                // Picture-in-Picture (API 26+)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    IconButton(
                                        onClick = {
                                            runCatching {
                                                val params = PictureInPictureParams.Builder()
                                                    .setAspectRatio(Rational(16, 9))
                                                    .build()
                                                activity?.enterPictureInPictureMode(params)
                                            }
                                        },
                                        modifier = Modifier.size(40.dp),
                                    ) {
                                        Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "PiP", tint = playerIconColor, modifier = Modifier.size(19.dp))
                                    }
                                }

                                // Playback Speed Pill (cycles 0.5x → 0.75x → 1.0x → 1.25x → 1.5x → 2.0x)
                                if (!isEffectivelyLive) {
                                    TextButton(
                                        onClick = {
                                            val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                                            val idx = speeds.indexOf(playbackSpeed).let { if (it < 0) 2 else it }
                                            val next = speeds[(idx + 1) % speeds.size]
                                            playbackSpeed = next
                                            videoPlayer.playbackParameters = PlaybackParameters(next)
                                            gestureBannerIcon = null
                                            gestureBannerText = "Playback Speed: ${next}x"
                                            hudInteractionTick++
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                        modifier = Modifier.height(36.dp),
                                    ) {
                                        Text(
                                            text = "${playbackSpeed}x",
                                            color = if (playbackSpeed != 1.0f) playerSecondaryNeon else playerIconColor,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }

                                // Refresh / Reconnect stream
                                IconButton(
                                    onClick = {
                                        activeEntry?.let(::loadEntryIntoPlayer)
                                        hudInteractionTick++
                                    },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Reconnect", tint = playerIconColor, modifier = Modifier.size(19.dp))
                                }

                                // Screen Lock
                                IconButton(
                                    onClick = {
                                        isLocked = true
                                        hudVisible = false
                                    },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(Icons.Rounded.Lock, contentDescription = "Lock Controls", tint = playerIconColor, modifier = Modifier.size(19.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Channel / Queue Quick-Switch Sheet (switches in-place without leaving player!)
    if (showQueueSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = palette.surfaceDeep,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = if (activeEntry?.channelId != null) {
                        "Quick Channel Switcher (${session.queue.size})"
                    } else {
                        "Up Next Queue (${session.queue.size})"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                LazyColumn(
                    modifier = Modifier.height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    itemsIndexed(session.queue, key = { idx, e -> "${idx}_${e.mediaKey}" }) { idx, entry ->
                        val isCurrent = idx == session.currentIndex
                        Surface(
                            onClick = {
                                persistCurrentProgress()
                                viewModel.sessionHolder.selectIndex(idx)
                                showQueueSheet = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isCurrent) palette.primaryAccent.copy(alpha = 0.22f) else Color.Transparent,
                            border = if (isCurrent) BorderStroke(1.dp, palette.secondaryAccent.copy(alpha = 0.5f)) else null,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    entry.subtitle?.let {
                                        Text(
                                            text = it,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                }
                                if (isCurrent) {
                                    Text("Playing", style = MaterialTheme.typography.labelSmall, color = palette.secondaryAccent)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    // Audio & Embedded Subtitle Tracks Sheet
    if (showTracksSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTracksSheet = false },
            containerColor = palette.surfaceDeep,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Audio & Embedded Tracks", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Audio Tracks", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (audioTracks.isEmpty()) {
                    Text("Default audio track active (no alternate tracks detected).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    audioTracks.forEach { opt ->
                        Text(
                            text = "• ${opt.label}",
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    videoPlayer.trackSelectionParameters = videoPlayer.trackSelectionParameters
                                        .buildUpon()
                                        .setOverrideForType(TrackSelectionOverride(opt.group.mediaTrackGroup, opt.trackIndex))
                                        .build()
                                    showTracksSheet = false
                                }
                                .padding(vertical = 8.dp),
                        )
                    }
                }

                Text("Embedded Subtitles", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (textTracks.isEmpty()) {
                    Text("No embedded subtitle tracks detected.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    TextButton(
                        onClick = {
                            videoPlayer.trackSelectionParameters = videoPlayer.trackSelectionParameters
                                .buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                .build()
                            showTracksSheet = false
                        },
                    ) { Text("Disable Embedded Subtitles") }
                    textTracks.forEach { opt ->
                        Text(
                            text = "• ${opt.label}",
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    videoPlayer.trackSelectionParameters = videoPlayer.trackSelectionParameters
                                        .buildUpon()
                                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                        .setOverrideForType(TrackSelectionOverride(opt.group.mediaTrackGroup, opt.trackIndex))
                                        .build()
                                    showTracksSheet = false
                                }
                                .padding(vertical = 8.dp),
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
        }
    }

    // External Subtitle & Styling Sheet (SRT / VTT / ASS / SSA)
    if (showSubtitleSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSubtitleSheet = false },
            containerColor = palette.surfaceDeep,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Subtitles (SRT / VTT / ASS / SSA)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = externalSubtitleName?.let { "$it (${externalCues.size} cues)" } ?: "Load external subtitle file",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(onClick = { pickSubtitleLauncher.launch(arrayOf("*/*")) }) {
                        Icon(Icons.Rounded.Subtitles, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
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
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Size: ${subtitleFontSizeSp.roundToInt()} sp", style = MaterialTheme.typography.bodySmall)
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
                Spacer(Modifier.height(18.dp))
            }
        }
    }

    // Stream & Technical Details Dialog
    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            title = { Text("Playback Details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Title: ${activeEntry?.title ?: "None"}", style = MaterialTheme.typography.bodySmall)
                    Text("Type: ${if (isEffectivelyLive) "Live IPTV Stream" else "Local / VOD Video"}", style = MaterialTheme.typography.bodySmall)
                    observedResolution?.let { Text("Resolution: $it", style = MaterialTheme.typography.bodySmall) }
                    observedVideoCodec?.let { Text("Video Codec: $it", style = MaterialTheme.typography.bodySmall) }
                    observedAudioCodec?.let { Text("Audio Codec: $it", style = MaterialTheme.typography.bodySmall) }
                    observedBitrateKbps?.let { Text("Bitrate: $it kbps", style = MaterialTheme.typography.bodySmall) }
                    activeEntry?.uri?.let {
                        Text("Source: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) { Text("Close") }
            },
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun resolveFileName(context: Context, uri: Uri): String? =
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
