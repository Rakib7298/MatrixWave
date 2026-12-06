# Matrix Wave Changelog (`CHANGELOG_MATRIX.md`)

All notable Matrix Player customizations layered onto upstream **BeatWave** (`vortexapps67/BeatWave`, baseline commit `fb72e637`).

---

## [Matrix Wave 1.1.0] — 2026-12-07

### Redesigned & Upgraded
- **Modern Embedded Queue UI (`Queue.kt`, `Player_v2.kt`):**
  - Eliminated the duplicate current-song card, unnecessary `systemBars.Top` empty gap, and oversized control blocks when opening Queue inside Player V2.
  - Added a sleek single-row translucent Liquid Glass Queue Control Strip (`Shuffle`, `Repeat`, `Radio`, `Lock/Unlock`) + compact `Continue Playing • N songs • duration` header, giving the scrollable playlist track list full, smooth visibility.
- **Apple Music–Class Now Playing Metadata on Cover View (`Player_v2.kt`):**
  - Replaced rigid `fillMaxWidth().aspectRatio(1f)` artwork sizing with responsive `BoxWithConstraints` sizing so the Song Title (marquee), Explicit badge, Artist(s), Album, Year/Media Type, Favorite, and More actions are ALWAYS 100% visible below the cover artwork on every phone height.
- **Apple-Grade Liquid Glass Wave Panel (`MatrixAudioToolsSheet.kt`, `MatrixVisualizer.kt`, `Player_v2.kt`, `Player.kt`):**
  - Removed the dark black box & hard border around the audio visualizer and rebuilt it as a dynamic background-color-adaptive Liquid Glass capsule with curved top specular reflection, smooth quadratic Bezier `Crystal Wave` + harmonic mirror reflection, and real-time audio-reactive wave light bouncing off the glass surface and rim.
- **Dynamic Blurred Color-Shifting Video Menu Background (`VideoIptvGlassComponents.kt`, `VideoHomeScreen.kt`):**
  - Added `rememberMediaShiftingBackdrop` & `MediaShiftingBlurredBackground` using `PlayerColorExtractor` + `Palette` on the last played video frame / IPTV logo / active music artwork, driving gently drifting blurred color orbs across the entire Video Menu and refracting through both Liquid Glass Top & Bottom Panels.
- **40%-Smaller Landscape Floating Side Menu & Advanced Video Player Controls (`FloatingSideBar.kt`, `MainActivity.kt`, `MatrixVideoPlayerScreen.kt`):**
  - Reduced `AppFloatingSideBar` dimensions by 40% (`260dp → 156dp` expanded, `72dp → 44dp` collapsed, `48dp → 34dp` compact rows, `17dp` icons, centered collapsed footer) with crisp aligned insider buttons, direct **IPTV** quick link, safe Search/video-exit handling, auto-collapse on landscape `video_player`, and hidden conflicting audio mini-player over video.
  - Upgraded `MatrixVideoPlayerScreen` landscape HUD clearance and `More` menu with working **Loop Video**, **Mute/Unmute**, **Countdown Sleep Timer (15/30/60m)**, and **0.5x–2.0x** speed indicator.

---

## [Matrix Wave 1.0.9] — 2026-12-06

### Upgraded — 100% Home-Matched Real Liquid Glass Panels & Home Cleanup
- **Home-Style Real Liquid Glass Bottom Menu (`VideoIptvGlassComponents.kt`, `VideoHomeScreen.kt`, `IptvMenuScreen.kt`):**
  - Rebuilt `GlassSectionBottomNav` on top of the exact same `FloatingTabBar` + `Modifier.liquidGlass` + `ContinuousRoundedRectangle(percent = 50)` engine used by Home's `AppFloatingNavBar` — featuring live GPU backdrop refraction, background color reflection, draggable spring selection puck, specular rim highlight, and detached circular Search pill.
