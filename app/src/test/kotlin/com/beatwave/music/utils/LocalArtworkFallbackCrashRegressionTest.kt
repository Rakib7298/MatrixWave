package com.beatwave.music.utils

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Regression test suite for the v1.2.0 ConcurrentHashMap.putVal NullPointerException crash
 * triggered when local audio tracks without embedded artwork (or stale persisted URIs from
 * previous days) resolved to `null` and were cached in `LocalArtworkFallback`.
 */
class LocalArtworkFallbackCrashRegressionTest {

    @Test
    fun `caching null value for missing or stale saved local audio never throws NullPointerException`() {
        val cache = SafeNullableCache<String>(maxEntries = 8)

        // Simulates a persisted local song from days ago whose file has no embedded cover art or was deleted
        val staleKey = "content://media/external/audio/media/999999"
        cache.put(staleKey, null)

        val lookup = cache.get(staleKey)
        assertTrue("Expected cache Hit(null) sentinel for absent artwork", lookup is CacheLookup.Hit)
        assertNull((lookup as CacheLookup.Hit).value)
    }

    @Test
    fun `null and blank keys are safely ignored without crashing ConcurrentHashMap`() {
        val cache = SafeNullableCache<String>(maxEntries = 8)

        cache.put(null, "art")
        cache.put(null, null)
        cache.put("", "art")
        cache.put("   ", null)

        assertEquals(0, cache.size)
        assertEquals(CacheLookup.Miss, cache.get(null))
        assertEquals(CacheLookup.Miss, cache.get(""))
        assertEquals(CacheLookup.Miss, cache.get("   "))
    }

    @Test
    fun `present and absent transitions and bounded eviction work safely`() {
        val cache = SafeNullableCache<String>(maxEntries = 3)

        cache.put("content://a", null)
        cache.put("content://b", "bitmap_b")
        cache.put("content://c", null)
        assertEquals(3, cache.size)

        // Overwrite absent -> present and present -> absent
        cache.put("content://a", "bitmap_a")
        cache.put("content://b", null)
        assertEquals(CacheLookup.Hit("bitmap_a"), cache.get("content://a"))
        assertEquals(CacheLookup.Hit(null), cache.get("content://b"))

        // Exceeding maxEntries clears cleanly and stores the new entry
        cache.put("content://d", null)
        assertEquals(1, cache.size)
        assertEquals(CacheLookup.Hit(null), cache.get("content://d"))
    }

    @Test
    fun `concurrent mixed null and non-null writes across threads never throw NPE`() {
        val cache = SafeNullableCache<String>(maxEntries = 16)
        val pool = Executors.newFixedThreadPool(4)
        val failure = AtomicReference<Throwable?>(null)
        val latch = CountDownLatch(4)

        repeat(4) { worker ->
            pool.submit {
                try {
                    for (i in 0 until 200) {
                        val key = if (i % 10 == 0) null else "content://media/external/audio/media/${worker}_$i"
                        val value = if (i % 2 == 0) null else "art_${worker}_$i"
                        cache.put(key, value)
                        cache.get(key)
                    }
                } catch (t: Throwable) {
                    failure.compareAndSet(null, t)
                } finally {
                    latch.countDown()
                }
            }
        }

        assertTrue(latch.await(10, TimeUnit.SECONDS))
        pool.shutdownNow()
        assertNull("Concurrent writes must never throw: ${failure.get()}", failure.get())
    }

    @Test
    fun `cancelled coroutine does not write stale result into shared cache`() = runBlocking {
        val cache = SafeNullableCache<String>(maxEntries = 8)
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        var sawCancellation = false

        val job = launch(Dispatchers.Default) {
            try {
                val loaded: String? = withContext(Dispatchers.IO) {
                    started.complete(Unit)
                    gate.await()
                    null
                }
                currentCoroutineContext().ensureActive()
                cache.put("content://media/external/audio/media/42", loaded)
            } catch (_: CancellationException) {
                sawCancellation = true
                throw CancellationException("propagated")
            }
        }

        started.await()
        job.cancel()
        gate.complete(Unit)
        job.join()

        assertTrue("CancellationException should propagate properly", sawCancellation)
        assertEquals(
            "Cancelled load must not mutate shared cache",
            CacheLookup.Miss,
            cache.get("content://media/external/audio/media/42"),
        )
    }

    @Test
    fun `fallback atmosphere palette safely handles null, empty, and extreme hash seeds`() {
        val fromNull = LocalArtworkFallback.resolveFallbackAtmosphereColors(null, isDark = true)
        val fromEmpty = LocalArtworkFallback.resolveFallbackAtmosphereColors("   ", isDark = false)
        // "polygenelubricants" has hashCode() == Int.MIN_VALUE in JVM — verifies no NegativeArrayIndex crash!
        val fromMinIntHash = LocalArtworkFallback.resolveFallbackAtmosphereColors("polygenelubricants", isDark = true)

        assertEquals(3, fromNull.size)
        assertEquals(3, fromEmpty.size)
        assertEquals(3, fromMinIntHash.size)
        assertTrue(fromMinIntHash.all { it.alpha == 1f })
    }
}
