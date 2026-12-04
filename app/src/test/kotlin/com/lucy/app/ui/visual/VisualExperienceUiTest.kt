package com.lucy.app.ui.visual

import android.Manifest
import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.lucy.app.MainUiState
import com.lucy.app.core.analytics.LucyDashboardAdvisor
import com.lucy.app.core.analytics.LucyExpression
import com.lucy.app.core.error.AppResult
import com.lucy.app.data.backup.BackupPreview
import com.lucy.app.data.cloud.EntitlementState
import com.lucy.app.data.local.ProfileEntity
import com.lucy.app.data.prefs.MotionPreference
import com.lucy.app.data.prefs.UserPreferences
import com.lucy.app.data.repository.CurrencyTransactionSummary
import com.lucy.app.ui.components.LucyMascot
import com.lucy.app.ui.components.ThemeBackground
import com.lucy.app.ui.onboarding.OnboardingScreen
import com.lucy.app.ui.settings.RestoreBackupConfirmationDialog
import com.lucy.app.ui.settings.SettingsScreen
import com.lucy.app.ui.theme.LucyTheme
import com.lucy.app.ui.theme.ThemesScreen
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import uniffi.lucy_core.CurrencyInfo

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp")
class VisualExperienceUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun lucyMascotRendersAllFifteenExpressionsUnderThemeAndReducedMotion() {
        composeRule.setContent {
            LucyTheme(themeId = "cyber-mint", reducedMotion = true) {
                Column {
                    LucyExpression.entries.forEach { expression ->
                        LucyMascot(
                            expression = expression,
                            themeId = "cyber-mint",
                        )
                    }
                }
            }
        }

