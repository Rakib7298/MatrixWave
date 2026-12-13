/**
 * BeatWave Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.beatwave.music.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.beatwave.music.R
import com.beatwave.music.ui.component.backdrop.catalog.utils.InteractiveHighlight
import com.beatwave.music.ui.component.backdrop.drawBackdrop
import com.beatwave.music.ui.component.backdrop.effects.blur
import com.beatwave.music.ui.component.backdrop.effects.lens
import com.beatwave.music.ui.component.backdrop.highlight.Highlight
import com.beatwave.music.ui.component.backdrop.shadow.Shadow
import com.beatwave.music.ui.component.shapes.ContinuousRoundedRectangle
import com.beatwave.music.ui.player.FloatingMiniPlayer
import com.beatwave.music.ui.screens.Screens
import com.beatwave.music.ui.theme.BrandName
import com.beatwave.music.ui.theme.rememberBrandFontFamily
import com.beatwave.music.ui.utils.fadingEdge

/** Panel corner. Compact landscape/tablet floating glass panel (40% reduced footprint). */
private val SideBarShape = ContinuousRoundedRectangle(20.dp)

/** Row/puck corner inside the panel: a full capsule. */
private val SideRowShape = ContinuousRoundedRectangle(percent = 50)

/** Width of the whole floating panel (40% smaller than original 260dp). */
val SideBarWidth: Dp = 156.dp

/** Width when collapsed to an icon-only rail (40% smaller than original 72dp). */
val SideBarCollapsedWidth: Dp = 44.dp

/**
 * Container width at or above which the app lays itself out for tab view on its
 * own. Below it the side bar only appears if the Appearance toggle forces it.
 */
val TabletWidthThreshold: Dp = 840.dp

/** Panel inset from the screen edge, and the gap it leaves to the content. */
val SideBarMargin: Dp = 8.dp

/**
 * Horizontal space content should reserve on the start edge.
 *
 * Applied as *content padding*, never as a layout inset: rows begin clear of the
 * panel at rest but the list still spans the full width, so scrolling carries
 * them under the glass rather than clipping them short of it.
 */
val SideBarContentInset: Dp = SideBarWidth + SideBarMargin * 2

/**
 * Rim and shadow the puck keeps when it is NOT pressed. Driving both straight
 * off pressProgress leaves the puck shapeless at rest, which is exactly how it
 * vanishes into the panel over dark content.
 */
private const val PuckRestHighlightAlpha = 0.5f
private const val PuckRestShadowAlpha = 0.35f

private val SideTabHeight = 34.dp
private val SideBarContentPadding = PaddingValues(4.dp)

/**
 * Fixed leading slot every row's icon/artwork/avatar is centred in, so the labels
 * all start at the same x even inside the compact 40%-reduced floating panel.
 */
private val SideRowLeadingSlot = 18.dp
private val SideRowIconSize = 17.dp

/**
 * The free-floating now playing pill in tab view: 80% of the width left over
 * after the side bar, centred in it, with the height following from that width
 * so it keeps its proportions on any screen.
 */
const val FloatingMiniPlayerWidthFraction = 0.8f

/** Height as a share of the pill's own width, clamped to stay a bar. */
private const val FloatingMiniPlayerAspect = 0.11f
private val FloatingMiniPlayerMinHeight = 64.dp
private val FloatingMiniPlayerMaxHeight = 64.dp

/** A non-tab destination in the side bar: history, stats, a playlist, and so on. */
@Immutable
data class SideBarLink(
    val label: String,
    val iconRes: Int? = null,
    /** Playlist/album art, shown instead of [iconRes] when set. */
    val thumbnailUrl: String? = null,
    val onClick: () -> Unit,
)

@Immutable
data class SideBarSection(
    /** null renders the rows with no heading. */
    val title: String? = null,
    val links: List<SideBarLink>,
)

@Immutable
private data class SideTab(
    val screen: Screens,
    val selected: Boolean,
    val onClick: () -> Unit,
)

