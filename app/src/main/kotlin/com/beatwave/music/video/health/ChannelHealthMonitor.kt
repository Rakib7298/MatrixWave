/**
 * Matrix Wave — Upgraded Real IPTV Channel Health Monitor & Ranking Engine (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.video.health

import com.beatwave.music.video.data.ChannelHealthStates
import com.beatwave.music.video.data.IptvChannelEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

enum class ChannelSortMode(val label: String) {
    CUSTOM_ORDER("Persistent Order"),
    PERSISTENT_NUMBER("Channel Number"),
    FAVORITES("Favorites"),
    NAME("Channel Name"),
    RECENTLY_ADDED("Recently Added"),
    RECENTLY_ACTIVE("Recently Active"),
    BEST_CONNECTION("Best Connection"),
}

data class ChannelProbeResult(
    val channelId: String,
    val status: String,
    val connectTimeMs: Long?,
    val httpCode: Int? = null,
    val detectedResolution: String? = null,
    val testedAt: Long = System.currentTimeMillis(),
)

data class HlsInspectionOutcome(
    val isPlayableManifest: Boolean,
    val isHtmlErrorPage: Boolean,
    val maxResolutionLabel: String?,
)

/**
 * Pure, unit-testable validator for HTTP stream & HLS manifest probe snippets.
 *
 * Prevents false-positive "ONLINE" results when an IPTV server returns HTTP 200 with an
 * HTML error/parking/Cloudflare page, and extracts real stream resolution from HLS master
 * playlists (`#EXT-X-STREAM-INF:...RESOLUTION=1920x1080`).
 */
object HlsManifestInspector {

    private val RESOLUTION_REGEX = Regex("""RESOLUTION\s*=\s*(\d{3,4})x(\d{3,4})""", RegexOption.IGNORE_CASE)

    fun looksLikeHlsUrl(url: String): Boolean {
        val clean = url.substringBefore('?').substringBefore('#').lowercase()
        return clean.endsWith(".m3u8") || clean.endsWith(".m3u") || "/hls/" in clean
    }

    fun inspect(
        contentType: String?,
        bodySnippet: String?,
        expectHlsManifest: Boolean,
    ): HlsInspectionOutcome {
        val ct = contentType.orEmpty().lowercase()
        val trimmed = bodySnippet.orEmpty().trimStart()
        val lowerStart = trimmed.take(256).lowercase()

        val htmlBody = lowerStart.startsWith("<!doctype html") ||
            lowerStart.startsWith("<html") ||
            lowerStart.startsWith("<head") ||
            lowerStart.startsWith("<body")
        val htmlContentType = "text/html" in ct || "application/xhtml" in ct

        if (htmlBody || (htmlContentType && !trimmed.startsWith("#EXTM3U"))) {
            return HlsInspectionOutcome(
                isPlayableManifest = false,
                isHtmlErrorPage = true,
                maxResolutionLabel = null,
            )
        }

        if (trimmed.startsWith("#EXTM3U")) {
            return HlsInspectionOutcome(
                isPlayableManifest = true,
                isHtmlErrorPage = false,
                maxResolutionLabel = extractHighestResolution(trimmed),
            )
        }

        if (expectHlsManifest) {
            // URL explicitly ended in .m3u8/.m3u but body did not contain #EXTM3U
            val isMediaBinary = ct.startsWith("video/") ||
                ct.startsWith("audio/") ||
                "mpegurl" in ct ||
                "application/octet-stream" in ct ||
                "mp2t" in ct
            return HlsInspectionOutcome(
                isPlayableManifest = isMediaBinary,
                isHtmlErrorPage = false,
                maxResolutionLabel = null,
            )
        }

        return HlsInspectionOutcome(
            isPlayableManifest = true,
            isHtmlErrorPage = false,
            maxResolutionLabel = null,
        )
    }

