/**
 * Matrix Wave Player — Advanced Download Speed Accelerator Config (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.playback

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.content.getSystemService
import com.beatwave.music.constants.DownloadChunkedThrottleBypassKey
import com.beatwave.music.constants.DownloadFastTranscodeKey
import com.beatwave.music.constants.DownloadParallelTracksKey
import com.beatwave.music.constants.DownloadSpeedProfileKey
import com.beatwave.music.constants.DownloadTurboSegmentsKey
import com.beatwave.music.utils.dataStore
import com.beatwave.music.utils.get

/**
 * User-selectable download acceleration profiles controlling concurrent tracks,
 * IDM-style multi-connection HTTP Range segments, CDN chunked prefetch size,
 * I/O buffers, and transcoding speed.
 */
enum class DownloadSpeedProfile(
    val displayName: String,
    val shortBadge: String,
    val subtitle: String,
    val defaultParallelTracks: Int,
    val defaultParallelFileTasks: Int,
    val defaultSegmentsPerFile: Int,
    val chunkSizeBytes: Int,
    val ioBufferBytes: Int,
    val prewarmLookahead: Int,
) {
    BALANCED(
        displayName = "Balanced",
        shortBadge = "BALANCED",
        subtitle = "3 tracks · 2× segments · battery friendly",
        defaultParallelTracks = 3,
        defaultParallelFileTasks = 2,
        defaultSegmentsPerFile = 2,
        chunkSizeBytes = 768 * 1024,
        ioBufferBytes = 128 * 1024,
        prewarmLookahead = 2,
    ),
    TURBO(
        displayName = "Turbo",
        shortBadge = "TURBO",
        subtitle = "6 tracks · 4× segments · CDN throttle bypass",
        defaultParallelTracks = 6,
        defaultParallelFileTasks = 3,
        defaultSegmentsPerFile = 4,
        chunkSizeBytes = 1024 * 1024,
        ioBufferBytes = 256 * 1024,
        prewarmLookahead = 4,
    ),
    ULTRA(
        displayName = "Ultra",
        shortBadge = "ULTRA",
        subtitle = "8 tracks · 8× segments · max bandwidth",
        defaultParallelTracks = 8,
        defaultParallelFileTasks = 4,
        defaultSegmentsPerFile = 8,
        chunkSizeBytes = 1536 * 1024,
        ioBufferBytes = 512 * 1024,
        prewarmLookahead = 6,
    ),
    ADAPTIVE(
        displayName = "Auto",
        shortBadge = "AUTO",
        subtitle = "Scales dynamically for Wi-Fi, 5G & 4G",
        defaultParallelTracks = 6,
        defaultParallelFileTasks = 3,
        defaultSegmentsPerFile = 4,
        chunkSizeBytes = 1024 * 1024,
        ioBufferBytes = 256 * 1024,
        prewarmLookahead = 4,
    ),
    ;

    companion object {
        fun fromStored(raw: String?): DownloadSpeedProfile =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TURBO
    }
}

