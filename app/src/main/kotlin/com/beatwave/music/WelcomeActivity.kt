/**
 * Matrix Wave (BeatWave Derivative) (C) 2026
 * Licensed under GPL-3.0 | Preserves upstream BeatWave attribution
 */

package com.beatwave.music

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.lifecycleScope
import com.beatwave.music.constants.DefaultLocalOnlyMode
import com.beatwave.music.constants.IsFirstRunKey
import com.beatwave.music.constants.LocalOnlyModeKey
import com.beatwave.music.constants.MatrixThemePresetKey
import com.beatwave.music.ui.component.MatrixGlassCard
import com.beatwave.music.ui.theme.LocalMatrixPalette
import com.beatwave.music.ui.theme.MatrixPaletteTokens
import com.beatwave.music.ui.theme.MatrixThemePreset
import com.beatwave.music.ui.theme.rememberBrandFontFamily
import com.beatwave.music.ui.theme.vivimusicTheme
import com.beatwave.music.utils.dataStore
import com.beatwave.music.utils.get
import com.beatwave.music.utils.rememberPreference
import kotlinx.coroutines.launch

/**
 * Clean, minimalistic post-install Matrix Wave start screen styled in
 * Matrix Wave's Super Crystal Liquid Glass aesthetic.
 */
class WelcomeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        runCatching { installSplashScreen() }
        super.onCreate(savedInstanceState)

        val isFirstRun = runCatching { dataStore.get(IsFirstRunKey, true) }.getOrDefault(false)
        val forceShow = intent.getBooleanExtra("FORCE_SHOW", false)

        if (!isFirstRun && !forceShow) {
            finishOnboarding()
            return
        }

        enableEdgeToEdge()
        setContent {
            CompositionLocalProvider(
                LocalPlayerAwareWindowInsets provides WindowInsets.systemBars,
            ) {
                vivimusicTheme(darkTheme = true, pureBlack = false) {
                    MatrixWelcomeScreen(
                        onFinished = {
                            lifecycleScope.launch {
                                runCatching { dataStore.edit { it[IsFirstRunKey] = false } }
                                if (forceShow) {
                                    finish()
                                } else {
                                    finishOnboarding()
                                }
                            }
                        },
                    )
                }
            }
        }
    }

    private fun finishOnboarding() {
        runCatching {
            startActivity(Intent(this, MainActivity::class.java))
            @Suppress("DEPRECATION")
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        }
        finish()
    }
}

