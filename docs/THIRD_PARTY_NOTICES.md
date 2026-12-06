# Third-Party Notices & Open-Source Attribution

**Matrix Wave** is a personal GPL-3.0 derivative forked from **BeatWave** (`https://github.com/vortexapps67/BeatWave`, baseline commit `fb72e637`).

In accordance with the **GNU General Public License v3.0** (`LICENSE`), all upstream copyright notices, attribution, and license terms are preserved intact.

---

## Upstream Project Lineage
1. **BeatWave** — by Vortex Apps (`https://github.com/vortexapps67/BeatWave`) — Licensed under GPL-3.0.
2. **CONVX** (`https://github.com/cosmictaserdev-creator/Convx`) — upstream fork base of BeatWave (GPL-3.0).
3. **vivi-music** — by Vividh P Ashokan (`https://github.com/vivizzz007/vivi-music`) — Apple Music V17 player UI and core architecture (GPL-3.0).
4. **InnerTune / OuterTune** lineage — foundational Room database, Media3 playback service, and InnerTube client structure (GPL-3.0).

---

## Vendored & Bundled Open-Source Components
- **Kyant0/backdrop** (`https://github.com/Kyant0/backdrop`) — Source-included real-time backdrop blur and lens refraction library powering Liquid Glass surfaces (`app/src/main/kotlin/com/beatwave/music/ui/component/backdrop/`).
- **Better Lyrics** (`https://github.com/better-lyrics/better-lyrics`) — Word-by-word synced lyrics provider (`:betterlyrics`).
- **SimpMusic** (`https://github.com/maxrave-dev/SimpMusic`) — Synced lyrics integration (`:simpmusic`).
- **YouLyPlus** (`https://github.com/ibratabian17/YouLyPlus`) — Lyrics styling and provider (`:youlyplus`).
- **Monochrome** (`https://github.com/monochrome-music/monochrome`) — Animated canvas inspiration.
- **LrcLib** (`:lrclib`), **KuGou** (`:kugou`), **Paxsenix** (`:paxsenixlyrics`), **Musixmatch** (`:musixmatchlyrics`) — Lyrics provider integrations.
- **NewPipeExtractor** (`com.github.TeamNewPipe:NewPipeExtractor`, GPL-3.0) — Stream extraction utilities (`:innertube`).
- **KizzyRPC** (`:kizzy`) — Discord Rich Presence gateway client.

---

## Major Library Dependencies (see `gradle/libs.versions.toml`)
- **AndroidX Jetpack Compose, Material3, Room, DataStore, Lifecycle, WorkManager, Navigation, Credentials (`androidx.credentials`), Media3 / ExoPlayer** — Apache License 2.0.
- **Google Identity Services (`com.google.android.libraries.identity.googleid`)** — Apache License 2.0.
- **Dagger / Hilt** — Apache License 2.0.
- **Coil 3** — Apache License 2.0.
- **Ktor Client & OkHttp** — Apache License 2.0.
- **MaterialKolor** — MIT License.
- **Lottie Compose** — Apache License 2.0.
- **Compose Reorderable** (`sh.calvin.reorderable`) — Apache License 2.0.
- **Jsoup** — MIT License.
- **uCrop** — Apache License 2.0.
- **Timber** — Apache License 2.0.
- **Kuromoji IPADIC** & **TinyPinyin** — Apache License 2.0.
- **Protocol Buffers (protobuf-javalite / kotlin-lite)** — BSD-3-Clause.
- **QuickJS-kt** — Apache License 2.0.

---

## Disclaimer
Matrix Wave is an independent, non-commercial personal fork. It is not affiliated with, endorsed by, or sponsored by YouTube, Google LLC, Spotify, Apple, or any third-party streaming service. Unofficial online catalog/lyrics endpoints may change or stop working at any time without notice.
