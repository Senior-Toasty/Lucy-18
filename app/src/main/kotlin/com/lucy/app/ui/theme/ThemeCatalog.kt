package com.lucy.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.lucy.app.data.prefs.AppearanceMode
import com.lucy.app.data.prefs.ThemePreferencesConfig
import com.lucy.app.data.prefs.UserCustomTheme

enum class ThemeCategory(val label: String) {
    CORE("Core"),
    NATURE("Nature"),
    SPACE("Space"),
    FANTASY("Fantasy"),
    MINIMAL("Minimal"),
    ABSTRACT("Abstract"),
    SEASONAL("Seasonal"),
    NEON("Neon"),
    DARK("Dark"),
    LIGHT("Light"),
    LUXURY("Luxury"),
    TECHNOLOGY("Technology"),
    OCEAN("Ocean"),
    ATMOSPHERIC("Atmospheric"),
    ARTISTIC("Artistic"),
}

enum class ParticleStyle(val label: String) {
    COINS("Floating Coins"),
    STARS("Starlight"),
    SAKURA("Sakura Petals"),
    BUBBLES("Ocean Bubbles"),
    SNOW("Soft Snowfall"),
    SPARKLES("Golden Sparkles"),
    EMBERS("Warm Embers"),
}

enum class ThemeAnimationStyle(val label: String) {
    COINS_TUMBLE("Tumbling Coins"),
    STARFIELD_PARALLAX("Parallax Starfield"),
    AURORA_RIBBONS("Aurora Ribbons"),
    CELESTIAL_ORBITS("Celestial Orbits"),
    FLUID_BOKEH("Fluid Bokeh"),
    GEOMETRIC_TESSELLATION("Geometric Tessellation"),
    OCEAN_CAUSTICS("Ocean Caustics"),
    CYBER_CIRCUIT("Cyber Grid & Pulses"),
    BOTANICAL_DRIFT("Botanical Drift"),
    PRECIPITATION_RAIN_SNOW("Atmospheric Precipitation"),
    VOLUMETRIC_RAYS("Volumetric Light Rays"),
    WATERCOLOR_WASH("Watercolor Blobs"),
    MINIMAL_RIPPLES("Concentric Ripples"),
    LUXURY_PRISM("Faceted Prism Shimmer"),
}

@Immutable
data class ThemeAnimationConfig(
    val style: ThemeAnimationStyle,
    val angleDeg: Float = 0f,
    val frequency: Float = 1.0f,
    val amplitude: Float = 1.0f,
    val speedFactor: Float = 1.0f,
    val motifCount: Int = 14,
    val tertiaryColor: Color? = null,
)

enum class MascotAccessory {
    NONE,
    STAR_PIN,
    LEAF_PIN,
    GLASSES,
    SCARF,
    HEADSET,
}

@Immutable
data class LucyOutfitColors(
    val hoodie: Color,
    val hoodieTrim: Color,
    val backdrop: Color,
    val accent: Color,
    val accessory: MascotAccessory = MascotAccessory.NONE,
)

@Immutable
data class ParticleThemeConfig(
    val style: ParticleStyle,
    val primaryColor: Color,
    val secondaryColor: Color,
)

@Immutable
data class ThemeSpec(
    val id: String,
    val name: String,
    val subtitle: String,
    val category: ThemeCategory,
    val isDark: Boolean,
    val isOnboardingStarter: Boolean = false,
    val isPremium: Boolean = false,
    val requiredLevel: Int = 1,
    val colorScheme: ColorScheme,
    val semanticColors: LucySemanticColors,
    val outfit: LucyOutfitColors,
    val particles: ParticleThemeConfig,
    val animation: ThemeAnimationConfig = ThemeAnimationConfig(
        style = when (particles.style) {
            ParticleStyle.COINS -> ThemeAnimationStyle.COINS_TUMBLE
            ParticleStyle.STARS -> ThemeAnimationStyle.STARFIELD_PARALLAX
            ParticleStyle.SAKURA -> ThemeAnimationStyle.BOTANICAL_DRIFT
            ParticleStyle.BUBBLES -> ThemeAnimationStyle.OCEAN_CAUSTICS
            ParticleStyle.SNOW -> ThemeAnimationStyle.PRECIPITATION_RAIN_SNOW
            ParticleStyle.SPARKLES -> ThemeAnimationStyle.FLUID_BOKEH
            ParticleStyle.EMBERS -> ThemeAnimationStyle.VOLUMETRIC_RAYS
        },
    ),
)

object ThemeCatalog {
    const val DEFAULT_THEME_ID = "classic-lucy"

    private val LightSemantic = LucySemanticColors(
        income = Color(0xFF1B6B46),
        expense = Color(0xFF9A442D),
        warning = Color(0xFF8F5100),
        xp = Color(0xFF503808),
        coins = Color(0xFF8F5100),
        streak = Color(0xFF9A442D),
    )

