# BeatWave × Matrix Player — Repository Audit (`PROJECT_AUDIT.md`)

- **Audit Date:** 2026-12-05
- **Upstream Repository:** `https://github.com/vortexapps67/BeatWave`
- **Upstream Baseline Commit:** `fb72e637` (`tag: baseline-upstream`, `upstream/main`)
- **Working Branch:** `matrix-player`
- **App Version at Baseline:** `6.1.1` (`versionCode = 60101` from `version.properties`)
- **License:** GNU General Public License v3.0 (`LICENSE`)

---

## 1. Phase 0 — Safety, Environment & Baseline Build Result

### 1.1 Git Checkpoint
- Cloned with full upstream commit history to `/data/user/0/ai.antigem/files/home/projects/BeatWave-MatrixPlayer`.
- Remote `origin` renamed to `upstream` (`https://github.com/vortexapps67/BeatWave.git`).
- Created immutable tag `baseline-upstream` at `fb72e637`.
- Created personal development branch `matrix-player` off `fb72e637`.

### 1.2 Local Build Environment Inspection (Termux / Android ARM64)
| Check | Result |
|---|---|
| OS / Arch | `Linux aarch64 Android` (Android 15 kernel) |
| Available Disk | `82 GiB` free on `/data/user/0` |
| RAM / Swap | `10 GiB` total (`~4.4 GiB` available), `11 GiB` swap |
| `git` | `2.56.1` (`/data/user/0/ai.antigem/files/usr/bin/git`) |
| `gh` (GitHub CLI) | Installed & authenticated as `Rakib7298` (`repo`, `workflow`, `gist`, `read:org`) |
| `adb` / `aapt2` | Installed in Termux `$PREFIX/bin` |
| `java` / `javac` (JDK 21 required) | **NOT INSTALLED** (`openjdk-21` available via `pkg`, requires user approval) |
| Android SDK (`compileSdk = 37`, `targetSdk = 36`, `ndkVersion = 27.0.12077973`) | **NOT INSTALLED** |
| Gradle Wrapper | `gradle-9.4.1-bin.zip` (`gradlew` lacks executable bit on checkout) |

### 1.3 Baseline Build Attempt & Exact Failure Diagnosis
Commands executed on clean checkout (`fb72e637`):
1. `./gradlew --version` → `bash: ./gradlew: Permission denied` (executable permission missing on checkout; upstream CI runs `chmod +x gradlew`).
2. `bash ./gradlew --version` →
   ```text
   ERROR: JAVA_HOME is not set and no 'java' command could be found in your PATH.
   ```

**Root-cause diagnosis of local ARM64 Termux build blockers:**
1. **No JDK 21 installed** (`app/build.gradle.kts` enforces `jvmToolchain(21)` and `JavaVersion.VERSION_21`).
2. **No Android SDK / NDK installed** (`compileSdk = 37`, `targetSdk = 36`, `ndkVersion = "27.0.12077973"`).
3. **x86_64 native host tool mismatch on ARM64:** `app/build.gradle.kts` uses `com.google.protobuf:protoc:4.33.5` (Linux x86_64 binary) and standard AGP Maven `aapt2` binaries (requiring `aapt2FromMavenOverride` on aarch64).
4. **Memory envelope:** `gradle.properties` sets `-Xmx6144M` for Gradle + `-Xmx6144M` for the Kotlin daemon (`12 GiB` combined vs `4.4 GiB` available RAM on device).

**Verified Reproducible Build Route:**
- Upstream ships working GitHub Actions workflows (`.github/workflows/build.yml`, `.github/workflows/android.yml`) targeting `ubuntu-latest` with Temurin JDK 21, full Android SDK, and `assembleUniversalGmsRelease`.
- Upstream CI run `46824...` (`CI & Debug Build`) passed on `ubuntu-latest`.
- Because `gh` is already authenticated to `Rakib7298` with `repo` and `workflow` scopes, we can push our personal fork to GitHub, run automated Gradle test + lint + APK builds on GitHub Actions, and download the verified APK artifact directly onto the phone via `gh run download`!

---

## 2. Architecture & Module Map

BeatWave is a **19-module Kotlin + Jetpack Compose + Hilt + Room + Media3** Android project (with MVVM separation: `ui/screens` + `viewmodels` + `db` + `playback`).

