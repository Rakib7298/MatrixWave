/**
 * Matrix Wave Player — GitHub Auto-Update Engine & Live Download Telemetry Coordinator (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.vivimusic.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.beatwave.music.BuildConfig
import com.beatwave.music.vivimusic.updater.downloadmanager.UpdateDownloadWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class GitHubReleaseAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long,
)

data class MatrixUpdateReleaseInfo(
    val tag: String,
    val versionName: String,
    val buildNumber: Int,
    val commitSha: String,
    val releaseDate: String,
    val sizeBytes: Long,
    val sizeLabel: String,
    val apkUrl: String,
    val apkSha256: String?,
    val architecture: String,
    val channelLabel: String,
    val description: String?,
    val changelog: List<ChangelogSection>,
    val htmlUrl: String,
    val isAvailable: Boolean,
)

enum class UpdatePipelineStage {
    GITHUB_SYNC,
    DOWNLOADING,
    VERIFYING,
    READY_TO_INSTALL,
    ERROR,
}

data class UpdateDownloadTelemetry(
    val activeTag: String? = null,
    val stage: UpdatePipelineStage = UpdatePipelineStage.GITHUB_SYNC,
    val progress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val etaSeconds: Long = -1L,
    val speedHistoryMbps: List<Float> = emptyList(),
    val downloadedFilePath: String? = null,
    val sha256Verified: Boolean = false,
    val errorMessage: String? = null,
) {
    val isDownloading: Boolean
        get() = stage == UpdatePipelineStage.DOWNLOADING || stage == UpdatePipelineStage.VERIFYING

    val isReadyToInstall: Boolean
        get() = stage == UpdatePipelineStage.READY_TO_INSTALL && !downloadedFilePath.isNullOrBlank()
}

/**
 * Pure, unit-testable GitHub auto-update parser, comparator, asset selector, and changelog categorizer.
 */
object MatrixAutoUpdateEngine {

    const val GITHUB_OWNER = "Rakib7298"
    const val GITHUB_REPO = "MatrixWave"
    const val RELEASES_API_URL = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases?per_page=10"
    const val WORKFLOW_RUNS_API_URL =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/actions/workflows/matrix-ci.yml/runs?status=success&per_page=3"

    private const val PREFS_DISMISSED_TAG = "dismissed_update_tag"
    private const val PREFS_DISMISSED_AT = "dismissed_update_at"

    private val BUILD_NUMBER_REGEX = Regex("(?:[-+_.]?(?:r|b|build))(\\d+)$", RegexOption.IGNORE_CASE)
    private val SEMVER_REGEX = Regex("(\\d+(?:\\.\\d+){1,3})")
    private val SHA256_REGEX = Regex("SHA-?256\\s*[:=]\\s*`?([a-fA-F0-9]{64})`?", RegexOption.IGNORE_CASE)

    /** Extracts a CI build number from tags such as `v1.2.0-r56`, `nightly-r56`, `v1.2.0-b56`. */
    fun extractBuildNumberFromTag(tag: String): Int {
        val trimmed = tag.trim()
        val match = BUILD_NUMBER_REGEX.find(trimmed)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    }

    /** Extracts the clean numeric semantic version (e.g., `v1.2.0-r56` -> `1.2.0`). */
    fun extractSemanticVersion(tag: String): String {
        val trimmed = tag.trim().removePrefix("v").removePrefix("V").removePrefix("b").removePrefix("B")
        return SEMVER_REGEX.find(trimmed)?.groupValues?.getOrNull(1) ?: trimmed.substringBefore('-')
    }

    /** Extracts an optional SHA-256 checksum embedded in GitHub release notes. */
    fun extractSha256FromNotes(notes: String?): String? {
        if (notes.isNullOrBlank()) return null
        return SHA256_REGEX.find(notes)?.groupValues?.getOrNull(1)?.lowercase(Locale.ROOT)
    }

