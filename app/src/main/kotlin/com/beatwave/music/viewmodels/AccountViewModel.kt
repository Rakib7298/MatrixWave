/**
 * Matrix Wave — Fast, Cache-First Account ViewModel (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.beatwave.music.auth.AccountLibraryCache
import com.beatwave.music.auth.AuthSessionManager
import com.beatwave.music.auth.AuthState
import com.beatwave.music.constants.HideYoutubeShortsKey
import com.beatwave.music.constants.SavedAccount
import com.beatwave.music.ui.utils.resize
import com.beatwave.music.utils.dataStore
import com.beatwave.music.utils.get
import com.beatwave.music.utils.reportException
import com.music.innertube.YouTube
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.filterYoutubeShorts
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

enum class AccountContentType {
    PLAYLISTS,
    ALBUMS,
    ARTISTS,
}

sealed interface AccountTabState<out T> {
    data object Idle : AccountTabState<Nothing>
    data object InitialLoading : AccountTabState<Nothing>
    data class Content<T>(
        val items: List<T>,
        val continuation: String? = null,
        val isRefreshing: Boolean = false,
        val isLoadingMore: Boolean = false,
        val isOfflineCached: Boolean = false,
        val inlineBanner: String? = null,
    ) : AccountTabState<T>
    data class Empty(val message: String) : AccountTabState<Nothing>
    data class AuthRequired(
        val isSessionExpired: Boolean,
        val message: String,
    ) : AccountTabState<Nothing>
    data class Error(val message: String) : AccountTabState<Nothing>
}

enum class AccountFailureKind {
    SESSION_EXPIRED,
    EMPTY_CONTENT,
    NETWORK_OFFLINE,
    GENERIC_ERROR,
}

/**
 * Pure, unit-testable error classifier for YouTube Music account requests.
 * Ensures failed requests ALWAYS transition deterministically to an explicit UI state
 * instead of leaving skeleton placeholders spinning forever.
 */
object AccountTabLoadClassifier {

    fun classify(throwable: Throwable): AccountFailureKind {
        val msg = generateSequence(throwable) { it.cause }
            .mapNotNull { it.message }
            .joinToString(" ")
            .lowercase()

        if ("401" in msg || "403" in msg || "unauthenticated" in msg || "unauthorized" in msg || "login required" in msg) {
            return AccountFailureKind.SESSION_EXPIRED
        }
        if ("no content found for browseid" in msg || "empty" in msg) {
            return AccountFailureKind.EMPTY_CONTENT
        }
        val isNetwork = generateSequence(throwable) { it.cause }.any {
            it is UnknownHostException || it is SocketTimeoutException || it is IOException
        } || "unable to resolve host" in msg || "timeout" in msg || "network" in msg || "failed to connect" in msg
        if (isNetwork) {
            return AccountFailureKind.NETWORK_OFFLINE
        }
        return AccountFailureKind.GENERIC_ERROR
    }

    fun userMessageFor(kind: AccountFailureKind): String = when (kind) {
        AccountFailureKind.SESSION_EXPIRED ->
            "Your Google session has expired. Sign in again to reload your account library."
        AccountFailureKind.EMPTY_CONTENT ->
            "No items found in this section yet."
        AccountFailureKind.NETWORK_OFFLINE ->
            "No internet connection. Showing cached data when available — tap Retry once you're back online."
        AccountFailureKind.GENERIC_ERROR ->
            "Could not load this section right now. Tap Retry to try again."
    }
}

