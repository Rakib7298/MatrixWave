/**
 * Matrix Wave — Video & IPTV Module (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.video.local

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Memory-bounded LRU video thumbnail loader running strictly on [Dispatchers.IO].
 * Uses Android Q+ `ContentResolver.loadThumbnail` with graceful [MediaMetadataRetriever] fallback.
 */
object LocalVideoThumbnailLoader {
    // Cap memory cache at ~12 MB so scrolling huge video libraries never causes OOM
    private val cache = object : LruCache<String, Bitmap>(12 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    fun getCached(uri: String): Bitmap? = cache.get(uri)

    suspend fun load(
        context: Context,
        uriString: String,
        widthPx: Int = 320,
        heightPx: Int = 180,
    ): Bitmap? {
        cache.get(uriString)?.let { return it }
        return withContext(Dispatchers.IO) {
            cache.get(uriString)?.let { return@withContext it }
            val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@withContext null
            val bitmap: Bitmap? = if (com.beatwave.music.video.vault.VaultMediaLocker.isVaultUri(uriString)) {
                val mds = com.beatwave.music.video.vault.VaultMediaLocker.createAndroidMediaDataSource(context, uriString)
                if (mds != null) {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(mds)
                        retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                            ?: retriever.getFrameAtTime(0L)
                    } catch (_: Throwable) {
                        null
                    } finally {
                        runCatching { retriever.release() }
                        runCatching { mds.close() }
                    }
                } else null
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    runCatching {
                        context.contentResolver.loadThumbnail(uri, Size(widthPx, heightPx), null)
                    }.getOrNull()
                } else {
                    null
                } ?: extractFrameFallback(context, uri)
            }

            if (bitmap != null) {
                cache.put(uriString, bitmap)
            }
            bitmap
        }
    }

    private fun extractFrameFallback(context: Context, uri: Uri): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }
}
