/**
 * Matrix Wave (BeatWave Derivative) (C) 2026
 * Licensed under GPL-3.0 | Preserves upstream BeatWave attribution
 */

package com.beatwave.music.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Selectable "Super Crystal Liquid Glass" visual presets for Matrix Wave.
 *
 * - [DYNAMIC_ALBUM_ART]: Default preset. Adapts accents to currently playing artwork
 *   on top of a deep midnight-navy glass base (falls back to restrained electric purple & cyan).
 * - [MIDNIGHT_NEON]: Deep midnight navy base with restrained electric purple and cyan accents.
 * - [AQUA_LIQUID_GLASS]: Deep ocean teal base with crystal aqua & seafoam frosted highlights.
 * - [CLASSIC_BEATWAVE]: Preserves upstream BeatWave Apple-dark / pure-black surface palette.
 */
enum class MatrixThemePreset(
    val displayName: String,
    val description: String,
) {
    DYNAMIC_ALBUM_ART(
        displayName = "Dynamic Album Art",
        description = "Adaptive artwork colors over midnight crystal glass",
    ),
    MIDNIGHT_NEON(
        displayName = "Midnight Neon",
        description = "Deep midnight navy with electric purple & cyan glow",
    ),
    AQUA_LIQUID_GLASS(
        displayName = "Aqua Liquid Glass",
        description = "Deep ocean glass with crystal aqua refraction",
    ),
    CLASSIC_BEATWAVE(
        displayName = "Classic BeatWave",
        description = "Original BeatWave dark obsidian & Apple surface palette",
    ),
    ;

    companion object {
        fun fromNameOrDefault(raw: String?): MatrixThemePreset =
            entries.firstOrNull { it.name == raw } ?: DYNAMIC_ALBUM_ART
    }
}

@Immutable
data class MatrixGlassPalette(
    val preset: MatrixThemePreset,
    val backgroundBase: Color,
    val surfaceDeep: Color,
    val surfaceCard: Color,
    val surfaceElevated: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val haloGlowPrimary: Color,
    val haloGlowSecondary: Color,
    val glassSurfaceTint: Color,
    val glassRimHighlight: Color,
    val visualizerColors: List<Color>,
)

object MatrixPaletteTokens {
    val MidnightNavyBg = Color(0xFF060A17)
    val MidnightNavySurface = Color(0xFF0B1124)
    val MidnightNavyCard = Color(0xFF111A33)
    val MidnightNavyElevated = Color(0xFF172242)
    val ElectricPurple = Color(0xFF8B5CF6)
    val ElectricCyan = Color(0xFF22D3EE)

    val AquaOceanBg = Color(0xFF04131E)
    val AquaOceanSurface = Color(0xFF071E2E)
    val AquaOceanCard = Color(0xFF0C2A40)
    val AquaOceanElevated = Color(0xFF123852)
    val CrystalAqua = Color(0xFF38BDF8)
    val SeafoamGlow = Color(0xFF2DD4BF)

    fun paletteFor(
        preset: MatrixThemePreset,
        dynamicAccent: Color,
    ): MatrixGlassPalette = when (preset) {
        MatrixThemePreset.DYNAMIC_ALBUM_ART -> MatrixGlassPalette(
            preset = preset,
            backgroundBase = MidnightNavyBg,
            surfaceDeep = MidnightNavySurface,
            surfaceCard = MidnightNavyCard,
            surfaceElevated = MidnightNavyElevated,
            primaryAccent = dynamicAccent,
            secondaryAccent = ElectricCyan,
            haloGlowPrimary = dynamicAccent.copy(alpha = 0.42f),
            haloGlowSecondary = ElectricPurple.copy(alpha = 0.24f),
            glassSurfaceTint = Color(0xFF0E162B),
            glassRimHighlight = dynamicAccent.copy(alpha = 0.45f),
            visualizerColors = listOf(dynamicAccent, ElectricCyan, ElectricPurple),
        )

        MatrixThemePreset.MIDNIGHT_NEON -> MatrixGlassPalette(
            preset = preset,
            backgroundBase = MidnightNavyBg,
            surfaceDeep = MidnightNavySurface,
            surfaceCard = MidnightNavyCard,
            surfaceElevated = MidnightNavyElevated,
            primaryAccent = ElectricPurple,
            secondaryAccent = ElectricCyan,
            haloGlowPrimary = ElectricPurple.copy(alpha = 0.44f),
            haloGlowSecondary = ElectricCyan.copy(alpha = 0.28f),
            glassSurfaceTint = Color(0xFF0E1530),
            glassRimHighlight = ElectricCyan.copy(alpha = 0.42f),
            visualizerColors = listOf(ElectricPurple, ElectricCyan, Color(0xFFA78BFA)),
        )

        MatrixThemePreset.AQUA_LIQUID_GLASS -> MatrixGlassPalette(
            preset = preset,
            backgroundBase = AquaOceanBg,
            surfaceDeep = AquaOceanSurface,
            surfaceCard = AquaOceanCard,
            surfaceElevated = AquaOceanElevated,
            primaryAccent = CrystalAqua,
            secondaryAccent = SeafoamGlow,
            haloGlowPrimary = CrystalAqua.copy(alpha = 0.44f),
            haloGlowSecondary = SeafoamGlow.copy(alpha = 0.30f),
            glassSurfaceTint = Color(0xFF082236),
            glassRimHighlight = SeafoamGlow.copy(alpha = 0.45f),
            visualizerColors = listOf(CrystalAqua, SeafoamGlow, Color(0xFF7DD3FC)),
        )

        MatrixThemePreset.CLASSIC_BEATWAVE -> MatrixGlassPalette(
            preset = preset,
            backgroundBase = AppleTokens.Bg,
            surfaceDeep = AppleTokens.BgElevated,
            surfaceCard = AppleTokens.Card,
            surfaceElevated = AppleTokens.CardSecondary,
            primaryAccent = dynamicAccent,
            secondaryAccent = dynamicAccent,
            haloGlowPrimary = dynamicAccent.copy(alpha = 0.32f),
            haloGlowSecondary = dynamicAccent.copy(alpha = 0.16f),
            glassSurfaceTint = Color(0xFF1A1A1A),
            glassRimHighlight = Color.White.copy(alpha = 0.28f),
            visualizerColors = listOf(dynamicAccent, Color.White.copy(alpha = 0.85f)),
        )
    }
}

val LocalMatrixPalette = staticCompositionLocalOf {
    MatrixPaletteTokens.paletteFor(
        preset = MatrixThemePreset.DYNAMIC_ALBUM_ART,
        dynamicAccent = MatrixPaletteTokens.ElectricPurple,
    )
}

/**
 * Applies the selected Matrix Liquid Glass dark surfaces on top of a Material3 ColorScheme,
 * keeping text contrast crisp while giving dark mode deep navy / ocean glass depth.
 */
fun ColorScheme.applyMatrixDarkSurfaces(palette: MatrixGlassPalette): ColorScheme {
    if (palette.preset == MatrixThemePreset.CLASSIC_BEATWAVE) return this
    return copy(
        background = palette.backgroundBase,
        surface = palette.surfaceDeep,
        surfaceContainerLowest = palette.backgroundBase,
        surfaceContainerLow = palette.surfaceDeep,
        surfaceContainer = palette.surfaceCard,
        surfaceContainerHigh = palette.surfaceElevated,
        surfaceContainerHighest = palette.surfaceElevated,
        surfaceVariant = palette.surfaceCard,
        primaryContainer = palette.surfaceElevated,
        tertiary = palette.secondaryAccent,
    )
}
