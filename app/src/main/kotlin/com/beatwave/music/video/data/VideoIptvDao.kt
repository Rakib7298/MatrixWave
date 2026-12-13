/**
 * Matrix Wave — Video & IPTV Module (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.video.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoIptvDao {

    // ===== IPTV Playlists =====

    @Query("SELECT * FROM iptv_playlists ORDER BY importedAt DESC")
    fun observePlaylists(): Flow<List<IptvPlaylistEntity>>

    @Query("SELECT * FROM iptv_playlists ORDER BY importedAt DESC")
    suspend fun getAllPlaylists(): List<IptvPlaylistEntity>

    @Query("SELECT * FROM iptv_playlists WHERE id = :playlistId LIMIT 1")
    suspend fun getPlaylistById(playlistId: String): IptvPlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylist(playlist: IptvPlaylistEntity)

    @Update
    suspend fun updatePlaylist(playlist: IptvPlaylistEntity)

    @Query("UPDATE iptv_playlists SET name = :name, sourceUrl = :sourceUrl WHERE id = :playlistId")
    suspend fun renameAndEditPlaylist(playlistId: String, name: String, sourceUrl: String)

    @Query("UPDATE iptv_playlists SET autoSyncEnabled = :enabled WHERE id = :playlistId")
    suspend fun setPlaylistAutoSync(playlistId: String, enabled: Boolean)

    @Query("DELETE FROM iptv_playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: String)

    // ===== IPTV Channels =====

    @Query("SELECT * FROM iptv_channels ORDER BY isFavorite DESC, COALESCE(favoriteOrder, 2147483647) ASC, customOrder ASC, persistentNumber ASC, name COLLATE NOCASE ASC")
    fun observeAllChannels(): Flow<List<IptvChannelEntity>>

    @Query("SELECT * FROM iptv_channels ORDER BY isFavorite DESC, COALESCE(favoriteOrder, 2147483647) ASC, customOrder ASC, persistentNumber ASC, name COLLATE NOCASE ASC")
    suspend fun getAllChannelsSnapshot(): List<IptvChannelEntity>

    @Query("SELECT * FROM iptv_channels WHERE playlistId = :playlistId ORDER BY isFavorite DESC, COALESCE(favoriteOrder, 2147483647) ASC, customOrder ASC, persistentNumber ASC, name COLLATE NOCASE ASC")
    fun observeChannelsForPlaylist(playlistId: String): Flow<List<IptvChannelEntity>>

    @Query("SELECT * FROM iptv_channels WHERE playlistId = :playlistId ORDER BY customOrder ASC, persistentNumber ASC")
    suspend fun getChannelsForPlaylist(playlistId: String): List<IptvChannelEntity>

    @Query("SELECT * FROM iptv_channels WHERE id = :channelId LIMIT 1")
    suspend fun getChannelById(channelId: String): IptvChannelEntity?

    @Query("SELECT * FROM iptv_channels WHERE isFavorite = 1 ORDER BY COALESCE(favoriteOrder, 2147483647) ASC, persistentNumber ASC, customOrder ASC, name COLLATE NOCASE ASC")
    fun observeFavoriteChannels(): Flow<List<IptvChannelEntity>>

    @Query("SELECT COALESCE(MAX(persistentNumber), 0) FROM iptv_channels")
    suspend fun getMaxPersistentChannelNumber(): Int

    @Query("SELECT COALESCE(MAX(customOrder), -1) FROM iptv_channels")
    suspend fun getMaxChannelCustomOrder(): Int

    @Query("SELECT COALESCE(MAX(favoriteOrder), -1) FROM iptv_channels WHERE isFavorite = 1")
    suspend fun getMaxChannelFavoriteOrder(): Int

    @Query("UPDATE iptv_channels SET favoriteOrder = :favoriteOrder WHERE id = :channelId")
    suspend fun setChannelFavoriteOrder(channelId: String, favoriteOrder: Int?)

    @Query("UPDATE iptv_channels SET isFavorite = :favorite, favoriteOrder = :favoriteOrder, lastUpdatedAt = :updatedAt WHERE id = :channelId")
    suspend fun setChannelFavoriteWithOrder(channelId: String, favorite: Boolean, favoriteOrder: Int?, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE iptv_channels SET persistentNumber = :number, channelNumber = :number, lastUpdatedAt = :updatedAt WHERE id = :channelId")
    suspend fun setChannelPersistentNumber(channelId: String, number: Int, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE iptv_channels SET isEnabled = :enabled, lastUpdatedAt = :updatedAt WHERE id = :channelId")
    suspend fun setChannelEnabled(channelId: String, enabled: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM iptv_channels WHERE isMissing = 1")
    suspend fun deleteAllMissingChannels()

    @Transaction
    suspend fun reorderFavoriteChannelsTransaction(orderedChannelIds: List<String>) {
        orderedChannelIds.forEachIndexed { index, id ->
            setChannelFavoriteOrder(id, index)
        }
    }

    @Transaction
    suspend fun reorderChannelsTransaction(orderedChannelIds: List<String>) {
        orderedChannelIds.forEachIndexed { index, id ->
            setChannelOrder(id, index)
        }
    }

    @Query("SELECT DISTINCT groupTitle FROM iptv_channels ORDER BY groupTitle COLLATE NOCASE ASC")
    fun observeChannelGroups(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChannels(channels: List<IptvChannelEntity>)

    @Query("DELETE FROM iptv_channels WHERE id = :channelId")
    suspend fun deleteChannel(channelId: String)

    @Query("DELETE FROM iptv_channels WHERE id IN (:channelIds)")
    suspend fun deleteChannelsByIds(channelIds: List<String>)

    @Query("UPDATE iptv_channels SET isFavorite = :favorite WHERE id = :channelId")
    suspend fun setChannelFavorite(channelId: String, favorite: Boolean)

    @Query("UPDATE iptv_channels SET customOrder = :order WHERE id = :channelId")
    suspend fun setChannelOrder(channelId: String, order: Int)

    @Query(
        """
        UPDATE iptv_channels
        SET healthStatus = :status,
            connectTimeMs = :connectMs,
            lastTestedAt = :testedAt,
            resolution = COALESCE(:resolution, resolution)
        WHERE id = :channelId
        """,
    )
    suspend fun updateChannelHealth(
        channelId: String,
        status: String,
        connectMs: Long?,
        testedAt: Long,
        resolution: String? = null,
    )

    @Query(
        """
        UPDATE iptv_channels
        SET lastPlayedAt = :playedAt,
            startupTimeMs = COALESCE(:startupMs, startupTimeMs),
            successCount = successCount + 1,
            healthStatus = 'ONLINE',
            resolution = COALESCE(:resolution, resolution),
            videoCodec = COALESCE(:videoCodec, videoCodec),
            audioCodec = COALESCE(:audioCodec, audioCodec),
            bitrateKbps = COALESCE(:bitrateKbps, bitrateKbps)
        WHERE id = :channelId
        """,
    )
    suspend fun recordChannelPlaybackSuccess(
        channelId: String,
        playedAt: Long,
        startupMs: Long?,
        resolution: String?,
        videoCodec: String?,
        audioCodec: String?,
        bitrateKbps: Int?,
    )

    @Query(
        """
        UPDATE iptv_channels
        SET failureCount = failureCount + 1,
            healthStatus = :status,
            lastTestedAt = :timestamp
        WHERE id = :channelId
        """,
    )
    suspend fun recordChannelPlaybackFailure(
        channelId: String,
        status: String,
        timestamp: Long,
    )

    @Query("SELECT COUNT(*) FROM iptv_channels WHERE playlistId = :playlistId")
    suspend fun countChannelsForPlaylist(playlistId: String): Int

    @Transaction
    suspend fun applyPlaylistSyncTransaction(
        updatedPlaylist: IptvPlaylistEntity,
        channelsToUpsert: List<IptvChannelEntity>,
        channelIdsToRemove: List<String>,
    ) {
        upsertPlaylist(updatedPlaylist)
        // Chunked inserts & deletes keep SQLite bind variable limits safe even for 20,000+ channels
        channelsToUpsert.chunked(400).forEach { batch -> upsertChannels(batch) }
        channelIdsToRemove.chunked(400).forEach { batch -> deleteChannelsByIds(batch) }
    }

    // ===== Playback History & Continue Watching =====

    @Query("SELECT * FROM video_playback_history ORDER BY playedAt DESC LIMIT 100")
    fun observeHistory(): Flow<List<VideoPlaybackHistoryEntity>>

    @Query("SELECT * FROM video_playback_history WHERE mediaKey = :mediaKey LIMIT 1")
    suspend fun getHistoryItem(mediaKey: String): VideoPlaybackHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(item: VideoPlaybackHistoryEntity)

    @Query("DELETE FROM video_playback_history WHERE mediaKey = :mediaKey")
    suspend fun deleteHistoryItem(mediaKey: String)

    @Query("DELETE FROM video_playback_history")
    suspend fun clearHistory()

    // ===== Local Video Favorites & Excluded Folders =====

    @Query("SELECT * FROM local_video_favorites ORDER BY addedAt DESC")
    fun observeLocalVideoFavorites(): Flow<List<LocalVideoFavoriteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addLocalVideoFavorite(entity: LocalVideoFavoriteEntity)

    @Query("DELETE FROM local_video_favorites WHERE uri = :uri")
    suspend fun removeLocalVideoFavorite(uri: String)

    @Query("SELECT * FROM excluded_video_folders ORDER BY folderPath ASC")
    fun observeExcludedFolders(): Flow<List<ExcludedVideoFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addExcludedFolder(entity: ExcludedVideoFolderEntity)

    @Query("DELETE FROM excluded_video_folders WHERE folderPath = :folderPath")
    suspend fun removeExcludedFolder(folderPath: String)

    // ===== Local Custom Video Playlists =====

    @Query("SELECT * FROM local_video_playlists ORDER BY createdAt DESC")
    fun observeLocalVideoPlaylists(): Flow<List<LocalVideoPlaylistEntity>>

    @Query("SELECT * FROM local_video_playlist_items WHERE playlistId = :playlistId ORDER BY position ASC")
    fun observeLocalVideoPlaylistItems(playlistId: String): Flow<List<LocalVideoPlaylistItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLocalVideoPlaylist(playlist: LocalVideoPlaylistEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLocalVideoPlaylistItem(item: LocalVideoPlaylistItemEntity)

    @Query("DELETE FROM local_video_playlists WHERE id = :playlistId")
    suspend fun deleteLocalVideoPlaylist(playlistId: String)

    // ===== Private Channel & Video Vault =====

    @Query("SELECT * FROM private_vault_items ORDER BY isFavorite DESC, COALESCE(favoriteOrder, 2147483647) ASC, customOrder ASC, itemNumber ASC, addedAt DESC")
    fun observeVaultItems(): Flow<List<PrivateVaultItemEntity>>

    @Query("SELECT * FROM private_vault_items ORDER BY isFavorite DESC, COALESCE(favoriteOrder, 2147483647) ASC, customOrder ASC, itemNumber ASC, addedAt DESC")
    suspend fun getAllVaultItemsSnapshot(): List<PrivateVaultItemEntity>

    @Query("SELECT * FROM private_vault_items WHERE uri = :uri LIMIT 1")
    suspend fun findVaultItemByUri(uri: String): PrivateVaultItemEntity?

    @Query("SELECT * FROM private_vault_items WHERE channelId = :channelId LIMIT 1")
    suspend fun findVaultItemByChannelId(channelId: String): PrivateVaultItemEntity?

    @Query("SELECT * FROM private_vault_items WHERE contentHash = :contentHash LIMIT 1")
    suspend fun findVaultItemByContentHash(contentHash: String): PrivateVaultItemEntity?

    @Query("SELECT COALESCE(MAX(itemNumber), 0) FROM private_vault_items")
    suspend fun getMaxVaultItemNumber(): Int

    @Query("SELECT COALESCE(MAX(customOrder), -1) FROM private_vault_items")
    suspend fun getMaxVaultCustomOrder(): Int

    @Query("SELECT COALESCE(MAX(favoriteOrder), -1) FROM private_vault_items WHERE isFavorite = 1")
    suspend fun getMaxVaultFavoriteOrder(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVaultItem(item: PrivateVaultItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVaultItems(items: List<PrivateVaultItemEntity>)

    @Query("DELETE FROM private_vault_items WHERE id = :itemId")
    suspend fun deleteVaultItem(itemId: String)

    @Query("DELETE FROM private_vault_items WHERE uri = :uri")
    suspend fun deleteVaultItemByUri(uri: String)

    @Query("UPDATE private_vault_items SET category = :category WHERE id = :itemId")
    suspend fun updateVaultItemCategory(itemId: String, category: String)

    @Query("UPDATE private_vault_items SET title = :title, notes = :notes WHERE id = :itemId")
    suspend fun updateVaultItemTitleAndNotes(itemId: String, title: String, notes: String?)

    @Query("UPDATE private_vault_items SET isFavorite = :favorite WHERE id = :itemId")
    suspend fun setVaultItemFavorite(itemId: String, favorite: Boolean)

    @Query("UPDATE private_vault_items SET isFavorite = :favorite, favoriteOrder = :favoriteOrder WHERE id = :itemId")
    suspend fun setVaultItemFavoriteWithOrder(itemId: String, favorite: Boolean, favoriteOrder: Int?)

    @Query("UPDATE private_vault_items SET customOrder = :customOrder WHERE id = :itemId")
    suspend fun setVaultItemOrder(itemId: String, customOrder: Int)

    @Query("UPDATE private_vault_items SET resumePositionMs = :positionMs, lastPlayedAt = :playedAt WHERE id = :itemId")
    suspend fun updateVaultItemResume(itemId: String, positionMs: Long, playedAt: Long)

    @Query("UPDATE private_vault_items SET lastPlayedAt = :playedAt WHERE id = :itemId")
    suspend fun touchVaultItemPlayed(itemId: String, playedAt: Long)

    @Query("UPDATE private_vault_items SET category = :fallbackCategory WHERE mediaType = :mediaType AND category = :oldCategory")
    suspend fun reassignVaultItemsCategory(mediaType: String, oldCategory: String, fallbackCategory: String)

    @Transaction
    suspend fun reorderVaultItemsTransaction(orderedItemIds: List<String>) {
        orderedItemIds.forEachIndexed { index, id ->
            setVaultItemOrder(id, index)
        }
    }

    @Query("SELECT * FROM private_vault_categories ORDER BY createdAt ASC")
    fun observeVaultCategories(): Flow<List<PrivateVaultCategoryEntity>>

    @Query("SELECT * FROM private_vault_categories ORDER BY createdAt ASC")
    suspend fun getAllVaultCategoriesSnapshot(): List<PrivateVaultCategoryEntity>

    @Query("SELECT * FROM private_vault_categories WHERE mediaType = :mediaType AND LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findVaultCategoryByName(mediaType: String, name: String): PrivateVaultCategoryEntity?

    @Query("UPDATE private_vault_categories SET name = :newName WHERE id = :categoryId")
    suspend fun renameVaultCategory(categoryId: String, newName: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVaultCategory(category: PrivateVaultCategoryEntity)

    @Query("DELETE FROM private_vault_categories WHERE id = :categoryId")
    suspend fun deleteVaultCategory(categoryId: String)
}
