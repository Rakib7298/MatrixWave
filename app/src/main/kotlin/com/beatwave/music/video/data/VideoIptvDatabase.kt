/**
 * Matrix Wave — Video & IPTV Module (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.video.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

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
    ],
    version = 1,
    exportSchema = false,
)
abstract class VideoIptvDatabase : RoomDatabase() {
    abstract fun videoIptvDao(): VideoIptvDao

    companion object {
        const val DB_NAME = "video_iptv.db"

        fun create(context: Context): VideoIptvDatabase =
            Room.databaseBuilder(context.applicationContext, VideoIptvDatabase::class.java, DB_NAME)
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .build()
    }
}
