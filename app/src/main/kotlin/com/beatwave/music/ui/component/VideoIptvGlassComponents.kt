/**
 * Matrix Wave — Crystal Liquid Glass Video & IPTV Design System Components (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.component

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.palette.graphics.Palette
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.beatwave.music.constants.AppBackgroundColorKey
import com.beatwave.music.constants.AppBarHeight
import com.beatwave.music.constants.AppTextColorKey
import com.beatwave.music.ui.theme.LocalAccentTextColor
import com.beatwave.music.ui.component.floatingtabbar.FloatingTabBar
import com.beatwave.music.ui.component.floatingtabbar.FloatingTabBarDefaults
import com.beatwave.music.ui.component.floatingtabbar.FloatingTabBarInlineBehavior
import com.beatwave.music.ui.component.floatingtabbar.LocalTabBarBackdropFrozen
import com.beatwave.music.ui.component.floatingtabbar.rememberFloatingTabBarScrollConnection
import com.beatwave.music.ui.component.shapes.ContinuousRoundedRectangle
import com.beatwave.music.ui.theme.LocalMatrixPalette
import com.beatwave.music.ui.theme.PlayerColorExtractor
import com.beatwave.music.ui.theme.rememberBrandFontFamily
import com.beatwave.music.ui.utils.Motion
import com.beatwave.music.utils.rememberPreference
import com.beatwave.music.video.data.ChannelHealthStates
import com.beatwave.music.video.data.IptvChannelEntity
import com.beatwave.music.video.data.VideoPlaybackHistoryEntity
import com.beatwave.music.video.local.LocalVideoItem
import com.beatwave.music.video.local.LocalVideoThumbnailLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

@Immutable
data class GlassThemeTokens(
    val isDark: Boolean,
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val glassTop: Color,
    val glassBottom: Color,
    val capsuleTop: Color,
    val capsuleBottom: Color,
    val rimLight: Color,
    val rimCyan: Color,
    val cyanAccent: Color,
    val aquaAccent: Color,
    val indigoAccent: Color,
    val mintAccent: Color,
    val pinkAccent: Color,
    val liveRed: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val pillSurface: Color,
)

@Composable
fun rememberGlassThemeTokens(): GlassThemeTokens {
    val palette = LocalMatrixPalette.current
    val scheme = MaterialTheme.colorScheme
    val (appBackgroundColorInt) = rememberPreference(AppBackgroundColorKey, 0)
    val baseBg = if (appBackgroundColorInt != 0) Color(appBackgroundColorInt) else scheme.background
    val isDark = baseBg.luminance() < 0.5f

    // Home-matched unified palette: deep obsidian/pure dark background, sleek neutral cards,
    // theme-driven primary accent (matching Home's globalAccent), and crisp hairline borders.
    return remember(palette, scheme, baseBg, isDark) {
        if (isDark) {
            val primaryAccent = scheme.primary
            GlassThemeTokens(
                isDark = true,
                bgTop = baseBg,
                bgMid = baseBg,
                bgBottom = baseBg,
                glassTop = Color(0xFF17181D),
                glassBottom = Color(0xFF121317),
                capsuleTop = Color(0xFF1A1B21).copy(alpha = 0.92f),
                capsuleBottom = Color(0xFF121318).copy(alpha = 0.96f),
                rimLight = Color.White.copy(alpha = 0.10f),
                rimCyan = Color.White.copy(alpha = 0.06f),
                cyanAccent = primaryAccent,
                aquaAccent = scheme.secondary,
                indigoAccent = Color(0xFF818CF8),
                mintAccent = Color(0xFF34D399),
                pinkAccent = Color(0xFFF472B6),
                liveRed = Color(0xFFEF4444),
                textPrimary = scheme.onSurface,
                textSecondary = Color(0xFF8E8E93),
                pillSurface = Color(0xFF1C1F27),
            )
        } else {
            GlassThemeTokens(
                isDark = false,
                bgTop = baseBg,
                bgMid = baseBg,
                bgBottom = baseBg,
                glassTop = Color.White,
                glassBottom = Color(0xFFF7F8FA),
                capsuleTop = Color.White.copy(alpha = 0.94f),
                capsuleBottom = Color(0xFFF3F4F6).copy(alpha = 0.96f),
                rimLight = Color.Black.copy(alpha = 0.08f),
                rimCyan = Color.Black.copy(alpha = 0.05f),
                cyanAccent = scheme.primary,
                aquaAccent = scheme.secondary,
                indigoAccent = Color(0xFF4F46E5),
                mintAccent = Color(0xFF059669),
                pinkAccent = Color(0xFFDB2777),
                liveRed = Color(0xFFDC2626),
                textPrimary = scheme.onSurface,
                textSecondary = Color(0xFF64748B),
                pillSurface = Color(0xFFEFF2F6),
            )
        }
    }
}

/** Smooth lightweight press scale feedback for glass surfaces. */
fun Modifier.glassPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f,
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glassPressScale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun CrystalGlassSurface(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(22.dp),
    borderWidth: Dp = 0.8.dp,
    highlighted: Boolean = false,
    accentGlow: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val tokens = rememberGlassThemeTokens()
    val glowColor = accentGlow ?: tokens.cyanAccent
    val borderBrush = Brush.linearGradient(
        colors = if (highlighted) {
            listOf(
                glowColor.copy(alpha = 0.65f),
                glowColor.copy(alpha = 0.28f),
                glowColor.copy(alpha = 0.50f),
            )
        } else {
            listOf(
                tokens.rimLight,
                tokens.rimCyan,
                tokens.rimLight.copy(alpha = 0.7f),
            )
        },
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(tokens.glassTop, tokens.glassBottom),
                ),
            )
            .border(width = borderWidth, brush = borderBrush, shape = shape),
        content = content,
    )
}

