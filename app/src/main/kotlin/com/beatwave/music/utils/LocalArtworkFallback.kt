/**
 * Matrix Wave Player — Local Audio Artwork Resolver & Atmospheric Fallback Palette (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/**
 * Result of looking up a key in [SafeNullableCache].
 * Distinguishes between a missing key ([Miss]) and a cached entry whose resolved value was
 * absent/null ([Hit] with `value = null`), without ever putting a raw `null` into
 * [ConcurrentHashMap] (which throws [NullPointerException] on null keys or values).
 */
internal sealed interface CacheLookup<out V> {
    data object Miss : CacheLookup<Nothing>
    data class Hit<V>(val value: V?) : CacheLookup<V>
}

/**
 * Thread-safe bounded cache backed by [ConcurrentHashMap] that safely represents absent (`null`)
 * values using a non-null sentinel object so [ConcurrentHashMap.put] can NEVER throw
 * [NullPointerException] on null keys or null values.
 */
internal class SafeNullableCache<V : Any>(
    private val maxEntries: Int = 24,
) {
    private sealed interface Entry<out V> {
        data class Present<V : Any>(val value: V) : Entry<V>
        data object Absent : Entry<Nothing>
    }

    private val map = ConcurrentHashMap<String, Entry<V>>()

    fun get(key: String?): CacheLookup<V> {
        val safeKey = key?.trim()?.takeIf { it.isNotEmpty() } ?: return CacheLookup.Miss
        return when (val entry = map[safeKey]) {
            null -> CacheLookup.Miss
            is Entry.Present -> CacheLookup.Hit(entry.value)
            Entry.Absent -> CacheLookup.Hit(null)
        }
    }

    fun put(key: String?, value: V?) {
        val safeKey = key?.trim()?.takeIf { it.isNotEmpty() } ?: return
        if (map.size >= maxEntries && !map.containsKey(safeKey)) {
            map.clear()
        }
        val entry: Entry<V> = if (value != null) Entry.Present(value) else Entry.Absent
        map[safeKey] = entry
    }

    fun remove(key: String?) {
        val safeKey = key?.trim()?.takeIf { it.isNotEmpty() } ?: return
        map.remove(safeKey)
    }

    fun clear() {
        map.clear()
    }

    val size: Int get() = map.size
}

/**
 * Resolves embedded artwork for on-device local audio files (where MediaStore's legacy
 * `content://media/external/audio/albumart/<id>` URI frequently fails on Android 10+) and
 * provides a cohesive, Apple-Music-grade opaque atmospheric gradient palette whenever a
 * track has no cover art so the full-screen player never exposes underlying screens.
 */
object LocalArtworkFallback {

    private const val MAX_CACHE_ENTRIES = 24
    private val embeddedCache = SafeNullableCache<Bitmap>(maxEntries = MAX_CACHE_ENTRIES)

    /** Clears cached embedded artwork entries (e.g. after media rescan or memory trim). */
    fun clearCache() {
        embeddedCache.clear()
    }

    /** True when the URI/id points to a local device content or file resource. */
    fun isLocalContentUri(uri: String?): Boolean {
        if (uri.isNullOrBlank()) return false
        return uri.startsWith("content://", ignoreCase = true) ||
            uri.startsWith("file://", ignoreCase = true)
    }

    /**
     * Attempts to load embedded album art directly from a local audio `content://` or `file://` URI
     * using Android 10+ `ContentResolver.loadThumbnail` first and `MediaMetadataRetriever.embeddedPicture`
     * as a universal fallback.
     *
     * - Safely handles missing, moved, deleted, or corrupted local URIs from persisted state.
     * - Never stores raw `null` into [ConcurrentHashMap] (uses [SafeNullableCache] sentinel).
     * - Respects coroutine cancellation and does not write to shared cache after cancellation.
     */
    suspend fun loadEmbeddedArtworkBitmap(
        context: Context,
        mediaIdOrUri: String?,
        maxSidePx: Int = 720,
    ): Bitmap? {
        if (!isLocalContentUri(mediaIdOrUri)) return null
        val key = mediaIdOrUri?.trim()?.takeIf { it.isNotEmpty() } ?: return null

        when (val lookup = embeddedCache.get(key)) {
            is CacheLookup.Hit -> {
                val cached = lookup.value
                if (cached == null) return null
                if (!cached.isRecycled) return cached
                embeddedCache.remove(key)
            }
            CacheLookup.Miss -> Unit
        }

        val appContext = context.applicationContext
        val bitmap = withContext(Dispatchers.IO) {
            currentCoroutineContext().ensureActive()
            val uri = runCatching { Uri.parse(key) }.getOrNull() ?: return@withContext null

            // 1. Modern Android 10+ scoped-storage thumbnail loader (reads embedded MP3/FLAC/M4A art)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val thumb = try {
                    appContext.contentResolver.loadThumbnail(uri, Size(maxSidePx, maxSidePx), null)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    null
                }
                if (thumb != null && !thumb.isRecycled && thumb.width > 0 && thumb.height > 0) {
                    return@withContext thumb
                }
            }