| Module | Kotlin Files | Purpose |
|---|---:|---|
| `:app` | 614 | Main Android application (`com.beatwave.music`): Compose UI, Liquid Glass (`ui/component/backdrop`), Playback (`MusicService`), Room DB, DataStore, Local Scanner, EQ, DJ engine, Widgets, Android Auto, Updater |
| `:innertube` | 104 | Unofficial YouTube Music InnerTube API client + NewPipeExtractor integration |
| `:kizzy` | 19 | Discord Rich Presence (Gateway RPC) |
| `:spine` | 6 | Modular extension/source framework |
| `:kugou` | 5 | KuGou lyrics provider |
| `:spotify` | 5 | Spotify metadata/import integration |
| `:canvas` | 4 | Canvas visual loop provider (incl. Tidal canvas) |
| `:betterlyrics` | 3 | Word-by-word synced lyrics provider |
| `:lrclib` | 2 | LrcLib synced lyrics provider |
| `:lastfm` | 2 | Last.fm scrobbling client |
| `:simpmusic` | 2 | SimpMusic lyrics provider |
| `:youlyplus` | 2 | YouLyPlus lyrics provider/styling |
| `:shazamkit` | 2 | Song recognition API wrapper (paired with pure-JVM FFT `ShazamSignatureGenerator` and legacy `app/src/main/cpp/vibrafp`) |
| `:artistvideo` | 2 | Artist canvas/video provider |
| `:vivimusiccanvas` | 2 | ViviMusic canvas provider |
| `:paxsenixlyrics` | 2 | Paxsenix lyrics provider |
| `:musixmatchlyrics` | 2 | Musixmatch lyrics provider |
| `:applecanvas` | 1 | Apple Music animated artwork canvas |
| `:jiosaavn` | 1 | JioSaavn music provider |

**Additional top-level directories:** `listen-together-server/` (companion sync server), `scripts/`, `app_icons/`, `assets/`, `docs/`.

---

## 3. Build Variants, SDK & Dependency Summary

- **Gradle:** `9.4.1` · **AGP:** `9.2.1` · **Kotlin:** `2.3.10` · **KSP:** `2.3.5` · **JVM Toolchain:** `21`
- **SDK:** `minSdk = 26` (Android 8.0), `targetSdk = 36`, `compileSdk = 37` (`:app`), `compileSdk = 36` (library modules), `ndkVersion = 27.0.12077973`
- **Namespace / App ID:** `com.beatwave.music` (debug adds `.debug` suffix)
- **Flavor Dimensions:**
  - `variant`: `foss` (default, `CAST_AVAILABLE = false`, F-Droid friendly) and `gms` (`CAST_AVAILABLE = true`, adds `media3-cast`, `mediarouter`, `play-services-cast-framework`)
  - `abi`: `universal`, `arm64`, `armeabi`, `x86`, `x86_64`
- **Core Libraries (`gradle/libs.versions.toml`):**
  - UI: Jetpack Compose `1.10.2`, Material3 `1.5.0-alpha18` (and duplicate `1.4.0` — see Tech Debt), MaterialKolor `4.1.1`, Coil `3.3.0`, Lottie `6.6.2`, `sh.calvin.reorderable:3.0.0`, vendored `Kyant0/backdrop`
  - Playback: AndroidX Media3 `1.7.1` (`exoplayer`, `session`, `hls`, `ui`, `okhttp`, `cast`)
  - Data & DI: Room `2.8.4`, DataStore Preferences `1.2.0`, Hilt `2.59.1`, WorkManager `2.10.0`, Protobuf `4.33.5`
  - Network: Ktor `3.4.0`, OkHttp, Jsoup `1.22.1`, NewPipeExtractor `v0.25.2`, QuickJS `1.0.5`
  - Testing: JUnit `4.13.2` (20 existing unit test files across `:app`, `:canvas`, `:innertube`, `:spine`)

---

## 4. Existing Feature Inventory & Source Locations

