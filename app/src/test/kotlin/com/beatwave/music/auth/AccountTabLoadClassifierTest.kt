package com.beatwave.music.auth

import com.beatwave.music.viewmodels.AccountFailureKind
import com.beatwave.music.viewmodels.AccountTabLoadClassifier
import com.music.innertube.models.PlaylistItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class AccountTabLoadClassifierTest {

    @Test
    fun classifiesSessionExpiredEmptyNetworkAndGenericErrorsDeterministically() {
        assertEquals(
            AccountFailureKind.SESSION_EXPIRED,
            AccountTabLoadClassifier.classify(IllegalStateException("HTTP 401 Unauthorized")),
        )
        assertEquals(
            AccountFailureKind.EMPTY_CONTENT,
            AccountTabLoadClassifier.classify(IllegalStateException("No content found for browseId=FEmusic_liked_playlists")),
        )
        assertEquals(
            AccountFailureKind.NETWORK_OFFLINE,
            AccountTabLoadClassifier.classify(UnknownHostException("music.youtube.com")),
        )
        assertEquals(
            AccountFailureKind.NETWORK_OFFLINE,
            AccountTabLoadClassifier.classify(SocketTimeoutException("Read timed out")),
        )
        assertEquals(
            AccountFailureKind.GENERIC_ERROR,
            AccountTabLoadClassifier.classify(IllegalArgumentException("Unexpected parser mismatch")),
        )
    }

    @Test
    fun accountLibraryCacheIsolatesSessionsAndClearsOnAccountSwitch() {
        val cache = AccountLibraryCache()
        val item = PlaylistItem(
            id = "PL123",
            title = "Favorites",
            author = null,
            songCountText = "10 songs",
            thumbnail = null,
            playEndpoint = null,
            shuffleEndpoint = null,
            radioEndpoint = null,
        )

        cache.putPlaylists("sessionA", listOf(item), "next_page_token")
        assertNotNull(cache.getPlaylists("sessionA"))
        assertEquals(1, cache.getPlaylists("sessionA")?.items?.size)
        assertEquals("next_page_token", cache.getPlaylists("sessionA")?.continuation)

        // Switching session key invalidates previous user's cache automatically
        assertNull(cache.getPlaylists("sessionB"))
        assertNull(cache.getPlaylists("sessionA"))
    }
}
