/**
 * Matrix Wave Player — Video, IPTV, Download & AI Subtitle Database (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.video.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Dedicated permanent Room database for Matrix Wave Player's Video, IPTV,
 * Vault, Download Manager, Subtitle, and Metadata Cache subsystems.
 * Kept isolated from `song.db` (MusicDatabase v37) so existing music records
 * and migrations are 100% preserved.
 */
@Database(
    entities = [
        IptvPlaylistEntity::class,
        IptvChannelEntity::class,
        VideoPlaybackHistoryEntity::class,
        LocalVideoFavoriteEntity::class,
        ExcludedVideoFolderEntity::class,
        LocalVideoPlaylistEntity::class,
        LocalVideoPlaylistItemEntity::class,
        PrivateVaultItemEntity::class,
        PrivateVaultCategoryEntity::class,
        DownloadTaskEntity::class,
        DownloadHistoryEntity::class,
        SubtitleTrackEntity::class,
        SubtitleCacheEntity::class,
        SubtitleTranslationEntity::class,
        MediaMetadataCacheEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class VideoIptvDatabase : RoomDatabase() {
    abstract fun videoIptvDao(): VideoIptvDao
    abstract fun mediaSystemV2Dao(): MediaSystemV2Dao

    companion object {
        const val DB_NAME = "video_iptv.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `private_vault_items` (
                        `id` TEXT NOT NULL,
                        `mediaType` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `uri` TEXT NOT NULL,
                        `subtitle` TEXT,
                        `thumbnailUrl` TEXT,
                        `channelId` TEXT,
                        `durationMs` INTEGER NOT NULL,
                        `sizeBytes` INTEGER NOT NULL,
                        `isLive` INTEGER NOT NULL,
                        `isFavorite` INTEGER NOT NULL,
                        `addedAt` INTEGER NOT NULL,
                        `lastPlayedAt` INTEGER,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_private_vault_items_mediaType` ON `private_vault_items` (`mediaType`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_private_vault_items_category` ON `private_vault_items` (`category`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_private_vault_items_uri` ON `private_vault_items` (`uri`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_private_vault_items_channelId` ON `private_vault_items` (`channelId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `private_vault_categories` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `mediaType` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_private_vault_categories_mediaType` ON `private_vault_categories` (`mediaType`)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Upgrade iptv_channels with dictionary-based persistent registry columns
                db.execSQL("ALTER TABLE `iptv_channels` ADD COLUMN `stableKey` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `iptv_channels` ADD COLUMN `persistentNumber` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `iptv_channels` ADD COLUMN `favoriteOrder` INTEGER")
                db.execSQL("ALTER TABLE `iptv_channels` ADD COLUMN `isEnabled` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `iptv_channels` ADD COLUMN `isMissing` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `iptv_channels` ADD COLUMN `missingSince` INTEGER")
                db.execSQL("ALTER TABLE `iptv_channels` ADD COLUMN `lastUpdatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `iptv_channels` ADD COLUMN `httpHeadersJson` TEXT")

                db.execSQL("CREATE INDEX IF NOT EXISTS `index_iptv_channels_stableKey` ON `iptv_channels` (`stableKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_iptv_channels_persistentNumber` ON `iptv_channels` (`persistentNumber`)")

                // Backfill persistentNumber, stableKey, favoriteOrder, and lastUpdatedAt without losing any existing row
                val channelCursor = db.query(
                    "SELECT id, tvgId, name, groupTitle, streamUrl, channelNumber, isFavorite, addedAt FROM iptv_channels ORDER BY customOrder ASC, addedAt ASC, name COLLATE NOCASE ASC",
                )
                var nextChannelNum = 1
                var nextFavOrder = 0
                val usedNumbers = HashSet<Int>()
                val channelUpdates = ArrayList<Array<Any?>>()
                channelCursor.use { c ->
                    while (c.moveToNext()) {
                        val id = c.getString(0)
                        val tvgId = if (c.isNull(1)) null else c.getString(1)
                        val name = c.getString(2)
                        val groupTitle = c.getString(3)
                        val streamUrl = c.getString(4)
                        val existingNum = if (c.isNull(5)) null else c.getInt(5)
                        val isFav = c.getInt(6) != 0
                        val addedAt = c.getLong(7)

                        val assignedNum = if (existingNum != null && existingNum > 0 && usedNumbers.add(existingNum)) {
                            existingNum
                        } else {
                            while (usedNumbers.contains(nextChannelNum)) nextChannelNum++
                            usedNumbers.add(nextChannelNum)
                            nextChannelNum++
                        }
                        val stableKey = when {
                            !tvgId.isNullOrBlank() -> "tvg:${tvgId.trim().lowercase()}"
                            name.isNotBlank() -> "name:${name.trim().lowercase()}|${groupTitle.trim().lowercase()}"
                            else -> "url:${streamUrl.trim().lowercase()}"
                        }
                        val favOrd: Int? = if (isFav) nextFavOrder++ else null
                        channelUpdates.add(arrayOf(stableKey, assignedNum, assignedNum, favOrd, addedAt, id))
                    }
                }
                for (args in channelUpdates) {
                    db.execSQL(
                        "UPDATE `iptv_channels` SET `stableKey` = ?, `persistentNumber` = ?, `channelNumber` = ?, `favoriteOrder` = ?, `lastUpdatedAt` = ? WHERE `id` = ?",
                        args,
                    )
                }

                // 2. Upgrade private_vault_items with dictionary-based vault columns
                db.execSQL("ALTER TABLE `private_vault_items` ADD COLUMN `itemNumber` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `private_vault_items` ADD COLUMN `customOrder` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `private_vault_items` ADD COLUMN `favoriteOrder` INTEGER")
                db.execSQL("ALTER TABLE `private_vault_items` ADD COLUMN `notes` TEXT")
                db.execSQL("ALTER TABLE `private_vault_items` ADD COLUMN `resumePositionMs` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `private_vault_items` ADD COLUMN `resolution` TEXT")
                db.execSQL("ALTER TABLE `private_vault_items` ADD COLUMN `videoCodec` TEXT")
                db.execSQL("ALTER TABLE `private_vault_items` ADD COLUMN `audioCodec` TEXT")
                db.execSQL("ALTER TABLE `private_vault_items` ADD COLUMN `sourcePlaylistId` TEXT")
                db.execSQL("ALTER TABLE `private_vault_items` ADD COLUMN `originalGroupTitle` TEXT")
                db.execSQL("ALTER TABLE `private_vault_items` ADD COLUMN `contentHash` TEXT")

                // Backfill itemNumber, customOrder, and favoriteOrder for existing vault records
                val vaultCursor = db.query("SELECT id, isFavorite FROM private_vault_items ORDER BY addedAt ASC")
                var vaultIdx = 0
                var vaultFavIdx = 0
                val vaultUpdates = ArrayList<Array<Any?>>()
                vaultCursor.use { c ->
                    while (c.moveToNext()) {
                        val id = c.getString(0)
                        val isFav = c.getInt(1) != 0
                        val itemNum = vaultIdx + 1
                        val favOrd: Int? = if (isFav) vaultFavIdx++ else null
                        vaultUpdates.add(arrayOf(itemNum, vaultIdx, favOrd, id))
                        vaultIdx++
                    }
                }
                for (args in vaultUpdates) {
                    db.execSQL(
                        "UPDATE `private_vault_items` SET `itemNumber` = ?, `customOrder` = ?, `favoriteOrder` = ? WHERE `id` = ?",
                        args,
                    )
                }

                // 3. Create download_tasks
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `download_tasks` (
                        `id` TEXT NOT NULL,
                        `mediaId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `sourceType` TEXT NOT NULL,
                        `sourceUrl` TEXT,
                        `format` TEXT NOT NULL,
                        `bitrateKbps` INTEGER NOT NULL,
                        `destinationUri` TEXT,
                        `destinationPath` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `progress` REAL NOT NULL,
                        `bytesDownloaded` INTEGER NOT NULL,
                        `totalBytes` INTEGER NOT NULL,
                        `speedBytesPerSec` INTEGER NOT NULL,
                        `sha256Checksum` TEXT,
                        `errorMessage` TEXT,
                        `retryCount` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `completedAt` INTEGER,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_download_tasks_mediaId` ON `download_tasks` (`mediaId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_download_tasks_status` ON `download_tasks` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_download_tasks_createdAt` ON `download_tasks` (`createdAt`)")

                // 4. Create download_history
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `download_history` (
                        `id` TEXT NOT NULL,
                        `mediaId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `artist` TEXT NOT NULL,
                        `format` TEXT NOT NULL,
                        `bitrateKbps` INTEGER NOT NULL,
                        `filePath` TEXT NOT NULL,
                        `contentUri` TEXT,
                        `fileSizeBytes` INTEGER NOT NULL,
                        `sha256Checksum` TEXT,
                        `integrityVerified` INTEGER NOT NULL,
                        `downloadedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_download_history_mediaId` ON `download_history` (`mediaId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_download_history_downloadedAt` ON `download_history` (`downloadedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_download_history_sha256Checksum` ON `download_history` (`sha256Checksum`)")

                // 5. Create subtitle_tracks
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `subtitle_tracks` (
                        `id` TEXT NOT NULL,
                        `mediaKey` TEXT NOT NULL,
                        `languageCode` TEXT NOT NULL,
                        `languageLabel` TEXT NOT NULL,
                        `format` TEXT NOT NULL,
                        `sourceType` TEXT NOT NULL,
                        `providerName` TEXT,
                        `localFilePath` TEXT,
                        `isTranslated` INTEGER NOT NULL,
                        `originalTrackId` TEXT,
                        `delayMs` INTEGER NOT NULL,
                        `isDefault` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_subtitle_tracks_mediaKey` ON `subtitle_tracks` (`mediaKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_subtitle_tracks_languageCode` ON `subtitle_tracks` (`languageCode`)")

                // 6. Create subtitle_cache
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `subtitle_cache` (
                        `cacheKey` TEXT NOT NULL,
                        `mediaKey` TEXT NOT NULL,
                        `providerName` TEXT NOT NULL,
                        `languageCode` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `format` TEXT NOT NULL,
                        `rawContent` TEXT NOT NULL,
                        `fileHash` TEXT,
                        `cachedAt` INTEGER NOT NULL,
                        `expiresAt` INTEGER NOT NULL,
                        PRIMARY KEY(`cacheKey`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_subtitle_cache_mediaKey` ON `subtitle_cache` (`mediaKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_subtitle_cache_fileHash` ON `subtitle_cache` (`fileHash`)")

                // 7. Create subtitle_translations
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `subtitle_translations` (
                        `id` TEXT NOT NULL,
                        `mediaKey` TEXT NOT NULL,
                        `sourceLanguage` TEXT NOT NULL,
                        `targetLanguage` TEXT NOT NULL,
                        `providerName` TEXT NOT NULL,
                        `modelName` TEXT NOT NULL,
                        `originalContent` TEXT NOT NULL,
                        `translatedContent` TEXT NOT NULL,
                        `cueCount` INTEGER NOT NULL,
                        `estimatedTokens` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_subtitle_translations_mediaKey` ON `subtitle_translations` (`mediaKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_subtitle_translations_targetLanguage` ON `subtitle_translations` (`targetLanguage`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_subtitle_translations_createdAt` ON `subtitle_translations` (`createdAt`)")

                // 8. Create media_metadata_cache
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `media_metadata_cache` (
                        `mediaKey` TEXT NOT NULL,
                        `mediaType` TEXT NOT NULL,
                        `container` TEXT,
                        `videoCodec` TEXT,
                        `audioCodec` TEXT,
                        `bitrateBps` INTEGER,
                        `sampleRateHz` INTEGER,
                        `bitDepth` INTEGER,
                        `channelCount` INTEGER,
                        `width` INTEGER,
                        `height` INTEGER,
                        `frameRate` REAL,
                        `durationMs` INTEGER NOT NULL,
                        `fileSizeBytes` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`mediaKey`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_media_metadata_cache_mediaType` ON `media_metadata_cache` (`mediaType`)")
            }
        }

        fun create(context: Context): VideoIptvDatabase =
            Room.databaseBuilder(context.applicationContext, VideoIptvDatabase::class.java, DB_NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .build()
    }
}
