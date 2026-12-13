/**
 * Matrix Wave — Advanced Private Channel & Video Vault (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.screens.video

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.beatwave.music.ui.component.CachedVideoThumbnail
import com.beatwave.music.ui.component.CrystalGlassSurface
import com.beatwave.music.ui.component.DevicePerformanceTier
import com.beatwave.music.ui.component.GlassComponent
import com.beatwave.music.ui.component.GlassNavItem
import com.beatwave.music.ui.component.GlassSearchField
import com.beatwave.music.ui.component.GlassSectionBottomNav
import com.beatwave.music.ui.component.GlassSectionHeader
import com.beatwave.music.ui.component.GlassStatCard
import com.beatwave.music.ui.component.GlassTopBar
import com.beatwave.music.ui.component.LocalAppBackdrop
import com.beatwave.music.ui.component.LocalGlassEffectConfig
import com.beatwave.music.ui.component.backdrop.backdrops.layerBackdrop
import com.beatwave.music.ui.component.backdrop.backdrops.rememberBackdropFreeze
import com.beatwave.music.ui.component.backdrop.backdrops.rememberLayerBackdrop
import com.beatwave.music.ui.component.formatFileSize
import com.beatwave.music.ui.component.formatVideoDuration
import com.beatwave.music.ui.component.isGlassAllowed
import com.beatwave.music.ui.component.rememberDevicePerformanceTier
import com.beatwave.music.ui.component.rememberGlassThemeTokens
import com.beatwave.music.video.data.PrivateVaultItemEntity
import com.beatwave.music.video.data.VaultMediaTypes
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class VaultTab {
    OVERVIEW,
    VIDEOS,
    TV,
    CATEGORIES,
}

private val DEFAULT_VIDEO_VAULT_CATEGORIES = listOf("Personal", "Movies", "Private Clips", "Secret")
private val DEFAULT_TV_VAULT_CATEGORIES = listOf("Private TV", "Sports", "Entertainment", "18+ / Restricted")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PrivateVaultScreen(
    navController: NavController,
    viewModel: VideoHubViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val tokens = rememberGlassThemeTokens()
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    val vaultItems by viewModel.vaultItems.collectAsState()
    val customCategories by viewModel.vaultCategories.collectAsState()
    val hasPin by viewModel.vaultHasPin.collectAsState()
    val pinLength by viewModel.vaultPinLength.collectAsState()
    val autoLock by viewModel.vaultAutoLock.collectAsState()
    val publicLocalVideos by viewModel.publicLocalVideos.collectAsState()
    val visibleChannels by viewModel.visibleChannels.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()
    val pendingDeleteIntent by viewModel.pendingSystemDeleteIntent.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current

    var isUnlocked by rememberSaveable { mutableStateOf(false) }

    // Keep VaultSessionUnlockGuard synchronized and auto-lock on background when enabled
    LaunchedEffect(isUnlocked) {
        if (isUnlocked) {
            com.beatwave.music.video.vault.VaultSessionUnlockGuard.unlock()
        } else {
            com.beatwave.music.video.vault.VaultSessionUnlockGuard.lock()
        }
    }
    DisposableEffect(lifecycleOwner, autoLock) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && autoLock) {
                isUnlocked = false
                com.beatwave.music.video.vault.VaultSessionUnlockGuard.lock()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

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
    var activeTabName by rememberSaveable { mutableStateOf(VaultTab.OVERVIEW.name) }
    val activeTab = remember(activeTabName) {
        VaultTab.entries.firstOrNull { it.name == activeTabName } ?: VaultTab.OVERVIEW
    }
    var selectedVideoCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedTvCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var isGridLayout by rememberSaveable { mutableStateOf(true) }
    var showSearchBar by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    // Sheets & Dialogs
    var showAddActionsSheet by remember { mutableStateOf(false) }
    var showPickVideosSheet by remember { mutableStateOf(false) }
    var showPickChannelsSheet by remember { mutableStateOf(false) }
    var showCreateCategoryDialog by remember { mutableStateOf(false) }
    var newCategoryMediaType by remember { mutableStateOf(VaultMediaTypes.VIDEO) }
    var showSecuritySheet by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var optionsItem by remember { mutableStateOf<PrivateVaultItemEntity?>(null) }
    var moveCategoryItem by remember { mutableStateOf<PrivateVaultItemEntity?>(null) }
    var renameItemTarget by remember { mutableStateOf<PrivateVaultItemEntity?>(null) }
    var onlyFavoritesFilter by rememberSaveable { mutableStateOf(false) }
    var safImportCategory by remember { mutableStateOf("Personal") }

    val safImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importSafVideosToVault(context, uris, safImportCategory)
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) viewModel.exportVaultBackup(context, uri)
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importVaultBackup(context, uri)
    }

    // Ensure local videos are loaded when user wants to pick videos for the vault
    LaunchedEffect(showPickVideosSheet) {
        if (showPickVideosSheet && publicLocalVideos.isEmpty()) {
            viewModel.scanLocalVideos()
        }
    }

    // Merge built-in + custom + item-derived categories separately for Videos vs TV (case-insensitive distinct)
    val videoCategories = remember(customCategories, vaultItems) {
        (DEFAULT_VIDEO_VAULT_CATEGORIES +
            customCategories.filter { it.mediaType == VaultMediaTypes.VIDEO }.map { it.name } +
            vaultItems.filter { it.mediaType == VaultMediaTypes.VIDEO }.map { it.category })
            .distinctBy { it.lowercase() }
    }
    val tvCategories = remember(customCategories, vaultItems) {
        (DEFAULT_TV_VAULT_CATEGORIES +
            customCategories.filter { it.mediaType == VaultMediaTypes.IPTV_CHANNEL }.map { it.name } +
            vaultItems.filter { it.mediaType == VaultMediaTypes.IPTV_CHANNEL }.map { it.category })
            .distinctBy { it.lowercase() }
    }

    val privateVideos = remember(vaultItems, selectedVideoCategory, searchQuery, onlyFavoritesFilter) {
        vaultItems.filter { it.mediaType == VaultMediaTypes.VIDEO }
            .filter { !onlyFavoritesFilter || it.isFavorite }
            .filter { selectedVideoCategory == null || it.category.equals(selectedVideoCategory, ignoreCase = true) }
            .filter {
                val numMatch = searchQuery.trim().removePrefix("#").toIntOrNull()?.let { n -> it.itemNumber == n } == true
                searchQuery.isBlank() ||
                    numMatch ||
                    it.title.contains(searchQuery, ignoreCase = true) ||
                    it.category.contains(searchQuery, ignoreCase = true) ||
                    (it.notes?.contains(searchQuery, ignoreCase = true) == true)
            }
    }
    val privateChannels = remember(vaultItems, selectedTvCategory, searchQuery, onlyFavoritesFilter) {
        vaultItems.filter { it.mediaType == VaultMediaTypes.IPTV_CHANNEL }
            .filter { !onlyFavoritesFilter || it.isFavorite }
            .filter { selectedTvCategory == null || it.category.equals(selectedTvCategory, ignoreCase = true) }
            .filter {
                val numMatch = searchQuery.trim().removePrefix("#").toIntOrNull()?.let { n -> it.itemNumber == n } == true
                searchQuery.isBlank() ||
                    numMatch ||
                    it.title.contains(searchQuery, ignoreCase = true) ||
                    it.category.contains(searchQuery, ignoreCase = true) ||
                    (it.notes?.contains(searchQuery, ignoreCase = true) == true)
            }
    }
    val totalVideoCount = remember(vaultItems) { vaultItems.count { it.mediaType == VaultMediaTypes.VIDEO } }
    val totalTvCount = remember(vaultItems) { vaultItems.count { it.mediaType == VaultMediaTypes.IPTV_CHANNEL } }

    // Real-time Liquid Glass Backdrop setup (exact same architecture as Home, Video, and IPTV)
    val bgTop = tokens.bgTop
    val bgMid = tokens.bgMid
    val bgBottom = tokens.bgBottom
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
            { System.nanoTime() - entryClockNs < 300_000_000L }
        }
    }

    // PIN Gate (shown until user unlocks or completes first-time PIN setup)
    if (!isUnlocked) {
        VaultPinLockGate(
            hasPin = hasPin,
            requiredLength = pinLength,
            onVerifyPin = { pin -> viewModel.verifyVaultPin(pin) },
            onSaveNewPin = { pin ->
                viewModel.setVaultPin(pin)
                isUnlocked = true
            },
            onUnlocked = { isUnlocked = true },
            onBack = { navController.navigateUp() },
        )
        return
    }

    BackHandler(enabled = activeTab != VaultTab.OVERVIEW || selectedVideoCategory != null || selectedTvCategory != null) {
        when {
            selectedVideoCategory != null -> selectedVideoCategory = null
            selectedTvCategory != null -> selectedTvCategory = null
            else -> activeTabName = VaultTab.OVERVIEW.name
        }
    }

    val statusTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topBarClearance = statusTopPadding + 62.dp
    val bottomClearance = navBarBottom + 98.dp

    Box(modifier = Modifier.fillMaxSize()) {
        // Backdrop Source Sibling — live refracted by Top & Bottom Apple Liquid Glass Panels
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(tokens.bgTop, tokens.bgMid, tokens.bgBottom),
                    ),
                )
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
            LazyVerticalGrid(
                state = gridState,
                columns = if (!isGridLayout || activeTab == VaultTab.CATEGORIES) {
                    GridCells.Fixed(1)
                } else {
                    GridCells.Fixed(2)
                },
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = topBarClearance,
                    bottom = bottomClearance,
                ),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Collapsible Glass Search Field
                item(key = "vault_search", span = { GridItemSpan(maxLineSpan) }) {
                    AnimatedVisibility(
                        visible = showSearchBar,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        GlassSearchField(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            placeholder = "Search private videos, channels, categories...",
                        )
                    }
                }

                // Status Banner
                statusBanner?.let { banner ->
                    item(key = "vault_banner", span = { GridItemSpan(maxLineSpan) }) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = tokens.indigoAccent.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, tokens.indigoAccent.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = banner,
                                    color = tokens.textPrimary,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { viewModel.clearStatusBanner() },
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Dismiss",
                                        tint = tokens.textSecondary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                when (activeTab) {
                    VaultTab.OVERVIEW -> {
                        // Shield Status Hero Card
                        item(key = "vault_hero", span = { GridItemSpan(maxLineSpan) }) {
                            CrystalGlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(22.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(tokens.indigoAccent, tokens.cyanAccent),
                                                ),
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Shield,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(26.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Private Media Vault",
                                            color = tokens.textPrimary,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "Hidden from public library & history • PIN protected",
                                            color = tokens.textSecondary,
                                            fontSize = 11.5.sp,
                                        )
                                    }
                                    IconButton(onClick = { showSecuritySheet = true }) {
                                        Icon(
                                            Icons.Rounded.Security,
                                            contentDescription = "Vault Security",
                                            tint = tokens.cyanAccent,
                                        )
                                    }
                                    IconButton(onClick = { isUnlocked = false }) {
                                        Icon(
                                            Icons.Rounded.Lock,
                                            contentDescription = "Lock Vault Now",
                                            tint = tokens.pinkAccent,
                                        )
                                    }
                                }
                            }
                        }

                        // Bento Stats Row
                        item(key = "vault_stats", span = { GridItemSpan(maxLineSpan) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                GlassStatCard(
                                    icon = Icons.Rounded.VideoLibrary,
                                    count = totalVideoCount,
                                    label = "Private Videos",
                                    accentColor = tokens.cyanAccent,
                                    onClick = { activeTabName = VaultTab.VIDEOS.name },
                                    modifier = Modifier.weight(1f),
                                )
                                GlassStatCard(
                                    icon = Icons.Rounded.LiveTv,
                                    count = totalTvCount,
                                    label = "Private TV",
                                    accentColor = tokens.indigoAccent,
                                    onClick = { activeTabName = VaultTab.TV.name },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        // Quick Add Action Pills
                        item(key = "vault_quick_actions", span = { GridItemSpan(maxLineSpan) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                VaultQuickActionPill(
                                    icon = Icons.Rounded.VideoLibrary,
                                    label = "Lock Videos",
                                    accent = tokens.cyanAccent,
                                    onClick = { showPickVideosSheet = true },
                                    modifier = Modifier.weight(1f),
                                )
                                VaultQuickActionPill(
                                    icon = Icons.Rounded.SatelliteAlt,
                                    label = "Lock TV Channels",
                                    accent = tokens.indigoAccent,
                                    onClick = { showPickChannelsSheet = true },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        // Video Categories Strip
                        item(key = "vault_ov_vid_cats_hdr", span = { GridItemSpan(maxLineSpan) }) {
                            GlassSectionHeader(
                                icon = Icons.Rounded.VideoLibrary,
                                title = "Video Categories (${videoCategories.size})",
                                actionLabel = "Manage",
                                onActionClick = { activeTabName = VaultTab.CATEGORIES.name },
                            )
                        }
                        item(key = "vault_ov_vid_cats_row", span = { GridItemSpan(maxLineSpan) }) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(videoCategories, key = { "ov_vc_$it" }) { cat ->
                                    val count = vaultItems.count {
                                        it.mediaType == VaultMediaTypes.VIDEO && it.category.equals(cat, ignoreCase = true)
                                    }
                                    VaultCategoryChipCard(
                                        name = cat,
                                        count = count,
                                        icon = Icons.Rounded.VideoLibrary,
                                        accent = tokens.cyanAccent,
                                        onClick = {
                                            selectedVideoCategory = cat
                                            activeTabName = VaultTab.VIDEOS.name
                                        },
                                    )
                                }
                            }
                        }

                        // TV Categories Strip
                        item(key = "vault_ov_tv_cats_hdr", span = { GridItemSpan(maxLineSpan) }) {
                            GlassSectionHeader(
                                icon = Icons.Rounded.LiveTv,
                                title = "TV Channel Categories (${tvCategories.size})",
                                actionLabel = "Manage",
                                onActionClick = { activeTabName = VaultTab.CATEGORIES.name },
                            )
                        }
                        item(key = "vault_ov_tv_cats_row", span = { GridItemSpan(maxLineSpan) }) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(tvCategories, key = { "ov_tc_$it" }) { cat ->
                                    val count = vaultItems.count {
                                        it.mediaType == VaultMediaTypes.IPTV_CHANNEL && it.category.equals(cat, ignoreCase = true)
                                    }
                                    VaultCategoryChipCard(
                                        name = cat,
                                        count = count,
                                        icon = Icons.Rounded.LiveTv,
                                        accent = tokens.indigoAccent,
                                        onClick = {
                                            selectedTvCategory = cat
                                            activeTabName = VaultTab.TV.name
                                        },
                                    )
                                }
                            }
                        }

                        // Recently Locked Media
                        val recentItems = vaultItems.filter {
                            (!onlyFavoritesFilter || it.isFavorite) &&
                                (searchQuery.isBlank() ||
                                    it.title.contains(searchQuery, ignoreCase = true) ||
                                    it.category.contains(searchQuery, ignoreCase = true) ||
                                    (it.notes?.contains(searchQuery, ignoreCase = true) == true))
                        }
                        item(key = "vault_recent_hdr", span = { GridItemSpan(maxLineSpan) }) {
                            GlassSectionHeader(
                                icon = Icons.Rounded.Lock,
                                title = "Locked Media (${recentItems.size})",
                                actionLabel = if (onlyFavoritesFilter) "Favorites Only" else "All Items",
                                onActionClick = { onlyFavoritesFilter = !onlyFavoritesFilter },
                            )
                        }
                        if (recentItems.isEmpty()) {
                            item(key = "vault_empty", span = { GridItemSpan(maxLineSpan) }) {
                                VaultEmptyCard(
                                    title = "Your Private Vault is Empty",
                                    subtitle = "Hide personal videos or private IPTV channels by category. Locked items vanish from the public library and history.",
                                    onAddVideo = { showPickVideosSheet = true },
                                    onAddTv = { showPickChannelsSheet = true },
                                )
                            }
                        } else {
                            itemsIndexed(recentItems, key = { _, it -> "ov_${it.id}" }) { idx, item ->
                                VaultMediaItemCard(
                                    item = item,
                                    isGrid = isGridLayout,
                                    onPlay = {
                                        viewModel.openVaultPlayback(recentItems, idx)
                                        navController.navigate("video_player")
                                    },
                                    onMore = { optionsItem = item },
                                )
                            }
                        }
                    }

                    VaultTab.VIDEOS -> {
                        // Video Category Filter Chips
                        item(key = "vault_vid_cats", span = { GridItemSpan(maxLineSpan) }) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item(key = "vc_all") {
                                    FilterChip(
                                        selected = selectedVideoCategory == null,
                                        onClick = { selectedVideoCategory = null },
                                        label = { Text("All ($totalVideoCount)") },
                                    )
                                }
                                items(videoCategories, key = { "vc_$it" }) { cat ->
                                    val count = vaultItems.count {
                                        it.mediaType == VaultMediaTypes.VIDEO && it.category.equals(cat, ignoreCase = true)
                                    }
                                    FilterChip(
                                        selected = selectedVideoCategory.equals(cat, ignoreCase = true),
                                        onClick = {
                                            selectedVideoCategory = if (selectedVideoCategory.equals(cat, ignoreCase = true)) null else cat
                                        },
                                        label = { Text("$cat ($count)") },
                                    )
                                }
                            }
                        }
                        if (privateVideos.isEmpty()) {
                            item(key = "vault_vid_empty", span = { GridItemSpan(maxLineSpan) }) {
                                VaultEmptyCard(
                                    title = if (selectedVideoCategory != null) "No Videos in $selectedVideoCategory" else "No Private Videos Yet",
                                    subtitle = "Lock videos from your device or import files directly into this category.",
                                    onAddVideo = { showPickVideosSheet = true },
                                    onAddTv = null,
                                )
                            }
                        } else {
                            itemsIndexed(privateVideos, key = { _, it -> "vid_${it.id}" }) { idx, item ->
                                VaultMediaItemCard(
                                    item = item,
                                    isGrid = isGridLayout,
                                    onPlay = {
                                        viewModel.openVaultPlayback(privateVideos, idx)
                                        navController.navigate("video_player")
                                    },
                                    onMore = { optionsItem = item },
                                )
                            }
                        }
                    }

                    VaultTab.TV -> {
                        // TV Category Filter Chips
                        item(key = "vault_tv_cats", span = { GridItemSpan(maxLineSpan) }) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item(key = "tc_all") {
                                    FilterChip(
                                        selected = selectedTvCategory == null,
                                        onClick = { selectedTvCategory = null },
                                        label = { Text("All ($totalTvCount)") },
                                    )
                                }
                                items(tvCategories, key = { "tc_$it" }) { cat ->
                                    val count = vaultItems.count {
                                        it.mediaType == VaultMediaTypes.IPTV_CHANNEL && it.category.equals(cat, ignoreCase = true)
                                    }
                                    FilterChip(
                                        selected = selectedTvCategory.equals(cat, ignoreCase = true),
                                        onClick = {
                                            selectedTvCategory = if (selectedTvCategory.equals(cat, ignoreCase = true)) null else cat
                                        },
                                        label = { Text("$cat ($count)") },
                                    )
                                }
                            }
                        }
                        if (privateChannels.isEmpty()) {
                            item(key = "vault_tv_empty", span = { GridItemSpan(maxLineSpan) }) {
                                VaultEmptyCard(
                                    title = if (selectedTvCategory != null) "No Channels in $selectedTvCategory" else "No Private TV Channels Yet",
                                    subtitle = "Lock any IPTV channel into your private TV categories to keep it hidden from the public IPTV menu.",
                                    onAddVideo = null,
                                    onAddTv = { showPickChannelsSheet = true },
                                )
                            }
                        } else {
                            itemsIndexed(privateChannels, key = { _, it -> "tv_${it.id}" }) { idx, item ->
                                VaultMediaItemCard(
                                    item = item,
                                    isGrid = isGridLayout,
                                    onPlay = {
                                        viewModel.openVaultPlayback(privateChannels, idx)
                                        navController.navigate("video_player")
                                    },
                                    onMore = { optionsItem = item },
                                )
                            }
                        }
                    }

                    VaultTab.CATEGORIES -> {
                        // Separate Category Manager for Videos & TV
                        item(key = "cat_mgr_vid_hdr", span = { GridItemSpan(maxLineSpan) }) {
                            GlassSectionHeader(
                                icon = Icons.Rounded.VideoLibrary,
                                title = "Private Video Categories",
                                actionLabel = "+ New",
                                onActionClick = {
                                    newCategoryMediaType = VaultMediaTypes.VIDEO
                                    showCreateCategoryDialog = true
                                },
                            )
                        }
                        itemsIndexed(videoCategories, key = { _, name -> "cat_v_$name" }) { _, catName ->
                            val count = vaultItems.count {
                                it.mediaType == VaultMediaTypes.VIDEO && it.category.equals(catName, ignoreCase = true)
                            }
                            val customEntity = customCategories.firstOrNull {
                                it.mediaType == VaultMediaTypes.VIDEO && it.name.equals(catName, ignoreCase = true)
                            }
                            VaultCategoryManagerRow(
                                name = catName,
                                subtitle = "$count private videos",
                                icon = Icons.Rounded.VideoLibrary,
                                accent = tokens.cyanAccent,
                                canDelete = customEntity != null,
                                onClick = {
                                    selectedVideoCategory = catName
                                    activeTabName = VaultTab.VIDEOS.name
                                },
                                onDelete = { customEntity?.let { viewModel.deleteVaultCategory(it) } },
                            )
                        }

                        item(key = "cat_mgr_tv_hdr", span = { GridItemSpan(maxLineSpan) }) {
                            GlassSectionHeader(
                                icon = Icons.Rounded.LiveTv,
                                title = "Private TV Channel Categories",
                                actionLabel = "+ New",
                                onActionClick = {
                                    newCategoryMediaType = VaultMediaTypes.IPTV_CHANNEL
                                    showCreateCategoryDialog = true
                                },
                            )
                        }
                        itemsIndexed(tvCategories, key = { _, name -> "cat_t_$name" }) { _, catName ->
                            val count = vaultItems.count {
                                it.mediaType == VaultMediaTypes.IPTV_CHANNEL && it.category.equals(catName, ignoreCase = true)
                            }
                            val customEntity = customCategories.firstOrNull {
                                it.mediaType == VaultMediaTypes.IPTV_CHANNEL && it.name.equals(catName, ignoreCase = true)
                            }
                            VaultCategoryManagerRow(
                                name = catName,
                                subtitle = "$count private channels",
                                icon = Icons.Rounded.LiveTv,
                                accent = tokens.indigoAccent,
                                canDelete = customEntity != null,
                                onClick = {
                                    selectedTvCategory = catName
                                    activeTabName = VaultTab.TV.name
                                },
                                onDelete = { customEntity?.let { viewModel.deleteVaultCategory(it) } },
                            )
                        }
                    }
                }
            }
        }

        // Real-Time Reflecting Apple Liquid Glass Top Bar & Bottom Insider Menu Panel
        CompositionLocalProvider(
            LocalAppBackdrop provides if (useScreenBackdrop) screenBackdrop else null,
        ) {
            GlassTopBar(
                title = "Private Vault",
                leadingIcon = Icons.Rounded.Lock,
                isGridLayout = isGridLayout,
                isSearchActive = showSearchBar,
                onBackClick = { navController.navigateUp() },
                onSearchClick = {
                    showSearchBar = !showSearchBar
                    if (!showSearchBar) searchQuery = ""
                },
                onToggleLayoutClick = { isGridLayout = !isGridLayout },
                onAddClick = { showAddActionsSheet = true },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            )

            // Vault Insider Bottom Menu Bar — exact same Home Apple-grade reflecting Liquid Glass Panel + One-Tap Up Button
            GlassSectionBottomNav(
                items = listOf(
                    GlassNavItem(
                        id = "vault_overview",
                        label = "Vault",
                        icon = Icons.Rounded.Shield,
                        selected = activeTab == VaultTab.OVERVIEW,
                        accentColor = tokens.cyanAccent,
                        onClick = { activeTabName = VaultTab.OVERVIEW.name },
                    ),
                    GlassNavItem(
                        id = "vault_videos",
                        label = "Videos",
                        icon = Icons.Rounded.VideoLibrary,
                        selected = activeTab == VaultTab.VIDEOS,
                        accentColor = tokens.mintAccent,
                        onClick = { activeTabName = VaultTab.VIDEOS.name },
                    ),
                    GlassNavItem(
                        id = "vault_tv",
                        label = "TV",
                        icon = Icons.Rounded.LiveTv,
                        selected = activeTab == VaultTab.TV,
                        accentColor = tokens.indigoAccent,
                        onClick = { activeTabName = VaultTab.TV.name },
                    ),
                    GlassNavItem(
                        id = "vault_categories",
                        label = "Categories",
                        icon = Icons.Rounded.FolderSpecial,
                        selected = activeTab == VaultTab.CATEGORIES,
                        accentColor = tokens.pinkAccent,
                        onClick = { activeTabName = VaultTab.CATEGORIES.name },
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

    // ===== + Vault Actions Sheet =====
    if (showAddActionsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddActionsSheet = false },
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
                    text = "Add to Private Vault",
                    color = tokens.textPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                VaultSheetActionRow(
                    icon = Icons.Rounded.VideoLibrary,
                    title = "Hide Device Videos",
                    subtitle = "Select local videos & assign to a private category",
                    accent = tokens.cyanAccent,
                    onClick = {
                        showAddActionsSheet = false
                        showPickVideosSheet = true
                    },
                )
                VaultSheetActionRow(
                    icon = Icons.Rounded.LiveTv,
                    title = "Hide IPTV Channels",
                    subtitle = "Select integrated TV channels & lock into private TV",
                    accent = tokens.indigoAccent,
                    onClick = {
                        showAddActionsSheet = false
                        showPickChannelsSheet = true
                    },
                )
                VaultSheetActionRow(
                    icon = Icons.Rounded.FolderOpen,
                    title = "Import Video File Directly",
                    subtitle = "Pick any video via system file picker into Vault",
                    accent = tokens.mintAccent,
                    onClick = {
                        showAddActionsSheet = false
                        safImportCategory = selectedVideoCategory ?: videoCategories.first()
                        safImportLauncher.launch(arrayOf("video/*"))
                    },
                )
                VaultSheetActionRow(
                    icon = Icons.Rounded.FolderSpecial,
                    title = "Create Private Category",
                    subtitle = "Add a new custom Video or TV category",
                    accent = tokens.pinkAccent,
                    onClick = {
                        showAddActionsSheet = false
                        newCategoryMediaType = if (activeTab == VaultTab.TV) VaultMediaTypes.IPTV_CHANNEL else VaultMediaTypes.VIDEO
                        showCreateCategoryDialog = true
                    },
                )
                VaultSheetActionRow(
                    icon = Icons.Rounded.Security,
                    title = "Vault Security & PIN",
                    subtitle = "Change PIN, auto-lock behavior, or lock immediately",
                    accent = tokens.aquaAccent,
                    onClick = {
                        showAddActionsSheet = false
                        showSecuritySheet = true
                    },
                )
                Spacer(Modifier.height(18.dp))
            }
        }
    }

    // ===== Multi-Select Local Videos -> Hide in Vault Sheet =====
    if (showPickVideosSheet) {
        var filterText by remember { mutableStateOf("") }
        var targetCat by remember { mutableStateOf(selectedVideoCategory ?: videoCategories.first()) }
        var selectedUris by remember { mutableStateOf(setOf<String>()) }
        val filteredList = remember(publicLocalVideos, filterText) {
            if (filterText.isBlank()) publicLocalVideos
            else publicLocalVideos.filter {
                it.title.contains(filterText, ignoreCase = true) ||
                    it.folderName.contains(filterText, ignoreCase = true)
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showPickVideosSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = tokens.bgMid,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Lock Videos (${selectedUris.size} selected)",
                        color = tokens.textPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Button(
                        enabled = selectedUris.isNotEmpty(),
                        onClick = {
                            val chosen = publicLocalVideos.filter { it.uri in selectedUris }
                            viewModel.lockLocalVideosToVault(chosen, targetCat)
                            showPickVideosSheet = false
                        },
                    ) {
                        Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Lock")
                    }
                }

                Text("Target Video Category", color = tokens.textSecondary, style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(videoCategories) { cat ->
                        FilterChip(
                            selected = targetCat == cat,
                            onClick = { targetCat = cat },
                            label = { Text(cat) },
                        )
                    }
                }

                GlassSearchField(
                    query = filterText,
                    onQueryChange = { filterText = it },
                    placeholder = "Filter device videos...",
                )

                if (filteredList.isEmpty()) {
                    Text(
                        text = "No unlocked device videos available.",
                        color = tokens.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 20.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.height(320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(filteredList, key = { it.uri }) { video ->
                            val checked = video.uri in selectedUris
                            Surface(
                                onClick = {
                                    selectedUris = if (checked) selectedUris - video.uri else selectedUris + video.uri
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (checked) tokens.cyanAccent.copy(alpha = 0.16f) else tokens.pillSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (checked) tokens.cyanAccent.copy(alpha = 0.5f) else tokens.rimLight,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = if (checked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (checked) tokens.cyanAccent else tokens.textSecondary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = video.title,
                                            color = tokens.textPrimary,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${video.folderName} • ${formatVideoDuration(video.durationMs)} • ${formatFileSize(video.sizeBytes)}",
                                            color = tokens.textSecondary,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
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

    // ===== Multi-Select IPTV Channels -> Hide in Vault Sheet =====
    if (showPickChannelsSheet) {
        var filterText by remember { mutableStateOf("") }
        var targetCat by remember { mutableStateOf(selectedTvCategory ?: tvCategories.first()) }
        var selectedIds by remember { mutableStateOf(setOf<String>()) }
        val filteredList = remember(visibleChannels, filterText) {
            val base = if (filterText.isBlank()) visibleChannels
            else visibleChannels.filter {
                it.name.contains(filterText, ignoreCase = true) ||
                    it.groupTitle.contains(filterText, ignoreCase = true)
            }
            base.take(200)
        }

        ModalBottomSheet(
            onDismissRequest = { showPickChannelsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = tokens.bgMid,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Lock TV Channels (${selectedIds.size} selected)",
                        color = tokens.textPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Button(
                        enabled = selectedIds.isNotEmpty(),
                        onClick = {
                            val chosen = visibleChannels.filter { it.id in selectedIds }
                            viewModel.lockIptvChannelsToVault(chosen, targetCat)
                            showPickChannelsSheet = false
                        },
                    ) {
                        Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Lock")
                    }
                }

                Text("Target TV Category", color = tokens.textSecondary, style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(tvCategories) { cat ->
                        FilterChip(
                            selected = targetCat == cat,
                            onClick = { targetCat = cat },
                            label = { Text(cat) },
                        )
                    }
                }

                GlassSearchField(
                    query = filterText,
                    onQueryChange = { filterText = it },
                    placeholder = "Search IPTV channels or groups...",
                )

                if (filteredList.isEmpty()) {
                    Text(
                        text = "No unlocked IPTV channels available.",
                        color = tokens.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 20.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.height(320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(filteredList, key = { it.id }) { ch ->
                            val checked = ch.id in selectedIds
                            Surface(
                                onClick = {
                                    selectedIds = if (checked) selectedIds - ch.id else selectedIds + ch.id
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (checked) tokens.indigoAccent.copy(alpha = 0.18f) else tokens.pillSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (checked) tokens.indigoAccent.copy(alpha = 0.55f) else tokens.rimLight,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = if (checked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (checked) tokens.indigoAccent else tokens.textSecondary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ch.name,
                                            color = tokens.textPrimary,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = ch.groupTitle,
                                            color = tokens.textSecondary,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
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

    // ===== Vault Item Options Sheet =====
    optionsItem?.let { item ->
        ModalBottomSheet(
            onDismissRequest = { optionsItem = null },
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
                    text = item.title,
                    color = tokens.textPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${if (item.mediaType == VaultMediaTypes.IPTV_CHANNEL) "Private TV" else "Private Video"} • ${item.category}",
                    color = tokens.textSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
                VaultSheetActionRow(
                    icon = Icons.Rounded.PlayArrow,
                    title = "Play Privately",
                    subtitle = "Watch without recording to public history",
                    accent = tokens.cyanAccent,
                    onClick = {
                        optionsItem = null
                        viewModel.openVaultPlayback(listOf(item), 0)
                        navController.navigate("video_player")
                    },
                )
                VaultSheetActionRow(
                    icon = if (item.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    title = if (item.isFavorite) "Remove Favorite" else "Mark Favorite",
                    subtitle = "Pin inside Private Vault",
                    accent = tokens.pinkAccent,
                    onClick = {
                        viewModel.toggleVaultItemFavorite(item)
                        optionsItem = null
                    },
                )
                VaultSheetActionRow(
                    icon = Icons.Rounded.Edit,
                    title = "Rename & Notes",
                    subtitle = "Edit title or private notes",
                    accent = tokens.cyanAccent,
                    onClick = {
                        renameItemTarget = item
                        optionsItem = null
                    },
                )
                val currentIdx = vaultItems.indexOfFirst { it.id == item.id }
                if (currentIdx > 0) {
                    VaultSheetActionRow(
                        icon = Icons.Rounded.KeyboardArrowUp,
                        title = "Move Up in Order",
                        subtitle = "Move item earlier in custom vault order",
                        accent = tokens.cyanAccent,
                        onClick = {
                            val ids = vaultItems.map { it.id }.toMutableList()
                            ids.removeAt(currentIdx)
                            ids.add(currentIdx - 1, item.id)
                            viewModel.reorderVaultItems(ids)
                            optionsItem = null
                        },
                    )
                }
                if (currentIdx in 0 until vaultItems.lastIndex) {
                    VaultSheetActionRow(
                        icon = Icons.Rounded.KeyboardArrowDown,
                        title = "Move Down in Order",
                        subtitle = "Move item later in custom vault order",
                        accent = tokens.cyanAccent,
                        onClick = {
                            val ids = vaultItems.map { it.id }.toMutableList()
                            ids.removeAt(currentIdx)
                            ids.add(currentIdx + 1, item.id)
                            viewModel.reorderVaultItems(ids)
                            optionsItem = null
                        },
                    )
                }
                VaultSheetActionRow(
                    icon = Icons.Rounded.FolderSpecial,
                    title = "Move to Another Category",
                    subtitle = "Current: ${item.category}",
                    accent = tokens.indigoAccent,
                    onClick = {
                        optionsItem = null
                        moveCategoryItem = item
                    },
                )
                VaultSheetActionRow(
                    icon = Icons.Rounded.LockOpen,
                    title = "Unlock & Restore to Device",
                    subtitle = "Decrypts and restores media back to Gallery / Public Library",
                    accent = tokens.mintAccent,
                    onClick = {
                        viewModel.unlockVaultItem(item)
                        optionsItem = null
                    },
                )
                VaultSheetActionRow(
                    icon = Icons.Rounded.DeleteForever,
                    title = "Delete Permanently",
                    subtitle = "Erases encrypted vault copy permanently",
                    accent = Color(0xFFF87171),
                    onClick = {
                        viewModel.deleteVaultItemPermanently(item)
                        optionsItem = null
                    },
                )
                Spacer(Modifier.height(18.dp))
            }
        }
    }

    // ===== Move Item Category Dialog =====
    moveCategoryItem?.let { item ->
        val cats = if (item.mediaType == VaultMediaTypes.IPTV_CHANNEL) tvCategories else videoCategories
        AlertDialog(
            onDismissRequest = { moveCategoryItem = null },
            title = { Text("Move '${item.title}'") },
            text = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    cats.forEach { cat ->
                        FilterChip(
                            selected = item.category.equals(cat, ignoreCase = true),
                            onClick = {
                                viewModel.updateVaultItemCategory(item.id, cat)
                                moveCategoryItem = null
                            },
                            label = { Text(cat) },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { moveCategoryItem = null }) { Text("Close") }
            },
        )
    }

    // ===== Create Category Dialog =====
    if (showCreateCategoryDialog) {
        var catName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateCategoryDialog = false },
            title = { Text("New Vault Category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = newCategoryMediaType == VaultMediaTypes.VIDEO,
                            onClick = { newCategoryMediaType = VaultMediaTypes.VIDEO },
                            label = { Text("Videos") },
                        )
                        FilterChip(
                            selected = newCategoryMediaType == VaultMediaTypes.IPTV_CHANNEL,
                            onClick = { newCategoryMediaType = VaultMediaTypes.IPTV_CHANNEL },
                            label = { Text("TV Channels") },
                        )
                    }
                    OutlinedTextField(
                        value = catName,
                        onValueChange = { catName = it },
                        label = { Text("Category Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = catName.trim().isNotEmpty(),
                    onClick = {
                        viewModel.createVaultCategory(catName.trim(), newCategoryMediaType)
                        showCreateCategoryDialog = false
                    },
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateCategoryDialog = false }) { Text("Cancel") }
            },
        )
    }

    // ===== Vault Security Settings Sheet =====
    if (showSecuritySheet) {
        ModalBottomSheet(
            onDismissRequest = { showSecuritySheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = tokens.bgMid,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Vault Security",
                    color = tokens.textPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Require PIN Every Visit", color = tokens.textPrimary, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Automatically re-lock the vault when you leave this panel",
                            color = tokens.textSecondary,
                            fontSize = 11.5.sp,
                        )
                    }
                    Switch(
                        checked = autoLock,
                        onCheckedChange = { viewModel.setVaultAutoLock(it) },
                    )
                }
                VaultSheetActionRow(
                    icon = Icons.Rounded.Key,
                    title = "Change Vault PIN",
                    subtitle = "Current PIN length: $pinLength digits (4–6 supported)",
                    accent = tokens.cyanAccent,
                    onClick = {
                        showSecuritySheet = false
                        showChangePinDialog = true
                    },
                )
                VaultSheetActionRow(
                    icon = Icons.Rounded.Backup,
                    title = "Export Vault Catalog (JSON)",
                    subtitle = "Save categories, titles, numbers & metadata",
                    accent = tokens.mintAccent,
                    onClick = {
                        showSecuritySheet = false
                        exportBackupLauncher.launch("matrix_wave_vault_backup.json")
                    },
                )
                VaultSheetActionRow(
                    icon = Icons.Rounded.FolderOpen,
                    title = "Import Vault Catalog (JSON)",
                    subtitle = "Restore backed-up vault metadata & categories",
                    accent = tokens.indigoAccent,
                    onClick = {
                        showSecuritySheet = false
                        importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                    },
                )
                VaultSheetActionRow(
                    icon = Icons.Rounded.Lock,
                    title = "Lock Vault Immediately",
                    subtitle = "Return to the PIN lock screen right now",
                    accent = tokens.pinkAccent,
                    onClick = {
                        showSecuritySheet = false
                        isUnlocked = false
                    },
                )
                Spacer(Modifier.height(18.dp))
            }
        }
    }

    renameItemTarget?.let { target ->
        var newTitle by remember(target.id) { mutableStateOf(target.title) }
        var newNotes by remember(target.id) { mutableStateOf(target.notes.orEmpty()) }
        AlertDialog(
            onDismissRequest = { renameItemTarget = null },
            title = { Text("Rename Vault Item") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = newNotes,
                        onValueChange = { newNotes = it },
                        label = { Text("Private Notes (optional)") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = newTitle.trim().isNotEmpty(),
                    onClick = {
                        viewModel.renameVaultItem(target.id, newTitle, newNotes)
                        renameItemTarget = null
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameItemTarget = null }) { Text("Cancel") }
            },
        )
    }

    if (showChangePinDialog) {
        var newPin by remember { mutableStateOf("") }
        var confirmPin by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showChangePinDialog = false },
            title = { Text("Change Private Vault PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) newPin = it },
                        label = { Text("New PIN (4–6 digits)") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) confirmPin = it },
                        label = { Text("Confirm PIN") },
                        singleLine = true,
                    )
                    error?.let { Text(it, color = Color(0xFFF87171), fontSize = 12.sp) }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            newPin.length < 4 -> error = "PIN must be at least 4 digits"
                            newPin != confirmPin -> error = "PINs do not match"
                            else -> {
                                viewModel.setVaultPin(newPin)
                                showChangePinDialog = false
                            }
                        }
                    },
                ) { Text("Update PIN") }
            },
            dismissButton = {
                TextButton(onClick = { showChangePinDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun VaultPinLockGate(
    hasPin: Boolean,
    requiredLength: Int = 4,
    onVerifyPin: (String) -> Boolean,
    onSaveNewPin: (String) -> Unit,
    onUnlocked: () -> Unit,
    onBack: () -> Unit,
) {
    val tokens = rememberGlassThemeTokens()
    val scope = rememberCoroutineScope()
    val activePinLength = if (hasPin) requiredLength.coerceIn(4, 6) else 4

    var enteredPin by remember { mutableStateOf("") }
    var firstSetupPin by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val shakeOffset = remember { Animatable(0f) }

    fun triggerError(msg: String) {
        errorMsg = msg
        enteredPin = ""
        scope.launch {
            shakeOffset.snapTo(0f)
            listOf(-18f, 18f, -12f, 12f, -6f, 0f).forEach { target ->
                shakeOffset.animateTo(target, tween(45))
            }
        }
    }

    fun onDigitPressed(digit: String) {
        if (enteredPin.length >= activePinLength) return
        errorMsg = null
        val updated = enteredPin + digit
        enteredPin = updated
        if (updated.length == activePinLength) {
            if (!hasPin) {
                if (firstSetupPin == null) {
                    firstSetupPin = updated
                    enteredPin = ""
                } else if (firstSetupPin == updated) {
                    onSaveNewPin(updated)
                } else {
                    firstSetupPin = null
                    triggerError("PINs didn't match. Create your ${activePinLength}-digit PIN again.")
                }
            } else {
                if (onVerifyPin(updated)) {
                    onUnlocked()
                } else {
                    triggerError("Incorrect PIN. Please try again.")
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(tokens.bgTop, tokens.bgMid, tokens.bgBottom),
                ),
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = tokens.textPrimary,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 56.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(listOf(tokens.indigoAccent, tokens.cyanAccent)),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(34.dp),
                )
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = when {
                    !hasPin && firstSetupPin == null -> "Create Private Vault PIN"
                    !hasPin -> "Confirm Vault PIN"
                    else -> "Unlock Private Vault"
                },
                color = tokens.textPrimary,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = when {
                    !hasPin && firstSetupPin == null -> "Protect your hidden videos & private IPTV channels"
                    !hasPin -> "Re-enter your ${activePinLength}-digit PIN to confirm"
                    else -> "Enter your ${activePinLength}-digit PIN to access device-locked media"
                },
                color = tokens.textSecondary,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(26.dp))

            // Glowing Liquid Glass PIN Dots
            Row(
                modifier = Modifier.offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(activePinLength) { idx ->
                    val filled = idx < enteredPin.length
                    val dotColor by animateColorAsState(
                        targetValue = if (filled) tokens.cyanAccent else tokens.textSecondary.copy(alpha = 0.25f),
                        animationSpec = tween(160),
                        label = "pinDot",
                    )
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                            .border(
                                width = 1.2.dp,
                                color = if (filled) Color.White.copy(alpha = 0.8f) else tokens.rimLight,
                                shape = CircleShape,
                            ),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = errorMsg.orEmpty(),
                color = Color(0xFFF87171),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.height(20.dp),
            )

            Spacer(Modifier.height(20.dp))

            // Apple-Grade Frosted Glass Numeric Keypad
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("CLR", "0", "DEL"),
            )
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                        row.forEach { key ->
                            Surface(
                                onClick = {
                                    when (key) {
                                        "CLR" -> {
                                            enteredPin = ""
                                            errorMsg = null
                                        }
                                        "DEL" -> {
                                            if (enteredPin.isNotEmpty()) {
                                                enteredPin = enteredPin.dropLast(1)
                                            }
                                        }
                                        else -> onDigitPressed(key)
                                    }
                                },
                                shape = CircleShape,
                                color = tokens.pillSurface,
                                border = BorderStroke(1.dp, tokens.rimLight),
                                modifier = Modifier.size(68.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    when (key) {
                                        "DEL" -> Icon(
                                            Icons.AutoMirrored.Rounded.Backspace,
                                            contentDescription = "Delete",
                                            tint = tokens.textPrimary,
                                            modifier = Modifier.size(22.dp),
                                        )
                                        "CLR" -> Text(
                                            text = "C",
                                            color = tokens.textSecondary,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        else -> Text(
                                            text = key,
                                            color = tokens.textPrimary,
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultQuickActionPill(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = rememberGlassThemeTokens()
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                color = tokens.textPrimary,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun VaultCategoryChipCard(
    name: String,
    count: Int,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
) {
    val tokens = rememberGlassThemeTokens()
    CrystalGlassSurface(
        modifier = Modifier
            .width(136.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Text(
                    text = "$count",
                    color = accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = name,
                color = tokens.textPrimary,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun VaultCategoryManagerRow(
    name: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    canDelete: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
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
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    color = tokens.textPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    color = tokens.textSecondary,
                    fontSize = 11.5.sp,
                )
            }
            if (canDelete) {
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete Category",
                        tint = Color(0xFFF87171),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultMediaItemCard(
    item: PrivateVaultItemEntity,
    isGrid: Boolean,
    onPlay: () -> Unit,
    onMore: () -> Unit,
) {
    val tokens = rememberGlassThemeTokens()
    val isTv = item.mediaType == VaultMediaTypes.IPTV_CHANNEL
    val badgeAccent = if (isTv) tokens.indigoAccent else tokens.cyanAccent

    CrystalGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay),
        shape = RoundedCornerShape(18.dp),
    ) {
        if (isGrid) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10f)
                        .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                        .background(tokens.pillSurface),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isTv && !item.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = item.thumbnailUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                        )
                    } else if (!isTv) {
                        CachedVideoThumbnail(
                            uri = item.uri,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.LiveTv,
                            contentDescription = null,
                            tint = badgeAccent,
                            modifier = Modifier.size(34.dp),
                        )
                    }

                    // Category + item number badge top-left
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xB80B1020),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                    ) {
                        val numPrefix = item.itemNumber.takeIf { it > 0 }?.let { "#$it · " } ?: ""
                        Text(
                            text = "$numPrefix${item.category}",
                            color = Color.White,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }

                    if (item.isFavorite) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = "Favorite",
                            tint = tokens.pinkAccent,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .size(16.dp),
                        )
                    }

                    // Duration or LIVE badge bottom-right
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isTv && item.isLive) Color(0xD9DC2626) else Color(0xB80B1020),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp),
                    ) {
                        Text(
                            text = if (isTv && item.isLive) "LIVE" else formatVideoDuration(item.durationMs),
                            color = Color.White,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            color = tokens.textPrimary,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = item.subtitle?.takeIf { it.isNotBlank() } ?: if (isTv) "Private TV" else "Private Video",
                            color = tokens.textSecondary,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onMore, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Rounded.MoreVert,
                            contentDescription = "Options",
                            tint = tokens.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(84.dp)
                        .height(54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tokens.pillSurface),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isTv && !item.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = item.thumbnailUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp),
                        )
                    } else if (!isTv) {
                        CachedVideoThumbnail(
                            uri = item.uri,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(Icons.Rounded.LiveTv, null, tint = badgeAccent, modifier = Modifier.size(24.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        color = tokens.textPrimary,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${item.category} • ${if (isTv && item.isLive) "LIVE TV" else formatVideoDuration(item.durationMs)}",
                        color = tokens.textSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onMore) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Options", tint = tokens.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun VaultEmptyCard(
    title: String,
    subtitle: String,
    onAddVideo: (() -> Unit)?,
    onAddTv: (() -> Unit)?,
) {
    val tokens = rememberGlassThemeTokens()
    CrystalGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = tokens.cyanAccent,
                modifier = Modifier.size(36.dp),
            )
            Text(
                text = title,
                color = tokens.textPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = subtitle,
                color = tokens.textSecondary,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (onAddVideo != null) {
                    Button(onClick = onAddVideo) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Lock Videos")
                    }
                }
                if (onAddTv != null) {
                    OutlinedButton(onClick = onAddTv) {
                        Icon(Icons.Rounded.LiveTv, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Lock TV")
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultSheetActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
) {
    val tokens = rememberGlassThemeTokens()
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = tokens.pillSurface,
        border = BorderStroke(1.dp, tokens.rimLight),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = tokens.textPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    color = tokens.textSecondary,
                    fontSize = 11.5.sp,
                )
            }
        }
    }
}
