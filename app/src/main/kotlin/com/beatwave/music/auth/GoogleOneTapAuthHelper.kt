/**
 * Matrix Wave — Official Android Credential Manager Google One-Tap Helper (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.auth

import android.app.Activity
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.NoCredentialException
import com.beatwave.music.BuildConfig
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import timber.log.Timber
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

data class GoogleIdProfile(
    val subjectId: String,
    val displayName: String,
    val email: String,
    val emailVerified: Boolean,
    val avatarUrl: String?,
    val expiresAtEpochSec: Long,
)

sealed interface GoogleOneTapOutcome {
    data class Success(val profile: GoogleIdProfile) : GoogleOneTapOutcome
    data object Cancelled : GoogleOneTapOutcome
    data object NotConfigured : GoogleOneTapOutcome
    data object NoAccountsAvailable : GoogleOneTapOutcome
    data class Error(val userMessage: String) : GoogleOneTapOutcome
}

/**
 * Pure, unit-testable OpenID Connect (OIDC) Google ID Token payload parser and sanity checker.
 *
 * Security note:
 * - On-device claim checks (`aud`, `exp`, `iss`, `sub`) catch malformed, expired, or wrong-audience
 *   tokens immediately.
 * - Whenever Matrix Wave is paired with a trusted cloud backend, the raw ID token MUST also be
 *   verified cryptographically against Google's JWKS keys on that backend server.
 */
object GoogleIdTokenParser {

    private val ALLOWED_ISSUERS = setOf(
        "https://accounts.google.com",
        "accounts.google.com",
    )

    fun parseAndValidateClaims(
        idToken: String,
        expectedAudience: String,
        nowEpochSec: Long = System.currentTimeMillis() / 1000L,
    ): Result<GoogleIdProfile> = runCatching {
        val parts = idToken.split('.')
        require(parts.size == 3) { "Invalid Google ID token structure." }

        val payloadBytes = Base64.getUrlDecoder().decode(padBase64Url(parts[1]))
        val claims = JSONObject(String(payloadBytes, Charsets.UTF_8))

        val iss = claims.optString("iss", "")
        require(iss in ALLOWED_ISSUERS) { "Unexpected token issuer." }

        val aud = claims.optString("aud", "")
        require(expectedAudience.isNotBlank() && aud == expectedAudience) {
            "Token audience mismatch."
        }

        val exp = claims.optLong("exp", 0L)
        require(exp > nowEpochSec) { "Google sign-in token has expired." }

        val sub = claims.optString("sub", "").trim()
        require(sub.isNotBlank()) { "Missing Google account subject identifier." }

        val email = claims.optString("email", "").trim()
        val emailVerified = claims.optBoolean("email_verified", false)
        val name = claims.optString("name", "").trim()
            .ifBlank { email.substringBefore('@').ifBlank { "Google User" } }
        val picture = claims.optString("picture", "").trim().ifBlank { null }

        GoogleIdProfile(
            subjectId = sub,
            displayName = name,
            email = email,
            emailVerified = emailVerified,
            avatarUrl = picture,
            expiresAtEpochSec = exp,
        )
    }

    private fun padBase64Url(segment: String): String {
        val rem = segment.length % 4
        return if (rem == 0) segment else segment + "=".repeat(4 - rem)
    }
}

/**
 * Integrates official AndroidX Credential Manager + Google Identity Services (`googleid`)
 * for one-tap Google Sign-In without deprecated `GoogleSignInClient`.
 *
 * Requires `GOOGLE_WEB_CLIENT_ID` configured via `local.properties`, `.env`, or CI environment.
 * Never embeds OAuth client secrets.
 */
object GoogleOneTapAuthHelper {

    private const val CREDENTIAL_TIMEOUT_MS = 30_000L

    fun isConfigured(): Boolean = BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()

    /**
     * Explicit "Continue with Google" button flow using [GetSignInWithGoogleOption].
     *
     * Runs as a single Credential Manager request (instead of a slow two-step
     * `filterByAuthorizedAccounts = true -> false` waterfall) and is unaffected by
     * One-Tap cooldowns, while still enforcing an upper safety timeout so the UI can
     * never spin indefinitely on slow networks or stalled Play Services.
     */
    suspend fun signInWithGoogle(
        activity: Activity,
    ): GoogleOneTapOutcome {
        val webClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()
        if (webClientId.isBlank()) {
            return GoogleOneTapOutcome.NotConfigured
        }

        val credentialManager = CredentialManager.create(activity)
        return runSignInWithGoogleRequest(
            activity = activity,
            credentialManager = credentialManager,
            webClientId = webClientId,
        )
    }

    suspend fun clearCredentialState(context: Context) {
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }.onFailure {
            Timber.d(it, "CredentialManager clearCredentialState skipped/unavailable")
        }
    }

    private suspend fun runSignInWithGoogleRequest(
        activity: Activity,
        credentialManager: CredentialManager,
        webClientId: String,
    ): GoogleOneTapOutcome {
        return try {
            val nonce = generateHashedNonce()
            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = webClientId)
                .setNonce(nonce)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()

            val response = withTimeoutOrNull(CREDENTIAL_TIMEOUT_MS) {
                credentialManager.getCredential(
                    context = activity,
                    request = request,
                )
            } ?: return GoogleOneTapOutcome.Error(
                "Google Sign-In timed out on this connection. Try again or tap Connect YouTube Music Library.",
            )

            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val parsed = GoogleIdTokenParser.parseAndValidateClaims(
                    idToken = googleCred.idToken,
                    expectedAudience = webClientId,
                )
                parsed.fold(
                    onSuccess = { GoogleOneTapOutcome.Success(it) },
                    onFailure = { err ->
                        GoogleOneTapOutcome.Error(err.message ?: "Could not verify Google sign-in token.")
                    },
                )
            } else {
                GoogleOneTapOutcome.Error("Unsupported credential response returned by device.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: GetCredentialCancellationException) {
            GoogleOneTapOutcome.Cancelled
        } catch (_: NoCredentialException) {
            GoogleOneTapOutcome.NoAccountsAvailable
        } catch (_: GetCredentialInterruptedException) {
            GoogleOneTapOutcome.Error("Google sign-in was interrupted. Please try again.")
        } catch (e: GetCredentialException) {
            Timber.w("GoogleOneTapAuthHelper: GetCredentialException (${e.type})")
            GoogleOneTapOutcome.Error(
                mapCredentialErrorMessage(e.message.orEmpty()),
            )
        } catch (e: Exception) {
            Timber.w(e, "GoogleOneTapAuthHelper: unexpected sign-in failure")
            GoogleOneTapOutcome.Error("Google sign-in could not complete. Check your connection and try again.")
        }
    }

    private fun mapCredentialErrorMessage(raw: String): String {
        val lower = raw.lowercase()
        return when {
            "network" in lower || "timeout" in lower -> "No internet connection. Please reconnect and try again."
            "developer" in lower || "sha" in lower || "client" in lower ->
                "Google OAuth configuration error. Verify your Web Client ID and app SHA-1."
            "play services" in lower || "provider" in lower ->
                "Google Play Services is unavailable on this device. Use Google Web Sign-In instead."
            else -> "Unable to sign in with Google right now. Please try again."
        }
    }

    private fun generateHashedNonce(): String {
        val bytes = ByteArray(24)
        SecureRandom().nextBytes(bytes)
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
