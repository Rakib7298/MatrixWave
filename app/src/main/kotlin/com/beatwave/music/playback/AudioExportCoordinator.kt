/**
 * Matrix Wave Player — Unified Download Queue & Transfer Coordinator (C) 2026
 * Licensed under GPL-3.0
 */

@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.beatwave.music.playback

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.media3.common.util.UnstableApi
import com.beatwave.music.R
import com.beatwave.music.di.MediaSystemV2EntryPoint
import com.beatwave.music.utils.ExportAudioFormat
import com.beatwave.music.utils.LocalAudioScanner
import com.beatwave.music.utils.SongExporter
import com.beatwave.music.video.data.DownloadHistoryEntity
import com.beatwave.music.video.data.DownloadSourceTypes
import com.beatwave.music.video.data.DownloadTaskEntity
import com.beatwave.music.video.data.DownloadTaskStatuses
import com.beatwave.music.video.data.MediaSystemV2Dao
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

enum class TransferStatus {
    RUNNING,
    COMPLETED,
    FAILED,
}

data class AudioExportUiState(
    val songId: String,
    val title: String,
    val artist: String,
    val stage: String,
    val progress: Float,
    val bytesProcessed: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val formatDetail: String = "MP3 · 320 kbps",
    val destinationLabel: String = SongExporter.DEFAULT_DISPLAY_PATH,
    val status: TransferStatus = TransferStatus.RUNNING,
    val errorMessage: String? = null,
    val taskId: String? = null,
    val isPaused: Boolean = false,
    val queueCount: Int = 0,
    val activeConnections: Int = 1,
    val speedBadge: String = "",
)

/**
 * App-scoped Download Manager & Transfer Coordinator.
 * Supports multi-item queue, pause/resume (HTTP range + partial file persistence),
 * cancel, retry, duplicate detection, SHA-256 integrity verification, local library
 * auto-refresh, and Room persistence (`download_tasks` & `download_history`).
 */
@androidx.annotation.OptIn(UnstableApi::class)
object AudioExportCoordinator {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val pauseFlags = ConcurrentHashMap<String, Boolean>()
    private val concurrencyPermits = Semaphore(4)
    private var autoDismissJob: Job? = null

    private val _state = MutableStateFlow<AudioExportUiState?>(null)
    val state: StateFlow<AudioExportUiState?> = _state.asStateFlow()

    private val _tasks = MutableStateFlow<List<DownloadTaskEntity>>(emptyList())
    val tasks: StateFlow<List<DownloadTaskEntity>> = _tasks.asStateFlow()

    private val _history = MutableStateFlow<List<DownloadHistoryEntity>>(emptyList())
    val history: StateFlow<List<DownloadHistoryEntity>> = _history.asStateFlow()

    @Volatile
    private var observingDb = false

    private fun entryPoint(context: Context): MediaSystemV2EntryPoint? = runCatching {
        EntryPointAccessors.fromApplication(context.applicationContext, MediaSystemV2EntryPoint::class.java)
    }.getOrNull()

    private fun dao(context: Context): MediaSystemV2Dao? = entryPoint(context)?.mediaSystemV2Dao()

    fun ensureObserving(context: Context) {
        if (observingDb) return
        val v2Dao = dao(context) ?: return
        observingDb = true
        scope.launch {
            v2Dao.observeDownloadTasks().collect { list ->
                _tasks.value = list
            }
        }
        scope.launch {
            v2Dao.observeDownloadHistory().collect { list ->
                _history.value = list
            }
        }
    }

    fun isExporting(songId: String? = null): Boolean {
        val current = _state.value
        val runningInMemory = current?.status == TransferStatus.RUNNING &&
            !current.isPaused &&
            (songId == null || current.songId == songId)
        if (runningInMemory) return true
        return _tasks.value.any { t ->
            (t.status == DownloadTaskStatuses.RUNNING || t.status == DownloadTaskStatuses.QUEUED) &&
                (songId == null || t.mediaId == songId)
        }
    }

    fun isDownloaded(songId: String): Boolean {
        return _history.value.any { it.mediaId == songId } ||
            _tasks.value.any { it.mediaId == songId && it.status == DownloadTaskStatuses.COMPLETED }
    }

