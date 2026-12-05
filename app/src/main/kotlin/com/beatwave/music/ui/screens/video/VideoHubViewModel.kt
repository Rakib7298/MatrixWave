/**
 * Matrix Wave — Video & IPTV Module (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.screens.video

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.beatwave.music.video.PlayableVideoEntry
import com.beatwave.music.video.VideoSessionHolder
import com.beatwave.music.video.data.ChannelHealthStates
import com.beatwave.music.video.data.IptvChannelEntity
import com.beatwave.music.video.data.IptvPlaylistEntity
import com.beatwave.music.video.data.IptvSourceTypes
import com.beatwave.music.video.data.SyncExecutionReport
import com.beatwave.music.video.data.VideoIptvRepository
import com.beatwave.music.video.data.VideoPlaybackHistoryEntity
import com.beatwave.music.video.health.ChannelRanking
import com.beatwave.music.video.health.ChannelSortMode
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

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

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _channelSortMode = MutableStateFlow(ChannelSortMode.BEST_CONNECTION)
    val channelSortMode: StateFlow<ChannelSortMode> = _channelSortMode.asStateFlow()

    private val _selectedGroup = MutableStateFlow<String?>(null)
    val selectedGroup: StateFlow<String?> = _selectedGroup.asStateFlow()

    private val _selectedPlaylistId = MutableStateFlow<String?>(null)
    val selectedPlaylistId: StateFlow<String?> = _selectedPlaylistId.asStateFlow()

    private val _availabilityFilter = MutableStateFlow("ALL") // ALL, ONLINE, FAVORITES
    val availabilityFilter: StateFlow<String> = _availabilityFilter.asStateFlow()

    private val _isProbingHealth = MutableStateFlow(false)
    val isProbingHealth: StateFlow<Boolean> = _isProbingHealth.asStateFlow()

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

    val sortedFilteredLocalVideos: StateFlow<List<LocalVideoItem>> = combine(
        _localVideos,
        _localSortMode,
        _searchQuery,
    ) { videos, sortMode, q ->
        val filtered = if (q.isBlank()) videos else videos.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.folderName.contains(q, ignoreCase = true) ||
                it.displayName.contains(q, ignoreCase = true)
        }
        LocalVideoScanner.sortVideos(filtered, sortMode)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val localFolders: StateFlow<List<LocalVideoFolder>> = _localVideos
        .combine(MutableStateFlow(Unit)) { list, _ -> LocalVideoScanner.groupByFolders(list) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val duplicateGroups: StateFlow<List<DuplicateVideoGroup>> = _localVideos
        .combine(MutableStateFlow(Unit)) { list, _ -> LocalVideoScanner.detectDuplicates(list) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredSortedChannels: StateFlow<List<IptvChannelEntity>> = combine(
        allChannels,
        _searchQuery,
        _selectedGroup,
        _selectedPlaylistId,
        combine(_availabilityFilter, _channelSortMode) { a, s -> a to s },
    ) { channels, query, group, playlistId, (avail, sortMode) ->
        var list = channels
        if (playlistId != null) {
            list = list.filter { it.playlistId == playlistId }
        }
        if (group != null) {
            list = list.filter { it.groupTitle.equals(group, ignoreCase = true) }
        }
        when (avail) {
            "ONLINE" -> list = list.filter { it.healthStatus == ChannelHealthStates.ONLINE }
            "FAVORITES" -> list = list.filter { it.isFavorite }
        }
        if (query.isNotBlank()) {
            list = list.filter {
                it.name.contains(query, ignoreCase = true) ||
                    it.groupTitle.contains(query, ignoreCase = true) ||
                    (it.country?.contains(query, ignoreCase = true) == true) ||
                    (it.language?.contains(query, ignoreCase = true) == true)
            }
        }
        ChannelRanking.sort(list, sortMode)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var probeJob: Job? = null

    init {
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

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun setChannelSortMode(mode: ChannelSortMode) {
        _channelSortMode.value = mode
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
            val detail = res.connectTimeMs?.let { " (${it} ms connect)" }.orEmpty()
            _statusBanner.value = "${channel.name}: ${res.status}$detail"
        }
    }

    fun probeVisibleChannelsBatch() {
        if (_isProbingHealth.value) {
            probeJob?.cancel()
            _isProbingHealth.value = false
            return
        }
        val targets = filteredSortedChannels.value.take(25)
        if (targets.isEmpty()) return
        probeJob = viewModelScope.launch {
            _isProbingHealth.value = true
            val results = repository.probeChannelsBatch(targets, maxBatch = 25)
            val online = results.count { it.status == ChannelHealthStates.ONLINE }
            _isProbingHealth.value = false
            _statusBanner.value = "Health check: $online/${results.size} reachable (HTTP connect verified)"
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
}
