/**
 * Matrix Wave — Daily Automatic IPTV Channel Health Check Worker & Notifier (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.video.health

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.edit
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.beatwave.music.MainActivity
import com.beatwave.music.R
import com.beatwave.music.constants.IptvDailyCheckedCountKey
import com.beatwave.music.constants.IptvDailyDeadAlertPendingKey
import com.beatwave.music.constants.IptvDailyDeadCountKey
import com.beatwave.music.constants.IptvDailyOnlineCountKey
import com.beatwave.music.constants.IptvDailyTimeoutCountKey
import com.beatwave.music.constants.IptvLastDailyHealthCheckAtKey
import com.beatwave.music.utils.dataStore
import com.beatwave.music.video.data.ChannelHealthStates
import com.beatwave.music.video.data.VideoIptvDatabase
import com.beatwave.music.video.data.VideoIptvRepository
import com.beatwave.music.video.sync.PlaylistSyncEngine
import timber.log.Timber
import java.util.concurrent.TimeUnit

/**
 * Battery-aware, network-aware daily background WorkManager worker that verifies all
 * integrated IPTV channels, updates their measured health status in Room, persists the
 * daily report in DataStore, and notifies the user whenever dead channels are detected
 * so they can choose the next step (recheck, hide, or remove).
 */
class IptvDailyHealthCheckWorker(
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
            val allChannels = repo.getAllChannelsSnapshot()
            if (allChannels.isEmpty()) {
                return Result.success()
            }

            // Probe all integrated channels cleanly in bounded parallel batches
            val results = repo.probeChannelsBatch(
                channels = allChannels,
                maxBatch = allChannels.size,
            )

            val onlineCount = results.count { it.status == ChannelHealthStates.ONLINE }
            val timeoutCount = results.count { it.status == ChannelHealthStates.TIMEOUT }
            val deadCount = results.count {
                it.status == ChannelHealthStates.UNREACHABLE ||
                    it.status == ChannelHealthStates.ERROR
            }
            val checkedAt = System.currentTimeMillis()

            applicationContext.dataStore.edit { prefs ->
                prefs[IptvLastDailyHealthCheckAtKey] = checkedAt
                prefs[IptvDailyCheckedCountKey] = results.size
                prefs[IptvDailyOnlineCountKey] = onlineCount
                prefs[IptvDailyDeadCountKey] = deadCount
                prefs[IptvDailyTimeoutCountKey] = timeoutCount
                prefs[IptvDailyDeadAlertPendingKey] = deadCount > 0
            }

            Timber.d(
                "IptvDailyHealthCheckWorker completed: checked=%d online=%d dead=%d timeout=%d",
                results.size,
                onlineCount,
                deadCount,
                timeoutCount,
            )

            if (deadCount > 0) {
                IptvDailyHealthNotifier.postDeadChannelsNotification(
                    context = applicationContext,
                    deadCount = deadCount,
                    onlineCount = onlineCount,
                    totalChecked = results.size,
                )
            }

            Result.success()
        } catch (err: Exception) {
            Timber.e(err, "IptvDailyHealthCheckWorker failed")
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        } finally {
            db.close()
        }
    }
}

object IptvDailyHealthNotifier {
    const val CHANNEL_ID = "matrix_wave_iptv_health_alerts"
    const val NOTIFICATION_ID = 44821
    const val EXTRA_OPEN_IPTV_DEAD_CHANNELS = "com.beatwave.music.EXTRA_OPEN_IPTV_DEAD_CHANNELS"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "IPTV Daily Channel Health",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Daily automatic IPTV channel health check alerts for dead or unreachable channels"
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun postDeadChannelsNotification(
        context: Context,
        deadCount: Int,
        onlineCount: Int,
        totalChecked: Int,
    ) {
        if (deadCount <= 0) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(context)

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_IPTV_DEAD_CHANNELS, true)
        }
        val pendingFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pendingIntent = PendingIntent.getActivity(context, NOTIFICATION_ID, tapIntent, pendingFlags)

        val title = if (deadCount == 1) {
            "1 Dead IPTV Channel Detected"
        } else {
            "$deadCount Dead IPTV Channels Detected"
        }
        val body = "Daily check scanned $totalChecked channels ($onlineCount online, $deadCount dead). Tap to review, recheck, hide, or remove."

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }.onFailure { err ->
            Timber.w(err, "Failed to post IPTV dead channel notification")
        }
    }
}

object IptvDailyHealthScheduler {
    private const val PERIODIC_WORK_NAME = "matrix_wave_iptv_daily_health_check"
    private const val IMMEDIATE_WORK_NAME = "matrix_wave_iptv_daily_health_check_now"

    fun scheduleDaily(
        context: Context,
        enabled: Boolean,
        replaceExisting: Boolean = false,
    ) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(PERIODIC_WORK_NAME)
            return
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()

        val request = PeriodicWorkRequestBuilder<IptvDailyHealthCheckWorker>(24, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()

        wm.enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            if (replaceExisting) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    fun triggerImmediateCheck(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<IptvDailyHealthCheckWorker>()
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }
}
