/**
 * Matrix Wave Player — Premium GitHub Auto-Update Screen & Updater Preferences (C) 2026
 * Licensed under GPL-3.0 | Built atop BeatWave / ViviMusic updater
 */

package com.beatwave.music.vivimusic.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import com.beatwave.music.BuildConfig
import com.beatwave.music.ui.component.LocalAppBackdrop
import com.beatwave.music.ui.component.MatrixUpdateBottomGlassPanel
import com.beatwave.music.ui.component.backdrop.backdrops.layerBackdrop
import com.beatwave.music.ui.component.backdrop.backdrops.rememberLayerBackdrop
import com.beatwave.music.ui.theme.rememberGlobalAccentColors
import com.beatwave.music.vivimusic.updater.downloadmanager.DownloadNotificationManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.regex.Pattern

data class ChangelogSection(val title: String, val items: List<String>)

sealed class ViviUpdateStatus {
    object Idle : ViviUpdateStatus()
    object Checking : ViviUpdateStatus()
    data class Available(
        val version: String,
        val changelog: List<ChangelogSection>,
        val size: String,
        val releaseDate: String,
        val description: String?,
        val imageUrl: String?,
        val apkUrl: String?,
    ) : ViviUpdateStatus()

    data class NoUpdate(val version: String) : ViviUpdateStatus()
    data class Error(val message: String) : ViviUpdateStatus()
}

/**
 * Full-screen Matrix Wave GitHub Auto-Update Screen featuring an app-theme atmospheric canvas
 * and a docked Apple-grade Bottom Liquid Glass Update Panel with centered Matrix Wave orbital
 * wave meter, internal-style wave download button, and complete OTA update diagrams.
 */
