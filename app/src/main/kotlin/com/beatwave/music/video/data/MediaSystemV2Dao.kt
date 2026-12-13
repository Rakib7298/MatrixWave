/**
 * Matrix Wave Player — Advanced Media System V2 DAO (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.video.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaSystemV2Dao {

    // ===== Download Tasks =====

    @Query("SELECT * FROM download_tasks ORDER BY createdAt DESC")
    fun observeDownloadTasks(): Flow<List<DownloadTaskEntity>>

    @Query("SELECT * FROM download_tasks WHERE status IN ('QUEUED', 'RUNNING', 'PAUSED') ORDER BY createdAt ASC")
    suspend fun getActiveDownloadTasks(): List<DownloadTaskEntity>

    @Query("SELECT * FROM download_tasks WHERE id = :taskId LIMIT 1")
    suspend fun getDownloadTask(taskId: String): DownloadTaskEntity?

    @Query("SELECT * FROM download_tasks WHERE mediaId = :mediaId AND format = :format AND bitrateKbps = :bitrateKbps AND status IN ('QUEUED', 'RUNNING', 'PAUSED') LIMIT 1")
    suspend fun findActiveDuplicateTask(mediaId: String, format: String, bitrateKbps: Int): DownloadTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownloadTask(task: DownloadTaskEntity)

    @Query(
        """
        UPDATE download_tasks
        SET status = :status,
            progress = :progress,
            bytesDownloaded = :bytesDownloaded,
            totalBytes = :totalBytes,
            speedBytesPerSec = :speedBytesPerSec,
            updatedAt = :updatedAt
        WHERE id = :taskId
        """,
    )
    suspend fun updateDownloadTaskProgress(
        taskId: String,
        status: String,
        progress: Float,
        bytesDownloaded: Long,
        totalBytes: Long,
        speedBytesPerSec: Long,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query("UPDATE download_tasks SET status = :status, errorMessage = :errorMessage, updatedAt = :updatedAt WHERE id = :taskId")
    suspend fun updateDownloadTaskStatus(
        taskId: String,
        status: String,
        errorMessage: String? = null,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query("DELETE FROM download_tasks WHERE id = :taskId")
    suspend fun deleteDownloadTask(taskId: String)

    @Query("DELETE FROM download_tasks WHERE status IN ('COMPLETED', 'CANCELLED', 'FAILED')")
    suspend fun clearFinishedDownloadTasks()

    // ===== Download History =====

    @Query("SELECT * FROM download_history ORDER BY downloadedAt DESC LIMIT 500")
    fun observeDownloadHistory(): Flow<List<DownloadHistoryEntity>>

    @Query("SELECT * FROM download_history WHERE mediaId = :mediaId AND format = :format AND bitrateKbps = :bitrateKbps ORDER BY downloadedAt DESC LIMIT 1")
    suspend fun findDownloadHistoryDuplicate(mediaId: String, format: String, bitrateKbps: Int): DownloadHistoryEntity?

    @Query("SELECT * FROM download_history WHERE mediaId = :mediaId ORDER BY downloadedAt DESC")
    suspend fun getDownloadHistoryForMedia(mediaId: String): List<DownloadHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownloadHistory(entry: DownloadHistoryEntity)

    @Query("DELETE FROM download_history WHERE id = :entryId")
    suspend fun deleteDownloadHistory(entryId: String)

    @Query("DELETE FROM download_history")
    suspend fun clearDownloadHistory()

    // ===== Subtitle Tracks =====

    @Query("SELECT * FROM subtitle_tracks WHERE mediaKey = :mediaKey ORDER BY isDefault DESC, updatedAt DESC")
    fun observeSubtitleTracks(mediaKey: String): Flow<List<SubtitleTrackEntity>>

    @Query("SELECT * FROM subtitle_tracks WHERE mediaKey = :mediaKey ORDER BY isDefault DESC, updatedAt DESC")
    suspend fun getSubtitleTracks(mediaKey: String): List<SubtitleTrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubtitleTrack(track: SubtitleTrackEntity)

    @Query("UPDATE subtitle_tracks SET delayMs = :delayMs, updatedAt = :updatedAt WHERE id = :trackId")
    suspend fun updateSubtitleDelay(trackId: String, delayMs: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM subtitle_tracks WHERE id = :trackId")
    suspend fun deleteSubtitleTrack(trackId: String)

    // ===== Subtitle Cache =====

    @Query("SELECT * FROM subtitle_cache WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun getSubtitleCache(cacheKey: String): SubtitleCacheEntity?

    @Query("SELECT * FROM subtitle_cache WHERE mediaKey = :mediaKey ORDER BY cachedAt DESC")
    suspend fun getSubtitleCachesForMedia(mediaKey: String): List<SubtitleCacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubtitleCache(cache: SubtitleCacheEntity)

    @Query("DELETE FROM subtitle_cache WHERE expiresAt < :now")
    suspend fun purgeExpiredSubtitleCache(now: Long = System.currentTimeMillis())

    // ===== Subtitle Translations & AI Usage History =====

    @Query("SELECT * FROM subtitle_translations WHERE mediaKey = :mediaKey AND targetLanguage = :targetLanguage ORDER BY createdAt DESC LIMIT 1")
    suspend fun findCachedTranslation(mediaKey: String, targetLanguage: String): SubtitleTranslationEntity?

    @Query("SELECT * FROM subtitle_translations ORDER BY createdAt DESC LIMIT 100")
    fun observeTranslationHistory(): Flow<List<SubtitleTranslationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubtitleTranslation(translation: SubtitleTranslationEntity)

    @Query("DELETE FROM subtitle_translations WHERE id = :id")
    suspend fun deleteSubtitleTranslation(id: String)

    @Query("SELECT COALESCE(SUM(estimatedTokens), 0) FROM subtitle_translations")
    suspend fun getTotalTranslationTokens(): Long

    @Query("SELECT COUNT(*) FROM subtitle_translations")
    suspend fun getTotalTranslationRequests(): Int

    // ===== Media Metadata Cache =====

    @Query("SELECT * FROM media_metadata_cache WHERE mediaKey = :mediaKey LIMIT 1")
    suspend fun getMediaMetadataCache(mediaKey: String): MediaMetadataCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMediaMetadataCache(meta: MediaMetadataCacheEntity)
}