/** Shared dimension tokens ensuring every floating toolbar control has identical sizing & rhythm. */
object GlassToolbarTokens {
    val ButtonSize: Dp = 38.dp
    val IconSize: Dp = 19.dp
    val BorderWidth: Dp = 1.dp
    val ButtonSpacing: Dp = 8.dp
    val HorizontalPadding: Dp = 10.dp
    val VerticalPadding: Dp = 8.dp
}

/**
 * Home-Matched Floating Crystal Liquid Glass Top Bar for Video & IPTV Menus.
 * Directly reuses [MatrixHomeBrandWordmark] and [MatrixHomeTopBarScrim] from the
 * Home page top bar so typography, 5-stop status-bar scrim, spacing, glassmorphism,
 * blur/refraction, and floating scroll behavior remain 100% unified across Home,
 * Video, and IPTV subsections.
 */
@Composable
fun GlassTopBar(
    title: String,
    leadingIcon: ImageVector,
    isGridLayout: Boolean,
    isSearchActive: Boolean,
    onSearchClick: () -> Unit,
    onToggleLayoutClick: () -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
    onBackClick: (() -> Unit)? = null,
) {
    val tokens = rememberGlassThemeTokens()
    val glassConfig = LocalGlassEffectConfig.current
    val appBackdrop = LocalAppBackdrop.current
    val useGlass = glassConfig.isEnabledFor(GlassComponent.NAV_BAR) && isGlassAllowed() && appBackdrop != null
    val (appTextColorInt) = rememberPreference(AppTextColorKey, 0)
    val titleColor = if (appTextColorInt != 0) Color(appTextColorInt) else LocalAccentTextColor.current
    val accentColor = MaterialTheme.colorScheme.primary
    val actionClusterShape = ContinuousRoundedRectangle(percent = 50)

    Box(modifier = modifier.fillMaxWidth()) {
        // Identical full-bleed 5-stop vertical gradient scrim as Home TopAppBar, painted from y = 0 behind status bar
        MatrixHomeTopBarScrim(
            height = AppBarHeight * 1.9f,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .windowInsetsPadding(
                    WindowInsets.displayCutout.only(WindowInsetsSides.Start + WindowInsetsSides.End),
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (onBackClick != null) {
                GlassActionButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBackClick,
                    size = 38.dp,
                    iconSize = 19.dp,
                    tint = titleColor,
                )
            }

            // Reuses the exact Matrix Wave Player Home brand header + Video/IPTV subsection badge
            MatrixHomeBrandWordmark(
                sectionBadge = title,
                primaryTextColor = titleColor,
                accentColor = accentColor,
                showPlayerSuffix = false,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = if (onBackClick == null) 4.dp else 2.dp),
            )

            // Floating liquid-glass action pill matching Home's floating glass controls
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(actionClusterShape)
                    .then(
                        if (useGlass) {
                            Modifier.liquidGlass(
                                config = glassConfig,
                                shape = actionClusterShape,
                                highlightAlpha = 0.28f,
                                frozen = LocalTabBarBackdropFrozen.current,
                            )
                        } else {
                            Modifier.background(
                                if (tokens.isDark) Color.White.copy(alpha = 0.08f)
                                else Color.Black.copy(alpha = 0.05f),
                            )
                        },
                    )
                    .border(
                        width = 0.75.dp,
                        color = tokens.rimLight,
                        shape = actionClusterShape,
                    )
                    .padding(horizontal = 5.dp, vertical = 4.dp),
            ) {
                GlassActionButton(
                    icon = if (isSearchActive) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = if (isSearchActive) "Close Search" else "Search",
                    onClick = onSearchClick,
                    size = 34.dp,
                    iconSize = 18.dp,
                    highlighted = isSearchActive,
                    tint = if (isSearchActive) Color.White else titleColor,
                )
                GlassActionButton(
                    icon = if (isGridLayout) Icons.Rounded.GridView else Icons.Rounded.ViewAgenda,
                    contentDescription = "Switch Layout",
                    onClick = onToggleLayoutClick,
                    size = 34.dp,
                    iconSize = 18.dp,
                    tint = titleColor,
                )
                GlassActionButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = "Add or Import",
                    onClick = onAddClick,
                    size = 34.dp,
                    iconSize = 19.dp,
                    highlighted = false,
                    tint = titleColor,
                )
            }
        }
    }
}

