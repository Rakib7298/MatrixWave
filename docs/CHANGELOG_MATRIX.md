# Matrix Wave Changelog (`CHANGELOG_MATRIX.md`)

All notable Matrix Player customizations layered onto upstream **BeatWave** (`vortexapps67/BeatWave`, baseline commit `fb72e637`).

---

## [Matrix Wave 6.1.1-matrix.1] — 2026-12-05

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
