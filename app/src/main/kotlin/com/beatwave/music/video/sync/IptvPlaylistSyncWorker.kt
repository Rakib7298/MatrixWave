/**
 * Matrix Wave — Video & IPTV Module (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.video.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.beatwave.music.video.data.VideoIptvDatabase
import com.beatwave.music.video.data.VideoIptvRepository
import com.beatwave.music.video.health.ChannelHealthMonitor
import timber.log.Timber
import java.util.concurrent.TimeUnit

/**
 * Battery-aware, network-aware Android WorkManager job that automatically
 * synchronizes IPTV playlists with `autoSyncEnabled = true`.
 *
 * Uses direct singleton-safe DB instantiation (no HiltWorker setup needed in Application),
 * guarantees existing stored playlists are never wiped on transient network errors,
 * and retries gracefully with backoff when needed.
 */
class IptvPlaylistSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val db = VideoIptvDatabase.create(applicationContext)
        return try {
            val repo = VideoIptvRepository(
                dao = db.videoIptvDao(),
                syncEngine = PlaylistSyncEngine(),
                healthMonitor = ChannelHealthMonitor(),
            )
            val outcomes = repo.syncAllAutoEnabledPlaylists()
            val failures = outcomes.count { it.isFailure }
            Timber.d("IptvPlaylistSyncWorker completed: %d synced, %d failed", outcomes.size - failures, failures)
            if (outcomes.isNotEmpty() && failures == outcomes.size && runAttemptCount < 2) {
                Result.retry()
            } else {
                Result.success()
            }
        } catch (err: Exception) {
            Timber.e(err, "IptvPlaylistSyncWorker unexpected failure")
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        } finally {
            db.close()
        }
    }
}

object IptvSyncScheduler {
    private const val UNIQUE_WORK_NAME = "matrix_wave_iptv_periodic_sync"

    fun schedule(
        context: Context,
        enabled: Boolean,
        intervalHours: Int,
    ) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }
        val safeHours = intervalHours.coerceIn(1, 168).toLong()
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()

        val request = PeriodicWorkRequestBuilder<IptvPlaylistSyncWorker>(safeHours, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()

        wm.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }
}