    private val DarkSemantic = LucySemanticColors(
        income = Color(0xFF7ED9A8),
        expense = Color(0xFFFFB4A1),
        warning = Color(0xFFFFC46B),
        xp = Color(0xFFE6C185),
        coins = Color(0xFFF2CC8F),
        streak = Color(0xFFFFB4A1),
    )

    val themes: List<ThemeSpec> = listOf(
        // --- CORE ---
        ThemeSpec(
            id = "classic-lucy",
            name = "Classic Lucy",
            subtitle = "Warm amber and crisp daylight surfaces",
            category = ThemeCategory.CORE,
            isDark = false,
            isOnboardingStarter = true,
            colorScheme = lightColorScheme(
                primary = Color(0xFF004349),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFF0D5C63),
                onPrimaryContainer = Color(0xFF90D2DA),
                secondary = Color(0xFF9A442D),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFFFC9174),
                onSecondaryContainer = Color(0xFF742814),
                tertiary = Color(0xFF503808),
                onTertiary = Color(0xFFFFFFFF),
                tertiaryContainer = Color(0xFF6A4F1E),
                onTertiaryContainer = Color(0xFFE7C286),
                background = Color(0xFFFAF9F6),
                onBackground = Color(0xFF1A1C1A),
                surface = Color(0xFFFAF9F6),
                onSurface = Color(0xFF1A1C1A),
                surfaceVariant = Color(0xFFDBE4E5),
                onSurfaceVariant = Color(0xFF3F484A),
                outline = Color(0xFF6F797A),
                outlineVariant = Color(0xFFBFC8C9),
                error = Color(0xFFBA1A1A),
                onError = Color(0xFFFFFFFF),
                errorContainer = Color(0xFFFFDAD6),
                onErrorContainer = Color(0xFF93000A),
                surfaceDim = Color(0xFFDBDAD7),
                surfaceBright = Color(0xFFFAF9F6),
                surfaceContainerLowest = Color(0xFFFFFFFF),
                surfaceContainerLow = Color(0xFFF4F3F1),
                surfaceContainer = Color(0xFFEFEEEB),
                surfaceContainerHigh = Color(0xFFE9E8E5),
                surfaceContainerHighest = Color(0xFFE3E2E0),
                inverseSurface = Color(0xFF2F312F),
                inverseOnSurface = Color(0xFFF1F1EE),
                inversePrimary = Color(0xFF8FD1D9),
            ),
            semanticColors = LightSemantic,
            outfit = LucyOutfitColors(
                hoodie = Color(0xFFF6B723),
                hoodieTrim = Color(0xFFD97706),
                backdrop = Color(0xFFFFFBEB),
                accent = Color(0xFF7C3AED),
                accessory = MascotAccessory.STAR_PIN,
            ),
            particles = ParticleThemeConfig(
                style = ParticleStyle.COINS,
                primaryColor = Color(0xFFF59E0B),
                secondaryColor = Color(0xFF7C3AED),
            ),
        ),
        ThemeSpec(
            id = "midnight-indigo",
            name = "Midnight Indigo",
            subtitle = "Deep slate night mode with indigo highlights",
            category = ThemeCategory.CORE,
            isDark = true,
            isOnboardingStarter = true,
            colorScheme = darkColorScheme(
                primary = Color(0xFF818CF8),
                onPrimary = Color(0xFF111338),
                primaryContainer = Color(0xFF312E81),
                onPrimaryContainer = Color(0xFFE0E7FF),
                secondary = Color(0xFFFBBF24),
                onSecondary = Color(0xFF291D00),
                secondaryContainer = Color(0xFF451A03),
                onSecondaryContainer = Color(0xFFFEF3C7),
                background = Color(0xFF0F172A),
                onBackground = Color(0xFFF8FAFC),
                surface = Color(0xFF1E293B),
                onSurface = Color(0xFFF8FAFC),
                surfaceVariant = Color(0xFF334155),
                onSurfaceVariant = Color(0xFFCBD5E1),
                outline = Color(0xFF475569),
                error = Color(0xFFF87171),
                onError = Color(0xFF450A0A),
            ),
            semanticColors = DarkSemantic,
            outfit = LucyOutfitColors(
                hoodie = Color(0xFF4F46E5),
                hoodieTrim = Color(0xFF818CF8),
                backdrop = Color(0xFF1E1B4B),
                accent = Color(0xFFFBBF24),
                accessory = MascotAccessory.STAR_PIN,
            ),
            particles = ParticleThemeConfig(
                style = ParticleStyle.STARS,
                primaryColor = Color(0xFF818CF8),
                secondaryColor = Color(0xFFFBBF24),
            ),
        ),
        ThemeSpec(
            id = "sunlit-gold",
            name = "Sunlit Gold",
            subtitle = "Creamy ivory surfaces with honeyed bronze",
            category = ThemeCategory.CORE,
            isDark = false,
            isOnboardingStarter = false,
            colorScheme = lightColorScheme(
                primary = Color(0xFFB45309),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFFFEF3C7),
                onPrimaryContainer = Color(0xFF451A03),
                secondary = Color(0xFF0F766E),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFFCCFBF1),
                onSecondaryContainer = Color(0xFF134E4A),
                background = Color(0xFFFFFBF2),
                onBackground = Color(0xFF1C1917),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF1C1917),
                surfaceVariant = Color(0xFFF5EBDC),
                onSurfaceVariant = Color(0xFF57534E),
                outline = Color(0xFFD6C7B2),
                error = Color(0xFFDC2626),
                onError = Color(0xFFFFFFFF),
            ),
            semanticColors = LightSemantic,
            outfit = LucyOutfitColors(
                hoodie = Color(0xFFD97706),
                hoodieTrim = Color(0xFF92400E),
                backdrop = Color(0xFFFEF3C7),
                accent = Color(0xFF0F766E),
                accessory = MascotAccessory.GLASSES,
            ),
            particles = ParticleThemeConfig(
                style = ParticleStyle.SPARKLES,
                primaryColor = Color(0xFFD97706),
                secondaryColor = Color(0xFFF59E0B),
            ),
            animation = ThemeAnimationConfig(
                style = ThemeAnimationStyle.LUXURY_PRISM,
                angleDeg = 18f,
                frequency = 1.0f,
                amplitude = 1.0f,
                speedFactor = 0.9f,
                motifCount = 14,
                tertiaryColor = Color(0xFF0F766E),
            ),
        ),

        // --- NATURE ---
        ThemeSpec(
            id = "forest-sage",
            name = "Forest Sage",
            subtitle = "Botanical sage greens and crisp linen",
            category = ThemeCategory.NATURE,
            isDark = false,
            isOnboardingStarter = true,
            colorScheme = lightColorScheme(
                primary = Color(0xFF1E6B52),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFFD1FAE5),
                onPrimaryContainer = Color(0xFF064E3B),
                secondary = Color(0xFFB45309),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFFFEF3C7),
                onSecondaryContainer = Color(0xFF451A03),
                background = Color(0xFFF2F7F4),
                onBackground = Color(0xFF11221B),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF11221B),
                surfaceVariant = Color(0xFFE1ECE5),
                onSurfaceVariant = Color(0xFF3E564B),
                outline = Color(0xFFBBD0C4),
                error = Color(0xFFDC2626),
                onError = Color(0xFFFFFFFF),
            ),
            semanticColors = LightSemantic,
            outfit = LucyOutfitColors(
                hoodie = Color(0xFF1E6B52),
                hoodieTrim = Color(0xFF34D399),
                backdrop = Color(0xFFD1FAE5),
                accent = Color(0xFFD97706),
                accessory = MascotAccessory.LEAF_PIN,
            ),
            particles = ParticleThemeConfig(
                style = ParticleStyle.SPARKLES,
                primaryColor = Color(0xFF10B981),
                secondaryColor = Color(0xFFF59E0B),
            ),
        ),
        ThemeSpec(
            id = "dark-forest",
            name = "Deep Canopy",
            subtitle = "Pine night palette with emerald glow",
            category = ThemeCategory.NATURE,
            isDark = true,
            isOnboardingStarter = false,
            colorScheme = darkColorScheme(
                primary = Color(0xFF34D399),
                onPrimary = Color(0xFF022C22),
                primaryContainer = Color(0xFF065F46),
                onPrimaryContainer = Color(0xFFD1FAE5),
                secondary = Color(0xFFFCD34D),
                onSecondary = Color(0xFF271B00),
                secondaryContainer = Color(0xFF451A03),
                onSecondaryContainer = Color(0xFFFEF3C7),
                background = Color(0xFF091914),
                onBackground = Color(0xFFECFDF5),
                surface = Color(0xFF112921),
                onSurface = Color(0xFFECFDF5),
                surfaceVariant = Color(0xFF1C3D32),
                onSurfaceVariant = Color(0xFFA7F3D0),
                outline = Color(0xFF2D5B4B),
                error = Color(0xFFF87171),
                onError = Color(0xFF450A0A),
            ),
            semanticColors = DarkSemantic,
            outfit = LucyOutfitColors(
                hoodie = Color(0xFF059669),
                hoodieTrim = Color(0xFF34D399),
                backdrop = Color(0xFF064E3B),
                accent = Color(0xFFFCD34D),
                accessory = MascotAccessory.LEAF_PIN,
            ),
            particles = ParticleThemeConfig(
                style = ParticleStyle.SPARKLES,
                primaryColor = Color(0xFF34D399),
                secondaryColor = Color(0xFFFCD34D),
            ),
        ),
        ThemeSpec(
            id = "ocean-breeze",
            name = "Ocean Breeze",
            subtitle = "Coastal cerulean blues and sunlit foam",
            category = ThemeCategory.NATURE,
            isDark = false,
            isOnboardingStarter = false,
            colorScheme = lightColorScheme(
                primary = Color(0xFF0369A1),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFFE0F2FE),
                onPrimaryContainer = Color(0xFF0C4A6E),
                secondary = Color(0xFF0F766E),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFFCCFBF1),
                onSecondaryContainer = Color(0xFF134E4A),
                background = Color(0xFFF0F8FF),
                onBackground = Color(0xFF0C2233),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF0C2233),
                surfaceVariant = Color(0xFFDFEEF8),
                onSurfaceVariant = Color(0xFF3B5A70),
                outline = Color(0xFFBDD7EA),
                error = Color(0xFFDC2626),
                onError = Color(0xFFFFFFFF),
            ),
            semanticColors = LightSemantic,
            outfit = LucyOutfitColors(
                hoodie = Color(0xFF0284C7),
                hoodieTrim = Color(0xFF38BDF8),
                backdrop = Color(0xFFE0F2FE),
                accent = Color(0xFF0D9488),
                accessory = MascotAccessory.GLASSES,
            ),
            particles = ParticleThemeConfig(
                style = ParticleStyle.BUBBLES,
                primaryColor = Color(0xFF0EA5E9),
                secondaryColor = Color(0xFF14B8A6),
            ),
            animation = ThemeAnimationConfig(
                style = ThemeAnimationStyle.OCEAN_CAUSTICS,
                angleDeg = -10f,
                frequency = 1.1f,
                amplitude = 1.05f,
                speedFactor = 0.95f,
                motifCount = 16,
                tertiaryColor = Color(0xFF38BDF8),
            ),
        ),

        // --- SPACE ---
        ThemeSpec(
            id = "starlight-violet",
            name = "Starlight Violet",
            subtitle = "Nebula amethyst surfaces with silver stars",
            category = ThemeCategory.SPACE,
            isDark = true,
            isOnboardingStarter = false,
            colorScheme = darkColorScheme(
                primary = Color(0xFFC084FC),
                onPrimary = Color(0xFF270847),
                primaryContainer = Color(0xFF581C87),
                onPrimaryContainer = Color(0xFFF3E8FF),
                secondary = Color(0xFF38BDF8),
                onSecondary = Color(0xFF04263A),
                secondaryContainer = Color(0xFF0C4A6E),
                onSecondaryContainer = Color(0xFFE0F2FE),
                background = Color(0xFF130D21),
                onBackground = Color(0xFFF5F3FF),
                surface = Color(0xFF1F1734),
                onSurface = Color(0xFFF5F3FF),
                surfaceVariant = Color(0xFF31264E),
                onSurfaceVariant = Color(0xFFD8CCEE),
                outline = Color(0xFF4C3C73),
                error = Color(0xFFF87171),
                onError = Color(0xFF450A0A),
            ),
            semanticColors = DarkSemantic,
            outfit = LucyOutfitColors(
                hoodie = Color(0xFF7E22CE),
                hoodieTrim = Color(0xFFC084FC),
                backdrop = Color(0xFF2E1065),
                accent = Color(0xFF38BDF8),
                accessory = MascotAccessory.STAR_PIN,
            ),
            particles = ParticleThemeConfig(
                style = ParticleStyle.STARS,
                primaryColor = Color(0xFFC084FC),
                secondaryColor = Color(0xFF38BDF8),
            ),
        ),
        ThemeSpec(
            id = "aurora-night",
            name = "Aurora Night",
            subtitle = "Polar twilight with teal and emerald ribbons",
            category = ThemeCategory.SPACE,
            isDark = true,
            isOnboardingStarter = false,
            colorScheme = darkColorScheme(
                primary = Color(0xFF2DD4BF),
                onPrimary = Color(0xFF022B28),
                primaryContainer = Color(0xFF115E59),
                onPrimaryContainer = Color(0xFFCCFBF1),
                secondary = Color(0xFFA78BFA),
                onSecondary = Color(0xFF1E103C),
                secondaryContainer = Color(0xFF4C1D95),
                onSecondaryContainer = Color(0xFFEDE9FE),
                background = Color(0xFF08141E),
                onBackground = Color(0xFFF0FDFA),
                surface = Color(0xFF102332),
                onSurface = Color(0xFFF0FDFA),
                surfaceVariant = Color(0xFF1C374B),
                onSurfaceVariant = Color(0xFFBCE6E4),
                outline = Color(0xFF2E536E),
                error = Color(0xFFF87171),
                onError = Color(0xFF450A0A),
            ),
            semanticColors = DarkSemantic,
            outfit = LucyOutfitColors(
                hoodie = Color(0xFF0D9488),
                hoodieTrim = Color(0xFF2DD4BF),
                backdrop = Color(0xFF134E4A),
                accent = Color(0xFFA78BFA),
                accessory = MascotAccessory.SCARF,
            ),
            particles = ParticleThemeConfig(
                style = ParticleStyle.STARS,
                primaryColor = Color(0xFF2DD4BF),
                secondaryColor = Color(0xFFA78BFA),
            ),
            animation = ThemeAnimationConfig(
                style = ThemeAnimationStyle.AURORA_RIBBONS,
                angleDeg = 12f,
                frequency = 1.15f,
                amplitude = 1.2f,
                speedFactor = 0.9f,
                motifCount = 16,
                tertiaryColor = Color(0xFF34D399),
            ),
        ),
        ThemeSpec(
            id = "solar-flare",
            name = "Solar Flare",
            subtitle = "Radiant tangerine accents on clean parchment",
            category = ThemeCategory.SPACE,
            isDark = false,
            isOnboardingStarter = false,
            colorScheme = lightColorScheme(
                primary = Color(0xFFC2410C),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFFFFEDD5),
                onPrimaryContainer = Color(0xFF7C2D12),
                secondary = Color(0xFFB45309),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFFFEF3C7),
                onSecondaryContainer = Color(0xFF451A03),
                background = Color(0xFFFFF8F3),
                onBackground = Color(0xFF23140D),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF23140D),
                surfaceVariant = Color(0xFFF7E6DA),
                onSurfaceVariant = Color(0xFF634334),
                outline = Color(0xFFE2C6B5),
                error = Color(0xFFDC2626),
                onError = Color(0xFFFFFFFF),
            ),
            semanticColors = LightSemantic,
            outfit = LucyOutfitColors(
                hoodie = Color(0xFFEA580C),
                hoodieTrim = Color(0xFFFBBF24),
                backdrop = Color(0xFFFFEDD5),
                accent = Color(0xFFD97706),
                accessory = MascotAccessory.GLASSES,
            ),
            particles = ParticleThemeConfig(
                style = ParticleStyle.EMBERS,
                primaryColor = Color(0xFFF97316),
                secondaryColor = Color(0xFFF59E0B),
            ),
            animation = ThemeAnimationConfig(
                style = ThemeAnimationStyle.VOLUMETRIC_RAYS,
                angleDeg = 28f,
                frequency = 1.1f,
                amplitude = 1.15f,
                speedFactor = 0.95f,
                motifCount = 14,
                tertiaryColor = Color(0xFFFBBF24),
            ),
        ),

        // --- SEASONAL ---
        ThemeSpec(
            id = "sakura-blossom",
            name = "Sakura Blossom",
            subtitle = "Soft cherry blossom rose and warm porcelain",
            category = ThemeCategory.SEASONAL,
            isDark = false,
            isOnboardingStarter = true,
            colorScheme = lightColorScheme(
                primary = Color(0xFFBE185D),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFFFCE7F3),
                onPrimaryContainer = Color(0xFF831843),
                secondary = Color(0xFF9333EA),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFFF3E8FF),
                onSecondaryContainer = Color(0xFF581C87),
                background = Color(0xFFFFF6F9),
                onBackground = Color(0xFF28121C),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF28121C),
                surfaceVariant = Color(0xFFF7E3EB),
                onSurfaceVariant = Color(0xFF664253),
                outline = Color(0xFFE6C2D2),
                error = Color(0xFFDC2626),
                onError = Color(0xFFFFFFFF),
            ),
            semanticColors = LightSemantic,
            outfit = LucyOutfitColors(
                hoodie = Color(0xFFEC4899),
                hoodieTrim = Color(0xFFF9A8D4),
                backdrop = Color(0xFFFCE7F3),
                accent = Color(0xFF9333EA),
                accessory = MascotAccessory.STAR_PIN,
            ),
            particles = ParticleThemeConfig(
                style = ParticleStyle.SAKURA,
                primaryColor = Color(0xFFF472B6),
                secondaryColor = Color(0xFFFBCFE8),
            ),
        ),
        ThemeSpec(
            id = "autumn-maple",
            name = "Autumn Maple",
            subtitle = "Spiced cinnamon and warm harvest cream",
            category = ThemeCategory.SEASONAL,
            isDark = false,
            isOnboardingStarter = false,
            colorScheme = lightColorScheme(
                primary = Color(0xFF9A3412),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFFFFEDD5),
                onPrimaryContainer = Color(0xFF431407),
                secondary = Color(0xFF854D0E),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFFFEF9C3),
                onSecondaryContainer = Color(0xFF422006),
                background = Color(0xFFFCF7F1),
                onBackground = Color(0xFF261710),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF261710),
                surfaceVariant = Color(0xFFF2E6DA),
                onSurfaceVariant = Color(0xFF5D4639),
                outline = Color(0xFFDCC7B6),
                error = Color(0xFFDC2626),
                onError = Color(0xFFFFFFFF),
            ),
            semanticColors = LightSemantic,
            outfit = LucyOutfitColors(
                hoodie = Color(0xFFB45309),
                hoodieTrim = Color(0xFFF59E0B),
                backdrop = Color(0xFFFEF3C7),
                accent = Color(0xFF9A3412),
                accessory = MascotAccessory.SCARF,
            ),
            particles = ParticleThemeConfig(
                style = ParticleStyle.EMBERS,
                primaryColor = Color(0xFFD97706),
                secondaryColor = Color(0xFFEA580C),
            ),
            animation = ThemeAnimationConfig(
                style = ThemeAnimationStyle.BOTANICAL_DRIFT,
                angleDeg = 16f,
                frequency = 1.0f,
                amplitude = 1.15f,
                speedFactor = 0.85f,
                motifCount = 16,
                tertiaryColor = Color(0xFFF59E0B),
            ),
        ),
        ThemeSpec(
            id = "winter-hearth",
            name = "Winter Hearth",
            subtitle = "Fireside cocoa dark mode with frosty accents",
            category = ThemeCategory.SEASONAL,
            isDark = true,
            isOnboardingStarter = false,
            colorScheme = darkColorScheme(
                primary = Color(0xFF7DD3FC),
                onPrimary = Color(0xFF062538),
                primaryContainer = Color(0xFF075985),
                onPrimaryContainer = Color(0xFFE0F2FE),
                secondary = Color(0xFFFDBA74),
                onSecondary = Color(0xFF3A1802),
                secondaryContainer = Color(0xFF7C2D12),
                onSecondaryContainer = Color(0xFFFFEDD5),
                background = Color(0xFF141821),
                onBackground = Color(0xFFF1F5F9),
                surface = Color(0xFF1F2633),
                onSurface = Color(0xFFF1F5F9),
                surfaceVariant = Color(0xFF303A4D),
                onSurfaceVariant = Color(0xFFCBD5E1),
                outline = Color(0xFF495770),
                error = Color(0xFFF87171),
                onError = Color(0xFF450A0A),
            ),
            semanticColors = DarkSemantic,
            outfit = LucyOutfitColors(
                hoodie = Color(0xFF0284C7),
                hoodieTrim = Color(0xFFBAE6FD),
                backdrop = Color(0xFF0C4A6E),
                accent = Color(0xFFFDBA74),
                accessory = MascotAccessory.SCARF,
            ),
            particles = ParticleThemeConfig(
                style = ParticleStyle.SNOW,
                primaryColor = Color(0xFFE0F2FE),
                secondaryColor = Color(0xFF7DD3FC),
            ),
        ),

        // --- NEON ---
        ThemeSpec(
            id = "cyber-mint",
            name = "Cyber Mint",
            subtitle = "Dark obsidian canvas with crisp mint neon",
            category = ThemeCategory.NEON,
            isDark = true,
            isOnboardingStarter = false,
            colorScheme = darkColorScheme(
                primary = Color(0xFF2EE6A6),
                onPrimary = Color(0xFF022619),
                primaryContainer = Color(0xFF065F46),
                onPrimaryContainer = Color(0xFFD1FAE5),
                secondary = Color(0xFF22D3EE),
                onSecondary = Color(0xFF022730),
                secondaryContainer = Color(0xFF155E75),
                onSecondaryContainer = Color(0xFFCFFAFE),
                background = Color(0xFF090E14),
                onBackground = Color(0xFFECFEFF),
                surface = Color(0xFF111A24),
                onSurface = Color(0xFFECFEFF),
                surfaceVariant = Color(0xFF1C2A39),
                onSurfaceVariant = Color(0xFFA5D8E6),
                outline = Color(0xFF2B4157),
                error = Color(0xFFF87171),
                onError = Color(0xFF450A0A),
            ),
            semanticColors = DarkSemantic,
            outfit = LucyOutfitColors(
                hoodie = Color(0xFF059669),
                hoodieTrim = Color(0xFF2EE6A6),
                backdrop = Color(0xFF064E3B),
                accent = Color(0xFF22D3EE),
                accessory = MascotAccessory.HEADSET,
            ),
            particles = ParticleThemeConfig(
                style = ParticleStyle.COINS,
                primaryColor = Color(0xFF2EE6A6),
                secondaryColor = Color(0xFF22D3EE),
            ),
            animation = ThemeAnimationConfig(
                style = ThemeAnimationStyle.CYBER_CIRCUIT,
                angleDeg = 0f,
                frequency = 1.25f,
                amplitude = 1.0f,
                speedFactor = 1.1f,
                motifCount = 16,
                tertiaryColor = Color(0xFF34D399),
            ),
        ),
        ThemeSpec(
            id = "neon-arcade",
            name = "Neon Arcade",
            subtitle = "Retro synthwave magenta and cyan night mode",
            category = ThemeCategory.NEON,
            isDark = true,
            isOnboardingStarter = false,
            colorScheme = darkColorScheme(
                primary = Color(0xFFF472B6),
                onPrimary = Color(0xFF3A0420),
                primaryContainer = Color(0xFF831843),
                onPrimaryContainer = Color(0xFFFCE7F3),
                secondary = Color(0xFF22D3EE),
                onSecondary = Color(0xFF022630),
                secondaryContainer = Color(0xFF164E63),
                onSecondaryContainer = Color(0xFFCFFAFE),
                background = Color(0xFF120A1E),
                onBackground = Color(0xFFFDF2F8),
                surface = Color(0xFF1D1230),
                onSurface = Color(0xFFFDF2F8),
                surfaceVariant = Color(0xFF2E1E4A),
                onSurfaceVariant = Color(0xFFEBC6DE),
                outline = Color(0xFF4A3370),
                error = Color(0xFFF87171),
                onError = Color(0xFF450A0A),
            ),
            semanticColors = DarkSemantic,
            outfit = LucyOutfitColors(
                hoodie = Color(0xFFDB2777),
                hoodieTrim = Color(0xFF22D3EE),
                backdrop = Color(0xFF500724),
                accent = Color(0xFF22D3EE),
                accessory = MascotAccessory.HEADSET,
            ),
            particles = ParticleThemeConfig(
                style = ParticleStyle.SPARKLES,
                primaryColor = Color(0xFFF472B6),
                secondaryColor = Color(0xFF22D3EE),
            ),
            animation = ThemeAnimationConfig(
                style = ThemeAnimationStyle.GEOMETRIC_TESSELLATION,
                angleDeg = 30f,
                frequency = 1.3f,
                amplitude = 1.05f,
                speedFactor = 1.15f,
                motifCount = 16,
                tertiaryColor = Color(0xFFA855F7),
            ),
        ),
        ThemeSpec(
            id = "electric-berry",
            name = "Electric Berry",
            subtitle = "Bright lilac daylight with bold plum accents",
            category = ThemeCategory.NEON,
            isDark = false,
            isOnboardingStarter = false,
            colorScheme = lightColorScheme(
                primary = Color(0xFF7E22CE),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFFF3E8FF),
                onPrimaryContainer = Color(0xFF3B0764),
                secondary = Color(0xFF0369A1),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFFE0F2FE),
                onSecondaryContainer = Color(0xFF0C4A6E),
                background = Color(0xFFF7F4FF),
                onBackground = Color(0xFF1C1030),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF1C1030),
                surfaceVariant = Color(0xFFEAE2FA),
                onSurfaceVariant = Color(0xFF4E3D70),
                outline = Color(0xFFCDBCEB),
                error = Color(0xFFDC2626),
                onError = Color(0xFFFFFFFF),
            ),
            semanticColors = LightSemantic,
            outfit = LucyOutfitColors(
                hoodie = Color(0xFF7E22CE),
                hoodieTrim = Color(0xFFA855F7),
                backdrop = Color(0xFFF3E8FF),
                accent = Color(0xFF0284C7),
                accessory = MascotAccessory.HEADSET,
            ),
            particles = ParticleThemeConfig(
                style = ParticleStyle.BUBBLES,
                primaryColor = Color(0xFFA855F7),
                secondaryColor = Color(0xFF0EA5E9),
            ),
        ),
    ) + ExpandedThemesCatalog.themes

    private val themesById: Map<String, ThemeSpec> = themes.associateBy { it.id }

    val onboardingThemes: List<ThemeSpec> = themes.filter { it.isOnboardingStarter }

    fun customSpecsFor(customThemes: List<UserCustomTheme>): List<ThemeSpec> =
        customThemes.map { ThemePaletteBuilder.buildUserCustomTheme(it) }

    fun allThemes(customThemes: List<UserCustomTheme>): List<ThemeSpec> =
        if (customThemes.isEmpty()) themes else customSpecsFor(customThemes) + themes

    fun findOrDefault(
        themeId: String?,
        customThemes: List<UserCustomTheme> = emptyList(),
    ): ThemeSpec {
        val cleanId = themeId?.trim()
        if (!cleanId.isNullOrEmpty() && customThemes.isNotEmpty()) {
            val customMatch = customThemes.firstOrNull { it.id == cleanId }
            if (customMatch != null) {
                return ThemePaletteBuilder.buildUserCustomTheme(customMatch)
            }
        }
        return themesById[cleanId] ?: themesById.getValue(DEFAULT_THEME_ID)
    }

    fun byCategory(category: ThemeCategory?): List<ThemeSpec> =
        if (category == null) themes else themes.filter { it.category == category }

    fun isKnownTheme(
        themeId: String?,
        customThemes: List<UserCustomTheme> = emptyList(),
    ): Boolean {
        val cleanId = themeId?.trim() ?: return false
        return themesById.containsKey(cleanId) || customThemes.any { it.id == cleanId }
    }

    fun isThemeUnlocked(
        theme: ThemeSpec,
        userLevel: Int,
        isFullUnlock: Boolean,
    ): Boolean {
        if (theme.id.startsWith("custom-")) return true
        if (isFullUnlock) return true
        if (!theme.isPremium) return true
        return userLevel >= theme.requiredLevel
    }

    fun filterThemes(
        query: String = "",
        category: ThemeCategory? = null,
        polarityDark: Boolean? = null,
        favoritesOnly: Boolean = false,
        favoriteIds: Set<String> = emptySet(),
        accessFilter: ThemeAccessFilter = ThemeAccessFilter.ALL,
        userLevel: Int = 1,
        isFullUnlock: Boolean = false,
        dominantColor: DominantColorFamily? = null,
        customOnly: Boolean = false,
        customThemes: List<ThemeSpec> = emptyList(),
    ): List<ThemeSpec> {
        val compiledQuery = ThemeColorSearch.compileQuery(query)
        val pool = if (customThemes.isEmpty()) themes else customThemes + themes
        if (compiledQuery.isEmpty) {
            return pool.filter { spec ->
                (!customOnly || spec.id.startsWith("custom-")) &&
                    (category == null || spec.category == category) &&
                    (polarityDark == null || spec.isDark == polarityDark) &&
                    (!favoritesOnly || favoriteIds.contains(spec.id)) &&
                    when (accessFilter) {
                        ThemeAccessFilter.ALL -> true
                        ThemeAccessFilter.UNLOCKED -> isThemeUnlocked(spec, userLevel, isFullUnlock)
                        ThemeAccessFilter.PREMIUM -> spec.isPremium
                    } &&
                    ThemeColorSearch.matchesDominantColor(spec, dominantColor)
            }
        }
        val matched = ArrayList<Pair<ThemeSpec, Int>>()
        for (spec in pool) {
            if (customOnly && !spec.id.startsWith("custom-")) continue
            if (category != null && spec.category != category) continue
            if (polarityDark != null && spec.isDark != polarityDark) continue
            if (favoritesOnly && !favoriteIds.contains(spec.id)) continue
            val matchesAccess = when (accessFilter) {
                ThemeAccessFilter.ALL -> true
                ThemeAccessFilter.UNLOCKED -> isThemeUnlocked(spec, userLevel, isFullUnlock)
                ThemeAccessFilter.PREMIUM -> spec.isPremium
            }
            if (!matchesAccess) continue
            if (!ThemeColorSearch.matchesDominantColor(spec, dominantColor)) continue
            val score = ThemeColorSearch.scoreCompiledMatch(spec, compiledQuery)
            if (score > 0) {
                matched.add(spec to score)
            }
        }
        matched.sortByDescending { it.second }
        return matched.map { it.first }
    }

    fun resolveEffectiveTheme(
        themeId: String?,
        appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
        systemIsDark: Boolean = false,
        customColorHex: String? = null,
    ): ThemeSpec = resolveEffectiveTheme(
        config = ThemePreferencesConfig(
            themeId = themeId ?: DEFAULT_THEME_ID,
            appearanceMode = appearanceMode,
            customPrimaryHex = customColorHex,
        ),
        systemIsDark = systemIsDark,
    )

    fun resolveEffectiveTheme(
        config: ThemePreferencesConfig,
        systemIsDark: Boolean = false,
    ): ThemeSpec {
        val base = findOrDefault(config.themeId, config.customThemes)
        val targetIsDark = when (config.appearanceMode) {
            AppearanceMode.LIGHT -> false
            AppearanceMode.DARK -> true
            AppearanceMode.SYSTEM -> systemIsDark
        }
        val customPrimary = ThemeColorSearch.parseHexColorOrNull(config.customPrimaryHex)
        val customAccent = ThemeColorSearch.parseHexColorOrNull(config.customAccentHex)
        val customBackground = ThemeColorSearch.parseHexColorOrNull(config.customBackgroundHex)
        val customSurface = ThemeColorSearch.parseHexColorOrNull(config.customSurfaceHex)
        return ThemePaletteBuilder.adaptSpec(
            base = base,
            targetIsDark = targetIsDark,
            customColor = customPrimary,
            customAccent = customAccent,
            customBackground = customBackground,
            customSurface = customSurface,
            colorIntensity = config.colorIntensity,
        )
    }

    fun onboardingSearchThemes(
        query: String,
        targetIsDark: Boolean? = null,
        limit: Int = 24,
    ): List<ThemeSpec> {
        val compiledQuery = ThemeColorSearch.compileQuery(query)
        if (compiledQuery.isEmpty) {
            val starters = if (targetIsDark == null) {
                onboardingThemes
            } else {
                onboardingThemes.sortedByDescending { if (it.isDark == targetIsDark) 1 else 0 }
            }
            return starters.take(limit)
        }
        val matched = ArrayList<Pair<ThemeSpec, Int>>()
        for (spec in themes) {
            if (!isThemeUnlocked(spec, userLevel = 1, isFullUnlock = false)) continue
            val baseScore = ThemeColorSearch.scoreCompiledMatch(spec, compiledQuery)
            if (baseScore > 0) {
                val polarityBonus = if (targetIsDark != null && spec.isDark == targetIsDark) 10 else 0
                matched.add(spec to (baseScore + polarityBonus))
            }
        }
        matched.sortByDescending { it.second }
        return matched.take(limit).map { it.first }
    }
}

enum class ThemeAccessFilter(val label: String) {
    ALL("All"),
    UNLOCKED("Unlocked"),
    PREMIUM("Premium"),
}