    fun extractHighestResolution(manifestSnippet: String): String? {
        var maxHeight = 0
        var maxWidth = 0
        RESOLUTION_REGEX.findAll(manifestSnippet).forEach { m ->
            val w = m.groupValues[1].toIntOrNull() ?: 0
            val h = m.groupValues[2].toIntOrNull() ?: 0
            if (h > maxHeight || (h == maxHeight && w > maxWidth)) {
                maxHeight = h
                maxWidth = w
            }
        }
        val longest = maxOf(maxWidth, maxHeight)
        if (longest <= 0) return null
        return when {
            longest >= 3840 || maxHeight >= 2160 -> "4K"
            longest >= 2560 || maxHeight >= 1440 -> "2K"
            longest >= 1920 || maxHeight >= 1080 -> "1080p"
            longest >= 1280 || maxHeight >= 720 -> "720p"
            longest >= 854 || maxHeight >= 480 -> "480p"
            else -> "${minOf(maxWidth, maxHeight)}p"
        }
    }

    /**
     * Prioritizes untested channels first, then stale channels (oldest `lastTestedAt` first),
     * skipping freshly checked channels so repeated batch checks sweep through large playlists.
     */
    fun prioritizeUntestedAndStale(
        channels: List<IptvChannelEntity>,
        nowMs: Long = System.currentTimeMillis(),
        freshWindowMs: Long = 30 * 60 * 1000L,
    ): List<IptvChannelEntity> {
        val candidates = channels.filter { ch ->
            ch.healthStatus == ChannelHealthStates.UNTESTED ||
                ch.lastTestedAt == null ||
                (nowMs - ch.lastTestedAt) >= freshWindowMs
        }
        val base = if (candidates.isNotEmpty()) candidates else channels
        return base.sortedWith(
            compareBy<IptvChannelEntity> { it.healthStatus != ChannelHealthStates.UNTESTED }
                .thenByDescending { it.isFavorite }
                .thenBy { it.lastTestedAt ?: 0L }
                .thenBy { it.customOrder },
        )
    }
}

/**
 * Dictionary-based channel ordering engine.
 *
 * Guarantees:
 * - Favorite channels are ALWAYS pinned to the top across every view/mode.
 * - Ordering inside both Favorites and Non-Favorites stays completely stable regardless
 *   of background health checks, ping fluctuations, or playback events.
 * - Persistent channel numbers & user-defined positions are never altered by probes.
 */
object ChannelRanking {

    fun sort(
        channels: List<IptvChannelEntity>,
        mode: ChannelSortMode,
    ): List<IptvChannelEntity> {
        val baseComparator: Comparator<IptvChannelEntity> = when (mode) {
            ChannelSortMode.CUSTOM_ORDER -> compareByDescending<IptvChannelEntity> { it.isFavorite }
                .thenBy { if (it.isFavorite) (it.favoriteOrder ?: Int.MAX_VALUE) else it.customOrder }
                .thenBy { effectiveNumber(it) }
                .thenBy { it.customOrder }
                .thenBy { it.name.lowercase() }

            ChannelSortMode.PERSISTENT_NUMBER -> compareByDescending<IptvChannelEntity> { it.isFavorite }
                .thenBy { if (it.isFavorite) (it.favoriteOrder ?: Int.MAX_VALUE) else Int.MAX_VALUE }
                .thenBy { effectiveNumber(it) }
                .thenBy { it.customOrder }
                .thenBy { it.name.lowercase() }

            ChannelSortMode.FAVORITES -> compareByDescending<IptvChannelEntity> { it.isFavorite }
                .thenBy { if (it.isFavorite) (it.favoriteOrder ?: Int.MAX_VALUE) else it.customOrder }
                .thenBy { effectiveNumber(it) }
                .thenBy { it.name.lowercase() }

            ChannelSortMode.NAME -> compareByDescending<IptvChannelEntity> { it.isFavorite }
                .thenBy { if (it.isFavorite) (it.favoriteOrder ?: Int.MAX_VALUE) else Int.MAX_VALUE }
                .thenBy { it.name.lowercase() }
                .thenBy { effectiveNumber(it) }

            ChannelSortMode.RECENTLY_ADDED -> compareByDescending<IptvChannelEntity> { it.isFavorite }
                .thenBy { if (it.isFavorite) (it.favoriteOrder ?: Int.MAX_VALUE) else Int.MAX_VALUE }
                .thenByDescending { it.addedAt }
                .thenBy { effectiveNumber(it) }

            ChannelSortMode.RECENTLY_ACTIVE -> compareByDescending<IptvChannelEntity> { it.isFavorite }
                .thenByDescending { it.lastPlayedAt ?: 0L }
                .thenBy { effectiveNumber(it) }
                .thenBy { it.name.lowercase() }

            ChannelSortMode.BEST_CONNECTION -> compareByDescending<IptvChannelEntity> { it.isFavorite }
                .thenBy { healthTier(it.healthStatus) }
                .thenBy { effectiveResponseMs(it) }
                .thenByDescending { reliabilityRatio(it) }
                .thenBy { effectiveNumber(it) }
        }
        return channels.sortedWith(baseComparator)
    }

