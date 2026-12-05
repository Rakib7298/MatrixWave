# Matrix Wave — Video, IPTV & Streaming Module Audit (`VIDEO_IPTV_AUDIT.md`)

- **Audit Date:** 2026-12-05
- **Repository:** `/data/user/0/ai.antigem/files/home/projects/BeatWave-MatrixPlayer` (branch `matrix-player`)
- **Base Version:** Matrix Wave `1.0.1` (`com.matrixwave.music`, Media3 `1.7.1`, Room `2.8.4`, Compose `1.10.2`, Hilt `2.59.1`, WorkManager `2.10.0`)

## 1. Existing Architecture Findings
- **Navigation:** `Screens.kt` defines bottom bar destinations (`Home`, `Songs` [local-only], `Search`, `Library`, plus `Settings` in the floating glass tab bar in `MainActivity.kt:929-944`). Previously, Video had only a temporary AssistChip inside `LibraryScreen.kt` routing to `"matrix_video"`.
- **Media Engine:** AndroidX Media3 `1.7.1` (`media3-exoplayer`, `media3-hls`, `media3-ui`, `media3-okhttp`, `media3-session`) is already integrated and supports local files, HTTP(S) progressive streams, HLS (`.m3u8`), embedded/external subtitles, and multi-track audio/text selection.
- **Database:** `MusicDatabase` (`song.db`, Room v37 with 37 migrations) stores the audio library. To protect all existing music records and avoid risky migration conflicts, Video & IPTV persistence will use a dedicated, indexed Room database `VideoIptvDatabase` (`video_iptv.db`) provided via Hilt in `AppModule.kt`.
- **Manifest & Permissions:** `READ_MEDIA_AUDIO` and `READ_EXTERNAL_STORAGE` (maxSdk 32) exist, while `READ_MEDIA_VIDEO` (API 33+) and Picture-in-Picture (`supportsPictureInPicture="true"`, `configChanges`) are missing and will be added cleanly.
- **Existing Video Files:** `ui/screens/video/MatrixSubtitleParser.kt` (SRT/VTT/ASS/SSA parser, unit-tested) and `ui/screens/video/MatrixVideoPlayerScreen.kt` (isolated prototype). `MatrixSubtitleParser.kt` will be preserved and integrated into the redesigned reference-inspired unified Local Video & IPTV Player.

## 2. Protection Guarantees
- Zero destructive edits to `MusicService.kt`, `MusicDatabase.kt`, `LocalAudioScanner.kt`, audio equalizers, visualizers, lyrics providers, or music playlists.
- Music playback pauses gracefully via AudioFocus when a video or IPTV stream starts, and switching between Music and Video tabs never drops the active audio queue.
