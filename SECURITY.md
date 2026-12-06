# Security Policy

## Supported Versions

Only the latest **Matrix Wave** release on the `main` / `matrix-player` branch receives security updates. Please update to the latest build before reporting a vulnerability.

## Reporting a Vulnerability

Please **do not** open a public GitHub issue for security vulnerabilities.

Instead, report security issues privately through [GitHub Security Advisories](https://github.com/Rakib7298/MatrixWave/security/advisories/new).

Please include:
- A clear description of the vulnerability and potential impact.
- Minimal reproduction steps.
- The Matrix Wave version (Settings → About) and Android version tested.

## Security Practices in Matrix Wave
- Authentication cookies and session tokens are encrypted at rest using **Android Keystore (AES-256-GCM)** and are never written to logs.
- IPTV Parental Control PINs are stored as salted **SHA-256** hashes, never plaintext.
- Signing keystores, passwords, and API keys are never committed to this repository; CI injects them exclusively from GitHub Actions Secrets.

## Scope

This policy covers the Matrix Wave Android application and code in this repository. Issues in third-party services (YouTube Music, Google Play Services, Spotify, Last.fm, or external IPTV stream hosts) should be reported to their respective providers.
