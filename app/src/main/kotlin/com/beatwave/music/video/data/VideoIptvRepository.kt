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
        val existingChannels = dao.getAllChannelsSnapshot()
        val usedNumbers = existingChannels.mapNotNull {
            it.persistentNumber.takeIf { n -> n > 0 } ?: it.channelNumber?.takeIf { n -> n > 0 }
        }.toHashSet()
        var nextNum = (usedNumbers.maxOrNull() ?: 0) + 1
        var nextOrder = dao.getMaxChannelCustomOrder() + 1

        val entities = report.channels.map { ch ->
            val assignedNum = if (ch.channelNumber != null && ch.channelNumber > 0 && usedNumbers.add(ch.channelNumber)) {
                ch.channelNumber
            } else {
                while (usedNumbers.contains(nextNum)) nextNum++
                usedNumbers.add(nextNum)
                nextNum++
            }
            val stableKey = PlaylistSyncEngine.buildStableChannelKey(
                tvgId = ch.tvgId,
                name = ch.name,
                groupTitle = ch.groupTitle,
                streamUrl = ch.streamUrl,
            )
            IptvChannelEntity(
                playlistId = playlist.id,
                name = ch.name,
                streamUrl = ch.streamUrl,
                logoUrl = ch.logoUrl,
                groupTitle = ch.groupTitle,
                country = ch.country,
                language = ch.language,
                channelNumber = assignedNum,
                tvgId = ch.tvgId,
                isLiveStream = ch.isLiveStream,
                customOrder = nextOrder++,
                addedAt = now,
                stableKey = stableKey,
                persistentNumber = assignedNum,
                favoriteOrder = null,
                isEnabled = true,
                isMissing = false,
                missingSince = null,
                lastUpdatedAt = now,
                httpHeadersJson = com.beatwave.music.video.engine.UniversalVideoPlayerFactory.encodeHeadersJson(ch.httpHeaders),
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
                val globalMaxNum = dao.getMaxPersistentChannelNumber()
                val globalMaxOrder = dao.getMaxChannelCustomOrder()
                val diff = PlaylistSyncEngine.computeChannelDiff(
                    playlist = playlist,
                    existingChannels = existing,
                    parsedChannels = preview.report.channels,
                    globalMaxPersistentNumber = globalMaxNum,
                    globalMaxCustomOrder = globalMaxOrder,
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
        val favOrder = if (favorite) dao.getMaxChannelFavoriteOrder() + 1 else null
        dao.setChannelFavoriteWithOrder(channelId, favorite, favOrder)
    }

    suspend fun reorderFavoriteChannels(orderedChannelIds: List<String>) {
        dao.reorderFavoriteChannelsTransaction(orderedChannelIds)
    }

    suspend fun reorderChannels(orderedChannelIds: List<String>) {
        dao.reorderChannelsTransaction(orderedChannelIds)
    }

    suspend fun setChannelPersistentNumber(channelId: String, number: Int) {
        if (number > 0) dao.setChannelPersistentNumber(channelId, number)
    }

    suspend fun setChannelEnabled(channelId: String, enabled: Boolean) {
        dao.setChannelEnabled(channelId, enabled)
    }

    suspend fun deleteAllMissingChannels() {
        dao.deleteAllMissingChannels()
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

    // ===== Private Channel & Video Vault (Dictionary-Based + Device Lock) =====

    suspend fun findVaultDuplicate(
        uri: String,
        channelId: String? = null,
        contentHash: String? = null,
    ): PrivateVaultItemEntity? {
        dao.findVaultItemByUri(uri)?.let { return it }
        if (!channelId.isNullOrBlank()) dao.findVaultItemByChannelId(channelId)?.let { return it }
        if (!contentHash.isNullOrBlank()) dao.findVaultItemByContentHash(contentHash)?.let { return it }
        return null
    }

    suspend fun lockItemToVault(item: PrivateVaultItemEntity): Boolean {
        val dup = findVaultDuplicate(item.uri, item.channelId, item.contentHash)
        if (dup != null) return false
        val nextNum = dao.getMaxVaultItemNumber() + 1
        val nextOrder = dao.getMaxVaultCustomOrder() + 1
        val nextFavOrder = if (item.isFavorite) dao.getMaxVaultFavoriteOrder() + 1 else null
        dao.upsertVaultItem(
            item.copy(
                itemNumber = if (item.itemNumber > 0) item.itemNumber else nextNum,
                customOrder = nextOrder,
                favoriteOrder = nextFavOrder,
            ),
        )
        // Scrub public playback history entry for this URI/channel so it stays completely private
        dao.deleteHistoryItem(item.uri)
        item.channelId?.let { cid -> dao.deleteHistoryItem("iptv:$cid") }
        return true
    }

    suspend fun lockItemsToVault(items: List<PrivateVaultItemEntity>): Int {
        if (items.isEmpty()) return 0
        var nextNum = dao.getMaxVaultItemNumber() + 1
        var nextOrder = dao.getMaxVaultCustomOrder() + 1
        var nextFav = dao.getMaxVaultFavoriteOrder() + 1
        val toInsert = mutableListOf<PrivateVaultItemEntity>()
        for (item in items) {
            if (findVaultDuplicate(item.uri, item.channelId, item.contentHash) != null) continue
            toInsert.add(
                item.copy(
                    itemNumber = if (item.itemNumber > 0) item.itemNumber else nextNum++,
                    customOrder = nextOrder++,
                    favoriteOrder = if (item.isFavorite) nextFav++ else null,
                ),
            )
        }
        if (toInsert.isEmpty()) return 0
        toInsert.chunked(200).forEach { batch -> dao.upsertVaultItems(batch) }
        toInsert.forEach { item ->
            dao.deleteHistoryItem(item.uri)
            item.channelId?.let { cid -> dao.deleteHistoryItem("iptv:$cid") }
        }
        return toInsert.size
    }

    suspend fun unlockVaultItem(itemId: String) {
        dao.deleteVaultItem(itemId)
    }

    suspend fun updateVaultItemCategory(itemId: String, category: String) {
        dao.updateVaultItemCategory(itemId, category.trim().ifBlank { "Personal" })
    }

    suspend fun renameVaultItem(itemId: String, newTitle: String, notes: String? = null) {
        val clean = newTitle.trim()
        if (clean.isNotEmpty()) {
            dao.updateVaultItemTitleAndNotes(itemId, clean, notes?.trim()?.takeIf { it.isNotEmpty() })
        }
    }

    suspend fun setVaultItemFavorite(itemId: String, favorite: Boolean) {
        val favOrder = if (favorite) dao.getMaxVaultFavoriteOrder() + 1 else null
        dao.setVaultItemFavoriteWithOrder(itemId, favorite, favOrder)
    }

    suspend fun reorderVaultItems(orderedItemIds: List<String>) {
        dao.reorderVaultItemsTransaction(orderedItemIds)
    }

    suspend fun touchVaultItemPlayed(itemId: String) {
        dao.touchVaultItemPlayed(itemId, System.currentTimeMillis())
    }

    suspend fun updateVaultItemResume(itemId: String, positionMs: Long) {
        dao.updateVaultItemResume(itemId, positionMs.coerceAtLeast(0L), System.currentTimeMillis())
    }

    suspend fun createVaultCategory(name: String, mediaType: String): PrivateVaultCategoryEntity {
        val clean = name.trim().ifBlank { if (mediaType == VaultMediaTypes.IPTV_CHANNEL) "Private TV" else "Personal" }
        dao.findVaultCategoryByName(mediaType, clean)?.let { return it }
        val entity = PrivateVaultCategoryEntity(
            name = clean,
            mediaType = mediaType,
        )
        dao.upsertVaultCategory(entity)
        return entity
    }

    suspend fun renameVaultCategory(category: PrivateVaultCategoryEntity, newName: String) {
        val clean = newName.trim()
        if (clean.isBlank() || clean.equals(category.name, ignoreCase = true)) return
        dao.renameVaultCategory(category.id, clean)
        dao.reassignVaultItemsCategory(category.mediaType, category.name, clean)
    }

    suspend fun deleteVaultCategory(category: PrivateVaultCategoryEntity) {
        val fallback = if (category.mediaType == VaultMediaTypes.IPTV_CHANNEL) "Private TV" else "Personal"
        dao.reassignVaultItemsCategory(category.mediaType, category.name, fallback)
        dao.deleteVaultCategory(category.id)
    }

    suspend fun exportVaultMetadataJson(): String {
        val items = dao.getAllVaultItemsSnapshot()
        val categories = dao.getAllVaultCategoriesSnapshot()
        val root = org.json.JSONObject()
        root.put("version", 2)
        root.put("exportedAt", System.currentTimeMillis())
        val catArr = org.json.JSONArray()
        categories.forEach { cat ->
            catArr.put(
                org.json.JSONObject().apply {
                    put("id", cat.id)
                    put("name", cat.name)
                    put("mediaType", cat.mediaType)
                    put("createdAt", cat.createdAt)
                },
            )
        }
        root.put("categories", catArr)
        val itemArr = org.json.JSONArray()
        items.forEach { item ->
            itemArr.put(
                org.json.JSONObject().apply {
                    put("id", item.id)
                    put("mediaType", item.mediaType)
                    put("category", item.category)
                    put("title", item.title)
                    put("uri", item.uri)
                    put("subtitle", item.subtitle)
                    put("thumbnailUrl", item.thumbnailUrl)
                    put("channelId", item.channelId)
                    put("durationMs", item.durationMs)
                    put("sizeBytes", item.sizeBytes)
                    put("isLive", item.isLive)
                    put("isFavorite", item.isFavorite)
                    put("itemNumber", item.itemNumber)
                    put("customOrder", item.customOrder)
                    put("notes", item.notes)
                },
            )
        }
        root.put("items", itemArr)
        return root.toString(2)
    }

    suspend fun importVaultMetadataJson(rawJson: String): Int {
        val root = org.json.JSONObject(rawJson)
        val catArr = root.optJSONArray("categories")
        if (catArr != null) {
            for (i in 0 until catArr.length()) {
                val o = catArr.optJSONObject(i) ?: continue
                val name = o.optString("name").trim()
                val mediaType = o.optString("mediaType", VaultMediaTypes.VIDEO)
                if (name.isNotEmpty()) createVaultCategory(name, mediaType)
            }
        }
        val itemArr = root.optJSONArray("items") ?: return 0
        val parsed = mutableListOf<PrivateVaultItemEntity>()
        for (i in 0 until itemArr.length()) {
            val o = itemArr.optJSONObject(i) ?: continue
            val uri = o.optString("uri").trim()
            val title = o.optString("title").trim()
            if (uri.isEmpty() || title.isEmpty()) continue
            parsed.add(
                PrivateVaultItemEntity(
                    id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                    mediaType = o.optString("mediaType", VaultMediaTypes.VIDEO),
                    category = o.optString("category", "Personal"),
                    title = title,
                    uri = uri,
                    subtitle = o.optString("subtitle").takeIf { it.isNotBlank() && it != "null" },
                    thumbnailUrl = o.optString("thumbnailUrl").takeIf { it.isNotBlank() && it != "null" },
                    channelId = o.optString("channelId").takeIf { it.isNotBlank() && it != "null" },
                    durationMs = o.optLong("durationMs", 0L),
                    sizeBytes = o.optLong("sizeBytes", 0L),
                    isLive = o.optBoolean("isLive", false),
                    isFavorite = o.optBoolean("isFavorite", false),
                    itemNumber = o.optInt("itemNumber", 0),
                    customOrder = o.optInt("customOrder", 0),
                    notes = o.optString("notes").takeIf { it.isNotBlank() && it != "null" },
                ),
            )
        }
        return lockItemsToVault(parsed)
    }
}
