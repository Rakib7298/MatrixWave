/**
 * Matrix Wave Player — Universal Media3 + FFmpeg Video Playback Engine (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.video.engine

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.datasource.rtmp.RtmpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.hls.DefaultHlsExtractorFactory
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.exoplayer.smoothstreaming.SsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import com.beatwave.music.video.vault.VaultMediaLocker
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FFmpegOnlyRenderersFactory
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import okhttp3.OkHttpClient
import org.json.JSONObject
import java.util.concurrent.TimeUnit

enum class VideoDecoderMode(val key: String, val label: String) {
    AUTO("AUTO", "Auto (HW + FFmpeg Fallback)"),
    HARDWARE_ONLY("HARDWARE", "Hardware Priority"),
    SOFTWARE_FFMPEG("SOFTWARE_FFMPEG", "Software (FFmpeg)");

    companion object {
        fun fromKey(raw: String?): VideoDecoderMode =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

object UniversalVideoPlayerFactory {

    const val USER_AGENT = "MatrixWavePlayer/2.0 (Android; Universal Media3)"

    @OptIn(UnstableApi::class)
    fun createPlayer(
        context: Context,
        decoderMode: VideoDecoderMode = VideoDecoderMode.AUTO,
        isLiveProfile: Boolean = false,
    ): ExoPlayer {
        val renderersFactory = buildRenderersFactory(context, decoderMode)
        val loadControl = buildAdaptiveLoadControl(isLiveProfile)
        val trackSelector = DefaultTrackSelector(context).apply {
            setParameters(
                buildUponParameters()
                    .setAllowVideoMixedMimeTypeAdaptiveness(true)
                    .setAllowAudioMixedMimeTypeAdaptiveness(true)
                    .setAllowAudioMixedSampleRateAdaptiveness(true)
                    .setAllowAudioMixedChannelCountAdaptiveness(true)
                    .setExceedVideoConstraintsIfNecessary(true)
                    .setExceedRendererCapabilitiesIfNecessary(true),
            )
        }

        val httpFactory = buildHttpDataSourceFactory(emptyMap())
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
        val extractorsFactory = buildResilientExtractorsFactory()

        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)
            .setLoadErrorHandlingPolicy(AdaptiveLoadErrorPolicy())

        return ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setTrackSelector(trackSelector)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
    }

    @OptIn(UnstableApi::class)
    fun buildRenderersFactory(
        context: Context,
        decoderMode: VideoDecoderMode,
    ): RenderersFactory {
        val ffmpegReady = DeviceCodecCapabilities.isFfmpegAvailable()
        return when {
            decoderMode == VideoDecoderMode.SOFTWARE_FFMPEG && ffmpegReady -> {
                runCatching {
                    FFmpegOnlyRenderersFactory(context)
                }.getOrElse {
                    DefaultRenderersFactory(context)
                        .setEnableDecoderFallback(true)
                        .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
                }
            }
            ffmpegReady -> {
                val extensionMode = when (decoderMode) {
                    VideoDecoderMode.HARDWARE_ONLY -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF
                    VideoDecoderMode.SOFTWARE_FFMPEG -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
                    VideoDecoderMode.AUTO -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
                }
                runCatching {
                    NextRenderersFactory(context)
                        .setEnableDecoderFallback(true)
                        .setExtensionRendererMode(extensionMode)
                }.getOrElse {
                    DefaultRenderersFactory(context)
                        .setEnableDecoderFallback(true)
                        .setExtensionRendererMode(extensionMode)
                }
            }
            else -> {
                DefaultRenderersFactory(context)
                    .setEnableDecoderFallback(true)
                    .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)
            }
        }
    }

    @OptIn(UnstableApi::class)
    fun buildAdaptiveLoadControl(isLiveProfile: Boolean): DefaultLoadControl {
        return if (isLiveProfile) {
            // Fast IPTV startup & resilient live edge buffering
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    /* minBufferMs = */ 8_000,
                    /* maxBufferMs = */ 30_000,
                    /* bufferForPlaybackMs = */ 1_200,
                    /* bufferForPlaybackAfterRebufferMs = */ 2_500,
                )
                .setPrioritizeTimeOverSizeThresholds(true)
                .build()
        } else {
            // Smooth 4K/HEVC local & VOD adaptive buffering
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    /* minBufferMs = */ 15_000,
                    /* maxBufferMs = */ 60_000,
                    /* bufferForPlaybackMs = */ 1_500,
                    /* bufferForPlaybackAfterRebufferMs = */ 3_500,
                )
                .setPrioritizeTimeOverSizeThresholds(true)
                .build()
        }
    }

    @OptIn(UnstableApi::class)
    fun buildResilientExtractorsFactory(): DefaultExtractorsFactory =
        DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setConstantBitrateSeekingAlwaysEnabled(true)
            .setTsExtractorFlags(
                DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                    DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS,
            )

    @OptIn(UnstableApi::class)
    fun buildHttpDataSourceFactory(headers: Map<String, String>): OkHttpDataSource.Factory {
        val okClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
        val ua = headers.entries.firstOrNull { it.key.equals("user-agent", ignoreCase = true) }?.value
            ?: USER_AGENT
        val filteredHeaders = headers.filterKeys { !it.equals("user-agent", ignoreCase = true) }
        return OkHttpDataSource.Factory(okClient)
            .setUserAgent(ua)
            .apply {
                if (filteredHeaders.isNotEmpty()) {
                    setDefaultRequestProperties(filteredHeaders)
                }
            }
    }

    @OptIn(UnstableApi::class)
    fun buildMediaSource(
        context: Context,
        uri: String,
        headers: Map<String, String> = emptyMap(),
    ): MediaSource {
        val lower = uri.lowercase().substringBefore('?').substringBefore('#')
        val mediaItemBuilder = MediaItem.Builder().setUri(uri)
        when {
            lower.endsWith(".m3u8") -> mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
            lower.endsWith(".mpd") -> mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_MPD)
            lower.endsWith(".ism") || lower.endsWith(".ism/manifest") -> mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_SS)
        }
        val mediaItem = mediaItemBuilder.build()
        val errorPolicy = AdaptiveLoadErrorPolicy()

        if (VaultMediaLocker.isVaultUri(uri)) {
            return ProgressiveMediaSource.Factory(
                VaultMediaLocker.createDataSourceFactory(context),
                buildResilientExtractorsFactory(),
            )
                .setLoadErrorHandlingPolicy(errorPolicy)
                .createMediaSource(mediaItem)
        }

        if (lower.startsWith("rtsp://")) {
            return RtspMediaSource.Factory()
                .setForceUseRtpTcp(true)
                .createMediaSource(mediaItem)
        }

        if (lower.startsWith("rtmp://") || lower.startsWith("rtmps://")) {
            val rtmpFactory = RtmpDataSource.Factory()
            return ProgressiveMediaSource.Factory(rtmpFactory, buildResilientExtractorsFactory())
                .setLoadErrorHandlingPolicy(errorPolicy)
                .createMediaSource(mediaItem)
        }

        val httpFactory = buildHttpDataSourceFactory(headers)
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)

        return when {
            lower.endsWith(".m3u8") || lower.contains("/hls/") -> {
                HlsMediaSource.Factory(dataSourceFactory)
                    .setExtractorFactory(
                        DefaultHlsExtractorFactory(
                            DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                                DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS,
                            /* exposeCea608WhenMissingDeclarations = */ true,
                        ),
                    )
                    .setAllowChunklessPreparation(true)
                    .setLoadErrorHandlingPolicy(errorPolicy)
                    .createMediaSource(mediaItem)
            }
            lower.endsWith(".mpd") || lower.contains("/dash/") -> {
                DashMediaSource.Factory(dataSourceFactory)
                    .setLoadErrorHandlingPolicy(errorPolicy)
                    .createMediaSource(mediaItem)
            }
            lower.endsWith(".ism") || lower.endsWith(".ism/manifest") -> {
                SsMediaSource.Factory(dataSourceFactory)
                    .setLoadErrorHandlingPolicy(errorPolicy)
                    .createMediaSource(mediaItem)
            }
            else -> {
                DefaultMediaSourceFactory(dataSourceFactory, buildResilientExtractorsFactory())
                    .setLoadErrorHandlingPolicy(errorPolicy)
                    .createMediaSource(mediaItem)
            }
        }
    }

    fun isDecoderError(error: PlaybackException): Boolean {
        return error.errorCode in setOf(
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
            PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED,
            PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED,
        )
    }

    fun isTransientNetworkError(error: PlaybackException): Boolean {
        return error.errorCode in setOf(
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
            PlaybackException.ERROR_CODE_TIMEOUT,
        )
    }

    fun parseHeadersJson(json: String?): Map<String, String> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optString(k)
                    if (k.isNotBlank() && v.isNotBlank()) put(k, v)
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun encodeHeadersJson(headers: Map<String, String>): String? {
        if (headers.isEmpty()) return null
        val obj = JSONObject()
        headers.forEach { (k, v) ->
            if (k.isNotBlank() && v.isNotBlank()) obj.put(k, v)
        }
        return if (obj.length() > 0) obj.toString() else null
    }
}

@OptIn(UnstableApi::class)
private class AdaptiveLoadErrorPolicy : DefaultLoadErrorHandlingPolicy(4) {
    override fun getMinimumLoadableRetryCount(dataType: Int): Int = 4
}
