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
3. Download built APKs directly to your device:
   ```bash
   gh run download <RUN_ID> -R Rakib7298/MatrixWave -D ~/projects/BeatWave-MatrixPlayer/dist
   ```
4. Install via Android file manager or `adb install -r <path-to-apk>`.

---

## 5. Release Signing (Optional)
Never commit keystores or passwords. Supply via local `local.properties` (gitignored) or GitHub Secrets:
- `STORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`
- Keystore path: `app/keystore/release.keystore`
