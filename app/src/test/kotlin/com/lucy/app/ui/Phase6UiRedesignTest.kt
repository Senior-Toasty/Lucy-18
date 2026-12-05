package com.lucy.app.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import com.lucy.app.MainUiState
import com.lucy.app.core.error.AppResult
import com.lucy.app.data.cloud.CloudAuthState
import com.lucy.app.data.cloud.EntitlementState
import com.lucy.app.data.local.CategoryEntity
import com.lucy.app.data.local.ProfileEntity
import com.lucy.app.data.local.RewardEventEntity
import com.lucy.app.data.prefs.AppearanceMode
import com.lucy.app.data.prefs.UserPreferences
import com.lucy.app.data.repository.CurrencyTransactionSummary
import com.lucy.app.data.repository.GamificationRepository
import com.lucy.app.testutil.FakeGamificationCoreClient
import com.lucy.app.ui.cloud.CloudAccountContent
import com.lucy.app.ui.cloud.CloudAccountUiState
import com.lucy.app.ui.components.AddEditTransactionSheet
import com.lucy.app.ui.components.CategoryManagerSheet
import com.lucy.app.ui.components.ContributeWithdrawGoalSheet
import com.lucy.app.ui.components.CreateEditGoalSheet
import com.lucy.app.ui.components.CurrencyPickerSheet
import com.lucy.app.ui.onboarding.OnboardingScreen
import com.lucy.app.ui.rewards.BadgeCategory
import com.lucy.app.ui.rewards.BadgeDisplayItem
import com.lucy.app.ui.rewards.BadgeFilter
import com.lucy.app.ui.rewards.BadgeProgress
import com.lucy.app.ui.rewards.RewardsContent
import com.lucy.app.ui.rewards.RewardsTab
import com.lucy.app.ui.rewards.RewardsUiState
import com.lucy.app.ui.settings.SettingsScreen
import com.lucy.app.ui.theme.LucyTheme
import com.lucy.app.ui.theme.ThemesScreen
import com.lucy.app.ui.tutorial.LucyTutorialOverlay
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
class Phase6UiRedesignTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val coreClient = FakeGamificationCoreClient()
    private val fiftyCurrencies: List<CurrencyInfo> =
        (coreClient.supportedCurrencies() as AppResult.Success).data

    private val sampleCategories = listOf(
        CategoryEntity("cat_salary", "Salary", "💼", "#22c55e", isDefault = true, sortOrder = 0),
        CategoryEntity("cat_food", "Food & Dining", "🍔", "#f97316", isDefault = true, sortOrder = 1),
    )

    private fun assertNoInternalLabels() {
        composeRule.onAllNodes(hasText("Full Unlock", substring = true, ignoreCase = true)).assertCountEquals(0)
        composeRule.onAllNodes(hasText("Entitlement", substring = true, ignoreCase = true)).assertCountEquals(0)
        composeRule.onAllNodes(hasText("Owner", substring = true, ignoreCase = true)).assertCountEquals(0)
    }

    private fun sampleReadyState(
        themeId: String = "classic-lucy",
        appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    ): MainUiState.Ready = MainUiState.Ready(
        preferences = UserPreferences(
            onboardingDone = true,
            themeId = themeId,
            appearanceMode = appearanceMode,
        ),
        profile = ProfileEntity(
            id = 1,
            displayName = "Sam",
            currency = "USD",
            timezoneId = "UTC",
            themeId = themeId,
            createdAtMs = 1L,
        ),
        activeCurrency = "USD",
        todayIsoDate = "2026-12-01",
        hourOfDay = 10,
        timezoneId = "UTC",
        categories = sampleCategories,
        recentTransactions = emptyList(),
        transactionCount = 0,
        currencyTotals = CurrencyTransactionSummary("USD", 0L, 0L, 0L, 0),
        financialOverview = null,
        goals = emptyList(),
        upcomingDeadlineGoals = emptyList(),
        recentGoalEntries = emptyList(),
        overallSavings = null,
        totalXp = 320L,
        totalCoins = 140L,
        supportedCurrencies = fiftyCurrencies,
        coreVersion = "0.1.0",
    )

    private fun sampleRewardsState(selectedTab: RewardsTab = RewardsTab.BADGES): RewardsUiState.Ready {
        val levelInfo = (coreClient.levelInfo(320L) as AppResult.Success).data
        val streakEvaluation = (
            coreClient.evaluateStreak(
                StreakState(
                    current = 3u,
                    longest = 5u,
                    lastClaimDate = "2026-11-30",
                    freezeAvailable = true,
                    freezeRefilledOn = null,
                ),
                "2026-12-01",
            ) as AppResult.Success
        ).data

        val badgeDef = (coreClient.allAchievements() as AppResult.Success).data.first()
        val badgeItem = BadgeDisplayItem(
            definition = badgeDef,
            unlockedAtMs = 1_764_500_000_000L,
            displayName = badgeDef.name,
            displayDescription = badgeDef.description,
            displayIcon = badgeDef.icon,
            isMaskedSecret = false,
            requiresBudgetsNotice = false,
            category = BadgeCategory.TRANSACTIONS,
            progress = BadgeProgress(1L, 1L, 1f, "1 / 1"),
        )
        return RewardsUiState.Ready(
            totalXp = 320L,
            totalCoins = 140L,
            coinsEarned = 170L,
            coinsSpent = 30L,
            todayTxnXp = 20L,
            todayTxnXpCap = GamificationRepository.TXN_DAILY_XP_CAP,
            todayGoalXp = 15L,
            todayGoalXpCap = GamificationRepository.GOAL_CONTRIB_DAILY_XP_CAP,
            levelInfo = levelInfo,
            streakEvaluation = streakEvaluation,
            badges = listOf(badgeItem),
            unlockedCount = 1,
            totalBadgesCount = 250,
            selectedTab = selectedTab,
            selectedFilter = BadgeFilter.ALL,
            searchQuery = "",
            selectedCategory = null,
            selectedRarity = null,
            categoryCounts = mapOf(BadgeCategory.TRANSACTIONS to (1 to 10)),
            recentEvents = listOf(
                RewardEventEntity(
                    id = "ev_1",
                    kind = "daily_claim",
                    xp = 25L,
                    coins = 15L,
                    sourceType = "daily_claim",
                    sourceId = "2026-11-30",
                    localDate = "2026-11-30",
                    idempotencyKey = "daily_claim:2026-11-30",
                    createdAtMs = 1_764_500_000_000L,
                ),
            ),
            todayIsoDate = "2026-12-01",
            timezoneId = "UTC",
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h568dp")
    fun rewardsScreenRendersHeroTabsStatsAndMin48dpTargetsOnCompactPhone() {
        var currentTab = RewardsTab.BADGES
        val sampleState = sampleRewardsState(selectedTab = currentTab)
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                RewardsContent(
                    state = sampleState,
                    onSelectTab = { currentTab = it },
                    onSelectFilter = {},
                    onSearchQueryChange = {},
                    onSelectCategory = {},
                    onSelectRarity = {},
                    onResetFilters = {},
                    onOpenDailyClaim = {},
                )
            }
        }

        composeRule.onNodeWithText("Try asking").assertIsDisplayed()
        composeRule.onNodeWithTag("rewards_list")
            .performScrollToNode(hasText("Daily Check-In & Streak"))
        composeRule.onNodeWithText("Daily Check-In & Streak").assertIsDisplayed()
        composeRule.onNodeWithText("Claim Daily Reward")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("rewards_list")
            .performScrollToNode(hasTestTag("rewards_tab_badges"))
        composeRule.onNodeWithText("Badges (1/250)")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Stats")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        val firstBadgeName = sampleState.badges.first().displayName
        composeRule.onNodeWithTag("rewards_list")
            .performScrollToNode(hasText(firstBadgeName))
        composeRule.onNodeWithText(firstBadgeName).assertIsDisplayed()
        assertNoInternalLabels()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w840dp-h900dp")
    fun darkModeThemesAndBackButtonRenderWithoutInternalCopyOnWideScreen() {
        var themeBackClicked = false
        composeRule.setContent {
            LucyTheme(
                themeId = "midnight-indigo",
                appearanceMode = AppearanceMode.DARK,
                reducedMotion = true,
            ) {
                ThemesScreen(
                    activeThemeId = "midnight-indigo",
                    favoriteThemeIds = setOf("midnight-indigo"),
                    recentThemeIds = listOf("midnight-indigo", "classic-lucy"),
                    userLevel = 4,
                    entitlement = EntitlementState(),
                    onSelectTheme = {},
                    onToggleFavorite = {},
                    onNavigateBack = { themeBackClicked = true },
                )
            }
        }

        composeRule.onNodeWithText("Theme Studio").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
            .performClick()
        assertTrue(themeBackClicked)
        assertNoInternalLabels()
    }

    @Test
    fun settingsRespectsTouchTargetsInDarkMode() {
        val state = sampleReadyState(
            themeId = "midnight-indigo",
            appearanceMode = AppearanceMode.DARK,
        )
        composeRule.setContent {
            LucyTheme(
                themeId = "midnight-indigo",
                appearanceMode = AppearanceMode.DARK,
                reducedMotion = true,
            ) {
                SettingsScreen(
                    state = state,
                    onUpdateProfile = { _, _ -> AppResult.Success(state.profile!!) },
                    onOpenCategoryManager = {},
                    onSelectTheme = {},
                    onSetMotionPreference = {},
                )
            }
        }

        composeRule.onNodeWithText("Settings").assertIsDisplayed()
        val settingsList = composeRule.onNodeWithTag("settings_list")
        settingsList.performScrollToNode(hasText("Currency Converter & Exchange Rates"))
        composeRule.onNodeWithTag("open_currency_viewer_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        settingsList.performScrollToNode(hasText("Customize Navigation"))
        composeRule.onNodeWithText("Customize Navigation")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        assertNoInternalLabels()
    }

    @Test
    fun cloudAccountGuestViewDisplaysRedesignedHeaderAndSafeCopy() {
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                CloudAccountContent(
                    state = CloudAccountUiState(
                        authState = CloudAuthState.SignedOut,
                        preferences = UserPreferences(),
                    ),
                    onSignIn = { _, _ -> },
                    onSignUp = { _, _ -> },
                    onSendPasswordReset = {},
                    onSignOut = {},
                    onDeleteAccount = {},
                    onReauthDelete = { _, _ -> },
                    onDismissReauthDelete = {},
                    onOpenConsentDialog = {},
                    onAcceptConsent = {},
                    onDismissConsent = {},
                    onRevokeConsent = {},
                    onSetCloudSyncEnabled = {},
                    onSetCloudBackupEnabled = {},
                    onSyncNow = {},
                    onResolveConflict = { _, _ -> },
                    onCreateBackup = { _, _ -> },
                    onRefreshBackups = {},
                    onInspectBackupForRestore = { _, _ -> },
                    onConfirmRestoreBackup = {},
                    onDismissRestorePreview = {},
                    onDeleteBackup = {},
                    onDeleteAllBackups = {},
                )
            }
        }

        composeRule.onNodeWithText("Cloud Account & Sync").assertIsDisplayed()
        composeRule.onNodeWithText("Offline-first guest mode", substring = true).assertIsDisplayed()
        assertNoInternalLabels()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h568dp")
    fun onboardingWelcomeFitsCompactViewportWith48dpTargets() {
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                OnboardingScreen(
                    initialName = "",
                    initialCurrency = "USD",
                    initialThemeId = "classic-lucy",
                    currencies = fiftyCurrencies,
                    categoryCount = 13,
                    onComplete = { _, _, _ -> error("unused") },
                )
            }
        }

        composeRule.onNodeWithText("Welcome to Lucy").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_get_started_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("onboarding_skip_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        assertNoInternalLabels()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h568dp")
    fun tutorialOverlayRespectsCompactTouchTargets() {
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                LucyTutorialOverlay(
                    currentStep = 0,
                    onStepChange = {},
                    onPause = {},
                    onFinishOrSkip = {},
                )
            }
        }

        composeRule.onNodeWithTag("tutorial_overlay_card").assertIsDisplayed()
        composeRule.onNodeWithTag("tutorial_next_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("tutorial_pause_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("tutorial_skip_button").assertHeightIsAtLeast(48.dp)
        assertNoInternalLabels()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h568dp")
    fun currencyPickerSheetRendersWith48dpRowTargets() {
        var selectedCurrencyCode: String? = null
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                CurrencyPickerSheet(
                    currencies = fiftyCurrencies,
                    selectedCode = "USD",
                    onSelect = { selectedCurrencyCode = it.code },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Select Currency").assertIsDisplayed()
        composeRule.onNodeWithTag("currency_option_USD")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertEquals("USD", selectedCurrencyCode)
        assertNoInternalLabels()
    }

    @Test
    fun addEditTransactionSheetRendersRedesignedControlsAndTouchTargets() {
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                AddEditTransactionSheet(
                    existing = null,
                    defaultCurrency = "USD",
                    todayIsoDate = "2026-12-01",
                    currencies = fiftyCurrencies,
                    categories = sampleCategories,
                    onSave = { _, _, _, _, _, _, _, _ -> error("unused") },
                    onDelete = null,
                    onOpenCategoryManager = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Add Transaction").assertIsDisplayed()
        composeRule.onNodeWithText("Expense").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Income").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        assertNoInternalLabels()
    }

    @Test
    fun categoryManagerSheetRendersRedesignedControlsAndTouchTargets() {
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                CategoryManagerSheet(
                    categories = sampleCategories,
                    onCreateCategory = { _, _, _ -> error("unused") },
                    onUpdateCategory = { _, _, _, _ -> error("unused") },
                    onDeleteCategory = { error("unused") },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Categories (2)").assertIsDisplayed()
        composeRule.onNodeWithText("New").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        assertNoInternalLabels()
    }

    @Test
    fun goalCreateAndLedgerSheetsRenderRedesignedHeadersAndSafeCopy() {
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                CreateEditGoalSheet(
                    existing = null,
                    defaultCurrency = "USD",
                    todayIsoDate = "2026-12-01",
                    currencies = fiftyCurrencies,
                    onSave = { _, _, _, _, _, _, _, _ -> error("unused") },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("New Savings Goal").assertIsDisplayed()
        assertNoInternalLabels()
    }

    @Test
    fun goalContributeWithdrawSheetRendersInfoNoticeAndSafeCopy() {
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                ContributeWithdrawGoalSheet(
                    goalName = "Emergency Fund",
                    currency = "USD",
                    isWithdrawal = false,
                    availableOrRemainingMinor = 50_000L,
                    currencies = fiftyCurrencies,
                    onSubmit = { _, _, _ -> error("unused") },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Contribute to Emergency Fund").assertIsDisplayed()
        composeRule.onNodeWithText("Remaining to target: US$500.00").assertIsDisplayed()
        assertNoInternalLabels()
    }
}
