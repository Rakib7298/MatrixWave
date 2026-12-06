/**
 * Matrix Wave — Video & IPTV Module (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.video.local

import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * Automatic multi-volume Android MediaStore video scanner with reactive
 * [ContentObserver] updates, folder grouping, excluded-folder filtering,
 * duplicate detection, and SAF single-file metadata resolution.
 *
 * Works 100% offline with zero unnecessary permissions.
 */
object LocalVideoScanner {

    private val pathColumn: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.RELATIVE_PATH
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Video.Media.DATA
        }

    private fun extractFolderPath(raw: String?): String {
        if (raw.isNullOrBlank()) return "Internal Storage"
        val dir = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            raw
        } else {
            raw.substringBeforeLast('/', "")
        }
        return dir.trim('/').ifBlank { "Internal Storage" }
    }

    /**
     * Emits a ping whenever MediaStore reports video file additions, deletions, or updates.
     */
    @OptIn(kotlinx.coroutines.FlowPreview::class)
    fun observeMediaStoreChanges(context: Context): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        runCatching {
            context.contentResolver.registerContentObserver(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                true,
                observer,
            )
        }
        awaitClose {
            runCatching { context.contentResolver.unregisterContentObserver(observer) }
        }
    }.debounce(800L)

    suspend fun scanAllVideos(
        context: Context,
        excludedFolders: Set<String> = emptySet(),
    ): List<LocalVideoItem> = withContext(Dispatchers.IO) {
        val results = mutableListOf<LocalVideoItem>()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            pathColumn,
        )

        val collections = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { MediaStore.getExternalVolumeNames(context) }
                .getOrDefault(setOf(MediaStore.VOLUME_EXTERNAL_PRIMARY))
                .map { MediaStore.Video.Media.getContentUri(it) }
        } else {
            listOf(MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
        }

        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

        for (collection in collections) {
            runCatching {
                context.contentResolver.query(collection, projection, null, null, sortOrder)
            }.onFailure { err ->
                Timber.w(err, "MediaStore video query failed for %s", collection)
            }.getOrNull()?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.Video.Media._ID)
                val titleCol = cursor.getColumnIndex(MediaStore.Video.Media.TITLE)
                val nameCol = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
                val durCol = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
                val addedCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
                val modCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_MODIFIED)
                val widthCol = cursor.getColumnIndex(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT)
                val mimeCol = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
                val bucketCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val pathCol = cursor.getColumnIndex(pathColumn)
                if (idCol < 0) return@use

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    if (size <= 0L) continue

                    val rawPath = if (pathCol >= 0) cursor.getString(pathCol) else null
                    val folderPath = extractFolderPath(rawPath)
                    if (excludedFolders.any { ex -> folderPath == ex || folderPath.startsWith("$ex/") }) {
                        continue
                    }

                    val displayName = (if (nameCol >= 0) cursor.getString(nameCol) else null) ?: "Video"
                    val title = (if (titleCol >= 0) cursor.getString(titleCol) else null)
                        ?.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast('.')
                    val bucket = (if (bucketCol >= 0) cursor.getString(bucketCol) else null)
                        ?.takeIf { it.isNotBlank() }
                        ?: folderPath.substringAfterLast('/').ifBlank { "Internal Storage" }

                    val uri = ContentUris.withAppendedId(collection, id).toString()
                    results.add(
                        LocalVideoItem(
                            uri = uri,
                            mediaStoreId = id,
                            title = title,
                            displayName = displayName,
                            durationMs = if (durCol >= 0) cursor.getLong(durCol).coerceAtLeast(0L) else 0L,
                            sizeBytes = size,
                            dateAddedSec = if (addedCol >= 0) cursor.getLong(addedCol) else 0L,
                            dateModifiedSec = if (modCol >= 0) cursor.getLong(modCol) else 0L,
                            width = if (widthCol >= 0) cursor.getInt(widthCol).coerceAtLeast(0) else 0,
                            height = if (heightCol >= 0) cursor.getInt(heightCol).coerceAtLeast(0) else 0,
                            mimeType = (if (mimeCol >= 0) cursor.getString(mimeCol) else null) ?: "video/*",
                            folderPath = folderPath,
                            folderName = bucket,
                        ),
                    )
                }
            }
        }
        results
    }

    fun groupByFolders(videos: List<LocalVideoItem>): List<LocalVideoFolder> =
        videos.groupBy { it.folderPath }
            .map { (path, items) ->
                LocalVideoFolder(
                    path = path,
                    name = items.first().folderName,
                    videoCount = items.size,
                    totalSizeBytes = items.sumOf { it.sizeBytes },
                    previewUri = items.firstOrNull()?.uri,
                )
            }
            .sortedBy { it.name.lowercase() }

    fun sortVideos(
        videos: List<LocalVideoItem>,
        mode: LocalVideoSortMode,
        playedAtByUri: Map<String, Long> = emptyMap(),
    ): List<LocalVideoItem> =
        when (mode) {
            LocalVideoSortMode.DATE -> videos.sortedByDescending { it.dateAddedSec }
            LocalVideoSortMode.NAME -> videos.sortedBy { it.title.lowercase() }
            LocalVideoSortMode.RECENTLY_PLAYED -> videos.sortedByDescending { playedAtByUri[it.uri] ?: 0L }
            LocalVideoSortMode.DURATION -> videos.sortedByDescending { it.durationMs }
            LocalVideoSortMode.SIZE -> videos.sortedByDescending { it.sizeBytes }
            LocalVideoSortMode.RESOLUTION -> videos.sortedByDescending { it.pixelCount }
        }

    /**
     * Detects likely duplicate local videos sharing identical byte size and duration (within 1s).
     */
    fun detectDuplicates(videos: List<LocalVideoItem>): List<DuplicateVideoGroup> =
        videos
            .filter { it.sizeBytes > 0L && it.durationMs > 0L }
            .groupBy { "${it.sizeBytes}_${it.durationMs / 1000L}" }
            .filterValues { it.size > 1 }
            .map { (sig, list) -> DuplicateVideoGroup(signature = sig, videos = list) }

    /**
     * Resolves metadata for a manually picked SAF document URI.
     */
    suspend fun inspectSafUri(context: Context, uri: Uri): LocalVideoItem = withContext(Dispatchers.IO) {
        var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Imported Video"
        var size = 0L
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { c ->
                if (c.moveToFirst()) {
                    c.getString(0)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                    if (!c.isNull(1)) size = c.getLong(1)
                }
            }
        }

        var durationMs = 0L
        var width = 0
        var height = 0
        val retriever = MediaMetadataRetriever()
        runCatching {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        }
        runCatching { retriever.release() }

        LocalVideoItem(
            uri = uri.toString(),
            mediaStoreId = uri.toString().hashCode().toLong(),
            title = displayName.substringBeforeLast('.').ifBlank { displayName },
            displayName = displayName,
            durationMs = durationMs,
            sizeBytes = size,
            dateAddedSec = System.currentTimeMillis() / 1000L,
            dateModifiedSec = System.currentTimeMillis() / 1000L,
            width = width,
            height = height,
            mimeType = context.contentResolver.getType(uri) ?: "video/*",
            folderPath = "Imported",
            folderName = "Imported",
        )
    }
}
