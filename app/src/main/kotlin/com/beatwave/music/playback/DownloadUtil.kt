/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.playback
import timber.log.Timber
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest

import android.content.Context
import android.net.ConnectivityManager
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.database.DatabaseProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadNotificationHelper
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import com.beatwave.music.constants.AudioQuality
import com.beatwave.music.constants.AudioQualityKey
import com.beatwave.music.constants.DownloadChunkedThrottleBypassKey
import com.beatwave.music.constants.DownloadFastTranscodeKey
import com.beatwave.music.constants.DownloadParallelTracksKey
import com.beatwave.music.constants.DownloadSpeedProfileKey
import com.beatwave.music.constants.DownloadTurboSegmentsKey
import com.beatwave.music.constants.IpVersionKey
import com.music.innertube.models.IpVersion
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ThreadFactory
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import com.beatwave.music.db.MusicDatabase
import com.beatwave.music.db.entities.FormatEntity
import com.beatwave.music.db.entities.SongEntity
import com.beatwave.music.di.DownloadCache
import com.beatwave.music.di.PlayerCache
import com.beatwave.music.ui.utils.resize
import com.beatwave.music.constants.AutoDownloadOnLikeKey
import com.beatwave.music.utils.YTPlayerUtils
import com.beatwave.music.utils.enumPreference
import com.beatwave.music.utils.get
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import com.beatwave.music.applecanvas.AppleMusicCanvasProvider
import com.beatwave.music.canvas.AppleMusicArtistBackgroundProvider
import com.beatwave.music.constants.CanvasSource
import com.beatwave.music.constants.CanvasSourceKey
import com.beatwave.music.ui.player.normalizeCanvasArtistName
import com.beatwave.music.ui.player.normalizeCanvasSongTitle
import com.beatwave.music.utils.dataStore
import com.beatwave.music.vivimusiccanvas.EchoMusicCanvasProvider
import com.beatwave.music.vivimusiccanvas.ViviMusicCanvasProvider
import com.beatwave.music.canvas.TidalCanvasProvider
import java.util.Locale
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

data class ActiveDownloadTelemetry(
    val id: String,
    val title: String,
    val state: Int,
    val percent: Float, // 0f..100f or -1f when indeterminate
    val bytesDownloaded: Long,
    val contentLength: Long,
    val speedBytesPerSec: Long,
    val etaSeconds: Long?,
)

data class DownloadBatchSnapshot(
    val activeItems: List<ActiveDownloadTelemetry> = emptyList(),
    val totalInBatch: Int = 0,
    val completedInBatch: Int = 0,
    val failedInBatch: Int = 0,
    val overallProgress: Float = 0f, // 0f..1f, or -1f if indeterminate
    val aggregateSpeedBytesPerSec: Long = 0L,
    val totalBytesDownloaded: Long = 0L,
    val totalContentLength: Long = 0L,
    val etaSeconds: Long? = null,
    val status: TransferStatus = TransferStatus.RUNNING,
    val summaryTitle: String = "",
    val errorMessage: String? = null,
    val speedBadge: String = "",
)