data class DownloadAcceleratorConfig(
    val selectedProfile: DownloadSpeedProfile = DownloadSpeedProfile.TURBO,
    val effectiveProfile: DownloadSpeedProfile = DownloadSpeedProfile.TURBO,
    val maxParallelTracks: Int = DownloadSpeedProfile.TURBO.defaultParallelTracks,
    val maxParallelFileTasks: Int = DownloadSpeedProfile.TURBO.defaultParallelFileTasks,
    val segmentsPerFile: Int = DownloadSpeedProfile.TURBO.defaultSegmentsPerFile,
    val chunkSizeBytes: Int = DownloadSpeedProfile.TURBO.chunkSizeBytes,
    val ioBufferBytes: Int = DownloadSpeedProfile.TURBO.ioBufferBytes,
    val prewarmLookahead: Int = DownloadSpeedProfile.TURBO.prewarmLookahead,
    val chunkedThrottleBypass: Boolean = true,
    val fastMp3Transcode: Boolean = true,
    val maxRetriesPerSegment: Int = 3,
) {
    val badgeText: String
        get() = if (segmentsPerFile > 1) {
            "${effectiveProfile.shortBadge} · ${segmentsPerFile}×"
        } else {
            effectiveProfile.shortBadge
        }

    companion object {
        const val MIN_PARALLEL_TRACKS = 1
        const val MAX_PARALLEL_TRACKS = 8
        const val MIN_SEGMENTS = 1
        const val MAX_SEGMENTS = 8

        /**
         * Resolves effective runtime settings from DataStore preferences + current network capabilities.
         * Passing `overrideParallelTracks <= 0` or `overrideSegments <= 0` uses the profile default.
         */
        fun resolve(context: Context): DownloadAcceleratorConfig {
            val store = context.dataStore
            val profile = DownloadSpeedProfile.fromStored(
                store.get(DownloadSpeedProfileKey, DownloadSpeedProfile.TURBO.name),
            )
            val customParallel = store.get(DownloadParallelTracksKey, 0)
            val customSegments = store.get(DownloadTurboSegmentsKey, 0)
            val chunkedBypass = store.get(DownloadChunkedThrottleBypassKey, true)
            val fastTranscode = store.get(DownloadFastTranscodeKey, true)

            val cm = context.getSystemService<ConnectivityManager>()
            val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
            val isUnmeteredWifi = caps != null &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) &&
                (
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                    )
            val downstreamKbps = caps?.linkDownstreamBandwidthKbps ?: 0

            return resolvePure(
                selectedProfile = profile,
                customParallelTracks = customParallel,
                customSegmentsPerFile = customSegments,
                chunkedThrottleBypass = chunkedBypass,
                fastMp3Transcode = fastTranscode,
                isUnmeteredWifi = isUnmeteredWifi,
                downstreamBandwidthKbps = downstreamKbps,
            )
        }

        fun resolvePure(
            selectedProfile: DownloadSpeedProfile,
            customParallelTracks: Int = 0,
            customSegmentsPerFile: Int = 0,
            chunkedThrottleBypass: Boolean = true,
            fastMp3Transcode: Boolean = true,
            isUnmeteredWifi: Boolean = true,
            downstreamBandwidthKbps: Int = 50_000,
        ): DownloadAcceleratorConfig {
            val effective = when (selectedProfile) {
                DownloadSpeedProfile.ADAPTIVE -> when {
                    isUnmeteredWifi && (downstreamBandwidthKbps <= 0 || downstreamBandwidthKbps >= 30_000) ->
                        DownloadSpeedProfile.ULTRA
                    isUnmeteredWifi || downstreamBandwidthKbps >= 15_000 ->
                        DownloadSpeedProfile.TURBO
                    else ->
                        DownloadSpeedProfile.BALANCED
                }
                else -> selectedProfile
            }

            val parallelTracks = if (customParallelTracks in MIN_PARALLEL_TRACKS..MAX_PARALLEL_TRACKS) {
                customParallelTracks
            } else {
                effective.defaultParallelTracks
            }

            val segments = if (customSegmentsPerFile in MIN_SEGMENTS..MAX_SEGMENTS) {
                customSegmentsPerFile
            } else {
                effective.defaultSegmentsPerFile
            }

            return DownloadAcceleratorConfig(
                selectedProfile = selectedProfile,
                effectiveProfile = effective,
                maxParallelTracks = parallelTracks,
                maxParallelFileTasks = effective.defaultParallelFileTasks,
                segmentsPerFile = segments,
                chunkSizeBytes = effective.chunkSizeBytes,
                ioBufferBytes = effective.ioBufferBytes,
                prewarmLookahead = effective.prewarmLookahead,
                chunkedThrottleBypass = chunkedThrottleBypass,
                fastMp3Transcode = fastMp3Transcode,
            )
        }
    }
}
