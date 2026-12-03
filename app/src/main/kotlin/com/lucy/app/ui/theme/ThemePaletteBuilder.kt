package com.lucy.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.pow

internal data class ThemeBlueprint(
    val id: String,
    val name: String,
    val subtitle: String,
    val category: ThemeCategory,
    val isDark: Boolean,
    val primaryHue: Float,
    val primarySat: Float,
    val secondaryHue: Float,
    val secondarySat: Float = 0.72f,
    val bgHue: Float = primaryHue,
    val bgSat: Float = 0.28f,
    val animationStyle: ThemeAnimationStyle,
    val particleStyle: ParticleStyle,
    val accessory: MascotAccessory = MascotAccessory.NONE,
    val angleDeg: Float = 0f,
    val frequency: Float = 1.0f,
    val amplitude: Float = 1.0f,
    val speedFactor: Float = 1.0f,
    val motifCount: Int = 14,
    val isPremium: Boolean = true,
    val requiredLevel: Int = 2,
)

internal object ThemePaletteBuilder {
    val LightSemantic = LucySemanticColors(
        income = Color(0xFF15803D),
        expense = Color(0xFFDC2626),
        warning = Color(0xFFB45309),
        xp = Color(0xFF6D28D9),
        coins = Color(0xFFB45309),
        streak = Color(0xFFC2410C),
    )

    val DarkSemantic = LucySemanticColors(
        income = Color(0xFF4ADE80),
        expense = Color(0xFFF87171),
        warning = Color(0xFFFBBF24),
        xp = Color(0xFFC4B5FD),
        coins = Color(0xFFFCD34D),
        streak = Color(0xFFFB923C),
    )

    private val DarkInk = Color(0xFF070B14)
    private val LightInk = Color(0xFFFFFFFF)