### 4.1 Playback Pipeline & Service Lifecycle
- **Core Service:** `app/src/main/kotlin/com/beatwave/music/playback/MusicService.kt` (4,713 lines) — extends `MediaLibraryService`, runs foreground `mediaPlayback` service with `MediaLibrarySessionCallback.kt` (Android Auto + synced car lyrics in `AndroidAutoLyrics.kt` / `LyricsMetadataPlayer.kt`).
- **ExoPlayer AudioProcessor Chain (`MusicService.kt:1242-1284`):**
  1. `CustomEqualizerAudioProcessor` (10+ band biquad parametric EQ managed by `EqualizerService.kt`)
  2. `SilenceDetectorAudioProcessor`
  3. `LosslessStallWatchdogAudioProcessor`
  4. `TrackAnalyzerAudioProcessor` (feeds `DjEngine`, `BeatTracker`, `KeyDetector`, `EnergyProfile`)
  5. `DjFilterAudioProcessor`
  6. `DjTailAudioProcessor`
  7. `DelayAudioProcessor`
  8. `EightDAudioProcessor` (8D spatial audio)
  - Plus `SonicAudioProcessor` (playback speed & pitch via `PlaybackParameters`) and `LoudnessEnhancer` (attached via `player.audioSessionId`).
- **Client Bridge:** `playback/PlayerConnection.kt`, `playback/SleepTimer.kt`, `playback/queues/` (`ListQueue`, `LocalAlbumRadio`, `YouTubeQueue`, `YouTubePlaylistQueue`, `YouTubeAlbumRadio`, `EmptyQueue`).
- **Offline Downloads & Caching:** `playback/ExoDownloadService.kt`, `playback/DownloadUtil.kt`, `playback/DownloadActions.kt`, `SimpleCache` (separate player cache vs download cache).
- **Queue Persistence:** Periodic auto-save every 10s (playing) / 30s (idle) gated by `PersistentQueueKey`.

### 4.2 Database & Preferences Overview
- **Room Database (`db/MusicDatabase.kt`):** Version `37` (`song.db`, WAL mode, exported schemas in `app/schemas`, auto-migrations 2→37 plus manual migrations).
  - **18 Entities:** `SongEntity` (already has `isLocal`, `isDownloaded`, `isUploaded`, `isVideo`, `liked`, `likedDate`, `totalPlayTime`, `inLibrary`, `dateDownload`, `dateModified`, `lyricsOffset`), `ArtistEntity`, `AlbumEntity`, `PlaylistEntity`, `SongArtistMap`, `SongAlbumMap`, `AlbumArtistMap`, `PlaylistSongMap`, `SearchHistory`, `FormatEntity`, `LyricsEntity`, `Event`, `RelatedSongMap`, `SetVideoIdEntity`, `PlayCountEntity`, `RecognitionHistory`, `SpeedDialItem`, `SongAnalysisEntity`.
  - **3 Views:** `SortedSongArtistMap`, `SortedSongAlbumMap`, `PlaylistSongMapPreview`.
- **DataStore Preferences:** `constants/PreferenceKeys.kt` + `utils/DataStore.kt` (stores dark mode, pure black, accent/text color, glass effect parameters, player theme, local-only mode, excluded folders, playback speed/pitch, shuffle/repeat persistence, audio quality, enabled modules, etc.).

### 4.3 Local Music, Library, Search & Playlists
- **Local Scanner:** `utils/LocalAudioScanner.kt` (queries all external MediaStore volumes on API 29+, accepts `IS_MUSIC != 0 OR MIME_TYPE LIKE 'audio/%'` with 15s floor, respects `LocalExcludedFoldersKey`, transactional Room upsert).
- **Folder Indexing:** `utils/LocalFolderIndex.kt`, `utils/LocalFolderExclusion.kt`, `ui/screens/library/LocalFolderScreen.kt`, `ui/screens/settings/LocalFoldersSettingsScreen.kt`, `ui/screens/settings/ScanMusicScreen.kt`.
- **Local Screens:** `LocalMusicScreen.kt`, `LocalSongsScreen.kt`, `LocalMusicViewModel.kt`, `LocalOnlyModeKey`.
- **Main Library:** `ui/screens/library/LibraryScreen.kt` (currently exposes Playlists, Songs, Albums chips; **Artists chip was removed** and **Genres / Folders chips are missing** from main Library tabs).
- **Search:** `ui/screens/search/SearchScreen.kt` switches between `SearchSource.LOCAL` (`LocalSearchScreen.kt`) and `SearchSource.ONLINE` (`OnlineSearchScreen.kt`).
- **Playlists & Import/Export:** `LocalPlaylistScreen.kt`, `AutoPlaylistScreen.kt`, `CachePlaylistScreen.kt`, `OnlinePlaylistScreen.kt`, `TopPlaylistScreen.kt`. `UniversalPlaylistImporter.kt` imports Spotify/Apple/Amazon web URLs; `SongExporter.kt` exports single tracks to `.m4a`. **No M3U/M3U8/PLS file import/export exists yet.**