@HiltViewModel
class AccountViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authSessionManager: AuthSessionManager,
    private val cache: AccountLibraryCache,
) : ViewModel() {

    val authState: StateFlow<AuthState> = authSessionManager.authState

    private val _selectedContentType = MutableStateFlow(AccountContentType.PLAYLISTS)
    val selectedContentType: StateFlow<AccountContentType> = _selectedContentType.asStateFlow()

    private val _playlistsState = MutableStateFlow<AccountTabState<PlaylistItem>>(AccountTabState.Idle)
    val playlistsState: StateFlow<AccountTabState<PlaylistItem>> = _playlistsState.asStateFlow()

    private val _albumsState = MutableStateFlow<AccountTabState<AlbumItem>>(AccountTabState.Idle)
    val albumsState: StateFlow<AccountTabState<AlbumItem>> = _albumsState.asStateFlow()

    private val _artistsState = MutableStateFlow<AccountTabState<ArtistItem>>(AccountTabState.Idle)
    val artistsState: StateFlow<AccountTabState<ArtistItem>> = _artistsState.asStateFlow()

    // Independent per-tab jobs prevent duplicate concurrent requests & avoid blocking sibling tabs
    private val activeJobs = ConcurrentHashMap<AccountContentType, Job>()
    private val loadMoreJobs = ConcurrentHashMap<AccountContentType, Job>()

    init {
        viewModelScope.launch {
            authState.collect { state ->
                handleAuthStateChange(state)
            }
        }

        // Reload playlists cleanly only if HideYoutubeShorts changes while playlists are already displayed
        viewModelScope.launch(Dispatchers.IO) {
            context.dataStore.data
                .map { it[HideYoutubeShortsKey] ?: false }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    withContext(Dispatchers.Main) {
                        if (_playlistsState.value is AccountTabState.Content) {
                            loadTab(AccountContentType.PLAYLISTS, forceRefresh = true)
                        }
                    }
                }
        }
    }

    private fun handleAuthStateChange(state: AuthState) {
        when (state) {
            AuthState.Initializing -> {
                // Brief startup wait — never spam network requests before session resolves
            }

            AuthState.LoggedOut,
            AuthState.Guest,
            -> {
                cancelAllJobs()
                val msg = if (state is AuthState.Guest) {
                    "You're in Guest mode. Local music, videos, and IPTV work offline — sign in with Google to view your YouTube Music cloud library."
                } else {
                    "Sign in with Google to access your cloud Playlists, Albums, and Artists. Local media remains available offline without signing in."
                }
                val required = AccountTabState.AuthRequired(isSessionExpired = false, message = msg)
                _playlistsState.value = required
                _albumsState.value = required
                _artistsState.value = required
            }

            is AuthState.SessionExpired -> {
                cancelAllJobs()
                val expired = AccountTabState.AuthRequired(isSessionExpired = true, message = state.reason)
                _playlistsState.value = expired
                _albumsState.value = expired
                _artistsState.value = expired
            }

            is AuthState.Error -> {
                cancelAllJobs()
                val err = AccountTabState.Error(state.message)
                _playlistsState.value = err
                _albumsState.value = err
                _artistsState.value = err
            }

            is AuthState.Authenticated -> {
                if (!state.profile.hasYouTubeMusicSession) {
                    cancelAllJobs()
                    val linkNeeded = AccountTabState.AuthRequired(
                        isSessionExpired = false,
                        message = "Signed in as ${state.profile.displayName}. Connect your YouTube Music library to view cloud Playlists, Albums, and Artists.",
                    )
                    _playlistsState.value = linkNeeded
                    _albumsState.value = linkNeeded
                    _artistsState.value = linkNeeded
                } else {
                    cache.ensureSession(state.profile.sessionKey)
                    hydrateCachedTabsImmediately(state.profile.sessionKey)
                    // Load ONLY the currently visible tab — independent, lazy, zero blocking!
                    ensureTabLoaded(_selectedContentType.value)
                }
            }
        }
    }

    private fun hydrateCachedTabsImmediately(sessionKey: String) {
        cache.getPlaylists(sessionKey)?.let { cached ->
            _playlistsState.value = if (cached.items.isEmpty()) {
                AccountTabState.Empty("No cloud playlists found on this account yet.")
            } else {
                AccountTabState.Content(items = cached.items, continuation = cached.continuation)
            }
        } ?: run { _playlistsState.value = AccountTabState.Idle }

        cache.getAlbums(sessionKey)?.let { cached ->
            _albumsState.value = if (cached.items.isEmpty()) {
                AccountTabState.Empty("No saved albums found on this account yet.")
            } else {
                AccountTabState.Content(items = cached.items, continuation = cached.continuation)
            }
        } ?: run { _albumsState.value = AccountTabState.Idle }

        cache.getArtists(sessionKey)?.let { cached ->
            _artistsState.value = if (cached.items.isEmpty()) {
                AccountTabState.Empty("No subscribed or saved artists found yet.")
            } else {
                AccountTabState.Content(items = cached.items, continuation = cached.continuation)
            }
        } ?: run { _artistsState.value = AccountTabState.Idle }
    }

    fun setSelectedContentType(contentType: AccountContentType) {
        _selectedContentType.value = contentType
        ensureTabLoaded(contentType)
    }

    fun refreshCurrentTab() {
        loadTab(_selectedContentType.value, forceRefresh = true)
    }

    fun retryTab(tab: AccountContentType) {
        loadTab(tab, forceRefresh = true)
    }

    fun switchAccount(account: SavedAccount) {
        viewModelScope.launch {
            authSessionManager.switchChannel(account)
        }
    }

    fun signOut(clearSyncedCloudData: Boolean) {
        viewModelScope.launch {
            authSessionManager.signOut(clearSyncedCloudData)
        }
    }

    private fun ensureTabLoaded(tab: AccountContentType) {
        val currentAuth = authState.value as? AuthState.Authenticated ?: return
        if (!currentAuth.profile.hasYouTubeMusicSession) return

        val key = currentAuth.profile.sessionKey
        val cachedStale = when (tab) {
            AccountContentType.PLAYLISTS -> cache.getPlaylists(key)?.isStale() ?: true
            AccountContentType.ALBUMS -> cache.getAlbums(key)?.isStale() ?: true
            AccountContentType.ARTISTS -> cache.getArtists(key)?.isStale() ?: true
        }
        val state = when (tab) {
            AccountContentType.PLAYLISTS -> _playlistsState.value
            AccountContentType.ALBUMS -> _albumsState.value
            AccountContentType.ARTISTS -> _artistsState.value
        }

        if (state is AccountTabState.Idle || state is AccountTabState.Error || cachedStale) {
            loadTab(tab, forceRefresh = false)
        }
    }

    private fun loadTab(tab: AccountContentType, forceRefresh: Boolean) {
        val currentAuth = authState.value as? AuthState.Authenticated ?: return
        if (!currentAuth.profile.hasYouTubeMusicSession) return

        // Deduplicate concurrent requests for the same tab
        if (activeJobs[tab]?.isActive == true && !forceRefresh) return
        activeJobs[tab]?.cancel()

        val sessionKey = currentAuth.profile.sessionKey

        activeJobs[tab] = viewModelScope.launch(Dispatchers.IO) {
            when (tab) {
                AccountContentType.PLAYLISTS -> loadPlaylistsPage(sessionKey)
                AccountContentType.ALBUMS -> loadAlbumsPage(sessionKey)
                AccountContentType.ARTISTS -> loadArtistsPage(sessionKey)
            }
        }
    }

    private suspend fun loadPlaylistsPage(sessionKey: String) {
        val existing = cache.getPlaylists(sessionKey)
        if (existing != null && existing.items.isNotEmpty()) {
            _playlistsState.value = AccountTabState.Content(
                items = existing.items,
                continuation = existing.continuation,
                isRefreshing = true,
            )
        } else {
            _playlistsState.value = AccountTabState.InitialLoading
        }

        val hideShorts = context.dataStore.get(HideYoutubeShortsKey, false)
        // Fast single first-page request instead of blocking on .completed()!
        YouTube.library("FEmusic_liked_playlists").onSuccess { page ->
            val items = page.items.filterIsInstance<PlaylistItem>()
                .filterNot { it.id == "SE" }
                .filterYoutubeShorts(hideShorts)
                .distinctBy { it.id }

            cache.putPlaylists(sessionKey, items, page.continuation)
            _playlistsState.value = if (items.isEmpty()) {
                AccountTabState.Empty("No cloud playlists found on this account yet.")
            } else {
                AccountTabState.Content(
                    items = items,
                    continuation = page.continuation,
                )
            }
        }.onFailure { err ->
            reportException(err)
            _playlistsState.value = mapFailureToState(
                throwable = err,
                cachedItems = existing?.items,
                cachedContinuation = existing?.continuation,
                emptyMessage = "No cloud playlists found on this account yet.",
            )
        }
    }

    private suspend fun loadAlbumsPage(sessionKey: String) {
        val existing = cache.getAlbums(sessionKey)
        if (existing != null && existing.items.isNotEmpty()) {
            _albumsState.value = AccountTabState.Content(
                items = existing.items,
                continuation = existing.continuation,
                isRefreshing = true,
            )
        } else {
            _albumsState.value = AccountTabState.InitialLoading
        }

        YouTube.library("FEmusic_liked_albums").onSuccess { page ->
            val items = page.items.filterIsInstance<AlbumItem>().distinctBy { it.id }
            cache.putAlbums(sessionKey, items, page.continuation)
            _albumsState.value = if (items.isEmpty()) {
                AccountTabState.Empty("No saved albums found on this account yet.")
            } else {
                AccountTabState.Content(
                    items = items,
                    continuation = page.continuation,
                )
            }
        }.onFailure { err ->
            reportException(err)
            _albumsState.value = mapFailureToState(
                throwable = err,
                cachedItems = existing?.items,
                cachedContinuation = existing?.continuation,
                emptyMessage = "No saved albums found on this account yet.",
            )
        }
    }

    private suspend fun loadArtistsPage(sessionKey: String) {
        val existing = cache.getArtists(sessionKey)
        if (existing != null && existing.items.isNotEmpty()) {
            _artistsState.value = AccountTabState.Content(
                items = existing.items,
                continuation = existing.continuation,
                isRefreshing = true,
            )
        } else {
            _artistsState.value = AccountTabState.InitialLoading
        }

        YouTube.library("FEmusic_library_corpus_artists").onSuccess { page ->
            val items = page.items.filterIsInstance<ArtistItem>()
                .distinctBy { it.id }
                .map { artist -> artist.copy(thumbnail = artist.thumbnail?.resize(600, 600)) }
            cache.putArtists(sessionKey, items, page.continuation)
            _artistsState.value = if (items.isEmpty()) {
                AccountTabState.Empty("No artists found on this account yet.")
            } else {
                AccountTabState.Content(
                    items = items,
                    continuation = page.continuation,
                )
            }
        }.onFailure { err ->
            reportException(err)
            _artistsState.value = mapFailureToState(
                throwable = err,
                cachedItems = existing?.items,
                cachedContinuation = existing?.continuation,
                emptyMessage = "No artists found on this account yet.",
            )
        }
    }

    /**
     * Incremental pagination for large libraries — fetches the next continuation page on demand
     * without blocking initial screen rendering.
     */
    fun loadMore(tab: AccountContentType) {
        val currentAuth = authState.value as? AuthState.Authenticated ?: return
        if (loadMoreJobs[tab]?.isActive == true) return
        val sessionKey = currentAuth.profile.sessionKey

        loadMoreJobs[tab] = viewModelScope.launch(Dispatchers.IO) {
            when (tab) {
                AccountContentType.PLAYLISTS -> {
                    val cur = _playlistsState.value as? AccountTabState.Content ?: return@launch
                    val token = cur.continuation ?: return@launch
                    _playlistsState.value = cur.copy(isLoadingMore = true, inlineBanner = null)
                    val hideShorts = context.dataStore.get(HideYoutubeShortsKey, false)
                    YouTube.libraryContinuation(token).onSuccess { next ->
                        val more = next.items.filterIsInstance<PlaylistItem>()
                            .filterNot { it.id == "SE" }
                            .filterYoutubeShorts(hideShorts)
                        val merged = (cur.items + more).distinctBy { it.id }
                        cache.putPlaylists(sessionKey, merged, next.continuation)
                        _playlistsState.value = cur.copy(
                            items = merged,
                            continuation = next.continuation,
                            isLoadingMore = false,
                        )
                    }.onFailure { err ->
                        _playlistsState.value = cur.copy(
                            isLoadingMore = false,
                            inlineBanner = AccountTabLoadClassifier.userMessageFor(AccountTabLoadClassifier.classify(err)),
                        )
                    }
                }

                AccountContentType.ALBUMS -> {
                    val cur = _albumsState.value as? AccountTabState.Content ?: return@launch
                    val token = cur.continuation ?: return@launch
                    _albumsState.value = cur.copy(isLoadingMore = true, inlineBanner = null)
                    YouTube.libraryContinuation(token).onSuccess { next ->
                        val more = next.items.filterIsInstance<AlbumItem>()
                        val merged = (cur.items + more).distinctBy { it.id }
                        cache.putAlbums(sessionKey, merged, next.continuation)
                        _albumsState.value = cur.copy(
                            items = merged,
                            continuation = next.continuation,
                            isLoadingMore = false,
                        )
                    }.onFailure { err ->
                        _albumsState.value = cur.copy(
                            isLoadingMore = false,
                            inlineBanner = AccountTabLoadClassifier.userMessageFor(AccountTabLoadClassifier.classify(err)),
                        )
                    }
                }

                AccountContentType.ARTISTS -> {
                    val cur = _artistsState.value as? AccountTabState.Content ?: return@launch
                    val token = cur.continuation ?: return@launch
                    _artistsState.value = cur.copy(isLoadingMore = true, inlineBanner = null)
                    YouTube.libraryContinuation(token).onSuccess { next ->
                        val more = next.items.filterIsInstance<ArtistItem>()
                            .map { it.copy(thumbnail = it.thumbnail?.resize(600, 600)) }
                        val merged = (cur.items + more).distinctBy { it.id }
                        cache.putArtists(sessionKey, merged, next.continuation)
                        _artistsState.value = cur.copy(
                            items = merged,
                            continuation = next.continuation,
                            isLoadingMore = false,
                        )
                    }.onFailure { err ->
                        _artistsState.value = cur.copy(
                            isLoadingMore = false,
                            inlineBanner = AccountTabLoadClassifier.userMessageFor(AccountTabLoadClassifier.classify(err)),
                        )
                    }
                }
            }
        }
    }

    private fun <T> mapFailureToState(
        throwable: Throwable,
        cachedItems: List<T>?,
        cachedContinuation: String?,
        emptyMessage: String,
    ): AccountTabState<T> {
        val kind = AccountTabLoadClassifier.classify(throwable)
        if (kind == AccountFailureKind.SESSION_EXPIRED) {
            authSessionManager.markSessionExpired(AccountTabLoadClassifier.userMessageFor(kind))
            return AccountTabState.AuthRequired(
                isSessionExpired = true,
                message = AccountTabLoadClassifier.userMessageFor(kind),
            )
        }
        if (kind == AccountFailureKind.EMPTY_CONTENT) {
            return AccountTabState.Empty(emptyMessage)
        }
        if (!cachedItems.isNullOrEmpty()) {
            return AccountTabState.Content(
                items = cachedItems,
                continuation = cachedContinuation,
                isRefreshing = false,
                isOfflineCached = kind == AccountFailureKind.NETWORK_OFFLINE,
                inlineBanner = AccountTabLoadClassifier.userMessageFor(kind),
            )
        }
        return AccountTabState.Error(AccountTabLoadClassifier.userMessageFor(kind))
    }

    private fun cancelAllJobs() {
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
        loadMoreJobs.values.forEach { it.cancel() }
        loadMoreJobs.clear()
    }

    override fun onCleared() {
        cancelAllJobs()
        super.onCleared()
    }
}