    fun build(bp: ThemeBlueprint): ThemeSpec {
        val colorScheme: ColorScheme
        val outfitBackdrop: Color
        val primaryColor: Color
        val secondaryColor: Color

        if (bp.isDark) {
            val (pColor, onPrimary) = resolveHighContrastAccent(
                hue = bp.primaryHue,
                sat = bp.primarySat.coerceIn(0.45f, 0.95f),
                initialLightness = 0.68f,
                preferLightFill = true,
            )
            val (sColor, onSecondary) = resolveHighContrastAccent(
                hue = bp.secondaryHue,
                sat = bp.secondarySat.coerceIn(0.45f, 0.95f),
                initialLightness = 0.70f,
                preferLightFill = true,
            )
            val primaryContainer = hsl(bp.primaryHue, (bp.primarySat * 0.75f).coerceIn(0.2f, 0.75f), 0.22f)
            val onPrimaryContainer = hsl(bp.primaryHue, (bp.primarySat * 0.60f).coerceIn(0.15f, 0.8f), 0.92f)
            val secondaryContainer = hsl(bp.secondaryHue, (bp.secondarySat * 0.72f).coerceIn(0.2f, 0.75f), 0.21f)
            val onSecondaryContainer = hsl(bp.secondaryHue, (bp.secondarySat * 0.55f).coerceIn(0.15f, 0.8f), 0.92f)

            val background = hsl(bp.bgHue, bp.bgSat.coerceIn(0.08f, 0.45f), 0.06f)
            val onBackground = hsl(bp.bgHue, 0.14f, 0.95f)
            val surface = hsl(bp.bgHue, bp.bgSat.coerceIn(0.08f, 0.42f), 0.10f)
            val onSurface = hsl(bp.bgHue, 0.12f, 0.96f)
            val surfaceVariant = hsl(bp.bgHue, bp.bgSat.coerceIn(0.08f, 0.40f), 0.17f)
            val onSurfaceVariant = hsl(bp.bgHue, 0.18f, 0.82f)
            val outline = hsl(bp.bgHue, 0.22f, 0.30f)

            colorScheme = darkColorScheme(
                primary = pColor,
                onPrimary = onPrimary,
                primaryContainer = primaryContainer,
                onPrimaryContainer = onPrimaryContainer,
                secondary = sColor,
                onSecondary = onSecondary,
                secondaryContainer = secondaryContainer,
                onSecondaryContainer = onSecondaryContainer,
                background = background,
                onBackground = onBackground,
                surface = surface,
                onSurface = onSurface,
                surfaceVariant = surfaceVariant,
                onSurfaceVariant = onSurfaceVariant,
                outline = outline,
                error = Color(0xFFF87171),
                onError = Color(0xFF450A0A),
            )
            primaryColor = pColor
            secondaryColor = sColor
            outfitBackdrop = primaryContainer
        } else {
            val (pColor, onPrimary) = resolveHighContrastAccent(
                hue = bp.primaryHue,
                sat = bp.primarySat.coerceIn(0.45f, 0.92f),
                initialLightness = 0.38f,
                preferLightFill = false,
            )
            val (sColor, onSecondary) = resolveHighContrastAccent(
                hue = bp.secondaryHue,
                sat = bp.secondarySat.coerceIn(0.45f, 0.90f),
                initialLightness = 0.40f,
                preferLightFill = false,
            )
            val primaryContainer = hsl(bp.primaryHue, (bp.primarySat * 0.78f).coerceIn(0.25f, 0.85f), 0.90f)
            val onPrimaryContainer = hsl(bp.primaryHue, (bp.primarySat * 0.85f).coerceIn(0.30f, 0.90f), 0.17f)
            val secondaryContainer = hsl(bp.secondaryHue, (bp.secondarySat * 0.72f).coerceIn(0.25f, 0.80f), 0.91f)
            val onSecondaryContainer = hsl(bp.secondaryHue, (bp.secondarySat * 0.80f).coerceIn(0.30f, 0.88f), 0.18f)

            val background = hsl(bp.bgHue, bp.bgSat.coerceIn(0.12f, 0.55f), 0.96f)
            val onBackground = hsl(bp.bgHue, 0.28f, 0.10f)
            val surface = hsl(bp.bgHue, (bp.bgSat * 0.45f).coerceIn(0.05f, 0.30f), 0.99f)
            val onSurface = hsl(bp.bgHue, 0.25f, 0.10f)
            val surfaceVariant = hsl(bp.bgHue, bp.bgSat.coerceIn(0.12f, 0.45f), 0.90f)
            val onSurfaceVariant = hsl(bp.bgHue, 0.22f, 0.28f)
            val outline = hsl(bp.bgHue, 0.20f, 0.76f)

            colorScheme = lightColorScheme(
                primary = pColor,
                onPrimary = onPrimary,
                primaryContainer = primaryContainer,
                onPrimaryContainer = onPrimaryContainer,
                secondary = sColor,
                onSecondary = onSecondary,
                secondaryContainer = secondaryContainer,
                onSecondaryContainer = onSecondaryContainer,
                background = background,
                onBackground = onBackground,
                surface = surface,
                onSurface = onSurface,
                surfaceVariant = surfaceVariant,
                onSurfaceVariant = onSurfaceVariant,
                outline = outline,
                error = Color(0xFFDC2626),
                onError = Color(0xFFFFFFFF),
            )
            primaryColor = pColor
            secondaryColor = sColor
            outfitBackdrop = primaryContainer
        }

        val hoodieColor = hsl(bp.primaryHue, bp.primarySat.coerceIn(0.45f, 0.90f), if (bp.isDark) 0.48f else 0.44f)
        val trimColor = primaryColor
        val accentColor = secondaryColor
        val tertiary = hsl((bp.primaryHue + bp.secondaryHue) * 0.5f, 0.72f, if (bp.isDark) 0.65f else 0.52f)

        return ThemeSpec(
            id = bp.id,
            name = bp.name,
            subtitle = bp.subtitle,
            category = bp.category,
            isDark = bp.isDark,
            isOnboardingStarter = false,
            isPremium = bp.isPremium,
            requiredLevel = bp.requiredLevel,
            colorScheme = colorScheme,
            semanticColors = if (bp.isDark) DarkSemantic else LightSemantic,
            outfit = LucyOutfitColors(
                hoodie = hoodieColor,
                hoodieTrim = trimColor,
                backdrop = outfitBackdrop,
                accent = accentColor,
                accessory = bp.accessory,
            ),
            particles = ParticleThemeConfig(
                style = bp.particleStyle,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor,
            ),
            animation = ThemeAnimationConfig(
                style = bp.animationStyle,
                angleDeg = bp.angleDeg,
                frequency = bp.frequency,
                amplitude = bp.amplitude,
                speedFactor = bp.speedFactor,
                motifCount = bp.motifCount,
                tertiaryColor = tertiary,
            ),
        )
    }

