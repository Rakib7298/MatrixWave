package com.beatwave.music.vivimusic.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatrixAutoUpdateEngineTest {

    @Test
    fun `extractBuildNumberFromTag and extractSemanticVersion handle release and CI tags`() {
        assertEquals(56, MatrixAutoUpdateEngine.extractBuildNumberFromTag("v1.2.0-r56"))
        assertEquals(108, MatrixAutoUpdateEngine.extractBuildNumberFromTag("nightly-r108"))
        assertEquals(7, MatrixAutoUpdateEngine.extractBuildNumberFromTag("v1.3.0-b7"))
        assertEquals(0, MatrixAutoUpdateEngine.extractBuildNumberFromTag("v1.2.0"))

        assertEquals("1.2.0", MatrixAutoUpdateEngine.extractSemanticVersion("v1.2.0-r56"))
        assertEquals("1.3.1", MatrixAutoUpdateEngine.extractSemanticVersion("v1.3.1"))
    }

    @Test
    fun `isRemoteUpdateNewer detects both semver bumps and git push CI build increments`() {
        // Semver bump
        assertTrue(
            MatrixAutoUpdateEngine.isRemoteUpdateNewer(
                remoteTag = "v1.3.0-r60",
                remoteBuildNumber = 60,
                remoteCommitSha = "abcdef123456",
                currentVersion = "1.2.0",
                currentBuildNumber = 55,
                currentCommitSha = "111111111111",
            ),
        )

        // Same semver, higher CI run number from a new git push
        assertTrue(
            MatrixAutoUpdateEngine.isRemoteUpdateNewer(
                remoteTag = "v1.2.0-r56",
                remoteBuildNumber = 56,
                remoteCommitSha = "abcdef123456",
                currentVersion = "1.2.0",
                currentBuildNumber = 55,
                currentCommitSha = "111111111111",
            ),
        )

        // Exact same build number -> not newer
        assertFalse(
            MatrixAutoUpdateEngine.isRemoteUpdateNewer(
                remoteTag = "v1.2.0-r56",
                remoteBuildNumber = 56,
                remoteCommitSha = "abcdef123456",
                currentVersion = "1.2.0",
                currentBuildNumber = 56,
                currentCommitSha = "999999999999",
            ),
        )

        // Exact same commit SHA -> never re-prompt
        assertFalse(
            MatrixAutoUpdateEngine.isRemoteUpdateNewer(
                remoteTag = "v1.2.0-r57",
                remoteBuildNumber = 57,
                remoteCommitSha = "1bea6dcdf96f",
                currentVersion = "1.2.0",
                currentBuildNumber = 0,
                currentCommitSha = "1bea6dcdf96f",
            ),
        )

        // Older release -> never prompt
        assertFalse(
            MatrixAutoUpdateEngine.isRemoteUpdateNewer(
                remoteTag = "v1.1.0",
                remoteBuildNumber = 0,
                remoteCommitSha = "",
                currentVersion = "1.2.0",
                currentBuildNumber = 55,
                currentCommitSha = "1bea6dcdf96f",
            ),
        )
    }

    @Test
    fun `selectBestApkAsset prefers matching arm64 GMS release APK`() {
        val assets = listOf(
            GitHubReleaseAsset("update-manifest.json", "https://example.com/manifest.json", 1200L),
            GitHubReleaseAsset("MatrixWavePlayer-v1.2.0-universal-foss-debug.apk", "https://example.com/debug.apk", 60_000_000L),
            GitHubReleaseAsset("MatrixWavePlayer-v1.2.0-r56-arm64-gms-release.apk", "https://example.com/release.apk", 50_150_000L),
        )
        val picked = MatrixAutoUpdateEngine.selectBestApkAsset(assets, deviceArch = "arm64", isGms = true)
        assertNotNull(picked)
        assertEquals("MatrixWavePlayer-v1.2.0-r56-arm64-gms-release.apk", picked!!.name)
    }

    @Test
    fun `parseBestReleaseFromJson selects newest release and extracts SHA-256 and changelog`() {
        val sampleJson = """
            [
              {
                "tag_name": "v1.1.0",
                "name": "Old Release",
                "draft": false,
                "published_at": "2026-12-07T14:00:00Z",
                "body": "- Old change",
                "html_url": "https://github.com/Rakib7298/MatrixWave/releases/tag/v1.1.0",
                "assets": [
                  { "name": "MatrixWave-v1.1.0-arm64-gms-release.apk", "size": 44000000, "browser_download_url": "https://github.com/old.apk" }
                ]
              },
              {
                "tag_name": "v1.2.0-r57",
                "name": "Matrix Wave v1.2.0 (Build #57)",
                "draft": false,
                "published_at": "2026-12-26T18:00:00Z",
                "body": "### What's New\n- feat(updater): add premium orbital wave auto-updater\n- fix(crash): prevent ConcurrentHashMap NPE\n\nSHA-256: `0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef`",
                "html_url": "https://github.com/Rakib7298/MatrixWave/releases/tag/v1.2.0-r57",
                "assets": [
                  { "name": "MatrixWavePlayer-v1.2.0-r57-arm64-gms-release.apk", "size": 50200000, "browser_download_url": "https://github.com/new.apk" }
                ]
              }
            ]
        """.trimIndent()

        val release = MatrixAutoUpdateEngine.parseBestReleaseFromJson(
            releasesJson = sampleJson,
            currentVersion = "1.2.0",
            currentBuildNumber = 55,
            currentCommitSha = "111111111111",
            deviceArch = "arm64",
            isGms = true,
        )

        assertNotNull(release)
        assertEquals("v1.2.0-r57", release!!.tag)
        assertEquals(57, release.buildNumber)
        assertTrue(release.isAvailable)
        assertEquals("https://github.com/new.apk", release.apkUrl)
        assertEquals("0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef", release.apkSha256)
        assertTrue(release.changelog.any { it.title == "New Features" })
        assertTrue(release.changelog.any { it.title == "Fixes & Stability" })
    }
}