- **Home-Style Real Liquid Glass Top Floating Panel (`VideoIptvGlassComponents.kt`, `VideoHomeScreen.kt`, `IptvMenuScreen.kt`):**
  - Upgraded `GlassTopBar` to sample each screen's live `LayerBackdrop` via `Modifier.liquidGlass` so scrolling thumbnails, channel logos, and Bento cards refract and reflect live through both top and bottom floating capsules (while skipping MainActivity's redundant outer backdrop capture on Video/IPTV routes).
- **Home Screen Duplicate Profile Cleanup (`MainActivity.kt`):**
  - Removed the duplicate top-right profile/account icon from Home's `TopAppBar`, keeping only the clean Profile / Account Quick Glass button in Home's greeting row.

---

## [Matrix Wave 1.0.8] — 2026-12-06

### Upgraded — IPTV Channel Checking System
- **Real HLS Manifest & Fake-200 Verification (`ChannelHealthMonitor.kt`, `VideoIptvDao.kt`, `VideoIptvRepository.kt`):**
  - Replaced basic `HEAD`-only ping checks with bounded single-request HLS manifest inspection (`HlsManifestInspector`): validates `#EXTM3U`, rejects fake HTTP `200 OK` HTML error/parking/Cloudflare pages as `ERROR`, and extracts the highest advertised stream resolution (`4K`, `2K`, `1080p`, `720p`, `480p`) straight into Room (`COALESCE(:resolution, resolution)`).
  - Upgraded parallel probing (`Semaphore(8)`, bounded `3s` connect / `4s` read / `6s` call timeouts) with clean coroutine `CancellationException` rethrow for instant Stop.
  - Added `HlsManifestInspector.prioritizeUntestedAndStale(...)` so repeated checks sweep across large 2,000+ channel playlists instead of repeating the same first 25 entries.
- **Live Progress, Scoped Checking & Offline Cleanup (`VideoHubViewModel.kt`, `IptvMenuScreen.kt`):**
  - Added **Live Channel Check Progress Bento Card** displaying active scope, determinate `checked / total` progress bar, live `Online / Timeout / Offline` counters, last verified channel name, and one-tap **Stop**.
  - Added **IPTV Channel Health Checker Glass Sheet** with 4-tile real breakdown (`Online`, `Untested`, `Timeout`, `Offline`), 5 check scopes (`Quick Check Next 50`, `Current View / Category`, `Favorite Channels`, `Recheck Offline & Timeout`, `Full Playlist Sweep`), a **Hide Verified Offline Channels** toggle, and a confirmation-gated **Remove Verified Offline Channels** bulk cleaner.
- **Unit Tests:** Expanded `ChannelRankingTest` with unit tests for `HlsManifestInspector` (valid HLS + resolution extraction + HTML fake-200 rejection) and `prioritizeUntestedAndStale`.

---

## [Matrix Wave 1.0.7] — 2026-12-06

### Fixed & Refined
- **IPTV Channel Name Visibility & Bento Grid Cards (`VideoIptvGlassComponents.kt`, `IptvMenuScreen.kt`):**
  - Replaced cramped single-row 2-column channel tiles with dedicated vertical Bento Grid channel cards (`136.dp` uniform height): aligned `40.dp` logo + online dot + top-right Favorite/More actions, a full-width 1–2 line readable channel title container (fixing `"6..."`, `"5..."`, `"3..."`, `"Gene..."` truncation), and a bottom category + quality/latency strip.
- **Section-Aware Floating Bottom Navigation (`MainActivity.kt`, `VideoHomeScreen.kt`, `IptvMenuScreen.kt`, `VideoIptvGlassComponents.kt`):**
  - Added `GlassSectionBottomNav` and hid Home's `AppFloatingNavBar` on Video (`"video"`) and IPTV (`"iptv"`) routes so Home is never wrongly highlighted or stacked inside Video/IPTV.
  - **Video Section** displays `Video · IPTV · Library · Favorites · Search`; **IPTV Section** displays `IPTV · Favorites · History · Playlists · Search` with smooth back-navigation state restoration (`BackHandler`).
