package com.lucy.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.lucy.app.MainUiState
import com.lucy.app.core.error.AppResult
import com.lucy.app.data.cloud.EntitlementState
import com.lucy.app.data.local.ProfileEntity
import com.lucy.app.data.prefs.AppearanceMode
import com.lucy.app.data.prefs.ThemeIntensityPreset
import com.lucy.app.data.prefs.ThemePreferencesConfig
import com.lucy.app.data.prefs.UserCustomTheme
import com.lucy.app.data.prefs.UserPreferences
import com.lucy.app.data.repository.CurrencyTransactionSummary
import com.lucy.app.ui.settings.SettingsScreen
import com.lucy.app.ui.theme.LucyTheme
import com.lucy.app.ui.theme.ThemesScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uniffi.lucy_core.CurrencyInfo

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp")
class Phase7ThemeUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun themesScreenColorSearchMultiColorSwatchesCustomOnlyAndClearFiltersWorkCorrectly() {
        val customTheme = UserCustomTheme(
            id = "custom-velvet-dusk",
            name = "Velvet Dusk",
            isDarkDefault = false,
            primaryHex = "#E95D8D",
            accentHex = "#2B9BC8",
            backgroundHex = "#FDF2F6",
            surfaceHex = "#FFFFFF",
        )
        val config = ThemePreferencesConfig(
            themeId = "classic-lucy",
            customThemes = listOf(customTheme),
        )
        val deletedIds = mutableListOf<String>()

        composeRule.setContent {
            LucyTheme(themeConfig = config, reducedMotion = true) {
                ThemesScreen(
                    activeThemeId = config.themeId,
                    favoriteThemeIds = config.favoriteThemeIds,
                    recentThemeIds = config.recentThemeIds,
                    userLevel = 1,
                    entitlement = EntitlementState(),
                    themeConfig = config,
                    onSelectTheme = {},
                    onToggleFavorite = {},
                    onDeleteCustomTheme = { deletedIds += it },
                    onNavigateBack = {},
                )
            }
        }

        // 225 built-in + 1 user custom theme
        composeRule.onNodeWithText("226 of 226 themes").assertIsDisplayed()

        // Dominant colour swatch chip filters + Clear Filters restores full catalog immediately
        composeRule.onNodeWithTag("dominant_color_chip_pink").performClick()
        composeRule.onNodeWithTag("themes_clear_filters_button").assertIsDisplayed()
        composeRule.onNodeWithTag("themes_clear_filters_button").performClick()
        composeRule.onNodeWithText("226 of 226 themes").assertIsDisplayed()

        // Multi-colour search discovers custom theme with zero colour words in its title
        composeRule.onNodeWithTag("themes_studio_list").performScrollToNode(hasTestTag("themes_search_input"))
        composeRule.onNodeWithTag("themes_search_input").performTextInput("pink blue")
        composeRule.onNodeWithTag("themes_studio_list").performScrollToNode(hasText("Velvet Dusk · Light"))
        composeRule.onNodeWithText("Velvet Dusk · Light").assertIsDisplayed()
        composeRule.onNodeWithTag("themes_studio_list").performScrollToNode(hasTestTag("themes_clear_filters_button"))
        composeRule.onNodeWithTag("themes_clear_filters_button").performClick()

        // Colour + theme-name query combines colour metadata and title cleanly
        composeRule.onNodeWithTag("themes_studio_list").performScrollToNode(hasTestTag("themes_search_input"))
        composeRule.onNodeWithTag("themes_search_input").performTextInput("blue midnight")
        composeRule.onNodeWithTag("themes_studio_list").performScrollToNode(hasText("Midnight Indigo · Dark"))
        composeRule.onNodeWithText("Midnight Indigo · Dark").assertIsDisplayed()
        composeRule.onNodeWithTag("themes_studio_list").performScrollToNode(hasTestTag("themes_clear_filters_button"))
        composeRule.onNodeWithTag("themes_clear_filters_button").performClick()

