/**
 * Matrix Wave — Video & IPTV Module (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.video.data

import androidx.compose.runtime.Immutable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

object IptvSourceTypes {
    const val M3U_URL = "M3U_URL"
    const val M3U8_URL = "M3U8_URL"
    const val GIT_URL = "GIT_URL"
    const val LOCAL_FILE = "LOCAL_FILE"
}

object ChannelHealthStates {
    const val UNTESTED = "UNTESTED"
    const val ONLINE = "ONLINE"
    const val UNREACHABLE = "UNREACHABLE"
    const val TIMEOUT = "TIMEOUT"
    const val ERROR = "ERROR"
}

object VideoMediaTypes {
    const val LOCAL_VIDEO = "LOCAL_VIDEO"
    const val IPTV_CHANNEL = "IPTV_CHANNEL"
    const val NETWORK_URL = "NETWORK_URL"
}

@Immutable
@Entity(
    tableName = "iptv_playlists",
    indices = [Index(value = ["name"])],
)
data class IptvPlaylistEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val sourceUrl: String,
    val sourceType: String,
    val importedAt: Long = System.currentTimeMillis(),
    val lastSyncedAt: Long = System.currentTimeMillis(),
    val lastSyncStatus: String = "OK",
    val lastSyncError: String? = null,
    val autoSyncEnabled: Boolean = true,
    val syncIntervalHours: Int = 24,
    val channelCount: Int = 0,
    val validCount: Int = 0,
    val invalidCount: Int = 0,
)

@Immutable
@Entity(
    tableName = "iptv_channels",
    foreignKeys = [
        ForeignKey(
            entity = IptvPlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["playlistId"]),
        Index(value = ["groupTitle"]),
        Index(value = ["isFavorite"]),
        Index(value = ["name"]),
        Index(value = ["playlistId", "streamUrl"]),
        Index(value = ["stableKey"]),
        Index(value = ["persistentNumber"]),
    ],
)
data class IptvChannelEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val playlistId: String,
    val name: String,
    val streamUrl: String,
    val logoUrl: String? = null,
    val groupTitle: String = "General",
    val country: String? = null,
    val language: String? = null,
    val channelNumber: Int? = null,
    val tvgId: String? = null,
    val isLiveStream: Boolean = true,
    val isFavorite: Boolean = false,
    val customOrder: Int = 0,
    val addedAt: Long = System.currentTimeMillis(),
    // Real measured telemetry — NEVER fabricated; null / UNTESTED until actually measured
    val healthStatus: String = ChannelHealthStates.UNTESTED,
    val connectTimeMs: Long? = null,
    val startupTimeMs: Long? = null,
    val lastTestedAt: Long? = null,
    val lastPlayedAt: Long? = null,
    val successCount: Int = 0,
    val failureCount: Int = 0,
    // Observed playback metadata (populated only when ExoPlayer reports real tracks)
    val resolution: String? = null,
    val videoCodec: String? = null,
    val audioCodec: String? = null,
    val bitrateKbps: Int? = null,
    val epgTitle: String? = null,
    val epgNextTitle: String? = null,
    // V2 Dictionary-Based Persistent Channel Registry fields
    @ColumnInfo(defaultValue = "''") val stableKey: String = "",
    @ColumnInfo(defaultValue = "0") val persistentNumber: Int = 0,
    val favoriteOrder: Int? = null,
    @ColumnInfo(defaultValue = "1") val isEnabled: Boolean = true,
    @ColumnInfo(defaultValue = "0") val isMissing: Boolean = false,
    val missingSince: Long? = null,
    @ColumnInfo(defaultValue = "0") val lastUpdatedAt: Long = System.currentTimeMillis(),
    val httpHeadersJson: String? = null,
)

@Immutable
@Entity(
    tableName = "video_playback_history",
    indices = [Index(value = ["playedAt"])],
)
data class VideoPlaybackHistoryEntity(
    @PrimaryKey val mediaKey: String,
    val mediaType: String,
    val title: String,
    val uri: String,
    val subtitle: String? = null,
    val logoOrThumbUrl: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playedAt: Long = System.currentTimeMillis(),
    val isLive: Boolean = false,
    val channelId: String? = null,
)

@Immutable
@Entity(tableName = "local_video_favorites")
data class LocalVideoFavoriteEntity(
    @PrimaryKey val uri: String,
    val title: String,
    val addedAt: Long = System.currentTimeMillis(),
)

@Immutable
@Entity(tableName = "excluded_video_folders")
data class ExcludedVideoFolderEntity(
    @PrimaryKey val folderPath: String,
    val addedAt: Long = System.currentTimeMillis(),
)

@Immutable
@Entity(tableName = "local_video_playlists")
data class LocalVideoPlaylistEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Immutable
@Entity(
    tableName = "local_video_playlist_items",
    foreignKeys = [
        ForeignKey(
            entity = LocalVideoPlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["playlistId"])],
)
data class LocalVideoPlaylistItemEntity(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0L,
    val playlistId: String,
    val videoUri: String,
    val title: String,
    val position: Int = 0,
)

object VaultMediaTypes {
    const val VIDEO = "VIDEO"
    const val IPTV_CHANNEL = "IPTV_CHANNEL"
}

@Immutable
@Entity(
    tableName = "private_vault_items",
    indices = [
        Index(value = ["mediaType"]),
        Index(value = ["category"]),
        Index(value = ["uri"], unique = true),
        Index(value = ["channelId"]),
    ],
)
data class PrivateVaultItemEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val mediaType: String,
    val category: String,
    val title: String,
    val uri: String,
    val subtitle: String? = null,
    val thumbnailUrl: String? = null,
    val channelId: String? = null,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val isLive: Boolean = false,
    val isFavorite: Boolean = false,
    val addedAt: Long = System.currentTimeMillis(),
    val lastPlayedAt: Long? = null,
    // V2 Dictionary-Based Persistent Vault Management fields
    @ColumnInfo(defaultValue = "0") val itemNumber: Int = 0,
    @ColumnInfo(defaultValue = "0") val customOrder: Int = 0,
    val favoriteOrder: Int? = null,
    val notes: String? = null,
    @ColumnInfo(defaultValue = "0") val resumePositionMs: Long = 0L,
    val resolution: String? = null,
    val videoCodec: String? = null,
    val audioCodec: String? = null,
    val sourcePlaylistId: String? = null,
    val originalGroupTitle: String? = null,
    val contentHash: String? = null,
)

@Immutable
@Entity(
    tableName = "private_vault_categories",
    indices = [Index(value = ["mediaType"])],
)
data class PrivateVaultCategoryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val mediaType: String,
    val createdAt: Long = System.currentTimeMillis(),
)