- **Uniform Top Toolbar & Equal-Height Bento Dashboard (`VideoIptvGlassComponents.kt`, `VideoHomeScreen.kt`, `IptvMenuScreen.kt`):**
  - Introduced shared `GlassToolbarTokens` (`38.dp` button diameter, `19.dp` icons, `1.dp` border, `8.dp` spacing) so Back, Play, Search/Close, Grid/List, and Add controls have identical dimensions.
  - Aligned all 3 Bento dashboard stat cards via `IntrinsicSize.Max` + `fillMaxHeight()` for crisp, balanced row heights.

---

## [Matrix Wave 1.0.6] — 2026-12-06

### Added / Redesigned
- **Reusable Crystal Liquid Glass Component Library (`VideoIptvGlassComponents.kt`):**
  - Added theme-aware (Dark Midnight Navy + Light Translucent Glass) `GlassTopBar`, `GlassActionButton`, `GlassStatCard`, `GlassSectionHeader`, `GlassSearchField`, `GlassContinueWatchingCard`, `GlassMediaCard`, `GlassLiveChannelCard`, `GlassChannelCard`, `GlassCategoryCard`, and `GlassFloatingControlPanel`.
- **Video Menu Complete Redesign (`VideoHomeScreen.kt`):**
  - Persistent floating `GlassTopBar` overlay (never scrolls away or hides) with Search, Grid/List toggle (`VideoGridLayoutKey`), and Quick Add/Import sheet.
  - Three live animated `GlassStatCard`s (**Local**, **IPTV** → navigates to dedicated IPTV Menu, **Folders** → inline Folder browser).
  - Dedicated **Continue Watching** horizontal carousel with real thumbnails, resume timestamps, progress bars, and **See all** modal sheet (auto-hides >=95% completed videos).
  - Responsive 2-column `LazyVerticalGrid` (switchable to List mode) with real LRU-cached thumbnails, resolution & duration pills, Favorite, Share, File Info dialog, Hide Folder, and comprehensive **Filter & Sort** glass bottom sheet.
- **IPTV Menu Complete Redesign (`IptvMenuScreen.kt`, route `"iptv"`):**
  - Dedicated Live-TV dashboard preserving Matrix Wave's global floating bottom navigation.
  - Persistent floating `GlassTopBar`, 3 real-data statistics cards (**Channels**, **Live Now**, **Categories**), horizontal **Live Now** preview carousel, dynamic 2-column **Categories** grid with channel counts & preview logos, **Recommended Channels** (local play/favorite/health ranking), **Favorites** circular dock with persistent **Manage** (reorder/remove), and floating **Bottom Action Panel** (`Add M3U`, `Favorites`, `History`, `Parental Control` with SHA-256 PIN lock).
- **Unit Tests:** Added `VideoIptvMenuLogicTest` to the strict GitHub Actions CI gate.

---

## [Matrix Wave 1.0.5] — 2026-12-06

### Improved
- **Fast Google Sign-In (`GoogleOneTapAuthHelper.kt`, `LoginScreen.kt`, `AuthSessionManager.kt`):**
  - Replaced the slow 2-step `GetGoogleIdOption(filterByAuthorizedAccounts = true -> false)` waterfall with single-step `GetSignInWithGoogleOption` for explicit "Continue with Google" button taps (immune to One-Tap cooldown).
  - Added a 30s safety timeout plus an automatic 2.5s slow-connection helper (`Cancel` / `Use Web Sign-In`) and `DisposableEffect` job cancellation so the sign-in button can never spin indefinitely.
  - Reduced WebView `visitorData` polling from 5s (+ reload stall) to 1.5s without forcing reload, bounded `getAccountChannels()` to 6s with graceful single-channel fallback, and skipped blocking `YouTube.accountInfo()` during login save (refreshing profile metadata asynchronously in the background).

---

## [Matrix Wave 1.0.4] — 2026-12-06

