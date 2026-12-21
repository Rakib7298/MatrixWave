/**
 * Matrix Wave Player — Multi-Connection Segmented Download Accelerator Engine (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.playback

import com.music.innertube.YouTube
import com.music.innertube.models.IpVersion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.nio.ByteBuffer
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * High-throughput HTTP download engine inspired by IDM / 1DM / aria2:
 * - Tuned OkHttpClient with 24 concurrent connections per host, persistent HTTP/2 socket pooling,
 *   and 5-minute in-memory DNS caching.
 * - Multi-part parallel HTTP Range segmented downloading with positional `FileChannel` writes.
 * - Sub-chunked range requests inside each segment to bypass Googlevideo / CDN single-stream
 *   throttling.
 * - Sidecar `.meta` resume state so Pause/Resume restores every segment cleanly.
 * - Per-segment exponential backoff retry without losing other completed segments.
 */
object DownloadAcceleratorEngine {

    private const val MIN_SEGMENT_BYTES = 256L * 1024L // 256 KB minimum per thread
    private const val DNS_CACHE_TTL_MS = 5L * 60L * 1000L // 5 minutes
    private const val MAX_REQUESTS = 64
    private const val MAX_REQUESTS_PER_HOST = 24
    private const val CONNECTION_POOL_SIZE = 24
    private const val CONNECTION_KEEP_ALIVE_MINUTES = 5L

    data class SegmentState(
        val index: Int,
        val start: Long,
        val end: Long, // inclusive
        @Volatile var written: Long = 0L,
    ) {
        val totalBytes: Long get() = (end - start + 1L).coerceAtLeast(0L)
        val remainingBytes: Long get() = (totalBytes - written).coerceAtLeast(0L)
        val isComplete: Boolean get() = written >= totalBytes
        val nextOffset: Long get() = start + written
    }

    data class SegmentedProgress(
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val speedBytesPerSec: Long,
        val activeConnections: Int,
    )

    private data class DnsCacheEntry(
        val addresses: List<InetAddress>,
        val expiresAtMs: Long,
    )

    private val dnsCache = ConcurrentHashMap<String, DnsCacheEntry>()

    @Volatile
    private var sharedClient: OkHttpClient? = null