/** Circular subtle Home-matched icon button with uniform sizing & press feedback. */
@Composable
fun GlassActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = GlassToolbarTokens.ButtonSize,
    iconSize: Dp = GlassToolbarTokens.IconSize,
    highlighted: Boolean = false,
    tint: Color? = null,
) {
    val tokens = rememberGlassThemeTokens()
    val interaction = remember { MutableInteractionSource() }
    val bgColor = when {
        highlighted -> tokens.cyanAccent
        tokens.isDark -> Color.White.copy(alpha = 0.08f)
        else -> Color.Black.copy(alpha = 0.06f)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .glassPressScale(interaction, 0.92f)
            .size(size)
            .clip(CircleShape)
            .background(bgColor)
            .border(
                width = 0.7.dp,
                color = if (highlighted) tokens.cyanAccent else tokens.rimLight,
                shape = CircleShape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint ?: if (highlighted && tokens.isDark) Color.White else tokens.textPrimary,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** Compact, equal-height Home-matched Bento statistic card for Video & IPTV dashboards. */
@Composable
fun GlassStatCard(
    icon: ImageVector,
    count: Int,
    label: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    subtitle: String? = null,
) {
    val tokens = rememberGlassThemeTokens()
    val interaction = remember { MutableInteractionSource() }
    val animatedCount by animateIntAsState(
        targetValue = count,
        animationSpec = tween(durationMillis = 360),
        label = "statCount",
    )

    CrystalGlassSurface(
        modifier = modifier
            .fillMaxHeight()
            .glassPressScale(interaction, 0.96f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        shape = RoundedCornerShape(20.dp),
        highlighted = selected,
        accentGlow = accentColor,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = if (tokens.isDark) 0.14f else 0.10f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Text(
                    text = animatedCount.toString(),
                    color = tokens.textPrimary,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
                // Home-matched mood-chip pill (selected = crisp white/primary pill like Home's "All"/"Play")
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = when {
                        selected && tokens.isDark -> Color.White
                        selected -> tokens.cyanAccent
                        else -> tokens.pillSurface
                    },
                    border = if (selected) null else BorderStroke(0.6.dp, tokens.rimLight),
                ) {
                    Text(
                        text = label,
                        color = when {
                            selected && tokens.isDark -> Color(0xFF0E1015)
                            selected -> Color.White
                            else -> tokens.textPrimary.copy(alpha = 0.9f)
                        },
                        fontSize = 10.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = tokens.textSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Home-matched Section Header ("Recently Played" style): crisp bold title + sleek pill button. */
@Composable
fun GlassSectionHeader(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    actionIcon: ImageVector? = null,
    showChevron: Boolean = false,
    onActionClick: (() -> Unit)? = null,
) {
    val tokens = rememberGlassThemeTokens()
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = title,
                color = tokens.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (actionLabel != null && onActionClick != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Surface(
                    onClick = onActionClick,
                    shape = RoundedCornerShape(999.dp),
                    color = tokens.pillSurface,
                    border = BorderStroke(0.7.dp, tokens.rimLight),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (actionIcon != null) {
                            Icon(
                                imageVector = actionIcon,
                                contentDescription = null,
                                tint = tokens.textPrimary.copy(alpha = 0.85f),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            text = actionLabel,
                            color = tokens.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                if (showChevron) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

/** Translucent glass search bar with live query editing and instant clear. */
@Composable
fun GlassSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val tokens = rememberGlassThemeTokens()
    CrystalGlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        highlighted = query.isNotEmpty(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = tokens.cyanAccent,
                modifier = Modifier.size(20.dp),
            )
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = tokens.textSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = tokens.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal,
                    ),
                    cursorBrush = SolidColor(tokens.cyanAccent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear search",
                    tint = tokens.textSecondary,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { onQueryChange("") },
                )
            }
        }
    }
}

/** Reusable real video thumbnail loader backed by Matrix Wave's 12 MB LRU IO cache. */
@Composable
fun CachedVideoThumbnail(
    uri: String,
    modifier: Modifier = Modifier,
    fallbackIcon: ImageVector = Icons.Rounded.VideoLibrary,
) {
    val context = LocalContext.current
    val tokens = rememberGlassThemeTokens()
    var bitmap by remember(uri) { mutableStateOf<Bitmap?>(LocalVideoThumbnailLoader.getCached(uri)) }

    LaunchedEffect(uri) {
        if (bitmap == null && uri.isNotBlank()) {
            bitmap = LocalVideoThumbnailLoader.load(context, uri, widthPx = 420, heightPx = 250)
        }
    }

    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(
                    Color(0xFF15161B),
                    Color(0xFF1E2027),
                ),
            ),
        ),
        contentAlignment = Alignment.Center,
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = fallbackIcon,
                contentDescription = null,
                tint = tokens.cyanAccent.copy(alpha = 0.55f),
                modifier = Modifier.size(30.dp),
            )
        }
    }
}

/** Continue Watching horizontal landscape card matching Reference Image A. */
@Composable
fun GlassContinueWatchingCard(
    item: VideoPlaybackHistoryEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = rememberGlassThemeTokens()
    val interaction = remember { MutableInteractionSource() }
    val progress = if (item.durationMs > 0L) {
        (item.positionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    CrystalGlassSurface(
        modifier = modifier
            .width(214.dp)
            .height(128.dp)
            .glassPressScale(interaction, 0.96f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        shape = RoundedCornerShape(18.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            CachedVideoThumbnail(
                uri = item.uri,
                modifier = Modifier.fillMaxSize(),
            )
            // Soft bottom glass scrim
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.08f),
                                Color.Transparent,
                                Color(0xFF0A0B0E).copy(alpha = 0.88f),
                            ),
                        ),
                    ),
            )
            // Centered translucent aqua Play badge
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                tokens.cyanAccent.copy(alpha = 0.78f),
                                tokens.aquaAccent.copy(alpha = 0.42f),
                            ),
                        ),
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.65f), CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Resume",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFF14151A).copy(alpha = 0.86f),
                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.16f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = tokens.cyanAccent,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = if (item.positionMs > 0L) {
                                    formatVideoDuration(item.positionMs)
                                } else {
                                    formatVideoDuration(item.durationMs)
                                },
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    Text(
                        text = item.title,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (progress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.22f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress)
                                .height(3.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(tokens.cyanAccent),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Premium Video Library Card (supports both 2-column Grid mode matching Reference Image A
 * and 1-column List mode when the Layout switch button in GlassTopBar is toggled).
 */
@Composable
fun GlassMediaCard(
    video: LocalVideoItem,
    isFavorite: Boolean,
    resumePositionMs: Long,
    isGridMode: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShare: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = rememberGlassThemeTokens()
    val interaction = remember { MutableInteractionSource() }
    val progress = if (video.durationMs > 0L && resumePositionMs > 0L) {
        (resumePositionMs.toFloat() / video.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    if (isGridMode) {
        CrystalGlassSurface(
            modifier = modifier
                .fillMaxWidth()
                .glassPressScale(interaction, 0.97f)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    role = Role.Button,
                    onClick = onPlay,
                ),
            shape = RoundedCornerShape(20.dp),
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.38f),
                ) {
                    CachedVideoThumbnail(
                        uri = video.uri,
                        modifier = Modifier.fillMaxSize(),
                    )
                    // Top & bottom subtle gradient for badge legibility
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.22f),
                                        Color.Transparent,
                                        Color(0xFF0A0B0E).copy(alpha = 0.84f),
                                    ),
                                ),
                            ),
                    )
                    // Resolution badge (top-left)
                    if (video.resolutionLabel.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = Color(0xFF14151A).copy(alpha = 0.82f),
                            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.18f)),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp),
                        ) {
                            Text(
                                text = video.resolutionLabel,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                    // Duration badge (bottom-left)
                    if (video.durationMs > 0L) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Black.copy(alpha = 0.62f),
                            border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.22f)),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(8.dp),
                        ) {
                            Text(
                                text = formatVideoDuration(video.durationMs),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (progress > 0f) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(3.dp)
                                .background(Color.White.copy(alpha = 0.18f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress)
                                    .height(3.dp)
                                    .background(tokens.cyanAccent),
                            )
                        }
                    }
                }

                // Frosted title + quick glass controls footer
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = video.title,
                        color = tokens.textPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share",
                            tint = tokens.textSecondary,
                            modifier = Modifier
                                .size(20.dp)
                                .clickable(onClick = onShare),
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isFavorite) tokens.cyanAccent.copy(alpha = 0.22f)
                                    else Color.Transparent,
                                )
                                .border(
                                    width = if (isFavorite) 1.dp else 0.dp,
                                    color = if (isFavorite) tokens.cyanAccent.copy(alpha = 0.65f) else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .clickable(onClick = onToggleFavorite),
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (isFavorite) tokens.pinkAccent else tokens.textSecondary,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "More options",
                            tint = tokens.textSecondary,
                            modifier = Modifier
                                .size(20.dp)
                                .clickable(onClick = onMoreClick),
                        )
                    }
                }
            }
        }
    } else {
        // List Mode Card
        CrystalGlassSurface(
            modifier = modifier
                .fillMaxWidth()
                .glassPressScale(interaction, 0.98f)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    role = Role.Button,
                    onClick = onPlay,
                ),
            shape = RoundedCornerShape(18.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(126.dp)
                        .height(74.dp)
                        .clip(RoundedCornerShape(12.dp)),
                ) {
                    CachedVideoThumbnail(
                        uri = video.uri,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (video.resolutionLabel.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF14151A).copy(alpha = 0.84f),
                            border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.16f)),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(5.dp),
                        ) {
                            Text(
                                text = video.resolutionLabel,
                                color = Color.White,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                    if (video.durationMs > 0L) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.Black.copy(alpha = 0.70f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(5.dp),
                        ) {
                            Text(
                                text = formatVideoDuration(video.durationMs),
                                color = Color.White,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                    if (progress > 0f) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth(progress)
                                .height(3.dp)
                                .background(tokens.cyanAccent),
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = video.title,
                        color = tokens.textPrimary,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${video.folderName} • ${formatFileSize(video.sizeBytes)}",
                        color = tokens.textSecondary,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (isFavorite) tokens.pinkAccent else tokens.textSecondary,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable(onClick = onToggleFavorite),
                    )
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = "More options",
                        tint = tokens.textSecondary,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable(onClick = onMoreClick),
                    )
                }
            }
        }
    }
}