### Fixed
- **Post-Login Auto-Crash Fix (`LoginScreen.kt`, `ChannelPickerScreen.kt`, `AccountViewModel.kt`, `AuthSessionManager.kt`, `HomeViewModel.kt`, `proguard-rules.pro`):**
  - Cleanly unmounts and destroys the sign-in `WebView` (`onRelease` + `cleanlyDestroy()`) and yields briefly before leaving the `"login"` route so `MainActivity`'s `Modifier.layerBackdrop()` never captures a live exiting `WebView` during `NavHost`'s 180ms exit transition.
  - Removed `WebView.clearCache(true)` during login exit teardown and guarded `navigateAfterSignIn()` / `ChannelPickerScreen` against double invocation.
  - Made `AccountViewModel` tab/pagination job maps thread-safe (`ConcurrentHashMap`) and moved `HideYoutubeShortsKey` reload dispatch onto `Dispatchers.Main` with `.drop(1)`.
  - Wrapped `AuthSessionManager.refreshProfileInBackground()` in `runCatching` and added `.distinctUntilChanged()` to `HomeViewModel`'s cookie observer.
  - Added global R8/ProGuard keep rules for `@android.webkit.JavascriptInterface` methods and AndroidX Credential Manager / Google Identity classes.

### Changed
- **One-Tap → YouTube Music in one continuous flow:** Google One-Tap only proves the Google identity (no YouTube Music cookie), so after a successful One-Tap the Login screen now goes straight to a **"Connect YouTube Music · Step 2 of 2"** step (intro card with Connect / Skip for now, the One-Tap email passed to Google as a best-effort prefill hint) instead of landing on an Account screen that says "link needed".
- Re-opening Login from the Account screen's **Connect YT Music** button while signed in via One-Tap now opens the YouTube Music step directly (no repeated One-Tap prompt).
- `AuthSessionManager` keeps the One-Tap Google identity (`googleSubjectId`, name/email/avatar fallback) when the same Google account connects YouTube Music or switches channel; a different YouTube Music account replaces it.
- **Phase 8 & 9 CI, Signing & Release Delivery:**
  - Updated `.github/workflows/matrix-ci.yml` to decode the persistent release keystore from `KEYSTORE_BASE64` / `STORE_PASSWORD` / `KEY_ALIAS` / `KEY_PASSWORD`, verify its SHA-1, and run + upload `lintUniversalFossDebug` reports.
  - Updated `changelog.json`, `docs/BUILD_AND_INSTALL.md`, `docs/THIRD_PARTY_NOTICES.md`, and bumped version to `1.0.4` (`versionCode = 10004`).

---

## [Matrix Wave 1.0.3] — 2026-12-05

### Added
- **Centralized Authentication & Security (`com.beatwave.music.auth`):**
  - Added `SecureCredentialVault` (Android Keystore AES-256-GCM encryption for session credentials) and removed raw cookie logging from `App.forgetAccount`.
  - Added `AuthSessionManager` (`@Singleton`) with explicit `AuthState` (`Initializing`, `LoggedOut`, `Guest`, `Authenticated`, `SessionExpired`, `Error`) and live in-process sign-in/channel switching (eliminating `Runtime.exit(0)` so music/video playback never stops).
  - Integrated official AndroidX Credential Manager (`androidx.credentials` + `googleid`) One-Tap Google Sign-In (`GoogleOneTapAuthHelper`, `GoogleIdTokenParser`) with seamless Google / YouTube Music sign-in fallback when `GOOGLE_WEB_CLIENT_ID` is not set.
- **Redesigned Liquid Glass Login & Fast Cache-First Account Screen:**
  - Upgraded `LoginScreen.kt` with a clean Liquid Glass landing UI (**Continue with Google**, **Continue without account (Guest)**, **Advanced Token**, **Account Recovery**), top progress bar, offline error recovery, and silent cancellation.
  - Rewrote `AccountViewModel.kt` + `AccountScreen.kt` with `AccountLibraryCache`, independent lazy per-tab loading, fast first-page fetches + incremental `Load More` pagination, profile header card, quick Switch/Sign Out dialogs, and proper bottom clearance above the mini-player and navigation bar.
  - Added `GoogleIdTokenParserTest` and `AccountTabLoadClassifierTest` to the strict CI gate and documented setup in [AUTH_AND_GOOGLE_SIGNIN.md](AUTH_AND_GOOGLE_SIGNIN.md).