@Composable
fun UpdateScreen(navController: NavHostController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val telemetry by MatrixAutoUpdateCoordinator.telemetry.collectAsState()

    var releaseInfo by remember { mutableStateOf<MatrixUpdateReleaseInfo?>(null) }
    var isChecking by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var lastChecked by remember { mutableStateOf(getLastCheckedTime(context)) }

    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val (globalAccent, _) = rememberGlobalAccentColors()
    val primaryAccent = if (globalAccent != Color.Unspecified) globalAccent else MaterialTheme.colorScheme.primary
    val secondaryAccent = MaterialTheme.colorScheme.secondary
    val baseBg = MaterialTheme.colorScheme.background
    val textPrimary = if (isDark) Color.White else Color(0xFF0F141F)
    val textSecondary = if (isDark) Color.White.copy(alpha = 0.70f) else Color(0xFF4C5566)

    val screenBackdrop = rememberLayerBackdrop(
        onDraw = remember(baseBg) {
            val bg = baseBg
            {
                drawRect(bg)
                drawContent()
            }
        },
    )

    fun runGitHubCheck() {
        if (isChecking && releaseInfo != null) return
        scope.launch {
            isChecking = true
            errorMessage = null
            MatrixAutoUpdateCoordinator.resetIfStaleFile()
            val result = MatrixAutoUpdateEngine.checkForGitHubUpdate(context)
            val nowFormatted = LocalDateTime.now().format(DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a"))
            saveLastCheckedTime(context, nowFormatted)
            lastChecked = nowFormatted
            result.onSuccess { info ->
                releaseInfo = info
                saveUpdateAvailableState(context, info?.isAvailable == true)
            }.onFailure { err ->
                errorMessage = err.localizedMessage ?: "Unable to reach GitHub right now"
            }
            isChecking = false
        }
    }

    LaunchedEffect(Unit) {
        DownloadNotificationManager.initialize(context)
        MatrixAutoUpdateCoordinator.resetIfStaleFile()
        runGitHubCheck()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Atmospheric app-theme backdrop captured by the bottom liquid glass update panel
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer()
                .layerBackdrop(screenBackdrop)
                .graphicsLayer()
                .background(
                    Brush.verticalGradient(
                        colors = if (isDark) {
                            listOf(
                                primaryAccent.copy(alpha = 0.24f),
                                secondaryAccent.copy(alpha = 0.10f),
                                baseBg,
                                Color(0xFF070910),
                            )
                        } else {
                            listOf(
                                primaryAccent.copy(alpha = 0.18f),
                                secondaryAccent.copy(alpha = 0.08f),
                                baseBg,
                                Color(0xFFEDF1FA),
                            )
                        },
                    ),
                ),
        ) {
            // Subtle top radial accent orb for rich liquid-glass refraction behind the panel
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                primaryAccent.copy(alpha = if (isDark) 0.28f else 0.16f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )

            // Top Glass Header & Current Installation Summary
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(if (isDark) Color.White.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.72f))
                            .border(
                                0.8.dp,
                                if (isDark) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.08f),
                                CircleShape,
                            )
                            .clickable { navController.navigateUp() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = textPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Matrix Wave OTA",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary,
                        )
                        Text(
                            text = if (lastChecked.isNotBlank()) "Synced $lastChecked" else "GitHub Auto-Update",
                            fontSize = 11.sp,
                            color = textSecondary,
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(if (isDark) Color.White.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.72f))
                                .border(
                                    0.8.dp,
                                    if (isDark) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.08f),
                                    CircleShape,
                                )
                                .clickable(enabled = !isChecking && !telemetry.isDownloading) { runGitHubCheck() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Check Updates",
                                tint = primaryAccent,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(if (isDark) Color.White.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.72f))
                                .border(
                                    0.8.dp,
                                    if (isDark) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.08f),
                                    CircleShape,
                                )
                                .clickable {
                                    val url = releaseInfo?.htmlUrl
                                        ?: "https://github.com/${MatrixAutoUpdateEngine.GITHUB_OWNER}/${MatrixAutoUpdateEngine.GITHUB_REPO}/releases"
                                    runCatching {
                                        ContextCompat.startActivity(
                                            context,
                                            Intent(Intent.ACTION_VIEW, Uri.parse(url)),
                                            null,
                                        )
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = "Open GitHub Releases",
                                tint = textPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFFB7185).copy(alpha = 0.16f))
                            .border(0.8.dp, Color(0xFFFB7185).copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = errorMessage!!,
                            fontSize = 12.sp,
                            color = Color(0xFFFB7185),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Docked App-Theme Bottom-Style Liquid Glass Update Panel sampling `screenBackdrop`
        CompositionLocalProvider(LocalAppBackdrop provides screenBackdrop) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(top = 74.dp)
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                MatrixUpdateBottomGlassPanel(
                    release = releaseInfo,
                    telemetry = telemetry,
                    isChecking = isChecking,
                    showFullScreenButton = false,
                    onDownloadClick = {
                        releaseInfo?.let { info ->
                            MatrixAutoUpdateCoordinator.startDownload(context, info)
                        }
                    },
                    onCancelDownload = {
                        MatrixAutoUpdateCoordinator.cancelDownload(context)
                    },
                    onInstallClick = {
                        telemetry.downloadedFilePath?.let { path ->
                            MatrixAutoUpdateCoordinator.launchInstaller(context, path)
                        }
                    },
                    onCheckAgain = { runGitHubCheck() },
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth(),
                )
            }
        }
    }
}

// ============================================================================
// SharedPreferences helpers (Auto-Update & Notifications default ON!)
// ============================================================================
const val PREFS_NAME = "settings"
const val KEY_AUTO_UPDATE_CHECK = "auto_update_check"
const val KEY_LAST_CHECKED_TIME = "last_checked_time"
const val KEY_BETA_UPDATES = "beta_updates"
const val KEY_UPDATE_AVAILABLE = "update_available"
const val KEY_UPDATE_NOTIFICATIONS = "update_notifications"

fun getUpdateAvailableState(context: Context): Boolean {
    val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return sharedPrefs.getBoolean(KEY_UPDATE_AVAILABLE, false)
}

fun saveUpdateAvailableState(context: Context, available: Boolean) {
    val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    sharedPrefs.edit().putBoolean(KEY_UPDATE_AVAILABLE, available).apply()
}