@Composable
private fun MatrixWelcomeScreen(
    onFinished: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalMatrixPalette.current
    val pagerState = rememberPagerState(pageCount = { 3 })

    var localOnlyMode by rememberPreference(LocalOnlyModeKey, DefaultLocalOnlyMode)
    var presetName by rememberPreference(
        MatrixThemePresetKey,
        defaultValue = MatrixThemePreset.DYNAMIC_ALBUM_ART.name,
    )
    val selectedPreset = remember(presetName) { MatrixThemePreset.fromNameOrDefault(presetName) }

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var hasNotificationPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED,
        )
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> hasAudioPermission = granted }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> hasNotificationPermission = granted }

    val bgTop by animateColorAsState(palette.backgroundBase, tween(400), label = "welcomeBgTop")
    val bgBottom by animateColorAsState(palette.surfaceDeep, tween(400), label = "welcomeBgBottom")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom, palette.backgroundBase))),
    ) {
        // Subtle Matrix Wave ambient glow orbs
        Box(
            modifier = Modifier
                .size(320.dp)
                .align(Alignment.TopEnd)
                .background(
                    Brush.radialGradient(
                        listOf(palette.secondaryAccent.copy(alpha = 0.18f), Color.Transparent),
                    ),
                    CircleShape,
                ),
        )
        Box(
            modifier = Modifier
                .size(340.dp)
                .align(Alignment.BottomStart)
                .background(
                    Brush.radialGradient(
                        listOf(palette.primaryAccent.copy(alpha = 0.20f), Color.Transparent),
                    ),
                    CircleShape,
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Minimal top bar with Skip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "MATRIX WAVE",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = rememberBrandFontFamily(),
                        letterSpacing = 2.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = Color.White.copy(alpha = 0.72f),
                )
                if (pagerState.currentPage < 2) {
                    TextButton(onClick = onFinished) {
                        Text(
                            text = "Skip",
                            color = Color.White.copy(alpha = 0.72f),
                        )
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { page ->
                when (page) {
                    0 -> WelcomeHeroStep()
                    1 -> WelcomePermissionsStep(
                        hasAudioPermission = hasAudioPermission,
                        hasNotificationPermission = hasNotificationPermission,
                        onGrantAudio = { audioPermLauncher.launch(audioPermission) },
                        onGrantNotifications = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                    )
                    else -> WelcomePersonalizeStep(
                        localOnlyMode = localOnlyMode,
                        onLocalOnlyChange = { localOnlyMode = it },
                        selectedPreset = selectedPreset,
                        onSelectPreset = { presetName = it.name },
                    )
                }
            }

            // Minimal page dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 18.dp),
            ) {
                repeat(3) { idx ->
                    val active = pagerState.currentPage == idx
                    val width by animateDpAsState(
                        targetValue = if (active) 24.dp else 7.dp,
                        animationSpec = tween(250),
                        label = "dotWidth",
                    )
                    Box(
                        modifier = Modifier
                            .height(7.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(
                                if (active) palette.secondaryAccent else Color.White.copy(alpha = 0.24f),
                            ),
                    )
                }
            }

            // Clean primary action pill
            Button(
                onClick = {
                    if (pagerState.currentPage < 2) {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    } else {
                        onFinished()
                    }
                },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primaryAccent,
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
            ) {
                Text(
                    text = when (pagerState.currentPage) {
                        0 -> "Get Started"
                        1 -> "Continue"
                        else -> "Enter Matrix Wave"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun WelcomeHeroStep() {
    val palette = LocalMatrixPalette.current
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(164.dp)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                palette.primaryAccent.copy(alpha = 0.34f),
                                palette.secondaryAccent.copy(alpha = 0.14f),
                                Color.Transparent,
                            ),
                        ),
                        CircleShape,
                    ),
            )
            Image(
                painter = painterResource(R.drawable.beatwave_logo),
                contentDescription = "Matrix Wave Icon",
                modifier = Modifier
                    .size(112.dp)
                    .clip(RoundedCornerShape(28.dp)),
                contentScale = ContentScale.Fit,
            )
        }

        Spacer(Modifier.height(32.dp))

        Text(
            text = "Matrix Wave",
            style = MaterialTheme.typography.displaySmall.copy(
                fontFamily = rememberBrandFontFamily(),
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
            ),
            color = Color.White,
        )

        Spacer(Modifier.height(10.dp))

        Text(
            text = "Super Crystal Liquid Glass audio player crafted for effortless offline listening, live PCM visualizers, and pure sound.",
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White.copy(alpha = 0.72f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        )

        Spacer(Modifier.height(28.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MinimalGlassPill("Local First")
            MinimalGlassPill("10 Visualizers")
            MinimalGlassPill("DSP Bass")
        }
    }
}

@Composable
private fun WelcomePermissionsStep(
    hasAudioPermission: Boolean,
    hasNotificationPermission: Boolean,
    onGrantAudio: () -> Unit,
    onGrantNotifications: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Your Library, Ready",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Grant access so Matrix Wave can index on-device audio and show playback controls.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.70f),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))

        PermissionGlassRow(
            icon = Icons.Rounded.Folder,
            title = "Local Audio Access",
            subtitle = "Scan songs, albums, artists, genres & folders offline",
            granted = hasAudioPermission,
            onClick = onGrantAudio,
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Spacer(Modifier.height(12.dp))
            PermissionGlassRow(
                icon = Icons.Rounded.Notifications,
                title = "Playback Notifications",
                subtitle = "Lock-screen & notification media controls",
                granted = hasNotificationPermission,
                onClick = onGrantNotifications,
            )
        }
    }
}

@Composable
private fun WelcomePersonalizeStep(
    localOnlyMode: Boolean,
    onLocalOnlyChange: (Boolean) -> Unit,
    selectedPreset: MatrixThemePreset,
    onSelectPreset: (MatrixThemePreset) -> Unit,
) {
    val palette = LocalMatrixPalette.current
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Tailor Matrix Wave",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Pick your starting playback mode and crystal glass theme. You can switch anytime.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.70f),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(22.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ModeChoiceCard(
                icon = Icons.Rounded.CloudOff,
                title = "Offline Local",
                subtitle = "Device library first",
                selected = localOnlyMode,
                onClick = { onLocalOnlyChange(true) },
                modifier = Modifier.weight(1f),
            )
            ModeChoiceCard(
                icon = Icons.Rounded.CloudQueue,
                title = "Hybrid Online",
                subtitle = "Local + streaming",
                selected = !localOnlyMode,
                onClick = { onLocalOnlyChange(false) },
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(18.dp))

        val presets = listOf(
            MatrixThemePreset.DYNAMIC_ALBUM_ART,
            MatrixThemePreset.MIDNIGHT_NEON,
            MatrixThemePreset.AQUA_LIQUID_GLASS,
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            presets.forEach { preset ->
                val active = preset == selectedPreset
                val preview = MatrixPaletteTokens.paletteFor(preset, MatrixPaletteTokens.ElectricPurple)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = preview.surfaceCard.copy(alpha = if (active) 0.92f else 0.56f),
                    border = BorderStroke(
                        width = if (active) 1.5.dp else 1.dp,
                        color = if (active) palette.secondaryAccent else Color.White.copy(alpha = 0.14f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectPreset(preset) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(preview.primaryAccent, preview.secondaryAccent)),
                                ),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            )
                            Text(
                                text = preset.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.68f),
                                maxLines = 1,
                            )
                        }
                        if (active) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Selected",
                                tint = palette.secondaryAccent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MinimalGlassPill(text: String) {
    val palette = LocalMatrixPalette.current
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = palette.surfaceElevated.copy(alpha = 0.58f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.88f),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun PermissionGlassRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalMatrixPalette.current
    MatrixGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !granted, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(palette.primaryAccent.copy(alpha = 0.18f))
                    .border(1.dp, palette.glassRimHighlight.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.secondaryAccent,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.68f),
                )
            }
            if (granted) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Granted",
                    tint = Color(0xFF34D399),
                )
            } else {
                Text(
                    text = "Allow",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.secondaryAccent,
                )
            }
        }
    }
}

@Composable
private fun ModeChoiceCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMatrixPalette.current
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = palette.surfaceCard.copy(alpha = if (selected) 0.90f else 0.52f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) palette.secondaryAccent else Color.White.copy(alpha = 0.14f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) palette.secondaryAccent else Color.White.copy(alpha = 0.72f),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.66f),
            )
        }
    }
}