### 4.4 UI, Liquid Glass & Navigation Map
- **Entry & Navigation:** `WelcomeActivity.kt` (launcher alias `.LauncherGlass` → onboarding/splash) → `MainActivity.kt` → `ui/screens/NavigationBuilder.kt` (647 lines, NavHost routes for Home, Songs, Library, Settings, Search, History, Stats, Mood & Genres, Artist/Album/Playlist detail, Local Music/Folders, Equalizer/Axion EQ, Recognition, Listen Together, Wrapped, DIY Editor, Updater, etc.).
- **Liquid Glass System:** `ui/component/GlassEffect.kt` + vendored `ui/component/backdrop/` (`Kyant0/backdrop`). Supports `GlassStyle.LIQUID`, `BLUR`, `TRANSPARENT`, API 31+ `RenderEffect` detection (`isGlassSupported`), `DevicePerformanceTier` (`LOW`/`MEDIUM`/`HIGH`), and per-surface switches (`PLAYER`, `MINI_PLAYER`, `NAV_BAR`, `SIDE_PANEL`).
- **Theming:** `ui/theme/Theme.kt` (`vivimusicTheme`, MaterialKolor dynamic schemes, `PlayerColorExtractor.kt` achromatic protection, `AppleTokens.kt`, `PlayerGradient.kt`, `ThemeScreen.kt`, `PlayerThemeScreen.kt`).
- **Player & Mini-Player:** `ui/player/Player.kt`, `Player_v2.kt`, `MiniPlayer.kt`, `AppleMiniPlayer.kt`, `FloatingMiniPlayer.kt`, `Queue.kt`, `Thumbnail.kt`, `CanvasArtworkPlayer.kt`, `AudioQualityBadge.kt`, `PlaybackError.kt`, `ui/player/customize/`.
- **Equalizer UI:** `ui/screens/equalizer/EqScreen.kt`, `EQViewModel.kt`, `axion/AxionEqScreen.kt`, `CircularEqControl.kt`.
- **Widgets:** 4 AppWidgets (`MusicWidgetReceiver`, `NowPlayingWidgetReceiver`, `LyricsWidgetReceiver`, `TurntableWidgetReceiver`).

---

## 5. Risks, Technical Debt & Security Findings

1. **Local Build Infeasibility on Termux ARM64:** Missing JDK 21, Android SDK 37, NDK 27, ARM64 `protoc`, and high JVM heap config (`6GB+6GB`). **Mitigation:** Build & test via reproducible GitHub Actions workflow (`ubuntu-latest`) and document local desktop/CI instructions.
2. **Hardcoded Upstream Supabase Defaults & Keystore:**
   - `app/build.gradle.kts:65,70,80` contain fallback Supabase URL/publishable key belonging to upstream BeatWave.
   - `.github/workflows/build.yml:39` embeds a base64-encoded debug keystore.
   - **Action:** Strip hardcoded upstream Supabase defaults in our Matrix Player derivative (use empty fallback when unset) and never commit release signing secrets.
3. **`MusicService.kt` Size (4,713 lines):** High regression risk if edited heavily. **Action:** Keep new Matrix features (Visualizer audio tap, Bass Boost processor, M3U/PLS parser, Video module) in dedicated, unit-tested classes wired via minimal hooks.
4. **Corrupted Duplicate Imports in `ThemeScreen.kt`:** Lines 3–150 repeat `import com.beatwave.music.ui.utils.appTopBarWindowInsets` ~70 times. Clean up when touching `ThemeScreen.kt`.
5. **Duplicate Material3 Dependency:** `app/build.gradle.kts` declares both `libs.androidx.material3` (`1.4.0`) and `libs.material3` (`1.5.0-alpha18`).
6. **`BuildConfig.ARCHITECTURE` Overwrite Bug:** `app/build.gradle.kts:193,199` override the ABI flavor's `ARCHITECTURE` field with `"release"`/`"debug"`.
7. **Upstream Updater Pointing to BeatWave Releases:** `vivimusic/updater/vivimusicupdater.kt` checks upstream BeatWave GitHub releases. Must be disabled or re-pointed to user's personal repo in the fork so Matrix Player never prompts to overwrite itself with upstream BeatWave.
8. **GPL-3.0 Compliance & Attribution:** Must preserve `LICENSE` (GPL-3.0), upstream lineage credits (`BeatWave` → `vivi-music` / `CONVX` / `InnerTune` + `Kyant0/backdrop`, `BetterLyrics`, `SimpMusic`, `YouLyPlus`, `Monochrome`), and add `docs/THIRD_PARTY_NOTICES.md`.