---

## [Matrix Wave 1.0.2] — 2026-12-05

### Added
- **Dedicated Bottom Navigation Video Tab (`Screens.Video`):**
  - Integrated a native **Video** destination (`ic_nav_video.xml`) directly into Matrix Wave's floating Liquid Glass navigation bar (`Home · Songs · Video · Library · Settings` in Local mode; `Home · Video · Library · Settings` in Hybrid mode) and removed the old duplicate `Video` chip from `LibraryScreen`.
- **Redesigned Liquid Glass Video Home (`VideoHomeScreen.kt`):**
  - Unified Local Video Library & IPTV Hub with Continue Watching strip, category filters (`All Videos`, `IPTV Channels`, `Folders`, `Recently Added`, `Recently Played`, `Favorites`, `Playlists`), global search, folder hide/restore, duplicate detector, and custom local video playlists.
- **Local Video Library Engine (`LocalVideoScanner.kt`, `LocalVideoThumbnailLoader.kt`):**
  - Multi-volume MediaStore scanner with `READ_MEDIA_VIDEO` / `READ_EXTERNAL_STORAGE` support, SAF single-file playback, live `ContentObserver` incremental updates, 12 MB LRU thumbnail cache, and folder/duplicate indexing.
- **Permanent IPTV Playlist & Git Integration (`IptvPlaylistParser.kt`, `PlaylistSyncEngine.kt`, `IptvPlaylistScreens.kt`, `VideoIptvDatabase.kt`):**
  - Dedicated isolated Room database (`video_iptv.db`, WAL mode) preserving playlists, channels, favorites, playback progress, custom video playlists, and hidden folders without altering `song.db`.
  - Supports M3U, M3U8, PLS, Direct HLS disambiguation, local playlist import, and read-only GitHub/GitLab raw URL conversion + repo playlist discovery with live Import Preview.
  - Background WorkManager periodic auto-sync (`IptvPlaylistSyncWorker`) with smart diffing that preserves favorites, custom order, and telemetry, and never wipes saved channels on sync failures.
- **Real Channel Health Monitoring & Details (`ChannelHealthMonitor.kt`, `IptvChannelDetailsSheet.kt`):**
  - Bounded 4-socket real HTTP HEAD / 1-byte ranged GET reachability & connect-time probe, real ExoPlayer startup-latency & codec/resolution observation, honest ranking (`ChannelRanking`), and rich Channel Details sheet.
- **Cinematic Liquid Glass Video & IPTV Player (`MatrixVideoPlayerScreen.kt`):**
  - Redesigned edge-to-edge full-screen cinema player with dual floating dark frosted glass control capsules, clean white transport controls and seekbar (or `● LIVE` telemetry bar for non-seekable live IPTV), swipe gestures (brightness, volume, seek, ±10s double-tap), screen lock, orientation toggle, Android Picture-in-Picture, in-place quick channel/queue switcher, external SRT/VTT/ASS/SSA subtitles, and audio/text track switching.
- **Unit Tests & CI Gate:**
  - Added `IptvPlaylistParserTest`, `ChannelRankingTest`, and `PlaylistSyncDiffTest` to the strict GitHub Actions CI gate.

---

## [Matrix Wave 1.0.1] — 2026-12-05

