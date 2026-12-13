/**
 * Matrix Wave Player — Device Codec & Container Capability Inspector (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.video.engine

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import androidx.compose.runtime.Immutable
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegLibrary

@Immutable
data class CodecCapabilityInfo(
    val displayName: String,
    val mimeType: String,
    val isVideo: Boolean,
    val hardwareDecoders: List<String>,
    val softwareDecoders: List<String>,
    val ffmpegSupported: Boolean,
) {
    val hasHardware: Boolean get() = hardwareDecoders.isNotEmpty()
    val hasSoftware: Boolean get() = softwareDecoders.isNotEmpty() || ffmpegSupported
    val isSupported: Boolean get() = hasHardware || hasSoftware

    val badgeLabel: String
        get() = when {
            hasHardware && ffmpegSupported -> "HW + FFmpeg"
            hasHardware -> "HW"
            ffmpegSupported -> "SW (FFmpeg)"
            softwareDecoders.isNotEmpty() -> "SW"
            else -> "Unsupported"
        }
}

@Immutable
data class ContainerSupportInfo(
    val extension: String,
    val label: String,
    val supported: Boolean,
    val note: String,
)

object DeviceCodecCapabilities {

    private val priorityVideoCodecs: List<Pair<String, String>> = listOf(
        "H.264 / AVC" to "video/avc",
        "H.265 / HEVC (incl. H.265+)" to "video/hevc",
        "MPEG-4" to "video/mp4v-es",
        "MPEG-2" to "video/mpeg2",
        "VP8" to "video/x-vnd.on2.vp8",
        "VP9" to "video/x-vnd.on2.vp9",
        "AV1" to "video/av01",
        "RAW Video" to "video/raw",
    )

    private val priorityAudioCodecs: List<Pair<String, String>> = listOf(
        "AAC" to "audio/mp4a-latm",
        "MP3" to "audio/mpeg",
        "Opus" to "audio/opus",
        "Vorbis" to "audio/vorbis",
        "FLAC" to "audio/flac",
        "AC-3 (Dolby Digital)" to "audio/ac3",
        "E-AC-3 (Dolby Digital+)" to "audio/eac3",
        "DTS" to "audio/vnd.dts",
        "TrueHD" to "audio/true-hd",
        "ALAC" to "audio/alac",
        "WMA" to "audio/x-ms-wma",
    )

    val supportedContainers: List<ContainerSupportInfo> = listOf(
        ContainerSupportInfo("mp4", "MP4", true, "Full Media3 + HW/SW"),
        ContainerSupportInfo("m4v", "M4V", true, "Full Media3 + HW/SW"),
        ContainerSupportInfo("mkv", "MKV (Matroska)", true, "Full Media3 + FFmpeg audio/video"),
        ContainerSupportInfo("webm", "WebM", true, "VP8/VP9/AV1 + Opus/Vorbis"),
        ContainerSupportInfo("avi", "AVI", true, "Media3 AVI extractor + FFmpeg fallback"),
        ContainerSupportInfo("mov", "MOV (QuickTime)", true, "Full MP4/MOV extractor"),
        ContainerSupportInfo("flv", "FLV", true, "Media3 FLV extractor"),
        ContainerSupportInfo("ts", "TS (MPEG-TS)", true, "Resilient IPTV TS extractor"),
        ContainerSupportInfo("mts", "MTS", true, "MPEG-TS container"),
        ContainerSupportInfo("m2ts", "M2TS", true, "Blu-ray MPEG-TS container"),
        ContainerSupportInfo("mpg", "MPG", true, "MPEG-PS extractor + FFmpeg"),
        ContainerSupportInfo("mpeg", "MPEG", true, "MPEG-PS extractor + FFmpeg"),
        ContainerSupportInfo("3gp", "3GP", true, "MP4/3GP container"),
        ContainerSupportInfo("vob", "VOB", true, "MPEG-PS / DVD VOB (unencrypted)"),
        ContainerSupportInfo("ogv", "OGV", true, "Ogg container (best-effort Theora/Vorbis)"),
        ContainerSupportInfo("wmv", "WMV", false, "ASF/WMV container requires external ASF demuxer; unsupported streams fail gracefully"),
        ContainerSupportInfo("asf", "ASF", false, "ASF container limited by Media3 extractor availability"),
        ContainerSupportInfo("m3u8", "HLS / M3U8", true, "Adaptive HLS + Live IPTV"),
        ContainerSupportInfo("mpd", "DASH / MPD", true, "Adaptive MPEG-DASH"),
        ContainerSupportInfo("ism", "SmoothStreaming", true, "Adaptive SmoothStreaming"),
        ContainerSupportInfo("rtsp", "RTSP", true, "Live RTSP stream"),
        ContainerSupportInfo("rtmp", "RTMP", true, "Live RTMP stream"),
    )

    fun isFfmpegAvailable(): Boolean = runCatching { FfmpegLibrary.isAvailable() }.getOrDefault(false)

    fun isFfmpegSupportedMime(mimeType: String): Boolean {
        if (!isFfmpegAvailable()) return false
        return runCatching { FfmpegLibrary.supportsFormat(mimeType) }.getOrDefault(false)
    }

    fun inspectDeviceCodecs(): List<CodecCapabilityInfo> {
        val codecInfos: Array<MediaCodecInfo> = runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
        }.getOrDefault(emptyArray())

        val hwByMime = mutableMapOf<String, MutableList<String>>()
        val swByMime = mutableMapOf<String, MutableList<String>>()

        for (info in codecInfos) {
            if (info.isEncoder) continue
            val isHw = isHardwareAcceleratedDecoder(info)
            for (type in info.supportedTypes) {
                val key = type.lowercase()
                val target = if (isHw) hwByMime else swByMime
                target.getOrPut(key) { mutableListOf() }.add(info.name)
            }
        }

        val results = mutableListOf<CodecCapabilityInfo>()
        for ((label, mime) in priorityVideoCodecs) {
            results += CodecCapabilityInfo(
                displayName = label,
                mimeType = mime,
                isVideo = true,
                hardwareDecoders = hwByMime[mime].orEmpty().distinct(),
                softwareDecoders = swByMime[mime].orEmpty().distinct(),
                ffmpegSupported = isFfmpegSupportedMime(mime),
            )
        }
        for ((label, mime) in priorityAudioCodecs) {
            results += CodecCapabilityInfo(
                displayName = label,
                mimeType = mime,
                isVideo = false,
                hardwareDecoders = hwByMime[mime].orEmpty().distinct(),
                softwareDecoders = swByMime[mime].orEmpty().distinct(),
                ffmpegSupported = isFfmpegSupportedMime(mime),
            )
        }
        return results
    }

    fun detectContainerLabel(uri: String): String {
        val lower = uri.lowercase().substringBefore('?').substringBefore('#')
        return when {
            lower.startsWith("rtsp://") -> "RTSP"
            lower.startsWith("rtmp://") || lower.startsWith("rtmps://") -> "RTMP"
            lower.endsWith(".m3u8") || lower.contains("/hls/") -> "HLS"
            lower.endsWith(".mpd") || lower.contains("/dash/") -> "DASH"
            lower.endsWith(".ism") || lower.endsWith(".ism/manifest") -> "SmoothStreaming"
            else -> {
                val ext = lower.substringAfterLast('.', "")
                supportedContainers.firstOrNull { it.extension == ext }?.label
                    ?: ext.uppercase().ifBlank { "STREAM" }
            }
        }
    }

    fun checkCompatibilityWarning(uri: String): String? {
        val lower = uri.lowercase().substringBefore('?').substringBefore('#')
        val ext = lower.substringAfterLast('.', "")
        val info = supportedContainers.firstOrNull { it.extension == ext }
        return if (info != null && !info.supported) {
            "${info.label}: ${info.note}"
        } else {
            null
        }
    }

    fun isHardwareDecoderName(decoderName: String?): Boolean {
        if (decoderName.isNullOrBlank()) return false
        val lower = decoderName.lowercase()
        if (lower.contains("ffmpeg") || lower.contains("dav1d") || lower.contains("libvpx") || lower.contains("sw")) {
            return false
        }
        if (lower.startsWith("omx.google.") || lower.startsWith("c2.android.") || lower.contains(".sw.")) {
            return false
        }
        return true
    }

    private fun isHardwareAcceleratedDecoder(info: MediaCodecInfo): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            info.isHardwareAccelerated && !info.isSoftwareOnly
        } else {
            val name = info.name.lowercase()
            !name.startsWith("omx.google.") && !name.startsWith("c2.android.") && !name.contains(".sw.")
        }
    }
}