        // Custom-only filter & delete action
        composeRule.onNodeWithTag("themes_studio_list").performScrollToNode(hasTestTag("themes_custom_only_chip"))
        composeRule.onNodeWithTag("themes_custom_only_chip").performClick()
        composeRule.onNodeWithTag("themes_studio_list").performScrollToNode(hasText("Velvet Dusk · Light"))
        composeRule.onNodeWithText("Velvet Dusk · Light").assertIsDisplayed()
        composeRule.onNodeWithTag("delete_custom_theme_custom-velvet-dusk").performClick()
        assertEquals(listOf("custom-velvet-dusk"), deletedIds)
    }

    @Test
    fun livePreviewDialogSwitchesLightDarkShowsRepresentativeComponentsAndSupportsCancelVsApply() {
        val updatedConfigs = mutableListOf<ThemePreferencesConfig>()
        val selectedIds = mutableListOf<String>()
        val config = ThemePreferencesConfig(themeId = "classic-lucy")

        composeRule.setContent {
            LucyTheme(themeConfig = config, reducedMotion = true) {
                ThemesScreen(
                    activeThemeId = config.themeId,
                    favoriteThemeIds = config.favoriteThemeIds,
                    recentThemeIds = config.recentThemeIds,
                    userLevel = 1,
                    entitlement = EntitlementState(),
                    themeConfig = config,
                    onSelectTheme = { selectedIds += it },
                    onToggleFavorite = {},
                    onUpdateThemeConfig = { updatedConfigs += it },
                    onNavigateBack = {},
                )
            }
        }

        // Open Live Preview on Active Theme
        composeRule.onNodeWithTag("inspect_active_theme_button").performClick()
        composeRule.onNodeWithTag("theme_live_preview_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Sample Net Balance").assertIsDisplayed()
        composeRule.onNodeWithText("+$3,120 Income").assertIsDisplayed()
        composeRule.onNodeWithText("-$640 Expenses").assertIsDisplayed()
        composeRule.onNodeWithText("Home").assertIsDisplayed()
        composeRule.onNodeWithText("Wallet").assertIsDisplayed()
        composeRule.onNodeWithText("Quick Add").assertIsDisplayed()

        // Toggle Light/Dark inside Live Preview
        composeRule.onNodeWithTag("preview_variant_dark").assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithText("Core · Dark · Tumbling Coins").assertIsDisplayed()
        composeRule.onNodeWithTag("preview_variant_light").assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithText("Core · Light · Tumbling Coins").assertIsDisplayed()

        // Cancel leaves active theme unchanged
        composeRule.onNodeWithTag("preview_cancel_button").performClick()
        assertTrue(updatedConfigs.isEmpty())
        assertTrue(selectedIds.isEmpty())

        // Open preview on Midnight Indigo, toggle to Light variant, and Apply
        composeRule.onNodeWithTag("themes_search_input").performTextInput("Midnight Indigo")
        composeRule.onNodeWithTag("theme_card_midnight-indigo").performClick()
        composeRule.onNodeWithTag("theme_live_preview_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("preview_variant_light").performClick()
        composeRule.onNodeWithTag("preview_apply_button").performClick()

        assertEquals(1, updatedConfigs.size)
        assertEquals("midnight-indigo", updatedConfigs.first().themeId)
        assertEquals(AppearanceMode.LIGHT, updatedConfigs.first().appearanceMode)
    }

    @Test
    fun themeCustomizerDialogCustomizesColorsIntensitySavesCustomThemeAndRestoresDefault() {
        val updatedConfigs = mutableListOf<ThemePreferencesConfig>()
        val savedCustomThemes = mutableListOf<UserCustomTheme>()
        var resetCalls = 0
        val baseConfig = ThemePreferencesConfig(themeId = "classic-lucy")

        composeRule.setContent {
            LucyTheme(themeConfig = baseConfig, reducedMotion = true) {
                ThemesScreen(
                    activeThemeId = baseConfig.themeId,
                    favoriteThemeIds = emptySet(),
                    recentThemeIds = emptyList(),
                    userLevel = 1,
                    entitlement = EntitlementState(),
                    themeConfig = baseConfig,
                    onSelectTheme = {},
                    onToggleFavorite = {},
                    onUpdateThemeConfig = { updatedConfigs += it },
                    onSaveCustomTheme = { savedCustomThemes += it },
                    onResetDefaultTheme = { resetCalls += 1 },
                    onNavigateBack = {},
                )
            }
        }

        // Open customizer, customize roles + intensity, cancel without committing
        composeRule.onNodeWithTag("open_theme_customizer_button").performClick()
        composeRule.onNodeWithTag("theme_customizer_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("customizer_live_preview").assertIsDisplayed()

        composeRule.onNodeWithTag("customizer_mode_dark").performScrollTo().performClick()
        composeRule.onNodeWithTag("customizer_primary_soft_pink").performScrollTo().performClick()
        composeRule.onNodeWithTag("customizer_cancel_button").performClick()
        assertTrue(updatedConfigs.isEmpty())

        // Re-open customizer, set custom colours + Vivid intensity, and Apply
        composeRule.onNodeWithTag("open_theme_customizer_button").performClick()
        composeRule.onNodeWithTag("customizer_mode_dark").performScrollTo().performClick()
        composeRule.onNodeWithTag("customizer_primary_soft_pink").performScrollTo().performClick()
        composeRule.onNodeWithTag("customizer_accent_baby_blue").performScrollTo().performClick()
        composeRule.onNodeWithTag("customizer_bg_deep_obsidian").performScrollTo().performClick()
        composeRule.onNodeWithTag("customizer_surface_slate_card").performScrollTo().performClick()
        composeRule.onNodeWithTag("intensity_preset_vivid").performScrollTo().performClick()
        composeRule.onNodeWithTag("customizer_apply_button").performClick()

        assertEquals(1, updatedConfigs.size)
        val applied = updatedConfigs.first()
        assertEquals(AppearanceMode.DARK, applied.appearanceMode)
        assertEquals("#E95D8D", applied.customPrimaryHex)
        assertEquals("#2B9BC8", applied.customAccentHex)
        assertEquals("#0B101B", applied.customBackgroundHex)
        assertEquals("#182234", applied.customSurfaceHex)
        assertEquals(ThemeIntensityPreset.VIVID.intensity, applied.colorIntensity, 0.01f)

        // Save reusable named custom theme
        composeRule.onNodeWithTag("open_theme_customizer_button").performClick()
        composeRule.onNodeWithTag("custom_theme_name_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("custom_theme_name_input").performTextInput("Crimson Dusk")
        composeRule.onNodeWithTag("save_custom_theme_button").performScrollTo().performClick()

        assertEquals(1, savedCustomThemes.size)
        assertEquals("Crimson Dusk", savedCustomThemes.first().name)
        assertTrue(savedCustomThemes.first().id.startsWith("custom-crimson-dusk"))

        // Restore Default from customizer
        composeRule.onNodeWithTag("open_theme_customizer_button").performClick()
        composeRule.onNodeWithTag("customizer_restore_default_button").performClick()
        assertEquals(1, resetCalls)
    }

    @Test
    fun settingsScreenDisplaysIntensityControlsCustomizerAndRestoreDefault() {
        val updatedConfigs = mutableListOf<ThemePreferencesConfig>()
        var resetCalls = 0
        val customConfig = ThemePreferencesConfig(
            themeId = "cyber-mint",
            appearanceMode = AppearanceMode.DARK,
            customPrimaryHex = "#E95D8D",
            colorIntensity = 1.0f,
        )
        val state = MainUiState.Ready(
            preferences = UserPreferences(
                onboardingDone = true,
                themeId = "cyber-mint",
                appearanceMode = AppearanceMode.DARK,
                customThemeColorHex = "#E95D8D",
                guestThemeConfig = customConfig,
            ),
            profile = ProfileEntity(1, "Sam", "USD", "UTC", "cyber-mint", 1L),
            activeCurrency = "USD",
            todayIsoDate = "2026-12-02",
            hourOfDay = 11,
            timezoneId = "UTC",
            categories = emptyList(),
            recentTransactions = emptyList(),
            transactionCount = 0,
            currencyTotals = CurrencyTransactionSummary("USD", 0L, 0L, 0L, 0),
            financialOverview = null,
            goals = emptyList(),
            upcomingDeadlineGoals = emptyList(),
            recentGoalEntries = emptyList(),
            overallSavings = null,
            totalXp = 0L,
            totalCoins = 100L,
            supportedCurrencies = listOf(CurrencyInfo("USD", 2u, "US$", "US Dollar")),
            coreVersion = "0.1.0",
            activeThemeConfig = customConfig,
        )

        composeRule.setContent {
            LucyTheme(themeConfig = customConfig, reducedMotion = true) {
                SettingsScreen(
                    state = state,
                    onUpdateProfile = { _, _ -> AppResult.Success(state.profile!!) },
                    onOpenCategoryManager = {},
                    onSelectTheme = {},
                    onSetMotionPreference = {},
                    onUpdateThemeConfig = { updatedConfigs += it },
                    onResetDefaultTheme = { resetCalls += 1 },
                )
            }
        }

        val list = composeRule.onNodeWithTag("settings_list")
        list.performScrollToNode(hasText("Customize Colours & Surface"))
        composeRule.onNodeWithTag("settings_open_customizer_button").assertHeightIsAtLeast(48.dp)

        list.performScrollToNode(hasText("Vivid"))
        composeRule.onNodeWithTag("intensity_preset_vivid").performClick()
        assertEquals(1, updatedConfigs.size)
        assertEquals(ThemeIntensityPreset.VIVID.intensity, updatedConfigs.first().colorIntensity, 0.01f)

        list.performScrollToNode(hasText("Restore Default Theme"))
        composeRule.onNodeWithTag("settings_restore_default_theme_button").performClick()
        assertEquals(1, resetCalls)
    }

    @Test
    fun themeStudioLivePreviewIsUnderApplySeparatedFromSavedPrefsAndAutoDisables() {
        val updatedConfigs = mutableListOf<ThemePreferencesConfig>()
        val livePreviewEvents = mutableListOf<ThemePreferencesConfig?>()
        val baseConfig = ThemePreferencesConfig(themeId = "classic-lucy")
        var showStudio by mutableStateOf(true)

        composeRule.setContent {
            LucyTheme(themeConfig = baseConfig, reducedMotion = true) {
                if (showStudio) {
                    ThemesScreen(
                        activeThemeId = baseConfig.themeId,
                        favoriteThemeIds = emptySet(),
                        recentThemeIds = emptyList(),
                        userLevel = 1,
                        entitlement = EntitlementState(),
                        themeConfig = baseConfig,
                        onSelectTheme = {},
                        onToggleFavorite = {},
                        onUpdateThemeConfig = { updatedConfigs += it },
                        onLivePreviewConfigChange = { livePreviewEvents += it },
                        onNavigateBack = { showStudio = false },
                    )
                }
            }
        }

        // Live Preview row sits directly under Apply Theme button
        val applyBounds = composeRule.onNodeWithTag("theme_studio_apply_button")
            .assertIsDisplayed()
            .assertIsNotEnabled()
            .getBoundsInRoot()
        val livePreviewBounds = composeRule.onNodeWithTag("theme_studio_live_preview_row")
            .assertIsDisplayed()
            .getBoundsInRoot()
        assertTrue(
            "Expected Live Preview row below Apply Theme (${livePreviewBounds.top} < ${applyBounds.bottom})",
            livePreviewBounds.top >= applyBounds.bottom,
        )

        // Staging a Quick Tint does NOT persist until Apply Theme is clicked
        composeRule.onNodeWithTag("studio_mode_dark").performClick()
        composeRule.onNodeWithTag("studio_color_soft_pink").performClick()
        assertTrue(updatedConfigs.isEmpty())
        composeRule.onNodeWithTag("theme_studio_apply_button").assertIsEnabled()

        // Enabling Live Preview updates live preview callback ONLY, never saved prefs
        composeRule.onNodeWithTag("theme_studio_live_preview_switch")
            .assertIsOff()
            .performClick()
            .assertIsOn()
        composeRule.waitForIdle()
        assertTrue(updatedConfigs.isEmpty())
        assertEquals("#E95D8D", livePreviewEvents.lastOrNull()?.customPrimaryHex)
        assertEquals(AppearanceMode.DARK, livePreviewEvents.lastOrNull()?.appearanceMode)

        // Selecting another colour auto-disables Live Preview cleanly
        composeRule.onNodeWithTag("studio_color_baby_blue").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theme_studio_live_preview_switch").assertIsOff()
        assertEquals(null, livePreviewEvents.lastOrNull())
        assertTrue(updatedConfigs.isEmpty())

        // Re-enable Live Preview then leave Theme Studio -> DisposableEffect clears preview
        composeRule.onNodeWithTag("theme_studio_live_preview_switch").performClick().assertIsOn()
        composeRule.runOnUiThread { showStudio = false }
        composeRule.waitForIdle()
        assertEquals(null, livePreviewEvents.lastOrNull())
        assertTrue(updatedConfigs.isEmpty())

        // Re-enter, stage colour, and explicitly click Apply Theme to commit
        composeRule.runOnUiThread { showStudio = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_mode_dark").performClick()
        composeRule.onNodeWithTag("studio_color_soft_pink").performClick()
        composeRule.onNodeWithTag("theme_studio_apply_button").assertIsEnabled().performClick()
        assertEquals(1, updatedConfigs.size)
        assertEquals(AppearanceMode.DARK, updatedConfigs.first().appearanceMode)
        assertEquals("#E95D8D", updatedConfigs.first().customPrimaryHex)
    }
}
