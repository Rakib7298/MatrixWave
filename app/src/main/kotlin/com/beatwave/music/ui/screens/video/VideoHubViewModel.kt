/**
 * Matrix Wave — Video & IPTV Module (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.screens.video

import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.Immutable
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.beatwave.music.constants.IptvBlockedCategoriesKey
import com.beatwave.music.constants.IptvChannelSortModeKey
import com.beatwave.music.constants.IptvDailyCheckedCountKey
import com.beatwave.music.constants.IptvDailyDeadAlertPendingKey
import com.beatwave.music.constants.IptvDailyDeadCountKey
import com.beatwave.music.constants.IptvDailyHealthCheckEnabledKey
import com.beatwave.music.constants.IptvDailyOnlineCountKey
import com.beatwave.music.constants.IptvDailyTimeoutCountKey
import com.beatwave.music.constants.IptvLastDailyHealthCheckAtKey
import com.beatwave.music.constants.IptvParentalEnabledKey
import com.beatwave.music.constants.IptvParentalPinHashKey
import com.beatwave.music.constants.PrivateVaultAutoLockKey
import com.beatwave.music.constants.PrivateVaultPinHashKey
import com.beatwave.music.constants.PrivateVaultPinLengthKey
import com.beatwave.music.video.vault.VaultMediaLocker
import com.beatwave.music.utils.dataStore
import com.beatwave.music.video.PlayableVideoEntry
import com.beatwave.music.video.VideoSessionHolder
import com.beatwave.music.video.data.ChannelHealthStates
import com.beatwave.music.video.data.IptvChannelEntity
import com.beatwave.music.video.data.IptvPlaylistEntity
import com.beatwave.music.video.data.IptvSourceTypes
import com.beatwave.music.video.data.PrivateVaultCategoryEntity
import com.beatwave.music.video.data.PrivateVaultItemEntity
import com.beatwave.music.video.data.SyncExecutionReport
import com.beatwave.music.video.data.VaultMediaTypes
import com.beatwave.music.video.data.VideoIptvRepository
import com.beatwave.music.video.data.VideoMediaTypes
import com.beatwave.music.video.data.VideoPlaybackHistoryEntity
import com.beatwave.music.video.health.ChannelRanking
import com.beatwave.music.video.health.ChannelSortMode
import com.beatwave.music.video.health.HlsManifestInspector
import com.beatwave.music.video.health.IptvDailyHealthNotifier
import com.beatwave.music.video.health.IptvDailyHealthScheduler
import com.beatwave.music.video.iptv.IptvPlaylistParser
import com.beatwave.music.video.local.DuplicateVideoGroup
import com.beatwave.music.video.local.LocalVideoFolder
import com.beatwave.music.video.local.LocalVideoItem
import com.beatwave.music.video.local.LocalVideoScanner
import com.beatwave.music.video.local.LocalVideoSortMode
import com.beatwave.music.video.sync.DiscoveredGitPlaylist
import com.beatwave.music.video.sync.IptvSyncScheduler
import com.beatwave.music.video.sync.PlaylistFetchPreview
import com.beatwave.music.video.sync.PlaylistSyncEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import javax.inject.Inject

enum class VideoLibraryFilter(val label: String) {
    ALL("All Videos"),
    RECENTLY_ADDED("Recently Added"),
    RECENTLY_PLAYED("Recently Played"),
    FAVORITES("Favorites"),
    DOWNLOADS("Downloads"),
    HD_4K("HD / 4K"),
    SHORT("Under 5 min"),
    LONG("10+ min"),
    MP4("MP4"),
    OTHER_FORMATS("MKV / WebM"),
}

@Immutable
data class IptvCategorySummary(
    val name: String,
    val channelCount: Int,
    val onlineCount: Int,
    val previewLogos: List<String>,
)

enum class ChannelCheckScope(val label: String, val subtitle: String) {
    NEXT_50_UNTESTED("Quick Check (Next 50)", "Prioritize untested & stale channels"),
    CURRENT_VIEW("Current View / Category", "Check channels matching current filter"),
    FAVORITES("Favorite Channels", "Verify all pinned favorite streams"),
    RECHECK_OFFLINE("Recheck Offline & Timeout", "Retry unreachable or timed-out streams"),
    ALL_UNTESTED("Full Playlist Sweep", "Verify all untested & stale channels"),
}

@Immutable
data class ChannelCheckProgress(
    val isRunning: Boolean = false,
    val scopeLabel: String = "",
    val checked: Int = 0,
    val total: Int = 0,
    val online: Int = 0,
    val timeout: Int = 0,
    val offline: Int = 0,
    val lastChannelName: String = "",
) {
    val fraction: Float
        get() = if (total > 0) (checked.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
}

@Immutable
data class DailyHealthCheckSummary(
    val enabled: Boolean = true,
    val lastCheckedAt: Long = 0L,
    val checkedCount: Int = 0,
    val onlineCount: Int = 0,
    val deadCount: Int = 0,
    val timeoutCount: Int = 0,
    val hasPendingDeadAlert: Boolean = false,
)

@Immutable
data class ParentalControlState(
    val enabled: Boolean = false,
    val hasPin: Boolean = false,
    val blockedCategories: Set<String> = DEFAULT_BLOCKED_CATEGORIES,
) {
    fun isCategoryBlocked(groupTitle: String): Boolean {
        if (!enabled) return false
        val normalized = groupTitle.trim().lowercase()
        if (normalized.isBlank()) return false
        return blockedCategories.any { keyword ->
            val k = keyword.trim().lowercase()
            k.isNotBlank() && (normalized == k || normalized.contains(k))
        }
    }

    companion object {
        val DEFAULT_BLOCKED_CATEGORIES = setOf("Adult", "XXX", "18+")
    }
}

data class ImportPreviewUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val preview: PlaylistFetchPreview? = null,
    val sourceType: String = IptvSourceTypes.M3U_URL,
    val discoveredGitFiles: List<DiscoveredGitPlaylist> = emptyList(),
)

@HiltViewModel
class VideoHubViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    val repository: VideoIptvRepository,
    val sessionHolder: VideoSessionHolder,
    private val syncEngine: PlaylistSyncEngine,
) : ViewModel() {

    private val _localVideos = MutableStateFlow<List<LocalVideoItem>>(emptyList())
    val localVideos: StateFlow<List<LocalVideoItem>> = _localVideos.asStateFlow()

    private val _isScanningLocal = MutableStateFlow(false)
    val isScanningLocal: StateFlow<Boolean> = _isScanningLocal.asStateFlow()

    private val _localSortMode = MutableStateFlow(LocalVideoSortMode.DATE)
    val localSortMode: StateFlow<LocalVideoSortMode> = _localSortMode.asStateFlow()

    private val _videoFilter = MutableStateFlow(VideoLibraryFilter.ALL)
    val videoFilter: StateFlow<VideoLibraryFilter> = _videoFilter.asStateFlow()

    private val _selectedVideoFolder = MutableStateFlow<String?>(null)
    val selectedVideoFolder: StateFlow<String?> = _selectedVideoFolder.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _iptvSearchQuery = MutableStateFlow("")
    val iptvSearchQuery: StateFlow<String> = _iptvSearchQuery.asStateFlow()

    private val _channelSortMode = MutableStateFlow(ChannelSortMode.CUSTOM_ORDER)
    val channelSortMode: StateFlow<ChannelSortMode> = _channelSortMode.asStateFlow()

    private val _pendingSystemDeleteIntent = MutableStateFlow<IntentSender?>(null)
    val pendingSystemDeleteIntent: StateFlow<IntentSender?> = _pendingSystemDeleteIntent.asStateFlow()

    private val _selectedGroup = MutableStateFlow<String?>(null)
    val selectedGroup: StateFlow<String?> = _selectedGroup.asStateFlow()

    private val _selectedPlaylistId = MutableStateFlow<String?>(null)
    val selectedPlaylistId: StateFlow<String?> = _selectedPlaylistId.asStateFlow()

    private val _availabilityFilter = MutableStateFlow("ALL") // ALL, ONLINE, FAVORITES
    val availabilityFilter: StateFlow<String> = _availabilityFilter.asStateFlow()

    private val _isProbingHealth = MutableStateFlow(false)
    val isProbingHealth: StateFlow<Boolean> = _isProbingHealth.asStateFlow()

    private val _channelCheckProgress = MutableStateFlow(ChannelCheckProgress())
    val channelCheckProgress: StateFlow<ChannelCheckProgress> = _channelCheckProgress.asStateFlow()

    private val _hideOfflineChannels = MutableStateFlow(false)
    val hideOfflineChannels: StateFlow<Boolean> = _hideOfflineChannels.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _importState = MutableStateFlow(ImportPreviewUiState())
    val importState: StateFlow<ImportPreviewUiState> = _importState.asStateFlow()

    val playlists: StateFlow<List<IptvPlaylistEntity>> = repository.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allChannels: StateFlow<List<IptvChannelEntity>> = repository.allChannels
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val channelGroups: StateFlow<List<String>> = repository.channelGroups
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playbackHistory: StateFlow<List<VideoPlaybackHistoryEntity>> = repository.playbackHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val localFavoriteUris: StateFlow<Set<String>> = repository.localVideoFavorites
        .combine(MutableStateFlow(Unit)) { list, _ -> list.map { it.uri }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val excludedFolders: StateFlow<Set<String>> = repository.excludedVideoFolders
        .combine(MutableStateFlow(Unit)) { list, _ -> list.map { it.folderPath }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val localVideoPlaylists = repository.localVideoPlaylists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ===== Private Channel & Video Vault State =====

    val vaultItems: StateFlow<List<PrivateVaultItemEntity>> = repository.vaultItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vaultCategories: StateFlow<List<PrivateVaultCategoryEntity>> = repository.vaultCategories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vaultLockedVideoUris: StateFlow<Set<String>> = vaultItems
        .map { items ->
            items.asSequence()
                .filter { it.mediaType == VaultMediaTypes.VIDEO }
                .map { it.uri }
                .toSet()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val vaultLockedChannelIds: StateFlow<Set<String>> = vaultItems
        .map { items ->
            items.asSequence()
                .filter { it.mediaType == VaultMediaTypes.IPTV_CHANNEL }
                .mapNotNull { it.channelId }
                .toSet()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val vaultLockedStreamUrls: StateFlow<Set<String>> = vaultItems
        .map { items ->
            items.asSequence()
                .filter { it.mediaType == VaultMediaTypes.IPTV_CHANNEL }
                .map { it.uri }
                .toSet()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private val storedVaultPinHash: StateFlow<String> = appContext.dataStore.data
        .map { it[PrivateVaultPinHashKey].orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val vaultHasPin: StateFlow<Boolean> = storedVaultPinHash
        .map { it.isNotBlank() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val vaultAutoLock: StateFlow<Boolean> = appContext.dataStore.data
        .map { it[PrivateVaultAutoLockKey] ?: true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val vaultPinLength: StateFlow<Int> = appContext.dataStore.data
        .map { (it[PrivateVaultPinLengthKey] ?: 4).coerceIn(4, 6) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 4)

    // ===== Daily Automatic IPTV Channel Health Check State =====

    val dailyHealthSummary: StateFlow<DailyHealthCheckSummary> = appContext.dataStore.data
        .map { prefs ->
            DailyHealthCheckSummary(
                enabled = prefs[IptvDailyHealthCheckEnabledKey] ?: true,
                lastCheckedAt = prefs[IptvLastDailyHealthCheckAtKey] ?: 0L,
                checkedCount = prefs[IptvDailyCheckedCountKey] ?: 0,
                onlineCount = prefs[IptvDailyOnlineCountKey] ?: 0,
                deadCount = prefs[IptvDailyDeadCountKey] ?: 0,
                timeoutCount = prefs[IptvDailyTimeoutCountKey] ?: 0,
                hasPendingDeadAlert = prefs[IptvDailyDeadAlertPendingKey] ?: false,
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DailyHealthCheckSummary())

    val parentalControl: StateFlow<ParentalControlState> = appContext.dataStore.data
        .map { prefs ->
            val rawBlocked = prefs[IptvBlockedCategoriesKey]
            val parsedBlocked = rawBlocked
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?.toSet()
                ?: ParentalControlState.DEFAULT_BLOCKED_CATEGORIES
            ParentalControlState(
                enabled = prefs[IptvParentalEnabledKey] ?: false,
                hasPin = !prefs[IptvParentalPinHashKey].isNullOrBlank(),
                blockedCategories = parsedBlocked,
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ParentalControlState())

    private val storedPinHash: StateFlow<String> = appContext.dataStore.data
        .map { it[IptvParentalPinHashKey].orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    /** Local video items in progress (auto-hides videos watched >= 95% and hides vaulted videos). */
    val continueWatchingItems: StateFlow<List<VideoPlaybackHistoryEntity>> = combine(
        playbackHistory,
        vaultLockedVideoUris,
    ) { history, lockedUris ->
        history.filter { entry ->
            !entry.isLive &&
                entry.mediaType == VideoMediaTypes.LOCAL_VIDEO &&
                entry.uri !in lockedUris &&
                (entry.durationMs <= 0L || entry.positionMs < (entry.durationMs * 0.95).toLong())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Previously played IPTV channels ordered most-recent first (hides vaulted channels). */
    val iptvHistory: StateFlow<List<VideoPlaybackHistoryEntity>> = combine(
        playbackHistory,
        vaultLockedChannelIds,
        vaultLockedStreamUrls,
    ) { history, lockedIds, lockedUrls ->
        history.filter { entry ->
            (entry.isLive || entry.mediaType == VideoMediaTypes.IPTV_CHANNEL) &&
                (entry.channelId == null || entry.channelId !in lockedIds) &&
                entry.uri !in lockedUrls
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Public local videos excluding any video locked inside the Private Vault. */
    val publicLocalVideos: StateFlow<List<LocalVideoItem>> = combine(
        _localVideos,
        vaultLockedVideoUris,
    ) { videos, lockedUris ->
        if (lockedUris.isEmpty()) videos else videos.filterNot { it.uri in lockedUris }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sortedFilteredLocalVideos: StateFlow<List<LocalVideoItem>> = combine(
        publicLocalVideos,
        combine(_localSortMode, _videoFilter, _selectedVideoFolder) { s, f, folder -> Triple(s, f, folder) },
        _searchQuery,
        localFavoriteUris,
        playbackHistory,
    ) { videos, (sortMode, filter, folderFilter), q, favUris, history ->
        val playedAtMap = history.associate { it.mediaKey to it.playedAt }
        var filtered = videos
        if (folderFilter != null) {
            filtered = filtered.filter { it.folderPath == folderFilter }
        }
        filtered = when (filter) {
            VideoLibraryFilter.ALL -> filtered
            VideoLibraryFilter.RECENTLY_ADDED -> filtered.sortedByDescending { it.dateAddedSec }
            VideoLibraryFilter.RECENTLY_PLAYED -> filtered
                .filter { it.uri in playedAtMap }
                .sortedByDescending { playedAtMap[it.uri] ?: 0L }
            VideoLibraryFilter.FAVORITES -> filtered.filter { it.uri in favUris }
            VideoLibraryFilter.DOWNLOADS -> filtered.filter {
                it.folderName.contains("download", ignoreCase = true) ||
                    it.folderPath.contains("download", ignoreCase = true)
            }
            VideoLibraryFilter.HD_4K -> filtered.filter { maxOf(it.width, it.height) >= 1280 }
            VideoLibraryFilter.SHORT -> filtered.filter { it.durationMs in 1L until 300_000L }
            VideoLibraryFilter.LONG -> filtered.filter { it.durationMs >= 600_000L }
            VideoLibraryFilter.MP4 -> filtered.filter {
                it.mimeType.contains("mp4", ignoreCase = true) ||
                    it.displayName.endsWith(".mp4", ignoreCase = true)
            }
            VideoLibraryFilter.OTHER_FORMATS -> filtered.filter {
                !it.mimeType.contains("mp4", ignoreCase = true) &&
                    !it.displayName.endsWith(".mp4", ignoreCase = true)
            }
        }
        if (q.isNotBlank()) {
            filtered = filtered.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.folderName.contains(q, ignoreCase = true) ||
                    it.displayName.contains(q, ignoreCase = true) ||
                    it.resolutionLabel.contains(q, ignoreCase = true) ||
                    it.mimeType.contains(q, ignoreCase = true)
            }
        }
        val effectiveSort = when (filter) {
            VideoLibraryFilter.RECENTLY_ADDED -> LocalVideoSortMode.DATE
            VideoLibraryFilter.RECENTLY_PLAYED -> LocalVideoSortMode.RECENTLY_PLAYED
            else -> sortMode
        }
        LocalVideoScanner.sortVideos(filtered, effectiveSort, playedAtMap)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val localFolders: StateFlow<List<LocalVideoFolder>> = publicLocalVideos
        .combine(MutableStateFlow(Unit)) { list, _ -> LocalVideoScanner.groupByFolders(list) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val duplicateGroups: StateFlow<List<DuplicateVideoGroup>> = publicLocalVideos
        .combine(MutableStateFlow(Unit)) { list, _ -> LocalVideoScanner.detectDuplicates(list) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Channels visible after enforcing active Parental Control category locks, enabled status, AND hiding vaulted channels. */
    val visibleChannels: StateFlow<List<IptvChannelEntity>> = combine(
        allChannels,
        parentalControl,
        vaultLockedChannelIds,
        vaultLockedStreamUrls,
    ) { channels, parental, lockedIds, lockedUrls ->
        channels.filterNot { ch ->
            !ch.isEnabled ||
                ch.id in lockedIds ||
                ch.streamUrl in lockedUrls ||
                (parental.enabled && parental.isCategoryBlocked(ch.groupTitle))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Verified dead/unreachable IPTV channels for next-step review & cleanup. */
    val deadChannels: StateFlow<List<IptvChannelEntity>> = visibleChannels
        .map { channels ->
            channels.filter {
                it.healthStatus == ChannelHealthStates.UNREACHABLE ||
                    it.healthStatus == ChannelHealthStates.ERROR
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Persisted favorite channels in user's custom order (parental & vault filtered). */
    val favoriteChannels: StateFlow<List<IptvChannelEntity>> = combine(
        repository.favoriteChannels,
        parentalControl,
        vaultLockedChannelIds,
        vaultLockedStreamUrls,
    ) { favs, parental, lockedIds, lockedUrls ->
        favs.filterNot { ch ->
            ch.id in lockedIds ||
                ch.streamUrl in lockedUrls ||
                (parental.enabled && parental.isCategoryBlocked(ch.groupTitle))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Dynamically aggregated IPTV categories from actual imported channels. */
    val iptvCategories: StateFlow<List<IptvCategorySummary>> = visibleChannels
        .map { channels ->
            channels.groupBy { it.groupTitle.trim().ifBlank { "Other" } }
                .map { (name, items) ->
                    IptvCategorySummary(
                        name = name,
                        channelCount = items.size,
                        onlineCount = items.count { it.healthStatus == ChannelHealthStates.ONLINE },
                        previewLogos = items.mapNotNull { it.logoUrl?.takeIf(String::isNotBlank) }.distinct().take(3),
                    )
                }
                .sortedByDescending { it.channelCount }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Real Live Now channels (verified ONLINE first, then live streams excluding known dead ones). */
    val liveNowChannels: StateFlow<List<IptvChannelEntity>> = visibleChannels
        .map { channels ->
            val live = channels.filter {
                it.isLiveStream &&
                    it.healthStatus != ChannelHealthStates.UNREACHABLE &&
                    it.healthStatus != ChannelHealthStates.ERROR
            }
            live.sortedWith(
                compareByDescending<IptvChannelEntity> { it.healthStatus == ChannelHealthStates.ONLINE }
                    .thenByDescending { it.isFavorite }
                    .thenByDescending { it.lastPlayedAt ?: 0L }
                    .thenByDescending { it.successCount }
                    .thenBy { it.customOrder },
            ).take(16)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * Local recommendation ranking derived strictly from real imported channel signals:
     * play frequency, favorites, verified ONLINE health, and recency.
     */
    val recommendedChannels: StateFlow<List<IptvChannelEntity>> = visibleChannels
        .map { channels ->
            channels.sortedWith(
                compareByDescending<IptvChannelEntity> { it.successCount * 3 + if (it.isFavorite) 5 else 0 }
                    .thenByDescending { it.lastPlayedAt ?: 0L }
                    .thenByDescending { it.healthStatus == ChannelHealthStates.ONLINE }
                    .thenByDescending { it.addedAt },
            ).take(12)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredSortedChannels: StateFlow<List<IptvChannelEntity>> = combine(
        visibleChannels,
        _iptvSearchQuery,
        _selectedGroup,
        _selectedPlaylistId,
        combine(_availabilityFilter, _channelSortMode, _hideOfflineChannels) { a, s, hideOffline ->
            Triple(a, s, hideOffline)
        },
    ) { channels, query, group, playlistId, (avail, sortMode, hideOffline) ->
        var list = channels
        if (playlistId != null) {
            list = list.filter { it.playlistId == playlistId }
        }
        if (group != null) {
            list = list.filter { it.groupTitle.equals(group, ignoreCase = true) }
        }
        if (hideOffline) {
            list = list.filter {
                it.healthStatus != ChannelHealthStates.UNREACHABLE &&
                    it.healthStatus != ChannelHealthStates.ERROR
            }
        }
        when (avail) {
            "ONLINE" -> list = list.filter { it.healthStatus == ChannelHealthStates.ONLINE }
            "FAVORITES" -> list = list.filter { it.isFavorite }
        }
        if (query.isNotBlank()) {
            val cleanQueryNum = query.trim().removePrefix("#").toIntOrNull()
            list = list.filter { ch ->
                val chNum = ch.persistentNumber.takeIf { it > 0 } ?: ch.channelNumber
                (cleanQueryNum != null && chNum == cleanQueryNum) ||
                    ch.name.contains(query, ignoreCase = true) ||
                    ch.groupTitle.contains(query, ignoreCase = true) ||
                    (ch.country?.contains(query, ignoreCase = true) == true) ||
                    (ch.language?.contains(query, ignoreCase = true) == true)
            }
        }
        ChannelRanking.sort(list, sortMode)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var probeJob: Job? = null

    init {
        // Restore persisted IPTV channel sort mode
        viewModelScope.launch {
            appContext.dataStore.data.map { prefs ->
                prefs[IptvChannelSortModeKey]?.let { stored ->
                    ChannelSortMode.entries.firstOrNull { it.name == stored }
                } ?: ChannelSortMode.CUSTOM_ORDER
            }.collect { mode ->
                _channelSortMode.value = mode
            }
        }
        // Watch MediaStore video changes incrementally so newly added/deleted videos sync automatically
        viewModelScope.launch {
            LocalVideoScanner.observeMediaStoreChanges(appContext).collect {
                scanLocalVideos()
            }
        }
        // Re-filter when excluded folders change
        viewModelScope.launch {
            excludedFolders.collect {
                if (_localVideos.value.isNotEmpty()) scanLocalVideos()
            }
        }
    }

    fun scanLocalVideos() {
        viewModelScope.launch {
            _isScanningLocal.value = true
            val scanned = LocalVideoScanner.scanAllVideos(appContext, excludedFolders.value)
            _localVideos.value = scanned
            _isScanningLocal.value = false
        }
    }

    fun setLocalSortMode(mode: LocalVideoSortMode) {
        _localSortMode.value = mode
    }

    fun setVideoFilter(filter: VideoLibraryFilter) {
        _videoFilter.value = filter
    }

    fun setSelectedVideoFolder(folderPath: String?) {
        _selectedVideoFolder.value = folderPath
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun setIptvSearchQuery(q: String) {
        _iptvSearchQuery.value = q
    }

    fun setChannelSortMode(mode: ChannelSortMode) {
        _channelSortMode.value = mode
        viewModelScope.launch {
            appContext.dataStore.edit { prefs ->
                prefs[IptvChannelSortModeKey] = mode.name
            }
        }
    }

    fun setChannelPersistentNumber(channelId: String, number: Int) {
        viewModelScope.launch {
            repository.setChannelPersistentNumber(channelId, number)
            _statusBanner.value = "Channel #$number updated"
        }
    }

    fun setChannelEnabled(channelId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.setChannelEnabled(channelId, enabled)
        }
    }

    fun deleteAllMissingChannels() {
        viewModelScope.launch {
            repository.deleteAllMissingChannels()
            _statusBanner.value = "Missing channels removed"
        }
    }

    fun clearPendingSystemDeleteIntent() {
        _pendingSystemDeleteIntent.value = null
    }

    fun setSelectedGroup(group: String?) {
        _selectedGroup.value = group
    }

    fun setSelectedPlaylistId(id: String?) {
        _selectedPlaylistId.value = id
    }

    fun setAvailabilityFilter(filter: String) {
        _availabilityFilter.value = filter
    }

    fun setHideOfflineChannels(hide: Boolean) {
        _hideOfflineChannels.value = hide
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun clearImportPreview() {
        _importState.value = ImportPreviewUiState()
    }

    // ===== Local Video Actions =====

    fun openLocalVideoQueue(videos: List<LocalVideoItem>, startIndex: Int) {
        val resumeMap = playbackHistory.value.associate { it.mediaKey to it.positionMs }
        sessionHolder.openLocalVideos(videos, startIndex, resumeMap)
    }

    fun openSafVideo(context: Context, uri: Uri, onReady: () -> Unit) {
        viewModelScope.launch {
            val item = LocalVideoScanner.inspectSafUri(context, uri)
            val resume = repository.getHistoryItem(item.uri)?.positionMs ?: 0L
            sessionHolder.openSingleEntry(
                PlayableVideoEntry(
                    mediaKey = item.uri,
                    title = item.title,
                    uri = item.uri,
                    subtitle = item.resolutionLabel.ifBlank { "Imported Video" },
                    isLiveIptv = false,
                    durationMs = item.durationMs,
                    resumePositionMs = resume,
                ),
            )
            onReady()
        }
    }

    fun toggleLocalVideoFavorite(video: LocalVideoItem) {
        viewModelScope.launch {
            val isFav = video.uri in localFavoriteUris.value
            repository.toggleLocalVideoFavorite(video.uri, video.title, isFav)
        }
    }

    fun excludeFolder(folderPath: String) {
        viewModelScope.launch {
            repository.excludeVideoFolder(folderPath)
            _statusBanner.value = "Hidden folder: $folderPath"
        }
    }

    fun includeFolder(folderPath: String) {
        viewModelScope.launch {
            repository.includeVideoFolder(folderPath)
            scanLocalVideos()
        }
    }

    fun createLocalVideoPlaylist(name: String, initialVideo: LocalVideoItem? = null) {
        viewModelScope.launch {
            val pl = repository.createLocalVideoPlaylist(name)
            if (initialVideo != null) {
                repository.addVideoToLocalPlaylist(pl.id, initialVideo.uri, initialVideo.title)
            }
            _statusBanner.value = "Created video playlist \"${pl.name}\""
        }
    }

    fun addVideoToPlaylist(playlistId: String, video: LocalVideoItem) {
        viewModelScope.launch {
            repository.addVideoToLocalPlaylist(playlistId, video.uri, video.title)
            _statusBanner.value = "Added \"${video.title}\" to playlist"
        }
    }

    fun deleteLocalVideoPlaylist(playlistId: String) {
        viewModelScope.launch {
            repository.deleteLocalVideoPlaylist(playlistId)
        }
    }

    // ===== IPTV Playlist Import & Preview =====

    fun previewRemoteUrl(url: String, customName: String = "", isGitSource: Boolean = false) {
        viewModelScope.launch {
            _importState.value = ImportPreviewUiState(isLoading = true)
            val result = syncEngine.fetchAndPreviewUrl(url, customName.ifBlank { null })
            result.fold(
                onSuccess = { preview ->
                    val sourceType = when {
                        isGitSource || url.contains("github.com", true) || url.contains("githubusercontent", true) || url.contains("gitlab.com", true) ->
                            IptvSourceTypes.GIT_URL
                        preview.report.kind == IptvPlaylistParser.DetectedPlaylistKind.IPTV_M3U8 ||
                            preview.report.kind == IptvPlaylistParser.DetectedPlaylistKind.HLS_DIRECT_STREAM ->
                            IptvSourceTypes.M3U8_URL
                        else -> IptvSourceTypes.M3U_URL
                    }
                    _importState.value = ImportPreviewUiState(
                        isLoading = false,
                        preview = preview,
                        sourceType = sourceType,
                    )
                },
                onFailure = { err ->
                    _importState.value = ImportPreviewUiState(
                        isLoading = false,
                        error = err.message ?: "Could not load or parse playlist.",
                    )
                },
            )
        }
    }

    fun discoverGitHubRepoPlaylists(repoUrl: String) {
        viewModelScope.launch {
            _importState.value = ImportPreviewUiState(isLoading = true)
            val res = syncEngine.discoverGitHubPlaylists(repoUrl)
            res.fold(
                onSuccess = { files ->
                    _importState.value = ImportPreviewUiState(
                        isLoading = false,
                        discoveredGitFiles = files,
                        sourceType = IptvSourceTypes.GIT_URL,
                    )
                },
                onFailure = { err ->
                    _importState.value = ImportPreviewUiState(
                        isLoading = false,
                        error = err.message ?: "Could not inspect GitHub repository.",
                    )
                },
            )
        }
    }

    fun previewLocalPlaylistFile(context: Context, uri: Uri) {
        viewModelScope.launch {
            _importState.value = ImportPreviewUiState(isLoading = true)
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
                    val fileName = runCatching {
                        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                            if (c.moveToFirst()) c.getString(0) else null
                        }
                    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Local Playlist"

                    val text = context.contentResolver.openInputStream(uri)?.use { stream ->
                        val bytes = stream.readBytes()
                        if (bytes.size > IptvPlaylistParser.MAX_PLAYLIST_BYTES) {
                            throw IllegalArgumentException("Playlist file exceeds 10 MB limit.")
                        }
                        bytes.toString(Charsets.UTF_8)
                    } ?: throw IllegalStateException("Could not open playlist file.")

                    val report = IptvPlaylistParser.parse(
                        rawContent = text,
                        sourceUrl = fileName,
                        playlistNameFallback = fileName.substringBeforeLast('.'),
                    )
                    if (report.channels.isEmpty()) {
                        throw IllegalStateException("No valid IPTV channels found in this file.")
                    }
                    PlaylistFetchPreview(
                        resolvedUrl = uri.toString(),
                        suggestedName = fileName.substringBeforeLast('.').ifBlank { "Local IPTV Playlist" },
                        report = report,
                    )
                }
            }
            parsed.fold(
                onSuccess = { preview ->
                    _importState.value = ImportPreviewUiState(
                        isLoading = false,
                        preview = preview,
                        sourceType = IptvSourceTypes.LOCAL_FILE,
                    )
                },
                onFailure = { err ->
                    _importState.value = ImportPreviewUiState(
                        isLoading = false,
                        error = err.message ?: "Failed to parse local playlist file.",
                    )
                },
            )
        }
    }

    fun confirmSaveImportedPlaylist(
        customName: String,
        autoSync: Boolean,
        onSaved: () -> Unit,
    ) {
        val state = _importState.value
        val preview = state.preview ?: return
        viewModelScope.launch {
            val saved = repository.saveImportedPlaylist(
                name = customName.ifBlank { preview.suggestedName },
                sourceUrl = preview.resolvedUrl,
                sourceType = state.sourceType,
                report = preview.report,
                autoSyncEnabled = autoSync && state.sourceType != IptvSourceTypes.LOCAL_FILE,
            )
            _importState.value = ImportPreviewUiState()
            _statusBanner.value = "Saved \"${saved.name}\" (${saved.channelCount} channels)"
            onSaved()
        }
    }

    // ===== IPTV Playlist Management & Sync =====

    fun syncPlaylist(playlistId: String) {
        viewModelScope.launch {
            _isSyncing.value = true
            val res: Result<SyncExecutionReport> = repository.syncPlaylist(playlistId)
            _isSyncing.value = false
            res.fold(
                onSuccess = { r ->
                    _statusBanner.value =
                        "Synced \"${r.playlistName}\": +${r.addedCount} added, ~${r.updatedCount} updated, -${r.removedCount} removed"
                },
                onFailure = { err ->
                    _statusBanner.value = "Sync failed (saved channels kept): ${err.message}"
                },
            )
        }
    }

    fun syncAllPlaylists() {
        viewModelScope.launch {
            _isSyncing.value = true
            val results = repository.syncAllAutoEnabledPlaylists()
            _isSyncing.value = false
            val ok = results.count { it.isSuccess }
            val fail = results.count { it.isFailure }
            _statusBanner.value = "Sync finished: $ok updated, $fail failed (existing channels preserved)"
        }
    }

    fun renameAndEditPlaylist(playlistId: String, name: String, sourceUrl: String) {
        viewModelScope.launch {
            repository.renameAndEditPlaylist(playlistId, name, sourceUrl)
            _statusBanner.value = "Updated playlist \"$name\""
        }
    }

    fun setPlaylistAutoSync(playlistId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.setPlaylistAutoSync(playlistId, enabled)
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            if (_selectedPlaylistId.value == playlistId) _selectedPlaylistId.value = null
            repository.deletePlaylist(playlistId)
            _statusBanner.value = "Playlist deleted"
        }
    }

    // ===== IPTV Channel Actions & Health Check =====

    fun openIptvChannelQueue(channels: List<IptvChannelEntity>, startIndex: Int) {
        sessionHolder.openIptvChannels(channels, startIndex)
    }

    fun toggleChannelFavorite(channel: IptvChannelEntity) {
        viewModelScope.launch {
            repository.setChannelFavorite(channel.id, !channel.isFavorite)
        }
    }

    fun deleteChannel(channel: IptvChannelEntity) {
        viewModelScope.launch {
            repository.deleteChannel(channel)
            _statusBanner.value = "Removed channel \"${channel.name}\""
        }
    }

    fun probeSingleChannel(channel: IptvChannelEntity) {
        viewModelScope.launch {
            _isProbingHealth.value = true
            val res = repository.probeSingleChannel(channel)
            _isProbingHealth.value = false
            val pingPart = res.connectTimeMs?.let { "${it} ms" }
            val resPart = res.detectedResolution
            val meta = listOfNotNull(pingPart, resPart).joinToString(" • ")
            val detail = if (meta.isNotEmpty()) " ($meta)" else ""
            _statusBanner.value = "${channel.name}: ${res.status}$detail"
        }
    }

    fun startChannelCheck(scope: ChannelCheckScope) {
        probeJob?.cancel()
        val targets = when (scope) {
            ChannelCheckScope.NEXT_50_UNTESTED -> {
                val base = filteredSortedChannels.value.ifEmpty { visibleChannels.value }
                HlsManifestInspector.prioritizeUntestedAndStale(base).take(50)
            }
            ChannelCheckScope.CURRENT_VIEW -> {
                val base = filteredSortedChannels.value.ifEmpty { visibleChannels.value }
                HlsManifestInspector.prioritizeUntestedAndStale(base)
            }
            ChannelCheckScope.FAVORITES -> favoriteChannels.value
            ChannelCheckScope.RECHECK_OFFLINE -> visibleChannels.value.filter {
                it.healthStatus == ChannelHealthStates.UNREACHABLE ||
                    it.healthStatus == ChannelHealthStates.ERROR ||
                    it.healthStatus == ChannelHealthStates.TIMEOUT
            }
            ChannelCheckScope.ALL_UNTESTED -> {
                HlsManifestInspector.prioritizeUntestedAndStale(visibleChannels.value)
            }
        }
        if (targets.isEmpty()) {
            _statusBanner.value = when (scope) {
                ChannelCheckScope.FAVORITES -> "No favorite channels to check yet."
                ChannelCheckScope.RECHECK_OFFLINE -> "No offline or timed-out channels to recheck."
                else -> "No IPTV channels available to check."
            }
            return
        }

        val nameById = targets.associate { it.id to it.name }
        probeJob = viewModelScope.launch {
            _isProbingHealth.value = true
            _channelCheckProgress.value = ChannelCheckProgress(
                isRunning = true,
                scopeLabel = scope.label,
                checked = 0,
                total = targets.size,
                online = 0,
                timeout = 0,
                offline = 0,
                lastChannelName = "",
            )
            try {
                repository.probeChannelsBatch(
                    channels = targets,
                    maxBatch = Int.MAX_VALUE,
                ) { res ->
                    _channelCheckProgress.update { curr ->
                        val addOnline = if (res.status == ChannelHealthStates.ONLINE) 1 else 0
                        val addTimeout = if (res.status == ChannelHealthStates.TIMEOUT) 1 else 0
                        val addOffline = if (
                            res.status == ChannelHealthStates.UNREACHABLE ||
                            res.status == ChannelHealthStates.ERROR
                        ) 1 else 0
                        curr.copy(
                            checked = (curr.checked + 1).coerceAtMost(curr.total),
                            online = curr.online + addOnline,
                            timeout = curr.timeout + addTimeout,
                            offline = curr.offline + addOffline,
                            lastChannelName = nameById[res.channelId].orEmpty(),
                        )
                    }
                }
                val done = _channelCheckProgress.value
                _statusBanner.value =
                    "Channel check finished: ${done.online} online, ${done.timeout} timeout, ${done.offline} offline (${done.checked}/${done.total})"
            } catch (ce: CancellationException) {
                val partial = _channelCheckProgress.value
                if (partial.checked > 0) {
                    _statusBanner.value =
                        "Channel check stopped at ${partial.checked}/${partial.total} (${partial.online} online, ${partial.offline} offline saved)"
                }
                throw ce
            } finally {
                _isProbingHealth.value = false
                _channelCheckProgress.update { it.copy(isRunning = false) }
            }
        }
    }

    fun stopChannelCheck() {
        probeJob?.cancel()
        probeJob = null
        _isProbingHealth.value = false
        _channelCheckProgress.update { it.copy(isRunning = false) }
    }

    fun removeVerifiedOfflineChannels() {
        viewModelScope.launch {
            val offline = visibleChannels.value.filter {
                it.healthStatus == ChannelHealthStates.UNREACHABLE ||
                    it.healthStatus == ChannelHealthStates.ERROR
            }
            if (offline.isEmpty()) {
                _statusBanner.value = "No verified offline channels to remove."
                return@launch
            }
            val removed = repository.deleteChannelsBatch(offline)
            appContext.dataStore.edit { prefs ->
                prefs[IptvDailyDeadAlertPendingKey] = false
                prefs[IptvDailyDeadCountKey] = 0
            }
            _statusBanner.value = "Removed $removed verified offline channels"
        }
    }

    fun probeVisibleChannelsBatch() {
        if (_isProbingHealth.value) {
            stopChannelCheck()
        } else {
            startChannelCheck(ChannelCheckScope.NEXT_50_UNTESTED)
        }
    }

    fun updateBackgroundSyncSchedule(enabled: Boolean, intervalHours: Int) {
        IptvSyncScheduler.schedule(appContext, enabled, intervalHours)
    }

    fun clearPlaybackHistory() {
        viewModelScope.launch {
            repository.clearPlaybackHistory()
            _statusBanner.value = "Cleared video playback history"
        }
    }

    fun removeHistoryItem(mediaKey: String) {
        viewModelScope.launch {
            repository.removeHistoryItem(mediaKey)
        }
    }

    fun shareLocalVideo(context: Context, video: LocalVideoItem) {
        runCatching {
            val uri = Uri.parse(video.uri)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = video.mimeType.ifBlank { "video/*" }
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TITLE, video.title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share ${video.title}")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        }.onFailure {
            _statusBanner.value = "Could not share this video"
        }
    }

    fun reorderFavoriteChannels(orderedChannelIds: List<String>) {
        viewModelScope.launch {
            repository.reorderFavoriteChannels(orderedChannelIds)
        }
    }

    // ===== IPTV Parental Control (Persisted SHA-256 PIN + Blocked Categories) =====

    fun verifyParentalPin(pin: String): Boolean {
        val currentHash = storedPinHash.value
        if (currentHash.isBlank()) return true
        return hashPin(pin) == currentHash
    }

    fun setParentalPinAndEnable(pin: String) {
        val clean = pin.trim()
        if (clean.length < 4) return
        viewModelScope.launch {
            appContext.dataStore.edit { prefs ->
                prefs[IptvParentalPinHashKey] = hashPin(clean)
                prefs[IptvParentalEnabledKey] = true
                if (prefs[IptvBlockedCategoriesKey].isNullOrBlank()) {
                    prefs[IptvBlockedCategoriesKey] =
                        ParentalControlState.DEFAULT_BLOCKED_CATEGORIES.joinToString(",")
                }
            }
            _statusBanner.value = "Parental Control enabled"
        }
    }

    fun setParentalControlEnabled(enabled: Boolean) {
        viewModelScope.launch {
            appContext.dataStore.edit { prefs ->
                prefs[IptvParentalEnabledKey] = enabled
            }
            _statusBanner.value = if (enabled) "Parental Control enabled" else "Parental Control disabled"
        }
    }

    fun toggleBlockedCategory(category: String) {
        viewModelScope.launch {
            val current = parentalControl.value.blockedCategories.toMutableSet()
            if (current.any { it.equals(category, ignoreCase = true) }) {
                current.removeAll { it.equals(category, ignoreCase = true) }
            } else {
                current.add(category)
            }
            appContext.dataStore.edit { prefs ->
                prefs[IptvBlockedCategoriesKey] = current.joinToString(",")
            }
        }
    }

    private fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("matrixwave_parental_v1:$pin".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    // ===== Private Channel & Video Vault Actions =====

    fun verifyVaultPin(pin: String): Boolean {
        val currentHash = storedVaultPinHash.value
        if (currentHash.isBlank()) return true
        return hashVaultPin(pin) == currentHash
    }

    fun setVaultPin(pin: String) {
        val clean = pin.trim()
        if (clean.length !in 4..6) return
        viewModelScope.launch {
            appContext.dataStore.edit { prefs ->
                prefs[PrivateVaultPinHashKey] = hashVaultPin(clean)
                prefs[PrivateVaultPinLengthKey] = clean.length
            }
            _statusBanner.value = "Private Vault PIN saved (${clean.length} digits)"
        }
    }

    fun setVaultAutoLock(enabled: Boolean) {
        viewModelScope.launch {
            appContext.dataStore.edit { prefs ->
                prefs[PrivateVaultAutoLockKey] = enabled
            }
        }
    }

    fun lockLocalVideoToVault(video: LocalVideoItem, category: String = "Personal") {
        lockLocalVideosToVault(listOf(video), category)
    }

    /**
     * Encrypts local video files into app-private `matrix_vault/` storage (`vault://<vaultId>`),
     * deletes the public MediaStore copies (or requests one-tap system permission via
     * [pendingSystemDeleteIntent] on Android 11+) so they never appear in Device Gallery or
     * external media players, and can ONLY be unlocked inside Matrix Wave Vault.
     */
    fun lockLocalVideosToVault(videos: List<LocalVideoItem>, category: String) {
        if (videos.isEmpty()) return
        val cleanCat = category.trim().ifBlank { "Personal" }
        viewModelScope.launch {
            var lockedCount = 0
            var dupCount = 0
            var lastIntent: IntentSender? = null

            for (v in videos) {
                val existingDup = repository.findVaultDuplicate(v.uri)
                if (existingDup != null) {
                    dupCount++
                    continue
                }
                val vaultId = java.util.UUID.randomUUID().toString()
                val ingestResult = VaultMediaLocker.lockLocalMediaToVault(
                    context = appContext,
                    sourceUriStr = v.uri,
                    vaultId = vaultId,
                    removeOriginalFromDevice = true,
                )
                val artifact = ingestResult.getOrNull()
                if (artifact != null) {
                    val contentDup = repository.findVaultDuplicate(artifact.vaultUri, contentHash = artifact.contentHash)
                    if (contentDup != null) {
                        VaultMediaLocker.deleteEncryptedVaultFile(appContext, artifact.vaultUri)
                        dupCount++
                        continue
                    }
                    if (artifact.pendingSystemDeleteIntent != null) {
                        lastIntent = artifact.pendingSystemDeleteIntent
                    }
                    val added = repository.lockItemToVault(
                        PrivateVaultItemEntity(
                            id = vaultId,
                            mediaType = VaultMediaTypes.VIDEO,
                            category = cleanCat,
                            title = v.title,
                            uri = artifact.vaultUri,
                            subtitle = listOfNotNull(
                                v.folderName.takeIf { it.isNotBlank() },
                                artifact.resolution ?: v.resolutionLabel.takeIf { it.isNotBlank() },
                            ).joinToString(" • "),
                            thumbnailUrl = null,
                            channelId = null,
                            durationMs = if (artifact.durationMs > 0L) artifact.durationMs else v.durationMs,
                            sizeBytes = if (artifact.sizeBytes > 0L) artifact.sizeBytes else v.sizeBytes,
                            isLive = false,
                            resolution = artifact.resolution,
                            contentHash = artifact.contentHash,
                        ),
                    )
                    if (added) lockedCount++
                }
            }
            if (lastIntent != null) {
                _pendingSystemDeleteIntent.value = lastIntent
            }
            scanLocalVideos()
            _statusBanner.value = buildString {
                if (lockedCount > 0) append("Locked $lockedCount video(s) into Device-Encrypted Vault ($cleanCat)")
                if (dupCount > 0) {
                    if (isNotEmpty()) append(" • ")
                    append("$dupCount duplicate(s) skipped")
                }
            }.ifBlank { "No new videos locked" }
        }
    }

    fun lockIptvChannelToVault(channel: IptvChannelEntity, category: String = "Private TV") {
        lockIptvChannelsToVault(listOf(channel), category)
    }

    fun lockIptvChannelsToVault(channels: List<IptvChannelEntity>, category: String) {
        if (channels.isEmpty()) return
        val cleanCat = category.trim().ifBlank { "Private TV" }
        viewModelScope.launch {
            val entities = channels.map { ch ->
                PrivateVaultItemEntity(
                    mediaType = VaultMediaTypes.IPTV_CHANNEL,
                    category = cleanCat,
                    title = ch.name,
                    uri = ch.streamUrl,
                    subtitle = listOfNotNull(
                        ch.groupTitle.takeIf { it.isNotBlank() },
                        ch.resolution,
                    ).joinToString(" • "),
                    thumbnailUrl = ch.logoUrl,
                    channelId = ch.id,
                    durationMs = 0L,
                    sizeBytes = 0L,
                    isLive = ch.isLiveStream,
                    isFavorite = ch.isFavorite,
                    resolution = ch.resolution,
                    videoCodec = ch.videoCodec,
                    audioCodec = ch.audioCodec,
                    sourcePlaylistId = ch.playlistId,
                    originalGroupTitle = ch.groupTitle,
                )
            }
            val inserted = repository.lockItemsToVault(entities)
            _statusBanner.value = if (inserted == 0) {
                "Channel(s) already exist in Private Vault"
            } else if (inserted == 1) {
                "Locked '${entities.first().title}' into Private Vault ($cleanCat)"
            } else {
                "Locked $inserted channels into Private Vault ($cleanCat)"
            }
        }
    }

    fun importSafVideoToVault(context: Context, uri: Uri, category: String) {
        importSafVideosToVault(context, listOf(uri), category)
    }

    fun importSafVideosToVault(context: Context, uris: List<Uri>, category: String) {
        if (uris.isEmpty()) return
        val cleanCat = category.trim().ifBlank { "Personal" }
        viewModelScope.launch {
            var imported = 0
            var duplicates = 0
            var lastDeleteIntent: IntentSender? = null

            for (uri in uris) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
                var title = uri.lastPathSegment ?: "Private Video"
                var sizeBytes = 0L
                runCatching {
                    context.contentResolver.query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                        null,
                        null,
                        null,
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (nameIdx >= 0) {
                                cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { title = it }
                            }
                            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (sizeIdx >= 0) {
                                sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                            }
                        }
                    }
                }

                val vaultId = java.util.UUID.randomUUID().toString()
                val ingest = VaultMediaLocker.lockLocalMediaToVault(
                    context = appContext,
                    sourceUriStr = uri.toString(),
                    vaultId = vaultId,
                    removeOriginalFromDevice = true,
                ).getOrNull()

                if (ingest != null) {
                    if (repository.findVaultDuplicate(ingest.vaultUri, contentHash = ingest.contentHash) != null) {
                        VaultMediaLocker.deleteEncryptedVaultFile(appContext, ingest.vaultUri)
                        duplicates++
                        continue
                    }
                    if (ingest.pendingSystemDeleteIntent != null) {
                        lastDeleteIntent = ingest.pendingSystemDeleteIntent
                    }
                    val ok = repository.lockItemToVault(
                        PrivateVaultItemEntity(
                            id = vaultId,
                            mediaType = VaultMediaTypes.VIDEO,
                            category = cleanCat,
                            title = title.substringBeforeLast('.').ifBlank { title },
                            uri = ingest.vaultUri,
                            subtitle = listOfNotNull("Device-Locked", ingest.resolution).joinToString(" • "),
                            sizeBytes = if (ingest.sizeBytes > 0L) ingest.sizeBytes else sizeBytes,
                            durationMs = ingest.durationMs,
                            resolution = ingest.resolution,
                            contentHash = ingest.contentHash,
                            isLive = false,
                        ),
                    )
                    if (ok) imported++
                }
            }
            if (lastDeleteIntent != null) {
                _pendingSystemDeleteIntent.value = lastDeleteIntent
            }
            scanLocalVideos()
            _statusBanner.value = buildString {
                if (imported > 0) append("Encrypted & locked $imported file(s) into Vault ($cleanCat)")
                if (duplicates > 0) {
                    if (isNotEmpty()) append(" • ")
                    append("$duplicates duplicate(s) skipped")
                }
            }.ifBlank { "Import failed" }
        }
    }

    fun unlockVaultItem(item: PrivateVaultItemEntity) {
        viewModelScope.launch {
            if (VaultMediaLocker.isVaultUri(item.uri)) {
                val restored = VaultMediaLocker.unlockAndRestoreToDevice(
                    context = appContext,
                    vaultUri = item.uri,
                    title = item.title,
                )
                if (restored.isFailure) {
                    _statusBanner.value = "Failed to decrypt '${item.title}': ${restored.exceptionOrNull()?.message}"
                    return@launch
                }
            }
            repository.unlockVaultItem(item.id)
            scanLocalVideos()
            _statusBanner.value = "Unlocked & restored '${item.title}' to device library"
        }
    }

    fun deleteVaultItemPermanently(item: PrivateVaultItemEntity) {
        viewModelScope.launch {
            VaultMediaLocker.deleteEncryptedVaultFile(appContext, item.uri)
            repository.unlockVaultItem(item.id)
            _statusBanner.value = "Permanently removed '${item.title}' from Vault"
        }
    }

    fun renameVaultItem(itemId: String, newTitle: String, notes: String? = null) {
        viewModelScope.launch {
            repository.renameVaultItem(itemId, newTitle, notes)
            _statusBanner.value = "Vault item updated"
        }
    }

    fun reorderVaultItems(orderedIds: List<String>) {
        viewModelScope.launch {
            repository.reorderVaultItems(orderedIds)
        }
    }

    fun renameVaultCategory(category: PrivateVaultCategoryEntity, newName: String) {
        viewModelScope.launch {
            repository.renameVaultCategory(category, newName)
            _statusBanner.value = "Category renamed to '$newName'"
        }
    }

    fun exportVaultBackup(context: Context, destinationUri: Uri) {
        viewModelScope.launch {
            val json = repository.exportVaultMetadataJson()
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } != null
                }.getOrDefault(false)
            }
            _statusBanner.value = if (ok) "Vault metadata backup exported" else "Failed to export Vault backup"
        }
    }

    fun importVaultBackup(context: Context, sourceUri: Uri) {
        viewModelScope.launch {
            val raw = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                }.getOrNull()
            }
            if (raw.isNullOrBlank()) {
                _statusBanner.value = "Could not read Vault backup file"
                return@launch
            }
            val count = runCatching { repository.importVaultMetadataJson(raw) }.getOrDefault(0)
            _statusBanner.value = "Imported $count item(s) into Private Vault"
        }
    }

    fun updateVaultItemCategory(itemId: String, newCategory: String) {
        viewModelScope.launch {
            repository.updateVaultItemCategory(itemId, newCategory)
            _statusBanner.value = "Moved item to $newCategory"
        }
    }

    fun toggleVaultItemFavorite(item: PrivateVaultItemEntity) {
        viewModelScope.launch {
            repository.setVaultItemFavorite(item.id, !item.isFavorite)
        }
    }

    fun createVaultCategory(name: String, mediaType: String) {
        val clean = name.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            repository.createVaultCategory(clean, mediaType)
            _statusBanner.value = "Created vault category '$clean'"
        }
    }

    fun deleteVaultCategory(category: PrivateVaultCategoryEntity) {
        viewModelScope.launch {
            repository.deleteVaultCategory(category)
            _statusBanner.value = "Deleted category '${category.name}'"
        }
    }

    fun openVaultPlayback(items: List<PrivateVaultItemEntity>, startIndex: Int) {
        if (items.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, items.lastIndex)
        val clicked = items[safeIdx]
        viewModelScope.launch {
            repository.touchVaultItemPlayed(clicked.id)
        }
        val entries = items.map { item ->
            PlayableVideoEntry(
                mediaKey = "vault:${item.id}",
                title = item.title,
                uri = item.uri,
                subtitle = "Private Vault • ${item.category}",
                logoUrl = item.thumbnailUrl,
                isLiveIptv = item.mediaType == VaultMediaTypes.IPTV_CHANNEL && item.isLive,
                channelId = item.channelId,
                durationMs = item.durationMs,
                resumePositionMs = item.resumePositionMs,
                isPrivateVault = true,
                persistentNumber = item.itemNumber.takeIf { it > 0 },
                vaultItemId = item.id,
            )
        }
        sessionHolder.openEntries(entries, safeIdx)
    }

    private fun hashVaultPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("matrixwave_private_vault_v1:$pin".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    // ===== Daily Automatic IPTV Health Check & Dead Channels Actions =====

    fun setDailyHealthCheckEnabled(enabled: Boolean) {
        viewModelScope.launch {
            appContext.dataStore.edit { prefs ->
                prefs[IptvDailyHealthCheckEnabledKey] = enabled
            }
            IptvDailyHealthScheduler.scheduleDaily(appContext, enabled, replaceExisting = true)
            _statusBanner.value = if (enabled) {
                "Daily automatic IPTV channel health check enabled"
            } else {
                "Daily automatic IPTV channel health check paused"
            }
        }
    }

    fun dismissDailyDeadAlert() {
        viewModelScope.launch {
            appContext.dataStore.edit { prefs ->
                prefs[IptvDailyDeadAlertPendingKey] = false
            }
        }
    }

    fun runDailyHealthCheckSweepNow() {
        if (_isProbingHealth.value) {
            stopChannelCheck()
            return
        }
        val targets = allChannels.value
        if (targets.isEmpty()) {
            _statusBanner.value = "No integrated IPTV channels to check."
            return
        }
        probeJob?.cancel()
        probeJob = viewModelScope.launch {
            _isProbingHealth.value = true
            var online = 0
            var timeout = 0
            var offline = 0
            var checked = 0
            _channelCheckProgress.value = ChannelCheckProgress(
                isRunning = true,
                scopeLabel = "Daily Full Channel Health Check",
                checked = 0,
                total = targets.size,
            )
            try {
                val results = repository.probeChannelsBatch(targets, maxBatch = targets.size) { res ->
                    checked++
                    when (res.status) {
                        ChannelHealthStates.ONLINE -> online++
                        ChannelHealthStates.TIMEOUT -> timeout++
                        ChannelHealthStates.UNREACHABLE, ChannelHealthStates.ERROR -> offline++
                    }
                    val chName = targets.firstOrNull { it.id == res.channelId }?.name.orEmpty()
                    _channelCheckProgress.value = ChannelCheckProgress(
                        isRunning = true,
                        scopeLabel = "Daily Full Channel Health Check",
                        checked = checked,
                        total = targets.size,
                        online = online,
                        timeout = timeout,
                        offline = offline,
                        lastChannelName = chName,
                    )
                }
                val deadTotal = results.count {
                    it.status == ChannelHealthStates.UNREACHABLE || it.status == ChannelHealthStates.ERROR
                }
                val onlineTotal = results.count { it.status == ChannelHealthStates.ONLINE }
                val timeoutTotal = results.count { it.status == ChannelHealthStates.TIMEOUT }
                appContext.dataStore.edit { prefs ->
                    prefs[IptvLastDailyHealthCheckAtKey] = System.currentTimeMillis()
                    prefs[IptvDailyCheckedCountKey] = results.size
                    prefs[IptvDailyOnlineCountKey] = onlineTotal
                    prefs[IptvDailyDeadCountKey] = deadTotal
                    prefs[IptvDailyTimeoutCountKey] = timeoutTotal
                    prefs[IptvDailyDeadAlertPendingKey] = deadTotal > 0
                }
                if (deadTotal > 0) {
                    IptvDailyHealthNotifier.postDeadChannelsNotification(
                        context = appContext,
                        deadCount = deadTotal,
                        onlineCount = onlineTotal,
                        totalChecked = results.size,
                    )
                    _statusBanner.value = "Daily check done: $deadTotal dead channels found ($onlineTotal online). Tap banner for next step."
                } else {
                    _statusBanner.value = "Daily check done: All $onlineTotal checked channels are healthy!"
                }
            } catch (_: CancellationException) {
                _statusBanner.value = "Health check stopped ($checked/${targets.size} checked)"
            } finally {
                _isProbingHealth.value = false
                _channelCheckProgress.value = _channelCheckProgress.value.copy(isRunning = false)
            }
        }
    }
}
