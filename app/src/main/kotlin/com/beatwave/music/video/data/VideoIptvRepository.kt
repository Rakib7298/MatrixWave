/**
 * Matrix Wave — Video & IPTV Module (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.video.data

import com.beatwave.music.video.health.ChannelHealthMonitor
import com.beatwave.music.video.health.ChannelProbeResult
import com.beatwave.music.video.iptv.IptvPlaylistParser
import com.beatwave.music.video.sync.PlaylistSyncEngine
import kotlinx.coroutines.flow.Flow
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

data class SyncExecutionReport(
    val playlistName: String,
    val addedCount: Int,
    val updatedCount: Int,
    val removedCount: Int,
    val totalChannels: Int,
    val invalidSkipped: Int,
)

/**
 * Single source of truth for permanent IPTV playlists, channels, health metrics,
 * video playback history, local video favorites, excluded folders, and custom video playlists.
 */
@Singleton
class VideoIptvRepository @Inject constructor(
    private val dao: VideoIptvDao,
    private val syncEngine: PlaylistSyncEngine,
    private val healthMonitor: ChannelHealthMonitor,
) {
    val playlists: Flow<List<IptvPlaylistEntity>> = dao.observePlaylists()
    val allChannels: Flow<List<IptvChannelEntity>> = dao.observeAllChannels()
    val favoriteChannels: Flow<List<IptvChannelEntity>> = dao.observeFavoriteChannels()
    val channelGroups: Flow<List<String>> = dao.observeChannelGroups()
    val playbackHistory: Flow<List<VideoPlaybackHistoryEntity>> = dao.observeHistory()
    val localVideoFavorites: Flow<List<LocalVideoFavoriteEntity>> = dao.observeLocalVideoFavorites()
    val excludedVideoFolders: Flow<List<ExcludedVideoFolderEntity>> = dao.observeExcludedFolders()
    val localVideoPlaylists: Flow<List<LocalVideoPlaylistEntity>> = dao.observeLocalVideoPlaylists()
    val vaultItems: Flow<List<PrivateVaultItemEntity>> = dao.observeVaultItems()
    val vaultCategories: Flow<List<PrivateVaultCategoryEntity>> = dao.observeVaultCategories()

    suspend fun getAllChannelsSnapshot(): List<IptvChannelEntity> = dao.getAllChannelsSnapshot()

    fun observeChannelsForPlaylist(playlistId: String): Flow<List<IptvChannelEntity>> =
        dao.observeChannelsForPlaylist(playlistId)

    fun observeLocalPlaylistItems(playlistId: String): Flow<List<LocalVideoPlaylistItemEntity>> =
        dao.observeLocalVideoPlaylistItems(playlistId)

    suspend fun getPlaylistById(playlistId: String): IptvPlaylistEntity? = dao.getPlaylistById(playlistId)
    suspend fun getChannelById(channelId: String): IptvChannelEntity? = dao.getChannelById(channelId)
    suspend fun getHistoryItem(mediaKey: String): VideoPlaybackHistoryEntity? = dao.getHistoryItem(mediaKey)

    /**
     * Permanently saves a newly previewed & confirmed IPTV playlist and its channels.
     */
    suspend fun saveImportedPlaylist(
        name: String,
        sourceUrl: String,
        sourceType: String,
        report: IptvPlaylistParser.ParseReport,
        autoSyncEnabled: Boolean = sourceType != IptvSourceTypes.LOCAL_FILE,
    ): IptvPlaylistEntity {
        val now = System.currentTimeMillis()
        val playlist = IptvPlaylistEntity(
            name = name.trim().ifBlank { "IPTV Playlist" },
            sourceUrl = sourceUrl,
            sourceType = sourceType,
            importedAt = now,
            lastSyncedAt = now,
            lastSyncStatus = "OK",
            lastSyncError = null,
            autoSyncEnabled = autoSyncEnabled,
            channelCount = report.channels.size,
            validCount = report.channels.size,
            invalidCount = report.invalidEntryCount,
        )
        val entities = report.channels.mapIndexed { idx, ch ->
            IptvChannelEntity(
                playlistId = playlist.id,
                name = ch.name,
                streamUrl = ch.streamUrl,
                logoUrl = ch.logoUrl,
                groupTitle = ch.groupTitle,
                country = ch.country,
                language = ch.language,
                channelNumber = ch.channelNumber,
                tvgId = ch.tvgId,
                isLiveStream = ch.isLiveStream,
                customOrder = idx,
                addedAt = now,
            )
        }
        dao.applyPlaylistSyncTransaction(
            updatedPlaylist = playlist,
            channelsToUpsert = entities,
            channelIdsToRemove = emptyList(),
        )
        return playlist
    }

    /**
     * Safely refreshes a single remote playlist using smart diffing.
     * On any network/parse error, preserves all previously saved channels intact!
     */
    suspend fun syncPlaylist(playlistId: String): Result<SyncExecutionReport> {
        val playlist = dao.getPlaylistById(playlistId)
            ?: return Result.failure(IllegalArgumentException("Playlist not found."))

        if (playlist.sourceType == IptvSourceTypes.LOCAL_FILE ||
            (!playlist.sourceUrl.startsWith("http://", ignoreCase = true) &&
                !playlist.sourceUrl.startsWith("https://", ignoreCase = true))
        ) {
            return Result.failure(IllegalStateException("Local file playlists cannot auto-sync from a remote URL."))
        }

        val fetched = syncEngine.fetchAndPreviewUrl(playlist.sourceUrl, playlist.name)
        return fetched.fold(
            onSuccess = { preview ->
                val existing = dao.getChannelsForPlaylist(playlist.id)
                val diff = PlaylistSyncEngine.computeChannelDiff(
                    playlist = playlist,
                    existingChannels = existing,
                    parsedChannels = preview.report.channels,
                )
                val totalAfter = (existing.size - diff.removedCount + diff.addedCount).coerceAtLeast(diff.channelsToUpsert.size)
                val updatedPlaylist = playlist.copy(
                    sourceUrl = preview.resolvedUrl,
                    lastSyncedAt = System.currentTimeMillis(),
                    lastSyncStatus = "OK (+${diff.addedCount} / ~${diff.updatedCount} / -${diff.removedCount})",
                    lastSyncError = null,
                    channelCount = totalAfter,
                    validCount = preview.report.channels.size,
                    invalidCount = preview.report.invalidEntryCount,
                )
                dao.applyPlaylistSyncTransaction(
                    updatedPlaylist = updatedPlaylist,
                    channelsToUpsert = diff.channelsToUpsert,
                    channelIdsToRemove = diff.channelIdsToRemove,
                )
                Result.success(
                    SyncExecutionReport(
                        playlistName = playlist.name,
                        addedCount = diff.addedCount,
                        updatedCount = diff.updatedCount,
                        removedCount = diff.removedCount,
                        totalChannels = totalAfter,
                        invalidSkipped = preview.report.invalidEntryCount,
                    ),
                )
            },
            onFailure = { err ->
                // NEVER delete stored channels on a temporary sync failure!
                Timber.w(err, "Playlist sync failed for %s — preserving stored channels", playlist.name)
                dao.updatePlaylist(
                    playlist.copy(
                        lastSyncStatus = "FAILED",
                        lastSyncError = err.message ?: "Network or parse error",
                    ),
                )
                Result.failure(err)
            },
        )
    }

    suspend fun syncAllAutoEnabledPlaylists(): List<Result<SyncExecutionReport>> {
        val playlists = dao.getAllPlaylists().filter {
            it.autoSyncEnabled && it.sourceType != IptvSourceTypes.LOCAL_FILE
        }
        return playlists.map { syncPlaylist(it.id) }
    }

    suspend fun renameAndEditPlaylist(playlistId: String, name: String, sourceUrl: String) {
        dao.renameAndEditPlaylist(playlistId, name.trim(), sourceUrl.trim())
    }

    suspend fun setPlaylistAutoSync(playlistId: String, enabled: Boolean) {
        dao.setPlaylistAutoSync(playlistId, enabled)
    }

    suspend fun deletePlaylist(playlistId: String) {
        dao.deletePlaylist(playlistId)
    }

    suspend fun deleteChannel(channel: IptvChannelEntity) {
        dao.deleteChannel(channel.id)
        val remaining = dao.countChannelsForPlaylist(channel.playlistId)
        dao.getPlaylistById(channel.playlistId)?.let { pl ->
            dao.updatePlaylist(pl.copy(channelCount = remaining))
        }
    }

    suspend fun deleteChannelsBatch(channels: List<IptvChannelEntity>): Int {
        if (channels.isEmpty()) return 0
        val ids = channels.map { it.id }
        ids.chunked(400).forEach { batch -> dao.deleteChannelsByIds(batch) }
        channels.map { it.playlistId }.distinct().forEach { playlistId ->
            val remaining = dao.countChannelsForPlaylist(playlistId)
            dao.getPlaylistById(playlistId)?.let { pl ->
                dao.updatePlaylist(pl.copy(channelCount = remaining))
            }
        }
        return ids.size
    }

    suspend fun setChannelFavorite(channelId: String, favorite: Boolean) {
        dao.setChannelFavorite(channelId, favorite)
    }

    suspend fun reorderFavoriteChannels(orderedChannelIds: List<String>) {
        orderedChannelIds.forEachIndexed { index, id ->
            dao.setChannelOrder(id, index)
        }
    }

    suspend fun probeSingleChannel(channel: IptvChannelEntity): ChannelProbeResult {
        val result = healthMonitor.probeChannel(channel)
        dao.updateChannelHealth(
            channelId = result.channelId,
            status = result.status,
            connectMs = result.connectTimeMs,
            testedAt = result.testedAt,
            resolution = result.detectedResolution,
        )
        return result
    }

    suspend fun probeChannelsBatch(
        channels: List<IptvChannelEntity>,
        maxBatch: Int = Int.MAX_VALUE,
        onChannelChecked: (ChannelProbeResult) -> Unit = {},
    ): List<ChannelProbeResult> = healthMonitor.probeBatch(channels, maxBatch) { res ->
        dao.updateChannelHealth(
            channelId = res.channelId,
            status = res.status,
            connectMs = res.connectTimeMs,
            testedAt = res.testedAt,
            resolution = res.detectedResolution,
        )
        onChannelChecked(res)
    }

    suspend fun recordChannelPlaybackSuccess(
        channelId: String,
        startupMs: Long?,
        resolution: String?,
        videoCodec: String?,
        audioCodec: String?,
        bitrateKbps: Int?,
    ) {
        dao.recordChannelPlaybackSuccess(
            channelId = channelId,
            playedAt = System.currentTimeMillis(),
            startupMs = startupMs,
            resolution = resolution,
            videoCodec = videoCodec,
            audioCodec = audioCodec,
            bitrateKbps = bitrateKbps,
        )
    }

    suspend fun recordChannelPlaybackFailure(channelId: String, status: String = ChannelHealthStates.ERROR) {
        dao.recordChannelPlaybackFailure(
            channelId = channelId,
            status = status,
            timestamp = System.currentTimeMillis(),
        )
    }

    suspend fun savePlaybackProgress(entry: VideoPlaybackHistoryEntity) {
        dao.upsertHistory(entry)
    }

    suspend fun removeHistoryItem(mediaKey: String) = dao.deleteHistoryItem(mediaKey)

    suspend fun clearPlaybackHistory() = dao.clearHistory()

    suspend fun toggleLocalVideoFavorite(uri: String, title: String, currentlyFavorite: Boolean) {
        if (currentlyFavorite) {
            dao.removeLocalVideoFavorite(uri)
        } else {
            dao.addLocalVideoFavorite(LocalVideoFavoriteEntity(uri = uri, title = title))
        }
    }

    suspend fun excludeVideoFolder(folderPath: String) {
        dao.addExcludedFolder(ExcludedVideoFolderEntity(folderPath = folderPath))
    }

    suspend fun includeVideoFolder(folderPath: String) {
        dao.removeExcludedFolder(folderPath)
    }

    suspend fun createLocalVideoPlaylist(name: String): LocalVideoPlaylistEntity {
        val entity = LocalVideoPlaylistEntity(name = name.trim().ifBlank { "My Video Playlist" })
        dao.upsertLocalVideoPlaylist(entity)
        return entity
    }

    suspend fun addVideoToLocalPlaylist(playlistId: String, uri: String, title: String) {
        dao.insertLocalVideoPlaylistItem(
            LocalVideoPlaylistItemEntity(
                playlistId = playlistId,
                videoUri = uri,
                title = title,
            ),
        )
    }

    suspend fun deleteLocalVideoPlaylist(playlistId: String) {
        dao.deleteLocalVideoPlaylist(playlistId)
    }

    // ===== Private Channel & Video Vault =====

    suspend fun lockItemToVault(item: PrivateVaultItemEntity) {
        dao.upsertVaultItem(item)
        // Scrub public playback history entry for this URI/channel so it stays completely private
        dao.deleteHistoryItem(item.uri)
        item.channelId?.let { cid -> dao.deleteHistoryItem("iptv:$cid") }
    }

    suspend fun lockItemsToVault(items: List<PrivateVaultItemEntity>) {
        if (items.isEmpty()) return
        items.chunked(200).forEach { batch -> dao.upsertVaultItems(batch) }
        items.forEach { item ->
            dao.deleteHistoryItem(item.uri)
            item.channelId?.let { cid -> dao.deleteHistoryItem("iptv:$cid") }
        }
    }

    suspend fun unlockVaultItem(itemId: String) {
        dao.deleteVaultItem(itemId)
    }

    suspend fun updateVaultItemCategory(itemId: String, category: String) {
        dao.updateVaultItemCategory(itemId, category.trim().ifBlank { "Personal" })
    }

    suspend fun setVaultItemFavorite(itemId: String, favorite: Boolean) {
        dao.setVaultItemFavorite(itemId, favorite)
    }

    suspend fun touchVaultItemPlayed(itemId: String) {
        dao.touchVaultItemPlayed(itemId, System.currentTimeMillis())
    }

    suspend fun createVaultCategory(name: String, mediaType: String): PrivateVaultCategoryEntity {
        val entity = PrivateVaultCategoryEntity(
            name = name.trim().ifBlank { if (mediaType == VaultMediaTypes.IPTV_CHANNEL) "Private TV" else "Personal" },
            mediaType = mediaType,
        )
        dao.upsertVaultCategory(entity)
        return entity
    }

    suspend fun deleteVaultCategory(category: PrivateVaultCategoryEntity) {
        val fallback = if (category.mediaType == VaultMediaTypes.IPTV_CHANNEL) "Private TV" else "Personal"
        dao.reassignVaultItemsCategory(category.mediaType, category.name, fallback)
        dao.deleteVaultCategory(category.id)
    }
}
