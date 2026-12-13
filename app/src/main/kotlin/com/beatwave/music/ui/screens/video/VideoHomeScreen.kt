/**
 * Matrix Wave — Redesigned Crystal Liquid Glass Video Menu (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.screens.video

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.beatwave.music.LocalPlayerAwareWindowInsets
import com.beatwave.music.LocalPlayerConnection
import com.beatwave.music.constants.VideoDefaultSortKey
import com.beatwave.music.constants.VideoGridLayoutKey
import com.beatwave.music.ui.component.CachedVideoThumbnail
import com.beatwave.music.ui.component.CrystalGlassSurface
import com.beatwave.music.ui.component.DevicePerformanceTier
import com.beatwave.music.ui.component.GlassComponent
import com.beatwave.music.ui.component.GlassContinueWatchingCard
import com.beatwave.music.ui.component.GlassMediaCard
import com.beatwave.music.ui.component.GlassNavItem
import com.beatwave.music.ui.component.GlassSearchField
import com.beatwave.music.ui.component.GlassSectionBottomNav
import com.beatwave.music.ui.component.GlassSectionHeader
import com.beatwave.music.ui.component.GlassStatCard
import com.beatwave.music.ui.component.GlassTopBar
import com.beatwave.music.ui.component.LocalAppBackdrop
import com.beatwave.music.ui.component.LocalGlassEffectConfig
import com.beatwave.music.ui.component.MediaShiftingBlurredBackground
import com.beatwave.music.ui.component.backdrop.backdrops.layerBackdrop
import com.beatwave.music.ui.component.backdrop.backdrops.rememberBackdropFreeze
import com.beatwave.music.ui.component.backdrop.backdrops.rememberLayerBackdrop
import com.beatwave.music.ui.component.isGlassAllowed
import com.beatwave.music.ui.component.rememberDevicePerformanceTier
import com.beatwave.music.ui.component.rememberMediaShiftingBackdrop
import com.beatwave.music.ui.screens.Screens
import com.beatwave.music.ui.component.formatFileSize
import com.beatwave.music.ui.component.formatVideoDuration
import com.beatwave.music.ui.component.rememberGlassThemeTokens
import com.beatwave.music.utils.rememberPreference
import com.beatwave.music.video.PlayableVideoEntry
import com.beatwave.music.video.data.VideoMediaTypes
import com.beatwave.music.video.data.VideoPlaybackHistoryEntity
import com.beatwave.music.video.local.LocalVideoFolder
import com.beatwave.music.video.local.LocalVideoItem
import com.beatwave.music.video.local.LocalVideoSortMode

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VideoHomeScreen(
    navController: NavController,
    viewModel: VideoHubViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val tokens = rememberGlassThemeTokens()
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    val localVideos by viewModel.sortedFilteredLocalVideos.collectAsState()
    val allLocalVideos by viewModel.publicLocalVideos.collectAsState()
    val folders by viewModel.localFolders.collectAsState()
    val duplicates by viewModel.duplicateGroups.collectAsState()
    val isScanningLocal by viewModel.isScanningLocal.collectAsState()
    val localSortMode by viewModel.localSortMode.collectAsState()
    val videoFilter by viewModel.videoFilter.collectAsState()
    val selectedFolderFilter by viewModel.selectedVideoFolder.collectAsState()
    val localFavorites by viewModel.localFavoriteUris.collectAsState()
    val localPlaylists by viewModel.localVideoPlaylists.collectAsState()

    val visibleIptvChannels by viewModel.visibleChannels.collectAsState()
    val continueWatching by viewModel.continueWatchingItems.collectAsState()
    val playbackHistory by viewModel.playbackHistory.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()

    val defaultSortName by rememberPreference(VideoDefaultSortKey, defaultValue = LocalVideoSortMode.DATE.name)
    var isGridLayout by rememberPreference(VideoGridLayoutKey, defaultValue = true)
    LaunchedEffect(defaultSortName) {
        viewModel.setLocalSortMode(LocalVideoSortMode.fromNameOrDefault(defaultSortName))
    }

    var showSearchBar by rememberSaveable { mutableStateOf(false) }
    var browsingFolders by rememberSaveable { mutableStateOf(false) }
    var activeFolderPath by rememberSaveable { mutableStateOf<String?>(null) }

    // Sheets & Dialogs
    var showAddSheet by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showContinueWatchingSheet by remember { mutableStateOf(false) }
    var optionsVideo by remember { mutableStateOf<LocalVideoItem?>(null) }
    var infoVideo by remember { mutableStateOf<LocalVideoItem?>(null) }
    var videoToAddToPlaylist by remember { mutableStateOf<LocalVideoItem?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var showDuplicatesDialog by remember { mutableStateOf(false) }

    val videoPermission = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_VIDEO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }
    var hasVideoPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, videoPermission) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasVideoPermission = granted
        if (granted) viewModel.scanLocalVideos()
    }

    val openSafVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.openSafVideo(context, uri) {
                navController.navigate("video_player")
            }
        }
    }

    val pendingDeleteIntent by viewModel.pendingSystemDeleteIntent.collectAsState()
    val systemDeleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) {
        viewModel.clearPendingSystemDeleteIntent()
        viewModel.scanLocalVideos()
    }
    LaunchedEffect(pendingDeleteIntent) {
        val intent = pendingDeleteIntent ?: return@LaunchedEffect
        runCatching {
            systemDeleteLauncher.launch(IntentSenderRequest.Builder(intent).build())
        }.onFailure {
            viewModel.clearPendingSystemDeleteIntent()
        }
    }

    LaunchedEffect(hasVideoPermission) {
        if (hasVideoPermission && allLocalVideos.isEmpty()) {
            viewModel.scanLocalVideos()
        }
    }

    val historyByKey = remember(playbackHistory) { playbackHistory.associateBy { it.mediaKey } }

    val statusTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topBarClearance = statusTopPadding + 70.dp
    val bottomClearance = navBarBottom + 96.dp

    val displayVideos = remember(browsingFolders, activeFolderPath, localVideos) {
        val folderPath = activeFolderPath
        if (browsingFolders && folderPath != null) {
            localVideos.filter { it.folderPath == folderPath }
        } else {
            localVideos
        }
    }

    fun resumeHistoryEntry(entry: VideoPlaybackHistoryEntity) {
        viewModel.sessionHolder.openSingleEntry(
            PlayableVideoEntry(
                mediaKey = entry.mediaKey,
                title = entry.title,
                uri = entry.uri,
                subtitle = entry.subtitle,
                logoUrl = entry.logoOrThumbUrl,
                isLiveIptv = entry.isLive,
                channelId = entry.channelId,
                durationMs = entry.durationMs,
                resumePositionMs = entry.positionMs,
            ),
        )
        navController.navigate("video_player")
    }

    val playerConnection = LocalPlayerConnection.current
    val activeMusicMeta = playerConnection?.mediaMetadata?.collectAsState()?.value

    // Drive full Video Menu blurred color-shifting background from the last played media
    // (most recent local video -> IPTV channel logo -> active music artwork -> first local video)
    val latestHistory = playbackHistory.firstOrNull()
    val lastLocalVideoUri = remember(latestHistory, allLocalVideos) {
        when {
            latestHistory != null && !latestHistory.isLive && latestHistory.mediaType == VideoMediaTypes.LOCAL_VIDEO ->
                latestHistory.uri
            latestHistory == null -> allLocalVideos.firstOrNull()?.uri
            else -> null
        }
    }
    val lastImageUrl = remember(latestHistory, activeMusicMeta) {
        when {
            !latestHistory?.logoOrThumbUrl.isNullOrBlank() -> latestHistory?.logoOrThumbUrl
            !activeMusicMeta?.thumbnailUrl.isNullOrBlank() -> activeMusicMeta?.thumbnailUrl
            else -> null
        }
    }
    val shiftingPalette = rememberMediaShiftingBackdrop(
        lastLocalVideoUri = lastLocalVideoUri,
        lastImageUrl = lastImageUrl,
        tokens = tokens,
    )

    val bgTop = shiftingPalette.topColor
    val bgMid = shiftingPalette.midColor
    val bgBottom = shiftingPalette.bottomColor
    val onDrawBackdrop: ContentDrawScope.() -> Unit = remember(bgTop, bgMid, bgBottom) {
        val brush = Brush.verticalGradient(colors = listOf(bgTop, bgMid, bgBottom))
        val block: ContentDrawScope.() -> Unit = {
            drawRect(brush)
            drawContent()
        }
        block
    }
    val screenBackdrop = rememberLayerBackdrop(onDraw = onDrawBackdrop)
    val glassConfig = LocalGlassEffectConfig.current
    val useScreenBackdrop = glassConfig.isEnabledFor(GlassComponent.NAV_BAR) && isGlassAllowed()
    val deviceTier = rememberDevicePerformanceTier()
    val backdropFreeze = rememberBackdropFreeze()
    val entryClockNs = remember { System.nanoTime() }
    val liveFreezeProvider: () -> Boolean = remember(deviceTier, backdropFreeze, entryClockNs) {
        if (deviceTier == DevicePerformanceTier.LOW) {
            backdropFreeze.frozen
        } else {
            // Freeze only during the 300ms route slide-in; refract live background colors while scrolling.
            { System.nanoTime() - entryClockNs < 300_000_000L }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Backdrop Source Sibling — blurred shifting colors from last playing media + scrollable grid
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (useScreenBackdrop) {
                        Modifier
                            .graphicsLayer()
                            .layerBackdrop(
                                screenBackdrop,
                                frozen = liveFreezeProvider,
                            )
                            .graphicsLayer()
                            .then(
                                if (deviceTier == DevicePerformanceTier.LOW) {
                                    Modifier.nestedScroll(backdropFreeze.connection)
                                } else {
                                    Modifier
                                },
                            )
                    } else {
                        Modifier
                    },
                ),
        ) {
        MediaShiftingBlurredBackground(
            palette = shiftingPalette,
            isDark = tokens.isDark,
            modifier = Modifier.fillMaxSize(),
        )
        // Scrollable Video Content — strictly independent from the persistent floating GlassTopBar
        LazyVerticalGrid(
            state = gridState,
            columns = if (isGridLayout) GridCells.Adaptive(minSize = 158.dp) else GridCells.Fixed(1),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = topBarClearance,
                bottom = bottomClearance,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. Collapsible Glass Search Bar
            item(key = "video_search", span = { GridItemSpan(maxLineSpan) }) {
                AnimatedVisibility(
                    visible = showSearchBar,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    GlassSearchField(
                        query = searchQuery,
                        onQueryChange = { viewModel.setSearchQuery(it) },
                        placeholder = "Search title, file name, folder, resolution...",
                    )
                }
            }

            // 2. Status Banner (if any)
            statusBanner?.let { banner ->
                item(key = "video_status_banner", span = { GridItemSpan(maxLineSpan) }) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = tokens.cyanAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, tokens.cyanAccent.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = banner,
                                color = tokens.textPrimary,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { viewModel.clearStatusBanner() },
                                modifier = Modifier.size(24.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Dismiss",
                                    tint = tokens.textPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 3. Coordinated Equal-Height Bento Dashboard Statistics (Local · IPTV · Folders)
            item(key = "video_stats_row", span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GlassStatCard(
                        icon = Icons.Rounded.Smartphone,
                        count = allLocalVideos.size,
                        label = "Local",
                        accentColor = tokens.cyanAccent,
                        selected = !browsingFolders && videoFilter != VideoLibraryFilter.FAVORITES,
                        subtitle = "videos",
                        onClick = {
                            browsingFolders = false
                            activeFolderPath = null
                            viewModel.setSelectedVideoFolder(null)
                            viewModel.setVideoFilter(VideoLibraryFilter.ALL)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    GlassStatCard(
                        icon = Icons.Rounded.SatelliteAlt,
                        count = visibleIptvChannels.size,
                        label = "IPTV",
                        accentColor = tokens.indigoAccent,
                        selected = false,
                        subtitle = "channels",
                        onClick = { navController.navigate("iptv") },
                        modifier = Modifier.weight(1f),
                    )
                    GlassStatCard(
                        icon = Icons.Rounded.Folder,
                        count = folders.size,
                        label = "Folders",
                        accentColor = tokens.mintAccent,
                        selected = browsingFolders,
                        subtitle = "indexed",
                        onClick = {
                            browsingFolders = !browsingFolders
                            activeFolderPath = null
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // 3b. One-Tap Private Channel & Video Vault Entry Card
            item(key = "video_private_vault_bar", span = { GridItemSpan(maxLineSpan) }) {
                CrystalGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { navController.navigate("video/vault") },
                    shape = RoundedCornerShape(18.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(tokens.cyanAccent.copy(alpha = 0.16f))
                                .border(0.7.dp, tokens.cyanAccent.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = tokens.cyanAccent,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Private Channel & Video Vault",
                                color = tokens.textPrimary,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Hide & lock private videos and IPTV channels by category",
                                color = tokens.textSecondary,
                                fontSize = 11.sp,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = tokens.pillSurface,
                            border = BorderStroke(0.7.dp, tokens.rimLight),
                        ) {
                            Text(
                                text = "PIN Locked",
                                color = tokens.textPrimary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            // 4. Runtime Video Permission Card (when MediaStore video access not yet granted)
            if (!hasVideoPermission) {
                item(key = "video_permission_card", span = { GridItemSpan(maxLineSpan) }) {
                    CrystalGlassSurface(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VideoLibrary,
                                    contentDescription = null,
                                    tint = tokens.cyanAccent,
                                )
                                Text(
                                    text = "Access Device Videos",
                                    color = tokens.textPrimary,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Text(
                                text = "Grant video permission to index your local videos, folders, and thumbnails, or open a single file directly.",
                                color = tokens.textSecondary,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = { permissionLauncher.launch(videoPermission) }) {
                                    Text("Grant Access")
                                }
                                OutlinedButton(onClick = { openSafVideoLauncher.launch(arrayOf("video/*")) }) {
                                    Text("Open File")
                                }
                            }
                        }
                    }
                }
            }

            // 5. Continue Watching Section (Horizontal Glass Carousel) — Reference Image A
            if (continueWatching.isNotEmpty() && !browsingFolders) {
                item(key = "continue_watching_section", span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassSectionHeader(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Continue Watching",
                            actionLabel = "See all",
                            showChevron = true,
                            onActionClick = { showContinueWatchingSheet = true },
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(continueWatching.take(10), key = { it.mediaKey }) { entry ->
                                GlassContinueWatchingCard(
                                    item = entry,
                                    onClick = { resumeHistoryEntry(entry) },
                                )
                            }
                        }
                    }
                }
            }

            // 6. Folder Browser Mode OR Video Library Section
            if (browsingFolders && activeFolderPath == null) {
                item(key = "folders_section_header", span = { GridItemSpan(maxLineSpan) }) {
                    GlassSectionHeader(
                        icon = Icons.Rounded.Folder,
                        title = "Folders (${folders.size})",
                        actionLabel = "All Videos",
                        onActionClick = { browsingFolders = false },
                    )
                }
                if (folders.isEmpty()) {
                    item(key = "folders_empty", span = { GridItemSpan(maxLineSpan) }) {
                        VideoEmptyGlassCard(
                            title = "No Video Folders Indexed",
                            message = "Grant media access or rescan to browse device video folders.",
                            actionLabel = "Rescan",
                            onAction = {
                                if (hasVideoPermission) viewModel.scanLocalVideos()
                                else permissionLauncher.launch(videoPermission)
                            },
                        )
                    }
                } else {
                    items(folders, key = { it.path }) { folder ->
                        VideoFolderGlassCard(
                            folder = folder,
                            onClick = { activeFolderPath = folder.path },
                            onHide = { viewModel.excludeFolder(folder.path) },
                        )
                    }
                }
            } else {
                // Library Header (or Active Folder Header)
                item(key = "library_section_header", span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (browsingFolders && activeFolderPath != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                IconButton(onClick = { activeFolderPath = null }) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back to folders",
                                        tint = tokens.textPrimary,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = activeFolderPath!!.substringAfterLast('/'),
                                        color = tokens.textPrimary,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${displayVideos.size} videos • $activeFolderPath",
                                        color = tokens.textSecondary,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        } else {
                            GlassSectionHeader(
                                icon = Icons.Rounded.Layers,
                                title = "Library",
                                actionLabel = "Filter",
                                actionIcon = Icons.Rounded.Tune,
                                onActionClick = { showFilterSheet = true },
                            )
                        }

                        // Active Filter / Sort / Duplicate Indicator Row
                        val hasActiveFilter = videoFilter != VideoLibraryFilter.ALL ||
                            selectedFolderFilter != null ||
                            duplicates.isNotEmpty()
                        if (hasActiveFilter) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (videoFilter != VideoLibraryFilter.ALL) {
                                    item(key = "chip_active_filter") {
                                        FilterChip(
                                            selected = true,
                                            onClick = { viewModel.setVideoFilter(VideoLibraryFilter.ALL) },
                                            label = { Text(videoFilter.label) },
                                            trailingIcon = {
                                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                                            },
                                        )
                                    }
                                }
                                if (selectedFolderFilter != null) {
                                    item(key = "chip_active_folder") {
                                        FilterChip(
                                            selected = true,
                                            onClick = { viewModel.setSelectedVideoFolder(null) },
                                            label = { Text(selectedFolderFilter!!.substringAfterLast('/')) },
                                            trailingIcon = {
                                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                                            },
                                        )
                                    }
                                }
                                if (duplicates.isNotEmpty()) {
                                    item(key = "chip_dupes") {
                                        FilterChip(
                                            selected = false,
                                            onClick = { showDuplicatesDialog = true },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Rounded.WarningAmber,
                                                    contentDescription = null,
                                                    tint = Color(0xFFFBBF24),
                                                    modifier = Modifier.size(15.dp),
                                                )
                                            },
                                            label = { Text("${duplicates.size} Duplicates") },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (isScanningLocal && displayVideos.isEmpty()) {
                    item(key = "video_loading", span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = tokens.cyanAccent)
                        }
                    }
                } else if (displayVideos.isEmpty() && hasVideoPermission) {
                    item(key = "video_empty", span = { GridItemSpan(maxLineSpan) }) {
                        VideoEmptyGlassCard(
                            title = if (searchQuery.isNotBlank() || videoFilter != VideoLibraryFilter.ALL) {
                                "No Matching Videos"
                            } else {
                                "No Local Videos Found"
                            },
                            message = if (searchQuery.isNotBlank() || videoFilter != VideoLibraryFilter.ALL) {
                                "Try clearing your search or filter, or switch to IPTV to stream live channels."
                            } else {
                                "Open a video file from storage, rescan local media, or tap IPTV above to add M3U playlists."
                            },
                            actionLabel = if (videoFilter != VideoLibraryFilter.ALL || searchQuery.isNotBlank()) {
                                "Clear Filters"
                            } else {
                                "Open Video File"
                            },
                            onAction = {
                                if (videoFilter != VideoLibraryFilter.ALL || searchQuery.isNotBlank()) {
                                    viewModel.setVideoFilter(VideoLibraryFilter.ALL)
                                    viewModel.setSelectedVideoFolder(null)
                                    viewModel.setSearchQuery("")
                                } else {
                                    openSafVideoLauncher.launch(arrayOf("video/*"))
                                }
                            },
                        )
                    }
                } else {
                    itemsIndexed(displayVideos, key = { _, v -> v.uri }) { idx, video ->
                        GlassMediaCard(
                            video = video,
                            isFavorite = video.uri in localFavorites,
                            resumePositionMs = historyByKey[video.uri]?.positionMs ?: 0L,
                            isGridMode = isGridLayout,
                            onPlay = {
                                viewModel.openLocalVideoQueue(displayVideos, idx)
                                navController.navigate("video_player")
                            },
                            onToggleFavorite = { viewModel.toggleLocalVideoFavorite(video) },
                            onShare = { viewModel.shareLocalVideo(context, video) },
                            onMoreClick = { optionsVideo = video },
                        )
                    }
                }
            }
        }
        }

        // Real-Time Liquid Glass Chrome Siblings (Top Floating Panel + Home-Matched Bottom Menu)
        CompositionLocalProvider(
            LocalAppBackdrop provides if (useScreenBackdrop) screenBackdrop else null,
        ) {
            // Persistent Floating Glass Video Top Bar — Home-matched real liquid glass, NEVER collapses!
            GlassTopBar(
                title = "Video",
                leadingIcon = Icons.Rounded.PlayArrow,
                isGridLayout = isGridLayout,
                isSearchActive = showSearchBar,
                onBackClick = {
                    if (browsingFolders && activeFolderPath != null) {
                        activeFolderPath = null
                    } else if (browsingFolders) {
                        browsingFolders = false
                    } else if (!navController.popBackStack()) {
                        navController.navigate(Screens.Home.route) {
                            launchSingleTop = true
                        }
                    }
                },
                onSearchClick = {
                    showSearchBar = !showSearchBar
                    if (!showSearchBar) viewModel.setSearchQuery("")
                },
                onToggleLayoutClick = { isGridLayout = !isGridLayout },
                onAddClick = { showAddSheet = true },
                modifier = Modifier.align(Alignment.TopCenter),
            )

            // Section-Aware Floating Liquid Glass Video Bottom Navigation (Video · IPTV · Library · Favorites + Search)
            val isVideoRootSelected = !browsingFolders && videoFilter != VideoLibraryFilter.FAVORITES && !showSearchBar
            GlassSectionBottomNav(
                items = listOf(
                    GlassNavItem(
                        id = "video",
                        label = "Video",
                        icon = Icons.Rounded.VideoLibrary,
                        selected = isVideoRootSelected,
                        accentColor = tokens.cyanAccent,
                        onClick = {
                            browsingFolders = false
                            activeFolderPath = null
                            showSearchBar = false
                            viewModel.setSearchQuery("")
                            viewModel.setVideoFilter(VideoLibraryFilter.ALL)
                            viewModel.setSelectedVideoFolder(null)
                        },
                    ),
                    GlassNavItem(
                        id = "iptv",
                        label = "IPTV",
                        icon = Icons.Rounded.SatelliteAlt,
                        selected = false,
                        accentColor = tokens.indigoAccent,
                        onClick = { navController.navigate("iptv") },
                    ),
                    GlassNavItem(
                        id = "library",
                        label = "Library",
                        icon = Icons.Rounded.Layers,
                        selected = browsingFolders,
                        accentColor = tokens.mintAccent,
                        onClick = {
                            browsingFolders = !browsingFolders
                            activeFolderPath = null
                        },
                    ),
                    GlassNavItem(
                        id = "favorites",
                        label = "Favorites",
                        icon = Icons.Rounded.Favorite,
                        selected = !browsingFolders && videoFilter == VideoLibraryFilter.FAVORITES,
                        accentColor = tokens.pinkAccent,
                        onClick = {
                            browsingFolders = false
                            activeFolderPath = null
                            viewModel.setVideoFilter(
                                if (videoFilter == VideoLibraryFilter.FAVORITES) VideoLibraryFilter.ALL
                                else VideoLibraryFilter.FAVORITES,
                            )
                        },
                    ),
                    GlassNavItem(
                        id = "scroll_up",
                        label = "Top",
                        icon = Icons.Rounded.KeyboardArrowUp,
                        selected = false,
                        accentColor = tokens.aquaAccent,
                        onClick = {
                            scope.launch { gridState.animateScrollToItem(0) }
                        },
                    ),
                ),
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    // ===== Quick Add / Import Glass Sheet =====
    if (showAddSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = tokens.bgMid,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Video & IPTV Actions",
                    color = tokens.textPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                SheetActionRow(
                    icon = Icons.Rounded.FolderOpen,
                    title = "Open Local Video File",
                    subtitle = "Pick any video file via Android storage picker",
                    accent = tokens.cyanAccent,
                    onClick = {
                        showAddSheet = false
                        openSafVideoLauncher.launch(arrayOf("video/*"))
                    },
                )
                SheetActionRow(
                    icon = Icons.Rounded.SatelliteAlt,
                    title = "Open IPTV Dashboard",
                    subtitle = "${visibleIptvChannels.size} channels • Live Now, Categories & Favorites",
                    accent = tokens.indigoAccent,
                    onClick = {
                        showAddSheet = false
                        navController.navigate("iptv")
                    },
                )
                SheetActionRow(
                    icon = Icons.Rounded.Add,
                    title = "Import IPTV Playlist (M3U / URL / Git)",
                    subtitle = "Add remote M3U/M3U8, GitHub repo, or local file",
                    accent = tokens.mintAccent,
                    onClick = {
                        showAddSheet = false
                        navController.navigate("video/add_playlist")
                    },
                )
                SheetActionRow(
                    icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    title = "Manage IPTV Playlists",
                    subtitle = "Refresh, edit, auto-sync, or delete saved playlists",
                    accent = tokens.aquaAccent,
                    onClick = {
                        showAddSheet = false
                        navController.navigate("video/playlists")
                    },
                )
                SheetActionRow(
                    icon = Icons.Rounded.Refresh,
                    title = if (isScanningLocal) "Scanning Device Videos..." else "Rescan Local Videos",
                    subtitle = "Refresh local library and folders from MediaStore",
                    accent = tokens.cyanAccent,
                    onClick = {
                        showAddSheet = false
                        if (hasVideoPermission) viewModel.scanLocalVideos()
                        else permissionLauncher.launch(videoPermission)
                    },
                )
                SheetActionRow(
                    icon = Icons.Rounded.Lock,
                    title = "Private Channel & Video Vault",
                    subtitle = "PIN-locked private videos & hidden IPTV channels by category",
                    accent = tokens.pinkAccent,
                    onClick = {
                        showAddSheet = false
                        navController.navigate("video/vault")
                    },
                )
                SheetActionRow(
                    icon = Icons.Rounded.Settings,
                    title = "Video & IPTV Settings",
                    subtitle = "Resume playback, gestures, auto-sync & hidden folders",
                    accent = tokens.textSecondary,
                    onClick = {
                        showAddSheet = false
                        navController.navigate("video/settings")
                    },
                )
                Spacer(Modifier.height(18.dp))
            }
        }
    }

    // ===== Glass Filter & Sort Sheet =====
    if (showFilterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = tokens.bgMid,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Filter & Sort Library",
                        color = tokens.textPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    TextButton(
                        onClick = {
                            viewModel.setVideoFilter(VideoLibraryFilter.ALL)
                            viewModel.setSelectedVideoFolder(null)
                            viewModel.setLocalSortMode(LocalVideoSortMode.DATE)
                        },
                    ) {
                        Text("Reset")
                    }
                }

                Text(
                    text = "Filter By",
                    color = tokens.textSecondary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    VideoLibraryFilter.entries.forEach { f ->
                        FilterChip(
                            selected = videoFilter == f,
                            onClick = {
                                viewModel.setVideoFilter(f)
                                browsingFolders = false
                            },
                            label = { Text(f.label) },
                        )
                    }
                }

                HorizontalDivider(color = tokens.rimCyan.copy(alpha = 0.25f))

                Text(
                    text = "Sort By",
                    color = tokens.textSecondary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LocalVideoSortMode.entries.forEach { mode ->
                        FilterChip(
                            selected = localSortMode == mode,
                            onClick = { viewModel.setLocalSortMode(mode) },
                            label = { Text(mode.label) },
                        )
                    }
                }

                if (folders.isNotEmpty()) {
                    HorizontalDivider(color = tokens.rimCyan.copy(alpha = 0.25f))
                    Text(
                        text = "Folder",
                        color = tokens.textSecondary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item(key = "folder_all") {
                            FilterChip(
                                selected = selectedFolderFilter == null,
                                onClick = { viewModel.setSelectedVideoFolder(null) },
                                label = { Text("All Folders") },
                            )
                        }
                        items(folders, key = { it.path }) { folder ->
                            FilterChip(
                                selected = selectedFolderFilter == folder.path,
                                onClick = { viewModel.setSelectedVideoFolder(folder.path) },
                                label = { Text("${folder.name} (${folder.videoCount})") },
                            )
                        }
                    }
                }

                if (localPlaylists.isNotEmpty()) {
                    HorizontalDivider(color = tokens.rimCyan.copy(alpha = 0.25f))
                    Text(
                        text = "Saved Video Playlists (${localPlaylists.size})",
                        color = tokens.textSecondary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    localPlaylists.forEach { pl ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(pl.name, color = tokens.textPrimary, style = MaterialTheme.typography.bodyMedium)
                            IconButton(onClick = { viewModel.deleteLocalVideoPlaylist(pl.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete playlist", tint = Color(0xFFF87171))
                            }
                        }
                    }
                }

                Button(
                    onClick = { showFilterSheet = false },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Apply (${localVideos.size} videos)")
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // ===== Continue Watching / Video History Sheet (Grid + List View with Video Thumbnails) =====
    if (showContinueWatchingSheet) {
        var isHistoryGridView by rememberSaveable { mutableStateOf(true) }
        ModalBottomSheet(
            onDismissRequest = { showContinueWatchingSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = tokens.bgMid,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Continue Watching (${continueWatching.size})",
                        color = tokens.textPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { isHistoryGridView = !isHistoryGridView },
                            shape = RoundedCornerShape(999.dp),
                            color = tokens.pillSurface,
                            border = BorderStroke(0.7.dp, tokens.rimLight),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = if (isHistoryGridView) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                                    contentDescription = if (isHistoryGridView) "Switch to list view" else "Switch to grid view",
                                    tint = tokens.textPrimary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = if (isHistoryGridView) "List" else "Grid",
                                    color = tokens.textPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                        if (continueWatching.isNotEmpty()) {
                            TextButton(onClick = { viewModel.clearPlaybackHistory() }) {
                                Text("Clear All", color = Color(0xFFF87171))
                            }
                        }
                    }
                }
                if (isHistoryGridView) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.height(410.dp),
                    ) {
                        items(continueWatching, key = { it.mediaKey }) { entry ->
                            val progress = if (entry.durationMs > 0L) {
                                (entry.positionMs.toFloat() / entry.durationMs.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            CrystalGlassSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showContinueWatchingSheet = false
                                        resumeHistoryEntry(entry)
                                    },
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(16f / 10f)
                                            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                                            .background(Color(0xFF0E1015)),
                                    ) {
                                        CachedVideoThumbnail(
                                            uri = entry.uri,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.verticalGradient(
                                                        0f to Color.Black.copy(alpha = 0.22f),
                                                        0.55f to Color.Transparent,
                                                        1f to Color.Black.copy(alpha = 0.72f),
                                                    ),
                                                ),
                                        )
                                        // Center Play Indicator
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.Center)
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.55f))
                                                .border(0.8.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        // Top-Right Remove Button
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.62f))
                                                .clickable { viewModel.removeHistoryItem(entry.mediaKey) },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Remove",
                                                tint = Color.White,
                                                modifier = Modifier.size(13.dp),
                                            )
                                        }
                                        // Bottom Timestamp Pill
                                        Surface(
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(start = 6.dp, bottom = 7.dp),
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color.Black.copy(alpha = 0.70f),
                                        ) {
                                            Text(
                                                text = "${formatVideoDuration(entry.positionMs)} / ${formatVideoDuration(entry.durationMs)}",
                                                color = Color.White,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                        // Bottom Progress Bar
                                        if (progress > 0f) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .fillMaxWidth()
                                                    .height(3.dp)
                                                    .background(Color.White.copy(alpha = 0.22f)),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(progress)
                                                        .height(3.dp)
                                                        .background(tokens.cyanAccent),
                                                )
                                            }
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = entry.title,
                                            color = tokens.textPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        entry.subtitle?.takeIf { it.isNotBlank() }?.let { sub ->
                                            Text(
                                                text = sub,
                                                color = tokens.textSecondary,
                                                fontSize = 10.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.height(410.dp),
                    ) {
                        items(continueWatching, key = { it.mediaKey }) { entry ->
                            val progress = if (entry.durationMs > 0L) {
                                (entry.positionMs.toFloat() / entry.durationMs.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            CrystalGlassSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showContinueWatchingSheet = false
                                        resumeHistoryEntry(entry)
                                    },
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(96.dp)
                                            .height(56.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFF0E1015)),
                                    ) {
                                        CachedVideoThumbnail(
                                            uri = entry.uri,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        if (progress > 0f) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .fillMaxWidth()
                                                    .height(3.dp)
                                                    .background(Color.White.copy(alpha = 0.25f)),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(progress)
                                                        .height(3.dp)
                                                        .background(tokens.cyanAccent),
                                                )
                                            }
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.title,
                                            color = tokens.textPrimary,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "Resume at ${formatVideoDuration(entry.positionMs)} / ${formatVideoDuration(entry.durationMs)}",
                                            color = tokens.textSecondary,
                                            fontSize = 11.sp,
                                        )
                                    }
                                    IconButton(onClick = { viewModel.removeHistoryItem(entry.mediaKey) }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = tokens.textSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    // ===== Video More Options Glass Bottom Sheet =====
    optionsVideo?.let { video ->
        val isFav = video.uri in localFavorites
        ModalBottomSheet(
            onDismissRequest = { optionsVideo = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = tokens.bgMid,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = video.title,
                    color = tokens.textPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOfNotNull(
                        video.resolutionLabel.takeIf { it.isNotBlank() },
                        formatVideoDuration(video.durationMs),
                        formatFileSize(video.sizeBytes),
                        video.folderName,
                    ).joinToString(" • "),
                    color = tokens.textSecondary,
                    style = MaterialTheme.typography.labelSmall,
                )
                Spacer(Modifier.height(6.dp))
                SheetActionRow(
                    icon = Icons.Rounded.PlayArrow,
                    title = "Play Video",
                    subtitle = "Open in Matrix Video Player",
                    accent = tokens.cyanAccent,
                    onClick = {
                        val idx = displayVideos.indexOfFirst { it.uri == video.uri }.coerceAtLeast(0)
                        optionsVideo = null
                        viewModel.openLocalVideoQueue(displayVideos.ifEmpty { listOf(video) }, idx)
                        navController.navigate("video_player")
                    },
                )
                SheetActionRow(
                    icon = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    title = if (isFav) "Remove from Favorites" else "Add to Favorites",
                    subtitle = "Pin to your Favorite Videos filter",
                    accent = tokens.pinkAccent,
                    onClick = {
                        viewModel.toggleLocalVideoFavorite(video)
                        optionsVideo = null
                    },
                )
                SheetActionRow(
                    icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    title = "Add to Video Playlist",
                    subtitle = "Save into a local video playlist",
                    accent = tokens.indigoAccent,
                    onClick = {
                        optionsVideo = null
                        videoToAddToPlaylist = video
                    },
                )
                SheetActionRow(
                    icon = Icons.Rounded.Share,
                    title = "Share Video",
                    subtitle = "Send via Android share sheet",
                    accent = tokens.aquaAccent,
                    onClick = {
                        optionsVideo = null
                        viewModel.shareLocalVideo(context, video)
                    },
                )
                SheetActionRow(
                    icon = Icons.Rounded.Info,
                    title = "File Information",
                    subtitle = "View full path, resolution, size & codec MIME type",
                    accent = tokens.mintAccent,
                    onClick = {
                        optionsVideo = null
                        infoVideo = video
                    },
                )
                SheetActionRow(
                    icon = Icons.Rounded.Lock,
                    title = "Lock in Private Vault",
                    subtitle = "Hide this video from public library & move to Private Vault",
                    accent = tokens.indigoAccent,
                    onClick = {
                        viewModel.lockLocalVideoToVault(video, "Personal")
                        optionsVideo = null
                    },
                )
                SheetActionRow(
                    icon = Icons.Rounded.VisibilityOff,
                    title = "Hide Folder (${video.folderName})",
                    subtitle = "Exclude this folder from Video Library",
                    accent = Color(0xFFF87171),
                    onClick = {
                        viewModel.excludeFolder(video.folderPath)
                        optionsVideo = null
                    },
                )
                Spacer(Modifier.height(18.dp))
            }
        }
    }

    // ===== Video File Information Dialog =====
    infoVideo?.let { video ->
        AlertDialog(
            onDismissRequest = { infoVideo = null },
            title = { Text("File Information") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoLine("Title", video.title)
                    InfoLine("File", video.displayName)
                    InfoLine("Folder", video.folderPath)
                    InfoLine("Resolution", if (video.width > 0 && video.height > 0) "${video.width}×${video.height} (${video.resolutionLabel})" else "Unknown")
                    InfoLine("Duration", formatVideoDuration(video.durationMs))
                    InfoLine("Size", formatFileSize(video.sizeBytes))
                    InfoLine("Type", video.mimeType.ifBlank { "video/*" })
                }
            },
            confirmButton = {
                TextButton(onClick = { infoVideo = null }) { Text("Close") }
            },
        )
    }

    // ===== Add Video to Local Playlist Dialog =====
    videoToAddToPlaylist?.let { targetVideo ->
        AlertDialog(
            onDismissRequest = { videoToAddToPlaylist = null },
            title = { Text("Add to Video Playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (localPlaylists.isEmpty()) {
                        Text("No local video playlists yet. Create one below.")
                    } else {
                        localPlaylists.forEach { pl ->
                            OutlinedButton(
                                onClick = {
                                    viewModel.addVideoToPlaylist(pl.id, targetVideo)
                                    videoToAddToPlaylist = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(pl.name)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCreatePlaylistDialog = true
                    },
                ) { Text("New Playlist") }
            },
            dismissButton = {
                TextButton(onClick = { videoToAddToPlaylist = null }) { Text("Cancel") }
            },
        )
    }

    if (showCreatePlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text("New Video Playlist") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newPlaylistName.isNotBlank()) {
                            viewModel.createLocalVideoPlaylist(newPlaylistName, videoToAddToPlaylist)
                            newPlaylistName = ""
                            videoToAddToPlaylist = null
                            showCreatePlaylistDialog = false
                        }
                    },
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) { Text("Cancel") }
            },
        )
    }

    // ===== Duplicate Videos Dialog =====
    if (showDuplicatesDialog) {
        AlertDialog(
            onDismissRequest = { showDuplicatesDialog = false },
            title = { Text("Likely Duplicate Videos (${duplicates.size})") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    duplicates.forEach { group ->
                        val first = group.videos.first()
                        Text(
                            text = "${first.title} • ${formatFileSize(first.sizeBytes)} (${group.videos.size} copies)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        group.videos.forEach { v ->
                            Text(
                                text = "• ${v.folderPath}/${v.displayName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDuplicatesDialog = false }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun VideoFolderGlassCard(
    folder: LocalVideoFolder,
    onClick: () -> Unit,
    onHide: () -> Unit,
) {
    val tokens = rememberGlassThemeTokens()
    CrystalGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(tokens.mintAccent.copy(alpha = 0.20f)),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = tokens.mintAccent,
                    modifier = Modifier.size(24.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    color = tokens.textPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${folder.videoCount} videos • ${formatFileSize(folder.totalSizeBytes)}",
                    color = tokens.textSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                )
            }
            IconButton(onClick = onHide, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Rounded.VisibilityOff,
                    contentDescription = "Hide folder",
                    tint = tokens.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun VideoEmptyGlassCard(
    title: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    val tokens = rememberGlassThemeTokens()
    CrystalGlassSurface(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.VideoLibrary,
                contentDescription = null,
                tint = tokens.cyanAccent,
                modifier = Modifier.size(36.dp),
            )
            Text(
                text = title,
                color = tokens.textPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = message,
                color = tokens.textSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
            Button(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
) {
    val tokens = rememberGlassThemeTokens()
    CrystalGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f)),
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = tokens.textPrimary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = tokens.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(86.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f),
        )
    }
}