    /**
     * Compares two semantic version strings (`1.2.1` vs `1.2.0`).
     * Returns > 0 if [a] > [b], < 0 if [a] < [b], 0 if equal.
     */
    fun compareSemanticVersions(a: String, b: String): Int {
        val partsA = extractSemanticVersion(a).split(".").map { it.toIntOrNull() ?: 0 }
        val partsB = extractSemanticVersion(b).split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val va = partsA.getOrElse(i) { 0 }
            val vb = partsB.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    /**
     * Determines whether a remote GitHub release/CI build is newer than the installed app.
     * Supports BOTH semantic version bumps (`1.2.1 > 1.2.0`) AND continuous git-push CI builds
     * (`v1.2.0-r57 > v1.2.0-r56`) while never nagging a user who already installed the exact
     * same commit or build number.
     */
    fun isRemoteUpdateNewer(
        remoteTag: String,
        remoteBuildNumber: Int,
        remoteCommitSha: String?,
        currentVersion: String = BuildConfig.VERSION_NAME,
        currentBuildNumber: Int = BuildConfig.NIGHTLY_RUN,
        currentCommitSha: String? = BuildConfig.BUILD_COMMIT_SHA,
    ): Boolean {
        val remoteNormalizedBuild = if (remoteBuildNumber > 0) remoteBuildNumber else extractBuildNumberFromTag(remoteTag)
        val cleanRemoteSha = remoteCommitSha?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val cleanCurrentSha = currentCommitSha?.trim()?.lowercase(Locale.ROOT).orEmpty()

        // Already running this exact git commit -> never prompt again
        if (cleanRemoteSha.length >= 7 && cleanCurrentSha.length >= 7) {
            val minPrefix = minOf(cleanRemoteSha.length, cleanCurrentSha.length, 12)
            if (cleanRemoteSha.take(minPrefix) == cleanCurrentSha.take(minPrefix)) {
                return false
            }
        }

        // Pure nightly tags (e.g. "nightly-r58") have no semver -> compare build numbers directly
        val isNightlyTag = remoteTag.trim().startsWith("nightly", ignoreCase = true)
        if (isNightlyTag) {
            return remoteNormalizedBuild > currentBuildNumber
        }

        val semCmp = compareSemanticVersions(remoteTag, currentVersion)
        if (semCmp > 0) return true
        if (semCmp < 0) return false

        // Same semantic version -> compare CI build number
        if (remoteNormalizedBuild > 0) {
            return remoteNormalizedBuild > currentBuildNumber
        }

        return false
    }

    /**
     * Picks the best downloadable `.apk` asset from a GitHub Release matching device architecture
     * and flavor (`gms` vs `foss`), falling back gracefully to universal or any `.apk`.
     */
    fun selectBestApkAsset(
        assets: List<GitHubReleaseAsset>,
        deviceArch: String = BuildConfig.ARCHITECTURE,
        isGms: Boolean = BuildConfig.CAST_AVAILABLE,
    ): GitHubReleaseAsset? {
        val apks = assets.filter { it.name.endsWith(".apk", ignoreCase = true) && it.downloadUrl.isNotBlank() }
        if (apks.isEmpty()) return null

        val flavorToken = if (isGms) "gms" else "foss"
        val archToken = deviceArch.lowercase(Locale.ROOT)

        return apks.maxByOrNull { asset ->
            val lower = asset.name.lowercase(Locale.ROOT)
            var score = 0
            if (lower.contains("release")) score += 40
            if (lower.contains(flavorToken)) score += 30
            if (archToken.isNotBlank() && lower.contains(archToken)) score += 25
            else if (lower.contains("arm64") && archToken == "universal") score += 10
            else if (lower.contains("universal")) score += 15
            if (lower.contains("debug") && !lower.contains("release")) score -= 20
            score
        }
    }

    /**
     * Categorizes raw commit messages or markdown bullet lines into clean premium sections
     * ("New Features", "Fixes & Stability", "Improvements") for the update sheet & screen.
     */
    fun categorizeChangelogLines(rawLines: List<String>): List<ChangelogSection> {
        val cleaned = rawLines
            .map { it.trim().removePrefix("-").removePrefix("*").removePrefix("•").trim() }
            .filter {
                it.isNotBlank() &&
                    !it.startsWith("#") &&
                    !it.startsWith("SHA-256", ignoreCase = true) &&
                    !it.startsWith("Automatic GitHub Release", ignoreCase = true)
            }
            .distinct()

        if (cleaned.isEmpty()) {
            return listOf(
                ChangelogSection(
                    title = "Release Highlights",
                    items = listOf("Performance improvements, UI refinements, and stability fixes."),
                ),
            )
        }

        val features = mutableListOf<String>()
        val fixes = mutableListOf<String>()
        val polish = mutableListOf<String>()

        for (line in cleaned) {
            val lower = line.lowercase(Locale.ROOT)
            when {
                lower.startsWith("feat") -> features.add(stripConventionalPrefix(line))
                lower.startsWith("fix") || lower.contains("crash") -> fixes.add(stripConventionalPrefix(line))
                else -> polish.add(stripConventionalPrefix(line))
            }
        }

        return buildList {
            if (features.isNotEmpty()) add(ChangelogSection("New Features", features))
            if (fixes.isNotEmpty()) add(ChangelogSection("Fixes & Stability", fixes))
            if (polish.isNotEmpty()) add(ChangelogSection("Improvements & Polish", polish))
        }
    }

    private fun stripConventionalPrefix(line: String): String {
        val stripped = line.replace(Regex("^(feat|fix|perf|refactor|chore|ui|style|docs)(\\([^)]*\\))?:\\s*", RegexOption.IGNORE_CASE), "")
        return stripped.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
    }

    fun formatSizeMb(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb)
        else String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return "0 KB/s"
        val kb = bytesPerSec / 1024.0
        return if (kb >= 1024.0) String.format(Locale.US, "%.2f MB/s", kb / 1024.0)
        else String.format(Locale.US, "%.0f KB/s", kb.coerceAtLeast(1.0))
    }

