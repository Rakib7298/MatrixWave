/**
 * Matrix Wave — Centralized Authentication & Session Manager (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.auth

import android.content.Context
import android.webkit.CookieManager
import androidx.compose.runtime.Immutable
import androidx.datastore.preferences.core.edit
import com.beatwave.music.constants.AccountAvatarUrlKey
import com.beatwave.music.constants.AccountChannelHandleKey
import com.beatwave.music.constants.AccountEmailKey
import com.beatwave.music.constants.AccountNameKey
import com.beatwave.music.constants.AuthGuestModeKey
import com.beatwave.music.constants.AuthProviderKey
import com.beatwave.music.constants.DataSyncIdKey
import com.beatwave.music.constants.EncryptedAuthSessionKey
import com.beatwave.music.constants.InnerTubeCookieKey
import com.beatwave.music.constants.SavedAccount
import com.beatwave.music.constants.SavedAccountsKey
import com.beatwave.music.constants.VisitorDataKey
import com.beatwave.music.constants.toJson
import com.beatwave.music.constants.toSavedAccounts
import com.beatwave.music.di.ApplicationScope
import com.beatwave.music.utils.SyncUtils
import com.beatwave.music.utils.dataStore
import com.music.innertube.YouTube
import com.music.innertube.utils.parseCookieString
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

enum class AuthProviderType(val displayName: String) {
    GOOGLE_YOUTUBE_MUSIC("Google • YouTube Music"),
    GOOGLE_ONE_TAP("Google Account"),
    ADVANCED_TOKEN("YouTube Music Token"),
}

@Immutable
data class AuthUserProfile(
    val displayName: String,
    val email: String?,
    val channelHandle: String?,
    val avatarUrl: String?,
    val provider: AuthProviderType,
    val hasYouTubeMusicSession: Boolean,
    val activeDataSyncId: String = "",
    val savedChannels: List<SavedAccount> = emptyList(),
) {
    val sessionKey: String
        get() = listOf(provider.name, activeDataSyncId, email.orEmpty(), displayName).joinToString("|")
}

sealed interface AuthState {
    data object Initializing : AuthState
    data object LoggedOut : AuthState
    data object Guest : AuthState
    data class Authenticated(val profile: AuthUserProfile) : AuthState
    data class SessionExpired(val lastKnownName: String?, val reason: String) : AuthState
    data class Error(val message: String, val recoverable: Boolean = true) : AuthState
}

/**
 * Single reliable source of truth for Matrix Wave authentication state.
 *
 * Guarantees:
 * - Restores and encrypts credentials with Android Keystore AES-256-GCM via [SecureCredentialVault].
 * - Never kills the app process (`Runtime.exit`) during sign-in or channel switch so audio/video playback stays alive.
 * - Never deletes locally stored music, videos, IPTV playlists, or local playlists on sign-out.
 * - Never logs raw cookies, tokens, or private account credentials.
 */
