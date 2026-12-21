/**
 * Matrix Wave Player — Chunked CDN Throttle-Bypass & Double-Buffered Prefetch DataSource (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.playback

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.IOException
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.ThreadFactory
import java.util.concurrent.atomic.AtomicInteger

/**
 * Media3 [DataSource] that accelerates ExoPlayer offline downloads by:
 * 1. Slicing large upstream requests into bounded HTTP Range chunks (e.g. 1 MB – 1.5 MB) to
 *    defeat YouTube/Googlevideo single-request CDN throttling.
 * 2. Double-buffering with async read-ahead prefetch: while ExoPlayer consumes chunk `K`,
 *    chunk `K+1` is already being downloaded in parallel over the shared HTTP/2 connection pool!
 * 3. Transparently delegating to the fallback [DataSource] when bypass is disabled or when a
 *    stream does not support HTTP byte ranges.
 */
@UnstableApi
class ChunkedThrottleBypassDataSource(
    private val httpClient: OkHttpClient,
    private val fallbackFactory: DataSource.Factory,
    private val isEnabledProvider: () -> Boolean,
    private val chunkSizeBytesProvider: () -> Int,
    private val prefetchExecutor: ExecutorService,
) : DataSource {

    class Factory(
        private val httpClient: OkHttpClient,
        private val fallbackFactory: DataSource.Factory,
        private val isEnabledProvider: () -> Boolean,
        private val chunkSizeBytesProvider: () -> Int,
    ) : DataSource.Factory {
        private val prefetchThreadIndex = AtomicInteger(1)
        private val prefetchExecutor: ExecutorService = Executors.newFixedThreadPool(
            8,
            ThreadFactory { runnable ->
                Thread(runnable, "MatrixDlPrefetch-${prefetchThreadIndex.getAndIncrement()}").apply {
                    isDaemon = true
                    priority = Thread.NORM_PRIORITY
                }
            },
        )

        override fun createDataSource(): DataSource = ChunkedThrottleBypassDataSource(
            httpClient = httpClient,
            fallbackFactory = fallbackFactory,
            isEnabledProvider = isEnabledProvider,
            chunkSizeBytesProvider = chunkSizeBytesProvider,
            prefetchExecutor = prefetchExecutor,
        )
    }

    private data class ChunkPayload(
        val bytes: ByteArray,
        val totalStreamLength: Long,
        val responseHeaders: Map<String, List<String>>,
    )

    private val transferListeners = mutableListOf<TransferListener>()
    private var delegateFallback: DataSource? = null

    private var activeUri: Uri? = null
    private var cleanUrl: String? = null
    private var activeDataSpec: DataSpec? = null
    private var chunkSizeBytes: Int = 1024 * 1024

    private var currentBuffer: ByteArray? = null
    private var currentOffset: Int = 0
    private var streamEndInclusive: Long = C.LENGTH_UNSET.toLong()
    private var nextFetchPosition: Long = 0L
    private var totalRemainingBytes: Long = C.LENGTH_UNSET.toLong()
    private var responseHeaders: Map<String, List<String>> = emptyMap()
    private var prefetchFuture: Future<ChunkPayload?>? = null
    private var isOpen = false

    override fun addTransferListener(transferListener: TransferListener) {
        transferListeners.add(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val scheme = dataSpec.uri.scheme?.lowercase()
        val isHttp = scheme == "http" || scheme == "https"
        if (!isEnabledProvider() || !isHttp) {
            return openFallback(dataSpec)
        }

        val url = DownloadAcceleratorEngine.stripRangeQueryParam(dataSpec.uri.toString())
        val configuredChunk = chunkSizeBytesProvider().coerceIn(256 * 1024, 2 * 1024 * 1024)
        val startPos = dataSpec.position.coerceAtLeast(0L)
        val requestedLen = dataSpec.length

        val firstEnd = if (requestedLen != C.LENGTH_UNSET.toLong() && requestedLen > 0L) {
            startPos + minOf(configuredChunk.toLong(), requestedLen) - 1L
        } else {
            startPos + configuredChunk.toLong() - 1L
        }

        val firstChunk = try {
            fetchChunkBlocking(url, startPos, firstEnd, dataSpec.httpRequestHeaders)
        } catch (e: Exception) {
            Timber.w(e, "Chunked bypass initial fetch failed; falling back to standard OkHttpDataSource")
            return openFallback(dataSpec)
        }

        if (firstChunk == null || firstChunk.totalStreamLength <= 0L) {
            return openFallback(dataSpec)
        }

        activeUri = dataSpec.uri
        cleanUrl = url
        activeDataSpec = dataSpec
        chunkSizeBytes = configuredChunk
        responseHeaders = firstChunk.responseHeaders
        currentBuffer = firstChunk.bytes
        currentOffset = 0

        val streamTotal = firstChunk.totalStreamLength
        val effectiveEnd = if (requestedLen != C.LENGTH_UNSET.toLong() && requestedLen > 0L) {
            minOf(streamTotal - 1L, startPos + requestedLen - 1L)
        } else {
            streamTotal - 1L
        }
        streamEndInclusive = effectiveEnd
        val totalToDeliver = (effectiveEnd - startPos + 1L).coerceAtLeast(0L)
        totalRemainingBytes = totalToDeliver
        nextFetchPosition = startPos + firstChunk.bytes.size
        isOpen = true

        transferListeners.forEach {
            it.onTransferInitializing(this, dataSpec, true)
            it.onTransferStart(this, dataSpec, true)
        }

        // Kick off async prefetch of the NEXT chunk immediately while ExoPlayer reads chunk 0!
        scheduleNextPrefetch(dataSpec.httpRequestHeaders)

        return totalToDeliver
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        delegateFallback?.let { return it.read(buffer, offset, length) }
        if (length == 0) return 0
        if (totalRemainingBytes == 0L) return C.RESULT_END_OF_INPUT

        val buf = ensureCurrentBuffer() ?: return C.RESULT_END_OF_INPUT
        val available = buf.size - currentOffset
        if (available <= 0) return C.RESULT_END_OF_INPUT

        val bytesToCopy = minOf(
            length.toLong(),
            available.toLong(),
            if (totalRemainingBytes >= 0L) totalRemainingBytes else Long.MAX_VALUE,
        ).toInt()

        System.arraycopy(buf, currentOffset, buffer, offset, bytesToCopy)
        currentOffset += bytesToCopy
        if (totalRemainingBytes > 0L) {
            totalRemainingBytes -= bytesToCopy
        }

        val spec = activeDataSpec
        if (spec != null) {
            transferListeners.forEach { it.onBytesTransferred(this, spec, true, bytesToCopy) }
        }
        return bytesToCopy
    }

    override fun getUri(): Uri? = delegateFallback?.uri ?: activeUri

    override fun getResponseHeaders(): Map<String, List<String>> =
        delegateFallback?.responseHeaders ?: responseHeaders

    override fun close() {
        delegateFallback?.let { fb ->
            try {
                fb.close()
            } finally {
                delegateFallback = null
            }
            return
        }

        prefetchFuture?.cancel(true)
        prefetchFuture = null
        currentBuffer = null
        currentOffset = 0
        cleanUrl = null
        activeUri = null

        val spec = activeDataSpec
        activeDataSpec = null
        if (isOpen && spec != null) {
            isOpen = false
            transferListeners.forEach { it.onTransferEnd(this, spec, true) }
        }
    }

    private fun openFallback(dataSpec: DataSpec): Long {
        val fb = fallbackFactory.createDataSource()
        transferListeners.forEach { fb.addTransferListener(it) }
        delegateFallback = fb
        return fb.open(dataSpec)
    }

    private fun ensureCurrentBuffer(): ByteArray? {
        val existing = currentBuffer
        if (existing != null && currentOffset < existing.size) {
            return existing
        }
        if (nextFetchPosition > streamEndInclusive) {
            currentBuffer = null
            return null
        }

        val headers = activeDataSpec?.httpRequestHeaders ?: emptyMap()
        val future = prefetchFuture
        prefetchFuture = null

        val nextChunk = if (future != null) {
            try {
                future.get()
            } catch (e: Exception) {
                Timber.w(e, "Prefetch future failed; retrying chunk synchronously")
                null
            }
        } else {
            null
        } ?: run {
            val url = cleanUrl ?: return null
            val end = minOf(streamEndInclusive, nextFetchPosition + chunkSizeBytes.toLong() - 1L)
            fetchChunkBlocking(url, nextFetchPosition, end, headers)
        } ?: throw IOException("Failed to fetch chunk at offset $nextFetchPosition")

        if (nextChunk.bytes.isEmpty()) {
            currentBuffer = null
            return null
        }

        currentBuffer = nextChunk.bytes
        currentOffset = 0
        nextFetchPosition += nextChunk.bytes.size

        // Immediately start prefetching chunk K+2!
        scheduleNextPrefetch(headers)
        return currentBuffer
    }

    private fun scheduleNextPrefetch(headers: Map<String, String>) {
        val url = cleanUrl ?: return
        if (nextFetchPosition > streamEndInclusive) return
        val start = nextFetchPosition
        val end = minOf(streamEndInclusive, start + chunkSizeBytes.toLong() - 1L)
        prefetchFuture = runCatching {
            prefetchExecutor.submit(
                Callable {
                    try {
                        fetchChunkBlocking(url, start, end, headers)
                    } catch (e: Exception) {
                        Timber.d(e, "Background chunk prefetch aborted/failed at $start-$end")
                        null
                    }
                },
            )
        }.getOrNull()
    }

    private fun fetchChunkBlocking(
        url: String,
        start: Long,
        end: Long,
        extraHeaders: Map<String, String>,
    ): ChunkPayload? {
        var attempt = 0
        var lastException: Exception? = null
        while (attempt < 3) {
            attempt++
            try {
                val reqBuilder = Request.Builder()
                    .url(url)
                    .header("Range", "bytes=$start-$end")
                    .header("Accept-Encoding", "identity")
                extraHeaders.forEach { (k, v) ->
                    if (!k.equals("Range", ignoreCase = true) && !k.equals("Accept-Encoding", ignoreCase = true)) {
                        reqBuilder.header(k, v)
                    }
                }

                httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    if (resp.code == 206) {
                        val totalLen = DownloadAcceleratorEngine.parseTotalFromContentRange(
                            resp.header("Content-Range"),
                        )
                        val bodyBytes = resp.body?.bytes() ?: return null
                        return ChunkPayload(
                            bytes = bodyBytes,
                            totalStreamLength = totalLen,
                            responseHeaders = resp.headers.toMultimap(),
                        )
                    } else if (resp.code == 200 && start == 0L) {
                        // Server ignored Range and returned the full file; let fallback handle streaming cleanly
                        return null
                    } else if (resp.code == 416) {
                        return ChunkPayload(
                            bytes = ByteArray(0),
                            totalStreamLength = start,
                            responseHeaders = resp.headers.toMultimap(),
                        )
                    } else {
                        throw IOException("Unexpected HTTP ${resp.code} for range $start-$end")
                    }
                }
            } catch (e: Exception) {
                lastException = e
                if (Thread.currentThread().isInterrupted) break
                if (attempt < 3) {
                    try {
                        Thread.sleep(DownloadAcceleratorEngine.retryDelayMs(attempt))
                    } catch (_: InterruptedException) {
                        Thread.currentThread().interrupt()
                        break
                    }
                }
            }
        }
        if (lastException != null) throw lastException
        return null
    }
}