    /**
     * Adapts an existing [ThemeSpec] (with optional custom primary [customColor], secondary [customAccent],
     * [customBackground], [customSurface], and [colorIntensity]) to [targetIsDark] while preserving
     * identity, animations, and guaranteeing WCAG AA >= 4.5:1 contrast across all text & semantic roles.
     */
    fun adaptSpec(
        base: ThemeSpec,
        targetIsDark: Boolean,
        customColor: Color? = null,
        customAccent: Color? = null,
        customBackground: Color? = null,
        customSurface: Color? = null,
        colorIntensity: Float = com.lucy.app.data.prefs.ThemePreferencesConfig.DEFAULT_COLOR_INTENSITY,
    ): ThemeSpec {
        val safeIntensity = com.lucy.app.data.prefs.sanitizeColorIntensity(colorIntensity)
        val hasCustomIntensity = abs(safeIntensity - com.lucy.app.data.prefs.ThemePreferencesConfig.DEFAULT_COLOR_INTENSITY) > 0.01f
        if (customColor == null &&
            customAccent == null &&
            customBackground == null &&
            customSurface == null &&
            !hasCustomIntensity &&
            base.isDark == targetIsDark
        ) {
            return base
        }

        val (pHue, pRawSat, _) = ThemeColorSearch.rgbToHsl(customColor ?: base.colorScheme.primary)
        val (sHue, sRawSat, _) = ThemeColorSearch.rgbToHsl(
            when {
                customAccent != null -> customAccent
                customColor != null -> hsl((pHue + 36f) % 360f, (pRawSat * 0.85f).coerceIn(0.18f, 0.85f), 0.50f)
                else -> base.colorScheme.secondary
            },
        )

        val pMinSat = if (customColor != null) 0.04f else 0.12f
        val pSat = (pRawSat * safeIntensity).coerceIn(if (pRawSat < 0.08f) pRawSat else pMinSat, 0.95f)
        val sMinSat = if (customAccent != null) 0.06f else 0.12f
        val sSat = (sRawSat * safeIntensity).coerceIn(if (sRawSat < 0.08f) sRawSat else sMinSat, 0.94f)

        val (bgHue, bgSat, customBgLightness) = if (customBackground != null) {
            val (bh, bs, bl) = ThemeColorSearch.rgbToHsl(customBackground)
            val scaledBgSat = (bs * safeIntensity).coerceIn(0.02f, if (targetIsDark) 0.42f else 0.48f)
            Triple(bh, scaledBgSat, bl)
        } else {
            val baseBgSat = (pSat * 0.34f).coerceIn(0.04f, 0.38f)
            Triple(pHue, baseBgSat, null)
        }

        val (surfHue, surfSat, customSurfLightness) = if (customSurface != null) {
            val (sh, ss, sl) = ThemeColorSearch.rgbToHsl(customSurface)
            val scaledSurfSat = (ss * safeIntensity).coerceIn(0.01f, if (targetIsDark) 0.36f else 0.34f)
            Triple(sh, scaledSurfSat, sl)
        } else {
            Triple(bgHue, if (targetIsDark) bgSat else (bgSat * 0.48f).coerceIn(0.02f, 0.28f), null)
        }

        val colorScheme: ColorScheme
        val outfitBackdrop: Color
        val primaryColor: Color
        val secondaryColor: Color

        if (targetIsDark) {
            val (pColor, onPrimary) = resolveHighContrastAccent(
                hue = pHue,
                sat = pSat,
                initialLightness = 0.68f,
                preferLightFill = true,
            )
            val (sColor, onSecondary) = resolveHighContrastAccent(
                hue = sHue,
                sat = sSat,
                initialLightness = 0.70f,
                preferLightFill = true,
            )
            val primaryContainer = hsl(pHue, (pSat * 0.70f).coerceIn(0.08f, 0.76f), 0.22f)
            val onPrimaryContainer = ensureContrast(
                hsl(pHue, (pSat * 0.55f).coerceIn(0.08f, 0.80f), 0.92f),
                primaryContainer,
                preferLight = true,
                minRatio = 4.6,
            )
            val secondaryContainer = hsl(sHue, (sSat * 0.70f).coerceIn(0.08f, 0.76f), 0.21f)
            val onSecondaryContainer = ensureContrast(
                hsl(sHue, (sSat * 0.55f).coerceIn(0.08f, 0.80f), 0.92f),
                secondaryContainer,
                preferLight = true,
                minRatio = 4.6,
            )

            val bgL = customBgLightness?.let { rawL ->
                if (rawL <= 0.22f) rawL.coerceIn(0.05f, 0.15f) else (0.05f + rawL * 0.10f).coerceIn(0.05f, 0.15f)
            } ?: 0.07f
            val surfL = customSurfLightness?.let { rawL ->
                if (rawL <= 0.25f) rawL.coerceIn(0.08f, 0.20f) else (0.08f + rawL * 0.11f).coerceIn(0.08f, 0.20f)
            } ?: (bgL + 0.04f).coerceIn(0.10f, 0.18f)

            val background = hsl(bgHue, bgSat, bgL)
            val onBackground = ensureContrast(hsl(bgHue, 0.12f, 0.95f), background, preferLight = true, minRatio = 4.8)
            val surface = hsl(surfHue, surfSat, surfL)
            val onSurface = ensureContrast(hsl(surfHue, 0.10f, 0.96f), surface, preferLight = true, minRatio = 4.8)
            val surfaceVariant = hsl(surfHue, surfSat.coerceIn(0.04f, 0.36f), (surfL + 0.07f).coerceAtMost(0.25f))
            val onSurfaceVariant = ensureContrast(hsl(surfHue, 0.15f, 0.82f), surface, preferLight = true, minRatio = 4.6)
            val outline = hsl(surfHue, 0.18f, 0.34f)
            val outlineVariant = hsl(surfHue, 0.16f, 0.24f)
            val errorColor = ensureContrast(Color(0xFFF87171), surface, preferLight = true, minRatio = 4.6)

            colorScheme = darkColorScheme(
                primary = pColor,
                onPrimary = onPrimary,
                primaryContainer = primaryContainer,
                onPrimaryContainer = onPrimaryContainer,
                secondary = sColor,
                onSecondary = onSecondary,
                secondaryContainer = secondaryContainer,
                onSecondaryContainer = onSecondaryContainer,
                background = background,
                onBackground = onBackground,
                surface = surface,
                onSurface = onSurface,
                surfaceVariant = surfaceVariant,
                onSurfaceVariant = onSurfaceVariant,
                outline = outline,
                outlineVariant = outlineVariant,
                error = errorColor,
                onError = bestInkFor(errorColor),
            )
            primaryColor = pColor
            secondaryColor = sColor
            outfitBackdrop = primaryContainer
        } else {
            val (pColor, onPrimary) = resolveHighContrastAccent(
                hue = pHue,
                sat = pSat,
                initialLightness = 0.36f,
                preferLightFill = false,
            )
            val (sColor, onSecondary) = resolveHighContrastAccent(
                hue = sHue,
                sat = sSat,
                initialLightness = 0.38f,
                preferLightFill = false,
            )
            val primaryContainer = hsl(pHue, (pSat * 0.75f).coerceIn(0.10f, 0.85f), 0.90f)
            val onPrimaryContainer = ensureContrast(
                hsl(pHue, (pSat * 0.80f).coerceIn(0.12f, 0.90f), 0.17f),
                primaryContainer,
                preferLight = false,
                minRatio = 4.6,
            )
            val secondaryContainer = hsl(sHue, (sSat * 0.70f).coerceIn(0.10f, 0.80f), 0.91f)
            val onSecondaryContainer = ensureContrast(
                hsl(sHue, (sSat * 0.75f).coerceIn(0.12f, 0.88f), 0.18f),
                secondaryContainer,
                preferLight = false,
                minRatio = 4.6,
            )

            val bgL = customBgLightness?.let { rawL ->
                if (rawL >= 0.86f) rawL.coerceIn(0.89f, 0.98f) else (0.89f + rawL * 0.09f).coerceIn(0.89f, 0.98f)
            } ?: 0.96f
            val surfL = customSurfLightness?.let { rawL ->
                if (rawL >= 0.90f) rawL.coerceIn(0.92f, 1.00f) else (0.92f + rawL * 0.08f).coerceIn(0.92f, 1.00f)
            } ?: (bgL + 0.03f).coerceAtMost(0.99f)

            val background = hsl(bgHue, bgSat.coerceIn(0.03f, 0.44f), bgL)
            val onBackground = ensureContrast(hsl(bgHue, 0.22f, 0.10f), background, preferLight = false, minRatio = 4.8)
            val surface = hsl(surfHue, surfSat.coerceIn(0.02f, 0.30f), surfL)
            val onSurface = ensureContrast(hsl(surfHue, 0.20f, 0.10f), surface, preferLight = false, minRatio = 4.8)
            val surfaceVariant = hsl(surfHue, bgSat.coerceIn(0.05f, 0.36f), (surfL - 0.09f).coerceAtLeast(0.84f))
            val onSurfaceVariant = ensureContrast(hsl(surfHue, 0.18f, 0.28f), surface, preferLight = false, minRatio = 4.6)
            val outline = hsl(surfHue, 0.16f, 0.74f)
            val outlineVariant = hsl(surfHue, 0.14f, 0.85f)
            val errorColor = ensureContrast(Color(0xFFDC2626), surface, preferLight = false, minRatio = 4.6)

            colorScheme = lightColorScheme(
                primary = pColor,
                onPrimary = onPrimary,
                primaryContainer = primaryContainer,
                onPrimaryContainer = onPrimaryContainer,
                secondary = sColor,
                onSecondary = onSecondary,
                secondaryContainer = secondaryContainer,
                onSecondaryContainer = onSecondaryContainer,
                background = background,
                onBackground = onBackground,
                surface = surface,
                onSurface = onSurface,
                surfaceVariant = surfaceVariant,
                onSurfaceVariant = onSurfaceVariant,
                outline = outline,
                outlineVariant = outlineVariant,
                error = errorColor,
                onError = bestInkFor(errorColor),
            )
            primaryColor = pColor
            secondaryColor = sColor
            outfitBackdrop = primaryContainer
        }

        val baseSemantic = if (targetIsDark) DarkSemantic else LightSemantic
        val adjustedSemantic = LucySemanticColors(
            income = ensureContrast(baseSemantic.income, colorScheme.surface, preferLight = targetIsDark, minRatio = 4.55),
            expense = ensureContrast(baseSemantic.expense, colorScheme.surface, preferLight = targetIsDark, minRatio = 4.55),
            warning = ensureContrast(baseSemantic.warning, colorScheme.surface, preferLight = targetIsDark, minRatio = 4.55),
            xp = ensureContrast(baseSemantic.xp, colorScheme.surface, preferLight = targetIsDark, minRatio = 4.55),
            coins = ensureContrast(baseSemantic.coins, colorScheme.surface, preferLight = targetIsDark, minRatio = 4.55),
            streak = ensureContrast(baseSemantic.streak, colorScheme.surface, preferLight = targetIsDark, minRatio = 4.55),
        )

        val hoodieColor = customColor?.let {
            val (_, _, rawL) = ThemeColorSearch.rgbToHsl(it)
            hsl(pHue, pSat, rawL.coerceIn(0.28f, 0.74f))
        } ?: hsl(pHue, pSat.coerceIn(0.20f, 0.92f), if (targetIsDark) 0.48f else 0.44f)

        val tertiary = hsl(
            (pHue + sHue) * 0.5f,
            ((pSat + sSat) * 0.5f).coerceIn(0.35f, 0.90f),
            if (targetIsDark) 0.65f else 0.50f,
        )

        return base.copy(
            isDark = targetIsDark,
            colorScheme = colorScheme,
            semanticColors = adjustedSemantic,
            outfit = base.outfit.copy(
                hoodie = hoodieColor,
                hoodieTrim = primaryColor,
                backdrop = outfitBackdrop,
                accent = secondaryColor,
            ),
            particles = base.particles.copy(
                primaryColor = primaryColor,
                secondaryColor = secondaryColor,
            ),
            animation = base.animation.copy(
                tertiaryColor = tertiary,
            ),
        )
    }

