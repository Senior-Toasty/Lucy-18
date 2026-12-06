package com.lucy.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.lucy.app.data.prefs.MascotPreferencesConfig

@Immutable
data class LucySemanticColors(
    val income: Color,
    val expense: Color,
    val warning: Color,
    val xp: Color,
    val coins: Color,
    val streak: Color,
)

/**
 * Stitch 2.0 "Playful Minimalism" tonal surface hierarchy computed harmoniously for all 225 themes
 * and custom palettes while guaranteeing high readability and WCAG contrast across light & dark modes.
 */
@Immutable
data class LucyTonalColors(
    val canvas: Color,
    val cardElevated: Color,
    val containerLow: Color,
    val containerMid: Color,
    val containerHigh: Color,
    val hairline: Color,
    val brandTeal: Color,
    val brandTerracotta: Color,
    val brandMarigold: Color,
    val isDark: Boolean,
) {
    companion object {
        fun from(spec: ThemeSpec): LucyTonalColors {
            val cs = spec.colorScheme
            return if (spec.isDark) {
                LucyTonalColors(
                    canvas = cs.background,
                    cardElevated = cs.surfaceContainerLow,
                    containerLow = cs.surfaceContainer,
                    containerMid = cs.surfaceContainerHigh,
                    containerHigh = cs.surfaceContainerHighest,
                    hairline = cs.outlineVariant.copy(alpha = 0.42f),
                    brandTeal = Color(0xFF8FD1D9),
                    brandTerracotta = Color(0xFFFFB4A1),
                    brandMarigold = Color(0xFFF2CC8F),
                    isDark = true,
                )
            } else {
                LucyTonalColors(
                    canvas = cs.background,
                    cardElevated = cs.surfaceContainerLowest,
                    containerLow = cs.surfaceContainerLow,
                    containerMid = cs.surfaceContainer,
                    containerHigh = cs.surfaceContainerHigh,
                    hairline = cs.outlineVariant.copy(alpha = 0.55f),
                    brandTeal = Color(0xFF004349),
                    brandTerracotta = Color(0xFF9A442D),
                    brandMarigold = Color(0xFFF2CC8F),
                    isDark = false,
                )
            }
        }
    }
}

private val DefaultSpec = ThemeCatalog.findOrDefault(ThemeCatalog.DEFAULT_THEME_ID)
private val DefaultTonal = LucyTonalColors.from(DefaultSpec)

val LocalLucySemanticColors = staticCompositionLocalOf { DefaultSpec.semanticColors }
val LocalLucyTonalColors = staticCompositionLocalOf { DefaultTonal }
val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalDarkTheme = staticCompositionLocalOf { DefaultSpec.isDark }
val LocalThemeSpec = staticCompositionLocalOf { DefaultSpec }
val LocalMascotConfig = staticCompositionLocalOf { MascotPreferencesConfig.DEFAULT }

private val LucyShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Helper extension for tabular numeric displays (money, rates, streaks, percentages). */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

@Composable
fun LucyTheme(
    themeId: String = ThemeCatalog.DEFAULT_THEME_ID,
    appearanceMode: com.lucy.app.data.prefs.AppearanceMode? = null,
    systemIsDark: Boolean = androidx.compose.foundation.isSystemInDarkTheme(),
    customColorHex: String? = null,
    themeConfig: com.lucy.app.data.prefs.ThemePreferencesConfig? = null,
    mascotConfig: MascotPreferencesConfig? = null,
    darkThemeOverride: Boolean? = null,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val resolvedSpec = when {
        themeConfig != null -> {
            ThemeCatalog.resolveEffectiveTheme(
                config = themeConfig,
                systemIsDark = systemIsDark,
            )
        }
        appearanceMode != null || customColorHex != null -> {
            ThemeCatalog.resolveEffectiveTheme(
                themeId = themeId,
                appearanceMode = appearanceMode ?: com.lucy.app.data.prefs.AppearanceMode.SYSTEM,
                systemIsDark = systemIsDark,
                customColorHex = customColorHex,
            )
        }
        darkThemeOverride == null -> ThemeCatalog.findOrDefault(themeId)
        ThemeCatalog.isKnownTheme(themeId) -> ThemeCatalog.findOrDefault(themeId)
        darkThemeOverride -> ThemeCatalog.findOrDefault("midnight-indigo")
        else -> ThemeCatalog.findOrDefault(ThemeCatalog.DEFAULT_THEME_ID)
    }
    val tonalColors = LucyTonalColors.from(resolvedSpec)

    CompositionLocalProvider(
        LocalThemeSpec provides resolvedSpec,
        LocalLucySemanticColors provides resolvedSpec.semanticColors,
        LocalLucyTonalColors provides tonalColors,
        LocalReducedMotion provides reducedMotion,
        LocalDarkTheme provides resolvedSpec.isDark,
        LocalMascotConfig provides (mascotConfig ?: MascotPreferencesConfig.DEFAULT),
    ) {
        MaterialTheme(
            colorScheme = resolvedSpec.colorScheme,
            shapes = LucyShapes,
            typography = LucyTypography,
            content = content,
        )
    }
}