@UnstableApi
@Singleton
class DownloadUtil
@Inject
constructor(
    @ApplicationContext context: Context,
    val database: MusicDatabase,
    val databaseProvider: DatabaseProvider,
    @DownloadCache val downloadCache: SimpleCache,
    @PlayerCache val playerCache: SimpleCache,
) {
    private val connectivityManager = context.getSystemService<ConnectivityManager>()!!
    private val audioQuality by enumPreference(context, AudioQualityKey, AudioQuality.AUTO)
    private val ipVersion by enumPreference(context, IpVersionKey, IpVersion.AUTO)
    private val songUrlCache = ConcurrentHashMap<String, Pair<String, Long>>()
    private val prewarmingIds = ConcurrentHashMap.newKeySet<String>()
    private val prewarmSemaphore = Semaphore(4)
    // Keep a reference to context so we can read DataStore prefs for JioSaavn support
    private val appContext: Context = context

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _acceleratorConfig = MutableStateFlow(DownloadAcceleratorConfig.resolve(context))
    val acceleratorConfig: StateFlow<DownloadAcceleratorConfig> = _acceleratorConfig.asStateFlow()

    private val acceleratedHttpClient: OkHttpClient = DownloadAcceleratorEngine.buildHttpClient(
        ipVersionProvider = { this@DownloadUtil.ipVersion },
    )

    private val downloadThreadIndex = AtomicInteger(1)
    private val downloadExecutor = Executors.newFixedThreadPool(
        DownloadAcceleratorConfig.MAX_PARALLEL_TRACKS,
        ThreadFactory { runnable ->
            Thread(runnable, "MatrixDlWorker-${downloadThreadIndex.getAndIncrement()}").apply {
                isDaemon = true
                priority = Thread.NORM_PRIORITY
            }
        },
    )

    val downloads = MutableStateFlow<Map<String, Download>>(emptyMap())

    private val _transferSnapshot = MutableStateFlow<DownloadBatchSnapshot?>(null)
    val transferSnapshot: StateFlow<DownloadBatchSnapshot?> = _transferSnapshot.asStateFlow()

    private val batchTrackedIds = LinkedHashSet<String>()
    private val batchCompletedIds = LinkedHashSet<String>()
    private val batchFailedIds = LinkedHashSet<String>()
    private var lastBatchTitle: String = ""
    private var lastBatchError: String? = null
    private val byteSampleHistory = HashMap<String, Pair<Long, Long>>() // id -> (bytes, timestampMs)
    private val smoothedSpeedById = HashMap<String, Long>()
    private var telemetryPollJob: Job? = null
    private var summaryDismissJob: Job? = null

    init {
        // Auto-download-on-like watches the `liked` column instead of hooking the
        // like action: the hook used to live in MusicService.toggleLike(), which
        // only the player screen's like button and the media-session action ever
        // reach. Liking from a song/queue/selection menu, a swipe, or the YouTube
        // sync writes the same column and never triggered a download.
        scope.launch {
            var known: Set<String>? = null
            database.likedSongIds().collect { ids ->
                val current = ids.toSet()
                val previous = known
                known = current
                // The first emission is the existing library, not a batch of new
                // likes — seeding it stops a fresh start from queueing everything.
                if (previous == null) return@collect
                if (!appContext.dataStore.get(AutoDownloadOnLikeKey, false)) return@collect

                for (songId in current - previous) {
                    if (downloads.value[songId] != null) continue
                    runCatching {
                        val title = database.songTitle(songId).orEmpty()
                        DownloadService.sendAddDownload(
                            appContext,
                            ExoDownloadService::class.java,
                            DownloadRequest.Builder(songId, songId.toUri())
                                .setCustomCacheKey(songId)
                                .setData(title.toByteArray())
                                .build(),
                            false,
                        )
                    }.onFailure {
                        // Backgrounded apps can be blocked from starting the download
                        // service; losing one auto-download must not kill the collector.
                        Timber.e(it, "Auto-download on like failed for $songId")
                    }
                }
            }
        }
    }

    private val dataSourceFactory =
        ResolvingDataSource.Factory(
            CacheDataSource
                .Factory()
                .setCache(playerCache)
                .setUpstreamDataSourceFactory(
                    ChunkedThrottleBypassDataSource.Factory(
                        httpClient = acceleratedHttpClient,
                        fallbackFactory = OkHttpDataSource.Factory(acceleratedHttpClient),
                        isEnabledProvider = { _acceleratorConfig.value.chunkedThrottleBypass },
                        chunkSizeBytesProvider = { _acceleratorConfig.value.chunkSizeBytes },
                    ),
                ),
        ) { dataSpec ->
            val mediaId = dataSpec.key ?: error("No media id")
            val length = if (dataSpec.length >= 0) dataSpec.length else 1

            if (playerCache.isCached(mediaId, dataSpec.position, length)) {
                return@Factory dataSpec
            }

            // ">" — the entry is usable while its expiry is still in the FUTURE. This
            // was "<", which paired with the expiry being stored as a bare duration
            // (see below) meant a cached URL was reused forever, long past the point
            // where YouTube stopped serving it, and never re-resolved.
            songUrlCache[mediaId]?.takeIf { it.second > System.currentTimeMillis() }?.let {
                return@Factory dataSpec.withUri(it.first.toUri())
            }

            val playbackData = runBlocking(Dispatchers.IO) {
                YTPlayerUtils.playerResponseForPlayback(
                    mediaId,
                    audioQuality = audioQuality,
                    connectivityManager = connectivityManager,
                    // Pass context so the JioSaavn intercept fires when the toggle is ON
                    context = appContext,
                    // Lossless is streaming-only for now: downloads stay YouTube so the
                    // offline cache (keyed by videoId) never mixes FLAC and Opus bytes.
                    allowLossless = false,
                )
            }.getOrThrow()
            val format = playbackData.format

            database.query {
                upsert(
                    FormatEntity(
                        id = mediaId,
                        itag = format.itag,
                        mimeType = format.mimeType.split(";")[0],
                        codecs = format.mimeType.split("codecs=").getOrNull(1)?.removeSurrounding("\"") ?: "mp4a.40.2",
                        bitrate = format.bitrate,
                        sampleRate = format.audioSampleRate,
                        contentLength = format.contentLength ?: 0L,
                        loudnessDb = playbackData.audioConfig?.loudnessDb,
                        perceptualLoudnessDb = playbackData.audioConfig?.perceptualLoudnessDb,
                        playbackUrl = playbackData.playbackTracking?.videostatsPlaybackUrl?.baseUrl
                    ),
                )

                val now = LocalDateTime.now()
                val existing = getSongByIdBlocking(mediaId)?.song

                val updatedSong = if (existing != null) {
                    existing.copy(
                        dateDownload = existing.dateDownload ?: now,
                        // Rows inserted before a full metadata fetch (search-result add, queue
                        // add, local-scan hybrid) can have a null thumbnailUrl; backfill it here
                        // or a downloaded song is left with no thumbnail to show or pre-cache.
                        thumbnailUrl = existing.thumbnailUrl
                            ?: playbackData.videoDetails?.thumbnail?.thumbnails?.lastOrNull()?.url?.resize(1200, 1200),
                    )
                } else {
                    SongEntity(
                        id = mediaId,
                        title = playbackData.videoDetails?.title ?: "Unknown",
                        duration = playbackData.videoDetails?.lengthSeconds?.toIntOrNull() ?: 0,
                        thumbnailUrl = playbackData.videoDetails?.thumbnail?.thumbnails?.lastOrNull()?.url?.resize(1200, 1200),
                        dateDownload = now,
                        isDownloaded = false
                    )
                }

                upsert(updatedSong)

                // Pre-cache the high-res thumbnail immediately when download starts.
                // Keyed on the raw (un-resized) URL, not the default (the actual
                // request data, which is this same string): every UI thumbnail
                // request instead resizes this URL to its own target decode size
                // first, so without a shared stable key this entry sits under a
                // URL nothing else ever asks for and is invisible offline despite
                // being cached. ItemThumbnail/LocalThumbnail below key their
                // requests the same way, off the same DB-stored thumbnailUrl.
                updatedSong.thumbnailUrl?.let { url ->
                    val request = ImageRequest.Builder(context)
                        .data(url)
                        .diskCacheKey(url)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .build()
                    SingletonImageLoader.get(context).enqueue(request)
                }

                // --- CANVAS CACHING ---
                scope.launch {
                    val canvasSource = context.dataStore.data.map { it[CanvasSourceKey] ?: CanvasSource.AUTO.name }.first().let { name -> CanvasSource.entries.find { it.name == name } ?: CanvasSource.AUTO }

                    val storefront = Locale.getDefault().country.lowercase(Locale.ROOT).takeIf { it.length == 2 } ?: "us"
                    val requestedTitle = playbackData.videoDetails?.title.orEmpty()
                    val requestedArtist = playbackData.videoDetails?.author.orEmpty()
                    
                    val s = normalizeCanvasSongTitle(requestedTitle)
                    val a = normalizeCanvasArtistName(requestedArtist)

                    val canvas = when (canvasSource) {
                        CanvasSource.AUTO -> {
                            EchoMusicCanvasProvider.getBySongArtist(s, a)?.preferredAnimationUrl
                                ?: AppleMusicCanvasProvider.getBySongArtist(s, a, "", storefront)?.preferredAnimationUrl
                                ?: ViviMusicCanvasProvider.getBySongArtist(s, a)?.preferredAnimationUrl
                                ?: TidalCanvasProvider.getBySongArtist(s, a, "")?.preferredAnimationUrl
                        }
                        CanvasSource.ECHO_MUSIC -> EchoMusicCanvasProvider.getBySongArtist(s, a)?.preferredAnimationUrl
                        CanvasSource.APPLE_MUSIC -> AppleMusicCanvasProvider.getBySongArtist(s, a, "", storefront)?.preferredAnimationUrl
                        CanvasSource.VIVIMUSIC -> ViviMusicCanvasProvider.getBySongArtist(s, a)?.preferredAnimationUrl
                        CanvasSource.TIDAL -> TidalCanvasProvider.getBySongArtist(s, a, "")?.preferredAnimationUrl
                    }

                    canvas?.let { url ->
                        val dataSpec = DataSpec.Builder()
                            .setUri(url.toUri())
                            .setKey("$mediaId#canvas")
                            .setFlags(DataSpec.FLAG_ALLOW_CACHE_FRAGMENTATION)
                            .build()
                            
                        val dataSource = CacheDataSource.Factory()
                            .setCache(downloadCache)
                            .setUpstreamDataSourceFactory(DefaultDataSource.Factory(context))
                            .setCacheWriteDataSinkFactory(null)
                            .createDataSource()
                        
                        kotlin.runCatching {
                            val writer = CacheWriter(
                                dataSource,
                                dataSpec,
                                null,
                                null
                            )
                            writer.cache()
                            Timber.tag("CanvasDownload").d("Successfully cached canvas for $mediaId")
                        }.onFailure { e ->
                            Timber.tag("CanvasDownload").e(e, "Failed to cache canvas for $mediaId")
                        }
                    }
                }
            }

            // When ChunkedThrottleBypass is enabled, keep the raw YouTube stream URL free of
            // `&range=0-fullLength` so ChunkedThrottleBypassDataSource can slice it into optimal
            // 1 MB–1.5 MB range chunks with double-buffered prefetch (defeating CDN throttling).
            val useChunkedBypass = _acceleratorConfig.value.chunkedThrottleBypass
            val streamUrl = if (
                useChunkedBypass ||
                playbackData.isSaavnStream ||
                playbackData.isTidalStream ||
                playbackData.isSpineStream
            ) {
                playbackData.streamUrl
            } else {
                "${playbackData.streamUrl}&range=0-${format.contentLength ?: 10_000_000}"
            }

            // Absolute deadline, not a bare duration — the read above compares this
            // against System.currentTimeMillis(). MusicService's resolver already
            // stored it this way; this one was ~6h past the epoch, i.e. always stale.
            songUrlCache[mediaId] =
                streamUrl to System.currentTimeMillis() + (playbackData.streamExpiresInSeconds * 1000L)
            dataSpec.withUri(streamUrl.toUri())
        }

    val downloadNotificationHelper =
        DownloadNotificationHelper(context, ExoDownloadService.CHANNEL_ID)

    @OptIn(DelicateCoroutinesApi::class)
    val downloadManager: DownloadManager =
        DownloadManager(
            context,
            databaseProvider,
            downloadCache,
            dataSourceFactory,
            downloadExecutor,
        ).apply {
            maxParallelDownloads = _acceleratorConfig.value.maxParallelTracks
            // Built to post a notification on a failed download but never actually
            // registered anywhere — a failure produced no system notification, no
            // in-app error state (see the STATE_FAILED handling below/in the menus),
            // nothing. It just silently looked like the download had never happened.
            addListener(
                ExoDownloadService.TerminalStateNotificationHelper(
                    context,
                    downloadNotificationHelper,
                    ExoDownloadService.NOTIFICATION_ID + 1,
                )
            )
            addListener(
                object : DownloadManager.Listener {
                    override fun onDownloadChanged(
                        downloadManager: DownloadManager,
                        download: Download,
                        finalException: Exception?,
                    ) {
                        downloads.update { map ->
                            map.toMutableMap().apply {
                                set(download.request.id, download)
                            }
                        }

                        // finalException was being dropped on the floor, so a download
                        // that failed left no trace of WHY anywhere — which is exactly
                        // the situation in the "only half my songs download, and the
                        // Hindi ones never do" reports: no way to tell a region block
                        // from a dead stream URL from a network drop. Logged through
                        // Timber so it lands in the in-app log viewer (Settings ->
                        // Content -> Logs) and can be read off a user's device.
                        val title = Util.fromUtf8Bytes(download.request.data).ifBlank { "Online Track" }
                        if (download.state == Download.STATE_FAILED) {
                            Timber.e(
                                finalException,
                                "Download failed: id=%s title=%s reason=%d",
                                download.request.id,
                                title,
                                download.failureReason,
                            )
                        }

                        onTelemetryDownloadEvent(
                            download = download,
                            title = title,
                            failureMessage = finalException?.message?.takeIf { it.isNotBlank() },
                        )

                        scope.launch {
                            when (download.state) {
                                Download.STATE_COMPLETED -> {
                                    database.updateDownloadedInfo(download.request.id, true, LocalDateTime.now())
                                }
                                Download.STATE_FAILED,
                                Download.STATE_STOPPED,
                                Download.STATE_REMOVING -> {
                                    database.updateDownloadedInfo(download.request.id, false, null)
                                }
                                else -> {
                                }
                            }
                        }
                    }

                    override fun onDownloadRemoved(
                        downloadManager: DownloadManager,
                        download: Download,
                    ) {
                        downloads.update { map ->
                            map.toMutableMap().apply { remove(download.request.id) }
                        }
                        byteSampleHistory.remove(download.request.id)
                        smoothedSpeedById.remove(download.request.id)
                        batchTrackedIds.remove(download.request.id)
                        batchCompletedIds.remove(download.request.id)
                        batchFailedIds.remove(download.request.id)
                        scope.launch(Dispatchers.Main) {
                            refreshTransferTelemetryNow()
                        }
                    }
                }
            )
        }

    init {
        val result = mutableMapOf<String, Download>()
        val cursor = downloadManager.downloadIndex.getDownloads()
        while (cursor.moveToNext()) {
            result[cursor.download.request.id] = cursor.download
        }
        downloads.value = result
        val hasInFlight = result.values.any {
            it.state == Download.STATE_DOWNLOADING ||
                it.state == Download.STATE_QUEUED ||
                it.state == Download.STATE_RESTARTING
        }
        if (hasInFlight) {
            ensureTelemetryPolling()
        }

        // Reactively observe Download Accelerator settings so profile/concurrency changes
        // take effect immediately without restarting the app.
        scope.launch {
            appContext.dataStore.data
                .map { prefs ->
                    val profile = DownloadSpeedProfile.fromStored(
                        prefs[DownloadSpeedProfileKey] ?: DownloadSpeedProfile.TURBO.name,
                    )
                    val customParallel = prefs[DownloadParallelTracksKey] ?: 0
                    val customSegments = prefs[DownloadTurboSegmentsKey] ?: 0
                    val chunkedBypass = prefs[DownloadChunkedThrottleBypassKey] ?: true
                    val fastTranscode = prefs[DownloadFastTranscodeKey] ?: true
                    Tuple5(profile, customParallel, customSegments, chunkedBypass, fastTranscode)
                }
                .distinctUntilChanged()
                .collect {
                    val resolved = DownloadAcceleratorConfig.resolve(appContext)
                    _acceleratorConfig.value = resolved
                    withContext(Dispatchers.Main) {
                        if (downloadManager.maxParallelDownloads != resolved.maxParallelTracks) {
                            downloadManager.maxParallelDownloads = resolved.maxParallelTracks
                        }
                    }
                }
        }
    }

    private data class Tuple5<A, B, C, D, E>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
        val fifth: E,
    )

    /**
     * Proactively pre-resolves stream URLs for upcoming queued tracks into [songUrlCache]
     * in parallel so there is zero API-resolution stall when a download worker slot opens.
     */
    private fun prewarmQueuedUrls(activeDownloads: List<Download>) {
        val lookahead = _acceleratorConfig.value.prewarmLookahead
        if (lookahead <= 0) return
        val now = System.currentTimeMillis()
        val queuedIds = activeDownloads
            .asSequence()
            .filter { it.state == Download.STATE_QUEUED }
            .map { it.request.id }
            .filter { id ->
                val cached = songUrlCache[id]
                (cached == null || cached.second <= now + 30_000L) &&
                    !playerCache.isCached(id, 0L, 1L) &&
                    prewarmingIds.add(id)
            }
            .take(lookahead)
            .toList()

        for (mediaId in queuedIds) {
            scope.launch {
                try {
                    prewarmSemaphore.withPermit {
                        val playbackData = YTPlayerUtils.playerResponseForPlayback(
                            mediaId,
                            audioQuality = audioQuality,
                            connectivityManager = connectivityManager,
                            context = appContext,
                            allowLossless = false,
                        ).getOrNull() ?: return@withPermit

                        val useChunkedBypass = _acceleratorConfig.value.chunkedThrottleBypass
                        val streamUrl = if (
                            useChunkedBypass ||
                            playbackData.isSaavnStream ||
                            playbackData.isTidalStream ||
                            playbackData.isSpineStream
                        ) {
                            playbackData.streamUrl
                        } else {
                            "${playbackData.streamUrl}&range=0-${playbackData.format.contentLength ?: 10_000_000}"
                        }
                        songUrlCache[mediaId] =
                            streamUrl to (System.currentTimeMillis() + playbackData.streamExpiresInSeconds * 1000L)
                    }
                } catch (e: Exception) {
                    Timber.d(e, "Stream URL pre-warm skipped for %s", mediaId)
                } finally {
                    prewarmingIds.remove(mediaId)
                }
            }
        }
    }

    private fun onTelemetryDownloadEvent(
        download: Download,
        title: String,
        failureMessage: String?,
    ) {
        when (download.state) {
            Download.STATE_QUEUED,
            Download.STATE_DOWNLOADING,
            Download.STATE_RESTARTING,
            -> {
                summaryDismissJob?.cancel()
                batchTrackedIds.add(download.request.id)
                batchFailedIds.remove(download.request.id)
                lastBatchTitle = title
                lastBatchError = null
                ensureTelemetryPolling()
            }

            Download.STATE_COMPLETED -> {
                if (batchTrackedIds.contains(download.request.id)) {
                    batchCompletedIds.add(download.request.id)
                    lastBatchTitle = title
                }
                byteSampleHistory.remove(download.request.id)
                smoothedSpeedById.remove(download.request.id)
                scope.launch(Dispatchers.Main) { refreshTransferTelemetryNow() }
            }

            Download.STATE_FAILED -> {
                if (batchTrackedIds.contains(download.request.id)) {
                    batchFailedIds.add(download.request.id)
                    lastBatchTitle = title
                    lastBatchError = failureMessage ?: "Download failed"
                }
                byteSampleHistory.remove(download.request.id)
                smoothedSpeedById.remove(download.request.id)
                scope.launch(Dispatchers.Main) { refreshTransferTelemetryNow() }
            }

            Download.STATE_STOPPED,
            Download.STATE_REMOVING,
            -> {
                byteSampleHistory.remove(download.request.id)
                smoothedSpeedById.remove(download.request.id)
                scope.launch(Dispatchers.Main) { refreshTransferTelemetryNow() }
            }
        }
    }

    private fun ensureTelemetryPolling() {
        if (telemetryPollJob?.isActive == true) return
        telemetryPollJob = scope.launch {
            while (true) {
                val stillActive = withContext(Dispatchers.Main) {
                    refreshTransferTelemetryNow()
                }
                if (!stillActive) break
                delay(400L)
            }
        }
    }

    /** Must be called on Main looper so DownloadManager.currentDownloads is safely read. */
    private fun refreshTransferTelemetryNow(): Boolean {
        val current = downloadManager.currentDownloads
        val activeDownloads = current.filter {
            it.state == Download.STATE_DOWNLOADING ||
                it.state == Download.STATE_QUEUED ||
                it.state == Download.STATE_RESTARTING
        }
        val now = System.currentTimeMillis()

        if (activeDownloads.isNotEmpty()) {
            summaryDismissJob?.cancel()
            activeDownloads.forEach { batchTrackedIds.add(it.request.id) }
            prewarmQueuedUrls(activeDownloads)

            var aggregateSpeed = 0L
            var totalDownloadedBytes = 0L
            var totalKnownContentBytes = 0L
            var knownLengthCount = 0
            var progressFractionSum = 0f

            val items = activeDownloads.map { d ->
                val id = d.request.id
                val title = Util.fromUtf8Bytes(d.request.data).ifBlank { "Online Track" }
                val bytes = d.bytesDownloaded.coerceAtLeast(0L)
                val length = d.contentLength.takeIf { it != C.LENGTH_UNSET.toLong() && it > 0L } ?: 0L
                val rawPercent = d.percentDownloaded
                val percent = when {
                    rawPercent != C.PERCENTAGE_UNSET.toFloat() && rawPercent >= 0f -> rawPercent.coerceIn(0f, 100f)
                    length > 0L -> ((bytes.toFloat() / length.toFloat()) * 100f).coerceIn(0f, 100f)
                    else -> -1f
                }

                val prev = byteSampleHistory[id]
                val speed = if (d.state == Download.STATE_DOWNLOADING && prev != null) {
                    val dt = (now - prev.second).coerceAtLeast(1L)
                    val deltaBytes = (bytes - prev.first).coerceAtLeast(0L)
                    val instant = (deltaBytes * 1000L) / dt
                    val oldSmooth = smoothedSpeedById[id] ?: instant
                    val smooth = if (oldSmooth == 0L) instant else (oldSmooth * 6 + instant * 4) / 10
                    smoothedSpeedById[id] = smooth
                    smooth
                } else if (d.state == Download.STATE_DOWNLOADING) {
                    smoothedSpeedById[id] ?: 0L
                } else {
                    0L
                }
                byteSampleHistory[id] = bytes to now

                aggregateSpeed += speed
                totalDownloadedBytes += bytes
                if (length > 0L) {
                    totalKnownContentBytes += length
                    knownLengthCount++
                }
                progressFractionSum += if (percent >= 0f) (percent / 100f) else 0f

                val itemEta = if (speed > 1024L && length > bytes) {
                    ((length - bytes) / speed).coerceAtLeast(1L)
                } else {
                    null
                }

                ActiveDownloadTelemetry(
                    id = id,
                    title = title,
                    state = d.state,
                    percent = percent,
                    bytesDownloaded = bytes,
                    contentLength = length,
                    speedBytesPerSec = speed,
                    etaSeconds = itemEta,
                )
            }.sortedByDescending { it.state == Download.STATE_DOWNLOADING }

            val totalBatch = maxOf(batchTrackedIds.size, items.size + batchCompletedIds.size + batchFailedIds.size)
            val completedCount = batchCompletedIds.size
            val overallProgress = if (totalBatch > 0) {
                val hasKnown = items.any { it.percent >= 0f } || completedCount > 0
                if (hasKnown) {
                    ((completedCount.toFloat() + progressFractionSum) / totalBatch.toFloat()).coerceIn(0f, 1f)
                } else {
                    -1f
                }
            } else {
                -1f
            }

            val remainingBytes = (totalKnownContentBytes - totalDownloadedBytes).coerceAtLeast(0L)
            val batchEta = if (aggregateSpeed > 1024L && knownLengthCount == items.size && remainingBytes > 0L) {
                (remainingBytes / aggregateSpeed).coerceAtLeast(1L)
            } else {
                items.firstOrNull { it.state == Download.STATE_DOWNLOADING }?.etaSeconds
            }

            val cfg = _acceleratorConfig.value
            val activeBadge = if (cfg.chunkedThrottleBypass) {
                "${cfg.effectiveProfile.shortBadge} · ${cfg.maxParallelTracks}×"
            } else {
                cfg.effectiveProfile.shortBadge
            }

            _transferSnapshot.value = DownloadBatchSnapshot(
                activeItems = items,
                totalInBatch = totalBatch,
                completedInBatch = completedCount,
                failedInBatch = batchFailedIds.size,
                overallProgress = overallProgress,
                aggregateSpeedBytesPerSec = aggregateSpeed,
                totalBytesDownloaded = totalDownloadedBytes,
                totalContentLength = totalKnownContentBytes,
                etaSeconds = batchEta,
                status = TransferStatus.RUNNING,
                summaryTitle = items.firstOrNull()?.title ?: lastBatchTitle,
                speedBadge = activeBadge,
            )
            return true
        }

        // No active downloads left: emit brief completion/failure banner if a batch ran
        val trackedTotal = batchTrackedIds.size
        val completed = batchCompletedIds.size
        val failed = batchFailedIds.size
        if (trackedTotal > 0 && (completed > 0 || failed > 0)) {
            val allFailed = completed == 0 && failed > 0
            val titleText = when {
                allFailed && failed == 1 -> lastBatchTitle.ifBlank { "Download failed" }
                allFailed -> "$failed downloads failed"
                completed == 1 && failed == 0 -> lastBatchTitle.ifBlank { "Song downloaded" }
                failed > 0 -> "$completed downloaded · $failed failed"
                else -> "$completed songs downloaded"
            }
            _transferSnapshot.value = DownloadBatchSnapshot(
                activeItems = emptyList(),
                totalInBatch = trackedTotal,
                completedInBatch = completed,
                failedInBatch = failed,
                overallProgress = if (allFailed) 0f else 1f,
                status = if (allFailed) TransferStatus.FAILED else TransferStatus.COMPLETED,
                summaryTitle = titleText,
                errorMessage = if (allFailed) lastBatchError else null,
            )
            resetBatchTracking()
            scheduleSummaryDismiss(if (allFailed) 5000L else 3600L)
        } else {
            resetBatchTracking()
            if (_transferSnapshot.value?.status == TransferStatus.RUNNING) {
                _transferSnapshot.value = null
            }
        }
        return false
    }

    private fun resetBatchTracking() {
        batchTrackedIds.clear()
        batchCompletedIds.clear()
        batchFailedIds.clear()
        byteSampleHistory.clear()
        smoothedSpeedById.clear()
    }

    private fun scheduleSummaryDismiss(delayMs: Long) {
        summaryDismissJob?.cancel()
        summaryDismissJob = scope.launch {
            delay(delayMs)
            val current = _transferSnapshot.value
            if (current != null && current.status != TransferStatus.RUNNING) {
                _transferSnapshot.value = null
            }
        }
    }

    fun dismissTransferSummary() {
        summaryDismissJob?.cancel()
        if (_transferSnapshot.value?.status != TransferStatus.RUNNING) {
            _transferSnapshot.value = null
        }
    }

    fun cancelActiveDownload(songId: String) {
        DownloadService.sendRemoveDownload(appContext, ExoDownloadService::class.java, songId, false)
    }

    fun cancelAllActiveDownloads() {
        val activeIds = _transferSnapshot.value?.activeItems?.map { it.id }.orEmpty()
        activeIds.forEach { id ->
            DownloadService.sendRemoveDownload(appContext, ExoDownloadService::class.java, id, false)
        }
        resetBatchTracking()
        _transferSnapshot.value = null
    }

    fun getDownload(songId: String): Flow<Download?> = downloads.map { it[songId] }

    fun release() {
        telemetryPollJob?.cancel()
        summaryDismissJob?.cancel()
        scope.cancel()
        downloadExecutor.shutdownNow()
    }
}