            currentCoroutineContext().ensureActive()

            // 2. Universal MediaMetadataRetriever embedded picture extraction
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(appContext, uri)
                val picture = retriever.embeddedPicture
                if (picture != null && picture.isNotEmpty()) {
                    decodeSampledBitmap(picture, maxSidePx)
                } else {
                    null
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }

        // Do not mutate shared cache if the caller's coroutine was cancelled while IO ran.
        currentCoroutineContext().ensureActive()

        val validBitmap = bitmap?.takeIf { !it.isRecycled }
        embeddedCache.put(key, validBitmap)
        return validBitmap
    }

    private fun decodeSampledBitmap(data: ByteArray, maxSidePx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
        var sampleSize = 1
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        if (maxDim > maxSidePx && maxSidePx > 0) {
            while (maxDim / (sampleSize * 2) >= maxSidePx) {
                sampleSize *= 2
            }
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return runCatching { BitmapFactory.decodeByteArray(data, 0, data.size, opts) }.getOrNull()
    }

    /**
     * Curated Apple-Music-class deep atmospheric 3-stop palettes for tracks without cover art.
     * Every stop is 100% opaque with refined dark luminosity so white typography and liquid-glass
     * player controls look as crisp and rich as online tracks with blurred artwork.
     */
    private val DarkAtmosphericPalettes: List<List<Color>> = listOf(
        // Midnight Indigo & Deep Sapphire
        listOf(Color(0xFF1A2142), Color(0xFF10152B), Color(0xFF070912)),
        // Deep Royal Plum & Obsidian Velvet
        listOf(Color(0xFF2D193C), Color(0xFF191026), Color(0xFF090710)),
        // Abyssal Teal & Slate Ocean
        listOf(Color(0xFF122C38), Color(0xFF0C1C26), Color(0xFF060D12)),
        // Crimson Dusk & Smoked Charcoal
        listOf(Color(0xFF341824), Color(0xFF1D0F17), Color(0xFF0B070A)),
        // Emerald Pine & Deep Graphite
        listOf(Color(0xFF132D27), Color(0xFF0C1D1A), Color(0xFF060E0D)),
        // Burnished Bronze & Midnight Espresso
        listOf(Color(0xFF32231B), Color(0xFF1D1511), Color(0xFF0B0807)),
    )

    private val LightAtmosphericPalettes: List<List<Color>> = listOf(
        listOf(Color(0xFF28355E), Color(0xFF19223E), Color(0xFF0E1324)),
        listOf(Color(0xFF3F2554), Color(0xFF271738), Color(0xFF140C1E)),
        listOf(Color(0xFF1D4352), Color(0xFF122B36), Color(0xFF0A171E)),
        listOf(Color(0xFF4A2334), Color(0xFF2E1622), Color(0xFF170B11)),
        listOf(Color(0xFF1D443A), Color(0xFF122C26), Color(0xFF0A1714)),
        listOf(Color(0xFF473327), Color(0xFF2B1F18), Color(0xFF15100C)),
    )

    /**
     * Deterministic 3-color atmospheric gradient palette derived from the track's seed
     * (title/id) so every local song without artwork gets a stable, clean, rich look.
     */
    fun resolveFallbackAtmosphereColors(
        seed: String?,
        isDark: Boolean = true,
    ): List<Color> {
        val palettes = if (isDark) DarkAtmosphericPalettes else LightAtmosphericPalettes
        val safeSeed = seed?.trim().orEmpty()
        if (safeSeed.isEmpty()) return palettes[0]
        val hash = safeSeed.hashCode()
        // abs(Int.MIN_VALUE) stays negative in Kotlin/JVM; mask sign bit to guarantee >= 0
        val index = (hash and Int.MAX_VALUE) % palettes.size
        return palettes[index]
    }
}
