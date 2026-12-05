# Matrix Player (BeatWave Derivative) — Product Requirements Document (`MATRIX_WAVE_PRD.md`)

- **Working Title:** Matrix Player / Matrix Wave (configurable via Gradle/resources; not hardcoded across source)
- **Base Codebase:** Fork of `vortexapps67/BeatWave` (`fb72e637`, GPL-3.0)
- **Target Platform:** Android 8.0+ (`minSdk = 26`, `targetSdk = 36`, `compileSdk = 37`)

---

## 1. Product Vision & Principles
Matrix Player extends BeatWave's Jetpack Compose, Media3, and real-time Liquid Glass foundation into a **local-first, hybrid offline + online personal Android media player** featuring a distinctive **"Super Crystal Liquid Glass"** visual identity, 10 real-audio visualizer modes, robust local playlist (M3U/M3U8/PLS) portability, dedicated bass boost & audio tools, and an isolated optional video/subtitle player.

**Non-negotiable rules:**
1. Preserve all working BeatWave features (YouTube Music streaming, multi-provider synced lyrics, parametric EQ, Android Auto, widgets, offline downloads, Listen Together, Discord RPC) unless explicitly toggled off.
2. Preserve GPL-3.0 license, git history, and upstream attribution (`BeatWave`, `vivi-music`, `CONVX`, `Kyant0/backdrop`, etc.).
3. Privacy-first: zero telemetry/analytics, strip hardcoded upstream Supabase defaults, keep secrets out of Git/APK.
4. Local playback must work 100% offline without network calls or crashes.

---

## 2. Branding & Design System ("Super Crystal Liquid Glass")
- **Configurable Identity:** App name, application ID, launcher icon, splash screen, and about credits centralized in `app/build.gradle.kts` + resource strings (`app_name.xml`).
- **Matrix Theme Presets** (layered onto `Theme.kt` & `GlassEffect.kt`, selectable in `ThemeScreen.kt` / `PlayerThemeScreen.kt`):
  1. **Midnight Neon (Default):** Deep midnight navy (`#070B19` / `#0B1228`) base, restrained electric purple (`#8B5CF6`) and cyan (`#22D3EE`) accents, subtle frosted refraction.
  2. **Aqua Liquid Glass:** Deep ocean teal (`#051622` / `#0A2538`) base with crystal aqua (`#38BDF8`) and seafoam (`#2DD4BF`) specular rim highlights.
  3. **Dynamic Album Art:** Adaptive MaterialKolor palette derived from currently playing artwork (`PlayerColorExtractor`), preserving BeatWave's achromatic cover protection.
- **Reusable Matrix Glass Components (`ui/component/MatrixGlassComponents.kt`):**
  - `MatrixGlassCard`, `MatrixFloatingTransportButton` (circular floating glass playback buttons with 48dp+ touch targets), `MatrixAlbumHalo` (tasteful ambient artwork glow, respecting reduced-motion & `DevicePerformanceTier`), `MediaSourceBadge` (`Local`, `Downloaded`, `Cached`, `Online`).
- **Accessibility & Performance:** WCAG-safe contrast on dark frosted layers, `48dp` minimum touch targets, reduced-motion awareness, and automatic low-tier fallback via existing `DevicePerformanceTier` / `shouldUseTranslucentGlassFallback`.

---

## 3. Core Functional Requirements

### 3.1 Local Music Library & Permissions
- **Media Access:** Proper runtime permission handling (`READ_MEDIA_AUDIO` on API 33+, `READ_EXTERNAL_STORAGE` on API 26–32) with clear rationale UI and offline-first scan trigger.
- **Scanning & Indexing:** Extend `LocalAudioScanner.kt` to index Genre metadata (API 30+ `MediaStore.Audio.Media.GENRE` with safe fallback), prune deleted/missing local tracks safely during rescan, and keep excluded folder rules intact.
- **Library Browsing:** Provide clean access to **Songs, Albums, Artists, Genres, Folders, Playlists, Recently Played, Favorites, and Downloads** across `LibraryScreen` and `LocalMusicScreen`.
- **Search:** Keep local library search and online catalog search clearly separated with explicit source headers/badges; when offline, local search continues seamlessly without unhandled network errors.

### 3.2 Playlist Management & M3U / M3U8 / PLS Support
- **Existing:** Create, rename, add/remove tracks, drag-reorder, delete local playlists.
- **New (`utils/playlist/PlaylistFileCodec.kt`):**
  - Safe parser & serializer for `.m3u`, `.m3u8`, and `.pls`.
  - Input validation: file size limit, line-count cap, reject `file://` traversal tricks, validate `http(s)://` URLs and match local file paths/titles against Room `SongEntity` entries cleanly.
  - Export any local playlist via Android Storage Access Framework (`CreateDocument`) to `.m3u8` or `.pls`.
  - Import via `OpenDocument` directly from `LibraryPlaylistsScreen` / `LocalPlaylistScreen`.

