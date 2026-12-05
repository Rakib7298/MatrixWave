/**
 * Matrix Wave — Fast, Cache-First Account Screen (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.beatwave.music.LocalPlayerAwareWindowInsets
import com.beatwave.music.R
import com.beatwave.music.auth.AuthState
import com.beatwave.music.auth.AuthUserProfile
import com.beatwave.music.constants.SavedAccount
import com.beatwave.music.ui.component.ChipsRow
import com.beatwave.music.ui.component.IconButton
import com.beatwave.music.ui.component.LocalMenuState
import com.beatwave.music.ui.component.MatrixGlassCard
import com.beatwave.music.ui.component.YouTubeGridItem
import com.beatwave.music.ui.component.shimmer.GridItemPlaceHolder
import com.beatwave.music.ui.component.shimmer.ShimmerHost
import com.beatwave.music.ui.menu.YouTubeAlbumMenu
import com.beatwave.music.ui.menu.YouTubeArtistMenu
import com.beatwave.music.ui.menu.YouTubePlaylistMenu
import com.beatwave.music.ui.theme.LocalMatrixPalette
import com.beatwave.music.ui.utils.appTopBarWindowInsets
import com.beatwave.music.ui.utils.backToMain
import com.beatwave.music.ui.utils.combinedBounceClick
import com.beatwave.music.ui.utils.rememberGridColumns
import com.beatwave.music.viewmodels.AccountContentType
import com.beatwave.music.viewmodels.AccountTabState
import com.beatwave.music.viewmodels.AccountViewModel
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.YTItem

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun AccountScreen(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
    viewModel: AccountViewModel = hiltViewModel(),
) {
    val menuState = LocalMenuState.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val palette = LocalMatrixPalette.current

    val authState by viewModel.authState.collectAsState()
    val selectedContentType by viewModel.selectedContentType.collectAsState()
    val playlistsState by viewModel.playlistsState.collectAsState()
    val albumsState by viewModel.albumsState.collectAsState()
    val artistsState by viewModel.artistsState.collectAsState()

    var showSwitchDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    val activeTabState: AccountTabState<YTItem> = when (selectedContentType) {
        AccountContentType.PLAYLISTS -> playlistsState
        AccountContentType.ALBUMS -> albumsState
        AccountContentType.ARTISTS -> artistsState
    }

    val playerAwarePadding = LocalPlayerAwareWindowInsets.current.asPaddingValues()

    Scaffold(
        topBar = {
            TopAppBar(
                windowInsets = appTopBarWindowInsets(),
                title = { Text(stringResource(R.string.account)) },
                navigationIcon = {
                    IconButton(
                        onClick = navController::navigateUp,
                        onLongClick = navController::backToMain,
                    ) {
                        Icon(
                            painterResource(R.drawable.arrow_back),
                            contentDescription = null,
                        )
                    }
                },
                actions = {
                    if (authState is AuthState.Authenticated) {
                        androidx.compose.material3.IconButton(
                            onClick = { viewModel.refreshCurrentTab() },
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                        }
                    }
                    androidx.compose.material3.IconButton(
                        onClick = { navController.navigate("settings/account") },
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Account Settings")
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { scaffoldPadding ->
        // Combine Scaffold top bar clearance with generous bottom clearance so content NEVER overlaps
        // the floating mini-player or Liquid Glass bottom navigation bar.
        val combinedPadding = PaddingValues(
            top = scaffoldPadding.calculateTopPadding() + 4.dp,
            bottom = maxOf(scaffoldPadding.calculateBottomPadding(), playerAwarePadding.calculateBottomPadding()) + 28.dp,
            start = 12.dp,
            end = 12.dp,
        )

        LazyVerticalGrid(
            columns = rememberGridColumns(),
            contentPadding = combinedPadding,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // 1. Account Profile & Session Status Card (loads independently from library tabs!)
            item(key = "account_header", span = { GridItemSpan(maxLineSpan) }) {
                AccountProfileHeaderCard(
                    authState = authState,
                    onSignInClick = { navController.navigate("login") },
                    onSwitchAccountClick = {
                        val profile = (authState as? AuthState.Authenticated)?.profile
                        if (profile != null && profile.savedChannels.size > 1) {
                            showSwitchDialog = true
                        } else {
                            navController.navigate("switch_channel")
                        }
                    },
                    onManageClick = { navController.navigate("settings/account") },
                    onSignOutClick = { showSignOutDialog = true },
                )
            }

            // 2. Playlists / Albums / Artists Chips
            item(key = "account_chips", span = { GridItemSpan(maxLineSpan) }) {
                ChipsRow(
                    chips = listOf(
                        AccountContentType.PLAYLISTS to stringResource(R.string.filter_playlists),
                        AccountContentType.ALBUMS to stringResource(R.string.filter_albums),
                        AccountContentType.ARTISTS to stringResource(R.string.filter_artists),
                    ),
                    currentValue = selectedContentType,
                    onValueUpdate = { viewModel.setSelectedContentType(it) },
                )
            }

            // 3. Subtle linear indicator ONLY while refreshing already-visible cached content
            if (activeTabState is AccountTabState.Content && activeTabState.isRefreshing) {
                item(key = "refresh_bar", span = { GridItemSpan(maxLineSpan) }) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = palette.secondaryAccent,
                        trackColor = Color.White.copy(alpha = 0.12f),
                    )
                }
            }

            // 4. Offline / Cached or inline error banner (keeps cached items visible & interactive!)
            if (activeTabState is AccountTabState.Content && !activeTabState.inlineBanner.isNullOrBlank()) {
                item(key = "offline_banner", span = { GridItemSpan(maxLineSpan) }) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.primaryAccent.copy(alpha = 0.15f),
                        border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudOff,
                                contentDescription = null,
                                tint = palette.secondaryAccent,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = activeTabState.inlineBanner,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { viewModel.retryTab(selectedContentType) }) {
                                Text("Retry")
                            }
                        }
                    }
                }
            }

            // 5. Structured Tab State Rendering (never stuck on infinite 8-box shimmer!)
            when (val state = activeTabState) {
                AccountTabState.Idle -> {
                    // Brief initial settlement before auth resolves
                    item(key = "idle_loader", span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                        }
                    }
                }

                AccountTabState.InitialLoading -> {
                    // At most 3 compact placeholders only on genuine cold uncached fetch
                    items(3, key = { "shimmer_$it" }) {
                        ShimmerHost {
                            GridItemPlaceHolder(fillMaxWidth = true)
                        }
                    }
                }

                is AccountTabState.AuthRequired -> {
                    item(key = "auth_required", span = { GridItemSpan(maxLineSpan) }) {
                        AccountStatusActionCard(
                            icon = Icons.AutoMirrored.Rounded.Login,
                            title = if (state.isSessionExpired) "Session Expired" else "Sign In for Cloud Library",
                            message = state.message,
                            primaryLabel = "Continue with Google",
                            onPrimaryClick = { navController.navigate("login") },
                            secondaryLabel = "Open Local Library",
                            onSecondaryClick = { navController.navigate(Screens.Library.route) },
                        )
                    }
                }

                is AccountTabState.Empty -> {
                    item(key = "empty_state", span = { GridItemSpan(maxLineSpan) }) {
                        AccountStatusActionCard(
                            icon = Icons.Rounded.LibraryMusic,
                            title = "Nothing Here Yet",
                            message = state.message,
                            primaryLabel = "Refresh",
                            onPrimaryClick = { viewModel.retryTab(selectedContentType) },
                        )
                    }
                }

                is AccountTabState.Error -> {
                    item(key = "error_state", span = { GridItemSpan(maxLineSpan) }) {
                        AccountStatusActionCard(
                            icon = Icons.Rounded.ErrorOutline,
                            title = "Couldn't Load Section",
                            message = state.message,
                            primaryLabel = "Retry",
                            onPrimaryClick = { viewModel.retryTab(selectedContentType) },
                            secondaryLabel = "Account Settings",
                            onSecondaryClick = { navController.navigate("settings/account") },
                        )
                    }
                }

                is AccountTabState.Content -> {
                    items(
                        items = state.items,
                        key = { "${selectedContentType.name}_${it.id}" },
                    ) { item ->
                        YouTubeGridItem(
                            item = item,
                            fillMaxWidth = true,
                            modifier = Modifier.combinedBounceClick(
                                onClick = {
                                    when (item) {
                                        is PlaylistItem -> navController.navigate("online_playlist/${item.id}")
                                        is AlbumItem -> navController.navigate("album/${item.id}")
                                        is ArtistItem -> navController.navigate("artist/${item.id}")
                                        else -> Unit
                                    }
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    menuState.show {
                                        when (item) {
                                            is PlaylistItem -> YouTubePlaylistMenu(
                                                playlist = item,
                                                coroutineScope = coroutineScope,
                                                onDismiss = menuState::dismiss,
                                            )
                                            is AlbumItem -> YouTubeAlbumMenu(
                                                albumItem = item,
                                                navController = navController,
                                                onDismiss = menuState::dismiss,
                                            )
                                            is ArtistItem -> YouTubeArtistMenu(
                                                artist = item,
                                                onDismiss = menuState::dismiss,
                                            )
                                            else -> Unit
                                        }
                                    }
                                },
                            ),
                        )
                    }

                    // Incremental pagination button when more library pages exist
                    if (state.continuation != null) {
                        item(key = "load_more", span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                OutlinedButton(
                                    onClick = { viewModel.loadMore(selectedContentType) },
                                    enabled = !state.isLoadingMore,
                                ) {
                                    if (state.isLoadingMore) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("Loading more...")
                                    } else {
                                        Text("Load More")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Quick Channel Switcher Dialog
    val currentProfile = (authState as? AuthState.Authenticated)?.profile
    if (showSwitchDialog && currentProfile != null) {
        AlertDialog(
            onDismissRequest = { showSwitchDialog = false },
            title = { Text("Switch Account / Channel") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    currentProfile.savedChannels.forEach { acc: SavedAccount ->
                        val active = acc.dataSyncId == currentProfile.activeDataSyncId
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) palette.primaryAccent.copy(alpha = 0.2f) else Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showSwitchDialog = false
                                    viewModel.switchAccount(acc)
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AsyncImage(
                                    model = acc.thumbnailUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    placeholder = painterResource(R.drawable.person),
                                    error = painterResource(R.drawable.person),
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(acc.name, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    acc.channelHandle?.let {
                                        Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                if (active) {
                                    Text("Active", style = MaterialTheme.typography.labelSmall, color = palette.secondaryAccent)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSwitchDialog = false }) { Text("Close") }
            },
        )
    }

    // Safe Sign-Out Confirmation (never deletes local music, videos, or IPTV playlists!)
    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("Sign Out?") },
            text = {
                Text("Your locally stored music, local videos, and saved IPTV playlists will remain untouched on this device.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutDialog = false
                        viewModel.signOut(clearSyncedCloudData = false)
                    },
                ) {
                    Text("Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun AccountProfileHeaderCard(
    authState: AuthState,
    onSignInClick: () -> Unit,
    onSwitchAccountClick: () -> Unit,
    onManageClick: () -> Unit,
    onSignOutClick: () -> Unit,
) {
    val palette = LocalMatrixPalette.current
    MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
        when (authState) {
            is AuthState.Authenticated -> {
                val p: AuthUserProfile = authState.profile
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (!p.avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = p.avatarUrl,
                                contentDescription = p.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(palette.primaryAccent.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = p.displayName.firstOrNull()?.uppercase() ?: "M",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.secondaryAccent,
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = p.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val sub = p.email ?: p.channelHandle ?: p.provider.displayName
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFF34D399).copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color(0xFF34D399).copy(alpha = 0.45f)),
                        ) {
                            Text(
                                text = "Signed In",
                                color = Color(0xFF34D399),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (p.hasYouTubeMusicSession) {
                            OutlinedButton(
                                onClick = onSwitchAccountClick,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Icon(Icons.Rounded.SwapHoriz, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Switch", maxLines = 1)
                            }
                        } else {
                            Button(
                                onClick = onSignInClick,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text("Connect YT Music", maxLines = 1)
                            }
                        }
                        OutlinedButton(
                            onClick = onManageClick,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text("Manage")
                        }
                        OutlinedButton(
                            onClick = onSignOutClick,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, null, modifier = Modifier.size(16.dp), tint = Color(0xFFF87171))
                        }
                    }
                }
            }

            else -> {
                val isGuest = authState is AuthState.Guest
                val isExpired = authState is AuthState.SessionExpired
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
                            .clip(CircleShape)
                            .background(palette.primaryAccent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            tint = palette.secondaryAccent,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                isExpired -> "Session Expired"
                                isGuest -> "Guest (Local Mode)"
                                else -> "Not Signed In"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = when {
                                isExpired -> "Sign in again to sync cloud library"
                                isGuest -> "Offline music, videos & IPTV active"
                                else -> "Continue with Google to sync playlists"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Button(
                        onClick = onSignInClick,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text("Sign In")
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountStatusActionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    message: String,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    secondaryLabel: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
) {
    val palette = LocalMatrixPalette.current
    MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.secondaryAccent,
                modifier = Modifier.size(36.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Button(onClick = onPrimaryClick) {
                Text(primaryLabel)
            }
            if (secondaryLabel != null && onSecondaryClick != null) {
                TextButton(onClick = onSecondaryClick) {
                    Text(secondaryLabel)
                }
            }
        }
    }
}
