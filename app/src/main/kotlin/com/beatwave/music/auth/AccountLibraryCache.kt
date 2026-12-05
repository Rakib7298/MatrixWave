/**
 * Matrix Wave — Account Library In-Memory Cache (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.auth

import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import javax.inject.Inject
import javax.inject.Singleton

data class CachedSection<T>(
    val items: List<T>,
    val continuation: String?,
    val loadedAtMs: Long,
) {
    fun isStale(ttlMs: Long = DEFAULT_TTL_MS, nowMs: Long = System.currentTimeMillis()): Boolean =
        (nowMs - loadedAtMs) >= ttlMs

    companion object {
        const val DEFAULT_TTL_MS: Long = 5 * 60 * 1000L // 5 minutes
    }
}

/**
 * Process-scoped cache for the Account screen's Playlists, Albums, and Artists tabs.
 *
 * Prevents repeated network reloads and eliminates skeleton flashes every time the user
 * navigates away and returns to the Account screen. Automatically invalidated on account
 * switch or sign-out.
 */
@Singleton
class AccountLibraryCache @Inject constructor() {

    private var ownerSessionKey: String = ""
    private var playlistsCache: CachedSection<PlaylistItem>? = null
    private var albumsCache: CachedSection<AlbumItem>? = null
    private var artistsCache: CachedSection<ArtistItem>? = null

    @Synchronized
    fun ensureSession(sessionKey: String) {
        if (ownerSessionKey != sessionKey) {
            ownerSessionKey = sessionKey
            playlistsCache = null
            albumsCache = null
            artistsCache = null
        }
    }

    @Synchronized
    fun getPlaylists(sessionKey: String): CachedSection<PlaylistItem>? {
        ensureSession(sessionKey)
        return playlistsCache
    }

    @Synchronized
    fun putPlaylists(sessionKey: String, items: List<PlaylistItem>, continuation: String?) {
        ensureSession(sessionKey)
        playlistsCache = CachedSection(items, continuation, System.currentTimeMillis())
    }

    @Synchronized
    fun getAlbums(sessionKey: String): CachedSection<AlbumItem>? {
        ensureSession(sessionKey)
        return albumsCache
    }

    @Synchronized
    fun putAlbums(sessionKey: String, items: List<AlbumItem>, continuation: String?) {
        ensureSession(sessionKey)
        albumsCache = CachedSection(items, continuation, System.currentTimeMillis())
    }

    @Synchronized
    fun getArtists(sessionKey: String): CachedSection<ArtistItem>? {
        ensureSession(sessionKey)
        return artistsCache
    }

    @Synchronized
    fun putArtists(sessionKey: String, items: List<ArtistItem>, continuation: String?) {
        ensureSession(sessionKey)
        artistsCache = CachedSection(items, continuation, System.currentTimeMillis())
    }

    @Synchronized
    fun clear() {
        ownerSessionKey = ""
        playlistsCache = null
        albumsCache = null
        artistsCache = null
    }
}