/**
 * The tab-view side bar: a full-height floating glass panel.
 *
 * Three zones, as in the reference. The wordmark is pinned at the top and the
 * account/settings row at the bottom; everything between them scrolls, and fades
 * out under both so rows slide beneath rather than being cut off.
 *
 * The primary tab group inside it is the phone's floating nav bar rebuilt on the
 * vertical axis — same [GlassEffectConfig] glass, the same glass selection puck
 * and the same [InteractiveHighlight] finger glow.
 *
 * The panel floats OVER the content: nothing reserves layout width for it, so
 * screens run full width and scroll underneath its glass.
 */
@Composable
fun AppFloatingSideBar(
    navigationItems: List<Screens>,
    currentRoute: String?,
    onItemClick: (Screens, Boolean) -> Unit,
    sections: List<SideBarSection>,
    footer: @Composable (collapsed: Boolean) -> Unit,
    collapsed: Boolean,
    onToggleCollapsed: () -> Unit,
    modifier: Modifier = Modifier,
    pureBlack: Boolean = false,
) {
    val glassConfig = LocalGlassEffectConfig.current
    val useGlass = glassConfig.isEnabledFor(GlassComponent.SIDE_PANEL) && isGlassAllowed()
    val animationScope = rememberCoroutineScope()
    val targetPanelWidth = if (collapsed) SideBarCollapsedWidth else SideBarWidth
    val panelWidth by animateDpAsState(
        targetValue = targetPanelWidth,
        animationSpec = spring(0.9f, 400f),
        label = "sideBarWidth",
    )

    // Same finger-tracking glow the mini player carries: it follows the touch
    // across the whole panel, so every row lights up under the finger, not just
    // the tab group.
    // radiusScale is much smaller than the default 1.5f: minDimension here is the
    // panel's full width, not a row's — at the default scale the glow bloom
    // covered several rows and buried the icon/label under the finger.
    val interactiveHighlight = remember(animationScope) {
        InteractiveHighlight(animationScope = animationScope, radiusScale = 0.3f)
    }

    val backgroundColor = when {
        useGlass -> Color.Transparent
        pureBlack -> Color.Black
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    // Collapsed rail is narrow and tall — a full capsule (same shape as the
    // tab rows/puck) reads as a pill, where the expanded panel's fixed 28dp
    // corner radius would look like a barely-rounded rectangle instead.
    val panelShape = if (collapsed) SideRowShape else SideBarShape
    // The fold is a width animation on the app's largest glass surface:
    // re-capturing and re-blurring the whole screen on every frame of it is what
    // makes the collapse stutter. Hold the last capture until the width settles —
    // the panel is moving, so a frame-old backdrop behind it is not perceptible.
    // Shared with the tab group below, which draws two more backdrops of its own
    // and was re-capturing both through the whole fold.
    val backdropFrozen: () -> Boolean = { panelWidth != targetPanelWidth }
    val panelSurface = if (useGlass) {
        Modifier.liquidGlass(
            config = glassConfig.forSidePanel(),
            shape = panelShape,
            highlightAlpha = 0.3f,
            frozen = backdropFrozen,
        )
    } else {
        Modifier
    }

    Column(
        modifier
            .width(panelWidth)
            .shadow(shape = panelShape, elevation = 10.dp)
            .background(backgroundColor, panelShape)
            .clip(panelShape)
            .then(panelSurface)
            .then(interactiveHighlight.modifier)
            .then(interactiveHighlight.gestureModifier)
            .padding(vertical = 8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (collapsed) 0.dp else 12.dp,
                    end = if (collapsed) 0.dp else 8.dp,
                    bottom = 6.dp,
                ),
            horizontalArrangement = if (collapsed) Arrangement.Center else Arrangement.SpaceBetween,
        ) {
            if (!collapsed) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = "Matrix ",
                        fontFamily = rememberBrandFontFamily(),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = (-0.2).sp,
                        color = glassConfig.textColor,
                        maxLines = 1,
                    )
                    Text(
                        text = "Wave",
                        fontFamily = rememberBrandFontFamily(),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        letterSpacing = (-0.2).sp,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                    Text(
                        text = " Player",
                        fontFamily = rememberBrandFontFamily(),
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                        color = glassConfig.textColor.copy(alpha = 0.7f),
                        maxLines = 1,
                    )
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleCollapsed),
            ) {
                Icon(
                    painter = painterResource(if (collapsed) R.drawable.chevron_right_px else R.drawable.chevron_leftpx),
                    contentDescription = stringResource(
                        if (collapsed) R.string.expand_side_panel else R.string.collapse_side_panel
                    ),
                    tint = glassConfig.textColor.copy(alpha = 0.78f),
                    modifier = Modifier.size(17.dp),
                )
            }
        }

        // Pinned above the scroll area: the primary tabs stay reachable however
        // far the library list below them is scrolled.
        SideNavTabs(
            navigationItems = navigationItems,
            currentRoute = currentRoute,
            onItemClick = onItemClick,
            useGlass = useGlass,
            backgroundColor = backgroundColor,
            collapsed = collapsed,
            frozen = backdropFrozen,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Column(
            modifier = Modifier
                .weight(1f)
                // Rows dissolve into the pinned wordmark and footer instead of
                // being clipped by a hard edge.
                .fadingEdge(vertical = 12.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 4.dp),
        ) {
            if (!collapsed) {
                sections.forEach { section ->
                    section.title?.let { title ->
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = glassConfig.textColor.copy(alpha = 0.6f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 10.dp, top = 10.dp, bottom = 2.dp),
                        )
                    }
                    section.links.forEach { link ->
                        SideBarLinkRow(link = link, contentColor = glassConfig.textColor)
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        footer(collapsed)
    }
}

/**
 * The phone's floating nav bar, stood on its end — plain glass puck, no gestures.
 *
 * The puck springs to whichever row is selected and nothing else drives it. It
 * also draws UNDER the icons instead of sampling a hidden tinted copy of them, so
 * every row has exactly one icon on screen: sampling icon art through a lens at
 * this row width read as a smeared ghost, not as material.
 */
@Composable
private fun SideNavTabs(
    navigationItems: List<Screens>,
    currentRoute: String?,
    onItemClick: (Screens, Boolean) -> Unit,
    useGlass: Boolean,
    backgroundColor: Color,
    collapsed: Boolean,
    frozen: () -> Boolean,
    modifier: Modifier = Modifier,
) {
    // Deliberately the global config, not forSidePanel(): the tab group is the
    // phone nav bar stood on its end, so its puck answers to the same "normal
    // liquid glass" settings the phone bar's does. Only the PANEL behind it uses
    // the side-panel tuning.
    val glassConfig = LocalGlassEffectConfig.current
    val appleMusicUi = LocalAppleMusicUi.current

    val selectedContentColor = glassConfig.textColor
    val unselectedContentColor = glassConfig.textColor.copy(alpha = 0.75f)

    // Same wash the phone puck uses: the configured colour, or one that follows
    // the theme rather than assuming a dark bar.
    val puckWash = if (glassConfig.puckColor.isSpecified) {
        glassConfig.puckColor
    } else if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) {
        Color(0xFFF2F2F2)
    } else {
        Color(28, 27, 28)
    }
    val puckRestAlpha = glassConfig.puckOpacity.coerceIn(0f, 1f)

    // Puck + tint follow the sticky selection so a non-tab destination holds the
    // last tab instead of snapping to Home; the click passes the REAL route state
    // so tapping a held tab from a sub-screen still navigates to it.
    val selectedRoute = rememberStickySelectedRoute(currentRoute, navigationItems)
    val tabs = navigationItems.map { screen ->
        SideTab(
            screen = screen,
            selected = screen.route == selectedRoute,
            onClick = { onItemClick(screen, isRouteSelected(currentRoute, screen.route, navigationItems)) },
        )
    }
    val tabsCount = tabs.size
    if (tabsCount == 0) return

    val density = LocalDensity.current
    val backdrop = if (useGlass) LocalAppBackdrop.current else null
    val tabHeightPx = with(density) { SideTabHeight.toPx() }

    val selectedIndex = tabs.indexOfFirst { it.selected }.coerceAtLeast(0)

    // The puck's position, in tab indices. Nothing drives it but the selection.
    val puckPosition = remember { Animatable(selectedIndex.toFloat()) }
    LaunchedEffect(selectedIndex) {
        puckPosition.animateTo(selectedIndex.toFloat(), spring(0.9f, 400f, 0.001f))
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(SideTabHeight * tabsCount + SideBarContentPadding.calculateTopPadding() * 2)
    ) {
        // Drawn FIRST, so the icons sit on top of it. The phone bar has to sample
        // a hidden copy of its row because its puck covers the icon; putting this
        // one underneath gets the same look with one icon instead of three.
        Box(
            Modifier
                .padding(SideBarContentPadding)
                .graphicsLayer { translationY = puckPosition.value * tabHeightPx }
                .fillMaxWidth()
                .height(SideTabHeight)
                .then(
                    if (backdrop != null) {
                        Modifier.drawBackdrop(
                            backdrop = backdrop,
                            shape = { SideRowShape },
                            effects = {
                                // The panel's own blur, not the global one: the puck
                                // is cut from the panel it sits in, and reading the
                                // shared radius made it a window onto sharper content
                                // than the frost around it.
                                blur(glassConfig.sidePanelBlurRadius.dp.toPx())
                                lens(
                                    20f.dp.toPx(),
                                    18f.dp.toPx(),
                                    chromaticAberration = true,
                                )
                            },
                            highlight = {
                                Highlight.Default.copy(alpha = PuckRestHighlightAlpha)
                            },
                            shadow = { Shadow(alpha = PuckRestShadowAlpha) },
                            onDrawSurface = { drawRect(puckWash.copy(alpha = puckRestAlpha)) },
                            frozen = frozen,
                        )
                    } else {
                        Modifier
                            .shadow(shape = SideRowShape, elevation = 3.dp)
                            .background(backgroundColor.copy(alpha = 0.5f), SideRowShape)
                            .clip(SideRowShape)
                    }
                )
        )

        Column(
            Modifier
                .fillMaxSize()
                .padding(SideBarContentPadding),
        ) {
            tabs.forEach { tab ->
                SideTabRow(
                    tab = tab,
                    appleMusicUi = appleMusicUi,
                    contentColor = if (tab.selected) selectedContentColor else unselectedContentColor,
                    alpha = if (tab.selected) 1f else 0.6f,
                    collapsed = collapsed,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(SideTabHeight)
                        .clip(SideRowShape)
                        .tapClickable(onClick = tab.onClick),
                )
            }
        }
    }
}

/**
 * The now playing pill for tab view: the same [FloatingMiniPlayer] the phone bar
 * docks as its accessory, on the same glass and the same capsule, floating free
 * in the content rather than attached to anything.
 *
 * Place it inside a container that has already padded out [SideBarContentInset]
 * — it fills that container's width by [FloatingMiniPlayerWidthFraction] and
 * centres itself in it, so "centred" means the content area, not the screen.
 */
@Composable
fun BoxWithConstraintsScope.AppFloatingNowPlayingPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pureBlack: Boolean = false,
    onLyricsClick: (() -> Unit)? = null,
    onQueueClick: (() -> Unit)? = null,
) {
    val glassConfig = LocalGlassEffectConfig.current
    val useGlass = glassConfig.isEnabledFor(GlassComponent.SIDE_PANEL) && isGlassAllowed()
    val pillShape = ContinuousRoundedRectangle(percent = 50)

    val width = maxWidth * FloatingMiniPlayerWidthFraction
    val height = (width * FloatingMiniPlayerAspect)
        .coerceIn(FloatingMiniPlayerMinHeight, FloatingMiniPlayerMaxHeight)

    val background = when {
        useGlass -> Color.Transparent
        pureBlack -> Color.Black
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val surface = if (useGlass) {
        // This is the mini player pill, not the side panel — it uses the
        // global glass settings directly, same as the phone's docked
        // accessory. (forSidePanel() here was a bug: dialing the side panel
        // rail's glass was leaking into this pill too.)
        Modifier.liquidGlass(config = glassConfig, shape = pillShape, highlightAlpha = 0.3f)
    } else {
        Modifier.background(background, pillShape)
    }

    FloatingMiniPlayer(
        isInline = false,
        // See AppNavigation: hardcoded white disappeared on light themes.
        contentColor = if (useGlass) glassConfig.textColor else MaterialTheme.colorScheme.onSurface,
        onClick = onClick,
        onLyricsClick = onLyricsClick,
        onQueueClick = onQueueClick,
        modifier = modifier
            .width(width)
            .height(height)
            .shadow(shape = pillShape, elevation = 10.dp)
            .clip(pillShape)
            .then(surface),
    )
}

/**
 * The pinned bottom row: the account avatar when signed in, otherwise a settings
 * cog. Same destination as the phone top bar's trailing button.
 */
@Composable
fun SideBarAccountRow(
    accountImageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    collapsed: Boolean = false,
) {
    val contentColor = LocalGlassEffectConfig.current.textColor
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (collapsed) Arrangement.Center else Arrangement.Start,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
            .height(SideTabHeight)
            .clip(SideRowShape)
            .clickable(onClick = onClick)
            .padding(horizontal = if (collapsed) 0.dp else 10.dp),
    ) {
        Box(
            modifier = Modifier.size(SideRowLeadingSlot),
            contentAlignment = Alignment.Center,
        ) {
            if (accountImageUrl != null) {
                AsyncImage(
                    model = accountImageUrl,
                    contentDescription = stringResource(R.string.account),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.settings),
                    contentDescription = stringResource(R.string.settings),
                    tint = contentColor,
                    modifier = Modifier.size(SideRowIconSize),
                )
            }
        }
        if (!collapsed) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(
                    if (accountImageUrl != null) R.string.account else R.string.settings
                ),
                color = contentColor,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SideTabRow(
    tab: SideTab,
    appleMusicUi: Boolean,
    contentColor: Color,
    alpha: Float,
    modifier: Modifier = Modifier,
    collapsed: Boolean = false,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (collapsed) Arrangement.Center else Arrangement.Start,
        modifier = modifier
            .graphicsLayer { this.alpha = alpha }
            .padding(horizontal = if (collapsed) 0.dp else 10.dp),
    ) {
        Box(
            modifier = Modifier.size(SideRowLeadingSlot),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(
                    tab.screen.icon(appleMusicUi)
                ),
                contentDescription = stringResource(tab.screen.titleId),
                tint = contentColor,
                modifier = Modifier.size(SideRowIconSize),
            )
        }
        if (!collapsed) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(tab.screen.titleId),
                color = contentColor,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SideBarLinkRow(link: SideBarLink, contentColor: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(SideTabHeight)
            .clip(SideRowShape)
            .clickable(onClick = link.onClick)
            .padding(horizontal = 10.dp),
    ) {
        Box(
            modifier = Modifier.size(SideRowLeadingSlot),
            contentAlignment = Alignment.Center,
        ) {
            when {
                link.thumbnailUrl != null -> AsyncImage(
                    model = link.thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(ContinuousRoundedRectangle(5.dp)),
                )

                link.iconRes != null -> Icon(
                    painter = painterResource(link.iconRes),
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(SideRowIconSize),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = link.label,
            color = contentColor,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Release-triggered [clickable], same as the phone bar's: firing on finger-DOWN
 * navigates even when the touch turns into a puck drag or a scroll.
 */
@Composable
private fun Modifier.tapClickable(onClick: () -> Unit): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    return clickable(
        onClick = onClick,
        indication = null,
        interactionSource = interactionSource,
    )
}
