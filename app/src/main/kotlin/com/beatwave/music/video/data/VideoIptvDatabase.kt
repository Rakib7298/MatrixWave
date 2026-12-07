/**
 * Matrix Wave — Video & IPTV Module (C) 2026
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
 * Dedicated permanent Room database for the Video & IPTV subsystem.
 * Kept isolated from `song.db` (MusicDatabase v37) so existing music records
 * and migrations can never be disrupted.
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
    ],
    version = 2,
    exportSchema = false,
)
abstract class VideoIptvDatabase : RoomDatabase() {
    abstract fun videoIptvDao(): VideoIptvDao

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

        fun create(context: Context): VideoIptvDatabase =
            Room.databaseBuilder(context.applicationContext, VideoIptvDatabase::class.java, DB_NAME)
                .addMigrations(MIGRATION_1_2)
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .build()
    }
}
