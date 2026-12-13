/**
 * Matrix Wave Player — Real-Time Video Decoder & Stream Telemetry (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.video.engine

import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.analytics.AnalyticsListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

@Immutable
data class VideoTelemetrySnapshot(
    val containerLabel: String = "—",
    val videoDecoderName: String? = null,
    val audioDecoderName: String? = null,
    val isHardwareVideoDecoder: Boolean = true,
    val isHardwareAudioDecoder: Boolean = false,
    val width: Int = 0,
    val height: Int = 0,
    val frameRate: Float = 0f,
    val droppedFrames: Long = 0L,
    val videoCodec: String? = null,
    val audioCodec: String? = null,
    val videoBitrateKbps: Int? = null,
    val audioBitrateKbps: Int? = null,
    val audioSampleRateHz: Int? = null,
    val audioChannels: Int? = null,
    val hdrMode: String = "SDR",
    val bandwidthEstimateKbps: Int? = null,
    val decoderMode: VideoDecoderMode = VideoDecoderMode.AUTO,
    val fallbackTriggered: Boolean = false,
    val retryCount: Int = 0,
) {
    val resolutionLabel: String
        get() = if (width > 0 && height > 0) "${width}×${height}" else "—"

    val fpsLabel: String
        get() = if (frameRate > 0f) String.format(Locale.US, "%.2f fps", frameRate) else "—"

    val audioChannelLabel: String
        get() = when (audioChannels) {
            1 -> "Mono"
            2 -> "Stereo"
            6 -> "5.1 Surround"
            8 -> "7.1 Surround"
            null, 0 -> "—"
            else -> "${audioChannels}ch"
        }

    val decoderBadge: String
        get() = when {
            videoDecoderName == null -> decoderMode.label
            isHardwareVideoDecoder -> "HW"
            videoDecoderName.contains("ffmpeg", ignoreCase = true) -> "FFmpeg SW"
            else -> "SW"
        }
}

@OptIn(UnstableApi::class)
class VideoTelemetryListener : AnalyticsListener {
    private val _snapshot = MutableStateFlow(VideoTelemetrySnapshot())
    val snapshot: StateFlow<VideoTelemetrySnapshot> = _snapshot.asStateFlow()

    fun resetForMedia(uri: String, decoderMode: VideoDecoderMode, fallbackTriggered: Boolean = false) {
        _snapshot.value = VideoTelemetrySnapshot(
            containerLabel = DeviceCodecCapabilities.detectContainerLabel(uri),
            decoderMode = decoderMode,
            fallbackTriggered = fallbackTriggered,
        )
    }

    fun recordRetry(count: Int) {
        _snapshot.update { it.copy(retryCount = count) }
    }

    fun markFallback(mode: VideoDecoderMode) {
        _snapshot.update { it.copy(decoderMode = mode, fallbackTriggered = true) }
    }

    override fun onVideoDecoderInitialized(
        eventTime: AnalyticsListener.EventTime,
        decoderName: String,
        initializedTimestampMs: Long,
        initializationDurationMs: Long,
    ) {
        _snapshot.update {
            it.copy(
                videoDecoderName = decoderName,
                isHardwareVideoDecoder = DeviceCodecCapabilities.isHardwareDecoderName(decoderName),
            )
        }
    }

    override fun onAudioDecoderInitialized(
        eventTime: AnalyticsListener.EventTime,
        decoderName: String,
        initializedTimestampMs: Long,
        initializationDurationMs: Long,
    ) {
        _snapshot.update {
            it.copy(
                audioDecoderName = decoderName,
                isHardwareAudioDecoder = DeviceCodecCapabilities.isHardwareDecoderName(decoderName),
            )
        }
    }

    override fun onVideoInputFormatChanged(
        eventTime: AnalyticsListener.EventTime,
        format: Format,
        decoderReuseEvaluation: DecoderReuseEvaluation?,
    ) {
        val rawBitrate = when {
            format.bitrate != Format.NO_VALUE && format.bitrate > 0 -> format.bitrate
            format.averageBitrate != Format.NO_VALUE && format.averageBitrate > 0 -> format.averageBitrate
            format.peakBitrate != Format.NO_VALUE && format.peakBitrate > 0 -> format.peakBitrate
            else -> null
        }
        val hdr = format.colorInfo?.let { detectHdrLabel(it) } ?: "SDR"
        _snapshot.update {
            it.copy(
                width = if (format.width > 0) format.width else it.width,
                height = if (format.height > 0) format.height else it.height,
                frameRate = if (format.frameRate > 0f) format.frameRate else it.frameRate,
                videoCodec = format.sampleMimeType?.substringAfter('/')?.uppercase(Locale.US)
                    ?: format.codecs?.uppercase(Locale.US)
                    ?: it.videoCodec,
                videoBitrateKbps = rawBitrate?.let { b -> b / 1000 } ?: it.videoBitrateKbps,
                hdrMode = hdr,
            )
        }
    }

    override fun onAudioInputFormatChanged(
        eventTime: AnalyticsListener.EventTime,
        format: Format,
        decoderReuseEvaluation: DecoderReuseEvaluation?,
    ) {
        val rawBitrate = when {
            format.bitrate != Format.NO_VALUE && format.bitrate > 0 -> format.bitrate
            format.averageBitrate != Format.NO_VALUE && format.averageBitrate > 0 -> format.averageBitrate
            else -> null
        }
        _snapshot.update {
            it.copy(
                audioCodec = format.sampleMimeType?.substringAfter('/')?.uppercase(Locale.US)
                    ?: format.codecs?.uppercase(Locale.US)
                    ?: it.audioCodec,
                audioBitrateKbps = rawBitrate?.let { b -> b / 1000 } ?: it.audioBitrateKbps,
                audioSampleRateHz = format.sampleRate.takeIf { sr -> sr > 0 } ?: it.audioSampleRateHz,
                audioChannels = format.channelCount.takeIf { ch -> ch > 0 } ?: it.audioChannels,
            )
        }
    }

    override fun onVideoSizeChanged(
        eventTime: AnalyticsListener.EventTime,
        videoSize: VideoSize,
    ) {
        if (videoSize.width > 0 && videoSize.height > 0) {
            _snapshot.update { it.copy(width = videoSize.width, height = videoSize.height) }
        }
    }

    override fun onDroppedVideoFrames(
        eventTime: AnalyticsListener.EventTime,
        droppedFrames: Int,
        elapsedMs: Long,
    ) {
        if (droppedFrames > 0) {
            _snapshot.update { it.copy(droppedFrames = it.droppedFrames + droppedFrames) }
        }
    }

    override fun onBandwidthEstimate(
        eventTime: AnalyticsListener.EventTime,
        totalLoadTimeMs: Int,
        totalBytesLoaded: Long,
        bitrateEstimate: Long,
    ) {
        if (bitrateEstimate > 0L) {
            _snapshot.update { it.copy(bandwidthEstimateKbps = (bitrateEstimate / 1000L).toInt()) }
        }
    }

    private fun detectHdrLabel(colorInfo: ColorInfo): String {
        return when (colorInfo.colorTransfer) {
            C.COLOR_TRANSFER_ST2084 -> "HDR10 (PQ)"
            C.COLOR_TRANSFER_HLG -> "HLG HDR"
            else -> "SDR"
        }
    }
}
