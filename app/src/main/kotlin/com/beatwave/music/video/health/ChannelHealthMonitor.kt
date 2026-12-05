/**
 * Matrix Wave — Video & IPTV Module (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.video.health

import com.beatwave.music.video.data.ChannelHealthStates
import com.beatwave.music.video.data.IptvChannelEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

enum class ChannelSortMode(val label: String) {
    BEST_CONNECTION("Best Connection"),
    RECENTLY_ACTIVE("Recently Active"),
    NAME("Channel Name"),
    RECENTLY_ADDED("Recently Added"),
    FAVORITES("Favorites"),
    CUSTOM_ORDER("Custom Order"),
}

data class ChannelProbeResult(
    val channelId: String,
    val status: String,
    val connectTimeMs: Long?,
    val httpCode: Int? = null,
    val testedAt: Long = System.currentTimeMillis(),
)

/**
 * Pure, unit-testable channel sorting engine operating strictly on real measured telemetry.
 * Never fabricates latency values or fake scores for untested channels.
 */
object ChannelRanking {

    fun sort(
        channels: List<IptvChannelEntity>,
        mode: ChannelSortMode,
    ): List<IptvChannelEntity> = when (mode) {
        ChannelSortMode.BEST_CONNECTION -> channels.sortedWith(
            compareBy<IptvChannelEntity> { healthTier(it.healthStatus) }
                .thenByDescending { it.isFavorite }
                .thenBy { effectiveResponseMs(it) }
                .thenByDescending { reliabilityRatio(it) }
                .thenBy { it.name.lowercase() },
        )

        ChannelSortMode.RECENTLY_ACTIVE -> channels.sortedWith(
            compareByDescending<IptvChannelEntity> { it.lastPlayedAt ?: 0L }
                .thenBy { healthTier(it.healthStatus) }
                .thenBy { it.name.lowercase() },
        )

        ChannelSortMode.NAME -> channels.sortedBy { it.name.lowercase() }

        ChannelSortMode.RECENTLY_ADDED -> channels.sortedByDescending { it.addedAt }

        ChannelSortMode.FAVORITES -> channels.sortedWith(
            compareByDescending<IptvChannelEntity> { it.isFavorite }
                .thenBy { healthTier(it.healthStatus) }
                .thenBy { it.name.lowercase() },
        )

        ChannelSortMode.CUSTOM_ORDER -> channels.sortedWith(
            compareBy<IptvChannelEntity> { it.customOrder }
                .thenBy { it.name.lowercase() },
        )
    }

    private fun healthTier(status: String): Int = when (status) {
        ChannelHealthStates.ONLINE -> 0
        ChannelHealthStates.UNTESTED -> 1
        ChannelHealthStates.TIMEOUT -> 2
        ChannelHealthStates.UNREACHABLE,
        ChannelHealthStates.ERROR,
        -> 3
        else -> 2
    }

    /**
     * Prefers real measured player startup time when available, otherwise real HTTP connect time.
     * Untested channels sort after measured online channels.
     */
    private fun effectiveResponseMs(ch: IptvChannelEntity): Long =
        ch.startupTimeMs ?: ch.connectTimeMs ?: Long.MAX_VALUE

    private fun reliabilityRatio(ch: IptvChannelEntity): Double {
        val total = ch.successCount + ch.failureCount
        return if (total <= 0) 0.5 else ch.successCount.toDouble() / total.toDouble()
    }
}

/**
 * Bounded, rate-limited real HTTP reachability and connection-response-time prober.
 *
 * - Strictly differentiates HTTP connection response time from actual live stream delay.
 * - Uses concurrency cap (4) and batch limit (default 30) to respect providers and battery.
 * - Never invents ping values or quality scores.
 */
@Singleton
class ChannelHealthMonitor @Inject constructor() {

    private val probeClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun probeChannel(channel: IptvChannelEntity): ChannelProbeResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val url = channel.streamUrl
        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
            return@withContext ChannelProbeResult(
                channelId = channel.id,
                status = ChannelHealthStates.UNTESTED,
                connectTimeMs = null,
                testedAt = now,
            )
        }

        val startNs = System.nanoTime()
        try {
            // Try lightweight HEAD first; some IPTV servers reject HEAD with 405/403 so fall back to ranged GET.
            val headReq = Request.Builder()
                .url(url)
                .head()
                .header("User-Agent", "MatrixWave/1.0.1")
                .build()

            val headResult = runCatching {
                probeClient.newCall(headReq).execute().use { resp ->
                    val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                    resp.code to elapsedMs
                }
            }

            if (headResult.isSuccess) {
                val (code, elapsedMs) = headResult.getOrThrow()
                if (code in 200..399) {
                    return@withContext ChannelProbeResult(
                        channelId = channel.id,
                        status = ChannelHealthStates.ONLINE,
                        connectTimeMs = elapsedMs,
                        httpCode = code,
                        testedAt = now,
                    )
                }
                if (code != 405 && code != 403 && code != 501) {
                    return@withContext ChannelProbeResult(
                        channelId = channel.id,
                        status = ChannelHealthStates.UNREACHABLE,
                        connectTimeMs = elapsedMs,
                        httpCode = code,
                        testedAt = now,
                    )
                }
            }

            // Fallback: 1-byte ranged GET (reads response headers only without downloading stream body)
            val getStartNs = System.nanoTime()
            val getReq = Request.Builder()
                .url(url)
                .get()
                .header("User-Agent", "MatrixWave/1.0.1")
                .header("Range", "bytes=0-0")
                .build()

            probeClient.newCall(getReq).execute().use { resp ->
                val elapsedMs = ((System.nanoTime() - getStartNs) / 1_000_000L).coerceAtLeast(1L)
                val status = if (resp.code in 200..399) {
                    ChannelHealthStates.ONLINE
                } else {
                    ChannelHealthStates.UNREACHABLE
                }
                ChannelProbeResult(
                    channelId = channel.id,
                    status = status,
                    connectTimeMs = elapsedMs,
                    httpCode = resp.code,
                    testedAt = now,
                )
            }
        } catch (_: SocketTimeoutException) {
            ChannelProbeResult(
                channelId = channel.id,
                status = ChannelHealthStates.TIMEOUT,
                connectTimeMs = null,
                testedAt = now,
            )
        } catch (_: Exception) {
            ChannelProbeResult(
                channelId = channel.id,
                status = ChannelHealthStates.UNREACHABLE,
                connectTimeMs = null,
                testedAt = now,
            )
        }
    }

    /**
     * Probes up to [maxBatch] channels concurrently (max 4 simultaneous sockets) and reports progress.
     */
    suspend fun probeBatch(
        channels: List<IptvChannelEntity>,
        maxBatch: Int = 30,
        onResult: suspend (ChannelProbeResult) -> Unit,
    ): List<ChannelProbeResult> = coroutineScope {
        val semaphore = Semaphore(4)
        val targets = channels.take(maxBatch)
        targets.map { ch ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    val res = probeChannel(ch)
                    onResult(res)
                    res
                }
            }
        }.awaitAll()
    }
}
