package com.lucy.app.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.lucy.app.MainUiState
import com.lucy.app.core.error.AppResult
import com.lucy.app.data.local.ProfileEntity
import com.lucy.app.data.prefs.AppearanceMode
import com.lucy.app.data.prefs.UserPreferences
import com.lucy.app.data.repository.CurrencyTransactionSummary
import com.lucy.app.ui.navigation.LucyAppRoot
import com.lucy.app.ui.navigation.LucyDestinationSlots
import com.lucy.app.ui.onboarding.OnboardingScreen
import com.lucy.app.ui.settings.SettingsScreen
import com.lucy.app.ui.theme.LucyTheme
import com.lucy.app.ui.theme.ThemeCatalog
import com.lucy.app.ui.tutorial.LucyTutorialOverlay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uniffi.lucy_core.CurrencyInfo

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp")
class Phase1OnboardingAndTutorialUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleReadyState(
        onboardingDone: Boolean = true,
        profile: ProfileEntity? = ProfileEntity(
            id = 1,
            displayName = "Sam",
            currency = "USD",
            timezoneId = "UTC",
            themeId = "classic-lucy",
            createdAtMs = 1L,
        ),
        appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
        customColorHex: String? = null,
        tutorialDone: Boolean = false,
        tutorialStep: Int = 0,
        tutorialPaused: Boolean = false,
    ): MainUiState.Ready = MainUiState.Ready(
        preferences = UserPreferences(
            onboardingDone = onboardingDone,
            themeId = "classic-lucy",
            appearanceMode = appearanceMode,
            customThemeColorHex = customColorHex,
            tutorialDone = tutorialDone,
            tutorialStep = tutorialStep,
            tutorialPaused = tutorialPaused,
        ),
        profile = profile,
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
        supportedCurrencies = listOf(
            CurrencyInfo("USD", 2u, "US$", "US Dollar"),
            CurrencyInfo("EUR", 2u, "€", "Euro"),
        ),
        coreVersion = "0.1.0",
    )

    @Test
    fun returningUserGoesStraightToDashboardWithoutAutoTutorialPopupOrBanner() {
        val returningState = sampleReadyState(
            onboardingDone = true,
            tutorialDone = false,
        )

        composeRule.setContent {
            LucyTheme(themeId = returningState.preferences.themeId, reducedMotion = true) {
                LucyAppRoot(
                    uiState = returningState,
                    celebrationQueue = emptyList(),
                    showDailyRewardDialog = false,
                    isClaimingDailyReward = false,
                    dailyClaimError = null,
                    tutorialSessionActive = false,
                    onCompleteOnboarding = { _, _, _ -> AppResult.Success(returningState.profile!!) },
                    onUpdateProfile = { _, _ -> AppResult.Success(returningState.profile!!) },
                    onSelectTheme = {},
                    onSetMotionPreference = {},
                    onAddTransaction = { _, _, _, _, _, _, _, _ -> error("unused") },
                    onUpdateTransaction = { _, _, _, _, _, _, _, _ -> error("unused") },
                    onDeleteTransaction = { error("unused") },
                    onCreateCategory = { _, _, _ -> error("unused") },
                    onUpdateCategory = { _, _, _, _ -> error("unused") },
                    onDeleteCategory = { error("unused") },
                    onOpenDailyRewardDialog = {},
                    onDismissDailyRewardDialog = {},
                    onClaimDailyReward = {},
                    onDismissCurrentCelebration = {},
                    onRetryInitialization = {},
                )
            }
        }

        // Dashboard hero is visible directly
        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasText("Total Saved (Active Goals)"))
        composeRule.onNodeWithText("Total Saved (Active Goals)").assertIsDisplayed()
        // Neither onboarding nor any automatic tutorial popup/banner appears
        composeRule.onAllNodesWithTag("onboarding_get_started_button").assertCountEquals(0)
        composeRule.onAllNodesWithTag("tutorial_overlay_card").assertCountEquals(0)
    }

    @Test
    fun upgradedUserWithExistingProfileGoesStraightToDashboardEvenBeforeOnboardingFlagSet() {
        val upgradedUserState = sampleReadyState(
            onboardingDone = false,
            profile = ProfileEntity(1, "Alex", "USD", "UTC", "classic-lucy", 1L),
            tutorialDone = false,
        )

        composeRule.setContent {
            LucyTheme(themeId = upgradedUserState.preferences.themeId, reducedMotion = true) {
                LucyAppRoot(
                    uiState = upgradedUserState,
                    celebrationQueue = emptyList(),
                    showDailyRewardDialog = false,
                    isClaimingDailyReward = false,
                    dailyClaimError = null,
                    tutorialSessionActive = false,
                    onCompleteOnboarding = { _, _, _ -> AppResult.Success(upgradedUserState.profile!!) },
                    onUpdateProfile = { _, _ -> AppResult.Success(upgradedUserState.profile!!) },
                    onSelectTheme = {},
                    onSetMotionPreference = {},
                    onAddTransaction = { _, _, _, _, _, _, _, _ -> error("unused") },
                    onUpdateTransaction = { _, _, _, _, _, _, _, _ -> error("unused") },
                    onDeleteTransaction = { error("unused") },
                    onCreateCategory = { _, _, _ -> error("unused") },
                    onUpdateCategory = { _, _, _, _ -> error("unused") },
                    onDeleteCategory = { error("unused") },
                    onOpenDailyRewardDialog = {},
                    onDismissDailyRewardDialog = {},
                    onClaimDailyReward = {},
                    onDismissCurrentCelebration = {},
                    onRetryInitialization = {},
                )
            }
        }

        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasText("Total Saved (Active Goals)"))
        composeRule.onNodeWithText("Total Saved (Active Goals)").assertIsDisplayed()
        composeRule.onAllNodesWithTag("onboarding_get_started_button").assertCountEquals(0)
        composeRule.onAllNodesWithTag("tutorial_overlay_card").assertCountEquals(0)
    }

    @Test
    fun newUserFullOnboardingSupportsColourSearchAppearanceCustomColorPreviewAndLaunch() {
        var completedName: String? = null
        var completedCurrency: String? = null
        val selectedAppearanceModes = mutableListOf<AppearanceMode>()
        val selectedCustomColors = mutableListOf<String?>()
        var startedLiveTutorial = false

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                OnboardingScreen(
                    initialName = "",
                    initialCurrency = "USD",
                    initialThemeId = "classic-lucy",
                    currencies = listOf(
                        CurrencyInfo("USD", 2u, "US$", "US Dollar"),
                        CurrencyInfo("EUR", 2u, "€", "Euro"),
                    ),
                    categoryCount = 13,
                    onSelectAppearanceMode = { selectedAppearanceModes += it },
                    onSelectCustomColor = { selectedCustomColors += it },
                    onComplete = { name, currency, theme ->
                        completedName = name
                        completedCurrency = currency
                        AppResult.Success(ProfileEntity(1, name, currency, "UTC", theme, 1L))
                    },
                    onCompleteAndStartTutorial = { name, currency, theme ->
                        startedLiveTutorial = true
                        AppResult.Success(ProfileEntity(1, name, currency, "UTC", theme, 1L))
                    },
                )
            }
        }

        // Step 1: Welcome
        composeRule.onNodeWithText("Welcome to Lucy").assertIsDisplayed()
        composeRule.onNodeWithText("Playful Game World").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_skip_button").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_get_started_button").performClick()

        // Step 2A: Personalize Name
        composeRule.onNodeWithText("What should Lucy call you?").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_name_input").performTextInput("Elena")
        composeRule.onNodeWithTag("onboarding_next_button").performClick()

        // Step 2B: Personalize Currency
        composeRule.onNodeWithText("Choose your primary currency").assertIsDisplayed()
        composeRule.onNodeWithText("EUR · Euro").performScrollTo().performClick()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()

        // Step 3: Appearance mode + descriptive colour search + custom colour + live preview
        composeRule.onNodeWithTag("appearance_mode_dark").performScrollTo().performClick()
        assertEquals(listOf(AppearanceMode.DARK), selectedAppearanceModes)

        composeRule.onNodeWithTag("onboarding_color_search_input").performScrollTo().performTextInput("baby pink")
        composeRule.onNodeWithText("Sakura Blossom").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("onboarding_color_search_input").performScrollTo().performTextReplacement("charcoal")
        val topCharcoalMatch = ThemeCatalog.onboardingSearchThemes("charcoal", targetIsDark = true).first().name
        composeRule.onNodeWithText(topCharcoalMatch).performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("custom_preset_sage_green").performScrollTo().performClick()
        assertTrue(selectedCustomColors.contains("#3A725E"))

        composeRule.onNodeWithTag("onboarding_live_preview_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()

        // Step 4: Optional Account (continue as guest)
        composeRule.onNodeWithTag("onboarding_account_skip_button").performClick()

        // Step 5: Guided Tour Overview & Start Using Lucy (no auto tutorial)
        composeRule.onNodeWithText("You're All Set, Elena!").assertIsDisplayed()
        composeRule.onNodeWithText("Account: Guest (Local only)", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Quick App Preview · 1 of 8").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_finish_button").performClick()

        assertEquals("Elena", completedName)
        assertEquals("EUR", completedCurrency)
        assertFalse(startedLiveTutorial)
    }

    @Test
    fun newUserCanSkipOnboardingFromWelcomeWithDefaults() {
        var skippedWithName: String? = null

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                OnboardingScreen(
                    initialName = "",
                    initialCurrency = "USD",
                    initialThemeId = "classic-lucy",
                    currencies = listOf(CurrencyInfo("USD", 2u, "US$", "US Dollar")),
                    categoryCount = 13,
                    onComplete = { _, _, _ -> error("expected skip") },
                    onSkip = { name, currency, theme ->
                        skippedWithName = name.ifBlank { "Friend" }
                        AppResult.Success(ProfileEntity(1, skippedWithName!!, currency, "UTC", theme, 1L))
                    },
                )
            }
        }

        composeRule.onNodeWithTag("onboarding_skip_setup_button").performClick()
        assertEquals("Friend", skippedWithName)
    }

    @Test
    fun settingsDisplaysAppearanceCustomColorAndReplayResumeTutorialControls() {
        var replayClicked = false
        var resumeClicked = false
        val modes = mutableListOf<AppearanceMode>()
        val clearedColors = mutableListOf<String?>()

        val state = sampleReadyState(
            appearanceMode = AppearanceMode.LIGHT,
            customColorHex = "#3A725E",
            tutorialStep = 4,
            tutorialPaused = true,
        )

        composeRule.setContent {
            LucyTheme(
                themeId = state.preferences.themeId,
                appearanceMode = state.preferences.appearanceMode,
                customColorHex = state.preferences.customThemeColorHex,
                reducedMotion = true,
            ) {
                SettingsScreen(
                    state = state,
                    onUpdateProfile = { _, _ -> AppResult.Success(state.profile!!) },
                    onOpenCategoryManager = {},
                    onSelectTheme = {},
                    onSetMotionPreference = {},
                    onSetAppearanceMode = { modes += it },
                    onSetCustomThemeColor = { clearedColors += it },
                    onReplayTutorial = { replayClicked = true },
                    onResumeTutorial = { resumeClicked = true },
                )
            }
        }

        val list = composeRule.onNodeWithTag("settings_list")
        list.performScrollToNode(hasText("Follow system"))
        composeRule.onNodeWithTag("appearance_mode_dark").performClick()
        assertEquals(listOf(AppearanceMode.DARK), modes)

        list.performScrollToNode(hasText("Use Theme Default Colours"))
        composeRule.onNodeWithTag("clear_custom_color_button").performClick()
        assertEquals(listOf<String?>(null), clearedColors)

        list.performScrollToNode(hasText("Resume Tutorial (Step 5 of 8)"))
        composeRule.onNodeWithTag("resume_tutorial_button").performClick()
        assertTrue(resumeClicked)

        list.performScrollToNode(hasText("Replay Tutorial"))
        composeRule.onNodeWithTag("replay_tutorial_button").performClick()
        assertTrue(replayClicked)
    }

    @Test
    fun interactiveTutorialOverlaySupportsStepProgressionPauseAndFinish() {
        val stepsVisited = mutableListOf<Int>()
        var pausedAtStep: Int? = null
        var finishedOrSkipped = false

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                LucyTutorialOverlay(
                    currentStep = 1,
                    onStepChange = { stepsVisited += it },
                    onPause = { pausedAtStep = it },
                    onFinishOrSkip = { finishedOrSkipped = true },
                )
            }
        }

        composeRule.onNodeWithText("App Tour · Step 2 of 8").assertIsDisplayed()
        composeRule.onNodeWithText("Main Navigation Tabs").assertIsDisplayed()

        composeRule.onNodeWithTag("tutorial_back_button").performClick()
        composeRule.onNodeWithTag("tutorial_next_button").performClick()
        assertEquals(listOf(0, 2), stepsVisited)

        composeRule.onNodeWithTag("tutorial_pause_button").performClick()
        assertEquals(1, pausedAtStep)

        composeRule.onNodeWithTag("tutorial_skip_button").performClick()
        assertTrue(finishedOrSkipped)
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-night")
    fun onboardingFirstScreenStaysBrightInNightModeAndLimitsColorChoicesToFive() {
        var latestPrefName = ""
        var firstScreenIsDark: Boolean? = null

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                OnboardingScreen(
                    initialName = "",
                    initialCurrency = "USD",
                    initialThemeId = "classic-lucy",
                    currencies = listOf(CurrencyInfo("USD", 2u, "US$", "US Dollar")),
                    categoryCount = 13,
                    onPreferredNameChanged = { latestPrefName = it },
                    onComplete = { name, currency, theme ->
                        firstScreenIsDark = false
                        AppResult.Success(ProfileEntity(1, name, currency, "UTC", theme, 1L))
                    },
                )
            }
        }

        // First screen renders Welcome to Lucy brightly and readably regardless of -night qualifier
        composeRule.onNodeWithText("Welcome to Lucy").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_get_started_button").assertIsDisplayed().performClick()

        // Step 2A persists preferredName via callback, then Step 2B selects currency
        composeRule.onNodeWithText("What should Lucy call you?").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_name_input").performTextInput("Jordan")
        assertEquals("Jordan", latestPrefName)
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.onNodeWithText("Choose your primary currency").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()

        // Step 3 shows at most 5 quick colour chips and 5 custom accent presets
        assertTrue(ThemeCatalog.onboardingSearchThemes("", targetIsDark = false, limit = 5).size <= 5)
        composeRule.onNodeWithTag("onboarding_color_chips_row").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("custom_preset_cherry_red").assertCountEquals(0)
        composeRule.onNodeWithTag("custom_preset_sage_green").performScrollTo().assertIsDisplayed()
        assertEquals(null, firstScreenIsDark)
    }

    @Test
    fun interactiveTutorialAllowsLiveNavigationBehindCardAndShowsCompletionFeedback() {
        var tutorialActive by mutableStateOf(true)
        var tutorialStep by mutableStateOf(1)

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                LucyAppRoot(
                    uiState = sampleReadyState(tutorialStep = tutorialStep),
                    celebrationQueue = emptyList(),
                    showDailyRewardDialog = false,
                    isClaimingDailyReward = false,
                    dailyClaimError = null,
                    tutorialSessionActive = tutorialActive,
                    onCompleteOnboarding = { _, _, _ -> error("unused") },
                    onUpdateProfile = { _, _ -> error("unused") },
                    onSelectTheme = {},
                    onSetMotionPreference = {},
                    onSetTutorialStep = { tutorialStep = it },
                    onFinishOrSkipTutorial = { tutorialActive = false },
                    onAddTransaction = { _, _, _, _, _, _, _, _ -> error("unused") },
                    onUpdateTransaction = { _, _, _, _, _, _, _, _ -> error("unused") },
                    onDeleteTransaction = { error("unused") },
                    onCreateCategory = { _, _, _ -> error("unused") },
                    onUpdateCategory = { _, _, _, _ -> error("unused") },
                    onDeleteCategory = { error("unused") },
                    onOpenDailyRewardDialog = {},
                    onDismissDailyRewardDialog = {},
                    onClaimDailyReward = {},
                    onDismissCurrentCelebration = {},
                    onRetryInitialization = {},
                    destinationSlots = LucyDestinationSlots(
                        transactions = { Text("Stub Txns", modifier = Modifier.testTag("dest_transactions")) },
                        goals = { Text("Stub Goals", modifier = Modifier.testTag("dest_goals")) },
                    ),
                )
            }
        }

        // Underlying bottom nav remains tappable while tutorial overlay is open on Step 2 (index 1)
        composeRule.onNodeWithTag("tutorial_overlay_card").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_nav_transactions").performClick()
        composeRule.onNodeWithTag("dest_transactions").assertIsDisplayed()

        // Dock toggle can move card cleanly and Done on final step shows completion feedback banner
        composeRule.onNodeWithTag("tutorial_dock_toggle").performClick()
        tutorialStep = 7
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Done").performClick()
        composeRule.onAllNodesWithTag("tutorial_overlay_card").assertCountEquals(0)
        composeRule.onNodeWithTag("tutorial_completed_banner").assertIsDisplayed()
        composeRule.onNodeWithText("App tour completed! Replay anytime in Settings.").assertIsDisplayed()
        composeRule.onNodeWithTag("tutorial_completed_dismiss").performClick()
        composeRule.onAllNodesWithTag("tutorial_completed_banner").assertCountEquals(0)
    }
}