    /**
     * Builds a high-concurrency, DNS-cached, HTTP/2 pooled OkHttpClient optimized for
     * parallel audio downloads and chunked CDN prefetching.
     */
    fun buildHttpClient(
        ipVersionProvider: () -> IpVersion = { IpVersion.AUTO },
    ): OkHttpClient {
        val dispatcher = Dispatcher().apply {
            maxRequests = MAX_REQUESTS
            maxRequestsPerHost = MAX_REQUESTS_PER_HOST
        }
        val pool = ConnectionPool(
            CONNECTION_POOL_SIZE,
            CONNECTION_KEEP_ALIVE_MINUTES,
            TimeUnit.MINUTES,
        )
        return OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectionPool(pool)
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(22, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .dns(
                object : Dns {
                    override fun lookup(hostname: String): List<InetAddress> {
                        val now = System.currentTimeMillis()
                        val cached = dnsCache[hostname]
                        val raw = if (cached != null && cached.expiresAtMs > now) {
                            cached.addresses
                        } else {
                            val resolved = Dns.SYSTEM.lookup(hostname)
                            if (resolved.isNotEmpty()) {
                                dnsCache[hostname] = DnsCacheEntry(resolved, now + DNS_CACHE_TTL_MS)
                            }
                            resolved
                        }
                        return when (ipVersionProvider()) {
                            IpVersion.IPV4 -> raw.filter { it is Inet4Address }.ifEmpty { raw }
                            IpVersion.IPV6 -> raw.filter { it is Inet6Address }.ifEmpty { raw }
                            IpVersion.AUTO -> raw
                        }
                    }
                },
            )
            .proxy(YouTube.proxy)
            .proxyAuthenticator { _, response ->
                YouTube.proxyAuth?.let { auth ->
                    response.request.newBuilder()
                        .header("Proxy-Authorization", auth)
                        .build()
                } ?: response.request
            }
            .build()
    }

    fun sharedHttpClient(): OkHttpClient {
        sharedClient?.let { return it }
        return synchronized(this) {
            sharedClient ?: buildHttpClient().also { sharedClient = it }
        }
    }

    /**
     * Strips any pre-existing `&range=...` query parameter from a Googlevideo/CDN URL so
     * parallel HTTP Range headers don't conflict with query-string range constraints.
     */
    fun stripRangeQueryParam(url: String): String {
        val idx = url.indexOf('?')
        if (idx < 0) return url
        val base = url.substring(0, idx)
        val query = url.substring(idx + 1)
        val filtered = query
            .split('&')
            .filter { part ->
                part.isNotBlank() && !part.startsWith("range=", ignoreCase = true)
            }
        return if (filtered.isEmpty()) base else "$base?${filtered.joinToString("&")}"
    }

    /**
     * Partitions [totalBytes] into up to [requestedSegments] contiguous, non-overlapping inclusive
     * byte ranges, automatically clamping segment count for small files so no thread handles
     * less than [minSegmentBytes].
     */
    fun computeSegments(
        totalBytes: Long,
        requestedSegments: Int,
        minSegmentBytes: Long = MIN_SEGMENT_BYTES,
    ): List<SegmentState> {
        if (totalBytes <= 0L) return emptyList()
        val safeRequested = requestedSegments.coerceIn(1, DownloadAcceleratorConfig.MAX_SEGMENTS)
        val maxUseful = (totalBytes / minSegmentBytes.coerceAtLeast(1L)).toInt().coerceAtLeast(1)
        val count = minOf(safeRequested, maxUseful)
        val baseSize = totalBytes / count
        val remainder = totalBytes % count

        val segments = ArrayList<SegmentState>(count)
        var cursor = 0L
        for (i in 0 until count) {
            val size = baseSize + if (i < remainder) 1L else 0L
            val end = cursor + size - 1L
            segments.add(SegmentState(index = i, start = cursor, end = end, written = 0L))
            cursor = end + 1L
        }
        return segments
    }

    /** Computes jittered exponential backoff delay (ms) for segment retry attempts (1-based). */
    fun retryDelayMs(attempt: Int): Long {
        val safeAttempt = attempt.coerceIn(1, 5)
        return when (safeAttempt) {
            1 -> 250L
            2 -> 600L
            3 -> 1250L
            else -> 2000L
        }
    }

    /** Serializes segment progress into a compact sidecar format (`totalBytes\nidx:start:end:written\n...`). */
    fun serializeSegmentMeta(totalBytes: Long, segments: List<SegmentState>): String = buildString {
        append(totalBytes).append('\n')
        segments.forEach { seg ->
            append(seg.index).append(':')
                .append(seg.start).append(':')
                .append(seg.end).append(':')
                .append(seg.written).append('\n')
        }
    }

    /** Parses a saved segment sidecar metadata string; returns null if malformed or size mismatched. */
    fun parseSegmentMeta(raw: String, expectedTotalBytes: Long): List<SegmentState>? {
        val lines = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.size < 2) return null
        val savedTotal = lines.first().toLongOrNull() ?: return null
        if (savedTotal <= 0L || (expectedTotalBytes > 0L && savedTotal != expectedTotalBytes)) {
            return null
        }
        val parsed = ArrayList<SegmentState>(lines.size - 1)
        for (line in lines.drop(1)) {
            val parts = line.split(':')
            if (parts.size != 4) return null
            val idx = parts[0].toIntOrNull() ?: return null
            val start = parts[1].toLongOrNull() ?: return null
            val end = parts[2].toLongOrNull() ?: return null
            val written = parts[3].toLongOrNull() ?: return null
            if (start < 0L || end < start || written < 0L || written > (end - start + 1L)) {
                return null
            }
            parsed.add(SegmentState(index = idx, start = start, end = end, written = written))
        }
        if (parsed.isEmpty()) return null
        // Verify contiguous coverage from 0 to savedTotal - 1
        val sorted = parsed.sortedBy { it.start }
        if (sorted.first().start != 0L || sorted.last().end != savedTotal - 1L) return null
        for (i in 1 until sorted.size) {
            if (sorted[i].start != sorted[i - 1].end + 1L) return null
        }
        return sorted
    }

    fun sidecarMetaFile(destination: File): File = File("${destination.absolutePath}.meta")

