# BeatWave × Matrix Player — Phased Implementation Plan (`IMPLEMENTATION_PLAN.md`)

This plan is grounded strictly in the files verified during the Phase 1 audit (`docs/PROJECT_AUDIT.md`). Each phase ends with a clean Git commit and automated verification (unit tests + Gradle build via GitHub Actions CI, since local Termux ARM64 lacks JDK 21 / Android SDK 37 / ARM64 protoc).

---

## Build & CI Strategy (Prerequisite for Phase 3+)
- Keep local development lightweight on Termux (`git`, Kotlin edits, scripts).
- Add a clean, reproducible GitHub Actions workflow `.github/workflows/matrix-ci.yml` (removing hardcoded upstream keystores and running unit tests + debug/release APK build on `ubuntu-latest` with JDK 21).
- When the user approves pushing to their personal GitHub fork (`Rakib7298/...`), every phase's milestone can be verified with real `./gradlew test...` + `./gradlew assemble...` runs and downloadable APKs via `gh run download`.

---

## Phase 3 — Branding & "Super Crystal Liquid Glass" Design System
**Goal:** Establish Matrix Player's configurable identity, legal attribution, and Matrix theme presets without removing existing BeatWave themes.

**Files to create / modify:**
1. `gradle.properties` / `app/build.gradle.kts` — make `APP_NAME` and `APP_ID` configurable via properties (defaults documented until user confirms final values); remove hardcoded upstream Supabase fallback URL/key; fix `BuildConfig.ARCHITECTURE` overwrite bug; remove duplicate `libs.androidx.material3` dependency.
2. `app/src/main/res/values/app_name.xml` & `app/src/debug/res/values/app_name.xml` — update app launcher label via `resValue` or clean XML.
3. `app/src/main/kotlin/com/beatwave/music/ui/theme/MatrixThemes.kt` (**New**) — define `MatrixThemePreset` (`MIDNIGHT_NEON`, `AQUA_LIQUID_GLASS`, `DYNAMIC_ALBUM_ART`, `CLASSIC_BEATWAVE`) color palettes, halo glow tokens, and glass tint presets.
4. `app/src/main/kotlin/com/beatwave/music/ui/component/MatrixGlassComponents.kt` (**New**) — reusable `MatrixGlassCard`, `MatrixFloatingControlButton`, `MatrixAlbumHalo`, `MediaSourceBadge` built atop `Modifier.liquidGlass(...)`.
5. `app/src/main/kotlin/com/beatwave/music/constants/PreferenceKeys.kt` — add `MatrixThemePresetKey`, `MatrixVisualizerStyleKey`, `MatrixVisualizerEnabledKey`, `MatrixBassBoostStrengthKey`.
6. `app/src/main/kotlin/com/beatwave/music/ui/theme/Theme.kt` & `ui/screens/settings/ThemeScreen.kt` — wire Matrix theme presets + clean up ~70 duplicate `appTopBarWindowInsets` imports in `ThemeScreen.kt`.
7. `app/src/main/kotlin/com/beatwave/music/vivimusic/updater/vivimusicupdater.kt` & `ui/screens/settings/AboutScreen.kt` — preserve upstream BeatWave / vivi-music / Kyant0 / GPL-3.0 credits; prevent upstream BeatWave updater from overwriting Matrix Player.
8. `docs/THIRD_PARTY_NOTICES.md` (**New**) — full GPL-3.0 lineage & third-party license attribution.

---

## Phase 4 — Core Local Music Experience & Playlist Import/Export
**Goal:** Strengthen local/offline music library, add Genre indexing, restore Artists + surface Folders/Genres/Recently Played, and add validated M3U/M3U8/PLS import & export.

**Files to create / modify:**
1. `app/src/main/kotlin/com/beatwave/music/utils/playlist/PlaylistFileCodec.kt` (**New**) — pure-Kotlin, zero-Android-dependency parser/serializer for M3U, M3U8, and PLS with strict safety limits (size/line cap, path traversal rejection, URL scheme validation).
2. `app/src/main/kotlin/com/beatwave/music/utils/playlist/LocalPlaylistIoManager.kt` (**New**) — bridges SAF URIs (`OpenDocument`/`CreateDocument`) with `PlaylistFileCodec` and `MusicDatabase` (matches tracks by URI, filename, or title+artist; creates local playlists safely).
3. `app/src/main/kotlin/com/beatwave/music/utils/LocalAudioScanner.kt` — add optional Genre extraction (API 30+ `MediaStore.Audio.Media.GENRE`), orphan/deleted local file pruning option, and resilient error handling per row.
4. `app/src/main/kotlin/com/beatwave/music/utils/LocalGenreIndex.kt` (**New**) — lightweight MediaStore genre index (mirrors existing `LocalFolderIndex.kt` pattern, avoiding risky Room schema migrations!).
5. `app/src/main/kotlin/com/beatwave/music/ui/screens/library/LibraryScreen.kt` & `LocalMusicScreen.kt` — restore `ARTISTS` chip, add **Genres** and **Folders** quick tabs/views, and add **Import M3U/PLS** / **Export M3U8/PLS** actions in playlist screens (`LibraryPlaylistsScreen.kt`, `LocalPlaylistScreen.kt`).
6. `app/src/main/kotlin/com/beatwave/music/ui/screens/search/SearchScreen.kt` — improve clear sectioning & offline fallback banner when searching without internet.
7. Unit tests: `app/src/test/kotlin/com/beatwave/music/utils/playlist/PlaylistFileCodecTest.kt` (**New**).

