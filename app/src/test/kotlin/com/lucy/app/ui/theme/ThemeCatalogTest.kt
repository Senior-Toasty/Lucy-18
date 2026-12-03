package com.lucy.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.lucy.app.core.analytics.LucyDashboardAdvisor
import com.lucy.app.core.analytics.LucyExpression
import com.lucy.app.data.prefs.AppearanceMode
import com.lucy.app.ui.components.ParticleEngine
import com.lucy.app.ui.feedback.AndroidLucyFeedbackController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class ThemeCatalogTest {
    @Test
    fun catalogHasUniqueThemesAcrossAllCategoriesAndSafeFallback() {
        assertEquals(225, ThemeCatalog.themes.size)
        val ids = ThemeCatalog.themes.map { it.id }
        val names = ThemeCatalog.themes.map { it.name }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(names.size, names.toSet().size)
        ThemeCatalog.themes.forEach { spec ->
            assertTrue(spec.id.isNotBlank())
            assertTrue(spec.name.isNotBlank())
            assertTrue(spec.subtitle.isNotBlank())
        }

        ThemeCategory.entries.forEach { category ->
            assertTrue(
                "Expected >= 14 themes in category $category",
                ThemeCatalog.byCategory(category).size >= 14,
            )
        }

        ThemeAnimationStyle.entries.forEach { animStyle ->
            assertTrue(
                "Expected at least one theme with animation $animStyle",
                ThemeCatalog.themes.any { it.animation.style == animStyle },
            )
        }

        assertTrue(ThemeCatalog.themes.count { it.isDark } >= 90)
        assertTrue(ThemeCatalog.themes.count { !it.isDark } >= 90)

        assertEquals(4, ThemeCatalog.onboardingThemes.size)
        assertTrue(ThemeCatalog.onboardingThemes.any { it.isDark })
        assertTrue(ThemeCatalog.onboardingThemes.any { !it.isDark })

        assertEquals("classic-lucy", ThemeCatalog.findOrDefault(null).id)
        assertEquals("classic-lucy", ThemeCatalog.findOrDefault("nonexistent-theme").id)
        assertEquals("cyber-mint", ThemeCatalog.findOrDefault("cyber-mint").id)
    }

    @Test
    fun unlockRulesAndFilteringRespectLevelFullUnlockPolarityAndFavorites() {
        val starter = ThemeCatalog.findOrDefault("classic-lucy")
        val highLevelPremium = ThemeCatalog.themes.first { it.isPremium && it.requiredLevel >= 10 }

        assertTrue(ThemeCatalog.isThemeUnlocked(starter, userLevel = 1, isFullUnlock = false))
        assertFalse(ThemeCatalog.isThemeUnlocked(highLevelPremium, userLevel = 1, isFullUnlock = false))
        assertTrue(ThemeCatalog.isThemeUnlocked(highLevelPremium, userLevel = highLevelPremium.requiredLevel, isFullUnlock = false))
        assertTrue(ThemeCatalog.isThemeUnlocked(highLevelPremium, userLevel = 1, isFullUnlock = true))

        val darkOnly = ThemeCatalog.filterThemes(polarityDark = true)
        assertTrue(darkOnly.isNotEmpty() && darkOnly.all { it.isDark })

        val favOnly = ThemeCatalog.filterThemes(
            favoritesOnly = true,
            favoriteIds = setOf("classic-lucy", "cyber-mint"),
        )
        assertEquals(setOf("classic-lucy", "cyber-mint"), favOnly.map { it.id }.toSet())

        val queryMatch = ThemeCatalog.filterThemes(query = "Cyber Mint")
        assertTrue(queryMatch.any { it.id == "cyber-mint" })
    }

    @Test
    fun everyThemeMeetsWcagContrastRequirements() {
        ThemeCatalog.themes.forEach { spec ->
            val scheme = spec.colorScheme
            assertContrastAtLeast(spec.id, "onBackground/background", scheme.onBackground, scheme.background, 4.5)
            assertContrastAtLeast(spec.id, "onSurface/surface", scheme.onSurface, scheme.surface, 4.5)
            assertContrastAtLeast(spec.id, "onSurfaceVariant/surface", scheme.onSurfaceVariant, scheme.surface, 4.5)
            assertContrastAtLeast(spec.id, "onPrimary/primary", scheme.onPrimary, scheme.primary, 4.5)
            assertContrastAtLeast(spec.id, "onSecondary/secondary", scheme.onSecondary, scheme.secondary, 4.5)
            assertContrastAtLeast(spec.id, "onError/error", scheme.onError, scheme.error, 4.5)
            assertContrastAtLeast(spec.id, "income/surface", spec.semanticColors.income, scheme.surface, 4.5)
            assertContrastAtLeast(spec.id, "expense/surface", spec.semanticColors.expense, scheme.surface, 4.5)
            assertContrastAtLeast(spec.id, "xp/surface", spec.semanticColors.xp, scheme.surface, 4.5)
        }
    }

    @Test
    fun descriptiveColourSearchMatchesUnlockedThemesAndAdaptedPalettesMeetWcagAa() {
        val descriptiveNames = listOf(
            "Soft pink",
            "Baby pink",
            "Blush pink",
            "Dusty rose",
            "Cherry red",
            "Baby blue",
            "Powder blue",
            "Navy blue",
            "Lavender",
            "Lilac",
            "Sage green",
            "Mint green",
            "Emerald",
            "Cream",
            "Ivory",
            "Beige",
            "Champagne",
            "Charcoal",
            "Graphite",
        )
        descriptiveNames.forEach { term ->
            val matches = ThemeCatalog.onboardingSearchThemes(query = term, targetIsDark = false)
            assertTrue("Expected unlocked onboarding matches for '$term'", matches.isNotEmpty())
        }

        // Verify Light & Dark adaptations across every theme pass WCAG AA >= 4.5:1
        ThemeCatalog.themes.forEach { spec ->
            listOf(false, true).forEach { targetDark ->
                val adapted = ThemePaletteBuilder.adaptSpec(spec, targetIsDark = targetDark, customColor = null)
                assertEquals(targetDark, adapted.isDark)
                val scheme = adapted.colorScheme
                assertContrastAtLeast("${spec.id}-dark=$targetDark", "onBackground/background", scheme.onBackground, scheme.background, 4.5)
                assertContrastAtLeast("${spec.id}-dark=$targetDark", "onSurface/surface", scheme.onSurface, scheme.surface, 4.5)
                assertContrastAtLeast("${spec.id}-dark=$targetDark", "onSurfaceVariant/surface", scheme.onSurfaceVariant, scheme.surface, 4.5)
                assertContrastAtLeast("${spec.id}-dark=$targetDark", "onPrimary/primary", scheme.onPrimary, scheme.primary, 4.5)
                assertContrastAtLeast("${spec.id}-dark=$targetDark", "onSecondary/secondary", scheme.onSecondary, scheme.secondary, 4.5)
            }
        }

        // Verify every custom shade preset adapts cleanly to Light, Dark, and System modes
        ThemeColorSearch.quickShadeChips.forEach { chip ->
            listOf(AppearanceMode.LIGHT, AppearanceMode.DARK).forEach { mode ->
                val resolved = ThemeCatalog.resolveEffectiveTheme(
                    themeId = "classic-lucy",
                    appearanceMode = mode,
                    systemIsDark = false,
                    customColorHex = chip.hex,
                )
                assertEquals(mode == AppearanceMode.DARK, resolved.isDark)
                val scheme = resolved.colorScheme
                assertContrastAtLeast("custom-${chip.hex}-$mode", "onPrimary/primary", scheme.onPrimary, scheme.primary, 4.5)
                assertContrastAtLeast("custom-${chip.hex}-$mode", "onSurface/surface", scheme.onSurface, scheme.surface, 4.5)
                assertContrastAtLeast("custom-${chip.hex}-$mode", "onBackground/background", scheme.onBackground, scheme.background, 4.5)
            }
        }
    }

    @Test
    fun particleEngineRespectsBoundsDirectionAndReducedMotion() {
        val particlesA = ParticleEngine.seedParticles("classic-lucy")
        val particlesB = ParticleEngine.seedParticles("classic-lucy")
        assertEquals(particlesA, particlesB)

        val reducedFrame0 = ParticleEngine.step(
            particles = particlesA,
            progressFraction = 0f,
            widthPx = 1080f,
            heightPx = 1920f,
            style = ParticleStyle.COINS,
            reducedMotion = true,
        )
        val reducedFrameHalf = ParticleEngine.step(
            particles = particlesA,
            progressFraction = 0.5f,
            widthPx = 1080f,
            heightPx = 1920f,
            style = ParticleStyle.COINS,
            reducedMotion = true,
        )
        assertEquals("Reduced motion must freeze particle coordinates", reducedFrame0, reducedFrameHalf)

        val animatedStart = ParticleEngine.step(
            particles = particlesA,
            progressFraction = 0.1f,
            widthPx = 1080f,
            heightPx = 1920f,
            style = ParticleStyle.COINS,
            reducedMotion = false,
        )
        val animatedMid = ParticleEngine.step(
            particles = particlesA,
            progressFraction = 0.5f,
            widthPx = 1080f,
            heightPx = 1920f,
            style = ParticleStyle.COINS,
            reducedMotion = false,
        )
        assertNotEquals(animatedStart, animatedMid)
        animatedMid.forEach { pos ->
            assertTrue(pos.xPx in 0f..1080f)
            assertTrue(pos.yPx in 0f..1920f)
            assertTrue(pos.radiusPx >= 3f)
        }
    }

    @Test
    fun fifteenExpressionsAndFeedbackControllerRespectPreferences() {
        assertEquals(15, LucyExpression.entries.size)
        val labels = LucyExpression.entries.map { LucyDashboardAdvisor.accessibilityDescription(it) }
        assertEquals(15, labels.toSet().size)
        labels.forEach { assertTrue(it.isNotBlank()) }

        assertEquals(LucyExpression.EXCITED, LucyDashboardAdvisor.expressionForRewardsHeader(0, canClaimToday = true, unlockedCount = 0))
        assertEquals(LucyExpression.COOL, LucyDashboardAdvisor.expressionForRewardsHeader(30, canClaimToday = false, unlockedCount = 0))
        assertEquals(LucyExpression.DETERMINED, LucyDashboardAdvisor.expressionForRewardsHeader(7, canClaimToday = false, unlockedCount = 0))
        assertEquals(LucyExpression.LOVING, LucyDashboardAdvisor.expressionForRewardsHeader(2, canClaimToday = false, unlockedCount = 3))
        assertEquals(LucyExpression.WINKING, LucyDashboardAdvisor.expressionForRewardsHeader(0, canClaimToday = false, unlockedCount = 0))
        assertEquals(LucyExpression.SLEEPY, LucyDashboardAdvisor.expressionForTimeOfDay(2))

        var hapticCalls = 0
        var toneCalls = 0
        val fakeHaptic = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                hapticCalls += 1
            }
        }

        val enabled = AndroidLucyFeedbackController(
            soundEnabled = true,
            hapticsEnabled = true,
            hapticFeedback = fakeHaptic,
            tonePlayer = { _, _ -> toneCalls += 1 },
        )
        enabled.playTap()
        enabled.playSuccess()
        enabled.playCelebration()
        enabled.playWarning()
        assertEquals(4, hapticCalls)
        assertEquals(4, toneCalls)

        val muted = AndroidLucyFeedbackController(
            soundEnabled = false,
            hapticsEnabled = false,
            hapticFeedback = fakeHaptic,
            tonePlayer = { _, _ -> toneCalls += 1 },
        )
        muted.playTap()
        muted.playSuccess()
        muted.playCelebration()
        muted.playWarning()
        assertEquals(4, hapticCalls)
        assertEquals(4, toneCalls)
    }

    @Test
    fun colorMetadataSearchSupportsMultiColorQueriesColorPlusNameAndDominantFamilies() {
        val velvetDusk = com.lucy.app.data.prefs.UserCustomTheme(
            id = "custom-velvet-dusk",
            name = "Velvet Dusk",
            isDarkDefault = false,
            primaryHex = "#E95D8D",
            accentHex = "#2B9BC8",
            backgroundHex = "#FDF2F6",
            surfaceHex = "#FFFFFF",
        )
        val customSpec = ThemePaletteBuilder.buildUserCustomTheme(velvetDusk)
        val pool = listOf(customSpec)

        // Custom theme has NO colour words in its name/subtitle ("Velvet Dusk"), yet actual palette colors match!
        assertTrue(
            ThemeCatalog.filterThemes(query = "pink", customThemes = pool).any { it.id == "custom-velvet-dusk" },
        )
        assertTrue(
            ThemeCatalog.filterThemes(query = "blue", customThemes = pool).any { it.id == "custom-velvet-dusk" },
        )
        assertTrue(
            ThemeCatalog.filterThemes(query = "pink blue", customThemes = pool).any { it.id == "custom-velvet-dusk" },
        )
        assertTrue(
            ThemeCatalog.filterThemes(
                dominantColor = DominantColorFamily.PINK,
                customOnly = true,
                customThemes = pool,
            ).any { it.id == "custom-velvet-dusk" },
        )
        assertTrue(
            ThemeCatalog.filterThemes(
                dominantColor = DominantColorFamily.BLUE,
                customOnly = true,
                customThemes = pool,
            ).any { it.id == "custom-velvet-dusk" },
        )

        // Combined colour + theme-name query narrows down accurately
        val blueMidnight = ThemeCatalog.filterThemes(query = "blue midnight")
        assertTrue(blueMidnight.any { it.id == "midnight-indigo" })
        assertFalse(blueMidnight.any { it.id == "classic-lucy" })

        val pinkSakura = ThemeCatalog.filterThemes(query = "pink sakura")
        assertTrue(pinkSakura.any { it.id == "sakura-blossom" })

        // Dominant colour filter covers distinct visual families across the 225-theme catalog
        listOf(
            DominantColorFamily.PINK,
            DominantColorFamily.BLUE,
            DominantColorFamily.GREEN,
            DominantColorFamily.TEAL,
            DominantColorFamily.PURPLE,
            DominantColorFamily.AMBER,
        ).forEach { family ->
            val familyResults = ThemeCatalog.filterThemes(dominantColor = family)
            assertTrue("Expected themes for $family", familyResults.isNotEmpty())
            assertTrue(
                "All filtered results for $family should include $family in dominant families",
                familyResults.all { family in ThemeColorSearch.dominantColorFamilies(it) },
            )
        }
    }

    @Test
    fun customThemeOverridesAndIntensityPresetsMaintainWcagAaContrast() {
        val baseIds = listOf("classic-lucy", "midnight-indigo", "cyber-mint", "sakura-blossom")
        val primaryOverrides = listOf(null, "#E95D8D", "#1E3A8A", "#B08942", "#10B981")
        val backgroundOverrides = listOf(null, "#FFFFFF", "#0B101B", "#FDF2F6")
        val surfaceOverrides = listOf(null, "#FFFFFF", "#182234", "#FFFBF4")

        baseIds.forEach { baseId ->
            AppearanceMode.entries.filter { it != AppearanceMode.SYSTEM }.forEach { mode ->
                com.lucy.app.data.prefs.ThemeIntensityPreset.entries.forEach { preset ->
                    primaryOverrides.forEach { primaryHex ->
                        backgroundOverrides.forEach { bgHex ->
                            surfaceOverrides.forEach { surfHex ->
                                val config = com.lucy.app.data.prefs.ThemePreferencesConfig(
                                    themeId = baseId,
                                    appearanceMode = mode,
                                    customPrimaryHex = primaryHex,
                                    customAccentHex = "#2B9BC8",
                                    customBackgroundHex = bgHex,
                                    customSurfaceHex = surfHex,
                                    colorIntensity = preset.intensity,
                                )
                                val resolved = ThemeCatalog.resolveEffectiveTheme(config, systemIsDark = false)
                                val scheme = resolved.colorScheme
                                val tag = "$baseId/$mode/${preset.name}/$primaryHex/$bgHex/$surfHex"
                                assertContrastAtLeast(tag, "onBackground/background", scheme.onBackground, scheme.background, 4.5)
                                assertContrastAtLeast(tag, "onSurface/surface", scheme.onSurface, scheme.surface, 4.5)
                                assertContrastAtLeast(tag, "onSurfaceVariant/surface", scheme.onSurfaceVariant, scheme.surface, 4.5)
                                assertContrastAtLeast(tag, "onPrimary/primary", scheme.onPrimary, scheme.primary, 4.5)
                                assertContrastAtLeast(tag, "onSecondary/secondary", scheme.onSecondary, scheme.secondary, 4.5)
                                assertContrastAtLeast(tag, "onPrimaryContainer/primaryContainer", scheme.onPrimaryContainer, scheme.primaryContainer, 4.5)
                                assertContrastAtLeast(tag, "onSecondaryContainer/secondaryContainer", scheme.onSecondaryContainer, scheme.secondaryContainer, 4.5)
                                assertContrastAtLeast(tag, "onError/error", scheme.onError, scheme.error, 4.5)
                                assertContrastAtLeast(tag, "income/surface", resolved.semanticColors.income, scheme.surface, 4.5)
                                assertContrastAtLeast(tag, "expense/surface", resolved.semanticColors.expense, scheme.surface, 4.5)
                                assertContrastAtLeast(tag, "warning/surface", resolved.semanticColors.warning, scheme.surface, 4.5)
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun themeConfigCodecSanitizesCorruptAndOutOfRangeValues() {
        assertEquals(
            com.lucy.app.data.prefs.ThemePreferencesConfig.DEFAULT,
            com.lucy.app.data.prefs.ThemeConfigCodec.decodeOrDefault("{not_valid_json"),
        )
        assertEquals(
            com.lucy.app.data.prefs.ThemePreferencesConfig.DEFAULT,
            com.lucy.app.data.prefs.ThemeConfigCodec.decodeOrDefault("""{"schemaVersion":99,"themeId":"cyber-mint"}"""),
        )

        val unsafeConfig = com.lucy.app.data.prefs.ThemePreferencesConfig.sanitized(
            themeId = "  cyber-mint ",
            appearanceMode = AppearanceMode.DARK,
            customPrimaryHex = "#e95d8d",
            customAccentHex = "not-a-hex",
            customBackgroundHex = "0b101b",
            customSurfaceHex = "#ZZZZZZ",
            colorIntensity = Float.NaN,
            particlesEnabled = false,
            favoriteThemeIds = setOf("cyber-mint", " "),
            recentThemeIds = listOf("cyber-mint", "cyber-mint", "classic-lucy"),
            customThemes = listOf(
                com.lucy.app.data.prefs.UserCustomTheme(
                    id = "my_theme",
                    name = "  Ocean   Glass  ",
                    isDarkDefault = true,
                    primaryHex = "bad",
                    accentHex = "#2b9bc8",
                    colorIntensity = 9.9f,
                ),
            ),
        )
        assertEquals("cyber-mint", unsafeConfig.themeId)
        assertEquals("#E95D8D", unsafeConfig.customPrimaryHex)
        assertEquals(null, unsafeConfig.customAccentHex)
        assertEquals("#0B101B", unsafeConfig.customBackgroundHex)
        assertEquals(null, unsafeConfig.customSurfaceHex)
        assertEquals(com.lucy.app.data.prefs.ThemePreferencesConfig.DEFAULT_COLOR_INTENSITY, unsafeConfig.colorIntensity, 0.001f)
        assertEquals(1, unsafeConfig.customThemes.size)
        val sanitizedCustom = unsafeConfig.customThemes.first()
        assertEquals("custom-my_theme", sanitizedCustom.id)
        assertEquals("Ocean Glass", sanitizedCustom.name)
        assertEquals(com.lucy.app.data.prefs.ThemePreferencesConfig.MAX_COLOR_INTENSITY, sanitizedCustom.colorIntensity, 0.001f)

        val encoded = com.lucy.app.data.prefs.ThemeConfigCodec.encode(unsafeConfig)
        val decoded = com.lucy.app.data.prefs.ThemeConfigCodec.decodeOrDefault(encoded)
        assertEquals(unsafeConfig, decoded)
    }

    private fun assertContrastAtLeast(
        themeId: String,
        pairName: String,
        fg: Color,
        bg: Color,
        minRatio: Double,
    ) {
        val ratio = contrastRatio(fg, bg)
        assertTrue(
            "$themeId $pairName contrast $ratio < $minRatio",
            ratio >= minRatio,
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