@Singleton
class AuthSessionManager @Inject constructor(
    @ApplicationContext private val appContext: Context,
    @ApplicationScope private val appScope: CoroutineScope,
    private val vault: SecureCredentialVault,
    private val accountLibraryCache: AccountLibraryCache,
    private val syncUtils: SyncUtils,
) {
    private val _authState = MutableStateFlow<AuthState>(AuthState.Initializing)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    init {
        appScope.launch(Dispatchers.IO) {
            restoreSession()
        }
    }

    /**
     * Restores the persisted session securely at startup (transparently migrating any
     * legacy plaintext DataStore credentials into Android Keystore AES-GCM encryption).
     */
    suspend fun restoreSession() {
        runCatching {
            val prefs = appContext.dataStore.data.first()
            val encryptedRaw = prefs[EncryptedAuthSessionKey]
            val decrypted = vault.decryptCredentials(encryptedRaw)

            val legacyCookie = prefs[InnerTubeCookieKey].orEmpty()
            val legacyVisitor = prefs[VisitorDataKey].orEmpty()
            val legacySyncId = prefs[DataSyncIdKey].orEmpty()

            val effectiveCookie = decrypted?.cookie?.ifBlank { legacyCookie } ?: legacyCookie
            val effectiveVisitor = decrypted?.visitorData?.ifBlank { legacyVisitor } ?: legacyVisitor
            val effectiveSyncId = decrypted?.dataSyncId?.ifBlank { legacySyncId } ?: legacySyncId
            val effectiveGoogleSub = decrypted?.googleSubjectId.orEmpty()

            val hasValidYtmCookie = hasValidSapisid(effectiveCookie)
            val savedAccounts = prefs[SavedAccountsKey].orEmpty().toSavedAccounts()
            val savedName = prefs[AccountNameKey].orEmpty()
            val savedEmail = prefs[AccountEmailKey].orEmpty().ifBlank { null }
            val savedHandle = prefs[AccountChannelHandleKey].orEmpty().ifBlank { null }
            val savedAvatar = prefs[AccountAvatarUrlKey].orEmpty().ifBlank { null }
            val providerName = prefs[AuthProviderKey].orEmpty()
            val isGuest = prefs[AuthGuestModeKey] ?: false

            // Migrate legacy plaintext credentials into encrypted vault transparently
            if (decrypted == null && hasValidYtmCookie) {
                val enc = vault.encryptCredentials(
                    StoredAuthCredentials(
                        cookie = effectiveCookie,
                        visitorData = effectiveVisitor,
                        dataSyncId = effectiveSyncId,
                    ),
                )
                if (enc != null) {
                    appContext.dataStore.edit { s -> s[EncryptedAuthSessionKey] = enc }
                }
            }

            when {
                hasValidYtmCookie -> {
                    YouTube.cookie = effectiveCookie
                    YouTube.visitorData = effectiveVisitor.ifBlank { null }
                    YouTube.dataSyncId = effectiveSyncId.ifBlank { null }

                    val provider = runCatching { AuthProviderType.valueOf(providerName) }
                        .getOrDefault(AuthProviderType.GOOGLE_YOUTUBE_MUSIC)
                    val activeSaved = savedAccounts.firstOrNull { it.dataSyncId == effectiveSyncId }
                    val profile = AuthUserProfile(
                        displayName = savedName.ifBlank { activeSaved?.name ?: "Google Account" },
                        email = savedEmail,
                        channelHandle = savedHandle ?: activeSaved?.channelHandle,
                        avatarUrl = savedAvatar ?: activeSaved?.thumbnailUrl,
                        provider = provider,
                        hasYouTubeMusicSession = true,
                        activeDataSyncId = effectiveSyncId,
                        savedChannels = savedAccounts,
                    )
                    _authState.value = AuthState.Authenticated(profile)
                    // Quietly refresh profile details & channels in the background without blocking startup
                    refreshProfileInBackground()
                }

                effectiveGoogleSub.isNotBlank() -> {
                    val profile = AuthUserProfile(
                        displayName = savedName.ifBlank { "Google Account" },
                        email = savedEmail,
                        channelHandle = savedHandle,
                        avatarUrl = savedAvatar,
                        provider = AuthProviderType.GOOGLE_ONE_TAP,
                        hasYouTubeMusicSession = false,
                    )
                    _authState.value = AuthState.Authenticated(profile)
                }

                isGuest -> {
                    _authState.value = AuthState.Guest
                }

                else -> {
                    _authState.value = AuthState.LoggedOut
                }
            }
        }.onFailure { err ->
            Timber.w(err, "AuthSessionManager: failed to restore session")
            _authState.value = AuthState.LoggedOut
        }
    }

    /**
     * Completes Google / YouTube Music sign-in live in-process (no Runtime.exit process kill!),
     * preserving active music/video playback while immediately updating the app session.
     */
    suspend fun completeYouTubeGoogleSignIn(
        cookie: String,
        visitorData: String,
        chosenDataSyncId: String,
        allChannels: List<SavedAccount>,
        provider: AuthProviderType = AuthProviderType.GOOGLE_YOUTUBE_MUSIC,
        fallbackName: String = "",
        fallbackEmail: String = "",
        fallbackHandle: String = "",
    ): Result<AuthUserProfile> = withContext(Dispatchers.IO) {
        runCatching {
            require(hasValidSapisid(cookie)) {
                "Sign-in cookie is missing required Google authentication credentials."
            }

            YouTube.cookie = cookie
            YouTube.visitorData = visitorData.ifBlank { null }
            YouTube.dataSyncId = chosenDataSyncId.ifBlank { null }

            // Read any Google identity linked earlier via One-Tap BEFORE overwriting stored values,
            // so "One-Tap -> Connect YouTube Music" keeps a single, merged account.
            val linkedGoogle = readLinkedGoogleIdentity()
            val matchedChannel = allChannels.firstOrNull { it.dataSyncId == chosenDataSyncId }
                ?: allChannels.firstOrNull()

            // Avoid blocking sign-in on an extra YouTube.accountInfo() network round-trip whenever
            // channel metadata or One-Tap profile is already available; refreshProfileInBackground()
            // fills in any remaining details asynchronously right after navigation.
            val hasImmediateIdentity = matchedChannel != null ||
                linkedGoogle.displayName.isNotBlank() ||
                fallbackName.isNotBlank()
            val info = if (hasImmediateIdentity) {
                null
            } else {
                withTimeoutOrNull(4_000L) { YouTube.accountInfo().getOrNull() }
            }

            val ytmEmail = info?.email?.takeIf { it.isNotBlank() }
                ?: fallbackEmail.ifBlank { null }
            // Keep the One-Tap identity only when the YouTube Music account is the same Google
            // account (or when either email is unknown). A different account replaces it.
            val keepLinkedGoogle = linkedGoogle.subjectId.isNotBlank() &&
                (ytmEmail.isNullOrBlank() || linkedGoogle.email.isBlank() ||
                    ytmEmail.equals(linkedGoogle.email, ignoreCase = true))

            val displayName = info?.name?.takeIf { it.isNotBlank() }
                ?: matchedChannel?.name?.takeIf { it.isNotBlank() }
                ?: fallbackName.ifBlank { null }
                ?: linkedGoogle.displayName.takeIf { keepLinkedGoogle && it.isNotBlank() }
                ?: "Google Account"
            val email = ytmEmail
                ?: linkedGoogle.email.takeIf { keepLinkedGoogle && it.isNotBlank() }
            val handle = info?.channelHandle?.takeIf { it.isNotBlank() }
                ?: matchedChannel?.channelHandle
                ?: fallbackHandle.ifBlank { null }
            val avatar = info?.thumbnailUrl?.takeIf { it.isNotBlank() }
                ?: matchedChannel?.thumbnailUrl
                ?: linkedGoogle.avatarUrl.takeIf { keepLinkedGoogle && it.isNotBlank() }

            val encrypted = vault.encryptCredentials(
                StoredAuthCredentials(
                    cookie = cookie,
                    visitorData = visitorData,
                    dataSyncId = chosenDataSyncId,
                    googleSubjectId = if (keepLinkedGoogle) linkedGoogle.subjectId else "",
                ),
            )

            appContext.dataStore.edit { settings ->
                if (encrypted != null) settings[EncryptedAuthSessionKey] = encrypted
                // Keep InnerTubeCookieKey synced for existing music sync listeners across the app
                settings[InnerTubeCookieKey] = cookie
                settings[VisitorDataKey] = visitorData
                settings[DataSyncIdKey] = chosenDataSyncId
                settings[AccountNameKey] = displayName
                settings[AccountEmailKey] = email.orEmpty()
                settings[AccountChannelHandleKey] = handle.orEmpty()
                settings[AccountAvatarUrlKey] = avatar.orEmpty()
                settings[AuthProviderKey] = provider.name
                settings[AuthGuestModeKey] = false
                if (allChannels.isNotEmpty()) {
                    settings[SavedAccountsKey] = allChannels.toJson()
                }
            }

            accountLibraryCache.clear()
            val profile = AuthUserProfile(
                displayName = displayName,
                email = email,
                channelHandle = handle,
                avatarUrl = avatar,
                provider = provider,
                hasYouTubeMusicSession = true,
                activeDataSyncId = chosenDataSyncId,
                savedChannels = allChannels,
            )
            _authState.value = AuthState.Authenticated(profile)
            // Asynchronously enrich email/avatar/channels without delaying login completion
            refreshProfileInBackground()
            profile
        }
    }

    /**
     * Completes official Android Credential Manager One-Tap Google Sign-In.
     *
     * One-Tap only proves the Google identity (name, email, avatar). It does NOT provide a
     * YouTube Music session cookie, so the returned profile's [AuthUserProfile.hasYouTubeMusicSession]
     * tells the caller whether the "Connect YouTube Music" step is still required.
     */
    suspend fun completeGoogleOneTapSignIn(
        googleProfile: GoogleIdProfile,
    ): AuthUserProfile = withContext(Dispatchers.IO) {
        val currentCookie = YouTube.cookie.orEmpty()
        val hasYtm = hasValidSapisid(currentCookie)
        val encrypted = vault.encryptCredentials(
            StoredAuthCredentials(
                cookie = currentCookie,
                visitorData = YouTube.visitorData.orEmpty(),
                dataSyncId = YouTube.dataSyncId.orEmpty(),
                googleSubjectId = googleProfile.subjectId,
            ),
        )
        appContext.dataStore.edit { settings ->
            if (encrypted != null) settings[EncryptedAuthSessionKey] = encrypted
            settings[AccountNameKey] = googleProfile.displayName
            settings[AccountEmailKey] = googleProfile.email
            settings[AccountAvatarUrlKey] = googleProfile.avatarUrl.orEmpty()
            settings[AuthProviderKey] = AuthProviderType.GOOGLE_ONE_TAP.name
            settings[AuthGuestModeKey] = false
        }

        val profile = AuthUserProfile(
            displayName = googleProfile.displayName,
            email = googleProfile.email.ifBlank { null },
            channelHandle = null,
            avatarUrl = googleProfile.avatarUrl,
            provider = AuthProviderType.GOOGLE_ONE_TAP,
            hasYouTubeMusicSession = hasYtm,
            activeDataSyncId = YouTube.dataSyncId.orEmpty(),
        )
        _authState.value = AuthState.Authenticated(profile)
        profile
    }

    private data class LinkedGoogleIdentity(
        val subjectId: String,
        val email: String,
        val displayName: String,
        val avatarUrl: String,
    )

    /** Reads the One-Tap Google identity currently persisted (empty values when none). */
    private suspend fun readLinkedGoogleIdentity(): LinkedGoogleIdentity {
        val prefs = runCatching { appContext.dataStore.data.first() }.getOrNull()
            ?: return LinkedGoogleIdentity("", "", "", "")
        val subjectId = vault.decryptCredentials(prefs[EncryptedAuthSessionKey])
            ?.googleSubjectId.orEmpty()
        if (subjectId.isBlank()) return LinkedGoogleIdentity("", "", "", "")
        return LinkedGoogleIdentity(
            subjectId = subjectId,
            email = prefs[AccountEmailKey].orEmpty(),
            displayName = prefs[AccountNameKey].orEmpty(),
            avatarUrl = prefs[AccountAvatarUrlKey].orEmpty(),
        )
    }

    suspend fun enterGuestMode() = withContext(Dispatchers.IO) {
        appContext.dataStore.edit { settings ->
            settings[AuthGuestModeKey] = true
        }
        _authState.value = AuthState.Guest
    }

    suspend fun switchChannel(account: SavedAccount) = withContext(Dispatchers.IO) {
        YouTube.dataSyncId = account.dataSyncId
        val freshCookie = withContext(Dispatchers.Main) {
            runCatching { CookieManager.getInstance().getCookie("https://music.youtube.com") }.getOrNull()
        }?.takeIf { hasValidSapisid(it) } ?: YouTube.cookie.orEmpty()

        if (freshCookie.isNotBlank()) {
            YouTube.cookie = freshCookie
        }

        val encrypted = vault.encryptCredentials(
            StoredAuthCredentials(
                cookie = freshCookie,
                visitorData = YouTube.visitorData.orEmpty(),
                dataSyncId = account.dataSyncId,
                // Channel switching stays within the same Google account: keep its One-Tap link.
                googleSubjectId = readLinkedGoogleIdentity().subjectId,
            ),
        )
        appContext.dataStore.edit { settings ->
            if (encrypted != null) settings[EncryptedAuthSessionKey] = encrypted
            if (freshCookie.isNotBlank()) settings[InnerTubeCookieKey] = freshCookie
            settings[DataSyncIdKey] = account.dataSyncId
            settings[AccountNameKey] = account.name
            settings[AccountChannelHandleKey] = account.channelHandle.orEmpty()
            if (!account.thumbnailUrl.isNullOrBlank()) {
                settings[AccountAvatarUrlKey] = account.thumbnailUrl
            }
        }

        accountLibraryCache.clear()
        val current = (_authState.value as? AuthState.Authenticated)?.profile
        if (current != null) {
            _authState.value = AuthState.Authenticated(
                current.copy(
                    displayName = account.name,
                    channelHandle = account.channelHandle,
                    avatarUrl = account.thumbnailUrl ?: current.avatarUrl,
                    activeDataSyncId = account.dataSyncId,
                ),
            )
        }
        refreshProfileInBackground()
    }

    fun markSessionExpired(reason: String = "Your Google session expired. Sign in again to refresh your cloud library.") {
        val lastName = (_authState.value as? AuthState.Authenticated)?.profile?.displayName
        _authState.value = AuthState.SessionExpired(lastKnownName = lastName, reason = reason)
    }

    /**
     * Signs out cleanly, clearing encrypted credentials, WebView cookies, and Credential Manager state.
     * NEVER deletes locally stored music, videos, IPTV playlists, or user-created local playlists.
     */
    suspend fun signOut(clearSyncedCloudData: Boolean) = withContext(Dispatchers.IO) {
        if (clearSyncedCloudData) {
            runCatching { syncUtils.clearAllSyncedContent() }
        }
        appContext.dataStore.edit { settings ->
            settings.remove(EncryptedAuthSessionKey)
            settings.remove(InnerTubeCookieKey)
            settings.remove(VisitorDataKey)
            settings.remove(DataSyncIdKey)
            settings.remove(AccountNameKey)
            settings.remove(AccountEmailKey)
            settings.remove(AccountChannelHandleKey)
            settings.remove(AccountAvatarUrlKey)
            settings.remove(AuthProviderKey)
            settings.remove(SavedAccountsKey)
            settings[AuthGuestModeKey] = false
        }
        YouTube.cookie = null
        YouTube.visitorData = null
        YouTube.dataSyncId = null
        accountLibraryCache.clear()

        withContext(Dispatchers.Main) {
            runCatching {
                CookieManager.getInstance().apply {
                    removeAllCookies(null)
                    flush()
                }
            }
        }
        GoogleOneTapAuthHelper.clearCredentialState(appContext)
        _authState.value = AuthState.LoggedOut
    }

    fun refreshProfileInBackground() {
        appScope.launch(Dispatchers.IO) {
            runCatching {
                if (!hasValidSapisid(YouTube.cookie)) return@runCatching
                val info = YouTube.accountInfo().getOrNull()
                val channels = YouTube.getAccountChannels().getOrNull()
                    ?.mapNotNull { c -> c.dataSyncId?.let { SavedAccount(it, c.name, c.channelHandle, c.thumbnailUrl) } }
                    ?.takeIf { it.isNotEmpty() }

                if (info != null || channels != null) {
                    appContext.dataStore.edit { settings ->
                        info?.name?.takeIf { it.isNotBlank() }?.let { settings[AccountNameKey] = it }
                        info?.email?.takeIf { it.isNotBlank() }?.let { settings[AccountEmailKey] = it }
                        info?.channelHandle?.takeIf { it.isNotBlank() }?.let { settings[AccountChannelHandleKey] = it }
                        info?.thumbnailUrl?.takeIf { it.isNotBlank() }?.let { settings[AccountAvatarUrlKey] = it }
                        channels?.let { settings[SavedAccountsKey] = it.toJson() }
                    }
                    val current = (_authState.value as? AuthState.Authenticated)?.profile
                    if (current != null) {
                        _authState.value = AuthState.Authenticated(
                            current.copy(
                                displayName = info?.name?.takeIf { it.isNotBlank() } ?: current.displayName,
                                email = info?.email?.takeIf { it.isNotBlank() } ?: current.email,
                                channelHandle = info?.channelHandle?.takeIf { it.isNotBlank() } ?: current.channelHandle,
                                avatarUrl = info?.thumbnailUrl?.takeIf { it.isNotBlank() } ?: current.avatarUrl,
                                savedChannels = channels ?: current.savedChannels,
                            ),
                        )
                    }
                }
            }.onFailure { err ->
                Timber.w(err, "AuthSessionManager: background profile refresh failed")
            }
        }
    }

    companion object {
        fun hasValidSapisid(cookie: String?): Boolean {
            if (cookie.isNullOrBlank()) return false
            val parsed = parseCookieString(cookie)
            return "SAPISID" in parsed || "__Secure-3PAPISID" in parsed
        }
    }
}