        LucyExpression.entries.forEach { expression ->
            composeRule
                .onNodeWithContentDescription(LucyDashboardAdvisor.accessibilityDescription(expression))
                .assertExists()
        }
    }

    @Test
    fun themeBackgroundRespectsParticlesEnabledFlag() {
        composeRule.setContent {
            LucyTheme(themeId = "sakura-blossom", reducedMotion = true) {
                ThemeBackground(particlesEnabled = true)
            }
        }
        composeRule
            .onNodeWithContentDescription("Sakura Blossom ambient Sakura Petals")
            .assertExists()
    }

    @Test
    fun settingsScreenLaunchesThemeStudioAndUpdatesToggles() {
        var openedThemeStudio = false
        val soundChanges = mutableListOf<Boolean>()
        val hapticsChanges = mutableListOf<Boolean>()
        val particleChanges = mutableListOf<Boolean>()
        val motionChanges = mutableListOf<MotionPreference>()

        val state = MainUiState.Ready(
            preferences = UserPreferences(
                onboardingDone = true,
                themeId = "classic-lucy",
                motionPreference = MotionPreference.SYSTEM,
                soundEnabled = true,
                hapticsEnabled = true,
                particlesEnabled = true,
            ),
            profile = ProfileEntity(
                id = 1,
                displayName = "Sam",
                currency = "USD",
                timezoneId = "UTC",
                themeId = "classic-lucy",
                createdAtMs = 1L,
            ),
            activeCurrency = "USD",
            todayIsoDate = "2026-12-01",
            hourOfDay = 10,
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
        )

        composeRule.setContent {
            LucyTheme(themeId = state.preferences.themeId, reducedMotion = true) {
                SettingsScreen(
                    state = state,
                    onUpdateProfile = { _, _ -> AppResult.Success(state.profile!!) },
                    onOpenCategoryManager = {},
                    onSelectTheme = {},
                    onSetMotionPreference = { motionChanges += it },
                    onSetSoundEnabled = { soundChanges += it },
                    onSetHapticsEnabled = { hapticsChanges += it },
                    onSetParticlesEnabled = { particleChanges += it },
                    onOpenThemes = { openedThemeStudio = true },
                )
            }
        }

        val list = composeRule.onNodeWithTag("settings_list")
        list.performScrollToNode(hasText("Active: Classic Lucy"))
        composeRule.onNodeWithText("Active: Classic Lucy").assertIsDisplayed()

        list.performScrollToNode(hasText("Open Theme Studio (225 themes)"))
        composeRule.onNodeWithTag("open_theme_studio_button").performClick()
        assertEquals(true, openedThemeStudio)

        list.performScrollToNode(hasText("Sound Effects"))
        composeRule.onNodeWithText("Sound Effects").performClick()
        assertEquals(listOf(false), soundChanges)

        list.performScrollToNode(hasText("Haptic Feedback"))
        composeRule.onNodeWithText("Haptic Feedback").performClick()
        assertEquals(listOf(false), hapticsChanges)

        list.performScrollToNode(hasText("Ambient Particles"))
        composeRule.onNodeWithText("Ambient Particles").performClick()
        assertEquals(listOf(false), particleChanges)

        list.performScrollToNode(hasText("Reduced"))
        composeRule.onNodeWithText("Reduced").performClick()
        assertEquals(listOf(MotionPreference.REDUCED), motionChanges)
    }

    @Test
    fun themesScreenSearchesFiltersFavoritesAndOpensLivePreview() {
        val selectedThemes = mutableListOf<String>()
        val toggledFavorites = mutableListOf<String>()

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                ThemesScreen(
                    activeThemeId = "classic-lucy",
                    favoriteThemeIds = setOf("classic-lucy"),
                    recentThemeIds = listOf("classic-lucy"),
                    userLevel = 1,
                    entitlement = EntitlementState(),
                    onSelectTheme = { selectedThemes += it },
                    onToggleFavorite = { toggledFavorites += it },
                    onNavigateBack = {},
                )
            }
        }

        composeRule.onNodeWithText("225 of 225 themes").assertIsDisplayed()
        composeRule.onNodeWithTag("themes_search_input").performTextInput("Cyber Mint")
        composeRule.onNodeWithText("Cyber Mint · Dark").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Favorite Cyber Mint").performClick()
        assertEquals(listOf("cyber-mint"), toggledFavorites)

        composeRule.onNodeWithText("Apply").performClick()
        assertEquals(listOf("cyber-mint"), selectedThemes)
    }

    @Test
    fun onboardingStepThreeDisplaysFourStarterThemes() {
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                OnboardingScreen(
                    initialName = "Sam",
                    initialCurrency = "USD",
                    initialThemeId = "classic-lucy",
                    currencies = listOf(CurrencyInfo("USD", 2u, "US$", "US Dollar")),
                    categoryCount = 13,
                    onComplete = { name, currency, theme ->
                        AppResult.Success(ProfileEntity(1, name, currency, "UTC", theme, 1L))
                    },
                )
            }
        }

        // Step 1 (Welcome) -> Step 2A (Name) -> Step 2B (Currency) -> Step 3 (Theme & Colour Selection)
        composeRule.onNodeWithTag("onboarding_get_started_button").performClick()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()

        composeRule.onNodeWithText("Classic Lucy").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Midnight Indigo").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Forest Sage").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Sakura Blossom").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun settingsScreenDisplaysNotificationsBackupControlsAndRestoreConfirmationDialog() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val dailyToggles = mutableListOf<Boolean>()
        val goalToggles = mutableListOf<Boolean>()
        val selectedHours = mutableListOf<Int>()
        var restoreConfirmed = false

        val state = MainUiState.Ready(
            preferences = UserPreferences(
                onboardingDone = true,
                themeId = "classic-lucy",
                dailyReminderEnabled = true,
                dailyReminderHour = 19,
                goalReminderEnabled = false,
            ),
            profile = ProfileEntity(1, "Sam", "USD", "UTC", "classic-lucy", 1L),
            activeCurrency = "USD",
            todayIsoDate = "2026-12-01",
            hourOfDay = 10,
            timezoneId = "UTC",
            categories = emptyList(),
            recentTransactions = emptyList(),
            transactionCount = 4,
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
        )

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                Column {
                    SettingsScreen(
                        state = state,
                        onUpdateProfile = { _, _ -> AppResult.Success(state.profile!!) },
                        onOpenCategoryManager = {},
                        onSelectTheme = {},
                        onSetMotionPreference = {},
                        onSetDailyReminderEnabled = { dailyToggles += it },
                        onSetGoalReminderEnabled = { goalToggles += it },
                        onSetDailyReminderHour = { selectedHours += it },
                    )
                    RestoreBackupConfirmationDialog(
                        preview = BackupPreview(
                            schemaVersion = 1,
                            exportedAtMs = 1L,
                            profileName = "Sam",
                            profileCurrency = "USD",
                            categoryCount = 13,
                            goalCount = 2,
                            goalEntryCount = 5,
                            transactionCount = 18,
                            rewardEventCount = 9,
                            achievementCount = 3,
                            dailyClaimCount = 4,
                            earliestTransactionDate = "2026-11-01",
                            latestTransactionDate = "2026-12-01",
                        ),
                        isBusy = false,
                        onConfirm = { restoreConfirmed = true },
                        onDismiss = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("Restore local backup?").assertIsDisplayed()
        composeRule.onNodeWithText("Transactions: 18 · Categories: 13").assertIsDisplayed()
        composeRule.onNodeWithText("Replace & Restore").performClick()
        assertEquals(true, restoreConfirmed)

        val list = composeRule.onNodeWithTag("settings_list")
        list.performScrollToNode(hasText("Daily Check-In Reminder"))
        composeRule.onNodeWithText("Daily Check-In Reminder").performClick()
        assertEquals(listOf(false), dailyToggles)

        list.performScrollToNode(hasText("Goal Deadline Nudges"))
        composeRule.onNodeWithText("Goal Deadline Nudges").performClick()
        assertEquals(listOf(true), goalToggles)

        list.performScrollToNode(hasText("9:00 AM"))
        composeRule.onNodeWithText("9:00 AM").performClick()
        assertEquals(listOf(9), selectedHours)

        list.performScrollToNode(hasText("Export Backup (JSON)"))
        composeRule.onNodeWithText("Export Backup (JSON)").assertIsDisplayed()
        list.performScrollToNode(hasText("Restore from Backup (JSON)"))
        composeRule.onNodeWithText("Restore from Backup (JSON)").assertIsDisplayed()
    }
}
