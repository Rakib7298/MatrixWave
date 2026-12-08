/**
 * Matrix Wave — Audio Export Coordinator (C) 2026
 * Licensed under GPL-3.0
 */

@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.beatwave.music.playback

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.media3.common.util.UnstableApi
import com.beatwave.music.R
import com.beatwave.music.utils.SongExporter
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
import kotlinx.coroutines.withContext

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
    val formatDetail: String = "M4A · AAC",
    val status: TransferStatus = TransferStatus.RUNNING,
    val errorMessage: String? = null,
)

/**
 * App-scoped coordinator for audio exports so closing a song/player menu never
 * aborts an in-flight export and the floating Matrix Transfer Meter always has
 * live, accurate telemetry (phase, percentage, bytes, speed, format).
 */
@androidx.annotation.OptIn(UnstableApi::class)
object AudioExportCoordinator {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null
    private var autoDismissJob: Job? = null

    private val _state = MutableStateFlow<AudioExportUiState?>(null)
    val state: StateFlow<AudioExportUiState?> = _state.asStateFlow()

    fun isExporting(songId: String? = null): Boolean {
        val current = _state.value ?: return false
        return current.status == TransferStatus.RUNNING && (songId == null || current.songId == songId)
    }

    fun startExport(
        context: Context,
        songId: String,
        title: String,
        artist: String,
        destination: Uri,
        downloadUtil: DownloadUtil,
    ) {
        val appContext = context.applicationContext
        autoDismissJob?.cancel()
        activeJob?.cancel()

        _state.value = AudioExportUiState(
            songId = songId,
            title = title.ifBlank { "Audio Track" },
            artist = artist,
            stage = "Locating audio…",
            progress = 0.02f,
            status = TransferStatus.RUNNING,
        )

        activeJob = scope.launch {
            val result = try {
                SongExporter.export(
                    context = appContext,
                    songId = songId,
                    destination = destination,
                    playerCache = downloadUtil.playerCache,
                    downloadCache = downloadUtil.downloadCache,
                    onTelemetry = { telemetry ->
                        _state.value = _state.value?.copy(
                            stage = telemetry.stage,
                            progress = telemetry.fraction,
                            bytesProcessed = telemetry.bytesProcessed,
                            totalBytes = telemetry.totalBytes,
                            speedBytesPerSec = telemetry.speedBytesPerSec,
                            formatDetail = telemetry.formatDetail,
                            status = TransferStatus.RUNNING,
                        )
                    },
                )
            } catch (_: CancellationException) {
                _state.value = null
                return@launch
            }

            when (result) {
                is SongExporter.Result.Success -> {
                    _state.value = _state.value?.copy(
                        stage = appContext.getString(R.string.export_audio_saved),
                        progress = 1f,
                        speedBytesPerSec = 0L,
                        status = TransferStatus.COMPLETED,
                        errorMessage = null,
                    )
                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            appContext,
                            appContext.getString(R.string.export_audio_saved),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                    scheduleAutoDismiss(4000L)
                }

                is SongExporter.Result.Failure -> {
                    _state.value = _state.value?.copy(
                        stage = "Export failed",
                        speedBytesPerSec = 0L,
                        status = TransferStatus.FAILED,
                        errorMessage = result.message,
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
    }

    fun cancelOrDismiss() {
        autoDismissJob?.cancel()
        val current = _state.value
        if (current?.status == TransferStatus.RUNNING) {
            activeJob?.cancel()
            activeJob = null
        }
        _state.value = null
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
