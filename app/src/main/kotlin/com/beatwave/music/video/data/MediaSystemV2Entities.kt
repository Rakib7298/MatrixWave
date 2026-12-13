/**
 * Matrix Wave Player — Advanced Media System V2 Database Entities (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.video.data

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

object DownloadTaskStatuses {
    const val QUEUED = "QUEUED"
    const val RUNNING = "RUNNING"
    const val PAUSED = "PAUSED"
    const val COMPLETED = "COMPLETED"
    const val FAILED = "FAILED"
    const val CANCELLED = "CANCELLED"
}

object DownloadSourceTypes {
    const val ONLINE_AUDIO = "ONLINE_AUDIO"
    const val LOCAL_COPY = "LOCAL_COPY"
    const val EXPORT_TRANSCODE = "EXPORT_TRANSCODE"
    const val REMOTE_MEDIA = "REMOTE_MEDIA"
}

object SubtitleSourceTypes {
    const val EMBEDDED = "EMBEDDED"
    const val LOCAL_SIDECAR = "LOCAL_SIDECAR"
    const val PROVIDER = "PROVIDER"
    const val AI_GENERATED = "AI_GENERATED"
    const val MANUAL_IMPORT = "MANUAL_IMPORT"
}

@Immutable
@Entity(
    tableName = "download_tasks",
    indices = [
        Index(value = ["mediaId"]),
        Index(value = ["status"]),
        Index(value = ["createdAt"]),
    ],
)
data class DownloadTaskEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val mediaId: String,
    val title: String,
    val artist: String = "",
    val sourceType: String = DownloadSourceTypes.ONLINE_AUDIO,
    val sourceUrl: String? = null,
    val format: String = "MP3",
    val bitrateKbps: Int = 320,
    val destinationUri: String? = null,
    val destinationPath: String = "Music / Matrix Wave",
    val status: String = DownloadTaskStatuses.QUEUED,
    val progress: Float = 0f,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val sha256Checksum: String? = null,
    val errorMessage: String? = null,
    val retryCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
)

@Immutable
@Entity(
    tableName = "download_history",
    indices = [
        Index(value = ["mediaId"]),
        Index(value = ["downloadedAt"]),
        Index(value = ["sha256Checksum"]),
    ],
)
data class DownloadHistoryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val mediaId: String,
    val title: String,
    val artist: String = "",
    val format: String = "MP3",
    val bitrateKbps: Int = 320,
    val filePath: String,
    val contentUri: String? = null,
    val fileSizeBytes: Long = 0L,
    val sha256Checksum: String? = null,
    val integrityVerified: Boolean = false,
    val downloadedAt: Long = System.currentTimeMillis(),
)

@Immutable
@Entity(
    tableName = "subtitle_tracks",
    indices = [
        Index(value = ["mediaKey"]),
        Index(value = ["languageCode"]),
    ],
)
data class SubtitleTrackEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val mediaKey: String,
    val languageCode: String,
    val languageLabel: String,
    val format: String = "SRT",
    val sourceType: String = SubtitleSourceTypes.LOCAL_SIDECAR,
    val providerName: String? = null,
    val localFilePath: String? = null,
    val isTranslated: Boolean = false,
    val originalTrackId: String? = null,
    val delayMs: Long = 0L,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Immutable
@Entity(
    tableName = "subtitle_cache",
    indices = [
        Index(value = ["mediaKey"]),
        Index(value = ["fileHash"]),
    ],
)
data class SubtitleCacheEntity(
    @PrimaryKey val cacheKey: String,
    val mediaKey: String,
    val providerName: String,
    val languageCode: String,
    val title: String,
    val format: String = "SRT",
    val rawContent: String,
    val fileHash: String? = null,
    val cachedAt: Long = System.currentTimeMillis(),
    val expiresAt: Long = System.currentTimeMillis() + 30L * 24 * 60 * 60 * 1000,
)

@Immutable
@Entity(
    tableName = "subtitle_translations",
    indices = [
        Index(value = ["mediaKey"]),
        Index(value = ["targetLanguage"]),
        Index(value = ["createdAt"]),
    ],
)
data class SubtitleTranslationEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val mediaKey: String,
    val sourceLanguage: String,
    val targetLanguage: String,
    val providerName: String,
    val modelName: String,
    val originalContent: String,
    val translatedContent: String,
    val cueCount: Int = 0,
    val estimatedTokens: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
)

@Immutable
@Entity(
    tableName = "media_metadata_cache",
    indices = [Index(value = ["mediaType"])],
)
data class MediaMetadataCacheEntity(
    @PrimaryKey val mediaKey: String,
    val mediaType: String,
    val container: String? = null,
    val videoCodec: String? = null,
    val audioCodec: String? = null,
    val bitrateBps: Int? = null,
    val sampleRateHz: Int? = null,
    val bitDepth: Int? = null,
    val channelCount: Int? = null,
    val width: Int? = null,
    val height: Int? = null,
    val frameRate: Float? = null,
    val durationMs: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis(),
)
