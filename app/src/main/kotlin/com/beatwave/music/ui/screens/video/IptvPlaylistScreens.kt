/**
 * Matrix Wave — Video & IPTV Module (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.screens.video

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.beatwave.music.ui.component.MatrixGlassCard
import com.beatwave.music.ui.component.formatFileSize
import com.beatwave.music.ui.theme.LocalMatrixPalette
import com.beatwave.music.video.data.IptvPlaylistEntity
import com.beatwave.music.video.data.IptvSourceTypes
import com.beatwave.music.video.iptv.IptvPlaylistParser
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IptvPlaylistManagerScreen(
    navController: NavController,
    viewModel: VideoHubViewModel = hiltViewModel(),
) {
    val palette = LocalMatrixPalette.current
    val playlists by viewModel.playlists.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()

    var editingPlaylist by remember { mutableStateOf<IptvPlaylistEntity?>(null) }
    var deletingPlaylist by remember { mutableStateOf<IptvPlaylistEntity?>(null) }
    val dateFormatter = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("IPTV Playlists (${playlists.size})") },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.syncAllPlaylists() },
                        enabled = !isSyncing && playlists.isNotEmpty(),
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Sync, contentDescription = "Sync All")
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { navController.navigate("video/add_playlist") },
                containerColor = palette.primaryAccent,
                contentColor = Color.White,
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add IPTV Playlist")
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            statusBanner?.let { banner ->
                item(key = "mgr_banner") {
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
                            Text(banner, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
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

            if (playlists.isEmpty()) {
                item(key = "empty_mgr") {
                    MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "No IPTV Playlists Saved",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Import an M3U/M3U8 URL, GitHub/GitLab playlist link, or local playlist file. Playlists remain permanently stored across restarts and sync safely without wiping your favorites.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(onClick = { navController.navigate("video/add_playlist") }) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Add Playlist")
                            }
                        }
                    }
                }
            } else {
                items(playlists, key = { it.id }) { pl ->
                    val isRemote = pl.sourceType != IptvSourceTypes.LOCAL_FILE
                    MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pl.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${pl.channelCount} channels (${pl.validCount} valid, ${pl.invalidCount} skipped)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = palette.primaryAccent.copy(alpha = 0.2f),
                                ) {
                                    Text(
                                        text = pl.sourceType.replace('_', ' '),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.secondaryAccent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }

                            Text(
                                text = pl.sourceUrl,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Last sync: ${dateFormatter.format(Date(pl.lastSyncedAt))} • ${pl.lastSyncStatus}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (pl.lastSyncError != null) Color(0xFFF87171) else Color(0xFF34D399),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            pl.lastSyncError?.let { err ->
                                Text(
                                    text = "Last error (channels kept safe): $err",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFCA5A5),
                                )
                            }

                            if (isRemote) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Auto-Sync in Background", style = MaterialTheme.typography.bodySmall)
                                    Switch(
                                        checked = pl.autoSyncEnabled,
                                        onCheckedChange = { viewModel.setPlaylistAutoSync(pl.id, it) },
                                    )
                                }
                            }

                            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (isRemote) {
                                    OutlinedButton(
                                        onClick = { viewModel.syncPlaylist(pl.id) },
                                        enabled = !isSyncing,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Sync")
                                    }
                                }
                                OutlinedButton(
                                    onClick = { editingPlaylist = pl },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Edit")
                                }
                                OutlinedButton(
                                    onClick = { deletingPlaylist = pl },
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete",
                                        tint = Color(0xFFF87171),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    // Edit Playlist Dialog
    editingPlaylist?.let { pl ->
        var editName by remember(pl.id) { mutableStateOf(pl.name) }
        var editUrl by remember(pl.id) { mutableStateOf(pl.sourceUrl) }
        AlertDialog(
            onDismissRequest = { editingPlaylist = null },
            title = { Text("Edit IPTV Playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Playlist Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (pl.sourceType != IptvSourceTypes.LOCAL_FILE) {
                        OutlinedTextField(
                            value = editUrl,
                            onValueChange = { editUrl = it },
                            label = { Text("Source URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (editName.isNotBlank()) {
                            viewModel.renameAndEditPlaylist(pl.id, editName, editUrl)
                            editingPlaylist = null
                        }
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingPlaylist = null }) { Text("Cancel") }
            },
        )
    }

    // Delete Confirmation Dialog
    deletingPlaylist?.let { pl ->
        AlertDialog(
            onDismissRequest = { deletingPlaylist = null },
            title = { Text("Delete Playlist?") },
            text = { Text("Permanently remove \"${pl.name}\" and all ${pl.channelCount} of its channels?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deletePlaylist(pl.id)
                        deletingPlaylist = null
                    },
                ) { Text("Delete", color = Color(0xFFF87171)) }
            },
            dismissButton = {
                TextButton(onClick = { deletingPlaylist = null }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddIptvPlaylistScreen(
    navController: NavController,
    viewModel: VideoHubViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val importState by viewModel.importState.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var urlInput by remember { mutableStateOf("") }
    var gitUrlInput by remember { mutableStateOf("") }
    var customPlaylistName by remember { mutableStateOf("") }
    var autoSyncEnabled by remember { mutableStateOf(true) }

    LaunchedEffect(importState.preview) {
        val suggested = importState.preview?.suggestedName
        if (!suggested.isNullOrBlank() && customPlaylistName.isBlank()) {
            customPlaylistName = suggested
        }
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.clearImportPreview() }
    }

    val pickLocalPlaylistLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            customPlaylistName = ""
            viewModel.previewLocalPlaylistFile(context, uri)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add IPTV Playlist") },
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
                .padding(innerPadding),
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = {
                        selectedTab = 0
                        viewModel.clearImportPreview()
                    },
                    text = { Text("M3U / M3U8 URL") },
                    icon = { Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = {
                        selectedTab = 1
                        viewModel.clearImportPreview()
                    },
                    text = { Text("Git Repo / Raw") },
                    icon = { Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = {
                        selectedTab = 2
                        viewModel.clearImportPreview()
                    },
                    text = { Text("Local File") },
                    icon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when (selectedTab) {
                    0 -> {
                        MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Direct M3U / M3U8 / PLS / HLS URL",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Supports IPTV channel playlists (.m3u, .m3u8, .pls) as well as direct HLS (.m3u8) live streams. Matrix Wave automatically detects which format it is.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedTextField(
                                    value = urlInput,
                                    onValueChange = { urlInput = it },
                                    label = { Text("Playlist or Stream URL") },
                                    placeholder = { Text("https://example.com/channels.m3u8") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Button(
                                    onClick = {
                                        customPlaylistName = ""
                                        viewModel.previewRemoteUrl(urlInput, isGitSource = false)
                                    },
                                    enabled = urlInput.isNotBlank() && !importState.isLoading,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Rounded.CloudDownload, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Fetch & Preview")
                                }
                            }
                        }
                    }

                    1 -> {
                        MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "GitHub / GitLab IPTV Playlist Integration",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Paste a GitHub/GitLab blob URL, raw URL, or repository URL (e.g. https://github.com/owner/repo). Blob links auto-convert to raw; repo links discover .m3u/.m3u8 files safely (read-only, no scripts ever run).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedTextField(
                                    value = gitUrlInput,
                                    onValueChange = { gitUrlInput = it },
                                    label = { Text("GitHub / GitLab URL") },
                                    placeholder = { Text("https://github.com/iptv-org/iptv") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Button(
                                        onClick = {
                                            customPlaylistName = ""
                                            viewModel.previewRemoteUrl(gitUrlInput, isGitSource = true)
                                        },
                                        enabled = gitUrlInput.isNotBlank() && !importState.isLoading,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("Load File URL")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            customPlaylistName = ""
                                            viewModel.discoverGitHubRepoPlaylists(gitUrlInput)
                                        },
                                        enabled = gitUrlInput.isNotBlank() && !importState.isLoading,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("Discover Repo")
                                    }
                                }
                            }
                        }

                        if (importState.discoveredGitFiles.isNotEmpty()) {
                            MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "Discovered Playlists (${importState.discoveredGitFiles.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    importState.discoveredGitFiles.forEach { file ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    customPlaylistName = ""
                                                    viewModel.previewRemoteUrl(file.rawUrl, isGitSource = true)
                                                }
                                                .padding(vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = file.fileName,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                )
                                                Text(
                                                    text = formatFileSize(file.sizeBytes),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Text(
                                                text = "Preview",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Import Local .m3u / .m3u8 / .pls File",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Choose an IPTV playlist file from device storage. All valid channels will be saved permanently in Matrix Wave's local database.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Button(
                                    onClick = { pickLocalPlaylistLauncher.launch(arrayOf("*/*")) },
                                    enabled = !importState.isLoading,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Choose Playlist File")
                                }
                            }
                        }
                    }
                }

                // Loading Spinner
                if (importState.isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator()
                            Text("Validating & parsing playlist...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                // Error Card
                importState.error?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0x33F87171),
                        border = BorderStroke(1.dp, Color(0x80F87171)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = Color(0xFFFCA5A5))
                            Text(err, style = MaterialTheme.typography.bodySmall, color = Color(0xFFFCA5A5))
                        }
                    }
                }

                // Validated Preview Card + Permanent Save Action
                importState.preview?.let { preview ->
                    val report = preview.report
                    val kindLabel = when (report.kind) {
                        IptvPlaylistParser.DetectedPlaylistKind.IPTV_M3U -> "IPTV M3U Playlist"
                        IptvPlaylistParser.DetectedPlaylistKind.IPTV_M3U8 -> "IPTV M3U8 Playlist"
                        IptvPlaylistParser.DetectedPlaylistKind.HLS_DIRECT_STREAM -> "Direct HLS Live Stream"
                        IptvPlaylistParser.DetectedPlaylistKind.PLS_LIST -> "PLS Stream Playlist"
                        IptvPlaylistParser.DetectedPlaylistKind.UNKNOWN -> "Stream List"
                    }

                    MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF34D399))
                                Column {
                                    Text(
                                        text = "Preview Ready • $kindLabel",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "${report.channels.size} valid channels • ${report.invalidEntryCount} invalid skipped",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = customPlaylistName,
                                onValueChange = { customPlaylistName = it },
                                label = { Text("Playlist Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            if (importState.sourceType != IptvSourceTypes.LOCAL_FILE) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Enable Auto-Sync", style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            text = "Keep channels refreshed automatically while preserving favorites",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Switch(checked = autoSyncEnabled, onCheckedChange = { autoSyncEnabled = it })
                                }
                            }

                            if (report.invalidSamples.isNotEmpty()) {
                                Text(
                                    text = "Skipped entries sample: ${report.invalidSamples.take(3).joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFBBF24),
                                )
                            }

                            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                            Text(
                                text = "Channel Preview (first ${minOf(report.channels.size, 15)} of ${report.channels.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )

                            report.channels.take(15).forEach { ch ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "• ${ch.name}",
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = ch.groupTitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    viewModel.confirmSaveImportedPlaylist(
                                        customName = customPlaylistName,
                                        autoSync = autoSyncEnabled,
                                    ) {
                                        navController.navigateUp()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Save Permanently (${report.channels.size} channels)")
                            }
                        }
                    }
                }

                Spacer(Modifier.height(32.dp))
            }
        }
    }
}
