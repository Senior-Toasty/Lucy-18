package com.lucy.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.lucy.app.MainUiState
import com.lucy.app.core.analytics.LucyExpression
import com.lucy.app.core.error.AppResult
import com.lucy.app.data.cloud.CloudAuthState
import com.lucy.app.data.cloud.EntitlementState
import com.lucy.app.data.currency.ExchangeRatesSnapshot
import com.lucy.app.data.currency.HistoricalRatePoint
import com.lucy.app.data.currency.HistoricalSeriesResult
import com.lucy.app.data.currency.HistoryRange
import com.lucy.app.data.currency.RateFreshnessState
import com.lucy.app.data.local.CategoryEntity
import com.lucy.app.data.local.GoalEntity
import com.lucy.app.data.local.GoalEntryEntity
import com.lucy.app.data.local.ProfileEntity
import com.lucy.app.data.local.TransactionEntity
import com.lucy.app.data.prefs.AppearanceMode
import com.lucy.app.data.prefs.CurrencyPair
import com.lucy.app.data.prefs.MascotPreferencesConfig
import com.lucy.app.data.prefs.NavigationPreferencesConfig
import com.lucy.app.data.prefs.ThemePreferencesConfig
import com.lucy.app.data.prefs.UserPreferences
import com.lucy.app.data.repository.CurrencyTransactionSummary
import com.lucy.app.data.repository.GoalDetailModel
import com.lucy.app.data.repository.GoalMutationOutcome
import com.lucy.app.testutil.FakeGamificationCoreClient
import com.lucy.app.ui.cloud.CloudAccountContent
import com.lucy.app.ui.cloud.CloudAccountUiState
import com.lucy.app.ui.components.AddEditTransactionSheet
import com.lucy.app.ui.components.CategoryManagerSheet
import com.lucy.app.ui.components.ContributeWithdrawGoalSheet
import com.lucy.app.ui.components.CreateEditGoalSheet
import com.lucy.app.ui.components.EditGoalEntrySheet
import com.lucy.app.ui.components.LucyDimens
import com.lucy.app.ui.components.LucyEmptyStateCard
import com.lucy.app.ui.components.LucyErrorState
import com.lucy.app.ui.components.LucyLoadingState
import com.lucy.app.ui.components.LucySegmentedSwitch
import com.lucy.app.ui.currency.ConversionOutputState
import com.lucy.app.ui.currency.CurrencyExchangeScreenContent
import com.lucy.app.ui.currency.CurrencyExchangeUiState
import com.lucy.app.ui.currency.CurrencyHistorySectionState
import com.lucy.app.ui.currency.CurrencyRateRowUi
import com.lucy.app.ui.currency.CurrencyRatesSectionState
import com.lucy.app.ui.goals.GoalDetailContent
import com.lucy.app.ui.goals.GoalDetailUiState
import com.lucy.app.ui.home.HomeScreen
import com.lucy.app.ui.mascot.MascotCustomizationScreen
import com.lucy.app.ui.mascot.MascotProgressionContext
import com.lucy.app.ui.rewards.BadgeFilter
import com.lucy.app.ui.rewards.RewardsContent
import com.lucy.app.ui.rewards.RewardsTab
import com.lucy.app.ui.rewards.RewardsUiState
import com.lucy.app.ui.settings.NavigationCustomizationScreen
import com.lucy.app.ui.settings.SettingsScreen
import com.lucy.app.ui.theme.LocalLucyTonalColors
import com.lucy.app.ui.theme.LocalReducedMotion
import com.lucy.app.ui.theme.LucyTheme
import com.lucy.app.ui.theme.LucyTonalColors
import com.lucy.app.ui.theme.ThemesScreen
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
import uniffi.lucy_core.GoalStatus
import uniffi.lucy_core.GoalSummary
import uniffi.lucy_core.StreakState
import uniffi.lucy_core.TransactionKind

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp")
class StitchRedesignUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val coreClient = FakeGamificationCoreClient()
    private val fiftyCurrencies: List<CurrencyInfo> =
        (coreClient.supportedCurrencies() as AppResult.Success).data

    private val sampleCategories = listOf(
        CategoryEntity("cat_salary", "Salary", "💼", "#22c55e", isDefault = true, sortOrder = 0),
        CategoryEntity("cat_food", "Food & Dining", "🍔", "#f97316", isDefault = true, sortOrder = 1),
    )

    private fun assertNoForbiddenUiStrings() {
        val forbidden = listOf("Full Unlock", "Entitlement", "Owner", "Money Adventure")
        forbidden.forEach { term ->
            composeRule.onAllNodesWithText(term, substring = true, ignoreCase = true)
                .assertCountEquals(0)
        }
    }

    private fun sampleReadyState(appearanceMode: AppearanceMode = AppearanceMode.LIGHT): MainUiState.Ready =
        MainUiState.Ready(
            preferences = UserPreferences(
                onboardingDone = true,
                themeId = "classic-lucy",
                appearanceMode = appearanceMode,
            ),
            profile = ProfileEntity(1, "Sam", "USD", "UTC", "classic-lucy", 1L),
            activeCurrency = "USD",
            todayIsoDate = "2026-12-01",
            hourOfDay = 10,
            timezoneId = "UTC",
            categories = sampleCategories,
            recentTransactions = listOf(
                TransactionEntity(
                    id = "tx_1",
                    kind = "expense",
                    amountMinor = 2_450L,
                    currency = "USD",
                    categoryId = "cat_food",
                    description = "Neighborhood Cafe",
                    notes = null,
                    localDate = "2026-12-01",
                    timezoneId = "UTC",
                    createdAtMs = 1_764_600_000_000L,
                ),
            ),
            transactionCount = 1,
            currencyTotals = CurrencyTransactionSummary("USD", 0L, 2_450L, -2_450L, 1),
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

    @Test
    fun tonalTokensProvideStitchLightAlabasterAndDarkCharcoalOliveHierarchy() {
        var lightTonal: LucyTonalColors? = null
        var darkTonal: LucyTonalColors? = null
        var reducedFlag: Boolean? = null

        composeRule.setContent {
            LucyTheme(
                themeId = "classic-lucy",
                appearanceMode = AppearanceMode.LIGHT,
                reducedMotion = false,
            ) {
                lightTonal = LocalLucyTonalColors.current
                reducedFlag = LocalReducedMotion.current
            }
            LucyTheme(
                themeId = "classic-lucy",
                appearanceMode = AppearanceMode.DARK,
                reducedMotion = true,
            ) {
                darkTonal = LocalLucyTonalColors.current
            }
        }

        val light = requireNotNull(lightTonal)
        val dark = requireNotNull(darkTonal)
        assertFalse(light.isDark)
        assertTrue(dark.isDark)
        assertFalse(requireNotNull(reducedFlag))

        assertTrue("Light canvas should be bright warm alabaster", light.canvas.luminance() > 0.85f)
        assertTrue("Light elevated card should be lighter than canvas", light.cardElevated.luminance() >= light.canvas.luminance())
        assertTrue("Dark canvas should be deep charcoal-olive", dark.canvas.luminance() < 0.05f)
        assertTrue("Dark elevated card should step up gently from canvas", dark.cardElevated.luminance() > dark.canvas.luminance())

        assertEquals(Color(0xFF004349), light.brandTeal)
        assertEquals(Color(0xFF9A442D), light.brandTerracotta)
        assertEquals(Color(0xFFF2CC8F), light.brandMarigold)
        assertEquals(Color(0xFF8FD1D9), dark.brandTeal)
        assertEquals(Color(0xFFFFB4A1), dark.brandTerracotta)
        assertEquals(Color(0xFFF2CC8F), dark.brandMarigold)

        assertEquals(20.dp, LucyDimens.ScreenHorizontal)
        assertEquals(48.dp, LucyDimens.MinTouchTarget)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h568dp")
    fun transactionAndGoalSheetsUseStitchSegmentedSwitchAnd48dpTargetsOnCompactPhone() {
        var selectedSegment by mutableStateOf("weekly")
        val existingGoal = GoalEntity(
            id = "goal_1",
            name = "Emergency Reserve",
            description = "3 months runway",
            targetMinor = 100_000L,
            currency = "USD",
            deadlineDate = "2026-12-31",
            icon = "target",
            color = "#004349",
            archivedAtMs = null,
            completedAtMs = null,
            rewardGranted = false,
            createdAtMs = 1_764_500_000_000L,
        )
        val existingEntry = GoalEntryEntity(
            id = "ge_1",
            goalId = "goal_1",
            kind = "contribution",
            amountMinor = 5_000L,
            note = "Payday deposit",
            occurredAtMs = 1_764_550_000_000L,
            deletedAtMs = null,
        )

        var sheetStep by mutableStateOf(0)

        composeRule.setContent {
            LucyTheme(
                themeId = "classic-lucy",
                appearanceMode = AppearanceMode.DARK,
                reducedMotion = true,
            ) {
                Column {
                    LucySegmentedSwitch(
                        options = listOf("weekly" to "Weekly Pace", "monthly" to "Monthly Pace"),
                        selected = selectedSegment,
                        onSelect = { selectedSegment = it },
                    )
                    when (sheetStep) {
                        0 -> AddEditTransactionSheet(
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
                        1 -> CreateEditGoalSheet(
                            existing = existingGoal,
                            defaultCurrency = "USD",
                            todayIsoDate = "2026-12-01",
                            currencies = fiftyCurrencies,
                            onSave = { _, _, _, _, _, _, _, _ -> error("unused") },
                            onDismiss = {},
                        )
                        2 -> ContributeWithdrawGoalSheet(
                            goalName = existingGoal.name,
                            currency = "USD",
                            isWithdrawal = false,
                            availableOrRemainingMinor = 50_000L,
                            currencies = fiftyCurrencies,
                            onSubmit = { _, _, _ -> error("unused") },
                            onDismiss = {},
                        )
                        else -> EditGoalEntrySheet(
                            entry = existingEntry,
                            currency = "USD",
                            currencies = fiftyCurrencies,
                            onSave = { _, _, _ -> error("unused") },
                            onDismiss = {},
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithText("Weekly Pace").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Monthly Pace").assertHeightIsAtLeast(48.dp).performClick()
        assertEquals("monthly", selectedSegment)

        composeRule.onNodeWithText("Add Transaction").assertIsDisplayed()
        composeRule.onNodeWithText("USD (US$)").assertIsDisplayed()
        composeRule.onNodeWithText("Save Transaction").performScrollTo().assertHeightIsAtLeast(48.dp)
        assertNoForbiddenUiStrings()

        sheetStep = 1
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Edit Savings Goal").assertIsDisplayed()
        composeRule.onNodeWithText("Save Changes").performScrollTo().assertHeightIsAtLeast(48.dp)
        assertNoForbiddenUiStrings()

        sheetStep = 2
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Contribute to Emergency Reserve").assertIsDisplayed()
        composeRule.onNodeWithText("Add Contribution").assertHeightIsAtLeast(48.dp)
        assertNoForbiddenUiStrings()

        sheetStep = 3
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Edit Contribution").assertIsDisplayed()
        composeRule.onNodeWithText("Save Entry").assertHeightIsAtLeast(48.dp)
        assertNoForbiddenUiStrings()
    }

    @Test
    fun transactionSheetSegmentedSwitchTogglesExpenseAndIncomeCleanly() {
        var capturedKind: TransactionKind? = null
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", appearanceMode = AppearanceMode.LIGHT, reducedMotion = false) {
                AddEditTransactionSheet(
                    existing = null,
                    defaultCurrency = "USD",
                    todayIsoDate = "2026-12-01",
                    currencies = fiftyCurrencies,
                    categories = sampleCategories,
                    onSave = { _, kind, _, _, _, _, _, _ ->
                        capturedKind = kind
                        AppResult.Success(
                            TransactionEntity(
                                id = "t_new",
                                kind = kind.name.lowercase(),
                                amountMinor = 1_000L,
                                currency = "USD",
                                categoryId = null,
                                description = "Bonus",
                                notes = null,
                                localDate = "2026-12-01",
                                timezoneId = "UTC",
                                createdAtMs = 1L,
                            ),
                        )
                    },
                    onDelete = null,
                    onOpenCategoryManager = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Expense").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Income").assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(null, capturedKind)
        assertNoForbiddenUiStrings()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h568dp")
    fun tutorialOverlayAndStateViewsRespectCompactViewportAndDarkMode() {
        var step by mutableStateOf(2)
        var stateSlot by mutableStateOf(0)
        composeRule.setContent {
            LucyTheme(
                themeId = "midnight-indigo",
                appearanceMode = AppearanceMode.DARK,
                reducedMotion = true,
            ) {
                when (stateSlot) {
                    0 -> LucyTutorialOverlay(
                        currentStep = step,
                        onStepChange = { step = it },
                        onPause = {},
                        onFinishOrSkip = {},
                    )
                    1 -> LucyEmptyStateCard(
                        title = "No entries yet",
                        message = "Record your first entry when ready.",
                        expression = LucyExpression.WAVING,
                        actionLabel = "Add Entry",
                        onAction = {},
                    )
                    else -> LucyErrorState(
                        title = "Sync paused",
                        message = "Check your connection and try again.",
                        actionLabel = "Retry",
                        onAction = {},
                    )
                }
            }
        }

        composeRule.onNodeWithTag("tutorial_overlay_card").assertIsDisplayed()
        composeRule.onNodeWithTag("tutorial_back_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("tutorial_next_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("tutorial_pause_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("tutorial_skip_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("tutorial_dock_toggle").assertHeightIsAtLeast(48.dp)
        assertNoForbiddenUiStrings()

        stateSlot = 1
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Add Entry").assertHeightIsAtLeast(48.dp)
        assertNoForbiddenUiStrings()

        stateSlot = 2
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Retry").assertHeightIsAtLeast(48.dp)
        assertNoForbiddenUiStrings()
    }

    @Test
    fun loadingStateRendersSkeletonAndMascotWithoutForbiddenStrings() {
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", appearanceMode = AppearanceMode.LIGHT, reducedMotion = true) {
                LucyLoadingState(message = "Loading your financial snapshot…")
            }
        }

        composeRule.onNodeWithText("Loading your financial snapshot…").assertIsDisplayed()
        assertNoForbiddenUiStrings()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w840dp-h900dp")
    fun secondaryAndMainSurfacesRenderCleanlyUnderStitchWideAndDarkTheme() {
        val infoMap = fiftyCurrencies.associateBy { it.code }
        val fxState = CurrencyExchangeUiState(
            isLoading = false,
            currencies = fiftyCurrencies,
            preferredBaseCurrency = "USD",
            activeLedgerCurrency = "USD",
            sourceCurrency = "USD",
            targetCurrency = "EUR",
            amountInput = "100",
            recentPairs = listOf(CurrencyPair("USD", "EUR")),
            watchlistCurrencies = listOf("EUR", "JPY"),
            ratesState = CurrencyRatesSectionState.Ready(
                ExchangeRatesSnapshot(
                    baseCurrency = "USD",
                    rates = mapOf("USD" to "1", "EUR" to "0.925", "JPY" to "154.5"),
                    providerName = "ExchangeRate-API",
                    providerAttributionUrl = "https://www.exchangerate-api.com",
                    providerUpdatedAtMs = 1_764_695_000_000L,
                    fetchedAtMs = 1_764_700_000_000L,
                    freshness = RateFreshnessState.LIVE,
                    noticeMessage = null,
                ),
            ),
            conversionState = ConversionOutputState.Valid(
                sourceCurrency = "USD",
                targetCurrency = "EUR",
                formattedSource = "US$100.00",
                formattedConverted = "€92.50",
                unitRateDisplay = "0.925",
                inverseRateDisplay = "1.081081",
                effectiveRateDecimal = "0.925",
                isCrossRateDerived = false,
            ),
            historyRange = HistoryRange.MONTH_1M,
            historyState = CurrencyHistorySectionState.Ready(
                HistoricalSeriesResult.Available(
                    baseCurrency = "USD",
                    targetCurrency = "EUR",
                    range = HistoryRange.MONTH_1M,
                    providerName = "Frankfurter (ECB)",
                    points = listOf(
                        HistoricalRatePoint("2026-11-20", "0.915"),
                        HistoricalRatePoint("2026-12-02", "0.925"),
                    ),
                ),
            ),
            watchlistRows = listOf(
                CurrencyRateRowUi(infoMap.getValue("EUR"), "0.925", "US$100.00", "€92.50"),
                CurrencyRateRowUi(infoMap.getValue("JPY"), "154.5", "US$100.00", "JP¥15,450"),
            ),
            timezoneId = "UTC",
        )

        var surfaceStep by mutableStateOf(0)

        composeRule.setContent {
            when (surfaceStep) {
                0 -> LucyTheme(
                    themeConfig = ThemePreferencesConfig(
                        themeId = "midnight-indigo",
                        appearanceMode = AppearanceMode.DARK,
                    ),
                    mascotConfig = MascotPreferencesConfig.DEFAULT,
                    reducedMotion = true,
                ) {
                    HomeScreen(
                        state = sampleReadyState(AppearanceMode.DARK),
                        onOpenGoalDetail = {},
                        onOpenGoalsTab = {},
                        onOpenTransactionsTab = {},
                        onOpenAnalyticsTab = {},
                        onOpenAddTransaction = {},
                        onEditTransaction = {},
                    )
                }
                1 -> LucyTheme(themeId = "classic-lucy", appearanceMode = AppearanceMode.LIGHT, reducedMotion = true) {
                    CurrencyExchangeScreenContent(
                        state = fxState,
                        onAmountInputChange = {},
                        onClearAmount = {},
                        onSelectSourceCurrency = {},
                        onSelectTargetCurrency = {},
                        onSwapCurrencies = {},
                        onSelectRecentPair = {},
                        onSelectPreferredBaseCurrency = {},
                        onSelectWatchlistComparison = {},
                        onAddWatchlistCurrency = {},
                        onRemoveWatchlistCurrency = {},
                        onSelectHistoryRange = {},
                        onRefreshRates = {},
                    )
                }
                2 -> LucyTheme(themeId = "classic-lucy", appearanceMode = AppearanceMode.LIGHT, reducedMotion = true) {
                    MascotCustomizationScreen(
                        persistedConfig = MascotPreferencesConfig.DEFAULT,
                        progression = MascotProgressionContext(userLevel = 1, longestStreakDays = 0, unlockedBadgeCodes = emptySet()),
                        onSaveConfig = { AppResult.Success(it) },
                        onResetConfig = { AppResult.Success(Unit) },
                        onNavigateBack = {},
                    )
                }
                3 -> LucyTheme(themeId = "classic-lucy", appearanceMode = AppearanceMode.LIGHT, reducedMotion = true) {
                    NavigationCustomizationScreen(
                        persistedConfig = NavigationPreferencesConfig.DEFAULT,
                        ownerUid = null,
                        authState = CloudAuthState.SignedOut,
                        fallbackAccountEmail = null,
                        onSaveConfig = {},
                        onResetConfig = {},
                        onOpenDestination = {},
                    )
                }
                4 -> LucyTheme(themeId = "classic-lucy", appearanceMode = AppearanceMode.LIGHT, reducedMotion = true) {
                    ThemesScreen(
                        activeThemeId = "classic-lucy",
                        favoriteThemeIds = emptySet(),
                        recentThemeIds = listOf("classic-lucy"),
                        userLevel = 1,
                        entitlement = EntitlementState(),
                        onSelectTheme = {},
                        onToggleFavorite = {},
                        onNavigateBack = {},
                    )
                }
                5 -> LucyTheme(themeId = "classic-lucy", appearanceMode = AppearanceMode.LIGHT, reducedMotion = true) {
                    CloudAccountContent(
                        state = CloudAccountUiState(authState = CloudAuthState.SignedOut),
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
                else -> LucyTheme(themeId = "classic-lucy", appearanceMode = AppearanceMode.LIGHT, reducedMotion = true) {
                    SettingsScreen(
                        state = sampleReadyState(AppearanceMode.LIGHT),
                        onUpdateProfile = { _, _ -> error("unused") },
                        onOpenCategoryManager = {},
                        onSelectTheme = {},
                        onSetMotionPreference = {},
                    )
                }
            }
        }

        composeRule.onNodeWithTag("home_edit_dashboard_button").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        assertNoForbiddenUiStrings()

        surfaceStep = 1
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("currency_exchange_list")
            .performScrollToNode(hasText("Historical Movement (USD / EUR)"))
        composeRule.onNodeWithText("Historical Movement (USD / EUR)").assertIsDisplayed()
        assertNoForbiddenUiStrings()

        surfaceStep = 2
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mascot_studio_screen").assertIsDisplayed()
        assertNoForbiddenUiStrings()

        surfaceStep = 3
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("navigation_customization_screen").assertIsDisplayed()
        assertNoForbiddenUiStrings()

        surfaceStep = 4
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Theme Studio").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_studio_live_preview_row").assertIsDisplayed()
        assertNoForbiddenUiStrings()

        surfaceStep = 5
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Cloud Account & Sync").assertIsDisplayed()
        assertNoForbiddenUiStrings()

        surfaceStep = 6
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Settings").assertIsDisplayed()
        assertNoForbiddenUiStrings()
    }

    @Test
    fun hostedSubScreensHideDuplicateHeadlineWhenShowHeaderFalse() {
        var slot by mutableStateOf(0)

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", appearanceMode = AppearanceMode.LIGHT, reducedMotion = true) {
                if (slot == 0) {
                    SettingsScreen(
                        state = sampleReadyState(AppearanceMode.LIGHT),
                        onUpdateProfile = { _, _ -> error("unused") },
                        onOpenCategoryManager = {},
                        onSelectTheme = {},
                        onSetMotionPreference = {},
                        showHeader = false,
                    )
                } else {
                    CloudAccountContent(
                        state = CloudAccountUiState(authState = CloudAuthState.SignedOut),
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
                        showHeader = false,
                    )
                }
            }
        }

        composeRule.onAllNodesWithText("Settings").assertCountEquals(0)
        composeRule.onNodeWithText("Profile, appearance, customization & data").assertIsDisplayed()
        assertNoForbiddenUiStrings()

        slot = 1
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Cloud Account & Sync").assertCountEquals(0)
        composeRule.onNodeWithText("Offline-first guest mode — local device ledger stays primary").assertIsDisplayed()
        assertNoForbiddenUiStrings()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h568dp")
    fun rewardsTonalPillTabsRemainCompactVisibleAndSwitchCleanlyOn320dp() {
        val levelInfo = (coreClient.levelInfo(320L) as AppResult.Success).data
        val streakEvaluation = (
            coreClient.evaluateStreak(
                StreakState(
                    current = 2u,
                    longest = 4u,
                    lastClaimDate = "2026-11-30",
                    freezeAvailable = true,
                    freezeRefilledOn = null,
                ),
                "2026-12-01",
            ) as AppResult.Success
        ).data

        var selectedTab by mutableStateOf(RewardsTab.BADGES)
        val baseState = RewardsUiState.Ready(
            totalXp = 320L,
            totalCoins = 140L,
            coinsEarned = 170L,
            coinsSpent = 30L,
            todayTxnXp = 20L,
            todayTxnXpCap = 100L,
            todayGoalXp = 15L,
            todayGoalXpCap = 100L,
            levelInfo = levelInfo,
            streakEvaluation = streakEvaluation,
            badges = emptyList(),
            unlockedCount = 1,
            totalBadgesCount = 250,
            selectedTab = RewardsTab.BADGES,
            selectedFilter = BadgeFilter.ALL,
            recentEvents = emptyList(),
            todayIsoDate = "2026-12-01",
            timezoneId = "UTC",
        )

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", appearanceMode = AppearanceMode.LIGHT, reducedMotion = true) {
                RewardsContent(
                    state = baseState.copy(selectedTab = selectedTab),
                    onSelectTab = { selectedTab = it },
                    onSelectFilter = {},
                    onSearchQueryChange = {},
                    onSelectCategory = {},
                    onSelectRarity = {},
                    onResetFilters = {},
                    onOpenDailyClaim = {},
                )
            }
        }

        composeRule.onNodeWithTag("rewards_list").performScrollToNode(hasTestTag("rewards_tab_badges"))
        composeRule.onNodeWithTag("rewards_tab_badges").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("rewards_tab_missions").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("rewards_tab_collections").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("rewards_tab_stats").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Badges (1/250)").assertIsDisplayed()
        composeRule.onNodeWithText("Collections").assertIsDisplayed().performClick()
        assertEquals(RewardsTab.COLLECTIONS, selectedTab)
        assertNoForbiddenUiStrings()
    }

    @Test
    fun categoryManagerSheetFiltersLargeCategoryListAndRecoversFromEmptyMatch() {
        val manyCategories = listOf(
            CategoryEntity("c1", "Salary", "💼", "#22c55e", isDefault = true, sortOrder = 0),
            CategoryEntity("c2", "Food & Dining", "🍔", "#f97316", isDefault = true, sortOrder = 1),
            CategoryEntity("c3", "Housing", "🏠", "#3b82f6", isDefault = true, sortOrder = 2),
            CategoryEntity("c4", "Transport", "🚌", "#06b6d4", isDefault = true, sortOrder = 3),
            CategoryEntity("c5", "Utilities", "💡", "#eab308", isDefault = true, sortOrder = 4),
            CategoryEntity("c6", "Pet Care", "🐾", "#ec4899", isDefault = false, sortOrder = 5),
        )

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", appearanceMode = AppearanceMode.LIGHT, reducedMotion = true) {
                CategoryManagerSheet(
                    categories = manyCategories,
                    onCreateCategory = { _, _, _ -> error("unused") },
                    onUpdateCategory = { _, _, _, _ -> error("unused") },
                    onDeleteCategory = { AppResult.Success(Unit) },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithTag("category_manager_search").assertIsDisplayed()
        composeRule.onNodeWithTag("category_manager_search").performTextInput("Pet")
        composeRule.onNodeWithText("Pet Care").assertIsDisplayed()
        composeRule.onAllNodesWithText("Salary").assertCountEquals(0)

        composeRule.onNodeWithTag("category_manager_search").performTextInput("zzz")
        composeRule.onNodeWithText("No categories match \"Petzzz\".").assertIsDisplayed()
        composeRule.onNodeWithText("Clear Filter")
            .assertHeightIsAtLeast(48.dp)
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Salary").assertIsDisplayed()
        assertNoForbiddenUiStrings()
    }

    @Test
    fun goalDetailPlacesDeleteButtonInLedgerFooterAndConfirmsSafely() {
        val goal = GoalEntity(
            id = "goal_detail_1",
            name = "Emergency Reserve",
            description = "6 months runway",
            targetMinor = 100_000L,
            currency = "USD",
            deadlineDate = "2027-06-01",
            icon = "target",
            color = "#004349",
            archivedAtMs = null,
            completedAtMs = null,
            rewardGranted = false,
            createdAtMs = 1_764_500_000_000L,
        )
        val summary = GoalSummary(
            balanceMinor = 25_000L,
            targetMinor = 100_000L,
            remainingMinor = 75_000L,
            progressPercent = 25u,
            progressBps = 2_500u,
            status = GoalStatus.ACTIVE,
            isOverfunded = false,
            overfundedMinor = 0L,
        )
        val entry = GoalEntryEntity(
            id = "ge_detail_1",
            goalId = goal.id,
            kind = "contribution",
            amountMinor = 25_000L,
            note = "Initial deposit",
            occurredAtMs = 1_764_550_000_000L,
            deletedAtMs = null,
        )
        val readyState = GoalDetailUiState.Ready(
            detail = GoalDetailModel(goal = goal, summary = summary, entries = listOf(entry)),
            todayIsoDate = "2026-12-01",
            timezoneId = "UTC",
            currencies = fiftyCurrencies,
            paceEstimate = null,
        )

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", appearanceMode = AppearanceMode.LIGHT, reducedMotion = true) {
                GoalDetailContent(
                    state = readyState,
                    onNavigateBack = {},
                    onUpdateGoal = { _, _, _, _, _, _ -> AppResult.Success(goal) },
                    onContribute = { _, _, _ -> AppResult.Success(GoalMutationOutcome(summary, false)) },
                    onWithdraw = { _, _, _ -> AppResult.Success(GoalMutationOutcome(summary, false)) },
                    onEditEntry = { _, _, _ -> AppResult.Success(GoalMutationOutcome(summary, false)) },
                    onDeleteEntry = { AppResult.Success(GoalMutationOutcome(summary, false)) },
                    onArchiveGoal = { AppResult.Success(Unit) },
                    onRestoreGoal = { AppResult.Success(Unit) },
                    onDeleteGoal = { AppResult.Success(Unit) },
                )
            }
        }

        composeRule.onNodeWithTag("goal_detail_list").performScrollToNode(hasText("Add money"))
        composeRule.onNodeWithText("Add money").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Withdraw").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("goal_detail_list")
            .performScrollToNode(hasTestTag("goal_detail_delete_button"))
        composeRule.onNodeWithTag("goal_detail_delete_button")
            .assertExists()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.onNodeWithText("Delete \"Emergency Reserve\"?").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_delete_goal_button").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        assertNoForbiddenUiStrings()
    }
}
