# Matrix Wave — Build & Installation Guide (`BUILD_AND_INSTALL.md`)

Matrix Wave is a GPL-3.0 personal derivative of [BeatWave](https://github.com/vortexapps67/BeatWave).

---

## 1. Prerequisites (Desktop / CI Build)
- **JDK:** Java 21 (Temurin / OpenJDK 21)
- **Android SDK:** `compileSdk = 37`, `targetSdk = 36`, `minSdk = 26`, `ndkVersion = 27.0.12077973`
- **Gradle:** Wrapper `9.4.1` (`./gradlew`)

> **Mobile / Termux Note:** Building this 19-module AGP 9.2 + Protobuf + Jetpack Compose project directly on ARM64 Android/Termux is not recommended because `protoc` and standard AGP host tools target x86_64 and Gradle + Kotlin daemon request high JVM heap (`6 GB + 6 GB`). Use the reproducible GitHub Actions workflow below instead.

---

## 2. Configurable Identity Properties
You can override the app name or package ID at build time without editing Kotlin source:

```bash
./gradlew :app:assembleUniversalFossDebug \
  -PMATRIX_APP_NAME="Matrix Wave" \
  -PMATRIX_APP_ID="com.matrixwave.music"
```

Defaults:
- `MATRIX_APP_NAME`: `Matrix Wave`
- `MATRIX_APP_ID`: `com.matrixwave.music` (debug builds add `.debug`)

---

## 3. Running Unit Tests & Building APKs

```bash
chmod +x gradlew

# 1. Run unit tests
./gradlew :app:testUniversalFossDebugUnitTest --no-configuration-cache --console=plain

# 2. Build Universal FOSS Debug APK (installable on any Android 8.0+ phone)
./gradlew :app:assembleUniversalFossDebug --no-configuration-cache --console=plain

# 3. Build Arm64 GMS Release APK (optimized for modern ARM64 phones, includes Cast support)
./gradlew :app:assembleArm64GmsRelease --no-configuration-cache --console=plain
```

### APK Output Paths
- Debug Universal FOSS: `app/build/outputs/apk/universalFoss/debug/`
- Release Arm64 GMS: `app/build/outputs/apk/arm64Gms/release/`

---

## 4. Reproducible GitHub Actions CI/CD Build (Recommended from Phone/Termux)
Workflow file: `.github/workflows/matrix-ci.yml`

1. Push commits to `matrix-player` (or trigger manually via `gh workflow run matrix-ci.yml --ref matrix-player`).
2. Watch status: `gh run watch -R Rakib7298/MatrixWave`
3. Download built APKs and reports directly to your device:
   ```bash
   gh run download <RUN_ID> -R Rakib7298/MatrixWave -n matrix-wave-arm64-gms-release -D ~/matrixwave-builds/latest
   ```
   Available CI artifacts:
   - `matrix-wave-arm64-gms-release` — Signed Arm64 GMS Release APK (includes Google One-Tap & Cast)
   - `matrix-wave-universal-foss-debug` — Universal FOSS Debug APK (Play-Services-free)
   - `matrix-wave-unit-tests` — JUnit HTML/XML test reports
   - `matrix-wave-lint-report` — Android Lint HTML/XML report (`lintUniversalFossDebug`)
4. Install via Android file manager or `adb install -r <path-to-apk>`.

---

## 5. Release Signing & Google One-Tap Secrets
Never commit keystores or passwords. Supply via local `local.properties` (gitignored) or GitHub Actions Repository Secrets:
- `KEYSTORE_BASE64` — Single-line base64 of `release.keystore` (decoded by CI to `app/keystore/release.keystore`)
- `STORE_PASSWORD` — Keystore password
- `KEY_ALIAS` — Signing key alias
- `KEY_PASSWORD` — Signing key password
- `GOOGLE_WEB_CLIENT_ID` — Public Google OAuth 2.0 Web Client ID (`...apps.googleusercontent.com`) for native Android One-Tap Sign-In (GMS builds)

---

## 6. Known Limitations
- **Two-step Google + YouTube Music sign-in:** Google Credential Manager One-Tap provides the verified Google identity only (Google does not issue YouTube Music session cookies via One-Tap). Matrix Wave chains One-Tap directly into a YouTube Music connect step so playlists, albums, and artists sync cleanly.
- **FOSS flavor:** Intentionally excludes Google Play Services (`credentials-play-services-auth`, Cast), so FOSS builds use the direct Google / YouTube Music web sign-in flow.
- **Upstream test drift:** Pre-existing upstream `TransitionSelectorTest` drift is reported in the full test report artifact without gating Matrix Wave's own strict unit test suite (10 test classes).
- **Local Termux builds:** Full Gradle builds must run on x86_64 Linux/macOS/Windows or GitHub Actions CI rather than on-device ARM64 Termux.
