# 🤝 Contributing to Matrix Wave

Thank you for your interest in contributing to **Matrix Wave**!

## 🛠️ Project Layout

Matrix Wave is a Gradle multi-module Android project built with **Kotlin**, **Jetpack Compose**, **Material 3**, and **Media3**:

- **`app/`** — Main application module (`applicationId = com.matrixwave.music`, `namespace = com.beatwave.music`).
  - `ui/component/VideoIptvGlassComponents.kt` & `MatrixGlassComponents.kt` — Crystal Liquid Glass design system components.
  - `ui/screens/video/` — Redesigned Video Menu, IPTV Dashboard, Playlist Manager, and Cinema Player.
  - `video/` — MediaStore video scanner, LRU thumbnail cache, M3U/M3U8/PLS parser, GitHub/GitLab sync engine, and Room database (`video_iptv.db`).
  - `auth/` — Keystore AES-GCM `SecureCredentialVault`, `AuthSessionManager`, `GoogleOneTapAuthHelper`, and `AccountLibraryCache`.
  - `playback/audio/` — Real-time PCM 10-style FFT Visualizer & 85 Hz DSP Bass Boost processors.
- **`innertube/`** — Standalone YouTube Music InnerTube API client.
- **Provider modules** (`betterlyrics`, `lrclib`, `simpmusic`, `youlyplus`, `kugou`, `musixmatchlyrics`, `paxsenixlyrics`, `spotify`, `lastfm`, `kizzy`, `shazamkit`, `canvas`, `applecanvas`).

## 🖥️ Building & Testing

- **JDK 21** and **Android SDK 37** (`minSdk = 26`).
- Run Matrix Wave's strict unit test suite before submitting changes:
  ```bash
  ./gradlew :app:testUniversalFossDebugUnitTest --no-configuration-cache
  ```
- See [docs/BUILD_AND_INSTALL.md](../docs/BUILD_AND_INSTALL.md) for full build and CI instructions.

## 🌿 Pull Requests & Guidelines

1. Keep PRs focused and scoped to a single feature or fix.
2. Never commit keystores, passwords, `.env`, or `local.properties`.
3. Never introduce fake/mock telemetry or placeholder buttons; connect UI controls to real Room/MediaStore/ViewModel state.
4. Include screenshots or recordings for UI changes, and test both Dark and Light themes where applicable.

## 🐞 Reporting Bugs

Open an [issue](https://github.com/Rakib7298/MatrixWave/issues) with reproduction steps, Matrix Wave version, Android version, and logs/screenshots.
