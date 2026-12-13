/**
 * Matrix Wave Player — Hilt EntryPoint for Media System V2 Coordinators & Workers (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.di

import com.beatwave.music.db.MusicDatabase
import com.beatwave.music.playback.DownloadUtil
import com.beatwave.music.video.data.MediaSystemV2Dao
import com.beatwave.music.video.data.VideoIptvRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface MediaSystemV2EntryPoint {
    fun mediaSystemV2Dao(): MediaSystemV2Dao
    fun musicDatabase(): MusicDatabase
    fun videoIptvRepository(): VideoIptvRepository
    fun downloadUtil(): DownloadUtil
}