---

## Phase 5 — Player Polish, Audio Tools (Bass Boost) & 10-Style Real Audio Visualizer
**Goal:** Deliver real PCM audio visualization (10 distinct modes), dedicated safe Bass Boost, and Matrix player polish integrated into `MusicService` and player screens.

**Files to create / modify:**
1. `app/src/main/kotlin/com/beatwave/music/playback/audio/MatrixVisualizerAudioProcessor.kt` (**New**) — Media3 `BaseAudioProcessor` capturing live PCM frames, running pure-Kotlin 256-point Radix-2 FFT + stereo RMS/peak + 64-point waveform into a singleton `MatrixVisualizerBus` (`StateFlow<VisualizerFrame>`), completely bypassed when no UI collector is active.
2. `app/src/main/kotlin/com/beatwave/music/playback/audio/MatrixBassBoostProcessor.kt` (**New**) — Media3 `BaseAudioProcessor` implementing a smooth 80Hz Low-Shelf Biquad filter (0..+12dB driven by 0..100% strength) with soft limiter headroom to prevent clipping; works universally without OEM AudioEffect crashes.
3. `app/src/main/kotlin/com/beatwave/music/playback/MusicService.kt` — minimal surgical hook registering `MatrixBassBoostProcessor` and `MatrixVisualizerAudioProcessor` in `createExoPlayer` / `createRenderersFactory` and syncing bass boost preference.
4. `app/src/main/kotlin/com/beatwave/music/ui/component/visualizer/MatrixVisualizer.kt` (**New**) — Compose `Canvas` renderer implementing all **10 selectable styles** (`NEON_BARS`, `MIRROR_WAVE`, `RADIAL_HALO`, `CRYSTAL_WAVEFORM`, `LIQUID_ORB`, `MATRIX_DOTS`, `FREQUENCY_RINGS`, `SPECTRUM_ARC`, `AURORA_RIBBONS`, `DUAL_VU_METERS`) plus style picker chips.
5. `app/src/main/kotlin/com/beatwave/music/ui/player/MatrixAudioToolsSheet.kt` (**New**) — unified Liquid Glass bottom sheet exposing Bass Boost slider, Speed (0.5x–2.0x), Pitch (0.5x–2.0x), Equalizer shortcut, and Visualizer style selector.
6. `app/src/main/kotlin/com/beatwave/music/ui/player/Player.kt` & `Player_v2.kt` — integrate optional Matrix Visualizer overlay/halo, `MediaSourceBadge`, and Audio Tools button without breaking existing layouts.
7. Unit tests: `MatrixVisualizerFftTest.kt` & `MatrixBassBoostProcessorTest.kt` (**New**).

---

## Phase 6 — Online / Offline Integration & Source Clarity
**Goal:** Make Local vs Downloaded vs Cached vs Online-only states unmistakable and resilient to provider errors.

**Files to create / modify:**
1. `app/src/main/kotlin/com/beatwave/music/utils/MediaSourceStatus.kt` (**New**) — pure helper resolving a track's exact `MediaSourceType` (`LOCAL_FILE`, `OFFLINE_DOWNLOAD`, `CACHED`, `ONLINE_ONLY`) from `SongEntity` + `DownloadUtil` + `playerCache`.
2. Wire `MediaSourceBadge` into player metadata, song list items, and `PlaybackError.kt` (friendly offline/provider-error messaging without crashes).
3. Verify download queue, cancellation, and cache cleanup in `DownloadUtil.kt` / `StorageSettings.kt`.
4. Unit tests: `MediaSourceStatusTest.kt` (**New**).

---

## Phase 7 — Optional Matrix Video & Subtitles Module (Isolated)
*(Executed if user confirms inclusion in first release)*
**Goal:** Add a self-contained Video Player + Subtitles screen that cannot destabilize music playback.

**Files to create / modify:**
1. `app/src/main/kotlin/com/beatwave/music/ui/screens/video/MatrixVideoModels.kt` & `SubtitleStyleConfig.kt` (**New**)
2. `app/src/main/kotlin/com/beatwave/music/ui/screens/video/MatrixVideoPlayerScreen.kt` (**New**) — dedicated `ExoPlayer` instance (releases on dispose, requests audio focus), supports local video URIs + validated M3U/M3U8/PLS stream URLs, external SRT/VTT/ASS/SSA subtitle loading via SAF, embedded track switching, subtitle sync offset (ms), text size/style customization, and gesture controls.
3. `app/src/main/kotlin/com/beatwave/music/ui/screens/NavigationBuilder.kt` — register `"matrix_video"` route and clean entry point from Library/Settings.

---

## Phase 8 — Testing, Lint & Stabilization
- Run full unit test suite (`./gradlew testUniversalFossDebugUnitTest`).
- Run Android Lint (`./gradlew lintUniversalFossDebug`) and inspect warnings/blockers.
- Build both debug (`assembleUniversalFossDebug`) and release (`assembleUniversalGmsRelease` / `assembleArm64FossRelease`) APKs via GitHub Actions CI.
- Verify cold start, offline mode, permissions, malformed M3U/PLS inputs, missing files, and provider error resilience.

---

## Phase 9 — Delivery & Documentation
- Finalize `docs/BUILD_AND_INSTALL.md`, `docs/CHANGELOG_MATRIX.md`, `docs/THIRD_PARTY_NOTICES.md`.
- Download verified built APK(s) to the workspace and present exact paths, commit hashes, test reports, and any known limitations.
