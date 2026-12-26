/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */
// Apple Music player UI ported from vivizzz007/vivi-music (https://github.com/vivizzz007/vivi-music), GPL-3.0.

package com.beatwave.music.ui.player

import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.size.Size as CoilSize
import androidx.media3.common.C

import com.beatwave.music.LocalPlayerConnection
import com.beatwave.music.constants.PlayerBackgroundStyle
import com.beatwave.music.constants.PlayerBackgroundStyleKey
import com.beatwave.music.constants.ShowPlayerThumbnailShadowKey
import com.beatwave.music.constants.PlayerThumbnailShadowElevationKey
import com.beatwave.music.constants.EightDDepthKey
import com.beatwave.music.constants.EightDEnabledKey
import com.beatwave.music.constants.EightDRotationHzKey
import com.beatwave.music.constants.EnableGoogleCastKey
import com.beatwave.music.playback.audio.EightDAudioProcessor
import com.beatwave.music.ui.component.EightDDialog
import com.beatwave.music.models.MediaMetadata
import com.beatwave.music.ui.component.BottomSheetState
import com.beatwave.music.ui.component.PlayerSliderTrack
import androidx.compose.ui.text.style.TextAlign
import com.beatwave.music.ui.theme.PlayerSliderColors
import com.beatwave.music.utils.makeTimeString
import com.beatwave.music.utils.rememberEnumPreference
import com.beatwave.music.extensions.togglePlayPause
import com.beatwave.music.ui.component.Lyrics
import com.beatwave.music.ui.component.rememberBottomSheetState
import com.beatwave.music.ui.component.expandedAnchor
import androidx.compose.ui.platform.LocalConfiguration
import kotlinx.coroutines.isActive
import kotlinx.coroutines.delay
import com.beatwave.music.ui.component.LocalBottomSheetPageState
import com.beatwave.music.ui.component.LocalMenuState
import com.beatwave.music.ui.menu.LyricsMenu
import com.beatwave.music.ui.menu.PlayerMenu
import com.beatwave.music.ui.utils.ShowMediaInfo
import com.beatwave.music.ui.utils.ShowOffsetDialog
import com.beatwave.music.ui.utils.resize
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.beatwave.music.extensions.SwipeGesture
import com.beatwave.music.vivimusic.AudioDeviceBottomSheet
import com.beatwave.music.vivimusic.getConnectedBluetoothDeviceName
import com.beatwave.music.ui.component.CastButton
import com.beatwave.music.BuildConfig
import com.beatwave.music.R
import com.beatwave.music.utils.rememberPreference
import com.beatwave.music.constants.AppTextColorKey
import com.beatwave.music.constants.ShowUpNextKey
import com.beatwave.music.ui.player.customize.DiyStickerLayer
import com.beatwave.music.ui.player.customize.PlayerGlyph
import com.beatwave.music.ui.player.customize.PlayerIconSlot
import com.beatwave.music.ui.player.customize.rememberDiyLayout
import com.beatwave.music.ui.player.customize.DiyOrientation
import com.beatwave.music.ui.player.customize.DiyDesignCanvas
import kotlinx.coroutines.launch
import com.beatwave.music.constants.AmbientEdgeGlowEnabledKey
import com.beatwave.music.constants.AmbientEdgeGlowIntensityKey
import com.beatwave.music.ui.component.AmbientEdgeGlow
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.filled.KeyboardArrowDown
import coil3.toBitmap
import coil3.imageLoader
import androidx.palette.graphics.Palette
import com.beatwave.music.ui.theme.PlayerColorExtractor
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.widget.Toast

enum class PlayerInternalState { COVER, LYRICS, QUEUE }

private fun Modifier.customSoftShadow(elevation: androidx.compose.ui.unit.Dp, cornerRadius: androidx.compose.ui.unit.Dp, enabled: Boolean): Modifier =
    if (enabled) shadow(elevation, RoundedCornerShape(cornerRadius)) else this