    fun deleteSidecarMeta(destination: File) {
        sidecarMetaFile(destination).delete()
    }

    /**
     * Downloads [rawStreamUrl] into [destination] using multi-part parallel HTTP Range segments
     * when supported by the server, falling back cleanly to a tuned high-buffer OkHttp stream
     * with resume if the server does not support 206 Partial Content.
     */
    suspend fun downloadSegmented(
        rawStreamUrl: String,
        destination: File,
        config: DownloadAcceleratorConfig,
        knownContentLength: Long = -1L,
        client: OkHttpClient = sharedHttpClient(),
        onProgress: (SegmentedProgress) -> Unit = {},
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanUrl = stripRangeQueryParam(rawStreamUrl)
        val probe = probeRangeSupport(client, cleanUrl, knownContentLength)
        val totalBytes = probe.totalBytes

        if (!probe.supportsRange || totalBytes <= MIN_SEGMENT_BYTES || config.segmentsPerFile <= 1) {
            return@withContext downloadSingleStream(
                client = client,
                url = cleanUrl,
                destination = destination,
                knownTotal = totalBytes,
                ioBufferBytes = config.ioBufferBytes,
                onProgress = onProgress,
            )
        }

        val metaFile = sidecarMetaFile(destination)
        val existingSegments = if (destination.exists() && destination.length() == totalBytes && metaFile.exists()) {
            runCatching { parseSegmentMeta(metaFile.readText(), totalBytes) }.getOrNull()
        } else {
            null
        }

        val segments = existingSegments ?: computeSegments(
            totalBytes = totalBytes,
            requestedSegments = config.segmentsPerFile,
        )

        // Pre-allocate destination file to exact size for concurrent positional FileChannel writes
        if (existingSegments == null) {
            destination.parentFile?.mkdirs()
            RandomAccessFile(destination, "rw").use { raf ->
                raf.setLength(totalBytes)
            }
            persistMetaSafely(metaFile, totalBytes, segments)
        }

        val totalWritten = AtomicLong(segments.sumOf { it.written })
        val activeThreads = AtomicInteger(0)
        val metaLock = Any()
        var lastEmitAt = System.currentTimeMillis()
        var lastEmitBytes = totalWritten.get()
        var lastMetaPersistAt = lastEmitAt
        var smoothedSpeed = 0L

        fun reportProgress(force: Boolean = false) {
            val now = System.currentTimeMillis()
            val bytes = totalWritten.get().coerceAtMost(totalBytes)
            synchronized(metaLock) {
                val dt = now - lastEmitAt
                if (!force && dt < 160L && bytes < totalBytes) return
                val delta = (bytes - lastEmitBytes).coerceAtLeast(0L)
                val instant = if (dt > 0L) (delta * 1000L) / dt else 0L
                smoothedSpeed = if (smoothedSpeed == 0L) {
                    instant
                } else {
                    (smoothedSpeed * 7 + instant * 3) / 10
                }
                lastEmitAt = now
                lastEmitBytes = bytes
                if (force || now - lastMetaPersistAt >= 750L) {
                    lastMetaPersistAt = now
                    persistMetaSafely(metaFile, totalBytes, segments)
                }
                onProgress(
                    SegmentedProgress(
                        bytesDownloaded = bytes,
                        totalBytes = totalBytes,
                        speedBytesPerSec = smoothedSpeed,
                        activeConnections = activeThreads.get().coerceAtLeast(1),
                    ),
                )
            }
        }

        // Emit initial resumed state if applicable
        if (totalWritten.get() > 0L) {
            reportProgress(force = true)
        }

        try {
            val subChunkCap = if (config.chunkedThrottleBypass) {
                config.chunkSizeBytes.toLong().coerceAtLeast(MIN_SEGMENT_BYTES)
            } else {
                Long.MAX_VALUE
            }
            val bufSize = config.ioBufferBytes.coerceIn(64 * 1024, 512 * 1024)

            coroutineScope {
                segments.map { seg ->
                    async(Dispatchers.IO) {
                        if (seg.isComplete) return@async
                        activeThreads.incrementAndGet()
                        try {
                            downloadSingleSegment(
                                client = client,
                                url = cleanUrl,
                                destination = destination,
                                segment = seg,
                                subChunkMaxBytes = subChunkCap,
                                bufferBytes = bufSize,
                                maxRetries = config.maxRetriesPerSegment,
                                onBytesWritten = { delta ->
                                    totalWritten.addAndGet(delta)
                                    reportProgress(force = false)
                                },
                            )
                        } finally {
                            activeThreads.decrementAndGet()
                        }
                    }
                }.awaitAll()
            }

            val allComplete = segments.all { it.isComplete } && destination.length() == totalBytes
            if (allComplete) {
                reportProgress(force = true)
                metaFile.delete()
                true
            } else {
                persistMetaSafely(metaFile, totalBytes, segments)
                false
            }
        } catch (ce: CancellationException) {
            // Preserve partial file + segment progress for instant resume
            persistMetaSafely(metaFile, totalBytes, segments)
            throw ce
        } catch (e: Exception) {
            Timber.w(e, "Segmented download failed; preserving state or retrying fallback")
            persistMetaSafely(metaFile, totalBytes, segments)
            // Fallback to single stream if segmented failed due to CDN rejecting parallel ranges
            metaFile.delete()
            destination.delete()
            downloadSingleStream(
                client = client,
                url = cleanUrl,
                destination = destination,
                knownTotal = totalBytes,
                ioBufferBytes = config.ioBufferBytes,
                onProgress = onProgress,
            )
        }
    }