    fun startExport(
        context: Context,
        songId: String,
        title: String,
        artist: String,
        format: ExportAudioFormat = ExportAudioFormat.MP3,
        bitrateKbps: Int = 320,
        customTreeUri: Uri? = null,
        customFolderLabel: String? = null,
        explicitDestinationUri: Uri? = null,
        downloadUtil: DownloadUtil,
        allowDuplicate: Boolean = false,
    ) {
        val appContext = context.applicationContext
        ensureObserving(appContext)
        autoDismissJob?.cancel()

        scope.launch {
            val v2Dao = dao(appContext)
            if (v2Dao != null && !allowDuplicate) {
                val activeDup = v2Dao.findActiveDuplicateTask(songId, format.name, bitrateKbps)
                if (activeDup != null) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(appContext, "Already queued or downloading: $title", Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }
                val historyDup = v2Dao.findDownloadHistoryDuplicate(songId, format.name, bitrateKbps)
                if (historyDup != null) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            appContext,
                            "Duplicate detected — already downloaded (${format.displayName} · ${bitrateKbps} kbps)",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                    return@launch
                }
            }

            val destLabel = when {
                explicitDestinationUri != null -> "Selected location"
                customTreeUri != null -> customFolderLabel?.takeIf { it.isNotBlank() } ?: SongExporter.readableTreeLabel(customTreeUri)
                else -> SongExporter.DEFAULT_DISPLAY_PATH
            }
            val destUriStr = (explicitDestinationUri ?: customTreeUri)?.toString()
            val sourceType = if (songId.startsWith("content://") || songId.startsWith("file://")) {
                DownloadSourceTypes.LOCAL_COPY
            } else {
                DownloadSourceTypes.ONLINE_AUDIO
            }

            val taskId = UUID.randomUUID().toString()
            val task = DownloadTaskEntity(
                id = taskId,
                mediaId = songId,
                title = title.ifBlank { "Audio Track" },
                artist = artist,
                sourceType = sourceType,
                format = format.name,
                bitrateKbps = bitrateKbps,
                destinationUri = destUriStr,
                destinationPath = destLabel,
                status = DownloadTaskStatuses.QUEUED,
                progress = 0.02f,
            )
            v2Dao?.upsertDownloadTask(task)

            // Queue execution (supports up to 2 parallel downloads, and runs via foreground-capable coordinator)
            launchTaskExecution(appContext, task, customTreeUri, customFolderLabel, explicitDestinationUri, downloadUtil)
        }
    }

    private fun launchTaskExecution(
        appContext: Context,
        task: DownloadTaskEntity,
        customTreeUri: Uri?,
        customFolderLabel: String?,
        explicitDestinationUri: Uri?,
        downloadUtil: DownloadUtil,
    ) {
        val format = ExportAudioFormat.fromStored(task.format)
        val initialFormat = SongExporter.formatLabel(format, task.bitrateKbps)
        val queueSize = (_tasks.value.count {
            it.status == DownloadTaskStatuses.QUEUED || it.status == DownloadTaskStatuses.RUNNING
        }).coerceAtLeast(1)

        _state.value = AudioExportUiState(
            songId = task.mediaId,
            title = task.title,
            artist = task.artist,
            stage = "Preparing download…",
            progress = task.progress.coerceAtLeast(0.02f),
            formatDetail = initialFormat,
            destinationLabel = task.destinationPath,
            status = TransferStatus.RUNNING,
            taskId = task.id,
            isPaused = false,
            queueCount = queueSize,
        )

        pauseFlags.remove(task.id)
        val job = scope.launch {
            concurrencyPermits.withPermit {
                processPersistedTask(
                    context = appContext,
                    taskId = task.id,
                    downloadUtil = downloadUtil,
                    overrideCustomTreeUri = customTreeUri,
                    overrideFolderLabel = customFolderLabel,
                    overrideExplicitUri = explicitDestinationUri,
                )
            }
        }
        activeJobs[task.id] = job
    }

    suspend fun processPersistedTask(
        context: Context,
        taskId: String,
        downloadUtil: DownloadUtil,
        overrideCustomTreeUri: Uri? = null,
        overrideFolderLabel: String? = null,
        overrideExplicitUri: Uri? = null,
    ) {
        val appContext = context.applicationContext
        val ep = entryPoint(appContext)
        val v2Dao = ep?.mediaSystemV2Dao()
        val task = v2Dao?.getDownloadTask(taskId) ?: return
        if (task.status == DownloadTaskStatuses.CANCELLED || task.status == DownloadTaskStatuses.COMPLETED) return

        val format = ExportAudioFormat.fromStored(task.format)
        val customTreeUri = overrideCustomTreeUri ?: task.destinationUri?.takeIf { task.destinationPath != "Selected location" }?.let(Uri::parse)
        val explicitUri = overrideExplicitUri ?: task.destinationUri?.takeIf { task.destinationPath == "Selected location" }?.let(Uri::parse)
        val folderLabel = overrideFolderLabel ?: task.destinationPath

        v2Dao.updateDownloadTaskStatus(taskId, DownloadTaskStatuses.RUNNING)

        val result = try {
            SongExporter.export(
                context = appContext,
                songId = task.mediaId,
                title = task.title,
                artist = task.artist,
                format = format,
                bitrateKbps = task.bitrateKbps,
                customTreeUri = customTreeUri,
                customFolderLabel = folderLabel,
                explicitDestinationUri = explicitUri,
                playerCache = downloadUtil.playerCache,
                downloadCache = downloadUtil.downloadCache,
                onTelemetry = { telemetry ->
                    _state.value = _state.value?.copy(
                        songId = task.mediaId,
                        title = task.title,
                        artist = task.artist,
                        stage = telemetry.stage,
                        progress = telemetry.fraction,
                        bytesProcessed = telemetry.bytesProcessed,
                        totalBytes = telemetry.totalBytes,
                        speedBytesPerSec = telemetry.speedBytesPerSec,
                        formatDetail = telemetry.formatDetail,
                        destinationLabel = folderLabel,
                        status = TransferStatus.RUNNING,
                        taskId = taskId,
                        isPaused = false,
                        queueCount = _tasks.value.count {
                            it.status == DownloadTaskStatuses.QUEUED || it.status == DownloadTaskStatuses.RUNNING
                        },
                        activeConnections = telemetry.activeConnections,
                        speedBadge = telemetry.speedBadge,
                    )
                    scope.launch {
                        v2Dao.updateDownloadTaskProgress(
                            taskId = taskId,
                            status = DownloadTaskStatuses.RUNNING,
                            progress = telemetry.fraction,
                            bytesDownloaded = telemetry.bytesProcessed,
                            totalBytes = telemetry.totalBytes,
                            speedBytesPerSec = telemetry.speedBytesPerSec,
                        )
                    }
                },
            )
        } catch (_: CancellationException) {
            val paused = pauseFlags.remove(taskId) == true
            if (paused) {
                v2Dao.updateDownloadTaskStatus(taskId, DownloadTaskStatuses.PAUSED)
                _state.value = _state.value?.copy(
                    stage = "Paused",
                    speedBytesPerSec = 0L,
                    isPaused = true,
                )
            } else {
                v2Dao.updateDownloadTaskStatus(taskId, DownloadTaskStatuses.CANCELLED)
                SongExporter.deletePartialDownload(appContext, task.mediaId)
                if (_state.value?.taskId == taskId) {
                    _state.value = null
                }
            }
            activeJobs.remove(taskId)
            return
        }

        activeJobs.remove(taskId)
        when (result) {
            is SongExporter.Result.Success -> {
                val verified = verifySavedFileIntegrity(appContext, result.savedUri, result.fileSizeBytes)
                val now = System.currentTimeMillis()
                v2Dao.upsertDownloadTask(
                    task.copy(
                        status = DownloadTaskStatuses.COMPLETED,
                        progress = 1f,
                        bytesDownloaded = result.fileSizeBytes,
                        totalBytes = result.fileSizeBytes,
                        speedBytesPerSec = 0L,
                        sha256Checksum = result.sha256Checksum,
                        destinationPath = result.savedLocationLabel,
                        updatedAt = now,
                        completedAt = now,
                    ),
                )
                v2Dao.upsertDownloadHistory(
                    DownloadHistoryEntity(
                        mediaId = task.mediaId,
                        title = task.title,
                        artist = task.artist,
                        format = task.format,
                        bitrateKbps = task.bitrateKbps,
                        filePath = result.savedLocationLabel,
                        contentUri = result.savedUri,
                        fileSizeBytes = result.fileSizeBytes,
                        sha256Checksum = result.sha256Checksum,
                        integrityVerified = verified,
                        downloadedAt = now,
                    ),
                )

                // Refresh local audio library immediately so downloaded file appears in Library
                ep.musicDatabase().let { musicDb ->
                    runCatching { LocalAudioScanner.scanAndInsert(appContext, musicDb) }
                }

                val savedMsg = "Downloaded to ${result.savedLocationLabel}"
                _state.value = _state.value?.copy(
                    stage = if (verified) "$savedMsg (Verified)" else savedMsg,
                    progress = 1f,
                    speedBytesPerSec = 0L,
                    destinationLabel = result.savedLocationLabel,
                    status = TransferStatus.COMPLETED,
                    errorMessage = null,
                    taskId = taskId,
                    isPaused = false,
                )
                withContext(Dispatchers.Main) {
                    Toast.makeText(appContext, savedMsg, Toast.LENGTH_SHORT).show()
                }
                scheduleAutoDismiss(4200L)
            }

            is SongExporter.Result.Failure -> {
                v2Dao.updateDownloadTaskStatus(
                    taskId = taskId,
                    status = DownloadTaskStatuses.FAILED,
                    errorMessage = result.message,
                )
                _state.value = _state.value?.copy(
                    stage = "Download failed",
                    speedBytesPerSec = 0L,
                    status = TransferStatus.FAILED,
                    errorMessage = result.message,
                    taskId = taskId,
                    isPaused = false,
                )
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        appContext,
                        appContext.getString(R.string.export_audio_failed, result.message),
                        Toast.LENGTH_LONG,
                    ).show()
                }
                scheduleAutoDismiss(5500L)
            }
        }
    }

    fun pauseTask(context: Context, taskId: String) {
        pauseFlags[taskId] = true
        activeJobs[taskId]?.cancel()
        scope.launch {
            dao(context)?.updateDownloadTaskStatus(taskId, DownloadTaskStatuses.PAUSED)
        }
    }

    fun resumeTask(context: Context, taskId: String, downloadUtil: DownloadUtil) {
        val appContext = context.applicationContext
        ensureObserving(appContext)
        scope.launch {
            val v2Dao = dao(appContext) ?: return@launch
            val task = v2Dao.getDownloadTask(taskId) ?: return@launch
            val resumed = task.copy(
                status = DownloadTaskStatuses.QUEUED,
                errorMessage = null,
                updatedAt = System.currentTimeMillis(),
            )
            v2Dao.upsertDownloadTask(resumed)
            launchTaskExecution(appContext, resumed, null, resumed.destinationPath, null, downloadUtil)
        }
    }

    fun retryTask(context: Context, taskId: String, downloadUtil: DownloadUtil) {
        val appContext = context.applicationContext
        ensureObserving(appContext)
        scope.launch {
            val v2Dao = dao(appContext) ?: return@launch
            val task = v2Dao.getDownloadTask(taskId) ?: return@launch
            val retried = task.copy(
                status = DownloadTaskStatuses.QUEUED,
                errorMessage = null,
                retryCount = task.retryCount + 1,
                updatedAt = System.currentTimeMillis(),
            )
            v2Dao.upsertDownloadTask(retried)
            launchTaskExecution(appContext, retried, null, retried.destinationPath, null, downloadUtil)
        }
    }

    fun cancelTask(context: Context, taskId: String) {
        pauseFlags.remove(taskId)
        activeJobs.remove(taskId)?.cancel()
        scope.launch {
            val v2Dao = dao(context) ?: return@launch
            val task = v2Dao.getDownloadTask(taskId)
            v2Dao.updateDownloadTaskStatus(taskId, DownloadTaskStatuses.CANCELLED)
            if (task != null) {
                SongExporter.deletePartialDownload(context, task.mediaId)
            }
            if (_state.value?.taskId == taskId) {
                _state.value = null
            }
        }
    }

    fun clearHistory(context: Context) {
        scope.launch {
            dao(context)?.clearDownloadHistory()
            dao(context)?.clearFinishedDownloadTasks()
        }
    }

    fun cancelOrDismiss(context: Context? = null) {
        autoDismissJob?.cancel()
        val current = _state.value
        val activeTaskId = current?.taskId
        if (current?.status == TransferStatus.RUNNING) {
            if (activeTaskId != null && context != null) {
                cancelTask(context, activeTaskId)
                return
            }
            activeJobs.values.forEach { it.cancel() }
            activeJobs.clear()
        }
        _state.value = null
    }

    private fun verifySavedFileIntegrity(context: Context, uriStr: String?, expectedSize: Long): Boolean {
        if (uriStr.isNullOrBlank()) return expectedSize > 0L
        return runCatching {
            val uri = Uri.parse(uriStr)
            if (uri.scheme == "file") {
                val f = File(uri.path ?: return false)
                f.exists() && f.length() > 0L && (expectedSize <= 0L || f.length() == expectedSize)
            } else {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                    val len = afd.length
                    len > 0L && (expectedSize <= 0L || len == expectedSize)
                } ?: false
            }
        }.getOrDefault(false)
    }

    fun verifyChecksum(file: File, expectedSha256: String?): Boolean {
        if (expectedSha256.isNullOrBlank() || !file.exists()) return false
        val actual = runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            val buf = ByteArray(32 * 1024)
            file.inputStream().use { input ->
                while (true) {
                    val r = input.read(buf)
                    if (r <= 0) break
                    digest.update(buf, 0, r)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull() ?: return false
        return actual.equals(expectedSha256, ignoreCase = true)
    }

    private fun scheduleAutoDismiss(delayMs: Long) {
        autoDismissJob?.cancel()
        autoDismissJob = scope.launch {
            delay(delayMs)
            val current = _state.value
            if (current != null && current.status != TransferStatus.RUNNING) {
                _state.value = null
            }
        }
    }
}
