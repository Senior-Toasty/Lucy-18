package com.lucy.app.ui

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.lucy.app.MainUiState
import com.lucy.app.core.analytics.LucyExpression
import com.lucy.app.core.error.AppResult
import com.lucy.app.data.local.ProfileEntity
import com.lucy.app.data.prefs.MascotPreferencesConfig
import com.lucy.app.data.prefs.ThemePreferencesConfig
import com.lucy.app.data.prefs.UserPreferences
import com.lucy.app.data.repository.CurrencyTransactionSummary
import com.lucy.app.testutil.FakeGamificationCoreClient
import com.lucy.app.ui.mascot.MascotCosmeticCategory
import com.lucy.app.ui.mascot.MascotCustomizationScreen
import com.lucy.app.ui.mascot.MascotProgressionContext
import com.lucy.app.ui.rewards.BadgeFilter
import com.lucy.app.ui.rewards.RewardsContent
import com.lucy.app.ui.rewards.RewardsTab
import com.lucy.app.ui.rewards.RewardsUiState
import com.lucy.app.ui.settings.SettingsScreen
import com.lucy.app.ui.theme.LucyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uniffi.lucy_core.CurrencyInfo
import uniffi.lucy_core.StreakState

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp")
class Phase8MascotUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun mascotStudioRendersCategoriesBlocksLockedApplySupportsCancelApplyResetAndCompat() {
        val savedConfigs = mutableListOf<MascotPreferencesConfig>()
        var resetCalls = 0

        val starterProgression = MascotProgressionContext(
            userLevel = 1,
            longestStreakDays = 0,
            unlockedBadgeCodes = emptySet(),
        )

