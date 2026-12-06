<div align="center">

<img src="assets/matrixwave_logo.png" alt="Matrix Wave Logo" width="128" height="128" />

# Matrix Wave

**Crystal Liquid Glass Android Media Hub — Music · 10-Style Audio Visualizer · Local Video · Live IPTV**

[![Version](https://img.shields.io/badge/version-1.1.0-22D3EE?style=for-the-badge)](https://github.com/Rakib7298/MatrixWave/releases)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-34D399?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Rakib7298/MatrixWave/releases)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-8B5CF6?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![CI](https://github.com/Rakib7298/MatrixWave/actions/workflows/matrix-ci.yml/badge.svg)](https://github.com/Rakib7298/MatrixWave/actions/workflows/matrix-ci.yml)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-38BDF8?style=for-the-badge)](LICENSE)

*A native Android all-in-one media player built with Kotlin, Jetpack Compose, Material 3, and Media3 ExoPlayer — designed around a Midnight Crystal Liquid Glass interface with real-time backdrop refraction, offline-first local playback, synced lyrics, local video management, and live IPTV streaming.*

[Download Latest Release](https://github.com/Rakib7298/MatrixWave/releases/latest) · [Changelog](docs/CHANGELOG_MATRIX.md) · [Build & Install](docs/BUILD_AND_INSTALL.md) · [Report a Bug](https://github.com/Rakib7298/MatrixWave/issues/new?template=bug_report.yml)

</div>

---

## ✨ Key Features

### 🎵 Local & Hybrid Online Music
- **Offline-First Local Mode:** Automatically indexes device audio folders, artists, albums, and **Local Genres** (`MediaStore`) with a 1-tap toggle between **Offline Local** and **Hybrid Online** (YouTube Music) modes.
- **Unambiguous Source Badges:** Every track clearly displays whether it is `Local`, `Downloaded`, `Cached`, or `Online`.
- **Playlist Portability:** Safe, validated **M3U / M3U8 / PLS** playlist import & export via Android Storage Access Framework (SAF).
- **Multi-Provider Synced Lyrics:** Word-by-word and line-synced lyrics across Better Lyrics, LRCLIB, SimpMusic, YouLyPlus, KuGou, Musixmatch, and Paxsenix.
- **Audio Engine & DSP:** Built-in **85 Hz Low-Shelf DSP Bass Boost** with soft-knee headroom limiter, parametric equalizer, speed & pitch controls, gapless playback, crossfade, and **10 real-time PCM Audio Visualizer styles** (`Neon Bars`, `Mirror Wave`, `Radial Halo`, `Crystal Wave`, `Liquid Orb`, `Matrix Dots`, `Freq Rings`, `Spectrum Arc`, `Aurora Ribbons`, `Dual VU`) powered by an in-process 256-point Radix-2 FFT with zero microphone permission required.

### 🎬 Crystal Liquid Glass Video Menu
- **Persistent Floating Glass Header:** Always-visible capsule top bar with instant search, 2-column Grid / List layout switch, and quick import menu.
- **Live Video Dashboard:** Real-time animated statistics cards (**Local Videos**, **IPTV Channels**, **Folders**) backed directly by MediaStore and Room.
- **Continue Watching Carousel:** Automatic playback resume from your last saved timestamp with progress indicators and a full `See all` manager (auto-hides completed videos).
- **Responsive Video Library:** Adaptive 2-column grid / list with LRU-cached real thumbnails, resolution (`4K`/`1080p`/`720p`) & duration badges, Favorites, Android Share, File Information dialog, Folder browser & hide/restore, Duplicate detector, and custom local video playlists.
- **Cinema Video Player:** Edge-to-edge full-screen Media3 player with Picture-in-Picture (PiP), swipe gestures (brightness, volume, seek, ±10s double-tap), orientation lock, audio/subtitle track selector, and external **SRT / VTT / ASS / SSA** subtitle loading with millisecond sync offset.

### 📺 Live IPTV Dashboard & Streaming
- **Dedicated IPTV Hub:** Persistent floating glass header, live statistics (**Channels**, **Live Now**, **Categories**), and a floating bottom action capsule (**Add M3U**, **Favorites**, **History**, **Parental Control**).
- **Live Now & Dynamic Categories:** Landscape live channel preview cards, dynamic 2-column category cards built automatically from imported playlists with real channel counts & preview logos, and local **Recommended Channels** based on actual watch frequency, favorites, and verified stream health.
- **Permanent Playlist Storage & Smart Sync:** Isolated Room database (`video_iptv.db`, WAL mode) supporting **M3U**, **M3U8**, **PLS**, remote URLs, local files, and **GitHub / GitLab repository discovery** with live import preview and WorkManager periodic auto-sync that preserves favorites and never wipes channels on temporary network failures.
- **Real Stream Health Monitoring:** Bounded real HTTP reachability/connect-time probing and ExoPlayer observed resolution/codec/bitrate telemetry (zero fabricated stats).
- **Favorites & Parental Control:** Circular favorites dock with persistent custom ordering (`Manage`), playback history sheet, and **PIN-protected Parental Control** (SHA-256 hashed PIN + configurable blocked categories).

### 🎨 Design System & Theme Presets
- **Super Crystal Liquid Glass:** Powered by hardware-accelerated backdrop blur & lens refraction with automatic low-RAM / reduced-motion graceful degradation.
- **4 Built-In Theme Presets:** `Dynamic Album Art` (default), `Midnight Neon`, `Aqua Liquid Glass`, and `Classic Obsidian` — supporting both **Dark Mode** and **Light Mode**.

### 🔐 Security & Account Architecture
- **Hardware-Backed Encryption:** Session credentials are encrypted with **Android Keystore (AES-256-GCM)** via `SecureCredentialVault` with zero credential logging.
- **Fast Google Sign-In:** Official AndroidX Credential Manager (`GetSignInWithGoogleOption`) chained smoothly into YouTube Music library linking, with slow-network cancel/fallback and live in-process account switching (no process restarts that interrupt playback).
- **Cache-First Account Screen:** Instant revisit rendering, lazy per-tab loading, incremental `Load More` pagination, and safe sign-out that never touches local music, videos, or IPTV playlists.

---

## 🏗️ Project Architecture

| Module / Package | Responsibility |
|---|---|
| `app/` (`com.beatwave.music`) | Main Jetpack Compose UI, Media3 `MusicService`, Room databases (`song.db` & isolated `video_iptv.db`), Hilt DI, WorkManager sync |
| `app/.../ui/component/VideoIptvGlassComponents.kt` | Reusable Crystal Liquid Glass Video & IPTV design system tokens and cards |
| `app/.../ui/screens/video/` | `VideoHomeScreen`, `IptvMenuScreen`, `IptvPlaylistScreens`, `IptvChannelDetailsSheet`, `MatrixVideoPlayerScreen`, `VideoHubViewModel` |
| `app/.../video/` | Local MediaStore scanner & LRU thumbnail loader, M3U/M3U8/PLS parser, GitHub/GitLab sync engine, HTTP stream health monitor |
| `app/.../auth/` | `SecureCredentialVault` (Keystore AES-GCM), `AuthSessionManager`, `GoogleOneTapAuthHelper`, `AccountLibraryCache` |
| `app/.../playback/audio/` | `MatrixVisualizerAudioProcessor` (256-pt FFT PCM tap) & `MatrixBassBoostProcessor` (85 Hz Low-Shelf Biquad DSP) |
| `innertube/` | Standalone YouTube Music InnerTube API client |
| `betterlyrics/`, `lrclib/`, `simpmusic/`, `youlyplus/`, `kugou/`, `musixmatchlyrics/`, `paxsenixlyrics/` | Scoped synced lyrics providers |
| `spotify/`, `lastfm/`, `kizzy/`, `shazamkit/`, `canvas/`, `applecanvas/` | Optional integrations & visual/recognition modules |

---

## 📦 Installation

1. Open the [**Latest Release**](https://github.com/Rakib7298/MatrixWave/releases/latest) page.
2. Download **`MatrixWave-v1.0.7-arm64-gms-release.apk`** (recommended for modern ARM64 Android 8.0+ phones; includes Google Sign-In & Cast).
   - *FOSS (Play-Services-free) universal debug builds are also published in [GitHub Actions](https://github.com/Rakib7298/MatrixWave/actions/workflows/matrix-ci.yml).*
3. Install the APK on your Android device (allow *Install unknown apps* if prompted).
4. All official releases are signed with Matrix Wave's persistent release key so future versions update cleanly in place without data loss.

---

## 🛠️ Building from Source

### Prerequisites
- **JDK 21** (Temurin / OpenJDK 21)
- **Android SDK:** `compileSdk = 37`, `targetSdk = 36`, `minSdk = 26`, `NDK 27.0.12077973`
- **Gradle Wrapper:** `./gradlew`

### Commands
```bash
# Run Matrix Wave unit test suite
./gradlew :app:testUniversalFossDebugUnitTest --no-configuration-cache

# Run Android Lint
./gradlew :app:lintUniversalFossDebug --no-configuration-cache

# Build Universal FOSS Debug APK
./gradlew :app:assembleUniversalFossDebug --no-configuration-cache

# Build Arm64 GMS Release APK
./gradlew :app:assembleArm64GmsRelease --no-configuration-cache
```

For CI/CD secrets (`KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`, `GOOGLE_WEB_CLIENT_ID`), Google OAuth setup, and known limitations, see:
- 📖 [Build & Install Guide](docs/BUILD_AND_INSTALL.md)
- 🔐 [Authentication & Google Sign-In Setup](docs/AUTH_AND_GOOGLE_SIGNIN.md)
- 📋 [Full Matrix Wave Changelog](docs/CHANGELOG_MATRIX.md)

---

## ⚖️ License & Open-Source Attribution

**Matrix Wave** is free and open-source software licensed under the **GNU General Public License v3.0** ([LICENSE](LICENSE)).

Matrix Wave is an independent personal derivative built upon the GPL-3.0 open-source lineage of [BeatWave](https://github.com/vortexapps67/BeatWave), [vivi-music](https://github.com/vivizzz007/vivi-music), InnerTune/OuterTune, and [Kyant0/backdrop](https://github.com/Kyant0/backdrop). Full upstream credits and third-party license notices are documented in [docs/THIRD_PARTY_NOTICES.md](docs/THIRD_PARTY_NOTICES.md).

> **Disclaimer:** Matrix Wave is a client-only open-source media player and is not affiliated with Google, YouTube, Spotify, or any IPTV/streaming content provider. Users are responsible for ensuring they have the legal right to play any media or M3U playlists they import.