    private fun effectiveNumber(ch: IptvChannelEntity): Int =
        when {
            ch.persistentNumber > 0 -> ch.persistentNumber
            ch.channelNumber != null && ch.channelNumber > 0 -> ch.channelNumber
            else -> Int.MAX_VALUE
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

    private fun effectiveResponseMs(ch: IptvChannelEntity): Long =
        ch.startupTimeMs ?: ch.connectTimeMs ?: Long.MAX_VALUE

    private fun reliabilityRatio(ch: IptvChannelEntity): Double {
        val total = ch.successCount + ch.failureCount
        return if (total <= 0) 0.5 else ch.successCount.toDouble() / total.toDouble()
    }
}

/**
 * Upgraded bounded, concurrent real IPTV stream & HLS manifest health checker.
 *
 * Improvements over v1:
 * - Single-request bounded 8 KB GET for HLS (`.m3u8`) streams: verifies real `#EXTM3U`
 *   content, rejects fake HTTP 200 HTML error/parking pages, and extracts real stream
 *   resolution (`4K` / `1080p` / `720p` / `480p`) from HLS master manifests.
 * - Rejects `text/html` error pages on non-HLS streams too.
 * - Safe 8-socket concurrency with tight per-call timeout (6s) and immediate coroutine
 *   cancellation when the user taps Stop.
 */
@Singleton
class ChannelHealthMonitor @Inject constructor() {

    private val probeClient = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .callTimeout(6, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun probeChannel(channel: IptvChannelEntity): ChannelProbeResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val url = channel.streamUrl.trim()
        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
            return@withContext ChannelProbeResult(
                channelId = channel.id,
                status = ChannelHealthStates.UNTESTED,
                connectTimeMs = null,
                testedAt = now,
            )
        }