        composeRule.setContent {
            LucyTheme(
                themeConfig = ThemePreferencesConfig(themeId = "classic-lucy"),
                mascotConfig = MascotPreferencesConfig.DEFAULT,
                reducedMotion = true,
            ) {
                MascotCustomizationScreen(
                    persistedConfig = MascotPreferencesConfig.DEFAULT,
                    progression = starterProgression,
                    onSaveConfig = { cfg ->
                        savedConfigs += cfg
                        AppResult.Success(cfg)
                    },
                    onResetConfig = {
                        resetCalls += 1
                        AppResult.Success(Unit)
                    },
                    onNavigateBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("mascot_studio_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("mascot_live_preview").assertIsDisplayed()

        // All 6 category chips are navigable
        MascotCosmeticCategory.entries.forEach { category ->
            composeRule.onNodeWithTag("mascot_category_row")
                .performScrollToNode(hasTestTag("mascot_category_${category.name.lowercase()}"))
            composeRule.onNodeWithTag("mascot_category_${category.name.lowercase()}")
                .assertHeightIsAtLeast(48.dp)
        }

        // Pinned preview & category row stay visible even when scrolling items list to bottom
        composeRule.onNodeWithTag("mascot_items_list")
            .performScrollToNode(hasTestTag("mascot_item_outfit_volcanic_ember"))
        composeRule.onNodeWithTag("mascot_pinned_preview").assertIsDisplayed()
        composeRule.onNodeWithTag("mascot_live_preview").assertIsDisplayed()
        composeRule.onNodeWithTag("mascot_category_row").assertIsDisplayed()

        // Selecting an unlocked outfit immediately updates the live preview text
        composeRule.onNodeWithTag("mascot_items_list")
            .performScrollToNode(hasTestTag("mascot_item_outfit_harbor_navy"))
        composeRule.onNodeWithTag("mascot_item_outfit_harbor_navy").performClick()
        composeRule.onNodeWithText("Harbor Navy Hoodie · Clean Studio").assertIsDisplayed()

        // Tapping a locked item shows live lock preview banner, never shows Owned/Equipped, & keeps Apply disabled
        composeRule.onNodeWithTag("mascot_category_headwear").performClick()
        composeRule.onNodeWithTag("mascot_items_list")
            .performScrollToNode(hasTestTag("mascot_item_hat_wizard_hat"))
        composeRule.onNodeWithTag("mascot_item_hat_wizard_hat").performClick()
        composeRule.onNodeWithTag("mascot_items_list")
            .performScrollToNode(hasTestTag("mascot_lock_banner"))
        composeRule.onNodeWithTag("mascot_lock_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Locked Preview").assertIsDisplayed()
        composeRule.onNodeWithTag("mascot_apply_button").assertIsNotEnabled()
        assertTrue(savedConfigs.isEmpty())

        // Cancel restores cleanly back to persisted Equipped state
        composeRule.onNodeWithTag("mascot_cancel_button").performClick()
        composeRule.onNodeWithTag("mascot_lock_banner").assertDoesNotExist()

        // Selecting unlocked item enables Apply & commits
        composeRule.onNodeWithTag("mascot_items_list")
            .performScrollToNode(hasTestTag("mascot_item_hat_cozy_beanie"))
        composeRule.onNodeWithTag("mascot_item_hat_cozy_beanie").performClick()
        composeRule.onNodeWithTag("mascot_apply_button").assertIsEnabled().performClick()
        assertEquals(1, savedConfigs.size)
        assertEquals("hat_cozy_beanie", savedConfigs.first().hatId)
        composeRule.onNodeWithTag("mascot_items_list")
            .performScrollToNode(hasTestTag("mascot_feedback_banner"))
        composeRule.onNodeWithTag("mascot_feedback_banner").assertIsDisplayed()

        // Reset restores default cleanly
        composeRule.onNodeWithTag("mascot_reset_button").assertIsEnabled().performClick()
        assertEquals(1, resetCalls)
    }

    @Test
    fun mascotStudioPrismGlassesThemeSyncAndHatHeadsetCompatibilityWork() {
        val savedConfigs = mutableListOf<MascotPreferencesConfig>()
        val unlockedProgression = MascotProgressionContext(
            userLevel = 6,
            longestStreakDays = 5,
            unlockedBadgeCodes = setOf("deposit_spark"),
        )
        val initialConfig = MascotPreferencesConfig(accessoryId = "acc_cyber_headset")

        composeRule.setContent {
            LucyTheme(
                themeConfig = ThemePreferencesConfig(themeId = "sakura-blossom"),
                mascotConfig = initialConfig,
                reducedMotion = true,
            ) {
                MascotCustomizationScreen(
                    persistedConfig = initialConfig,
                    progression = unlockedProgression,
                    onSaveConfig = { cfg ->
                        savedConfigs += cfg
                        AppResult.Success(cfg)
                    },
                    onResetConfig = { AppResult.Success(Unit) },
                    onNavigateBack = {},
                )
            }
        }

        // Selecting a hat swaps Studio Headset off with clear compatibility notice
        composeRule.onNodeWithTag("mascot_category_row")
            .performScrollToNode(hasTestTag("mascot_category_headwear"))
        composeRule.onNodeWithTag("mascot_category_headwear").performClick()
        composeRule.onNodeWithTag("mascot_item_hat_cozy_beanie").performClick()
        composeRule.onNodeWithTag("mascot_compat_banner").assertIsDisplayed()

        // Selecting Theme Prism Glasses reveals theme-sync toggle & applies cleanly
        composeRule.onNodeWithTag("mascot_category_row")
            .performScrollToNode(hasTestTag("mascot_category_eyewear"))
        composeRule.onNodeWithTag("mascot_category_eyewear").performClick()
        composeRule.onNodeWithTag("mascot_item_eyewear_prism_glasses").performClick()
        composeRule.onNodeWithTag("mascot_sync_theme_switch").assertIsDisplayed().performClick()

        composeRule.onNodeWithTag("mascot_apply_button").assertIsEnabled().performClick()
        assertEquals(1, savedConfigs.size)
        val applied = savedConfigs.first()
        assertEquals("hat_cozy_beanie", applied.hatId)
        assertEquals("acc_none", applied.accessoryId)
        assertEquals("eyewear_prism_glasses", applied.eyewearId)
        assertTrue(applied.syncEyewearWithTheme)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h568dp")
    fun mascotStudioFitsSmallAndroidScreenWithAccessibleTouchTargets() {
        composeRule.setContent {
            LucyTheme(
                themeConfig = ThemePreferencesConfig(themeId = "classic-lucy"),
                mascotConfig = MascotPreferencesConfig(hatId = "hat_cozy_beanie"),
                reducedMotion = true,
            ) {
                MascotCustomizationScreen(
                    persistedConfig = MascotPreferencesConfig(hatId = "hat_cozy_beanie"),
                    progression = MascotProgressionContext(userLevel = 2),
                    onSaveConfig = { AppResult.Success(it) },
                    onResetConfig = { AppResult.Success(Unit) },
                    onNavigateBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("mascot_studio_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("mascot_live_preview").assertIsDisplayed()
        composeRule.onNodeWithTag("mascot_cancel_button").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("mascot_apply_button").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("mascot_reset_button").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun settingsScreenExposesWorkingMascotStudioEntryPoint() {
        var settingsStudioClicks = 0

        val customMascot = MascotPreferencesConfig(
            outfitId = "outfit_harbor_navy",
            hatId = "hat_cozy_beanie",
            preferredExpressionName = LucyExpression.HAPPY.name,
        )
        val settingsState = MainUiState.Ready(
            preferences = UserPreferences(
                onboardingDone = true,
                themeId = "classic-lucy",
                guestMascotConfig = customMascot,
            ),
            profile = ProfileEntity(1, "Sam", "USD", "UTC", "classic-lucy", 1L),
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
            activeMascotConfig = customMascot,
        )

        composeRule.setContent {
            LucyTheme(
                themeConfig = ThemePreferencesConfig.DEFAULT,
                mascotConfig = customMascot,
                reducedMotion = true,
            ) {
                SettingsScreen(
                    state = settingsState,
                    onUpdateProfile = { _, _ -> AppResult.Success(settingsState.profile!!) },
                    onOpenCategoryManager = {},
                    onSelectTheme = {},
                    onSetMotionPreference = {},
                    onOpenMascotStudio = { settingsStudioClicks += 1 },
                )
            }
        }

        composeRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("open_mascot_studio_button"))
        composeRule.onNodeWithTag("open_mascot_studio_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals(1, settingsStudioClicks)
    }

    @Test
    fun rewardsScreenExposesWorkingMascotStudioEntryPoint() {
        var rewardsStudioClicks = 0
        val customMascot = MascotPreferencesConfig(
            outfitId = "outfit_harbor_navy",
            hatId = "hat_cozy_beanie",
            preferredExpressionName = LucyExpression.HAPPY.name,
        )
        val core = FakeGamificationCoreClient()
        val levelInfo = (core.levelInfo(100L) as AppResult.Success).data
        val streakEval = (
            core.evaluateStreak(
                StreakState(
                    current = 1u,
                    longest = 1u,
                    lastClaimDate = "2026-12-01",
                    freezeAvailable = true,
                    freezeRefilledOn = null,
                ),
                "2026-12-02",
            ) as AppResult.Success
            ).data

        composeRule.setContent {
            LucyTheme(
                themeConfig = ThemePreferencesConfig.DEFAULT,
                mascotConfig = customMascot,
                reducedMotion = true,
            ) {
                RewardsContent(
                    state = RewardsUiState.Ready(
                        totalXp = 100L,
                        totalCoins = 100L,
                        coinsEarned = 100L,
                        coinsSpent = 0L,
                        todayTxnXp = 0L,
                        todayTxnXpCap = 50L,
                        todayGoalXp = 0L,
                        todayGoalXpCap = 45L,
                        levelInfo = levelInfo,
                        streakEvaluation = streakEval,
                        badges = emptyList(),
                        unlockedCount = 0,
                        totalBadgesCount = 0,
                        selectedTab = RewardsTab.BADGES,
                        selectedFilter = BadgeFilter.ALL,
                        recentEvents = emptyList(),
                        todayIsoDate = "2026-12-02",
                        timezoneId = "UTC",
                    ),
                    onSelectTab = {},
                    onSelectFilter = {},
                    onSearchQueryChange = {},
                    onSelectCategory = {},
                    onSelectRarity = {},
                    onResetFilters = {},
                    onOpenDailyClaim = {},
                    onOpenMascotStudio = { rewardsStudioClicks += 1 },
                )
            }
        }

        composeRule.onNodeWithTag("rewards_list")
            .performScrollToNode(hasTestTag("rewards_open_mascot_studio_button"))
        composeRule.onNodeWithTag("rewards_open_mascot_studio_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals(1, rewardsStudioClicks)
    }
}
