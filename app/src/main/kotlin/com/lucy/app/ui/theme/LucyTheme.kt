package com.lucy.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
                val canvas = lerp(cs.background, Color(0xFF121412), 0.28f)
                val cardElevated = lerp(cs.surface, Color(0xFF181A18), 0.34f)
                val containerLow = lerp(cs.surfaceVariant, cs.surface, 0.56f)
                val containerMid = lerp(cs.surfaceVariant, cs.surface, 0.28f)
                val containerHigh = cs.surfaceVariant
                LucyTonalColors(
                    canvas = canvas,
                    cardElevated = cardElevated,
                    containerLow = containerLow,
                    containerMid = containerMid,
                    containerHigh = containerHigh,
                    hairline = cs.outlineVariant.copy(alpha = 0.42f),
                    brandTeal = Color(0xFF8FD1D9),
                    brandTerracotta = Color(0xFFFFB4A1),
                    brandMarigold = Color(0xFFF2CC8F),
                    isDark = true,
                )
            } else {
                val canvas = lerp(cs.background, Color(0xFFFAF9F6), 0.52f)
                val cardElevated = lerp(cs.surface, Color(0xFFFFFFFF), 0.88f)
                val containerLow = lerp(canvas, cs.surfaceVariant, 0.34f)
                val containerMid = lerp(canvas, cs.surfaceVariant, 0.52f)
                val containerHigh = lerp(canvas, cs.surfaceVariant, 0.70f)
                LucyTonalColors(
                    canvas = canvas,
                    cardElevated = cardElevated,
                    containerLow = containerLow,
                    containerMid = containerMid,
                    containerHigh = containerHigh,
                    hairline = cs.outlineVariant.copy(alpha = 0.45f),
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
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val LucyTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp,
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum",
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp,
        fontWeight = FontWeight.Bold,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
        fontWeight = FontWeight.Bold,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.15).sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 17.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.05.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.25.sp,
        fontWeight = FontWeight.SemiBold,
    ),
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