---

## 6. Matrix Player × BeatWave Feature Matrix

| Matrix Player Requirement | Status | Existing Implementation / Gap |
|---|---|---|
| Jetpack Compose + Media3/ExoPlayer + MediaSession | **Existing** | `MusicService.kt`, Media3 `1.7.1`, `MediaLibrarySessionCallback` |
| Background playback, notifications, lock-screen, Bluetooth/headset, Android Auto | **Existing** | `MusicService.kt`, `MediaButtonReceiver`, `automotive_app_desc.xml`, `AndroidAutoLyrics.kt` |
| Liquid Glass real backdrop blur & artwork colors | **Existing (Needs adaptation)** | `GlassEffect.kt`, `backdrop/`, `Theme.kt`; add Matrix "Super Crystal Liquid Glass" presets (**Midnight Neon**, **Aqua Liquid Glass**, **Dynamic Album Art**) + glowing artwork halo & floating circular controls |
| Configurable personal branding (App name, App ID, icons, splash, notices) | **Needs adaptation** | `app_name.xml`, `app/build.gradle.kts`, `WelcomeActivity.kt`, `AboutScreen.kt`, disable/redirect upstream updater |
| Local audio scanning & Android API 26–36 media permissions | **Existing (Needs adaptation)** | `LocalAudioScanner.kt`, `LocalMusicScreen.kt`; add Genre metadata indexing, missing-file cleanup, and permission UX polish |
| Library browsing: Songs, Albums, Artists, Genres, Folders, Playlists, Recently Played, Favorites, Downloads | **Needs adaptation** | Songs/Albums/Playlists/Folders/Downloads/Favorites/History exist; restore **Artists** chip, add **Genres** browsing, surface **Folders** & **Recently Played** clearly |
| Separate Local & Online search sections | **Existing (Needs adaptation)** | `SearchScreen.kt` toggles `LOCAL`/`ONLINE`; add clear unified or sectioned indicator & offline-safe fallback |
| Playlists: create, edit, reorder, delete + M3U/M3U8/PLS import/export | **Needs adaptation / New** | CRUD & reorder exist (`LocalPlaylistScreen.kt`); **New:** safe validated M3U/M3U8/PLS parser, importer, and exporter with unit tests |
| Local + online coherent playback with source/offline status badge | **Needs adaptation** | `SongEntity.isLocal`/`isDownloaded` + caches exist; add clear **Local / Downloaded / Cached / Online** status chips and safe offline error handling |
| Queue controls (add next, add to queue, reorder, remove, clear, repeat, shuffle, restore) | **Existing** | `Queue.kt`, `MusicService.kt`, `PersistentQueueKey` — verify all actions & add unit tests |
| Synced lyrics | **Existing** | 7 lyrics modules (`lrclib`, `kugou`, `betterlyrics`, `simpmusic`, `youlyplus`, `paxsenixlyrics`, `musixmatchlyrics`) + `YouTubeSubtitleLyricsProvider` |
| Audio tools: Equalizer, Bass Boost, Speed & Pitch | **Needs adaptation** | Parametric EQ (`EqualizerService`, `EqScreen`, `AxionEqScreen`), `LoudnessEnhancer`, `8D`, Speed/Pitch exist; **New:** dedicated safe **Bass Boost** DSP/AudioEffect control & unified Audio Tools sheet |
| Modern Music Visualizer with 10 real selectable styles | **New** | Not present (only decorative onboarding wave in `WelcomeActivity`). Build real-time PCM FFT tap (`MatrixVisualizerAudioProcessor`) + 10 distinct Compose Canvas styles (zero `RECORD_AUDIO` permission needed!) |
| Favorites, history, play counts, recently played locally | **Existing** | `SongEntity.liked`, `Event`, `PlayCountEntity`, `HistoryScreen`, `StatsScreen` |
| Optional Video Player & Subtitles (SRT/ASS/SSA/VTT, delay/sync, size/style, track switching, network M3U/M3U8/PLS) | **New (Optional — Phase 7)** | Not present (only short canvas loops). Implement as an isolated `ui/screens/video/` + Media3 `PlayerView` module gated cleanly so core music playback cannot destabilize |