fun getAutoUpdateCheckSetting(context: Context): Boolean {
    val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    // Default ON so users are automatically notified & prompted whenever a new update is pushed to GitHub
    return sharedPrefs.getBoolean(KEY_AUTO_UPDATE_CHECK, true)
}

fun saveAutoUpdateCheckSetting(context: Context, enabled: Boolean) {
    val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    sharedPrefs.edit().putBoolean(KEY_AUTO_UPDATE_CHECK, enabled).apply()
}

fun getUpdateNotificationsSetting(context: Context): Boolean {
    val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return sharedPrefs.getBoolean(KEY_UPDATE_NOTIFICATIONS, true)
}

fun saveUpdateNotificationsSetting(context: Context, enabled: Boolean) {
    val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    sharedPrefs.edit().putBoolean(KEY_UPDATE_NOTIFICATIONS, enabled).apply()
}

fun saveLastCheckedTime(context: Context, timestamp: String) {
    val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    sharedPrefs.edit().putString(KEY_LAST_CHECKED_TIME, timestamp).apply()
}

fun getLastCheckedTime(context: Context): String {
    val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return sharedPrefs.getString(KEY_LAST_CHECKED_TIME, "") ?: ""
}

fun getBetaUpdatesSetting(context: Context): Boolean {
    val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return sharedPrefs.getBoolean(KEY_BETA_UPDATES, false)
}

fun saveBetaUpdatesSetting(context: Context, enabled: Boolean) {
    val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    sharedPrefs.edit().putBoolean(KEY_BETA_UPDATES, enabled).apply()
}

// Robust version comparison: returns true if latestVersion > currentVersion
fun isNewerVersion(latestVersion: String, currentVersion: String): Boolean {
    val cmp = MatrixAutoUpdateEngine.compareSemanticVersions(latestVersion, currentVersion)
    if (cmp != 0) return cmp > 0
    val latestBuild = MatrixAutoUpdateEngine.extractBuildNumberFromTag(latestVersion)
    val currentBuild = MatrixAutoUpdateEngine.extractBuildNumberFromTag(currentVersion)
    if (latestBuild > 0 && latestBuild != currentBuild) return latestBuild > currentBuild
    val latestIsBeta = latestVersion.startsWith("b")
    val currentIsBeta = currentVersion.startsWith("b")
    return currentIsBeta && !latestIsBeta
}

// Legacy callback bridge backed by MatrixAutoUpdateEngine for full backwards compatibility
suspend fun checkForUpdate(
    context: Context,
    onSuccess: (tag: String, isAvailable: Boolean, changelog: List<ChangelogSection>, size: String, date: String, description: String?, imageUrl: String?, apkUrl: String?) -> Unit,
    onError: () -> Unit,
) {
    val result = MatrixAutoUpdateEngine.checkForGitHubUpdate(context)
    result.onSuccess { info ->
        withContext(Dispatchers.Main) {
            if (info != null && info.isAvailable) {
                onSuccess(
                    info.tag,
                    true,
                    info.changelog,
                    info.sizeLabel.removeSuffix(" MB"),
                    info.releaseDate,
                    info.description,
                    null,
                    info.apkUrl,
                )
            } else {
                onSuccess(BuildConfig.VERSION_NAME, false, emptyList(), "", "", null, null, null)
            }
        }
    }.onFailure { err ->
        Timber.tag("UpdateCheck").e(err, "Error checking for updates")
        withContext(Dispatchers.Main) { onError() }
    }
}

fun String.extractUrls(): List<Pair<IntRange, String>> {
    val urlPattern = Pattern.compile(
        "(?:^|[\\s])((https?://|www\\.|pic\\.)[\\w-]+(\\.[\\w-]+)+([/?].*)?)"
    )
    val matcher = urlPattern.matcher(this)
    val urlList = mutableListOf<Pair<IntRange, String>>()

    while (matcher.find()) {
        val url = matcher.group(1)?.trim() ?: continue
        val range = IntRange(matcher.start(1), matcher.end(1) - 1)
        val fullUrl = if (url.startsWith("http")) url else "https://$url"
        urlList.add(range to fullUrl)
    }

    return urlList
}
