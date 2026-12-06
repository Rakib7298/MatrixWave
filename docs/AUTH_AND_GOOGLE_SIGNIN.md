# Matrix Wave — Authentication, Google Sign-In & Account Loading Upgrade

## 1. Root Cause of Excessive Account Screen Skeleton Loading
Investigation of `AccountScreen.kt`, `AccountViewModel.kt`, `HomeScreen.kt`, and `innertube/YouTube.kt` revealed 5 compounding defects:

1. **Infinite loading state on failure / logged-out / empty accounts:** `AccountViewModel` initialized `playlists`, `albums`, and `artists` as `MutableStateFlow<List<...>?>(null)`. On failure (including logged-out 401s, offline mode, or YouTube's `IllegalStateException("No content found for browseId=...")`), `.onFailure { reportException(it) }` never updated the StateFlow, leaving `AccountScreen`'s `if (playlists == null)` branch rendering **8 skeleton shimmer blocks indefinitely**.
2. **Unconditional navigation to `"account"` while signed out:** Tapping the Home profile avatar always navigated to `AccountScreen` even when logged out or in Local-Only mode, immediately firing doomed YouTube API requests.
3. **Sequential blocking full-library fetches (`.completed()`):** `AccountViewModel.init` loaded Playlists, Albums, and Artists sequentially inside one coroutine and called `.completed()` (fetching every pagination continuation before emitting a single item).
4. **Zero caching across navigations:** Leaving and returning to `AccountScreen` restarted all 3 flows from `null` and flashed 8 skeletons every time.
5. **Bottom overlap behind mini-player & nav bar:** Grid content padding lacked sufficient bottom clearance above the floating mini-player and bottom navigation bar.

## 2. Architecture Implemented
- **`SecureCredentialVault` (`com.beatwave.music.auth`):** Hardware-backed Android Keystore (`AES/GCM/NoPadding`, 256-bit) encryption for sensitive session credentials with transparent migration of legacy DataStore entries and zero credential logging (`App.forgetAccount` raw cookie log removed).
- **`AuthSessionManager` (`@Singleton`):** Centralized single source of truth exposing `StateFlow<AuthState>` (`Initializing`, `LoggedOut`, `Guest`, `Authenticated`, `SessionExpired`, `Error`), live in-process sign-in & channel switching (eliminating `Runtime.getRuntime().exit(0)` process kills so music/video playback never stops), and safe sign-out preserving all local music, videos, and IPTV playlists.
- **`GoogleOneTapAuthHelper` + `GoogleIdTokenParser`:** Official AndroidX Credential Manager (`androidx.credentials`) + Google Identity (`com.google.android.libraries.identity.googleid`) One-Tap Sign-In (GMS flavor includes `credentials-play-services-auth`; FOSS flavor stays Play-Services-free), with automatic fallback to streamlined Google / YouTube Music Sign-In when no Google Cloud Web Client ID is configured.
- **`AccountLibraryCache` + Redesigned `AccountViewModel` & `AccountScreen`:**
  - Independent per-tab `AccountTabState` (`Idle`, `InitialLoading`, `Content`, `Empty`, `AuthRequired`, `Error`).
  - Cache-first 0 ms rendering on revisit + subtle top refresh bar.
  - Fast single-page initial fetch (`YouTube.library`) + incremental `Load More` pagination (`YouTube.libraryContinuation`).
  - Profile header card, quick Switch Account & safe Sign Out dialogs, and proper bottom inset clearance.

## 3. Enabling Native Android Credential Manager One-Tap Google Sign-In
Matrix Wave is a client-only open-source media player with no proprietary backend. Out of the box, **Continue with Google** uses the streamlined Google / YouTube Music sign-in flow so cloud playlists, albums, and artists work immediately with zero external setup.

To additionally enable native Android One-Tap Google account selection via Credential Manager:
1. Open [Google Cloud Console](https://console.cloud.google.com/) → **APIs & Services → Credentials**.
2. Create an **Android OAuth 2.0 Client ID** matching package `com.matrixwave.music` and your signing keystore's SHA-1 fingerprint.
3. Create a **Web application OAuth 2.0 Client ID** in the same project and copy its Client ID (never embed any Client Secret).
4. Set `GOOGLE_WEB_CLIENT_ID=<your-web-client-id>.apps.googleusercontent.com` in `local.properties` or your GitHub Actions repository secret/env before building the `gms` release APK.
5. For reproducible CI signing (required so the APK's SHA-1 stays constant across builds for both Google One-Tap and in-place updates), add these GitHub Actions repository secrets:
   - `KEYSTORE_BASE64`: single-line base64 of your `release.keystore`
   - `STORE_PASSWORD`: keystore password
   - `KEY_ALIAS`: key alias inside the keystore
   - `KEY_PASSWORD`: key password
6. If you later connect a custom cloud backend, verify the received Google OIDC ID Token server-side against Google's JWKS keys before issuing backend sessions.