### Added
- **Phase 0–2 Documentation:** Added [PROJECT_AUDIT.md](PROJECT_AUDIT.md), [MATRIX_WAVE_PRD.md](MATRIX_WAVE_PRD.md), [IMPLEMENTATION_PLAN.md](IMPLEMENTATION_PLAN.md), [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md), and [BUILD_AND_INSTALL.md](BUILD_AND_INSTALL.md).
- **Super Crystal Liquid Glass Design System (`MatrixThemes.kt`, `MatrixGlassComponents.kt`):**
  - Added selectable Matrix theme presets in `ThemeScreen`: **Dynamic Album Art** (default), **Midnight Neon**, **Aqua Liquid Glass**, and **Classic BeatWave**.
  - Added reusable `MatrixGlassCard`, `MatrixFloatingControlButton`, `MatrixAlbumHalo`, and `MediaSourceBadge`.
- **Core Local Music & Playlist Portability:**
  - Enabled Local-Only offline mode by default (`DefaultLocalOnlyMode = true`) with a 1-tap **Offline Local / Hybrid Online** chip in Library so YouTube Music & synced lyrics remain instantly accessible when desired.
  - Restored the **Artists** chip in `LibraryScreen` and added **Local Genres** browsing (`LocalGenreIndex.kt`, `LocalGenresScreen.kt`) without altering Room schema.
  - Added validated `.m3u`, `.m3u8`, and `.pls` playlist parsing, serialization, SAF import (Library), and SAF export (`LocalPlaylistScreen`) via `PlaylistFileCodec` & `LocalPlaylistIoManager`.
- **Real-Time 10-Style Audio Visualizer & DSP Bass Boost:**
  - Added `MatrixVisualizerAudioProcessor` + `MatrixVisualizerBus` (zero-permission live ExoPlayer PCM tap with 256-point Radix-2 FFT; zero CPU cost when hidden).
  - Implemented 10 distinct selectable visualizer styles (`Neon Bars`, `Mirror Wave`, `Radial Halo`, `Crystal Wave`, `Liquid Orb`, `Matrix Dots`, `Freq Rings`, `Spectrum Arc`, `Aurora Ribbons`, `Dual VU`).
  - Added `MatrixBassBoostProcessor` (85 Hz Low-Shelf Biquad DSP with soft-knee headroom limiter) and unified `MatrixAudioToolsSheet` (Bass Boost, Speed, Pitch, Parametric EQ shortcut, Visualizer controls) integrated into both `Player` and `PlayerV2`.
- **Online / Offline Source Clarity:**
  - Added `MediaSourceResolver` + `MediaSourceBadge` distinguishing `Local`, `Downloaded`, `Cached`, and `Online` tracks accurately.
- **Isolated Matrix Video & Subtitles Module (`MatrixVideoPlayerScreen.kt`, `MatrixSubtitleParser.kt`):**
  - Self-contained Media3 `ExoPlayer` screen supporting local device videos, validated HTTP(S) / M3U / M3U8 / PLS network streams, external SRT / VTT / ASS / SSA subtitles with ms sync delay (`-5000ms..+5000ms`), text size & caption presets, and embedded audio/subtitle track switching.
- **Unit Tests & CI:**
  - Added unit tests: `PlaylistFileCodecTest`, `MediaSourceStatusTest`, `MatrixVisualizerFftTest`, `MatrixBassBoostProcessorTest`, `MatrixSubtitleParserTest`.
  - Added clean `.github/workflows/matrix-ci.yml` (JDK 21, unit tests, Universal FOSS Debug & Arm64 GMS Release APK artifacts).

### Changed / Fixed
- Made app name (`Matrix Wave`) and Application ID (`com.matrixwave.music`) configurable via Gradle properties while keeping `namespace = "com.beatwave.music"`.
- Stripped hardcoded upstream Supabase fallback URL/key from `app/build.gradle.kts`, fixed `BuildConfig.ARCHITECTURE` overwrite bug, and removed duplicate `libs.androidx.material3` dependency.
- Cleaned up 88 duplicated `appTopBarWindowInsets` import lines in `ThemeScreen.kt`.
- Re-pointed in-app updater GitHub URLs from upstream BeatWave to `Rakib7298/MatrixWave` and preserved full GPL-3.0 upstream attribution in `AboutScreen`.