/** Wide Landscape Live Now IPTV Channel Card matching Reference Image B. */
@Composable
fun GlassLiveChannelCard(
    channel: IptvChannelEntity,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onInspect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = rememberGlassThemeTokens()
    val interaction = remember { MutableInteractionSource() }
    val qualityLabel = channel.resolution?.takeIf { it.isNotBlank() }
        ?: if (channel.healthStatus == ChannelHealthStates.ONLINE) {
            channel.connectTimeMs?.let { "${it}ms" } ?: "ONLINE"
        } else {
            channel.groupTitle.take(12)
        }

    CrystalGlassSurface(
        modifier = modifier
            .width(228.dp)
            .height(142.dp)
            .glassPressScale(interaction, 0.96f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onPlay,
            ),
        shape = RoundedCornerShape(20.dp),
        highlighted = channel.healthStatus == ChannelHealthStates.ONLINE,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF181A20),
                            Color(0xFF1D2028),
                            Color(0xFF111216),
                        ),
                    ),
                ),
        ) {
            // Subtle large channel logo backdrop if available
            if (!channel.logoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = channel.logoUrl,
                    contentDescription = channel.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(72.dp)
                        .clip(RoundedCornerShape(16.dp)),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.LiveTv,
                    contentDescription = null,
                    tint = tokens.cyanAccent.copy(alpha = 0.28f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(56.dp),
                )
            }

            // Glass overlay gradient
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.25f),
                                Color.Transparent,
                                Color(0xFF0A0B0E).copy(alpha = 0.90f),
                            ),
                        ),
                    ),
            )

            // Top row: LIVE badge + Favorite button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = tokens.liveRed.copy(alpha = 0.88f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                        )
                        Text(
                            text = "LIVE",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.42f))
                        .clickable(onClick = onToggleFavorite),
                ) {
                    Icon(
                        imageVector = if (channel.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (channel.isFavorite) tokens.pinkAccent else Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            // Centered aqua Play circle
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                tokens.cyanAccent.copy(alpha = 0.82f),
                                tokens.aquaAccent.copy(alpha = 0.40f),
                            ),
                        ),
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.65f), CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play channel",
                    tint = Color.White,
                    modifier = Modifier.size(25.dp),
                )
            }

            // Bottom row: Channel name pill + real metadata badge + info button
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White.copy(alpha = 0.16f),
                    border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.28f)),
                    modifier = Modifier.weight(1f),
                ) {
                    val displayNum = channel.persistentNumber.takeIf { it > 0 } ?: channel.channelNumber
                    Text(
                        text = if (displayNum != null && displayNum > 0) "#$displayNum  ${channel.name}" else channel.name,
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF16181F).copy(alpha = 0.88f),
                    border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.18f)),
                    modifier = Modifier.clickable(onClick = onInspect),
                ) {
                    Text(
                        text = qualityLabel,
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

/**
 * Responsive Bento IPTV Channel Card.
 *
 * - In [isGridMode] (`true`): uses a dedicated vertical Bento card (`136.dp` uniform row height)
 *   where the logo + online indicator + Favorite/More buttons sit cleanly on the top row, leaving
 *   the FULL card width exclusively for the channel name (1–2 controlled lines) and category/quality
 *   footer — completely eliminating aggressive `"6..."` / `"3..."` truncation on 2-column mobile grids.
 * - In list / horizontal carousel mode (`isGridMode = false`): spacious full-width horizontal Bento
 *   row with aligned logo, 2-line channel title, metadata subtitle, and right-aligned actions.
 */
@Composable
fun GlassChannelCard(
    channel: IptvChannelEntity,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onInspect: () -> Unit,
    modifier: Modifier = Modifier,
    isGridMode: Boolean = false,
) {
    val tokens = rememberGlassThemeTokens()
    val interaction = remember { MutableInteractionSource() }
    val isOnline = channel.healthStatus == ChannelHealthStates.ONLINE
    val qualityTag = channel.resolution?.takeIf { it.isNotBlank() }
        ?: channel.connectTimeMs?.let { "${it}ms" }

    if (isGridMode) {
        CrystalGlassSurface(
            modifier = modifier
                .fillMaxWidth()
                .height(136.dp)
                .glassPressScale(interaction, 0.97f)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    role = Role.Button,
                    onClick = onPlay,
                ),
            shape = RoundedCornerShape(18.dp),
            highlighted = isOnline,
            accentGlow = if (isOnline) tokens.mintAccent else tokens.cyanAccent,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Top Row: Channel logo + Online status indicator + Favorite & More actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(modifier = Modifier.size(40.dp)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(11.dp))
                                .background(tokens.pillSurface)
                                .border(0.8.dp, tokens.rimCyan, RoundedCornerShape(11.dp)),
                        ) {
                            if (!channel.logoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = channel.logoUrl,
                                    contentDescription = channel.name,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(4.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.LiveTv,
                                    contentDescription = null,
                                    tint = tokens.cyanAccent,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        if (isOnline) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(tokens.mintAccent)
                                    .border(1.2.dp, tokens.bgMid, CircleShape),
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onToggleFavorite),
                        ) {
                            Icon(
                                imageVector = if (channel.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (channel.isFavorite) tokens.pinkAccent else tokens.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onInspect),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = "Channel details",
                                tint = tokens.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                // Middle: Dedicated FULL-WIDTH channel name container with persistent channel number
                val gridNum = channel.persistentNumber.takeIf { it > 0 } ?: channel.channelNumber
                Text(
                    text = if (gridNum != null && gridNum > 0) "#$gridNum  ${channel.name}" else channel.name,
                    color = tokens.textPrimary,
                    fontSize = 13.5.sp,
                    lineHeight = 17.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )

                // Bottom Row: Category label + optional real resolution/latency badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = channel.groupTitle.ifBlank { "IPTV" },
                        color = tokens.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (!qualityTag.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = (if (isOnline) tokens.mintAccent else tokens.cyanAccent).copy(alpha = 0.16f),
                            border = BorderStroke(
                                0.7.dp,
                                (if (isOnline) tokens.mintAccent else tokens.cyanAccent).copy(alpha = 0.42f),
                            ),
                        ) {
                            Text(
                                text = qualityTag,
                                color = if (isOnline) tokens.mintAccent else tokens.cyanAccent,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp),
                            )
                        }
                    }
                }
            }
        }
    } else {
        CrystalGlassSurface(
            modifier = modifier
                .glassPressScale(interaction, 0.97f)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    role = Role.Button,
                    onClick = onPlay,
                ),
            shape = RoundedCornerShape(18.dp),
            highlighted = isOnline,
            accentGlow = if (isOnline) tokens.mintAccent else tokens.cyanAccent,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(modifier = Modifier.size(46.dp)) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(12.dp))
                            .background(tokens.pillSurface)
                            .border(0.8.dp, tokens.rimCyan, RoundedCornerShape(12.dp)),
                    ) {
                        if (!channel.logoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = channel.logoUrl,
                                contentDescription = channel.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.LiveTv,
                                contentDescription = null,
                                tint = tokens.cyanAccent,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    if (isOnline) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(tokens.mintAccent)
                                .border(1.2.dp, tokens.bgMid, CircleShape),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    val listNum = channel.persistentNumber.takeIf { it > 0 } ?: channel.channelNumber
                    Text(
                        text = if (listNum != null && listNum > 0) "#$listNum  ${channel.name}" else channel.name,
                        color = tokens.textPrimary,
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val metaParts = listOfNotNull(
                        channel.groupTitle.takeIf { it.isNotBlank() },
                        channel.resolution?.takeIf { it.isNotBlank() },
                        channel.connectTimeMs?.let { "${it}ms" },
                    )
                    Text(
                        text = metaParts.joinToString(" • ").ifBlank { "IPTV Stream" },
                        color = tokens.textSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onToggleFavorite),
                    ) {
                        Icon(
                            imageVector = if (channel.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (channel.isFavorite) tokens.pinkAccent else tokens.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onInspect),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "Details",
                            tint = tokens.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Dynamic IPTV Category Card matching Reference Image B. */
@Composable
fun GlassCategoryCard(
    name: String,
    channelCount: Int,
    onlineCount: Int,
    previewLogos: List<String>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = rememberGlassThemeTokens()
    val interaction = remember { MutableInteractionSource() }
    val (icon, accent) = remember(name) { categoryIconAndColor(name) }

    CrystalGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .glassPressScale(interaction, 0.96f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        shape = RoundedCornerShape(20.dp),
        accentGlow = accent,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = if (tokens.isDark) 0.25f else 0.16f))
                        .border(0.9.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp)),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = name,
                        color = tokens.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "$channelCount ${if (channelCount == 1) "Channel" else "Channels"}",
                        color = tokens.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (previewLogos.isNotEmpty()) {
                        previewLogos.take(3).forEach { logo ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.90f))
                                    .border(0.8.dp, accent.copy(alpha = 0.50f), CircleShape),
                            ) {
                                AsyncImage(
                                    model = logo,
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(2.dp),
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = tokens.pillSurface,
                        ) {
                            Text(
                                text = "Browse",
                                color = tokens.textSecondary,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                if (onlineCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = tokens.mintAccent.copy(alpha = 0.18f),
                        border = BorderStroke(0.7.dp, tokens.mintAccent.copy(alpha = 0.50f)),
                    ) {
                        Text(
                            text = "$onlineCount live",
                            color = tokens.mintAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Immutable
data class GlassNavItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val selected: Boolean,
    val accentColor: Color? = null,
    val onClick: () -> Unit,
)

/**
 * Section-Aware Floating Liquid Glass Bottom Navigation matching Home's [AppFloatingNavBar]
 * 100%: uses the exact same [FloatingTabBar], [Modifier.liquidGlass], continuous superellipse
 * capsule, draggable refractive selection puck, live background color reflection, and detached
 * circular Search button on the right.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun GlassSectionBottomNav(
    items: List<GlassNavItem>,
    modifier: Modifier = Modifier,
) {
    val glassConfig = LocalGlassEffectConfig.current
    val appBackdrop = LocalAppBackdrop.current
    val useGlass = glassConfig.isEnabledFor(GlassComponent.NAV_BAR) && isGlassAllowed() && appBackdrop != null

    val (appBackgroundColorInt) = rememberPreference(AppBackgroundColorKey, 0)
    val (appTextColorInt) = rememberPreference(AppTextColorKey, 0)
    val backgroundColor = when {
        useGlass -> Color.Transparent
        appBackgroundColorInt != 0 -> Color(appBackgroundColorInt)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }

    val rawTabTextColor = if (appTextColorInt != 0) Color(appTextColorInt) else glassConfig.textColor
    val tabTextColor by animateColorAsState(
        targetValue = rawTabTextColor,
        animationSpec = Motion.appear(),
        label = "sectionNavBarTextColor",
    )
    val selectedContentColor = tabTextColor
    val unselectedContentColor = tabTextColor.copy(alpha = 0.6f)

    val navBarShape = ContinuousRoundedRectangle(percent = 50)
    val tabBarContentModifier = if (useGlass) {
        Modifier.liquidGlass(
            config = glassConfig,
            shape = navBarShape,
            highlightAlpha = 0.3f,
            frozen = LocalTabBarBackdropFrozen.current,
        )
    } else {
        Modifier
    }

    // Match Home's exact 4-tab pill + standalone circular action tab geometry (Scroll Up or Search)
    val standaloneItem = remember(items) {
        items.lastOrNull { it.id == "scroll_up" || it.id == "search" }
    }
    val mainItems = remember(items, standaloneItem) {
        if (standaloneItem != null) items.filterNot { it.id == standaloneItem.id } else items
    }

    // Keep the refractive selection puck anchored on the active main section tab even when
    // the standalone Search toggle is active.
    var stickyMainKey by remember { mutableStateOf(mainItems.firstOrNull()?.id) }
    val currentMainSelected = mainItems.firstOrNull { it.selected }?.id
    if (currentMainSelected != null) {
        stickyMainKey = currentMainSelected
    }
    val selectedTabKey = currentMainSelected ?: stickyMainKey ?: mainItems.firstOrNull()?.id

    val scrollConnection = rememberFloatingTabBarScrollConnection(
        inlineBehavior = FloatingTabBarInlineBehavior.Never,
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        val standaloneReserve = if (standaloneItem != null) 80.dp else 16.dp
        val tabWidth = if (mainItems.isEmpty()) {
            FloatingTabBarDefaults.TabWidth
        } else {
            ((maxWidth - standaloneReserve) / mainItems.size)
                .coerceIn(56.dp, FloatingTabBarDefaults.TabWidth)
        }

        FloatingTabBar(
            selectedTabKey = selectedTabKey,
            scrollConnection = scrollConnection,
            modifier = Modifier.fillMaxWidth(),
            tabBarContentModifier = tabBarContentModifier,
            colors = FloatingTabBarDefaults.colors(
                backgroundColor = backgroundColor,
                accessoryBackgroundColor = backgroundColor,
            ),
            sizes = FloatingTabBarDefaults.sizes(
                tabBarContentPadding = PaddingValues(vertical = 4.dp, horizontal = 4.dp),
                tabExpandedContentPadding = PaddingValues(vertical = 4.dp, horizontal = 6.dp),
                tabInlineContentPadding = PaddingValues(8.dp),
                tabWidth = tabWidth,
            ),
            backdrop = if (useGlass) appBackdrop else null,
            accentColor = tabTextColor,
        ) {
            mainItems.forEach { item ->
                val isSelected = item.id == selectedTabKey
                tab(
                    key = item.id,
                    title = {
                        Text(
                            text = item.label,
                            color = if (isSelected) selectedContentColor else unselectedContentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = 10.sp,
                        )
                    },
                    icon = {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = if (isSelected) selectedContentColor else unselectedContentColor,
                            modifier = Modifier.size(24.dp),
                        )
                    },
                    onClick = item.onClick,
                )
            }

            if (standaloneItem != null) {
                val isSearchToggle = standaloneItem.id == "search"
                val isActive = standaloneItem.selected
                val standaloneTint = if (isActive || !isSearchToggle) selectedContentColor else unselectedContentColor
                standaloneTab(
                    key = standaloneItem.id,
                    title = {
                        Text(
                            text = standaloneItem.label,
                            color = standaloneTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = 10.sp,
                        )
                    },
                    icon = {
                        Icon(
                            imageVector = if (isSearchToggle && isActive) Icons.Rounded.Close else standaloneItem.icon,
                            contentDescription = standaloneItem.label,
                            tint = standaloneTint,
                            modifier = Modifier.size(24.dp),
                        )
                    },
                    onClick = standaloneItem.onClick,
                )
            }
        }
    }
}

/** Floating Glass IPTV Bottom Action Capsule (Add M3U · Favorites · History · Parental) matching Reference Image B. */
@Composable
fun GlassFloatingControlPanel(
    onAddM3uClick: () -> Unit,
    onFavoritesClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onParentalClick: () -> Unit,
    parentalEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val tokens = rememberGlassThemeTokens()
    val shape = RoundedCornerShape(999.dp)
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            tokens.cyanAccent.copy(alpha = 0.55f),
            tokens.indigoAccent.copy(alpha = 0.35f),
            tokens.pinkAccent.copy(alpha = 0.45f),
        ),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (tokens.isDark) 12.dp else 6.dp,
                shape = shape,
                ambientColor = tokens.cyanAccent.copy(alpha = 0.25f),
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(tokens.capsuleTop, tokens.capsuleBottom),
                ),
            )
            .border(width = 1.dp, brush = rimBrush, shape = shape)
            .padding(horizontal = 8.dp, vertical = 7.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FloatingPanelItem(
                icon = Icons.Rounded.Add,
                label = "Add M3U",
                tint = tokens.cyanAccent,
                onClick = onAddM3uClick,
            )
            FloatingPanelItem(
                icon = Icons.Rounded.FavoriteBorder,
                label = "Favorites",
                tint = tokens.pinkAccent,
                onClick = onFavoritesClick,
            )
            FloatingPanelItem(
                icon = Icons.Rounded.History,
                label = "History",
                tint = tokens.indigoAccent,
                onClick = onHistoryClick,
            )
            FloatingPanelItem(
                icon = Icons.Rounded.Lock,
                label = if (parentalEnabled) "Locked" else "Parental",
                tint = if (parentalEnabled) tokens.mintAccent else tokens.aquaAccent,
                onClick = onParentalClick,
            )
        }
    }
}

@Composable
private fun FloatingPanelItem(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    val tokens = rememberGlassThemeTokens()
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .glassPressScale(interaction, 0.93f)
            .clip(RoundedCornerShape(999.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            color = tokens.textPrimary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

/** Maps real imported IPTV group titles to appropriate Material icons and accent colors. */
fun categoryIconAndColor(categoryName: String): Pair<ImageVector, Color> {
    val lower = categoryName.lowercase()
    return when {
        "sport" in lower || "football" in lower || "cricket" in lower ->
            Icons.Rounded.SportsSoccer to Color(0xFF34D399)
        "news" in lower || "info" in lower ->
            Icons.Rounded.Newspaper to Color(0xFF818CF8)
        "kid" in lower || "cartoon" in lower || "anim" in lower ->
            Icons.Rounded.ChildCare to Color(0xFFFB7185)
        "movie" in lower || "cinema" in lower || "film" in lower ->
            Icons.Rounded.Movie to Color(0xFFF59E0B)
        "music" in lower || "radio" in lower ->
            Icons.Rounded.MusicNote to Color(0xFFE879F9)
        "doc" in lower || "science" in lower || "nature" in lower ->
            Icons.Rounded.Public to Color(0xFF2DD4BF)
        "entertain" in lower || "drama" in lower || "series" in lower ->
            Icons.Rounded.Tv to Color(0xFF38BDF8)
        else ->
            Icons.Rounded.LiveTv to Color(0xFF47E5FF)
    }
}

fun formatVideoDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "00:00"
    val totalSec = durationMs / 1000L
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        else -> String.format(Locale.US, "%.0f KB", kb)
    }
}

@Immutable
data class MediaShiftingBackdropPalette(
    val topColor: Color,
    val midColor: Color,
    val bottomColor: Color,
    val orbPrimary: Color,
    val orbSecondary: Color,
)

/**
 * Extracts and smoothly animates blurred background colors from the last playing media
 * (local video frame thumbnail, IPTV logo, or active music artwork) using the exact same
 * [PlayerColorExtractor] pipeline as the Audio Music player.
 */
@Composable
fun rememberMediaShiftingBackdrop(
    lastLocalVideoUri: String?,
    lastImageUrl: String?,
    tokens: GlassThemeTokens,
): MediaShiftingBackdropPalette {
    val context = LocalContext.current
    var extractedPrimary by remember { mutableStateOf<Color?>(null) }
    var extractedSecondary by remember { mutableStateOf<Color?>(null) }

    LaunchedEffect(lastLocalVideoUri, lastImageUrl) {
        val resultPair = withContext(Dispatchers.IO) {
            val rawBitmap: Bitmap = when {
                !lastLocalVideoUri.isNullOrBlank() -> {
                    LocalVideoThumbnailLoader.load(context, lastLocalVideoUri, widthPx = 160, heightPx = 96)
                }
                !lastImageUrl.isNullOrBlank() -> {
                    val req = ImageRequest.Builder(context)
                        .data(lastImageUrl)
                        .size(112, 112)
                        .allowHardware(false)
                        .build()
                    runCatching { context.imageLoader.execute(req).image?.toBitmap() }.getOrNull()
                }
                else -> null
            } ?: return@withContext null

            val swBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && rawBitmap.config == Bitmap.Config.HARDWARE) {
                runCatching { rawBitmap.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() ?: return@withContext null
            } else {
                rawBitmap
            }

            val palette = runCatching {
                Palette.from(swBitmap).maximumColorCount(10).resizeBitmapArea(96 * 96).generate()
            }.getOrNull() ?: return@withContext null

            val fallback = PlayerColorExtractor.NeutralFallbackColor.toArgb()
            val grad = PlayerColorExtractor.extractGradientColors(palette, fallback)
            val primary = grad.firstOrNull() ?: return@withContext null
            val secondary = listOfNotNull(
                palette.vibrantSwatch?.rgb?.let(::Color),
                palette.lightVibrantSwatch?.rgb?.let(::Color),
                palette.mutedSwatch?.rgb?.let(::Color),
                grad.getOrNull(1),
            ).firstOrNull { it != primary } ?: grad.getOrNull(1) ?: primary
            primary to secondary
        }

        if (resultPair != null) {
            extractedPrimary = resultPair.first
            extractedSecondary = resultPair.second
        }
    }

    val rawPrimary = extractedPrimary
    val rawSecondary = extractedSecondary

    val targetTop = remember(rawPrimary, tokens) {
        if (rawPrimary == null) {
            tokens.bgTop
        } else if (tokens.isDark) {
            // Subtle top-header tint matching Home's top wash while keeping body pure dark
            lerp(tokens.bgTop, rawPrimary, 0.22f)
        } else {
            lerp(tokens.bgTop, rawPrimary, 0.12f)
        }
    }
    val targetMid = tokens.bgMid
    val targetBottom = tokens.bgBottom
    val targetOrbPrimary = rawPrimary ?: tokens.cyanAccent
    val targetOrbSecondary = rawSecondary ?: tokens.aquaAccent

    val animTop by animateColorAsState(targetTop, tween(900), label = "videoBgTop")
    val animMid by animateColorAsState(targetMid, tween(900), label = "videoBgMid")
    val animBottom by animateColorAsState(targetBottom, tween(900), label = "videoBgBottom")
    val animOrb1 by animateColorAsState(targetOrbPrimary, tween(900), label = "videoOrb1")
    val animOrb2 by animateColorAsState(targetOrbSecondary, tween(900), label = "videoOrb2")

    return MediaShiftingBackdropPalette(
        topColor = animTop,
        midColor = animMid,
        bottomColor = animBottom,
        orbPrimary = animOrb1,
        orbSecondary = animOrb2,
    )
}

/**
 * Home-matched dark/light background with a clean subtle top-edge header gradient wash
 * (mirroring Home's top "Matrix Wave" teal/theme wash fading cleanly into pure dark body).
 */
@Composable
fun MediaShiftingBlurredBackground(
    palette: MediaShiftingBackdropPalette,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        // Pure Home base background across the whole screen
        drawRect(color = palette.bottomColor)

        // Subtle Home-style top header wash (0..180dp fading smoothly into pure background)
        val headerHeight = 185.dp.toPx().coerceAtMost(size.height * 0.28f)
        drawRect(
            brush = Brush.verticalGradient(
                0f to palette.orbPrimary.copy(alpha = if (isDark) 0.26f else 0.14f),
                0.55f to palette.topColor.copy(alpha = if (isDark) 0.14f else 0.06f),
                1f to Color.Transparent,
                startY = 0f,
                endY = headerHeight,
            ),
            size = androidx.compose.ui.geometry.Size(size.width, headerHeight),
        )
    }
}
