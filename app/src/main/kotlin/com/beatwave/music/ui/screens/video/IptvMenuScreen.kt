/**
 * Matrix Wave — Redesigned Crystal Liquid Glass IPTV Dashboard & Menu (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.screens.video

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.beatwave.music.LocalPlayerAwareWindowInsets
import com.beatwave.music.constants.IptvGridLayoutKey
import com.beatwave.music.ui.component.CachedVideoThumbnail
import com.beatwave.music.ui.component.CrystalGlassSurface
import com.beatwave.music.ui.component.DevicePerformanceTier
import com.beatwave.music.ui.component.GlassCategoryCard
import com.beatwave.music.ui.component.GlassChannelCard
import com.beatwave.music.ui.component.GlassComponent
import com.beatwave.music.ui.component.GlassLiveChannelCard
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
import com.beatwave.music.ui.component.formatVideoDuration
import com.beatwave.music.ui.component.isGlassAllowed
import com.beatwave.music.ui.component.rememberDevicePerformanceTier
import com.beatwave.music.ui.component.rememberGlassThemeTokens
import com.beatwave.music.ui.component.rememberMediaShiftingBackdrop
import com.beatwave.music.utils.rememberPreference
import com.beatwave.music.video.PlayableVideoEntry
import com.beatwave.music.video.data.ChannelHealthStates
import com.beatwave.music.video.data.IptvChannelEntity
import com.beatwave.music.video.health.ChannelSortMode

private enum class IptvViewMode {
    DASHBOARD,
    CHANNELS_LIST,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun IptvMenuScreen(
    navController: NavController,
    viewModel: VideoHubViewModel = hiltViewModel(),
    openDeadChannelsAlert: Boolean = false,
) {
    val tokens = rememberGlassThemeTokens()
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    val playlists by viewModel.playlists.collectAsState()
    val visibleChannels by viewModel.visibleChannels.collectAsState()
    val filteredChannels by viewModel.filteredSortedChannels.collectAsState()
    val categories by viewModel.iptvCategories.collectAsState()
    val liveNowChannels by viewModel.liveNowChannels.collectAsState()
    val recommendedChannels by viewModel.recommendedChannels.collectAsState()
    val favoriteChannels by viewModel.favoriteChannels.collectAsState()
    val iptvHistory by viewModel.iptvHistory.collectAsState()
    val parentalState by viewModel.parentalControl.collectAsState()
    val allChannelGroups by viewModel.channelGroups.collectAsState()

    val searchQuery by viewModel.iptvSearchQuery.collectAsState()
    val selectedGroup by viewModel.selectedGroup.collectAsState()
    val selectedPlaylistId by viewModel.selectedPlaylistId.collectAsState()
    val availabilityFilter by viewModel.availabilityFilter.collectAsState()
    val channelSortMode by viewModel.channelSortMode.collectAsState()
    val isProbingHealth by viewModel.isProbingHealth.collectAsState()
    val channelCheckProgress by viewModel.channelCheckProgress.collectAsState()
    val hideOfflineChannels by viewModel.hideOfflineChannels.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()
    val dailyHealthSummary by viewModel.dailyHealthSummary.collectAsState()
    val deadChannels by viewModel.deadChannels.collectAsState()

    var isGridLayout by rememberPreference(IptvGridLayoutKey, defaultValue = true)
    var showSearchBar by rememberSaveable { mutableStateOf(false) }
    var viewModeName by rememberSaveable { mutableStateOf(IptvViewMode.DASHBOARD.name) }
    val viewMode = remember(viewModeName) {
        IptvViewMode.entries.firstOrNull { it.name == viewModeName } ?: IptvViewMode.DASHBOARD
    }

    // Active modals & sheets
    var inspectedChannel by remember { mutableStateOf<IptvChannelEntity?>(null) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showHealthCheckSheet by remember { mutableStateOf(false) }
    var showRemoveOfflineConfirm by remember { mutableStateOf(false) }
    var showManageFavoritesSheet by remember { mutableStateOf(false) }
    var showAddFavoriteSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showParentalSheet by remember { mutableStateOf(false) }
    var showDeadChannelsSheet by rememberSaveable { mutableStateOf(openDeadChannelsAlert) }

    LaunchedEffect(openDeadChannelsAlert) {
        if (openDeadChannelsAlert) {
            showDeadChannelsSheet = true
        }
    }

    val playlistNameById = remember(playlists) { playlists.associate { it.id to it.name } }
    val verifiedOnlineCount = remember(visibleChannels) {
        visibleChannels.count { it.healthStatus == ChannelHealthStates.ONLINE }
    }
    val untestedCount = remember(visibleChannels) {
        visibleChannels.count { it.healthStatus == ChannelHealthStates.UNTESTED }
    }
    val timeoutCount = remember(visibleChannels) {
        visibleChannels.count { it.healthStatus == ChannelHealthStates.TIMEOUT }
    }
    val offlineCount = remember(visibleChannels) {
        visibleChannels.count {
            it.healthStatus == ChannelHealthStates.UNREACHABLE ||
                it.healthStatus == ChannelHealthStates.ERROR
        }
    }

    // When search or category/availability filter is active, switch smoothly to channel listing
    val showChannelListing = viewMode == IptvViewMode.CHANNELS_LIST ||
        searchQuery.isNotBlank() ||
        selectedGroup != null ||
        selectedPlaylistId != null ||
        availabilityFilter != "ALL"

    val statusTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topBarClearance = statusTopPadding + 62.dp
    val bottomClearance = navBarBottom + 96.dp

    fun openChannelList(
        group: String? = null,
        availability: String = "ALL",
        playlistId: String? = null,
    ) {
        viewModel.setSelectedGroup(group)
        viewModel.setAvailabilityFilter(availability)
        viewModel.setSelectedPlaylistId(playlistId)
        viewModeName = IptvViewMode.CHANNELS_LIST.name
    }

    fun returnToDashboard() {
        viewModel.setSelectedGroup(null)
        viewModel.setAvailabilityFilter("ALL")
        viewModel.setSelectedPlaylistId(null)
        viewModel.setIptvSearchQuery("")
        showSearchBar = false
        viewModeName = IptvViewMode.DASHBOARD.name
    }

    BackHandler(enabled = showChannelListing) {
        returnToDashboard()
    }

    val backdropAnchorLogo = remember(iptvHistory, favoriteChannels, visibleChannels) {
        iptvHistory.firstOrNull { !it.logoOrThumbUrl.isNullOrBlank() }?.logoOrThumbUrl
            ?: favoriteChannels.firstOrNull { !it.logoUrl.isNullOrBlank() }?.logoUrl
            ?: visibleChannels.firstOrNull { !it.logoUrl.isNullOrBlank() }?.logoUrl
    }
    val shiftingPalette = rememberMediaShiftingBackdrop(
        lastLocalVideoUri = null,
        lastImageUrl = backdropAnchorLogo,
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
        // Backdrop Source Sibling — Home-matched deep obsidian + top header gradient wash,
        // captured for real-time Liquid Glass refraction on Top & Bottom bars
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.bgBottom)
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
        LazyVerticalGrid(
            state = gridState,
            columns = if (showChannelListing && !isGridLayout) {
                GridCells.Fixed(1)
            } else if (showChannelListing) {
                GridCells.Adaptive(minSize = 158.dp)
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
            // 1. Collapsible Glass Search Bar
            item(key = "iptv_search", span = { GridItemSpan(maxLineSpan) }) {
                AnimatedVisibility(
                    visible = showSearchBar,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    GlassSearchField(
                        query = searchQuery,
                        onQueryChange = { viewModel.setIptvSearchQuery(it) },
                        placeholder = "Search channels, categories, country, language...",
                    )
                }
            }

            // 2. Status Banner & Daily Dead Channel Alert + Health Probe Progress
            if ((dailyHealthSummary.hasPendingDeadAlert || (deadChannels.isNotEmpty() && dailyHealthSummary.lastCheckedAt > 0L)) && !channelCheckProgress.isRunning) {
                item(key = "iptv_daily_dead_alert", span = { GridItemSpan(maxLineSpan) }) {
                    val lastCheckedLabel = remember(dailyHealthSummary.lastCheckedAt) {
                        if (dailyHealthSummary.lastCheckedAt > 0L) {
                            SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())
                                .format(Date(dailyHealthSummary.lastCheckedAt))
                        } else {
                            "Today"
                        }
                    }
                    val reportedDead = maxOf(deadChannels.size, dailyHealthSummary.deadCount)
                    CrystalGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        highlighted = true,
                        accentGlow = Color(0xFFF87171),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(Color(0xFFF87171).copy(alpha = 0.20f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = Color(0xFFF87171),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Daily Health Check: $reportedDead Dead Channels",
                                        color = tokens.textPrimary,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "Last auto-check: $lastCheckedLabel • Tap to recheck, hide, or remove",
                                        color = tokens.textSecondary,
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = { showDeadChannelsSheet = true },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Review & Next Step", fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = { viewModel.dismissDailyDeadAlert() },
                                ) {
                                    Text("Dismiss", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

            statusBanner?.let { banner ->
                item(key = "iptv_status_banner", span = { GridItemSpan(maxLineSpan) }) {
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
                                Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = tokens.textPrimary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            if (channelCheckProgress.isRunning) {
                item(key = "iptv_live_checker_card", span = { GridItemSpan(maxLineSpan) }) {
                    CrystalGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        highlighted = true,
                        accentGlow = tokens.cyanAccent,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.NetworkCheck,
                                        contentDescription = null,
                                        tint = tokens.cyanAccent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Column {
                                        Text(
                                            text = channelCheckProgress.scopeLabel.ifBlank { "Checking Channels" },
                                            color = tokens.textPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${channelCheckProgress.checked} / ${channelCheckProgress.total} verified",
                                            color = tokens.textSecondary,
                                            fontSize = 11.sp,
                                        )
                                    }
                                }
                                Surface(
                                    onClick = { viewModel.stopChannelCheck() },
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(0xFFF87171).copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, Color(0xFFF87171).copy(alpha = 0.55f)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Stop,
                                            contentDescription = "Stop channel check",
                                            tint = Color(0xFFF87171),
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = "Stop",
                                            color = Color(0xFFF87171),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                            LinearProgressIndicator(
                                progress = { channelCheckProgress.fraction },
                                color = tokens.cyanAccent,
                                trackColor = tokens.pillSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                HealthStatChip(
                                    label = "Online ${channelCheckProgress.online}",
                                    color = Color(0xFF22C55E),
                                )
                                HealthStatChip(
                                    label = "Timeout ${channelCheckProgress.timeout}",
                                    color = Color(0xFFF59E0B),
                                )
                                HealthStatChip(
                                    label = "Offline ${channelCheckProgress.offline}",
                                    color = Color(0xFFF87171),
                                )
                            }
                            if (channelCheckProgress.lastChannelName.isNotBlank()) {
                                Text(
                                    text = "Last checked: ${channelCheckProgress.lastChannelName}",
                                    color = tokens.textSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            } else if (isProbingHealth || isSyncing) {
                item(key = "iptv_busy_bar", span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            color = tokens.cyanAccent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(999.dp)),
                        )
                        Text(
                            text = if (isSyncing) "Syncing IPTV playlists..." else "Checking live stream availability...",
                            color = tokens.textSecondary,
                            fontSize = 11.sp,
                        )
                    }
                }
            }

            // 3. Coordinated Equal-Height Bento IPTV Dashboard Statistics (Channels · Live Now · Categories)
            item(key = "iptv_stats_row", span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GlassStatCard(
                        icon = Icons.Rounded.SatelliteAlt,
                        count = visibleChannels.size,
                        label = "Channels",
                        accentColor = tokens.cyanAccent,
                        selected = showChannelListing && availabilityFilter == "ALL" && selectedGroup == null,
                        subtitle = if (playlists.isNotEmpty()) "${playlists.size} playlists" else "import M3U",
                        onClick = {
                            if (visibleChannels.isNotEmpty()) openChannelList(availability = "ALL")
                            else navController.navigate("video/add_playlist")
                        },
                        modifier = Modifier.weight(1f),
                    )
                    GlassStatCard(
                        icon = Icons.Rounded.Schedule,
                        count = if (verifiedOnlineCount > 0) verifiedOnlineCount else liveNowChannels.size,
                        label = "Live Now",
                        accentColor = tokens.indigoAccent,
                        selected = availabilityFilter == "ONLINE",
                        subtitle = if (verifiedOnlineCount > 0) "verified" else "live",
                        onClick = {
                            if (verifiedOnlineCount > 0) {
                                openChannelList(availability = "ONLINE")
                            } else if (visibleChannels.isNotEmpty()) {
                                openChannelList(availability = "ALL")
                            } else {
                                navController.navigate("video/add_playlist")
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    GlassStatCard(
                        icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                        count = categories.size,
                        label = "Categories",
                        accentColor = tokens.mintAccent,
                        selected = !showChannelListing,
                        subtitle = "groups",
                        onClick = { returnToDashboard() },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Empty State when no IPTV playlists/channels have been imported yet
            if (visibleChannels.isEmpty() && !parentalState.enabled) {
                item(key = "iptv_empty_onboarding", span = { GridItemSpan(maxLineSpan) }) {
                    CrystalGlassSurface(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SatelliteAlt,
                                contentDescription = null,
                                tint = tokens.cyanAccent,
                                modifier = Modifier.size(44.dp),
                            )
                            Text(
                                text = "Import Your First IPTV Playlist",
                                color = tokens.textPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "Add M3U / M3U8 URLs, local playlist files, or GitHub IPTV repositories. Matrix Wave indexes channels, categories, favorites, and stream health automatically.",
                                color = tokens.textSecondary,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = { navController.navigate("video/add_playlist") }) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add M3U Playlist")
                                }
                                if (playlists.isNotEmpty()) {
                                    OutlinedButton(onClick = { navController.navigate("video/playlists") }) {
                                        Text("Manage (${playlists.size})")
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (showChannelListing) {
                // ===== Filtered / Category / Search Channel List View =====
                item(key = "channel_list_header", span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                IconButton(
                                    onClick = { returnToDashboard() },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back to IPTV Dashboard",
                                        tint = tokens.textPrimary,
                                    )
                                }
                                Column {
                                    Text(
                                        text = when {
                                            selectedGroup != null -> selectedGroup!!
                                            availabilityFilter == "FAVORITES" -> "Favorite Channels"
                                            availabilityFilter == "ONLINE" -> "Verified Live Channels"
                                            else -> "All IPTV Channels"
                                        },
                                        color = tokens.textPrimary,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${filteredChannels.size} channels • ${channelSortMode.label}",
                                        color = tokens.textSecondary,
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    onClick = {
                                        if (channelCheckProgress.isRunning) {
                                            viewModel.stopChannelCheck()
                                        } else {
                                            showHealthCheckSheet = true
                                        }
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (channelCheckProgress.isRunning) {
                                        Color(0xFFF87171).copy(alpha = 0.16f)
                                    } else {
                                        tokens.pillSurface
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (channelCheckProgress.isRunning) {
                                            Color(0xFFF87171).copy(alpha = 0.55f)
                                        } else {
                                            tokens.rimCyan
                                        },
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            if (channelCheckProgress.isRunning) Icons.Rounded.Stop else Icons.Rounded.NetworkCheck,
                                            contentDescription = "Check stream health",
                                            tint = if (channelCheckProgress.isRunning) Color(0xFFF87171) else tokens.cyanAccent,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Text(
                                            text = if (channelCheckProgress.isRunning) "Stop" else "Check",
                                            color = if (channelCheckProgress.isRunning) Color(0xFFF87171) else tokens.textPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                }
                                Surface(
                                    onClick = { showParentalSheet = true },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (parentalState.enabled) tokens.mintAccent.copy(alpha = 0.18f) else tokens.pillSurface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (parentalState.enabled) tokens.mintAccent.copy(alpha = 0.55f) else tokens.rimCyan,
                                    ),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Lock,
                                            contentDescription = "Parental Control",
                                            tint = if (parentalState.enabled) tokens.mintAccent else tokens.textSecondary,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                }
                                Surface(
                                    onClick = { showFilterSheet = true },
                                    shape = RoundedCornerShape(999.dp),
                                    color = tokens.pillSurface,
                                    border = BorderStroke(1.dp, tokens.rimLight),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = tokens.cyanAccent, modifier = Modifier.size(15.dp))
                                        Text("Filter", color = tokens.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                        }

                        // Quick category strip inside listing view
                        if (categories.size > 1) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item(key = "cat_all_chip") {
                                    FilterChip(
                                        selected = selectedGroup == null,
                                        onClick = { viewModel.setSelectedGroup(null) },
                                        label = { Text("All") },
                                    )
                                }
                                items(categories.take(20), key = { "chip_${it.name}" }) { cat ->
                                    FilterChip(
                                        selected = selectedGroup.equals(cat.name, ignoreCase = true),
                                        onClick = { viewModel.setSelectedGroup(cat.name) },
                                        label = { Text("${cat.name} (${cat.channelCount})") },
                                    )
                                }
                            }
                        }
                    }
                }

                if (filteredChannels.isEmpty()) {
                    item(key = "filtered_empty", span = { GridItemSpan(maxLineSpan) }) {
                        CrystalGlassSurface(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("No Channels Match", color = tokens.textPrimary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Adjust your search, category, or availability filter.",
                                    color = tokens.textSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                OutlinedButton(onClick = { returnToDashboard() }) {
                                    Text("Back to IPTV Dashboard")
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(filteredChannels, key = { _, ch -> ch.id }) { idx, ch ->
                        GlassChannelCard(
                            channel = ch,
                            isGridMode = isGridLayout,
                            onPlay = {
                                viewModel.openIptvChannelQueue(filteredChannels, idx)
                                navController.navigate("video_player")
                            },
                            onToggleFavorite = { viewModel.toggleChannelFavorite(ch) },
                            onInspect = { inspectedChannel = ch },
                        )
                    }
                }
            } else {
                // ===== Reference Image B — Full Live-TV Dashboard =====

                // 4. Live Now Section (Wide Landscape Channel Carousel)
                if (liveNowChannels.isNotEmpty()) {
                    item(key = "iptv_live_now_section", span = { GridItemSpan(maxLineSpan) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassSectionHeader(
                                icon = Icons.Rounded.AutoAwesome,
                                title = "Live Now",
                                actionLabel = "See all",
                                showChevron = true,
                                onActionClick = { openChannelList(availability = "ALL") },
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                itemsIndexed(liveNowChannels, key = { _, c -> "live_${c.id}" }) { idx, ch ->
                                    GlassLiveChannelCard(
                                        channel = ch,
                                        onPlay = {
                                            viewModel.openIptvChannelQueue(liveNowChannels, idx)
                                            navController.navigate("video_player")
                                        },
                                        onToggleFavorite = { viewModel.toggleChannelFavorite(ch) },
                                        onInspect = { inspectedChannel = ch },
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Categories Section (Dynamic 2-Column Glass Category Grid)
                if (categories.isNotEmpty()) {
                    item(key = "iptv_categories_header", span = { GridItemSpan(maxLineSpan) }) {
                        GlassSectionHeader(
                            icon = Icons.Rounded.Layers,
                            title = "Categories",
                            actionLabel = "Filter",
                            actionIcon = Icons.Rounded.Tune,
                            onActionClick = { showFilterSheet = true },
                        )
                    }
                    items(categories.take(12), key = { "cat_${it.name}" }) { cat ->
                        GlassCategoryCard(
                            name = cat.name,
                            channelCount = cat.channelCount,
                            onlineCount = cat.onlineCount,
                            previewLogos = cat.previewLogos,
                            onClick = { openChannelList(group = cat.name) },
                        )
                    }
                    if (categories.size > 12) {
                        item(key = "iptv_more_categories", span = { GridItemSpan(maxLineSpan) }) {
                            OutlinedButton(
                                onClick = { openChannelList(availability = "ALL") },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Browse All ${categories.size} Categories (${visibleChannels.size} Channels)")
                            }
                        }
                    }
                }

                // 6. Recommended Channels Section (Real local play/favorite/health ranking)
                if (recommendedChannels.isNotEmpty()) {
                    item(key = "iptv_recommended_section", span = { GridItemSpan(maxLineSpan) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassSectionHeader(
                                icon = Icons.Rounded.LiveTv,
                                title = "Recommended Channels",
                                actionLabel = "Filter",
                                actionIcon = Icons.Rounded.Tune,
                                onActionClick = { showFilterSheet = true },
                            )
                            CrystalGlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(22.dp),
                            ) {
                                LazyRow(
                                    contentPadding = PaddingValues(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    itemsIndexed(recommendedChannels, key = { _, c -> "rec_${c.id}" }) { idx, ch ->
                                        GlassChannelCard(
                                            channel = ch,
                                            onPlay = {
                                                viewModel.openIptvChannelQueue(recommendedChannels, idx)
                                                navController.navigate("video_player")
                                            },
                                            onToggleFavorite = { viewModel.toggleChannelFavorite(ch) },
                                            onInspect = { inspectedChannel = ch },
                                            modifier = Modifier.width(236.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 7. Favorites Section (Circular Channel Logos + Manage Action) — Reference Image B
                item(key = "iptv_favorites_panel", span = { GridItemSpan(maxLineSpan) }) {
                    CrystalGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bookmark,
                                        contentDescription = null,
                                        tint = tokens.cyanAccent,
                                        modifier = Modifier.size(19.dp),
                                    )
                                    Text(
                                        text = "Favorites",
                                        color = tokens.textPrimary,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                Text(
                                    text = "Manage",
                                    color = tokens.cyanAccent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { showManageFavoritesSheet = true }
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }

                            if (favoriteChannels.isEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "Tap ♥ on any channel to pin quick favorites here.",
                                        color = tokens.textSecondary,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = { showAddFavoriteSheet = true }) {
                                        Text("+ Add")
                                    }
                                }
                            } else {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    itemsIndexed(favoriteChannels, key = { _, ch -> "fav_dock_${ch.id}" }) { idx, ch ->
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier
                                                .width(66.dp)
                                                .clickable {
                                                    viewModel.openIptvChannelQueue(favoriteChannels, idx)
                                                    navController.navigate("video_player")
                                                },
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(56.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White.copy(alpha = 0.92f))
                                                    .border(1.4.dp, tokens.cyanAccent.copy(alpha = 0.65f), CircleShape),
                                            ) {
                                                if (!ch.logoUrl.isNullOrBlank()) {
                                                    AsyncImage(
                                                        model = ch.logoUrl,
                                                        contentDescription = ch.name,
                                                        contentScale = ContentScale.Fit,
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .padding(7.dp),
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.Rounded.LiveTv,
                                                        contentDescription = null,
                                                        tint = Color(0xFF0B172A),
                                                        modifier = Modifier.size(24.dp),
                                                    )
                                                }
                                            }
                                            Text(
                                                text = ch.name,
                                                color = tokens.textPrimary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                    }
                                    item(key = "fav_dock_add") {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier
                                                .width(62.dp)
                                                .clickable { showAddFavoriteSheet = true },
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(56.dp)
                                                    .clip(CircleShape)
                                                    .background(tokens.pillSurface)
                                                    .border(1.dp, tokens.rimLight, CircleShape),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = "Add favorite",
                                                    tint = tokens.cyanAccent,
                                                    modifier = Modifier.size(24.dp),
                                                )
                                            }
                                            Text(
                                                text = "Add",
                                                color = tokens.textSecondary,
                                                fontSize = 11.sp,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 8. Playlist Management Quick Hub (Redesigned 2-Tier Crystal Liquid Glass Card)
                if (playlists.isNotEmpty()) {
                    item(key = "iptv_playlists_summary", span = { GridItemSpan(maxLineSpan) }) {
                        CrystalGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                // Tier 1: Full-width Header (tapping opens Manage IPTV Playlists)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { navController.navigate("video/playlists") }
                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(
                                                        tokens.cyanAccent.copy(alpha = 0.24f),
                                                        tokens.indigoAccent.copy(alpha = 0.22f),
                                                    ),
                                                ),
                                            )
                                            .border(
                                                0.8.dp,
                                                tokens.cyanAccent.copy(alpha = 0.42f),
                                                RoundedCornerShape(14.dp),
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                            contentDescription = null,
                                            tint = tokens.cyanAccent,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = "Manage IPTV Playlists",
                                                color = tokens.textPrimary,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            Surface(
                                                color = tokens.cyanAccent.copy(alpha = 0.18f),
                                                shape = CircleShape,
                                                border = BorderStroke(0.6.dp, tokens.cyanAccent.copy(alpha = 0.45f)),
                                            ) {
                                                Text(
                                                    text = "${playlists.size}",
                                                    color = tokens.cyanAccent,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Refresh, edit, auto-sync, or remove M3U / Git sources",
                                            color = tokens.textSecondary,
                                            fontSize = 11.5.sp,
                                            lineHeight = 15.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.07f))
                                            .border(0.6.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = "Open playlist manager",
                                            tint = tokens.textSecondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }

                                HorizontalDivider(
                                    thickness = 0.6.dp,
                                    color = Color.White.copy(alpha = 0.09f),
                                )

                                // Tier 2: Balanced 4-Column Quick Action Dock
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    IptvQuickManageTile(
                                        label = "Health",
                                        icon = Icons.Rounded.NetworkCheck,
                                        accent = tokens.cyanAccent,
                                        textColor = tokens.textPrimary,
                                        modifier = Modifier.weight(1f),
                                        onClick = { showHealthCheckSheet = true },
                                    )
                                    IptvQuickManageTile(
                                        label = "Vault",
                                        icon = Icons.Rounded.Shield,
                                        accent = tokens.indigoAccent,
                                        textColor = tokens.textPrimary,
                                        modifier = Modifier.weight(1f),
                                        onClick = { navController.navigate("video/vault") },
                                    )
                                    IptvQuickManageTile(
                                        label = "Parental",
                                        icon = Icons.Rounded.Lock,
                                        accent = if (parentalState.enabled) tokens.mintAccent else tokens.textSecondary,
                                        textColor = if (parentalState.enabled) tokens.mintAccent else tokens.textPrimary,
                                        active = parentalState.enabled,
                                        modifier = Modifier.weight(1f),
                                        onClick = { showParentalSheet = true },
                                    )
                                    IptvQuickManageTile(
                                        label = if (isSyncing) "Syncing" else "Sync All",
                                        icon = Icons.Rounded.Sync,
                                        accent = tokens.cyanAccent,
                                        textColor = tokens.textPrimary,
                                        busy = isSyncing,
                                        enabled = !isSyncing,
                                        modifier = Modifier.weight(1f),
                                        onClick = { viewModel.syncAllPlaylists() },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        // Real-Time Liquid Glass Chrome Siblings (Top Floating Panel + Home-Matched Bottom Menu)
        CompositionLocalProvider(
            LocalAppBackdrop provides if (useScreenBackdrop) screenBackdrop else null,
        ) {
            // Persistent Floating Glass IPTV Top Bar — Home-matched real liquid glass, NEVER collapses!
            GlassTopBar(
                title = "IPTV",
                leadingIcon = Icons.Rounded.PlayArrow,
                isGridLayout = isGridLayout,
                isSearchActive = showSearchBar,
                onBackClick = {
                    if (showChannelListing) returnToDashboard()
                    else navController.navigateUp()
                },
                onSearchClick = {
                    showSearchBar = !showSearchBar
                    if (!showSearchBar) viewModel.setIptvSearchQuery("")
                },
                onToggleLayoutClick = {
                    isGridLayout = !isGridLayout
                    if (!showChannelListing && visibleChannels.isNotEmpty()) {
                        openChannelList(availability = "ALL")
                    }
                },
                onAddClick = { navController.navigate("video/add_playlist") },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            )

            // Section-Aware Floating Liquid Glass IPTV Bottom Navigation (IPTV · Favorites · History · Playlists + Search)
            val isFavoritesActive = showChannelListing && availabilityFilter == "FAVORITES"
            val isIptvRootActive = !isFavoritesActive && !showHistorySheet && !showSearchBar
            GlassSectionBottomNav(
                items = listOf(
                    GlassNavItem(
                        id = "iptv",
                        label = "IPTV",
                        icon = Icons.Rounded.LiveTv,
                        selected = isIptvRootActive,
                        accentColor = tokens.cyanAccent,
                        onClick = {
                            showHistorySheet = false
                            returnToDashboard()
                        },
                    ),
                    GlassNavItem(
                        id = "favorites",
                        label = "Favorites",
                        icon = Icons.Rounded.Favorite,
                        selected = isFavoritesActive,
                        accentColor = tokens.pinkAccent,
                        onClick = {
                            showHistorySheet = false
                            if (isFavoritesActive) returnToDashboard()
                            else openChannelList(availability = "FAVORITES")
                        },
                    ),
                    GlassNavItem(
                        id = "history",
                        label = "History",
                        icon = Icons.Rounded.History,
                        selected = showHistorySheet,
                        accentColor = tokens.indigoAccent,
                        onClick = { showHistorySheet = !showHistorySheet },
                    ),
                    GlassNavItem(
                        id = "playlists",
                        label = "Playlists",
                        icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                        selected = false,
                        accentColor = tokens.mintAccent,
                        onClick = { navController.navigate("video/playlists") },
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

    // ===== Channel Details Sheet (Reusing existing IptvChannelDetailsSheet) =====
    inspectedChannel?.let { channel ->
        IptvChannelDetailsSheet(
            channel = channel,
            playlistName = playlistNameById[channel.playlistId] ?: "IPTV Playlist",
            onPlay = {
                inspectedChannel = null
                val list = filteredChannels.ifEmpty { visibleChannels }
                val idx = list.indexOfFirst { it.id == channel.id }.coerceAtLeast(0)
                viewModel.openIptvChannelQueue(list, idx)
                navController.navigate("video_player")
            },
            onToggleFavorite = { viewModel.toggleChannelFavorite(channel) },
            onProbeHealth = { viewModel.probeSingleChannel(channel) },
            onDeleteChannel = {
                viewModel.deleteChannel(channel)
                inspectedChannel = null
            },
            onMoveToVault = {
                viewModel.lockIptvChannelToVault(channel, "Private TV")
            },
            onDismiss = { inspectedChannel = null },
        )
    }

    // ===== IPTV Filter, Sort, Playlist & Health Sheet =====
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
                        text = "Filter & Sort IPTV Channels",
                        color = tokens.textPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    TextButton(
                        onClick = {
                            viewModel.setSelectedGroup(null)
                            viewModel.setSelectedPlaylistId(null)
                            viewModel.setAvailabilityFilter("ALL")
                            viewModel.setChannelSortMode(ChannelSortMode.BEST_CONNECTION)
                            viewModel.setHideOfflineChannels(false)
                        },
                    ) { Text("Reset") }
                }

                Text("Availability", color = tokens.textSecondary, style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALL" to "All Channels", "ONLINE" to "Verified Online", "FAVORITES" to "Favorites").forEach { (key, label) ->
                        FilterChip(
                            selected = availabilityFilter == key,
                            onClick = { viewModel.setAvailabilityFilter(key) },
                            label = { Text(label) },
                        )
                    }
                }

                HorizontalDivider(color = tokens.rimCyan.copy(alpha = 0.25f))
                Text("Sort Order", color = tokens.textSecondary, style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChannelSortMode.entries.forEach { mode ->
                        FilterChip(
                            selected = channelSortMode == mode,
                            onClick = { viewModel.setChannelSortMode(mode) },
                            label = { Text(mode.label) },
                        )
                    }
                }

                if (playlists.isNotEmpty()) {
                    HorizontalDivider(color = tokens.rimCyan.copy(alpha = 0.25f))
                    Text("Playlist Source", color = tokens.textSecondary, style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item(key = "pl_all") {
                            FilterChip(
                                selected = selectedPlaylistId == null,
                                onClick = { viewModel.setSelectedPlaylistId(null) },
                                label = { Text("All Playlists") },
                            )
                        }
                        items(playlists, key = { it.id }) { pl ->
                            FilterChip(
                                selected = selectedPlaylistId == pl.id,
                                onClick = { viewModel.setSelectedPlaylistId(pl.id) },
                                label = { Text("${pl.name} (${pl.channelCount})") },
                            )
                        }
                    }
                }

                HorizontalDivider(color = tokens.rimCyan.copy(alpha = 0.25f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hide Verified Offline Channels",
                            color = tokens.textPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (offlineCount > 0) "$offlineCount offline channels currently detected" else "Automatically hide dead/error streams",
                            color = tokens.textSecondary,
                            fontSize = 11.sp,
                        )
                    }
                    Switch(
                        checked = hideOfflineChannels,
                        onCheckedChange = { viewModel.setHideOfflineChannels(it) },
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            showFilterSheet = false
                            showParentalSheet = true
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (parentalState.enabled) tokens.mintAccent else tokens.textPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (parentalState.enabled) "Locked" else "Parental")
                    }
                    OutlinedButton(
                        onClick = {
                            showFilterSheet = false
                            showHealthCheckSheet = true
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Check Health")
                    }
                }
                Button(
                    onClick = {
                        showFilterSheet = false
                        viewModeName = IptvViewMode.CHANNELS_LIST.name
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Show Channels (${filteredChannels.size})")
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // ===== Manage Favorites Sheet (Reorder & Remove — Persisted!) =====
    if (showManageFavoritesSheet) {
        ModalBottomSheet(
            onDismissRequest = { showManageFavoritesSheet = false },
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
                        text = "Manage Favorites (${favoriteChannels.size})",
                        color = tokens.textPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    TextButton(
                        onClick = {
                            showManageFavoritesSheet = false
                            showAddFavoriteSheet = true
                        },
                    ) { Text("+ Add") }
                }
                if (favoriteChannels.isEmpty()) {
                    Text(
                        text = "No favorite channels yet. Tap + Add to pin channels here.",
                        color = tokens.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(340.dp),
                    ) {
                        itemsIndexed(favoriteChannels, key = { _, ch -> "mgr_fav_${ch.id}" }) { idx, ch ->
                            CrystalGlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ch.name, color = tokens.textPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(ch.groupTitle, color = tokens.textSecondary, fontSize = 11.sp, maxLines = 1)
                                    }
                                    IconButton(
                                        onClick = {
                                            if (idx > 0) {
                                                val ids = favoriteChannels.map { it.id }.toMutableList()
                                                val moved = ids.removeAt(idx)
                                                ids.add(idx - 1, moved)
                                                viewModel.reorderFavoriteChannels(ids)
                                            }
                                        },
                                        enabled = idx > 0,
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            if (idx < favoriteChannels.lastIndex) {
                                                val ids = favoriteChannels.map { it.id }.toMutableList()
                                                val moved = ids.removeAt(idx)
                                                ids.add(idx + 1, moved)
                                                viewModel.reorderFavoriteChannels(ids)
                                            }
                                        },
                                        enabled = idx < favoriteChannels.lastIndex,
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { viewModel.toggleChannelFavorite(ch) },
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove favorite", tint = Color(0xFFF87171), modifier = Modifier.size(18.dp))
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

    // ===== Quick Add to Favorites Picker Sheet =====
    if (showAddFavoriteSheet) {
        var pickerQuery by remember { mutableStateOf("") }
        val candidates = remember(visibleChannels, pickerQuery) {
            visibleChannels.filter {
                pickerQuery.isBlank() ||
                    it.name.contains(pickerQuery, ignoreCase = true) ||
                    it.groupTitle.contains(pickerQuery, ignoreCase = true)
            }.take(60)
        }
        ModalBottomSheet(
            onDismissRequest = { showAddFavoriteSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = tokens.bgMid,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Add Channels to Favorites", color = tokens.textPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                GlassSearchField(
                    query = pickerQuery,
                    onQueryChange = { pickerQuery = it },
                    placeholder = "Search imported channels...",
                )
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(320.dp),
                ) {
                    items(candidates, key = { "pick_${it.id}" }) { ch ->
                        CrystalGlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.toggleChannelFavorite(ch) },
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ch.name, color = tokens.textPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(ch.groupTitle, color = tokens.textSecondary, fontSize = 11.sp, maxLines = 1)
                                }
                                Icon(
                                    imageVector = if (ch.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "Toggle favorite",
                                    tint = if (ch.isFavorite) tokens.pinkAccent else tokens.textSecondary,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    // ===== IPTV Playback History Sheet (Grid + List View with Channel Logos & Video Thumbnails) =====
    if (showHistorySheet) {
        var isHistoryGridView by rememberSaveable { mutableStateOf(true) }
        val channelLogoById = remember(visibleChannels) {
            visibleChannels.mapNotNull { ch -> ch.logoUrl?.takeIf { it.isNotBlank() }?.let { ch.id to it } }.toMap()
        }
        val channelLogoByUri = remember(visibleChannels) {
            visibleChannels.mapNotNull { ch -> ch.logoUrl?.takeIf { it.isNotBlank() }?.let { ch.streamUrl to it } }.toMap()
        }
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = tokens.bgMid,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = tokens.cyanAccent)
                        Text(
                            text = "IPTV Watch History (${iptvHistory.size})",
                            color = tokens.textPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (iptvHistory.isNotEmpty()) {
                            // Grid / List View Switcher Pill
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = tokens.pillSurface,
                                border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.12f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(if (isHistoryGridView) Color.White else Color.Transparent)
                                            .clickable { isHistoryGridView = true },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.GridView,
                                            contentDescription = "Grid view",
                                            tint = if (isHistoryGridView) Color(0xFF0E1015) else tokens.textSecondary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(if (!isHistoryGridView) Color.White else Color.Transparent)
                                            .clickable { isHistoryGridView = false },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ViewAgenda,
                                            contentDescription = "List view",
                                            tint = if (!isHistoryGridView) Color(0xFF0E1015) else tokens.textSecondary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                            TextButton(onClick = { viewModel.clearPlaybackHistory() }) {
                                Text("Clear", color = Color(0xFFF87171))
                            }
                        }
                    }
                }
                if (iptvHistory.isEmpty()) {
                    Text(
                        text = "Channels you watch will appear here for one-tap replay.",
                        color = tokens.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else if (isHistoryGridView) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.height(420.dp),
                    ) {
                        items(iptvHistory, key = { it.mediaKey }) { entry ->
                            val resolvedLogo = entry.logoOrThumbUrl?.takeIf { it.isNotBlank() }
                                ?: entry.channelId?.let { channelLogoById[it] }
                                ?: channelLogoByUri[entry.uri]
                            val hasLogo = !resolvedLogo.isNullOrBlank()
                            CrystalGlassSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showHistorySheet = false
                                        viewModel.sessionHolder.openSingleEntry(
                                            PlayableVideoEntry(
                                                mediaKey = entry.mediaKey,
                                                title = entry.title,
                                                uri = entry.uri,
                                                subtitle = entry.subtitle,
                                                logoUrl = resolvedLogo,
                                                isLiveIptv = entry.isLive,
                                                channelId = entry.channelId,
                                            ),
                                        )
                                        navController.navigate("video_player")
                                    },
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Column {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1.55f)
                                            .background(Color(0xFF14151B)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (!entry.isLive && !hasLogo) {
                                            CachedVideoThumbnail(
                                                uri = entry.uri,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else if (hasLogo) {
                                            AsyncImage(
                                                model = resolvedLogo,
                                                contentDescription = entry.title,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(14.dp),
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.LiveTv,
                                                contentDescription = null,
                                                tint = tokens.cyanAccent.copy(alpha = 0.65f),
                                                modifier = Modifier.size(34.dp),
                                            )
                                        }
                                        // Subtle bottom gradient scrim
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(
                                                            Color.Black.copy(alpha = 0.14f),
                                                            Color.Transparent,
                                                            Color.Black.copy(alpha = 0.68f),
                                                        ),
                                                    ),
                                                ),
                                        )
                                        // Top-left LIVE / Resume badge
                                        if (entry.isLive) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = tokens.liveRed.copy(alpha = 0.88f),
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(7.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(5.dp)
                                                            .clip(CircleShape)
                                                            .background(Color.White),
                                                    )
                                                    Text(
                                                        text = "LIVE",
                                                        color = Color.White,
                                                        fontSize = 8.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                }
                                            }
                                        } else if (entry.positionMs > 0L) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = Color.Black.copy(alpha = 0.72f),
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(6.dp),
                                            ) {
                                                Text(
                                                    text = formatVideoDuration(entry.positionMs),
                                                    color = Color.White,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                        // Top-right quick remove button
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.58f))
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
                                        // Bottom-right play badge
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(6.dp)
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.62f))
                                                .border(0.7.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = "Play",
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = entry.title,
                                            color = tokens.textPrimary,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = entry.subtitle?.takeIf { it.isNotBlank() } ?: if (entry.isLive) "Live IPTV" else "Video",
                                            color = tokens.textSecondary,
                                            fontSize = 10.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(420.dp),
                    ) {
                        items(iptvHistory, key = { it.mediaKey }) { entry ->
                            val resolvedLogo = entry.logoOrThumbUrl?.takeIf { it.isNotBlank() }
                                ?: entry.channelId?.let { channelLogoById[it] }
                                ?: channelLogoByUri[entry.uri]
                            val hasLogo = !resolvedLogo.isNullOrBlank()
                            CrystalGlassSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showHistorySheet = false
                                        viewModel.sessionHolder.openSingleEntry(
                                            PlayableVideoEntry(
                                                mediaKey = entry.mediaKey,
                                                title = entry.title,
                                                uri = entry.uri,
                                                subtitle = entry.subtitle,
                                                logoUrl = resolvedLogo,
                                                isLiveIptv = entry.isLive,
                                                channelId = entry.channelId,
                                            ),
                                        )
                                        navController.navigate("video_player")
                                    },
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(64.dp)
                                            .height(44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFF14151B))
                                            .border(0.6.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (!entry.isLive && !hasLogo) {
                                            CachedVideoThumbnail(
                                                uri = entry.uri,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else if (hasLogo) {
                                            AsyncImage(
                                                model = resolvedLogo,
                                                contentDescription = entry.title,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(4.dp),
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.LiveTv,
                                                contentDescription = null,
                                                tint = tokens.cyanAccent,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.title,
                                            color = tokens.textPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        entry.subtitle?.takeIf { it.isNotBlank() }?.let {
                                            Text(it, color = tokens.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    IconButton(onClick = { viewModel.removeHistoryItem(entry.mediaKey) }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = tokens.textSecondary, modifier = Modifier.size(16.dp))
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

    // ===== IPTV Parental Control Sheet (Persisted SHA-256 PIN + Category Locks) =====
    if (showParentalSheet) {
        var pinInput by remember { mutableStateOf("") }
        var pinError by remember { mutableStateOf<String?>(null) }
        var unlocked by remember { mutableStateOf(!parentalState.hasPin) }

        ModalBottomSheet(
            onDismissRequest = { showParentalSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = tokens.bgMid,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = tokens.mintAccent)
                    Text("IPTV Parental Control", color = tokens.textPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }

                if (!unlocked) {
                    Text(
                        text = "Enter your 4-digit Parental PIN to modify lock settings.",
                        color = tokens.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = {
                            if (it.length <= 6 && it.all(Char::isDigit)) {
                                pinInput = it
                                pinError = null
                            }
                        },
                        label = { Text("Enter PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        isError = pinError != null,
                        supportingText = pinError?.let { msg -> { Text(msg) } },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            if (viewModel.verifyParentalPin(pinInput)) {
                                unlocked = true
                                pinInput = ""
                                pinError = null
                            } else {
                                pinError = "Incorrect PIN. Try again."
                            }
                        },
                        enabled = pinInput.length >= 4,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Unlock Parental Settings") }
                } else if (!parentalState.hasPin) {
                    Text(
                        text = "Set a 4-digit PIN to hide restricted IPTV categories (such as Adult / 18+ or any custom category).",
                        color = tokens.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pinInput = it },
                        label = { Text("Create 4–6 digit PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            viewModel.setParentalPinAndEnable(pinInput)
                            pinInput = ""
                        },
                        enabled = pinInput.length >= 4,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Set PIN & Enable Parental Lock") }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable Parental Lock", color = tokens.textPrimary, fontWeight = FontWeight.SemiBold)
                            Text("Hide channels belonging to blocked categories", color = tokens.textSecondary, fontSize = 11.sp)
                        }
                        Switch(
                            checked = parentalState.enabled,
                            onCheckedChange = { viewModel.setParentalControlEnabled(it) },
                        )
                    }

                    HorizontalDivider(color = tokens.rimCyan.copy(alpha = 0.25f))
                    Text("Blocked Categories", color = tokens.textSecondary, style = MaterialTheme.typography.labelMedium)

                    val selectableCategories = remember(allChannelGroups, parentalState.blockedCategories) {
                        (ParentalControlState.DEFAULT_BLOCKED_CATEGORIES + parentalState.blockedCategories + allChannelGroups)
                            .map { it.trim() }
                            .filter { it.isNotBlank() }
                            .distinctBy { it.lowercase() }
                            .sorted()
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        selectableCategories.forEach { cat ->
                            val isBlocked = parentalState.blockedCategories.any { it.equals(cat, ignoreCase = true) }
                            FilterChip(
                                selected = isBlocked,
                                onClick = { viewModel.toggleBlockedCategory(cat) },
                                label = { Text(cat) },
                            )
                        }
                    }

                    HorizontalDivider(color = tokens.rimCyan.copy(alpha = 0.25f))
                    Text("Change PIN", color = tokens.textSecondary, style = MaterialTheme.typography.labelMedium)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pinInput = it },
                            label = { Text("New 4–6 digit PIN") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                viewModel.setParentalPinAndEnable(pinInput)
                                pinInput = ""
                            },
                            enabled = pinInput.length >= 4,
                        ) { Text("Save") }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // ===== Upgraded Channel Health Checker Glass Sheet =====
    if (showHealthCheckSheet) {
        ModalBottomSheet(
            onDismissRequest = { showHealthCheckSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = tokens.bgMid,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NetworkCheck,
                            contentDescription = null,
                            tint = tokens.cyanAccent,
                        )
                        Column {
                            Text(
                                text = "IPTV Channel Health Checker",
                                color = tokens.textPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Verifies live HLS manifests, rejects fake HTML pages & detects resolution",
                                color = tokens.textSecondary,
                                fontSize = 11.sp,
                            )
                        }
                    }
                }

                // 4-Tile Coordinated Bento Health Breakdown
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HealthSummaryTile(
                        label = "Online",
                        count = verifiedOnlineCount,
                        accent = Color(0xFF22C55E),
                        modifier = Modifier.weight(1f),
                    )
                    HealthSummaryTile(
                        label = "Untested",
                        count = untestedCount,
                        accent = tokens.cyanAccent,
                        modifier = Modifier.weight(1f),
                    )
                    HealthSummaryTile(
                        label = "Timeout",
                        count = timeoutCount,
                        accent = Color(0xFFF59E0B),
                        modifier = Modifier.weight(1f),
                    )
                    HealthSummaryTile(
                        label = "Offline",
                        count = offlineCount,
                        accent = Color(0xFFF87171),
                        modifier = Modifier.weight(1f),
                    )
                }

                HorizontalDivider(color = tokens.rimCyan.copy(alpha = 0.25f))
                Text(
                    text = "Choose Check Scope",
                    color = tokens.textSecondary,
                    style = MaterialTheme.typography.labelMedium,
                )

                ChannelCheckScope.entries.forEach { scope ->
                    val badgeCount = when (scope) {
                        ChannelCheckScope.NEXT_50_UNTESTED -> minOf(50, visibleChannels.size)
                        ChannelCheckScope.CURRENT_VIEW -> filteredChannels.ifEmpty { visibleChannels }.size
                        ChannelCheckScope.FAVORITES -> favoriteChannels.size
                        ChannelCheckScope.RECHECK_OFFLINE -> offlineCount + timeoutCount
                        ChannelCheckScope.ALL_UNTESTED -> visibleChannels.size
                    }
                    val enabled = badgeCount > 0 && !channelCheckProgress.isRunning
                    CrystalGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = enabled) {
                                showHealthCheckSheet = false
                                viewModel.startChannelCheck(scope)
                            },
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = scope.label,
                                    color = if (enabled) tokens.textPrimary else tokens.textSecondary.copy(alpha = 0.55f),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = scope.subtitle,
                                    color = tokens.textSecondary.copy(alpha = if (enabled) 0.9f else 0.5f),
                                    fontSize = 11.sp,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = tokens.cyanAccent.copy(alpha = if (enabled) 0.16f else 0.06f),
                                border = BorderStroke(
                                    1.dp,
                                    tokens.cyanAccent.copy(alpha = if (enabled) 0.45f else 0.18f),
                                ),
                            ) {
                                Text(
                                    text = "$badgeCount",
                                    color = if (enabled) tokens.cyanAccent else tokens.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = tokens.rimCyan.copy(alpha = 0.25f))

                // Automatic Daily Channel Health Check Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Automatic Daily Health Check",
                            color = tokens.textPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Checks all integrated IPTV channels daily & notifies if dead streams appear",
                            color = tokens.textSecondary,
                            fontSize = 11.sp,
                        )
                    }
                    Switch(
                        checked = dailyHealthSummary.enabled,
                        onCheckedChange = { viewModel.setDailyHealthCheckEnabled(it) },
                    )
                }

                Button(
                    onClick = {
                        showHealthCheckSheet = false
                        viewModel.runDailyHealthCheckSweepNow()
                    },
                    enabled = visibleChannels.isNotEmpty() && !channelCheckProgress.isRunning,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Run Full Daily Check Now (${visibleChannels.size})")
                }

                HorizontalDivider(color = tokens.rimCyan.copy(alpha = 0.25f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hide Verified Offline Channels",
                            color = tokens.textPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Keep dead or broken streams out of the channel grid",
                            color = tokens.textSecondary,
                            fontSize = 11.sp,
                        )
                    }
                    Switch(
                        checked = hideOfflineChannels,
                        onCheckedChange = { viewModel.setHideOfflineChannels(it) },
                    )
                }

                if (offlineCount > 0) {
                    OutlinedButton(
                        onClick = {
                            showHealthCheckSheet = false
                            showRemoveOfflineConfirm = true
                        },
                        border = BorderStroke(1.dp, Color(0xFFF87171).copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = Color(0xFFF87171),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Remove $offlineCount Verified Offline Channels",
                            color = Color(0xFFF87171),
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showRemoveOfflineConfirm) {
        AlertDialog(
            onDismissRequest = { showRemoveOfflineConfirm = false },
            containerColor = tokens.bgMid,
            title = {
                Text(
                    text = "Remove Offline Channels?",
                    color = tokens.textPrimary,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = "This will remove $offlineCount channels verified as unreachable or returning error pages. Untested and timed-out channels will be kept.",
                    color = tokens.textSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRemoveOfflineConfirm = false
                        viewModel.removeVerifiedOfflineChannels()
                    },
                ) {
                    Text("Remove ($offlineCount)")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveOfflineConfirm = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    // ===== Daily Health Check Dead Channels Next-Step Modal Sheet =====
    if (showDeadChannelsSheet) {
        val lastCheckedFormatted = remember(dailyHealthSummary.lastCheckedAt) {
            if (dailyHealthSummary.lastCheckedAt > 0L) {
                SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(Date(dailyHealthSummary.lastCheckedAt))
            } else {
                "Not run yet"
            }
        }
        ModalBottomSheet(
            onDismissRequest = { showDeadChannelsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = tokens.bgMid,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF87171).copy(alpha = 0.20f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = Color(0xFFF87171),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Dead Channels Detected (${deadChannels.size})",
                            color = tokens.textPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Last daily check: $lastCheckedFormatted • Choose your next step",
                            color = tokens.textSecondary,
                            fontSize = 11.5.sp,
                        )
                    }
                }

                // Dead Channels List Preview
                if (deadChannels.isEmpty()) {
                    CrystalGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text(
                            text = "All integrated channels are currently healthy or no dead channels remain.",
                            color = tokens.textSecondary,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.height(220.dp),
                    ) {
                        items(deadChannels.take(120), key = { "dead_${it.id}" }) { ch ->
                            CrystalGlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ch.name,
                                            color = tokens.textPrimary,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${ch.groupTitle} • ${ch.healthStatus}",
                                            color = Color(0xFFF87171),
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.probeSingleChannel(ch) },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Refresh,
                                            contentDescription = "Recheck",
                                            tint = tokens.cyanAccent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.deleteChannel(ch) },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete",
                                            tint = Color(0xFFF87171),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = tokens.rimCyan.copy(alpha = 0.25f))

                // Next-Step User Actions
                Button(
                    onClick = {
                        showDeadChannelsSheet = false
                        viewModel.startChannelCheck(ChannelCheckScope.RECHECK_OFFLINE)
                    },
                    enabled = deadChannels.isNotEmpty() && !channelCheckProgress.isRunning,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Step 1: Re-check All Dead Channels")
                }

                OutlinedButton(
                    onClick = {
                        viewModel.setHideOfflineChannels(true)
                        viewModel.dismissDailyDeadAlert()
                        showDeadChannelsSheet = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Step 2: Hide Dead Channels (Keep Saved)")
                }

                if (deadChannels.isNotEmpty()) {
                    OutlinedButton(
                        onClick = {
                            showDeadChannelsSheet = false
                            showRemoveOfflineConfirm = true
                        },
                        border = BorderStroke(1.dp, Color(0xFFF87171).copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = Color(0xFFF87171),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Step 3: Remove All ${deadChannels.size} Dead Channels",
                            color = Color(0xFFF87171),
                        )
                    }
                }

                TextButton(
                    onClick = {
                        viewModel.dismissDailyDeadAlert()
                        showDeadChannelsSheet = false
                    },
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text("Keep & Dismiss Alert")
                }

                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun HealthStatChip(
    label: String,
    color: Color,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun HealthSummaryTile(
    label: String,
    count: Int,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val tokens = rememberGlassThemeTokens()
    CrystalGlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        highlighted = count > 0,
        accentGlow = accent,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = count.toString(),
                color = accent,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(
                text = label,
                color = tokens.textSecondary,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun IptvQuickManageTile(
    label: String,
    icon: ImageVector,
    accent: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    busy: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val tileShape = RoundedCornerShape(14.dp)
    Surface(
        modifier = modifier
            .clip(tileShape)
            .clickable(enabled = enabled, onClick = onClick),
        shape = tileShape,
        color = if (active) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.055f),
        border = BorderStroke(
            width = if (active) 0.9.dp else 0.6.dp,
            color = if (active) accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier.size(22.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = accent,
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Text(
                text = label,
                color = textColor.copy(alpha = if (enabled) 0.92f else 0.55f),
                fontSize = 10.5.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}
