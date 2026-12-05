/**
 * Matrix Wave — Video & IPTV Module (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.screens.video

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.beatwave.music.constants.VideoDefaultSortKey
import com.beatwave.music.ui.component.MatrixGlassCard
import com.beatwave.music.ui.theme.LocalMatrixPalette
import com.beatwave.music.utils.rememberPreference
import com.beatwave.music.video.PlayableVideoEntry
import com.beatwave.music.video.data.IptvChannelEntity
import com.beatwave.music.video.data.IptvPlaylistEntity
import com.beatwave.music.video.data.LocalVideoPlaylistEntity
import com.beatwave.music.video.data.VideoMediaTypes
import com.beatwave.music.video.data.VideoPlaybackHistoryEntity
import com.beatwave.music.video.health.ChannelSortMode
import com.beatwave.music.video.local.LocalVideoFolder
import com.beatwave.music.video.local.LocalVideoItem
import com.beatwave.music.video.local.LocalVideoSortMode
import com.beatwave.music.video.local.LocalVideoThumbnailLoader
import java.util.Locale

private enum class VideoHubCategory(val label: String) {
    ALL_VIDEOS("All Videos"),
    IPTV_CHANNELS("IPTV Channels"),
    FOLDERS("Folders"),
    RECENTLY_ADDED("Recently Added"),
    RECENTLY_PLAYED("Recently Played"),
    FAVORITES("Favorites"),
    PLAYLISTS("Playlists"),
}

@Composable
fun VideoHomeScreen(
    navController: NavController,
    viewModel: VideoHubViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val palette = LocalMatrixPalette.current

    val localVideos by viewModel.sortedFilteredLocalVideos.collectAsState()
    val allLocalVideos by viewModel.localVideos.collectAsState()
    val folders by viewModel.localFolders.collectAsState()
    val duplicates by viewModel.duplicateGroups.collectAsState()
    val isScanningLocal by viewModel.isScanningLocal.collectAsState()
    val localSortMode by viewModel.localSortMode.collectAsState()
    val localFavorites by viewModel.localFavoriteUris.collectAsState()
    val localPlaylists by viewModel.localVideoPlaylists.collectAsState()

    val iptvPlaylists by viewModel.playlists.collectAsState()
    val iptvChannels by viewModel.filteredSortedChannels.collectAsState()
    val allIptvChannels by viewModel.allChannels.collectAsState()
    val channelGroups by viewModel.channelGroups.collectAsState()
    val selectedGroup by viewModel.selectedGroup.collectAsState()
    val selectedPlaylistId by viewModel.selectedPlaylistId.collectAsState()
    val availabilityFilter by viewModel.availabilityFilter.collectAsState()
    val channelSortMode by viewModel.channelSortMode.collectAsState()
    val isProbingHealth by viewModel.isProbingHealth.collectAsState()

    val playbackHistory by viewModel.playbackHistory.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()

    val defaultSortName by rememberPreference(VideoDefaultSortKey, defaultValue = LocalVideoSortMode.DATE.name)
    LaunchedEffect(defaultSortName) {
        viewModel.setLocalSortMode(LocalVideoSortMode.fromNameOrDefault(defaultSortName))
    }

    var selectedCategoryName by rememberSaveable { mutableStateOf(VideoHubCategory.ALL_VIDEOS.name) }
    val selectedCategory = remember(selectedCategoryName) {
        VideoHubCategory.entries.firstOrNull { it.name == selectedCategoryName } ?: VideoHubCategory.ALL_VIDEOS
    }

    var showSearchBar by rememberSaveable { mutableStateOf(false) }
    var activeFolderPath by rememberSaveable { mutableStateOf<String?>(null) }
    var inspectedChannel by remember { mutableStateOf<IptvChannelEntity?>(null) }
    var showDuplicatesDialog by remember { mutableStateOf(false) }
    var videoToAddToPlaylist by remember { mutableStateOf<LocalVideoItem?>(null) }
    var showCreateLocalPlaylistDialog by remember { mutableStateOf(false) }
    var newLocalPlaylistName by remember { mutableStateOf("") }
    var showSortDropdown by remember { mutableStateOf(false) }
    var showChannelSortDropdown by remember { mutableStateOf(false) }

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

    LaunchedEffect(hasVideoPermission) {
        if (hasVideoPermission && allLocalVideos.isEmpty()) {
            viewModel.scanLocalVideos()
        }
    }

    val historyByKey = remember(playbackHistory) { playbackHistory.associateBy { it.mediaKey } }
    val playlistNameById = remember(iptvPlaylists) { iptvPlaylists.associate { it.id to it.name } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        palette.surfaceDeep,
                        palette.surfaceDeep.copy(alpha = 0.96f),
                        Color(0xFF05070D),
                    ),
                ),
            ),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Liquid Glass Main Header
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Video",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${allLocalVideos.size} local • ${allIptvChannels.size} IPTV channels",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = {
                                showSearchBar = !showSearchBar
                                if (!showSearchBar) viewModel.setSearchQuery("")
                            },
                        ) {
                            Icon(
                                imageVector = if (showSearchBar) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = "Search",
                            )
                        }
                        IconButton(onClick = { navController.navigate("video/playlists") }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                contentDescription = "IPTV Playlists",
                            )
                        }
                        IconButton(onClick = { navController.navigate("video/add_playlist") }) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add IPTV Playlist",
                            )
                        }
                        IconButton(onClick = { navController.navigate("video/settings") }) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Video Settings",
                            )
                        }
                    }
                }
            }

            // 2. Search Bar (collapsible)
            item(key = "search") {
                AnimatedVisibility(visible = showSearchBar) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.setSearchQuery(it) },
                        placeholder = { Text("Search local videos, folders, or IPTV channels...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // 3. Status Banner
            statusBanner?.let { banner ->
                item(key = "status_banner") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.primaryAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = banner,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { viewModel.clearStatusBanner() },
                                modifier = Modifier.size(24.dp),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // 4. Quick Source Actions (Open File / Import IPTV / Manage)
            item(key = "quick_actions") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        QuickGlassActionPill(
                            icon = Icons.Rounded.FolderOpen,
                            label = "Open File",
                            onClick = { openSafVideoLauncher.launch(arrayOf("video/*")) },
                        )
                    }
                    item {
                        QuickGlassActionPill(
                            icon = Icons.Rounded.LiveTv,
                            label = "Add IPTV / Git",
                            onClick = { navController.navigate("video/add_playlist") },
                        )
                    }
                    item {
                        QuickGlassActionPill(
                            icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                            label = "Playlists (${iptvPlaylists.size})",
                            onClick = { navController.navigate("video/playlists") },
                        )
                    }
                    item {
                        QuickGlassActionPill(
                            icon = Icons.Rounded.Refresh,
                            label = if (isScanningLocal) "Scanning..." else "Rescan",
                            onClick = {
                                if (hasVideoPermission) viewModel.scanLocalVideos()
                                else permissionLauncher.launch(videoPermission)
                            },
                        )
                    }
                }
            }

            // 5. Continue Watching / Recently Played Hero Strip
            if (playbackHistory.isNotEmpty() && selectedCategory != VideoHubCategory.RECENTLY_PLAYED) {
                item(key = "continue_watching") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Continue Watching",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(playbackHistory.take(8), key = { it.mediaKey }) { item ->
                                ContinueWatchingCard(
                                    item = item,
                                    onClick = {
                                        viewModel.sessionHolder.openSingleEntry(
                                            PlayableVideoEntry(
                                                mediaKey = item.mediaKey,
                                                title = item.title,
                                                uri = item.uri,
                                                subtitle = item.subtitle,
                                                logoUrl = item.logoOrThumbUrl,
                                                isLiveIptv = item.isLive,
                                                channelId = item.channelId,
                                                durationMs = item.durationMs,
                                                resumePositionMs = item.positionMs,
                                            ),
                                        )
                                        navController.navigate("video_player")
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // 6. Category Navigation Chips
            item(key = "categories") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VideoHubCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                selectedCategoryName = cat.name
                                activeFolderPath = null
                            },
                            label = {
                                val badge = when (cat) {
                                    VideoHubCategory.ALL_VIDEOS -> if (allLocalVideos.isNotEmpty()) " (${allLocalVideos.size})" else ""
                                    VideoHubCategory.IPTV_CHANNELS -> if (allIptvChannels.isNotEmpty()) " (${allIptvChannels.size})" else ""
                                    VideoHubCategory.FOLDERS -> if (folders.isNotEmpty()) " (${folders.size})" else ""
                                    else -> ""
                                }
                                Text("${cat.label}$badge")
                            },
                        )
                    }
                }
            }

            // 7. Runtime Video Permission Card (for local video tabs when permission not granted)
            if (!hasVideoPermission && selectedCategory in setOf(
                    VideoHubCategory.ALL_VIDEOS,
                    VideoHubCategory.FOLDERS,
                    VideoHubCategory.RECENTLY_ADDED,
                )
            ) {
                item(key = "permission_card") {
                    MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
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
                                    tint = palette.secondaryAccent,
                                )
                                Text(
                                    text = "Access Device Videos",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Text(
                                text = "Grant video media permission to automatically scan all device videos, folders, thumbnails, and duplicates. Or pick a single video using Open File above.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = { permissionLauncher.launch(videoPermission) }) {
                                    Text("Grant Video Access")
                                }
                                OutlinedButton(onClick = { openSafVideoLauncher.launch(arrayOf("video/*")) }) {
                                    Text("Open Single File")
                                }
                            }
                        }
                    }
                }
            }

            // 8. Category-Specific Content
            when (selectedCategory) {
                VideoHubCategory.ALL_VIDEOS,
                VideoHubCategory.RECENTLY_ADDED,
                -> {
                    val displayList = if (selectedCategory == VideoHubCategory.RECENTLY_ADDED) {
                        localVideos.sortedByDescending { it.dateAddedSec }
                    } else {
                        localVideos
                    }

                    item(key = "local_toolbar") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (selectedCategory == VideoHubCategory.RECENTLY_ADDED) {
                                    "Recently Added (${displayList.size})"
                                } else {
                                    "Local Videos (${displayList.size})"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (duplicates.isNotEmpty()) {
                                    TextButton(onClick = { showDuplicatesDialog = true }) {
                                        Icon(
                                            Icons.Rounded.WarningAmber,
                                            contentDescription = null,
                                            tint = Color(0xFFFBBF24),
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("${duplicates.size} Dupes", color = Color(0xFFFBBF24))
                                    }
                                }
                                if (selectedCategory == VideoHubCategory.ALL_VIDEOS) {
                                    Box {
                                        TextButton(onClick = { showSortDropdown = true }) {
                                            Icon(Icons.Rounded.Sort, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(localSortMode.label)
                                        }
                                        DropdownMenu(
                                            expanded = showSortDropdown,
                                            onDismissRequest = { showSortDropdown = false },
                                        ) {
                                            LocalVideoSortMode.entries.forEach { mode ->
                                                DropdownMenuItem(
                                                    text = { Text(mode.label) },
                                                    onClick = {
                                                        viewModel.setLocalSortMode(mode)
                                                        showSortDropdown = false
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (isScanningLocal && displayList.isEmpty()) {
                        item(key = "scanning_spinner") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    } else if (displayList.isEmpty() && hasVideoPermission) {
                        item(key = "empty_videos") {
                            EmptyStateGlassCard(
                                title = "No Local Videos Found",
                                message = "Tap Rescan or open a video directly from storage, or switch to IPTV Channels to stream live playlists.",
                                actionLabel = "Open Video File",
                                onAction = { openSafVideoLauncher.launch(arrayOf("video/*")) },
                            )
                        }
                    } else {
                        itemsIndexed(displayList, key = { _, v -> v.uri }) { idx, video ->
                            val hist = historyByKey[video.uri]
                            LocalVideoCard(
                                video = video,
                                isFavorite = video.uri in localFavorites,
                                resumePositionMs = hist?.positionMs ?: 0L,
                                onPlay = {
                                    viewModel.openLocalVideoQueue(displayList, idx)
                                    navController.navigate("video_player")
                                },
                                onToggleFavorite = { viewModel.toggleLocalVideoFavorite(video) },
                                onAddToPlaylist = { videoToAddToPlaylist = video },
                                onHideFolder = { viewModel.excludeFolder(video.folderPath) },
                            )
                        }
                    }
                }

                VideoHubCategory.FOLDERS -> {
                    val folderPath = activeFolderPath
                    if (folderPath == null) {
                        item(key = "folders_header") {
                            Text(
                                text = "Video Folders (${folders.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        if (folders.isEmpty()) {
                            item(key = "empty_folders") {
                                EmptyStateGlassCard(
                                    title = "No Video Folders",
                                    message = "Grant video permission or rescan to browse folders.",
                                    actionLabel = "Rescan",
                                    onAction = {
                                        if (hasVideoPermission) viewModel.scanLocalVideos()
                                        else permissionLauncher.launch(videoPermission)
                                    },
                                )
                            }
                        } else {
                            items(folders, key = { it.path }) { folder ->
                                LocalVideoFolderCard(
                                    folder = folder,
                                    onOpen = { activeFolderPath = folder.path },
                                    onHide = { viewModel.excludeFolder(folder.path) },
                                )
                            }
                        }
                    } else {
                        val folderVideos = localVideos.filter { it.folderPath == folderPath }
                        item(key = "folder_back") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                IconButton(onClick = { activeFolderPath = null }) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to folders")
                                }
                                Column {
                                    Text(
                                        text = folderPath.substringAfterLast('/'),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "$folderPath • ${folderVideos.size} videos",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        itemsIndexed(folderVideos, key = { _, v -> v.uri }) { idx, video ->
                            LocalVideoCard(
                                video = video,
                                isFavorite = video.uri in localFavorites,
                                resumePositionMs = historyByKey[video.uri]?.positionMs ?: 0L,
                                onPlay = {
                                    viewModel.openLocalVideoQueue(folderVideos, idx)
                                    navController.navigate("video_player")
                                },
                                onToggleFavorite = { viewModel.toggleLocalVideoFavorite(video) },
                                onAddToPlaylist = { videoToAddToPlaylist = video },
                                onHideFolder = {
                                    viewModel.excludeFolder(video.folderPath)
                                    activeFolderPath = null
                                },
                            )
                        }
                    }
                }

                VideoHubCategory.RECENTLY_PLAYED -> {
                    item(key = "recent_header") {
                        Text(
                            text = "Recently Played (${playbackHistory.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (playbackHistory.isEmpty()) {
                        item(key = "empty_recent") {
                            EmptyStateGlassCard(
                                title = "No Recent Playback Yet",
                                message = "Videos and IPTV channels you watch will appear here with automatic resume progress.",
                                actionLabel = "Browse Local Videos",
                                onAction = { selectedCategoryName = VideoHubCategory.ALL_VIDEOS.name },
                            )
                        }
                    } else {
                        items(playbackHistory, key = { it.mediaKey }) { entry ->
                            HistoryRowCard(
                                item = entry,
                                onPlay = {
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
                                },
                            )
                        }
                    }
                }

                VideoHubCategory.FAVORITES -> {
                    val favVideos = allLocalVideos.filter { it.uri in localFavorites }
                    val favChannels = allIptvChannels.filter { it.isFavorite }

                    if (favVideos.isEmpty() && favChannels.isEmpty()) {
                        item(key = "empty_favs") {
                            EmptyStateGlassCard(
                                title = "No Favorite Videos or Channels",
                                message = "Tap the heart icon on any local video or IPTV channel to keep it pinned here.",
                                actionLabel = "Explore IPTV",
                                onAction = { selectedCategoryName = VideoHubCategory.IPTV_CHANNELS.name },
                            )
                        }
                    } else {
                        if (favChannels.isNotEmpty()) {
                            item(key = "fav_ch_hdr") {
                                Text(
                                    text = "Favorite IPTV Channels (${favChannels.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            itemsIndexed(favChannels, key = { _, c -> "fav_${c.id}" }) { idx, ch ->
                                IptvChannelRowCard(
                                    channel = ch,
                                    onPlay = {
                                        viewModel.openIptvChannelQueue(favChannels, idx)
                                        navController.navigate("video_player")
                                    },
                                    onToggleFavorite = { viewModel.toggleChannelFavorite(ch) },
                                    onInspect = { inspectedChannel = ch },
                                )
                            }
                        }
                        if (favVideos.isNotEmpty()) {
                            item(key = "fav_vid_hdr") {
                                Text(
                                    text = "Favorite Local Videos (${favVideos.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            itemsIndexed(favVideos, key = { _, v -> "fav_${v.uri}" }) { idx, video ->
                                LocalVideoCard(
                                    video = video,
                                    isFavorite = true,
                                    resumePositionMs = historyByKey[video.uri]?.positionMs ?: 0L,
                                    onPlay = {
                                        viewModel.openLocalVideoQueue(favVideos, idx)
                                        navController.navigate("video_player")
                                    },
                                    onToggleFavorite = { viewModel.toggleLocalVideoFavorite(video) },
                                    onAddToPlaylist = { videoToAddToPlaylist = video },
                                    onHideFolder = { viewModel.excludeFolder(video.folderPath) },
                                )
                            }
                        }
                    }
                }

                VideoHubCategory.IPTV_CHANNELS -> {
                    // Playlist Filter + Group Filter + Sort + Health Check Controls
                    item(key = "iptv_controls") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "IPTV Channels (${iptvChannels.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(
                                        onClick = { viewModel.probeVisibleChannelsBatch() },
                                        enabled = iptvChannels.isNotEmpty(),
                                    ) {
                                        if (isProbingHealth) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(14.dp),
                                                strokeWidth = 2.dp,
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text("Stop Check")
                                        } else {
                                            Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Check Health")
                                        }
                                    }
                                    Box {
                                        TextButton(onClick = { showChannelSortDropdown = true }) {
                                            Icon(Icons.Rounded.Sort, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(channelSortMode.label)
                                        }
                                        DropdownMenu(
                                            expanded = showChannelSortDropdown,
                                            onDismissRequest = { showChannelSortDropdown = false },
                                        ) {
                                            ChannelSortMode.entries.forEach { mode ->
                                                DropdownMenuItem(
                                                    text = { Text(mode.label) },
                                                    onClick = {
                                                        viewModel.setChannelSortMode(mode)
                                                        showChannelSortDropdown = false
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Availability chips
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = availabilityFilter == "ALL",
                                        onClick = { viewModel.setAvailabilityFilter("ALL") },
                                        label = { Text("All") },
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = availabilityFilter == "ONLINE",
                                        onClick = { viewModel.setAvailabilityFilter("ONLINE") },
                                        label = { Text("Online Verified") },
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = availabilityFilter == "FAVORITES",
                                        onClick = { viewModel.setAvailabilityFilter("FAVORITES") },
                                        label = { Text("Favorites") },
                                    )
                                }
                                // Playlist filter chips
                                if (iptvPlaylists.size > 1) {
                                    items(iptvPlaylists, key = { "plf_${it.id}" }) { pl ->
                                        FilterChip(
                                            selected = selectedPlaylistId == pl.id,
                                            onClick = {
                                                viewModel.setSelectedPlaylistId(
                                                    if (selectedPlaylistId == pl.id) null else pl.id,
                                                )
                                            },
                                            label = { Text(pl.name, maxLines = 1) },
                                        )
                                    }
                                }
                            }

                            // Category / Group filter chips
                            if (channelGroups.size > 1) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item {
                                        FilterChip(
                                            selected = selectedGroup == null,
                                            onClick = { viewModel.setSelectedGroup(null) },
                                            label = { Text("All Groups") },
                                        )
                                    }
                                    items(channelGroups.take(40)) { grp ->
                                        FilterChip(
                                            selected = selectedGroup.equals(grp, ignoreCase = true),
                                            onClick = {
                                                viewModel.setSelectedGroup(
                                                    if (selectedGroup.equals(grp, ignoreCase = true)) null else grp,
                                                )
                                            },
                                            label = { Text(grp, maxLines = 1) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (iptvChannels.isEmpty()) {
                        item(key = "empty_iptv") {
                            EmptyStateGlassCard(
                                title = if (allIptvChannels.isEmpty()) "No IPTV Playlists Imported Yet" else "No Matching Channels",
                                message = if (allIptvChannels.isEmpty()) {
                                    "Import an M3U, M3U8, GitHub/GitLab raw playlist, or local playlist file. Playlists are saved permanently and can auto-sync."
                                } else {
                                    "Try clearing search or group/online filters."
                                },
                                actionLabel = if (allIptvChannels.isEmpty()) "Add IPTV Playlist" else "Clear Filters",
                                onAction = {
                                    if (allIptvChannels.isEmpty()) {
                                        navController.navigate("video/add_playlist")
                                    } else {
                                        viewModel.setSearchQuery("")
                                        viewModel.setSelectedGroup(null)
                                        viewModel.setSelectedPlaylistId(null)
                                        viewModel.setAvailabilityFilter("ALL")
                                    }
                                },
                            )
                        }
                    } else {
                        itemsIndexed(iptvChannels, key = { _, ch -> ch.id }) { idx, ch ->
                            IptvChannelRowCard(
                                channel = ch,
                                onPlay = {
                                    viewModel.openIptvChannelQueue(iptvChannels, idx)
                                    navController.navigate("video_player")
                                },
                                onToggleFavorite = { viewModel.toggleChannelFavorite(ch) },
                                onInspect = { inspectedChannel = ch },
                            )
                        }
                    }
                }

                VideoHubCategory.PLAYLISTS -> {
                    item(key = "iptv_pl_hdr") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "IPTV Playlists (${iptvPlaylists.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            TextButton(onClick = { navController.navigate("video/playlists") }) {
                                Text("Manage All")
                            }
                        }
                    }
                    if (iptvPlaylists.isEmpty()) {
                        item(key = "empty_iptv_pl") {
                            EmptyStateGlassCard(
                                title = "No Saved IPTV Playlists",
                                message = "Add M3U/M3U8 URLs, GitHub playlist repos, or local files to build your permanent IPTV hub.",
                                actionLabel = "Import Playlist",
                                onAction = { navController.navigate("video/add_playlist") },
                            )
                        }
                    } else {
                        items(iptvPlaylists, key = { "iptv_pl_${it.id}" }) { pl ->
                            IptvPlaylistSummaryCard(
                                playlist = pl,
                                onOpenChannels = {
                                    viewModel.setSelectedPlaylistId(pl.id)
                                    selectedCategoryName = VideoHubCategory.IPTV_CHANNELS.name
                                },
                                onSync = { viewModel.syncPlaylist(pl.id) },
                            )
                        }
                    }

                    item(key = "local_pl_hdr") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Custom Local Video Playlists (${localPlaylists.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            TextButton(onClick = { showCreateLocalPlaylistDialog = true }) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("New")
                            }
                        }
                    }

                    if (localPlaylists.isEmpty()) {
                        item(key = "empty_local_pl") {
                            Text(
                                text = "Create custom local video playlists and add videos from any card's overflow menu.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        items(localPlaylists, key = { "lpl_${it.id}" }) { lpl ->
                            LocalVideoPlaylistCard(
                                playlist = lpl,
                                viewModel = viewModel,
                                allLocalVideos = allLocalVideos,
                                onPlayQueue = { vids ->
                                    if (vids.isNotEmpty()) {
                                        viewModel.openLocalVideoQueue(vids, 0)
                                        navController.navigate("video_player")
                                    }
                                },
                                onDelete = { viewModel.deleteLocalVideoPlaylist(lpl.id) },
                            )
                        }
                    }
                }
            }
        }
    }

    // Channel Details Sheet
    inspectedChannel?.let { ch ->
        val freshChannel = allIptvChannels.firstOrNull { it.id == ch.id } ?: ch
        IptvChannelDetailsSheet(
            channel = freshChannel,
            playlistName = playlistNameById[freshChannel.playlistId] ?: "IPTV Playlist",
            onPlay = {
                val list = iptvChannels.ifEmpty { listOf(freshChannel) }
                val startIdx = list.indexOfFirst { it.id == freshChannel.id }.coerceAtLeast(0)
                viewModel.openIptvChannelQueue(list, startIdx)
                navController.navigate("video_player")
            },
            onToggleFavorite = { viewModel.toggleChannelFavorite(freshChannel) },
            onProbeHealth = { viewModel.probeSingleChannel(freshChannel) },
            onDeleteChannel = {
                viewModel.deleteChannel(freshChannel)
                inspectedChannel = null
            },
            onDismiss = { inspectedChannel = null },
        )
    }

    // Duplicate Videos Dialog
    if (showDuplicatesDialog) {
        AlertDialog(
            onDismissRequest = { showDuplicatesDialog = false },
            title = { Text("Potential Duplicate Videos (${duplicates.size} groups)") },
            text = {
                LazyColumn(
                    modifier = Modifier.height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(duplicates) { group ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${group.videos.first().title} (${formatFileSize(group.videos.first().sizeBytes)})",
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
                }
            },
            confirmButton = {
                TextButton(onClick = { showDuplicatesDialog = false }) { Text("Close") }
            },
        )
    }

    // Add Video to Custom Local Playlist Dialog
    videoToAddToPlaylist?.let { video ->
        AlertDialog(
            onDismissRequest = { videoToAddToPlaylist = null },
            title = { Text("Add to Video Playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (localPlaylists.isEmpty()) {
                        Text("No playlists yet. Create one below.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        localPlaylists.forEach { pl ->
                            TextButton(
                                onClick = {
                                    viewModel.addVideoToPlaylist(pl.id, video)
                                    videoToAddToPlaylist = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(pl.name, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            val pending = video
                            videoToAddToPlaylist = null
                            newLocalPlaylistName = ""
                            showCreateLocalPlaylistDialog = true
                            // Save pending via quick create
                            if (localPlaylists.isEmpty()) {
                                viewModel.createLocalVideoPlaylist("Favorites Collection", pending)
                                showCreateLocalPlaylistDialog = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Create New Playlist")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { videoToAddToPlaylist = null }) { Text("Cancel") }
            },
        )
    }

    // Create Custom Local Video Playlist Dialog
    if (showCreateLocalPlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreateLocalPlaylistDialog = false },
            title = { Text("New Local Video Playlist") },
            text = {
                OutlinedTextField(
                    value = newLocalPlaylistName,
                    onValueChange = { newLocalPlaylistName = it },
                    label = { Text("Playlist Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newLocalPlaylistName.isNotBlank()) {
                            viewModel.createLocalVideoPlaylist(newLocalPlaylistName.trim())
                            newLocalPlaylistName = ""
                            showCreateLocalPlaylistDialog = false
                        }
                    },
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateLocalPlaylistDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun QuickGlassActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val palette = LocalMatrixPalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = palette.surfaceCard.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp), tint = palette.secondaryAccent)
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    item: VideoPlaybackHistoryEntity,
    onClick: () -> Unit,
) {
    val palette = LocalMatrixPalette.current
    MatrixGlassCard(
        modifier = Modifier
            .width(210.dp)
            .clickable(onClick = onClick),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(106.dp)
                    .background(Color(0xFF0A0F1A)),
                contentAlignment = Alignment.Center,
            ) {
                if (item.mediaType == VideoMediaTypes.LOCAL_VIDEO) {
                    VideoThumbnailImage(uri = item.uri, modifier = Modifier.fillMaxSize())
                } else if (!item.logoOrThumbUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.logoOrThumbUrl,
                        contentDescription = item.title,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Fit,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.LiveTv,
                        contentDescription = null,
                        tint = palette.secondaryAccent,
                        modifier = Modifier.size(34.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", tint = Color.White)
                }

                if (item.isLive) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFDC2626),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                    ) {
                        Text(
                            text = "● LIVE",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                } else if (item.durationMs > 0L) {
                    val progress = (item.positionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(3.dp),
                        color = palette.secondaryAccent,
                        trackColor = Color.White.copy(alpha = 0.22f),
                    )
                }
            }
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (item.isLive) {
                        item.subtitle ?: "Live IPTV"
                    } else {
                        "${formatVideoDuration(item.positionMs)} / ${formatVideoDuration(item.durationMs)}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun LocalVideoCard(
    video: LocalVideoItem,
    isFavorite: Boolean,
    resumePositionMs: Long,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onHideFolder: () -> Unit,
) {
    val palette = LocalMatrixPalette.current
    var showMenu by remember { mutableStateOf(false) }

    MatrixGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(124.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0A0F1A)),
            ) {
                VideoThumbnailImage(uri = video.uri, modifier = Modifier.fillMaxSize())

                // Duration badge
                if (video.durationMs > 0L) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Black.copy(alpha = 0.72f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(5.dp),
                    ) {
                        Text(
                            text = formatVideoDuration(video.durationMs),
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
                // Resolution badge
                if (video.resolutionLabel.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = palette.primaryAccent.copy(alpha = 0.82f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp),
                    ) {
                        Text(
                            text = video.resolutionLabel,
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
                // Resume progress bar
                if (resumePositionMs > 1_000L && video.durationMs > 0L) {
                    val progress = (resumePositionMs.toFloat() / video.durationMs.toFloat()).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(3.dp),
                        color = palette.secondaryAccent,
                        trackColor = Color.White.copy(alpha = 0.25f),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOfNotNull(
                        video.folderName.takeIf { it.isNotBlank() },
                        formatFileSize(video.sizeBytes),
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (isFavorite) Color(0xFFF43F5E) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Box {
                    IconButton(onClick = { showMenu = true }, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More options",
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Play") },
                            leadingIcon = { Icon(Icons.Rounded.PlayArrow, null) },
                            onClick = {
                                showMenu = false
                                onPlay()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Add to Video Playlist") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null) },
                            onClick = {
                                showMenu = false
                                onAddToPlaylist()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Hide Folder (${video.folderName})") },
                            leadingIcon = { Icon(Icons.Rounded.VisibilityOff, null) },
                            onClick = {
                                showMenu = false
                                onHideFolder()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalVideoFolderCard(
    folder: LocalVideoFolder,
    onOpen: () -> Unit,
    onHide: () -> Unit,
) {
    val palette = LocalMatrixPalette.current
    MatrixGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.primaryAccent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Folder, contentDescription = null, tint = palette.secondaryAccent)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${folder.videoCount} videos • ${formatFileSize(folder.totalSizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = folder.path,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onHide) {
                Icon(Icons.Rounded.VisibilityOff, contentDescription = "Hide Folder")
            }
        }
    }
}

@Composable
private fun IptvChannelRowCard(
    channel: IptvChannelEntity,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onInspect: () -> Unit,
) {
    val palette = LocalMatrixPalette.current
    MatrixGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0A0F1A)),
                contentAlignment = Alignment.Center,
            ) {
                if (!channel.logoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = channel.logoUrl,
                        contentDescription = channel.name,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Fit,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.LiveTv,
                        contentDescription = null,
                        tint = palette.secondaryAccent,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = listOfNotNull(
                            channel.groupTitle,
                            channel.resolution,
                        ).joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    ChannelHealthPill(
                        status = channel.healthStatus,
                        connectTimeMs = channel.connectTimeMs,
                    )
                }
            }

            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = if (channel.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Favorite Channel",
                    tint = if (channel.isFavorite) Color(0xFFF43F5E) else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp),
                )
            }
            IconButton(onClick = onInspect, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = "Channel Details",
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
private fun IptvPlaylistSummaryCard(
    playlist: IptvPlaylistEntity,
    onOpenChannels: () -> Unit,
    onSync: () -> Unit,
) {
    MatrixGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenChannels),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${playlist.channelCount} channels • ${playlist.sourceType.replace('_', ' ')}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Sync: ${playlist.lastSyncStatus}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (playlist.lastSyncError != null) Color(0xFFF87171) else Color(0xFF34D399),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onSync) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Sync Playlist")
            }
        }
    }
}

@Composable
private fun LocalVideoPlaylistCard(
    playlist: LocalVideoPlaylistEntity,
    viewModel: VideoHubViewModel,
    allLocalVideos: List<LocalVideoItem>,
    onPlayQueue: (List<LocalVideoItem>) -> Unit,
    onDelete: () -> Unit,
) {
    val itemsFlow = remember(playlist.id) { viewModel.repository.observeLocalPlaylistItems(playlist.id) }
    val items by itemsFlow.collectAsState(initial = emptyList())
    val videosByUri = remember(allLocalVideos) { allLocalVideos.associateBy { it.uri } }

    MatrixGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                val resolved = items.mapNotNull { videosByUri[it.videoUri] }
                onPlayQueue(resolved)
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${items.size} videos",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Playlist", tint = Color(0xFFF87171))
            }
        }
    }
}

@Composable
private fun HistoryRowCard(
    item: VideoPlaybackHistoryEntity,
    onPlay: () -> Unit,
) {
    val palette = LocalMatrixPalette.current
    MatrixGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(84.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0A0F1A)),
                contentAlignment = Alignment.Center,
            ) {
                if (item.mediaType == VideoMediaTypes.LOCAL_VIDEO) {
                    VideoThumbnailImage(uri = item.uri, modifier = Modifier.fillMaxSize())
                } else {
                    Icon(Icons.Rounded.LiveTv, contentDescription = null, tint = palette.secondaryAccent)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (item.isLive) {
                        "Live IPTV • ${item.subtitle ?: "Channel"}"
                    } else {
                        "Resume at ${formatVideoDuration(item.positionMs)} / ${formatVideoDuration(item.durationMs)}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = palette.secondaryAccent)
        }
    }
}

@Composable
private fun EmptyStateGlassCard(
    title: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun VideoThumbnailImage(
    uri: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var bitmap by remember(uri) { mutableStateOf<Bitmap?>(LocalVideoThumbnailLoader.getCached(uri)) }

    LaunchedEffect(uri) {
        if (bitmap == null) {
            bitmap = LocalVideoThumbnailLoader.load(context, uri)
        }
    }

    val currentBmp = bitmap
    if (currentBmp != null) {
        Image(
            bitmap = currentBmp.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        Box(
            modifier = modifier.background(Color(0xFF0F172A)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.VideoLibrary,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.28f),
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

internal fun formatVideoDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}

internal fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$bytes B"
    }
}