    fun formatEta(seconds: Long): String {
        if (seconds < 0L) return "Calculating…"
        return when {
            seconds < 60L -> "${seconds}s left"
            seconds < 3600L -> "${seconds / 60}m ${seconds % 60}s left"
            else -> "${seconds / 3600}h ${(seconds % 3600) / 60}m left"
        }
    }

    fun formatIsoDate(isoDate: String): String {
        if (isoDate.isBlank()) return ""
        return runCatching {
            val instant = Instant.parse(isoDate)
            val formatter = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.US)
                .withZone(ZoneId.systemDefault())
            formatter.format(instant)
        }.getOrDefault(isoDate)
    }

    /**
     * Parses the GitHub Releases JSON array into the best candidate [MatrixUpdateReleaseInfo]
     * (pure & unit-testable).
     */
    fun parseBestReleaseFromJson(
        releasesJson: String,
        currentVersion: String = BuildConfig.VERSION_NAME,
        currentBuildNumber: Int = BuildConfig.NIGHTLY_RUN,
        currentCommitSha: String? = BuildConfig.BUILD_COMMIT_SHA,
        deviceArch: String = BuildConfig.ARCHITECTURE,
        isGms: Boolean = BuildConfig.CAST_AVAILABLE,
    ): MatrixUpdateReleaseInfo? {
        val array = runCatching { JSONArray(releasesJson) }.getOrNull() ?: return null
        var best: MatrixUpdateReleaseInfo? = null

        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            if (obj.optBoolean("draft", false)) continue

            val tag = obj.optString("tag_name").trim()
            if (tag.isEmpty()) continue

            val assetsArray = obj.optJSONArray("assets") ?: JSONArray()
            val assets = buildList {
                for (j in 0 until assetsArray.length()) {
                    val a = assetsArray.optJSONObject(j) ?: continue
                    val name = a.optString("name")
                    val dlUrl = a.optString("browser_download_url")
                    val size = a.optLong("size", 0L)
                    if (name.isNotBlank() && dlUrl.isNotBlank()) {
                        add(GitHubReleaseAsset(name = name, downloadUrl = dlUrl, sizeBytes = size))
                    }
                }
            }

            val apkAsset = selectBestApkAsset(assets, deviceArch = deviceArch, isGms = isGms) ?: continue
            val buildNum = extractBuildNumberFromTag(tag)
            val versionName = extractSemanticVersion(tag)
            val body = obj.optString("body", "")
            val publishedAt = obj.optString("published_at", obj.optString("created_at", ""))
            val htmlUrl = obj.optString("html_url", "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/tag/$tag")
            val sha256 = extractSha256FromNotes(body)
            val targetCommit = obj.optString("target_commitish", "")
            val commitSha = Regex("`([0-9a-f]{7,40})`").find(body)?.groupValues?.getOrNull(1)
                ?: targetCommit.takeIf { it.matches(Regex("[0-9a-fA-F]{7,40}")) }.orEmpty()

            val isNewer = isRemoteUpdateNewer(
                remoteTag = tag,
                remoteBuildNumber = buildNum,
                remoteCommitSha = commitSha,
                currentVersion = currentVersion,
                currentBuildNumber = currentBuildNumber,
                currentCommitSha = currentCommitSha,
            )

            val candidate = MatrixUpdateReleaseInfo(
                tag = tag,
                versionName = versionName,
                buildNumber = buildNum,
                commitSha = commitSha,
                releaseDate = formatIsoDate(publishedAt),
                sizeBytes = apkAsset.sizeBytes,
                sizeLabel = formatSizeMb(apkAsset.sizeBytes),
                apkUrl = apkAsset.downloadUrl,
                apkSha256 = sha256,
                architecture = deviceArch,
                channelLabel = "GitHub Release",
                description = obj.optString("name").takeIf { it.isNotBlank() },
                changelog = categorizeChangelogLines(body.lines()),
                htmlUrl = htmlUrl,
                isAvailable = isNewer,
            )

            if (best == null || isCandidateHigher(candidate, best)) {
                best = candidate
            }
        }
        return best
    }

    private fun isCandidateHigher(a: MatrixUpdateReleaseInfo, b: MatrixUpdateReleaseInfo): Boolean {
        val semCmp = compareSemanticVersions(a.versionName, b.versionName)
        if (semCmp != 0) return semCmp > 0
        return a.buildNumber > b.buildNumber
    }

    /**
     * Checks GitHub for the latest update (primary: GitHub Releases + optional `update-manifest.json`;
     * fallback: latest successful `matrix-ci.yml` workflow run so even pushes before release propagation
     * are detected).
     */
    suspend fun checkForGitHubUpdate(context: Context): Result<MatrixUpdateReleaseInfo?> = withContext(Dispatchers.IO) {
        try {
            val releasesJson = fetchText(RELEASES_API_URL)
            var release = releasesJson?.let {
                parseBestReleaseFromJson(
                    releasesJson = it,
                    currentVersion = BuildConfig.VERSION_NAME,
                    currentBuildNumber = BuildConfig.NIGHTLY_RUN,
                    currentCommitSha = BuildConfig.BUILD_COMMIT_SHA,
                    deviceArch = BuildConfig.ARCHITECTURE,
                    isGms = BuildConfig.CAST_AVAILABLE,
                )
            }

            // Enrich with update-manifest.json if attached to the release
            if (release != null) {
                val manifestUrl = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/download/${release.tag}/update-manifest.json"
                fetchText(manifestUrl)?.let { manifestText ->
                    runCatching {
                        val m = JSONObject(manifestText)
                        val mBuild = m.optInt("buildNumber", release!!.buildNumber)
                        val mSha = m.optString("commitSha", release!!.commitSha)
                        val mApkSha = m.optString("apkSha256").takeIf { it.length == 64 }
                        val mHighlights = m.optJSONArray("highlights")?.let { arr ->
                            (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).takeIf { s -> s.isNotBlank() } }
                        }.orEmpty()
                        val updatedAvailable = isRemoteUpdateNewer(
                            remoteTag = release!!.tag,
                            remoteBuildNumber = mBuild,
                            remoteCommitSha = mSha,
                            currentVersion = BuildConfig.VERSION_NAME,
                            currentBuildNumber = BuildConfig.NIGHTLY_RUN,
                            currentCommitSha = BuildConfig.BUILD_COMMIT_SHA,
                        )
                        release = release!!.copy(
                            buildNumber = mBuild,
                            commitSha = mSha,
                            apkSha256 = mApkSha ?: release!!.apkSha256,
                            changelog = if (mHighlights.isNotEmpty()) categorizeChangelogLines(mHighlights) else release!!.changelog,
                            isAvailable = updatedAvailable,
                        )
                    }
                }
            }

            // Secondary fallback: if no newer Release exists yet, check latest successful CI workflow run
            if (release == null || !release!!.isAvailable) {
                val ciFallback = checkLatestWorkflowFallback()
                if (ciFallback != null && ciFallback.isAvailable) {
                    release = ciFallback
                }
            }

            Result.success(release)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Timber.tag("MatrixAutoUpdate").w(e, "GitHub update check failed")
            Result.failure(e)
        }
    }

    private fun checkLatestWorkflowFallback(): MatrixUpdateReleaseInfo? {
        val json = fetchText(WORKFLOW_RUNS_API_URL) ?: return null
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val runs = root.optJSONArray("workflow_runs") ?: return null
        if (runs.length() == 0) return null

        val run = runs.optJSONObject(0) ?: return null
        val runNumber = run.optInt("run_number", 0)
        val headSha = run.optString("head_sha", "").take(12)
        val branch = run.optString("head_branch", "matrix-player")
        val updatedAt = run.optString("updated_at", "")
        val headCommitMsg = run.optJSONObject("head_commit")?.optString("message").orEmpty()
        val tag = "v${BuildConfig.VERSION_NAME}-r$runNumber"

        val isNewer = isRemoteUpdateNewer(
            remoteTag = tag,
            remoteBuildNumber = runNumber,
            remoteCommitSha = headSha,
            currentVersion = BuildConfig.VERSION_NAME,
            currentBuildNumber = BuildConfig.NIGHTLY_RUN,
            currentCommitSha = BuildConfig.BUILD_COMMIT_SHA,
        )
        if (!isNewer) return null

        val artifactName = if (BuildConfig.CAST_AVAILABLE) {
            "matrix-wave-arm64-gms-release"
        } else {
            "matrix-wave-universal-foss-debug"
        }
        val downloadUrl = "https://nightly.link/$GITHUB_OWNER/$GITHUB_REPO/workflows/matrix-ci.yml/$branch/$artifactName.zip"

        return MatrixUpdateReleaseInfo(
            tag = tag,
            versionName = BuildConfig.VERSION_NAME,
            buildNumber = runNumber,
            commitSha = headSha,
            releaseDate = formatIsoDate(updatedAt),
            sizeBytes = 0L,
            sizeLabel = "",
            apkUrl = downloadUrl,
            apkSha256 = null,
            architecture = BuildConfig.ARCHITECTURE,
            channelLabel = "GitHub CI Build",
            description = "Latest automated build from $branch",
            changelog = categorizeChangelogLines(headCommitMsg.lines()),
            htmlUrl = run.optString("html_url", "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/actions"),
            isAvailable = true,
        )
    }

    private fun fetchText(urlString: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 12_000
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "MatrixWavePlayer/${BuildConfig.VERSION_NAME}")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    fun isTagDismissedRecently(context: Context, tag: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedTag = prefs.getString(PREFS_DISMISSED_TAG, null) ?: return false
        val savedAt = prefs.getLong(PREFS_DISMISSED_AT, 0L)
        val sixHoursMs = 6L * 60L * 60L * 1000L
        return savedTag == tag && (System.currentTimeMillis() - savedAt) < sixHoursMs
    }

    fun markTagDismissed(context: Context, tag: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(PREFS_DISMISSED_TAG, tag)
            .putLong(PREFS_DISMISSED_AT, System.currentTimeMillis())
            .apply()
    }
}

