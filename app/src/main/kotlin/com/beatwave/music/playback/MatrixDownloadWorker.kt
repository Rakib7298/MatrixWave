/**
 * Matrix Wave Player — Background Download Queue Worker (C) 2026
 * Licensed under GPL-3.0
 */

@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.beatwave.music.playback

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.beatwave.music.R
import com.beatwave.music.di.MediaSystemV2EntryPoint
import com.beatwave.music.video.data.DownloadTaskStatuses
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import timber.log.Timber

class MatrixDownloadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val entryPoint = runCatching {
            EntryPointAccessors.fromApplication(applicationContext, MediaSystemV2EntryPoint::class.java)
        }.getOrNull() ?: return Result.failure()

        val dao = entryPoint.mediaSystemV2Dao()
        val downloadUtil = entryPoint.downloadUtil()
        runCatching {
            setForeground(createForegroundInfo("Processing Matrix Wave Player downloads…"))
        }

        return try {
            val config = DownloadAcceleratorConfig.resolve(applicationContext)
            val queued = dao.getActiveDownloadTasks().filter { it.status == DownloadTaskStatuses.QUEUED }
            val semaphore = Semaphore(config.maxParallelFileTasks.coerceIn(1, 4))
            coroutineScope {
                queued.map { task ->
                    async(Dispatchers.IO) {
                        if (isStopped) return@async
                        semaphore.withPermit {
                            if (isStopped) return@withPermit
                            AudioExportCoordinator.processPersistedTask(
                                context = applicationContext,
                                taskId = task.id,
                                downloadUtil = downloadUtil,
                            )
                        }
                    }
                }.awaitAll()
            }
            Result.success()
        } catch (e: Exception) {
            Timber.e(e, "MatrixDownloadWorker failed")
            Result.retry()
        }
    }

    private fun createForegroundInfo(contentText: String): ForegroundInfo {
        val channelId = CHANNEL_ID
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = applicationContext.getSystemService(NotificationManager::class.java)
            if (manager?.getNotificationChannel(channelId) == null) {
                manager?.createNotificationChannel(
                    NotificationChannel(
                        channelId,
                        "Matrix Wave Player Downloads",
                        NotificationManager.IMPORTANCE_LOW,
                    ),
                )
            }
        }
        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.drawable.download)
            .setContentTitle("Matrix Wave Player")
            .setContentText(contentText)
            .setOngoing(true)
            .setSilent(true)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val CHANNEL_ID = "matrix_wave_downloads"
        private const val NOTIFICATION_ID = 4912
        private const val WORK_NAME = "matrix_wave_download_queue"

        fun enqueue(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
                .build()
            val req = OneTimeWorkRequestBuilder<MatrixDownloadWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, req)
        }
    }
}