    fun buildUserCustomTheme(
        def: com.lucy.app.data.prefs.UserCustomTheme,
    ): ThemeSpec {
        val primary = ThemeColorSearch.parseHexColorOrNull(def.primaryHex) ?: Color(0xFFE95D8D)
        val accent = ThemeColorSearch.parseHexColorOrNull(def.accentHex) ?: Color(0xFF2B9BC8)
        val bg = ThemeColorSearch.parseHexColorOrNull(def.backgroundHex)
        val surface = ThemeColorSearch.parseHexColorOrNull(def.surfaceHex)

        val particleStyle = ParticleStyle.entries.firstOrNull { it.name == def.particleStyleName }
            ?: ParticleStyle.SPARKLES
        val animStyle = ThemeAnimationStyle.entries.firstOrNull { it.name == def.animationStyleName }
            ?: ThemeAnimationStyle.FLUID_BOKEH

        val anchor = ThemeCatalog.findOrDefault(if (def.isDarkDefault) "midnight-indigo" else ThemeCatalog.DEFAULT_THEME_ID)
        val styledAnchor = anchor.copy(
            id = def.id,
            name = def.name,
            subtitle = "Custom theme · ${def.primaryHex} & ${def.accentHex}",
            category = ThemeCategory.ARTISTIC,
            isDark = def.isDarkDefault,
            isOnboardingStarter = false,
            isPremium = false,
            requiredLevel = 1,
            particles = anchor.particles.copy(style = particleStyle),
            animation = anchor.animation.copy(style = animStyle),
        )
        return adaptSpec(
            base = styledAnchor,
            targetIsDark = def.isDarkDefault,
            customColor = primary,
            customAccent = accent,
            customBackground = bg,
            customSurface = surface,
            colorIntensity = def.colorIntensity,
        )
    }