        val isHls = HlsManifestInspector.looksLikeHlsUrl(url)
        try {
            currentCoroutineContext().ensureActive()
            if (isHls) {
                probeHlsManifest(channel.id, url, now)
            } else {
                probeGenericStream(channel.id, url, now)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SocketTimeoutException) {
            ChannelProbeResult(
                channelId = channel.id,
                status = ChannelHealthStates.TIMEOUT,
                connectTimeMs = null,
                testedAt = now,
            )
        } catch (_: InterruptedIOException) {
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

    private fun probeHlsManifest(channelId: String, url: String, now: Long): ChannelProbeResult {
        val startNs = System.nanoTime()
        val req = Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", PROBE_USER_AGENT)
            .header("Accept", "application/vnd.apple.mpegurl, application/x-mpegurl, */*")
            .build()

        probeClient.newCall(req).execute().use { resp ->
            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            if (resp.code !in 200..399) {
                return ChannelProbeResult(
                    channelId = channelId,
                    status = ChannelHealthStates.UNREACHABLE,
                    connectTimeMs = elapsedMs,
                    httpCode = resp.code,
                    testedAt = now,
                )
            }

            val snippet = readBoundedSnippet(resp.body?.byteStream(), MAX_MANIFEST_SNIPPET_BYTES)
            val inspection = HlsManifestInspector.inspect(
                contentType = resp.header("Content-Type"),
                bodySnippet = snippet,
                expectHlsManifest = true,
            )

            val status = when {
                inspection.isHtmlErrorPage -> ChannelHealthStates.ERROR
                inspection.isPlayableManifest -> ChannelHealthStates.ONLINE
                else -> ChannelHealthStates.ERROR
            }
            return ChannelProbeResult(
                channelId = channelId,
                status = status,
                connectTimeMs = elapsedMs,
                httpCode = resp.code,
                detectedResolution = inspection.maxResolutionLabel,
                testedAt = now,
            )
        }
    }

    private fun probeGenericStream(channelId: String, url: String, now: Long): ChannelProbeResult {
        val startNs = System.nanoTime()
        val headReq = Request.Builder()
            .url(url)
            .head()
            .header("User-Agent", PROBE_USER_AGENT)
            .build()

        val headOutcome = runCatching {
            probeClient.newCall(headReq).execute().use { resp ->
                val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                Triple(resp.code, elapsedMs, resp.header("Content-Type"))
            }
        }

        if (headOutcome.isSuccess) {
            val (code, elapsedMs, contentType) = headOutcome.getOrThrow()
            if (code in 200..399) {
                val inspection = HlsManifestInspector.inspect(
                    contentType = contentType,
                    bodySnippet = null,
                    expectHlsManifest = false,
                )
                return ChannelProbeResult(
                    channelId = channelId,
                    status = if (inspection.isHtmlErrorPage) ChannelHealthStates.ERROR else ChannelHealthStates.ONLINE,
                    connectTimeMs = elapsedMs,
                    httpCode = code,
                    testedAt = now,
                )
            }
            if (code != 405 && code != 403 && code != 501) {
                return ChannelProbeResult(
                    channelId = channelId,
                    status = ChannelHealthStates.UNREACHABLE,
                    connectTimeMs = elapsedMs,
                    httpCode = code,
                    testedAt = now,
                )
            }
        }

        // Fallback: bounded ranged GET (never downloads full live stream body)
        val getStartNs = System.nanoTime()
        val getReq = Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", PROBE_USER_AGENT)
            .header("Range", "bytes=0-2047")
            .build()

        probeClient.newCall(getReq).execute().use { resp ->
            val elapsedMs = ((System.nanoTime() - getStartNs) / 1_000_000L).coerceAtLeast(1L)
            if (resp.code !in 200..399) {
                return ChannelProbeResult(
                    channelId = channelId,
                    status = ChannelHealthStates.UNREACHABLE,
                    connectTimeMs = elapsedMs,
                    httpCode = resp.code,
                    testedAt = now,
                )
            }
            val snippet = readBoundedSnippet(resp.body?.byteStream(), 2048)
            val inspection = HlsManifestInspector.inspect(
                contentType = resp.header("Content-Type"),
                bodySnippet = snippet,
                expectHlsManifest = false,
            )
            return ChannelProbeResult(
                channelId = channelId,
                status = if (inspection.isHtmlErrorPage) ChannelHealthStates.ERROR else ChannelHealthStates.ONLINE,
                connectTimeMs = elapsedMs,
                httpCode = resp.code,
                detectedResolution = inspection.maxResolutionLabel,
                testedAt = now,
            )
        }
    }

    private fun readBoundedSnippet(stream: java.io.InputStream?, maxBytes: Int): String {
        if (stream == null) return ""
        val buf = ByteArray(maxBytes)
        var offset = 0
        while (offset < maxBytes) {
            val read = stream.read(buf, offset, maxBytes - offset)
            if (read <= 0) break
            offset += read
        }
        return String(buf, 0, offset, Charsets.UTF_8)
    }

    /**
     * Probes up to [maxBatch] channels concurrently (max 8 simultaneous sockets) with
     * responsive cancellation and per-channel callback delivery.
     */
    suspend fun probeBatch(
        channels: List<IptvChannelEntity>,
        maxBatch: Int = Int.MAX_VALUE,
        concurrency: Int = DEFAULT_CONCURRENCY,
        onResult: suspend (ChannelProbeResult) -> Unit,
    ): List<ChannelProbeResult> = coroutineScope {
        val semaphore = Semaphore(concurrency.coerceIn(1, 12))
        val targets = if (maxBatch == Int.MAX_VALUE) channels else channels.take(maxBatch)
        targets.map { ch ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    currentCoroutineContext().ensureActive()
                    val res = probeChannel(ch)
                    onResult(res)
                    res
                }
            }
        }.awaitAll()
    }

    companion object {
        private const val DEFAULT_CONCURRENCY = 8
        private const val MAX_MANIFEST_SNIPPET_BYTES = 8192
        private const val PROBE_USER_AGENT = "MatrixWave/1.0.8 (Linux; Android)"
    }
}
