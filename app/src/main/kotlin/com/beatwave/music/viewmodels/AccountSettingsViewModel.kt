/**
 * Matrix Wave — Account Settings ViewModel (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.beatwave.music.auth.AuthProviderType
import com.beatwave.music.auth.AuthSessionManager
import com.beatwave.music.auth.AuthState
import com.beatwave.music.auth.AuthUserProfile
import com.beatwave.music.auth.GoogleIdProfile
import com.beatwave.music.constants.SavedAccount
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class AccountSettingsViewModel @Inject constructor(
    val authSessionManager: AuthSessionManager,
) : ViewModel() {

    val authState: StateFlow<AuthState> = authSessionManager.authState

    fun logoutAndClearSyncedContent(context: Context, onCookieChange: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            authSessionManager.signOut(clearSyncedCloudData = true)
            withContext(Dispatchers.Main) {
                onCookieChange("")
            }
        }
    }

    fun logoutKeepData(context: Context, onCookieChange: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            authSessionManager.signOut(clearSyncedCloudData = false)
            withContext(Dispatchers.Main) {
                onCookieChange("")
            }
        }
    }

    /**
     * Saves advanced cookie/token credentials securely through [AuthSessionManager]
     * without killing the running app process or interrupting music/video playback.
     */
    fun saveTokenAndRestart(
        context: Context,
        cookie: String,
        visitorData: String,
        dataSyncId: String,
        accountName: String,
        accountEmail: String,
        accountChannelHandle: String,
        onFinished: (Boolean, String?) -> Unit = { _, _ -> },
    ) {
        viewModelScope.launch {
            val res = authSessionManager.completeYouTubeGoogleSignIn(
                cookie = cookie,
                visitorData = visitorData,
                chosenDataSyncId = dataSyncId,
                allChannels = emptyList(),
                provider = AuthProviderType.ADVANCED_TOKEN,
                fallbackName = accountName,
                fallbackEmail = accountEmail,
                fallbackHandle = accountChannelHandle,
            )
            withContext(Dispatchers.Main) {
                res.fold(
                    onSuccess = { onFinished(true, null) },
                    onFailure = { err -> onFinished(false, err.message) },
                )
            }
        }
    }

    /**
     * Finishes Google / YouTube Music sign-in live in-process (no Runtime.exit process kill!),
     * preserving active music/video playback and invoking [onCompleted] on the main thread.
     */
    fun applyChannelAndRestart(
        context: Context,
        cookie: String,
        visitorData: String,
        chosenDataSyncId: String,
        allChannels: List<SavedAccount>,
        onCompleted: (Boolean, String?) -> Unit = { _, _ -> },
    ) {
        viewModelScope.launch {
            val res = authSessionManager.completeYouTubeGoogleSignIn(
                cookie = cookie,
                visitorData = visitorData,
                chosenDataSyncId = chosenDataSyncId,
                allChannels = allChannels,
                provider = AuthProviderType.GOOGLE_YOUTUBE_MUSIC,
            )
            withContext(Dispatchers.Main) {
                res.fold(
                    onSuccess = { onCompleted(true, null) },
                    onFailure = { err -> onCompleted(false, err.message) },
                )
            }
        }
    }

    /**
     * Persists the One-Tap Google identity and returns the resulting profile so the UI can
     * decide whether to continue straight into the "Connect YouTube Music" step.
     */
    fun completeGoogleOneTap(
        profile: GoogleIdProfile,
        onCompleted: (AuthUserProfile) -> Unit = {},
    ) {
        viewModelScope.launch {
            val result = authSessionManager.completeGoogleOneTapSignIn(profile)
            withContext(Dispatchers.Main) { onCompleted(result) }
        }
    }

    fun enterGuestMode(onCompleted: () -> Unit = {}) {
        viewModelScope.launch {
            authSessionManager.enterGuestMode()
            withContext(Dispatchers.Main) { onCompleted() }
        }
    }

    fun refreshSavedAccounts(context: Context) {
        authSessionManager.refreshProfileInBackground()
    }

    fun switchToSavedAccount(context: Context, account: SavedAccount) {
        viewModelScope.launch {
            authSessionManager.switchChannel(account)
        }
    }
}