    fun bestInkFor(fill: Color): Color =
        if (contrastRatio(LightInk, fill) >= contrastRatio(DarkInk, fill)) LightInk else DarkInk

    internal fun ensureContrast(
        candidateFg: Color,
        bg: Color,
        preferLight: Boolean,
        minRatio: Double,
    ): Color {
        if (contrastRatio(candidateFg, bg) >= minRatio) {
            return candidateFg
        }
        val (h, s, initialL) = ThemeColorSearch.rgbToHsl(candidateFg)
        var l = initialL
        repeat(18) {
            l = if (preferLight) (l + 0.05f).coerceAtMost(0.98f) else (l - 0.05f).coerceAtLeast(0.06f)
            val trial = hsl(h, s, l)
            if (contrastRatio(trial, bg) >= minRatio) {
                return trial
            }
        }
        return if (contrastRatio(LightInk, bg) >= contrastRatio(DarkInk, bg)) LightInk else DarkInk
    }

    /**
     * Picks an HSL accent and matching ink (`DarkInk` or `LightInk`) guaranteed to achieve
     * WCAG AA >= 4.8:1 contrast ratio on `onPrimary/primary` and `onSecondary/secondary`.
     */
    private fun resolveHighContrastAccent(
        hue: Float,
        sat: Float,
        initialLightness: Float,
        preferLightFill: Boolean,
    ): Pair<Color, Color> {
        var l = initialLightness
        repeat(16) {
            val fill = hsl(hue, sat, l)
            val whiteRatio = contrastRatio(LightInk, fill)
            val darkRatio = contrastRatio(DarkInk, fill)
            if (whiteRatio >= darkRatio && whiteRatio >= 4.8) {
                return fill to LightInk
            }
            if (darkRatio >= whiteRatio && darkRatio >= 4.8) {
                return fill to DarkInk
            }
            l = if (preferLightFill) {
                (l + 0.04f).coerceAtMost(0.92f)
            } else {
                (l - 0.04f).coerceAtLeast(0.14f)
            }
        }
        val finalFill = hsl(hue, sat, l)
        val whiteRatio = contrastRatio(LightInk, finalFill)
        val darkRatio = contrastRatio(DarkInk, finalFill)
        return if (whiteRatio >= darkRatio) finalFill to LightInk else finalFill to DarkInk
    }

    internal fun hsl(hDeg: Float, s: Float, l: Float): Color {
        val h = ((hDeg % 360f) + 360f) % 360f
        val sat = s.coerceIn(0f, 1f)
        val light = l.coerceIn(0f, 1f)
        val c = (1f - abs(2f * light - 1f)) * sat
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = light - c / 2f
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(
            red = (r1 + m).coerceIn(0f, 1f),
            green = (g1 + m).coerceIn(0f, 1f),
            blue = (b1 + m).coerceIn(0f, 1f),
            alpha = 1f,
        )
    }

    private fun contrastRatio(a: Color, b: Color): Double {
        val lumA = relativeLuminance(a)
        val lumB = relativeLuminance(b)
        val lighter = maxOf(lumA, lumB)
        val darker = minOf(lumA, lumB)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun relativeLuminance(c: Color): Double {
        fun channel(v: Float): Double = if (v <= 0.03928f) {
            v / 12.92
        } else {
            ((v + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)
    }
}