/**
 * Shared singleton coordinator bridging [UpdateDownloadWorker] and Compose UI
 * (`MatrixAutoUpdateBottomSheet` & `UpdateScreen`) with live 60fps wave telemetry.
 */
object MatrixAutoUpdateCoordinator {

    private const val UNIQUE_WORK_NAME = "update_download"
    private const val MAX_SPEED_SAMPLES = 28

    private val _telemetry = MutableStateFlow(UpdateDownloadTelemetry())
    val telemetry: StateFlow<UpdateDownloadTelemetry> = _telemetry.asStateFlow()

    fun startDownload(context: Context, release: MatrixUpdateReleaseInfo) {
        _telemetry.value = UpdateDownloadTelemetry(
            activeTag = release.tag,
            stage = UpdatePipelineStage.DOWNLOADING,
            progress = 0f,
            downloadedBytes = 0L,
            totalBytes = release.sizeBytes,
            speedBytesPerSec = 0L,
            etaSeconds = -1L,
            speedHistoryMbps = emptyList(),
            downloadedFilePath = null,
            sha256Verified = false,
            errorMessage = null,
        )

        val request = OneTimeWorkRequestBuilder<UpdateDownloadWorker>()
            .setInputData(
                workDataOf(
                    "apk_url" to release.apkUrl,
                    "version" to release.tag,
                    "file_size" to release.sizeLabel,
                    "expected_sha256" to (release.apkSha256 ?: ""),
                ),
            )
            .addTag(UNIQUE_WORK_NAME)
            .build()

        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancelDownload(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
        _telemetry.update {
            UpdateDownloadTelemetry(
                activeTag = it.activeTag,
                stage = UpdatePipelineStage.GITHUB_SYNC,
            )
        }
    }

    internal fun onProgress(
        tag: String,
        progress: Float,
        downloadedBytes: Long,
        totalBytes: Long,
        speedBytesPerSec: Long,
        etaSeconds: Long,
    ) {
        val mbps = (speedBytesPerSec.coerceAtLeast(0L) / (1024f * 1024f))
        _telemetry.update { prev ->
            val nextHistory = (prev.speedHistoryMbps + mbps).takeLast(MAX_SPEED_SAMPLES)
            prev.copy(
                activeTag = tag,
                stage = UpdatePipelineStage.DOWNLOADING,
                progress = progress.coerceIn(0f, 1f),
                downloadedBytes = downloadedBytes,
                totalBytes = totalBytes,
                speedBytesPerSec = speedBytesPerSec,
                etaSeconds = etaSeconds,
                speedHistoryMbps = nextHistory,
                errorMessage = null,
            )
        }
    }

    internal fun onVerifying(tag: String) {
        _telemetry.update { prev ->
            prev.copy(
                activeTag = tag,
                stage = UpdatePipelineStage.VERIFYING,
                progress = 1f,
            )
        }
    }

    internal fun onReady(tag: String, filePath: String, sha256Verified: Boolean) {
        _telemetry.update { prev ->
            prev.copy(
                activeTag = tag,
                stage = UpdatePipelineStage.READY_TO_INSTALL,
                progress = 1f,
                downloadedFilePath = filePath,
                sha256Verified = sha256Verified,
                etaSeconds = 0L,
                errorMessage = null,
            )
        }
    }

    internal fun onFailed(tag: String, message: String) {
        _telemetry.update { prev ->
            prev.copy(
                activeTag = tag,
                stage = UpdatePipelineStage.ERROR,
                errorMessage = message,
            )
        }
    }

    fun resetIfStaleFile() {
        val path = _telemetry.value.downloadedFilePath ?: return
        if (!File(path).exists()) {
            _telemetry.value = UpdateDownloadTelemetry()
        }
    }

    /** Launches Android's system package installer for the downloaded APK. */
    fun launchInstaller(context: Context, filePath: String): Boolean {
        val file = File(filePath)
        if (!file.exists() || file.length() <= 0L) {
            _telemetry.value = UpdateDownloadTelemetry(
                stage = UpdatePipelineStage.ERROR,
                errorMessage = "Downloaded update file is missing. Please download again.",
            )
            return false
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(permIntent)
            return false
        }

        val apkUri = FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ContextCompat.startActivity(context, installIntent, null)
        return true
    }
}