### 3.3 Full-Screen Player, Mini-Player & Audio Tools
- **Player Integration:** Integrate Matrix visual polish (ambient halo, floating circular transport controls, source/offline badge, quick Visualizer toggle, quick Audio Tools trigger) cleanly into BeatWave's player & mini-player without breaking existing DIY/Apple player modes.
- **Queue & Playback Controls:** Verify play next, add to queue, reorder, remove, clear, repeat off/one/all, shuffle, persistent queue restore, audio focus/ducking, Bluetooth/headset media buttons, and notification controls.
- **Audio Tools (`playback/audio/MatrixBassBoostProcessor.kt` + `ui/screens/equalizer/`):**
  - Preserve BeatWave's 10+ band Parametric EQ, Loudness Enhancer, and 8D Audio.
  - Add dedicated **Bass Boost** (0–100% low-shelf biquad DSP processor — guaranteed to work across all Android devices without OEM `android.media.audiofx.BassBoost` crashes, plus optional system AudioEffect fallback check).
  - Surface **Playback Speed (0.5x–2.0x)** and **Pitch (0.5x–2.0x)** controls clearly in the player Audio Tools sheet.

### 3.4 Real-Time 10-Style Music Visualizer
- **Real Audio Data Source (`playback/audio/MatrixVisualizerAudioProcessor.kt`):**
  - Custom Media3 `BaseAudioProcessor` inserted into ExoPlayer's `DefaultAudioSink` chain in `MusicService.kt` (zero-allocation ring buffer + lightweight 256-point Radix-2 FFT + waveform downsampler emitting `StateFlow<VisualizerFrame>` at ~30–60fps ONLY when a visualizer consumer is active, zero CPU cost when hidden!).
  - Works on **all Android versions (API 26–36+)**, for **both local and streaming audio**, **without requiring `RECORD_AUDIO` permission**!
- **10 Distinct Selectable Styles (`ui/component/visualizer/MatrixVisualizer.kt`):**
  1. `NEON_BARS` — Classic vertical spectrum bars with falling peak caps
  2. `MIRROR_WAVE` — Horizontally mirrored symmetrical spectrum analyzer
  3. `RADIAL_HALO` — Circular spectrum rays radiating around album art
  4. `CRYSTAL_WAVEFORM` — Smooth glowing dual-channel oscilloscope ribbon
  5. `LIQUID_ORB` — Bass-reactive breathing plasma/glass orb
  6. `MATRIX_DOTS` — Segmented LED matrix columns with neon decay
  7. `FREQUENCY_RINGS` — Concentric sub-bass / mid / treble pulse rings
  8. `SPECTRUM_ARC` — Semi-circular horizon arc equalizer
  9. `AURORA_RIBBONS` — Multi-band layered translucent frequency waves
  10. `DUAL_VU_METERS` — Stereo RMS / peak analog-style neon bar meters

### 3.5 Online / Offline Clarity
- Clearly badge every track/screen state: **Local File** (on-device MediaStore), **Downloaded** (complete offline ExoDownload), **Cached** (temporary player cache), **Online Only** (requires network).
- Never represent an online-only track as a guaranteed offline file.
- Verify download progress, cancellation, deletion, and cache clearing in `StorageSettings` / `DownloadUtil`.

### 3.6 Optional Matrix Video & Subtitles Module (Phase 7)
- Isolated `ui/screens/video/` package + Media3 `ExoPlayer` instance (separate from `MusicService`, pauses music on video start via AudioFocus):
  - Plays device videos (via MediaStore / SAF picker) and validated network streams / M3U / M3U8 / PLS playlists.
  - Supports embedded and external subtitles (`.srt`, `.vtt`, `.ass`, `.ssa`) via Media3 `MediaItem.SubtitleConfiguration`.
  - Controls: audio/subtitle track selector, subtitle delay/sync offset (ms), text size & caption style, gesture seek/brightness/volume, lock screen toggle.
  - Explicitly documents device/codec dependence (hardware MediaCodec + Media3 extractors; no universal codec claim; no LibVLC bloat added).

---

## 4. Acceptance Criteria
1. Clean Git fork preserving `vortexapps67/BeatWave` history, GPL-3.0 `LICENSE`, and `docs/THIRD_PARTY_NOTICES.md`.
2. Automated Gradle unit tests (`testUniversalFossDebugUnitTest`) and APK build (`assembleUniversalFossDebug` / `assembleUniversalGmsRelease`) pass in CI with zero compile errors.
3. Local music scanning, browsing (incl. Genres/Artists/Folders), offline playback, and M3U/M3U8/PLS import/export work with internet disabled.
4. All 10 visualizer styles render real PCM FFT/waveform data when playing and cleanly idle/stop processing when paused or hidden.
5. Bass Boost + EQ + Speed/Pitch adjust playback safely without crashes on unsupported OEMs.
6. Matrix themes (Midnight Neon, Aqua Liquid Glass, Dynamic Album Art) apply cleanly across screens and player.
7. Optional Video + Subtitles screen operates independently without breaking `MusicService`.