@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
fun PlayerV2(
    state: BottomSheetState,
    navController: NavController,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current

    // starting landscape not support
    DisposableEffect(Unit) {
        val activity = (context as? android.app.Activity) ?: run {
            var ctx = context
            while (ctx is android.content.ContextWrapper) {
                if (ctx is android.app.Activity) break
                ctx = ctx.baseContext
            }
            ctx as? android.app.Activity
        }
        val originalOrientation = activity?.requestedOrientation ?: android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        onDispose {
            activity?.requestedOrientation = originalOrientation
        }
    }
    // ended landscape not support
    val playerConnection = LocalPlayerConnection.current ?: return
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
    val currentSong by playerConnection.currentSong.collectAsState(initial = null)
    val currentLyrics by playerConnection.currentLyrics.collectAsState(initial = null)
    val menuState = LocalMenuState.current
    val bottomSheetPageState = LocalBottomSheetPageState.current
    var playerState by remember { mutableStateOf(PlayerInternalState.COVER) }
    
    val listenTogetherManager = com.beatwave.music.LocalListenTogetherManager.current
    val listenTogetherRoleState = listenTogetherManager?.role?.collectAsState(initial = com.beatwave.music.listentogether.RoomRole.NONE)
    val isListenTogetherGuest = listenTogetherRoleState?.value == com.beatwave.music.listentogether.RoomRole.GUEST
    val isMuted by playerConnection.isMuted.collectAsState()
    val canSkipPrevious by playerConnection.canSkipPrevious.collectAsState()
    val canSkipNext by playerConnection.canSkipNext.collectAsState()
    val shuffleModeEnabled by playerConnection.shuffleModeEnabled.collectAsState()
    val repeatMode by playerConnection.repeatMode.collectAsState()
    
    androidx.activity.compose.BackHandler(enabled = playerState != PlayerInternalState.COVER) {
        playerState = PlayerInternalState.COVER
    }
    
    var controlsVisible by remember { mutableStateOf(true) }
    var lastInteractionTime by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(playerState, lastInteractionTime) {
        if (playerState == PlayerInternalState.LYRICS) {
            delay(3000)
            controlsVisible = false
        } else {
            controlsVisible = true
        }
    }
    
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var sliderPosition by remember { mutableStateOf<Long?>(null) }

    val audioManager = remember { context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager }
    val maxSystemVolume = remember { audioManager.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).toFloat() }
    
    // Custom volume state implementation since produceState awaitDispose can be tricky with imports
    var systemVolume by remember { mutableFloatStateOf(audioManager.getStreamVolume(android.media.AudioManager.STREAM_MUSIC).toFloat() / maxSystemVolume) }
    val animatedVolume by androidx.compose.animation.core.animateFloatAsState(
        targetValue = systemVolume,
        animationSpec = androidx.compose.animation.core.tween(
            durationMillis = 150,
            easing = androidx.compose.animation.core.FastOutLinearInEasing
        ),
        label = "volumeAnimation"
    )
    // Same staleness fix as Player.kt: VOLUME_CHANGED_ACTION is undocumented and is not
    // reliably delivered while backgrounded, so the slider could sit on a number the
    // system had long since moved off. Re-read on every resume as well.
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(context, lifecycleOwner) {
        fun refresh() {
            systemVolume = audioManager.getStreamVolume(
                android.media.AudioManager.STREAM_MUSIC
            ).toFloat() / maxSystemVolume
        }
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(c: android.content.Context?, intent: android.content.Intent?) {
                if (intent?.action == "android.media.VOLUME_CHANGED_ACTION") refresh()
            }
        }
        androidx.core.content.ContextCompat.registerReceiver(
            context,
            receiver,
            android.content.IntentFilter("android.media.VOLUME_CHANGED_ACTION"),
            androidx.core.content.ContextCompat.RECEIVER_EXPORTED,
        )
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        refresh()
        onDispose {
            context.unregisterReceiver(receiver)
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val playerBackground by rememberEnumPreference(
        key = PlayerBackgroundStyleKey,
        defaultValue = PlayerBackgroundStyle.APPLE_MUSIC
    )
    
    val showPlayerThumbnailShadow by rememberPreference(ShowPlayerThumbnailShadowKey, defaultValue = true)
    val playerThumbnailShadowElevation by rememberPreference(PlayerThumbnailShadowElevationKey, defaultValue = 20f)
    val enableGoogleCast by rememberPreference(EnableGoogleCastKey, defaultValue = true)
    val (appTextColorInt) = rememberPreference(AppTextColorKey, defaultValue = 0)
    val (showUpNext) = rememberPreference(ShowUpNextKey, defaultValue = false)
    val diyLayout = rememberDiyLayout()

    val ambientEdgeGlowEnabled by rememberPreference(AmbientEdgeGlowEnabledKey, defaultValue = true)
    val ambientEdgeGlowIntensity by rememberPreference(AmbientEdgeGlowIntensityKey, defaultValue = 0.85f)
    val (eightDEnabled, onEightDEnabledChange) = rememberPreference(EightDEnabledKey, defaultValue = false)
    val (eightDRotationHz, onEightDRotationHzChange) = rememberPreference(EightDRotationHzKey, defaultValue = 0.125f)
    val (eightDDepth, onEightDDepthChange) = rememberPreference(EightDDepthKey, defaultValue = EightDAudioProcessor.DEFAULT_DEPTH)
    var showEightDDialog by remember { mutableStateOf(false) }
    var gradientColors by remember { mutableStateOf<List<Color>>(emptyList()) }
    val gradientColorsCache = remember { mutableMapOf<String, List<Color>>() }

    var showAudioDeviceBottomSheet by remember { mutableStateOf(false) }
    
    val bluetoothDeviceName by produceState<String?>(initialValue = getConnectedBluetoothDeviceName(context)) {
        val am = context.getSystemService(android.content.Context.AUDIO_SERVICE) as AudioManager
        val scope = this
        val updateDeviceState: () -> Unit = {
            scope.value = getConnectedBluetoothDeviceName(context)
            scope.launch {
                kotlinx.coroutines.delay(500)
                scope.value = getConnectedBluetoothDeviceName(context)
            }
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: android.content.Context, intent: Intent) {
                updateDeviceState()
            }
        }
        val callback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            object : android.media.AudioDeviceCallback() {
                override fun onAudioDevicesAdded(addedDevices: Array<out android.media.AudioDeviceInfo>?) {
                    updateDeviceState()
                }
                override fun onAudioDevicesRemoved(removedDevices: Array<out android.media.AudioDeviceInfo>?) {
                    updateDeviceState()
                }
            }
        } else null

        val filter = IntentFilter().apply {
            addAction(AudioManager.ACTION_HEADSET_PLUG)
            addAction("android.bluetooth.adapter.action.STATE_CHANGED")
            addAction("android.bluetooth.device.action.ACL_CONNECTED")
            addAction("android.bluetooth.device.action.ACL_DISCONNECTED")
            addAction("android.media.AUDIO_BECOMING_NOISY")
        }
        
        context.registerReceiver(receiver, filter)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && callback != null) {
            am.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
        }
        
        awaitDispose {
            context.unregisterReceiver(receiver)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && callback != null) {
                am.unregisterAudioDeviceCallback(callback)
            }
        }
    }
    
    LaunchedEffect(Unit) {
        while (isActive) {
            val rawDuration = playerConnection.player.duration
            val fallbackDurationMs = (currentSong?.song?.duration?.toLong() ?: 0L).coerceAtLeast(0L) * 1000L
            position = playerConnection.player.currentPosition.coerceAtLeast(0L)
            duration = if (rawDuration == C.TIME_UNSET || rawDuration <= 0L) fallbackDurationMs else rawDuration
            delay(50)
        }
    }

    // Prefetch upcoming tracks in queue for instantaneous, zero-lag crossfade morph
    LaunchedEffect(mediaMetadata, playerConnection) {
        val player = playerConnection.player
        val count = player.mediaItemCount
        val currentIndex = player.currentMediaItemIndex
        val indicesToPrefetch = listOf(currentIndex + 1, currentIndex + 2, currentIndex - 1)
            .filter { it in 0 until count }

        indicesToPrefetch.forEach { idx ->
            val item = player.getMediaItemAt(idx)
            val artworkUri = item.mediaMetadata.artworkUri?.toString()?.resize(1200, 1200)
            if (!artworkUri.isNullOrBlank()) {
                val req = ImageRequest.Builder(context)
                    .data(artworkUri)
                    .size(CoilSize.ORIGINAL)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .networkCachePolicy(CachePolicy.ENABLED)
                    .build()
                SingletonImageLoader.get(context).enqueue(req)
            }
        }
    }


    val adaptivePrimary by animateColorAsState(
        targetValue = if (appTextColorInt != 0) Color(appTextColorInt) else when (playerBackground) {
            PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.onSurface
            PlayerBackgroundStyle.BLUR,
            PlayerBackgroundStyle.GRADIENT,
            PlayerBackgroundStyle.GLOW_ANIMATED,
            PlayerBackgroundStyle.APPLE_MUSIC,
            PlayerBackgroundStyle.LIVE_MESH,
            PlayerBackgroundStyle.STATIC,
            PlayerBackgroundStyle.CUSTOM_GRADIENT -> Color.White
        },
        label = "adaptivePrimary"
    )
    val adaptiveSecondary by animateColorAsState(
        targetValue = if (appTextColorInt != 0) Color(appTextColorInt).copy(alpha = 0.7f) else when (playerBackground) {
            PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.onSurfaceVariant
            PlayerBackgroundStyle.BLUR,
            PlayerBackgroundStyle.GRADIENT,
            PlayerBackgroundStyle.GLOW_ANIMATED,
            PlayerBackgroundStyle.APPLE_MUSIC,
            PlayerBackgroundStyle.LIVE_MESH,
            PlayerBackgroundStyle.STATIC,
            PlayerBackgroundStyle.CUSTOM_GRADIENT -> Color.White.copy(alpha = 0.7f)
        },
        label = "adaptiveSecondary"
    )
    val adaptiveSurface by animateColorAsState(
        targetValue = when (playerBackground) {
            PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.surfaceVariant
            PlayerBackgroundStyle.BLUR,
            PlayerBackgroundStyle.GRADIENT,
            PlayerBackgroundStyle.GLOW_ANIMATED,
            PlayerBackgroundStyle.APPLE_MUSIC,
            PlayerBackgroundStyle.LIVE_MESH,
            PlayerBackgroundStyle.STATIC,
            PlayerBackgroundStyle.CUSTOM_GRADIENT -> Color(0xFF141824)
        },
        label = "adaptiveSurface"
    )

    // Ensure bottom controls always return cleanly when leaving fullscreen Queue
    LaunchedEffect(playerState) {
        if (playerState != PlayerInternalState.QUEUE) {
            controlsVisible = true
        }
    }

    LaunchedEffect(mediaMetadata?.id) {
        val currentMetadata = mediaMetadata
        if (currentMetadata != null) {
            val cached = gradientColorsCache[currentMetadata.id]
            if (cached != null) {
                gradientColors = cached
                return@LaunchedEffect
            }
            val extracted = withContext(Dispatchers.IO) {
                val bitmapFromUrl = currentMetadata.thumbnailUrl?.let { thumbUrl ->
                    val request = ImageRequest.Builder(context)
                        .data(thumbUrl)
                        .size(100, 100)
                        .allowHardware(false)
                        .build()
                    runCatching { context.imageLoader.execute(request).image?.toBitmap() }.getOrNull()
                }
                val bitmap = bitmapFromUrl
                    ?: com.beatwave.music.utils.LocalArtworkFallback.loadEmbeddedArtworkBitmap(
                        context = context,
                        mediaIdOrUri = currentMetadata.id,
                        maxSidePx = 160,
                    )
                if (bitmap != null) {
                    val palette = Palette.from(bitmap)
                        .maximumColorCount(8)
                        .resizeBitmapArea(100 * 100)
                        .generate()
                    val fallbackColor = PlayerColorExtractor.NeutralFallbackColor.toArgb()
                    PlayerColorExtractor.extractGradientColors(palette, fallbackColor)
                } else {
                    com.beatwave.music.utils.LocalArtworkFallback.resolveFallbackAtmosphereColors(
                        seed = "${currentMetadata.id}_${currentMetadata.title}",
                        isDark = true,
                    )
                }
            }
            if (isActive) {
                gradientColorsCache[currentMetadata.id] = extracted
                gradientColors = extracted
            }
        } else {
            gradientColors = com.beatwave.music.utils.LocalArtworkFallback.resolveFallbackAtmosphereColors(
                seed = "default",
                isDark = true,
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent) 
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                        if (event.changes.any { it.pressed }) {
                            lastInteractionTime = System.currentTimeMillis()
                            controlsVisible = true
                        }
                    }
                }
            }
    ) {
        if (ambientEdgeGlowEnabled) {
            val safeGlowColors = if (gradientColors.isNotEmpty()) gradientColors else listOf(adaptivePrimary, adaptiveSecondary)
            AmbientEdgeGlow(
                colors = safeGlowColors,
                isPlaying = isPlaying,
                intensity = ambientEdgeGlowIntensity,
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = WindowInsets.systemBars.asPaddingValues().calculateTopPadding())
                .padding(bottom = WindowInsets.systemBars.asPaddingValues().calculateBottomPadding())
        ) {
            // Modern Player Header: Collapse Action, Segmented View Switcher, and More Menu
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left: Collapse down button (Apple-grade Crystal Liquid Glass)
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .playerCrystalGlass(shape = CircleShape, highlightAlpha = 0.42f),
                    contentAlignment = Alignment.Center,
                ) {
                    IconButton(onClick = { state.collapseSoft() }) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Collapse Player",
                            tint = adaptivePrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Center: 3-Way Modern Segmented Switcher [ Cover | Lyrics | Queue ] (Crystal Liquid Glass)
                Box(
                    modifier = Modifier
                        .height(38.dp)
                        .playerCrystalGlass(shape = RoundedCornerShape(22.dp), highlightAlpha = 0.44f),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(3.dp)
                    ) {
                        // Cover Tab
                        val isCoverSelected = playerState == PlayerInternalState.COVER
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (isCoverSelected) adaptivePrimary.copy(alpha = 0.24f) else Color.Transparent)
                                .clickable { playerState = PlayerInternalState.COVER }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    painter = painterResource(R.drawable.album),
                                    contentDescription = "Cover",
                                    tint = if (isCoverSelected) adaptivePrimary else adaptiveSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Cover",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isCoverSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isCoverSelected) adaptivePrimary else adaptiveSecondary
                                )
                            }
                        }

                        // Lyrics Tab
                        val isLyricsSelected = playerState == PlayerInternalState.LYRICS
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (isLyricsSelected) adaptivePrimary.copy(alpha = 0.24f) else Color.Transparent)
                                .clickable { playerState = PlayerInternalState.LYRICS }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    painter = painterResource(R.drawable.apple_lyrics),
                                    contentDescription = "Lyrics",
                                    tint = if (isLyricsSelected) adaptivePrimary else adaptiveSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Lyrics",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isLyricsSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isLyricsSelected) adaptivePrimary else adaptiveSecondary
                                )
                            }
                        }

                        // Queue Tab
                        val isQueueSelected = playerState == PlayerInternalState.QUEUE
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (isQueueSelected) adaptivePrimary.copy(alpha = 0.24f) else Color.Transparent)
                                .clickable { playerState = PlayerInternalState.QUEUE }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    painter = painterResource(R.drawable.apple_queue),
                                    contentDescription = "Queue",
                                    tint = if (isQueueSelected) adaptivePrimary else adaptiveSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Queue",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isQueueSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isQueueSelected) adaptivePrimary else adaptiveSecondary
                                )
                            }
                        }
                    }
                }

                // Right: Player Menu Action (Apple-grade Crystal Liquid Glass)
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .playerCrystalGlass(shape = CircleShape, highlightAlpha = 0.42f),
                    contentAlignment = Alignment.Center,
                ) {
                    IconButton(
                        onClick = {
                            menuState.show {
                                PlayerMenu(
                                    mediaMetadata = mediaMetadata,
                                    navController = navController,
                                    playerBottomSheetState = state,
                                    onShowDetailsDialog = {
                                        mediaMetadata?.id?.let {
                                            bottomSheetPageState.show {
                                                ShowMediaInfo(it)
                                            }
                                        }
                                    },
                                    onDismiss = menuState::dismiss
                                )
                            }
                        },
                    ) {
                        PlayerGlyph(
                            slot = PlayerIconSlot.V2_MORE,
                            fallback = R.drawable.more_horiz,
                            tint = adaptivePrimary,
                            modifier = Modifier.size(20.dp),
                            contentDescription = "Menu"
                        )
                    }
                }
            }

            // Morphing Content Area (Cover vs Lyrics vs Queue)
            androidx.compose.animation.SharedTransitionLayout(
                    modifier = Modifier.weight(1f)
                ) {
                    AnimatedContent(
                        targetState = playerState,
                        transitionSpec = {
                            if (targetState == PlayerInternalState.LYRICS || targetState == PlayerInternalState.QUEUE) {
                                // Pure crossfade: lets Shared Elements smoothly morph top-left while lyrics fade in calmly
                                fadeIn(animationSpec = tween(600, easing = FastOutSlowInEasing)) togetherWith 
                                fadeOut(animationSpec = tween(600, easing = FastOutSlowInEasing))
                            } else {
                                fadeIn(animationSpec = tween(600, easing = FastOutSlowInEasing)) togetherWith 
                                fadeOut(animationSpec = tween(600, easing = FastOutSlowInEasing))
                            }.using(
                                // Ensure the Lyrics pane is drawn OVER the Cover pane during transition
                                androidx.compose.animation.SizeTransform(clip = false)
                            ).apply {
                                targetContentZIndex = if (targetState == PlayerInternalState.LYRICS || targetState == PlayerInternalState.QUEUE) 1f else 0f
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                        label = "InternalWindow"
                    ) { targetState ->
                        if (targetState == PlayerInternalState.COVER) {
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 24.dp),
                            ) {
                                // Reserve guaranteed vertical room for the Apple Music Metadata & Action Block
                                // below the artwork so Title, Artist, Album, Year/Format & Favorite/More
                                // are ALWAYS 100% visible on every phone screen height without clipping!
                                val metadataBlockReserve = 96.dp
                                val maxArtSide = minOf(
                                    maxWidth,
                                    (maxHeight - metadataBlockReserve - 16.dp).coerceAtLeast(160.dp),
                                )
                                val artistsText = mediaMetadata?.artists
                                    ?.map { it.name.trim() }
                                    ?.filter { it.isNotBlank() }
                                    ?.joinToString(", ")
                                    ?.takeIf { it.isNotBlank() }
                                    ?: "Unknown Artist"
                                val albumTitle = mediaMetadata?.album?.title?.takeIf { it.isNotBlank() }
                                    ?: currentSong?.song?.albumName?.takeIf { it.isNotBlank() }
                                val releaseYear = currentSong?.song?.year?.takeIf { it > 1900 }
                                val mediaKindLabel = when {
                                    currentSong?.song?.isLocal == true -> "Local Audio"
                                    mediaMetadata?.isVideoSong == true -> "Music Video"
                                    else -> null
                                }
                                val metaDetailsLine = listOfNotNull(
                                    albumTitle,
                                    releaseYear?.toString(),
                                    mediaKindLabel,
                                ).joinToString(" • ")

                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Spacer(modifier = Modifier.weight(0.6f))

                                    // Apple Music Cinema Square Artwork (proportionally sized so metadata never clips)
                                    Box(
                                        modifier = Modifier
                                            .sharedElement(
                                                rememberSharedContentState(key = "coverArt"),
                                                animatedVisibilityScope = this@AnimatedContent,
                                            )
                                            .size(maxArtSide)
                                            .registerFullArtworkRect(
                                                with(androidx.compose.ui.platform.LocalDensity.current) { 18.dp.toPx() },
                                            )
                                            .hideWhileMorphing()
                                            .customSoftShadow(
                                                elevation = playerThumbnailShadowElevation.dp,
                                                cornerRadius = 18.dp,
                                                enabled = showPlayerThumbnailShadow,
                                            )
                                            .background(adaptiveSurface, RoundedCornerShape(18.dp))
                                            .clip(RoundedCornerShape(18.dp))
                                            .SwipeGesture(
                                                enabled = (playerState == PlayerInternalState.COVER && !isListenTogetherGuest),
                                                onSwipeLeft = { if (canSkipNext) playerConnection.player.seekToNext() },
                                                onSwipeRight = { if (canSkipPrevious) playerConnection.player.seekToPrevious() },
                                            ),
                                    ) {
                                        MorphingCoverArt(
                                            artworkUri = mediaMetadata?.thumbnailUrl?.resize(1200, 1200),
                                            contentDescription = "Cover Art",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop,
                                            mediaId = mediaMetadata?.id,
                                        )
                                        PlayerV2Canvas(
                                            mediaMetadata = mediaMetadata,
                                            isPlaying = isPlaying,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        DiyStickerLayer(
                                            layout = diyLayout,
                                            orientation = DiyOrientation.PORTRAIT,
                                        )
                                    }

                                    Spacer(modifier = Modifier.weight(0.5f))

                                    // Premium Apple Music Class Metadata & Action Row
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 8.dp, bottom = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 12.dp),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = mediaMetadata?.title ?: "Unknown Title",
                                                    style = MaterialTheme.typography.titleLarge,
                                                    color = adaptivePrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier
                                                        .weight(1f, fill = false)
                                                        .basicMarquee()
                                                        .sharedBounds(
                                                            rememberSharedContentState(key = "title"),
                                                            animatedVisibilityScope = this@AnimatedContent,
                                                        )
                                                        .clickable {
                                                            state.collapseSoft()
                                                            mediaMetadata?.album?.id?.let { navController.navigate("album/$it") }
                                                        },
                                                )
                                                if (mediaMetadata?.explicit == true) {
                                                    Surface(
                                                        shape = RoundedCornerShape(4.dp),
                                                        color = adaptivePrimary.copy(alpha = 0.16f),
                                                        border = BorderStroke(0.6.dp, adaptivePrimary.copy(alpha = 0.28f)),
                                                    ) {
                                                        Text(
                                                            text = "E",
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = adaptivePrimary,
                                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = artistsText,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = adaptivePrimary.copy(alpha = 0.80f),
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .basicMarquee()
                                                    .sharedBounds(
                                                        rememberSharedContentState(key = "artist"),
                                                        animatedVisibilityScope = this@AnimatedContent,
                                                    )
                                                    .clickable {
                                                        state.collapseSoft()
                                                        mediaMetadata?.artists?.firstOrNull()?.id?.let { navController.navigate("artist/$it") }
                                                    },
                                            )
                                            if (metaDetailsLine.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Text(
                                                    text = metaDetailsLine,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = adaptiveSecondary.copy(alpha = 0.78f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.clickable(enabled = mediaMetadata?.album?.id != null) {
                                                        state.collapseSoft()
                                                        mediaMetadata?.album?.id?.let { navController.navigate("album/$it") }
                                                    },
                                                )
                                            }
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.sharedBounds(
                                                rememberSharedContentState(key = "actionButtons"),
                                                animatedVisibilityScope = this@AnimatedContent,
                                            ),
                                        ) {
                                            // 1. 8D Audio Active Crystal Button (tap toggle, long-press settings)
                                            EightDCrystalButton(
                                                enabled = eightDEnabled,
                                                primaryColor = adaptivePrimary,
                                                onToggle = { onEightDEnabledChange(!eightDEnabled) },
                                                onOpenSettings = { showEightDDialog = true },
                                                size = 38.dp,
                                            )

                                            // 2. Favorite Crystal Button
                                            val isLiked = currentSong?.song?.liked == true
                                            Box(
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .playerCrystalGlass(
                                                        shape = CircleShape,
                                                        accentColor = Color(0xFFF43F5E),
                                                        isActive = isLiked,
                                                        highlightAlpha = if (isLiked) 0.50f else 0.38f,
                                                    ),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                IconButton(onClick = playerConnection::toggleLike) {
                                                    Icon(
                                                        painter = painterResource(
                                                            if (isLiked) R.drawable.favorite else R.drawable.favorite_border,
                                                        ),
                                                        contentDescription = "Favorite",
                                                        tint = if (isLiked) Color(0xFFFF4D6D) else adaptivePrimary,
                                                        modifier = Modifier.size(20.dp),
                                                    )
                                                }
                                            }

                                            // 3. Download Crystal Button
                                            com.beatwave.music.ui.component.TrackDownloadActionButton(
                                                mediaMetadata = mediaMetadata,
                                                tint = adaptivePrimary,
                                                size = 38.dp,
                                                iconSize = 20.dp,
                                                showCircleFrame = true,
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (targetState == PlayerInternalState.LYRICS || targetState == PlayerInternalState.QUEUE) {
                            var isQueueFullscreen by remember { mutableStateOf(false) }
                            LaunchedEffect(targetState) {
                                if (targetState != PlayerInternalState.QUEUE) {
                                    isQueueFullscreen = false
                                    controlsVisible = true
                                }
                            }
                            Column(modifier = Modifier.fillMaxSize()) {
                                // Compact Apple Music Morphing Mini Header (single unified header — zero duplicate!)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .sharedElement(
                                                rememberSharedContentState(key = "coverArt"),
                                                animatedVisibilityScope = this@AnimatedContent,
                                            )
                                            .size(50.dp)
                                            .customSoftShadow(
                                                elevation = playerThumbnailShadowElevation.dp / 2f,
                                                cornerRadius = 10.dp,
                                                enabled = showPlayerThumbnailShadow,
                                            )
                                            .background(adaptiveSurface, RoundedCornerShape(10.dp))
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                controlsVisible = true
                                                playerState = PlayerInternalState.COVER
                                            },
                                    ) {
                                        MorphingCoverArt(
                                            artworkUri = mediaMetadata?.thumbnailUrl?.resize(1200, 1200),
                                            contentDescription = "Cover Art",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop,
                                            mediaId = mediaMetadata?.id,
                                        )

                                        PlayerV2Canvas(
                                            mediaMetadata = mediaMetadata,
                                            isPlaying = isPlaying,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            mediaMetadata?.title ?: "Unknown",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = adaptivePrimary,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.sharedBounds(
                                                rememberSharedContentState(key = "title"),
                                                animatedVisibilityScope = this@AnimatedContent,
                                            ),
                                        )
                                        Text(
                                            mediaMetadata?.artists?.joinToString(", ") { it.name }
                                                ?.takeIf { it.isNotBlank() } ?: "Unknown",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = adaptiveSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.sharedBounds(
                                                rememberSharedContentState(key = "artist"),
                                                animatedVisibilityScope = this@AnimatedContent,
                                            ),
                                        )
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.sharedBounds(
                                            rememberSharedContentState(key = "actionButtons"),
                                            animatedVisibilityScope = this@AnimatedContent,
                                        ),
                                    ) {
                                        EightDCrystalButton(
                                            enabled = eightDEnabled,
                                            primaryColor = adaptivePrimary,
                                            onToggle = { onEightDEnabledChange(!eightDEnabled) },
                                            onOpenSettings = { showEightDDialog = true },
                                            size = 32.dp,
                                        )

                                        val isLiked = currentSong?.song?.liked == true
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .playerCrystalGlass(
                                                    shape = CircleShape,
                                                    accentColor = Color(0xFFF43F5E),
                                                    isActive = isLiked,
                                                    highlightAlpha = if (isLiked) 0.48f else 0.36f,
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            IconButton(
                                                onClick = playerConnection::toggleLike,
                                                modifier = Modifier.size(32.dp),
                                            ) {
                                                Icon(
                                                    painter = painterResource(if (isLiked) R.drawable.favorite else R.drawable.favorite_border),
                                                    contentDescription = "Like",
                                                    tint = if (isLiked) Color(0xFFFF4D6D) else adaptivePrimary,
                                                    modifier = Modifier.size(17.dp),
                                                )
                                            }
                                        }

                                        com.beatwave.music.ui.component.TrackDownloadActionButton(
                                            mediaMetadata = mediaMetadata,
                                            tint = adaptivePrimary,
                                            size = 32.dp,
                                            iconSize = 17.dp,
                                            showCircleFrame = true,
                                        )

                                        if (targetState == PlayerInternalState.QUEUE) {
                                            IconButton(
                                                onClick = {
                                                    isQueueFullscreen = !isQueueFullscreen
                                                    controlsVisible = !isQueueFullscreen
                                                },
                                                modifier = Modifier.size(36.dp),
                                            ) {
                                                Icon(
                                                    painter = painterResource(
                                                        if (isQueueFullscreen) R.drawable.fullscreen_exit else R.drawable.fullscreen,
                                                    ),
                                                    contentDescription = if (isQueueFullscreen) "Show Controls" else "Expand Queue",
                                                    tint = adaptivePrimary,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }

                                        if (targetState == PlayerInternalState.LYRICS) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .playerCrystalGlass(shape = CircleShape, highlightAlpha = 0.38f),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                IconButton(
                                                    onClick = {
                                                        menuState.show {
                                                            LyricsMenu(
                                                                lyricsProvider = { currentLyrics },
                                                                songProvider = { currentSong?.song },
                                                                mediaMetadataProvider = { mediaMetadata!! },
                                                                onDismiss = menuState::dismiss,
                                                                onShowOffsetDialog = {
                                                                    bottomSheetPageState.show {
                                                                        ShowOffsetDialog(
                                                                            songProvider = { currentSong?.song },
                                                                        )
                                                                    }
                                                                },
                                                            )
                                                        }
                                                    },
                                                    modifier = Modifier.size(34.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.MoreVert,
                                                        contentDescription = "Lyrics Options",
                                                        tint = adaptivePrimary,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Dynamic Engine Block (Full uncluttered height for Lyrics or Embedded Queue!)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .animateEnterExit(
                                            enter = slideInVertically(animationSpec = tween(420, easing = FastOutSlowInEasing)) { it / 3 } + fadeIn(tween(420)),
                                            exit = fadeOut(animationSpec = tween(300)) + slideOutVertically(animationSpec = tween(300, easing = FastOutSlowInEasing)) { it / 3 },
                                        ),
                                ) {
                                    if (targetState == PlayerInternalState.LYRICS) {
                                        Lyrics(
                                            sliderPositionProvider = { sliderPosition ?: position },
                                            showLyrics = true,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        val queueSheetState = rememberBottomSheetState(
                                            dismissedBound = 0.dp,
                                            expandedBound = LocalConfiguration.current.screenHeightDp.dp,
                                            initialAnchor = expandedAnchor,
                                        )
                                        Queue(
                                            state = queueSheetState,
                                            playerBottomSheetState = state,
                                            navController = navController,
                                            background = Color.Transparent,
                                            onBackgroundColor = adaptivePrimary,
                                            TextBackgroundColor = adaptivePrimary,
                                            textButtonColor = adaptivePrimary,
                                            iconButtonColor = adaptivePrimary,
                                            pureBlack = false,
                                            showInlineLyrics = false,
                                            playerBackground = playerBackground,
                                            embeddedInPlayerV2 = true,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                            }
                        }
                }
            }
            
            // Persistent Controls Array (Always at the bottom)
            AnimatedVisibility(
                    visible = controlsVisible,
                    enter = fadeIn(animationSpec = tween(500, easing = LinearOutSlowInEasing)) +
                            slideInVertically(animationSpec = tween(500, easing = LinearOutSlowInEasing)) { it / 2 } +
                            androidx.compose.animation.expandVertically(animationSpec = tween(500, easing = LinearOutSlowInEasing)),
                    exit = fadeOut(animationSpec = tween(500, easing = LinearOutSlowInEasing)) +
                           slideOutVertically(animationSpec = tween(500, easing = LinearOutSlowInEasing)) { it / 2 } +
                           androidx.compose.animation.shrinkVertically(animationSpec = tween(500, easing = LinearOutSlowInEasing))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                            .padding(horizontal = 24.dp)
                    ) {

                        // Apple Music Timeline Slider
                    val currentPos = sliderPosition ?: position
                    
                    val trackInteractionSource = remember { MutableInteractionSource() }
                    val isTrackDragged by trackInteractionSource.collectIsDraggedAsState()
                    val isTrackPressed by trackInteractionSource.collectIsPressedAsState()
                    val isTrackActive = isTrackDragged || isTrackPressed
                    
                    val trackHeight by animateDpAsState(
                        targetValue = if (isTrackActive) 12.dp else 6.dp,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
                        label = "trackScale"
                    )
                    
                    Slider(
                        value = currentPos.toFloat(),
                        valueRange = 0f..(if (duration == androidx.media3.common.C.TIME_UNSET) 0f else duration.toFloat()),
                        onValueChange = { value ->
                            if (!isListenTogetherGuest) {
                                sliderPosition = value.toLong()
                            }
                        },
                        onValueChangeFinished = {
                            if (!isListenTogetherGuest) {
                                sliderPosition?.let { pos ->
                                    playerConnection.player.seekTo(pos)
                                    position = pos
                                    sliderPosition = null
                                }
                            }
                        },
                        enabled = !isListenTogetherGuest,
                        interactionSource = trackInteractionSource,
                        thumb = { Spacer(modifier = Modifier.size(0.dp)) },
                        track = { sliderState ->
                            PlayerSliderTrack(
                                sliderState = sliderState,
                                trackHeight = trackHeight,
                                colors = PlayerSliderColors.getSliderColors(
                                    activeColor = adaptivePrimary.copy(alpha = 0.8f)
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp), // Align with internal slider padding
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(makeTimeString(currentPos), color = adaptiveSecondary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        AudioQualityBadge(playerConnection, adaptivePrimary, isPlaying)
                        Text("-" + makeTimeString(maxOf(0L, duration - currentPos)), color = adaptiveSecondary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }

                    mediaMetadata?.let { meta ->
                        MatrixPlayerStrip(
                            playerConnection = playerConnection,
                            mediaId = meta.id,
                            isLocal = currentSong?.song?.isLocal == true,
                            isDownloadedInDb = currentSong?.song?.isDownloaded == true,
                            isPlaying = isPlaying,
                            navController = navController,
                            onCollapsePlayer = { state.collapseSoft() },
                            dynamicAccentColors = gradientColors,
                            contentColor = adaptivePrimary,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }

                    if (showUpNext) {
                        UpNextSong(
                            playerConnection = playerConnection,
                            titleColor = adaptivePrimary,
                            subtitleColor = adaptiveSecondary,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Floating Apple Music 5-Control Playback Deck (Shuffle · Prev · Play/Pause · Next · Repeat)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlayerShuffleDeckButton(
                            shuffleEnabled = shuffleModeEnabled,
                            enabled = !isListenTogetherGuest,
                            primaryColor = adaptivePrimary,
                            secondaryColor = adaptiveSecondary,
                            onToggle = {
                                playerConnection.toggleShuffle()
                            },
                            onResetNormal = {
                                playerConnection.resetPlaybackModeToNormal()
                            },
                        )

                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .alpha(if (isListenTogetherGuest || !canSkipPrevious) 0.35f else 1f)
                                .playerCrystalGlass(shape = CircleShape, highlightAlpha = 0.40f),
                            contentAlignment = Alignment.Center,
                        ) {
                            IconButton(
                                onClick = { playerConnection.seekToPrevious() },
                                enabled = !isListenTogetherGuest && canSkipPrevious,
                                modifier = Modifier.size(48.dp),
                            ) {
                                PlayerGlyph(
                                    slot = PlayerIconSlot.V2_PREVIOUS,
                                    fallback = R.drawable.apple_skip_previous,
                                    tint = adaptivePrimary,
                                    modifier = Modifier.size(28.dp),
                                    contentDescription = "Previous",
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .playerCrystalGlass(
                                    shape = CircleShape,
                                    isActive = true,
                                    highlightAlpha = 0.54f,
                                    borderWidth = 1.dp,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            IconButton(
                                onClick = {
                                    if (isListenTogetherGuest) {
                                        playerConnection.toggleMute()
                                    } else {
                                        playerConnection.player.togglePlayPause()
                                    }
                                },
                                modifier = Modifier.size(64.dp),
                            ) {
                                if (isListenTogetherGuest) {
                                    Icon(
                                        imageVector = if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                        contentDescription = if (isMuted) "Unmute" else "Mute",
                                        modifier = Modifier.size(34.dp),
                                        tint = adaptivePrimary
                                    )
                                } else {
                                    PlayerGlyph(
                                        slot = if (isPlaying) PlayerIconSlot.V2_PAUSE else PlayerIconSlot.V2_PLAY,
                                        fallback = if (isPlaying) R.drawable.pause_applemusic else R.drawable.play_applemusic,
                                        tint = adaptivePrimary,
                                        modifier = Modifier.size(36.dp),
                                        contentDescription = if (isPlaying) "Pause" else "Play",
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .alpha(if (isListenTogetherGuest || !canSkipNext) 0.35f else 1f)
                                .playerCrystalGlass(shape = CircleShape, highlightAlpha = 0.40f),
                            contentAlignment = Alignment.Center,
                        ) {
                            IconButton(
                                onClick = { playerConnection.seekToNext() },
                                enabled = !isListenTogetherGuest && canSkipNext,
                                modifier = Modifier.size(48.dp),
                            ) {
                                PlayerGlyph(
                                    slot = PlayerIconSlot.V2_NEXT,
                                    fallback = R.drawable.apple_skip_next,
                                    tint = adaptivePrimary,
                                    modifier = Modifier.size(28.dp),
                                    contentDescription = "Next",
                                )
                            }
                        }

                        PlayerRepeatDeckButton(
                            repeatMode = repeatMode,
                            enabled = !isListenTogetherGuest,
                            primaryColor = adaptivePrimary,
                            secondaryColor = adaptiveSecondary,
                            onCycleRepeat = {
                                playerConnection.cycleRepeatMode()
                            },
                            onResetNormal = {
                                playerConnection.resetPlaybackModeToNormal()
                            },
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Auto-Scrolling Crystal Liquid Glass Upcoming Songs Bar
                    AutoScrollingUpcomingSongsBar(
                        playerConnection = playerConnection,
                        repeatMode = repeatMode,
                        isListenTogetherGuest = isListenTogetherGuest,
                        primaryColor = adaptivePrimary,
                        secondaryColor = adaptiveSecondary,
                        onOpenQueue = { playerState = PlayerInternalState.QUEUE },
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    
                    // Audio Volume Component
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.VolumeMute, contentDescription = "Volume Down", tint = adaptiveSecondary, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(16.dp))
                        
                        val volumeInteractionSource = remember { MutableInteractionSource() }
                        val isVolDragged by volumeInteractionSource.collectIsDraggedAsState()
                        val isVolPressed by volumeInteractionSource.collectIsPressedAsState()
                        val isVolActive = isVolDragged || isVolPressed
                        
                        val volHeight by animateDpAsState(
                            targetValue = if (isVolActive) 12.dp else 6.dp,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
                            label = "volHeight"
                        )
                        
                        Slider(
                            value = if (isVolActive) systemVolume else animatedVolume,
                            onValueChange = { newValue ->
                                systemVolume = newValue
                                val targetVolume = (newValue * maxSystemVolume).toInt()
                                audioManager.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, targetVolume, 0)
                            },
                            interactionSource = volumeInteractionSource,
                            thumb = { Spacer(modifier = Modifier.size(0.dp)) },
                            track = { sliderState ->
                                PlayerSliderTrack(
                                    sliderState = sliderState,
                                    trackHeight = volHeight, 
                                    colors = PlayerSliderColors.getSliderColors(
                                        activeColor = adaptivePrimary.copy(alpha = 0.8f)
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f).height(24.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                            Icon(Icons.Default.VolumeUp, contentDescription = "Volume Up", tint = adaptiveSecondary, modifier = Modifier.size(24.dp))
                        }
                    }
                }
            // (Controls AnimatedVisibility closed above)

            // Bottom Utility Action Bar
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(animationSpec = tween(500, easing = LinearOutSlowInEasing)) +
                        slideInVertically(animationSpec = tween(500, easing = LinearOutSlowInEasing)) { it / 2 } +
                        androidx.compose.animation.expandVertically(animationSpec = tween(500, easing = LinearOutSlowInEasing)),
                exit = fadeOut(animationSpec = tween(500, easing = LinearOutSlowInEasing)) +
                       slideOutVertically(animationSpec = tween(500, easing = LinearOutSlowInEasing)) { it / 2 } +
                       androidx.compose.animation.shrinkVertically(animationSpec = tween(500, easing = LinearOutSlowInEasing))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isLyricsActive = playerState == PlayerInternalState.LYRICS
                    Box(
                        modifier = Modifier
                            .playerCrystalGlass(
                                shape = RoundedCornerShape(20.dp),
                                accentColor = Color(0xFF38BDF8),
                                isActive = isLyricsActive,
                                highlightAlpha = if (isLyricsActive) 0.50f else 0.38f,
                            )
                            .clickable {
                                playerState = if (isLyricsActive) PlayerInternalState.COVER else PlayerInternalState.LYRICS
                            },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            PlayerGlyph(
                                slot = PlayerIconSlot.V2_LYRICS,
                                fallback = R.drawable.apple_lyrics,
                                tint = if (isLyricsActive) Color.White else adaptivePrimary,
                                modifier = Modifier.size(20.dp),
                                contentDescription = "Lyrics",
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Lyrics",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isLyricsActive) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isLyricsActive) Color.White else adaptivePrimary
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .playerCrystalGlass(
                                shape = RoundedCornerShape(20.dp),
                                highlightAlpha = 0.40f,
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { showAudioDeviceBottomSheet = true }
                            )
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (BuildConfig.CAST_AVAILABLE && enableGoogleCast && bluetoothDeviceName == null) {
                                CastButton(
                                    modifier = Modifier.size(22.dp),
                                    tintColor = adaptivePrimary,
                                )
                            } else {
                                Icon(
                                    imageVector = if (bluetoothDeviceName != null) Icons.Default.Headphones else Icons.Default.VolumeUp,
                                    contentDescription = "Audio Device",
                                    tint = adaptivePrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (bluetoothDeviceName != null) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = bluetoothDeviceName!!,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = adaptivePrimary.copy(alpha = 0.88f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.widthIn(max = 110.dp)
                                )
                            }
                        }
                    }

                    val isQueueActive = playerState == PlayerInternalState.QUEUE
                    Box(
                        modifier = Modifier
                            .playerCrystalGlass(
                                shape = RoundedCornerShape(20.dp),
                                accentColor = Color(0xFF818CF8),
                                isActive = isQueueActive,
                                highlightAlpha = if (isQueueActive) 0.50f else 0.38f,
                            )
                            .clickable {
                                playerState = if (isQueueActive) PlayerInternalState.COVER else PlayerInternalState.QUEUE
                            },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            PlayerGlyph(
                                slot = PlayerIconSlot.V2_QUEUE,
                                fallback = R.drawable.apple_queue,
                                tint = if (isQueueActive) Color.White else adaptivePrimary,
                                modifier = Modifier.size(20.dp),
                                contentDescription = "Queue",
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Queue",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isQueueActive) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isQueueActive) Color.White else adaptivePrimary
                            )
                        }
                    }
                }
            }
        }
        
        if (showAudioDeviceBottomSheet) {
            AudioDeviceBottomSheet(onDismiss = { showAudioDeviceBottomSheet = false })
        }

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
    }
}