    private suspend fun downloadSingleSegment(
        client: OkHttpClient,
        url: String,
        destination: File,
        segment: SegmentState,
        subChunkMaxBytes: Long,
        bufferBytes: Int,
        maxRetries: Int,
        onBytesWritten: (Long) -> Unit,
    ) {
        RandomAccessFile(destination, "rw").use { raf ->
            val channel = raf.channel
            val buffer = ByteArray(bufferBytes)

            while (!segment.isComplete) {
                currentCoroutineContext().ensureActive()
                val reqStart = segment.nextOffset
                val reqEnd = minOf(segment.end, reqStart + subChunkMaxBytes - 1L)
                var attempt = 0
                var subChunkDone = false
                var lastError: Exception? = null

                while (!subChunkDone && attempt <= maxRetries) {
                    currentCoroutineContext().ensureActive()
                    attempt++
                    val currentStart = segment.nextOffset
                    if (currentStart > reqEnd) {
                        subChunkDone = true
                        break
                    }
                    try {
                        val request = Request.Builder()
                            .url(url)
                            .header("Range", "bytes=$currentStart-$reqEnd")
                            .header("Accept-Encoding", "identity")
                            .build()

                        client.newCall(request).execute().use { response ->
                            if (response.code != 206 && !(response.code == 200 && currentStart == 0L)) {
                                throw IOException("Unexpected HTTP ${response.code} for segment ${segment.index}")
                            }
                            val body = response.body ?: throw IOException("Empty body for segment ${segment.index}")
                            body.byteStream().use { input ->
                                var expectedRemaining = (reqEnd - currentStart + 1L)
                                var writePos = currentStart
                                while (expectedRemaining > 0L) {
                                    currentCoroutineContext().ensureActive()
                                    val toRead = minOf(buffer.size.toLong(), expectedRemaining).toInt()
                                    val read = input.read(buffer, 0, toRead)
                                    if (read == -1) break

                                    val bb = ByteBuffer.wrap(buffer, 0, read)
                                    while (bb.hasRemaining()) {
                                        val writtenNow = channel.write(bb, writePos)
                                        writePos += writtenNow
                                    }
                                    segment.written += read
                                    expectedRemaining -= read
                                    onBytesWritten(read.toLong())
                                }
                            }
                        }
                        if (segment.nextOffset > reqEnd || segment.isComplete) {
                            subChunkDone = true
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        lastError = e
                        if (attempt <= maxRetries) {
                            delay(retryDelayMs(attempt))
                        }
                    }
                }

                if (!subChunkDone) {
                    throw lastError ?: IOException("Segment ${segment.index} failed after $maxRetries retries")
                }
            }
        }
    }

    private data class ProbeResult(
        val supportsRange: Boolean,
        val totalBytes: Long,
    )

    private fun probeRangeSupport(
        client: OkHttpClient,
        url: String,
        knownContentLength: Long,
    ): ProbeResult {
        // Lightweight 1-byte Range probe confirms 206 support and authoritative total size
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("Range", "bytes=0-0")
                .header("Accept-Encoding", "identity")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.code == 206) {
                    val contentRange = resp.header("Content-Range")
                    val parsedTotal = parseTotalFromContentRange(contentRange)
                    val total = when {
                        parsedTotal > 0L -> parsedTotal
                        knownContentLength > 0L -> knownContentLength
                        else -> -1L
                    }
                    ProbeResult(supportsRange = total > 0L, totalBytes = total)
                } else {
                    val len = resp.header("Content-Length")?.toLongOrNull()
                        ?: knownContentLength.takeIf { it > 0L }
                        ?: -1L
                    val acceptsRanges = resp.header("Accept-Ranges")?.equals("bytes", ignoreCase = true) == true
                    ProbeResult(supportsRange = acceptsRanges && len > 0L, totalBytes = len)
                }
            }
        }.getOrElse {
            ProbeResult(
                supportsRange = knownContentLength > MIN_SEGMENT_BYTES,
                totalBytes = knownContentLength,
            )
        }
    }

    /** Parses `bytes 0-0/4567890` -> `4567890`. */
    fun parseTotalFromContentRange(header: String?): Long {
        if (header.isNullOrBlank()) return -1L
        val slash = header.lastIndexOf('/')
        if (slash < 0 || slash >= header.lastIndex) return -1L
        return header.substring(slash + 1).trim().toLongOrNull() ?: -1L
    }

    private suspend fun downloadSingleStream(
        client: OkHttpClient,
        url: String,
        destination: File,
        knownTotal: Long,
        ioBufferBytes: Int,
        onProgress: (SegmentedProgress) -> Unit,
    ): Boolean {
        return runCatching {
            destination.parentFile?.mkdirs()
            val existingBytes = if (destination.exists()) destination.length() else 0L
            val requestBuilder = Request.Builder()
                .url(url)
                .header("Accept-Encoding", "identity")
            if (existingBytes > 0L) {
                requestBuilder.header("Range", "bytes=$existingBytes-")
            }

            client.newCall(requestBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IOException("HTTP ${resp.code} while downloading stream")
                }
                val isPartial = resp.code == 206 && existingBytes > 0L
                val baseBytes = if (isPartial) existingBytes else 0L
                val body = resp.body ?: throw IOException("Empty response body")
                val bodyLen = body.contentLength()
                val total = when {
                    bodyLen > 0L -> baseBytes + bodyLen
                    knownTotal > 0L -> knownTotal
                    else -> 0L
                }

                body.byteStream().use { input ->
                    FileOutputStream(destination, isPartial).use { out ->
                        val buffer = ByteArray(ioBufferBytes.coerceIn(64 * 1024, 512 * 1024))
                        var written = baseBytes
                        var lastEmit = System.currentTimeMillis()
                        var lastBytes = baseBytes
                        var smoothedSpeed = 0L
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            out.write(buffer, 0, read)
                            written += read
                            val now = System.currentTimeMillis()
                            val dt = now - lastEmit
                            if (dt >= 160L || (total > 0L && written >= total)) {
                                val instant = if (dt > 0L) ((written - lastBytes) * 1000L) / dt else 0L
                                smoothedSpeed = if (smoothedSpeed == 0L) instant else ((smoothedSpeed * 7 + instant * 3) / 10)
                                lastEmit = now
                                lastBytes = written
                                onProgress(
                                    SegmentedProgress(
                                        bytesDownloaded = written,
                                        totalBytes = total.coerceAtLeast(0L),
                                        speedBytesPerSec = smoothedSpeed,
                                        activeConnections = 1,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
            destination.length() > 0L
        }.onFailure {
            if (it is CancellationException) throw it
            Timber.w(it, "Single-stream fallback download failed")
            destination.delete()
        }.getOrDefault(false)
    }

    private fun persistMetaSafely(metaFile: File, totalBytes: Long, segments: List<SegmentState>) {
        runCatching {
            metaFile.writeText(serializeSegmentMeta(totalBytes, segments))
        }
    }
}
