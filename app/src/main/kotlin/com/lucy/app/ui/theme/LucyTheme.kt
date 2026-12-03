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
import androidx.compose.ui.text.TextStyle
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

private val DefaultSpec = ThemeCatalog.findOrDefault(ThemeCatalog.DEFAULT_THEME_ID)

val LocalLucySemanticColors = staticCompositionLocalOf { DefaultSpec.semanticColors }
val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalDarkTheme = staticCompositionLocalOf { DefaultSpec.isDark }
val LocalThemeSpec = staticCompositionLocalOf { DefaultSpec }
val LocalMascotConfig = staticCompositionLocalOf { MascotPreferencesConfig.DEFAULT }

private val LucyShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

private val LucyTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.5).sp,
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum",
    ),
    headlineMedium = TextStyle(
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.25).sp,
        fontWeight = FontWeight.Bold,
    ),
    headlineSmall = TextStyle(
        fontSize = 23.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.15).sp,
        fontWeight = FontWeight.Bold,
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.05.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.05.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.25.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.35.sp,
        fontWeight = FontWeight.Medium,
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

    CompositionLocalProvider(
        LocalThemeSpec provides resolvedSpec,
        LocalLucySemanticColors provides resolvedSpec.semanticColors,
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

