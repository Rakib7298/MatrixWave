package com.beatwave.music.vivimusic.updater.downloadmanager

import android.content.Context
import android.os.Environment
import android.os.SystemClock
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.beatwave.music.BuildConfig
import com.beatwave.music.R
import com.beatwave.music.vivimusic.updater.MatrixAutoUpdateCoordinator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipInputStream

class UpdateDownloadWorker(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val apkUrl = inputData.getString("apk_url") ?: return@withContext Result.failure()
        val version = inputData.getString("version") ?: "latest"
        val fileSize = inputData.getString("file_size") ?: ""
        val expectedSha256 = inputData.getString("expected_sha256")?.trim()?.lowercase(Locale.ROOT).orEmpty()

        DownloadNotificationManager.initialize(context)
        DownloadNotificationManager.showDownloadStarting(version, fileSize)

        var connection: HttpURLConnection? = null
        try {
            connection = openFollowingRedirects(apkUrl)
            val responseCode = connection.responseCode
            if (responseCode != HttpURLConnection.HTTP_OK) {
                val msg = context.getString(R.string.server_error, responseCode)
                DownloadNotificationManager.showDownloadFailed(version, msg)
                MatrixAutoUpdateCoordinator.onFailed(version, msg)
                return@withContext Result.failure()
            }

            val fileLength = connection.contentLengthLong
            val inputStream = connection.inputStream

            val downloadDir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                "vivi_updates",
            )
            if (!downloadDir.exists()) {
                downloadDir.mkdirs()
            }

            val isZip = apkUrl.contains("nightly.link", ignoreCase = true) ||
                apkUrl.endsWith(".zip", ignoreCase = true)
            val downloadFile = if (isZip) {
                File(downloadDir, "matrix_update_temp.zip")
            } else {
                File(downloadDir, "matrix_wave_update.apk")
            }
            if (downloadFile.exists()) downloadFile.delete()

            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(32 * 1024)
            var totalBytesRead = 0L
            var lastTickMs = SystemClock.elapsedRealtime()
            var bytesAtLastTick = 0L
            var smoothedSpeed = 0.0
            var lastNotifPct = -1

            FileOutputStream(downloadFile).use { outputStream ->
                inputStream.use { stream ->
                    while (true) {
                        if (isStopped) {
                            downloadFile.delete()
                            return@withContext Result.failure()
                        }
                        val bytesRead = stream.read(buffer)
                        if (bytesRead == -1) break

                        outputStream.write(buffer, 0, bytesRead)
                        if (!isZip) {
                            digest.update(buffer, 0, bytesRead)
                        }
                        totalBytesRead += bytesRead

                        val nowMs = SystemClock.elapsedRealtime()
                        val elapsedMs = nowMs - lastTickMs
                        if (elapsedMs >= 160L || (fileLength > 0 && totalBytesRead >= fileLength)) {
                            val deltaBytes = totalBytesRead - bytesAtLastTick
                            val instantSpeed = if (elapsedMs > 0L) (deltaBytes * 1000.0) / elapsedMs else 0.0
                            smoothedSpeed = if (smoothedSpeed <= 0.0) instantSpeed
                            else (smoothedSpeed * 0.65) + (instantSpeed * 0.35)

                            val speedLong = smoothedSpeed.toLong().coerceAtLeast(0L)
                            val progressFloat = if (fileLength > 0L) {
                                (totalBytesRead.toFloat() / fileLength.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            val etaSeconds = if (fileLength > 0L && speedLong > 0L) {
                                ((fileLength - totalBytesRead).coerceAtLeast(0L) / speedLong)
                            } else {
                                -1L
                            }

                            MatrixAutoUpdateCoordinator.onProgress(
                                tag = version,
                                progress = progressFloat,
                                downloadedBytes = totalBytesRead,
                                totalBytes = fileLength.coerceAtLeast(0L),
                                speedBytesPerSec = speedLong,
                                etaSeconds = etaSeconds,
                            )

                            val pct = (progressFloat * 100f).toInt().coerceIn(0, 100)
                            if (fileLength > 0L && pct != lastNotifPct) {
                                lastNotifPct = pct
                                DownloadNotificationManager.updateDownloadProgress(pct, version)
                                setProgress(
                                    workDataOf(
                                        "progress" to progressFloat,
                                        "downloaded_bytes" to totalBytesRead,
                                        "total_bytes" to fileLength,
                                        "speed_bps" to speedLong,
                                        "eta_seconds" to etaSeconds,
                                    ),
                                )
                            }
                            lastTickMs = nowMs
                            bytesAtLastTick = totalBytesRead
                        }
                    }
                    outputStream.flush()
                }
            }
            connection.disconnect()
            connection = null

            MatrixAutoUpdateCoordinator.onVerifying(version)

            var shaVerified = false
            val finalFile = if (isZip) {
                val targetApkFile = File(downloadDir, "matrix_wave_update.apk")
                if (targetApkFile.exists()) targetApkFile.delete()
                var extracted = false
                try {
                    ZipInputStream(downloadFile.inputStream()).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            if (!entry.isDirectory && entry.name.endsWith(".apk", ignoreCase = true)) {
                                FileOutputStream(targetApkFile).use { fos ->
                                    zis.copyTo(fos)
                                }
                                extracted = true
                                break
                            }
                            entry = zis.nextEntry
                        }
                    }
                } catch (e: Exception) {
                    val msg = e.message ?: "Failed to extract update package"
                    DownloadNotificationManager.showDownloadFailed(version, msg)
                    MatrixAutoUpdateCoordinator.onFailed(version, msg)
                    return@withContext Result.failure()
                } finally {
                    downloadFile.delete()
                }
                if (!extracted || targetApkFile.length() <= 0L) {
                    val msg = "Could not find APK inside update archive"
                    DownloadNotificationManager.showDownloadFailed(version, msg)
                    MatrixAutoUpdateCoordinator.onFailed(version, msg)
                    return@withContext Result.failure()
                }
                targetApkFile
            } else {
                if (expectedSha256.length == 64) {
                    val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                    if (!actualSha.equals(expectedSha256, ignoreCase = true)) {
                        downloadFile.delete()
                        val msg = "Package checksum mismatch — please retry download"
                        DownloadNotificationManager.showDownloadFailed(version, msg)
                        MatrixAutoUpdateCoordinator.onFailed(version, msg)
                        return@withContext Result.failure()
                    }
                    shaVerified = true
                }
                downloadFile
            }

            if (!isValidApkHeader(finalFile)) {
                finalFile.delete()
                val msg = "Downloaded file is not a valid Android APK"
                DownloadNotificationManager.showDownloadFailed(version, msg)
                MatrixAutoUpdateCoordinator.onFailed(version, msg)
                return@withContext Result.failure()
            }

            DownloadNotificationManager.showDownloadComplete(version, finalFile.absolutePath)
            MatrixAutoUpdateCoordinator.onReady(
                tag = version,
                filePath = finalFile.absolutePath,
                sha256Verified = shaVerified,
            )

            Result.success(
                workDataOf(
                    "file_path" to finalFile.absolutePath,
                    "sha256_verified" to shaVerified,
                ),
            )
        } catch (e: Exception) {
            val msg = e.message ?: context.getString(R.string.download_failed)
            DownloadNotificationManager.showDownloadFailed(version, msg)
            MatrixAutoUpdateCoordinator.onFailed(version, msg)
            Result.failure()
        } finally {
            connection?.disconnect()
        }
    }

    private fun openFollowingRedirects(startUrl: String): HttpURLConnection {
        var currentUrl = startUrl
        repeat(6) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 25_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "MatrixWavePlayer/${BuildConfig.VERSION_NAME}")
                setRequestProperty("Accept", "application/octet-stream, application/vnd.android.package-archive, */*")
            }
            conn.connect()
            val code = conn.responseCode
            if (code in setOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) return conn
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        error("Too many redirects while downloading update")
    }

    private fun isValidApkHeader(file: File): Boolean {
        if (!file.exists() || file.length() < 4L) return false
        return runCatching {
            file.inputStream().use { input ->
                val header = ByteArray(2)
                input.read(header) == 2 && header[0] == 'P'.code.toByte() && header[1] == 'K'.code.toByte()
            }
        }.getOrDefault(false)
    }
}
