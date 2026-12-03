package com.lucy.app.ui

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.lucy.app.MainUiState
import com.lucy.app.RecentGoalActivityItem
import com.lucy.app.core.analytics.AnalyticsCalculator
import com.lucy.app.core.analytics.AnalyticsPeriod
import com.lucy.app.core.analytics.AnalyticsSnapshot
import com.lucy.app.data.cloud.CloudAuthState
import com.lucy.app.data.cloud.CloudAuthUser
import com.lucy.app.data.local.CategoryEntity
import com.lucy.app.data.local.GoalEntity
import com.lucy.app.data.local.GoalEntryEntity
import com.lucy.app.data.local.ProfileEntity
import com.lucy.app.data.local.TransactionEntity
import com.lucy.app.data.prefs.DashboardLayoutMode
import com.lucy.app.data.prefs.DashboardPreferencesConfig
import com.lucy.app.data.prefs.DashboardSpacing
import com.lucy.app.data.prefs.DashboardWidgetId
import com.lucy.app.data.prefs.DashboardWidgetPlacement
import com.lucy.app.data.prefs.DashboardWidgetSize
import com.lucy.app.data.prefs.DashboardWidgetStyle
import com.lucy.app.data.prefs.UserPreferences
import com.lucy.app.data.repository.CurrencyTransactionSummary
import com.lucy.app.data.repository.GoalWithSummary
import com.lucy.app.testutil.FakeGamificationCoreClient
import com.lucy.app.ui.home.HomeScreen
import com.lucy.app.ui.navigation.LucyAppRoot
import com.lucy.app.ui.navigation.LucyDestinationSlots
import com.lucy.app.ui.theme.LucyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uniffi.lucy_core.CurrencyInfo
import uniffi.lucy_core.FinancialOverview
import uniffi.lucy_core.GoalStatus
import uniffi.lucy_core.GoalSummary
import uniffi.lucy_core.OverallSavingsSummary
import uniffi.lucy_core.SavingsModel
import uniffi.lucy_core.TransactionKind

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp")
class Phase4DashboardUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testCoreClient = FakeGamificationCoreClient()

    private val sampleCategories = listOf(
        CategoryEntity("cat_salary", "Salary", "💼", "#22c55e", isDefault = true, sortOrder = 0),
        CategoryEntity("cat_food", "Food & Dining", "🍔", "#f97316", isDefault = true, sortOrder = 1),
    )

    private val sampleTransactions = listOf(
        TransactionEntity(
            id = "tx_income_1",
            kind = "income",
            amountMinor = 250_000L,
            currency = "USD",
            categoryId = "cat_salary",
            description = "Monthly Salary",
            notes = null,
            localDate = "2026-12-01",
            timezoneId = "UTC",
            createdAtMs = 1_764_600_000_000L,
        ),
        TransactionEntity(
            id = "tx_expense_1",
            kind = "expense",
            amountMinor = 35_000L,
            currency = "USD",
            categoryId = "cat_food",
            description = "Fresh Market",
            notes = null,
            localDate = "2026-12-02",
            timezoneId = "UTC",
            createdAtMs = 1_764_650_000_000L,
        ),
    )

    private val sampleGoalEntity = GoalEntity(
        id = "goal_tokyo",
        name = "Tokyo Trip",
        description = "Flights and stay",
        targetMinor = 100_000L,
        currency = "USD",
        deadlineDate = "2026-12-20",
        icon = "target",
        color = "#f59e0b",
        archivedAtMs = null,
        completedAtMs = null,
        rewardGranted = false,
        createdAtMs = 1_764_500_000_000L,
    )

    private val sampleGoals = listOf(
        GoalWithSummary(
            goal = sampleGoalEntity,
            summary = GoalSummary(
                balanceMinor = 25_000L,
                targetMinor = 100_000L,
                remainingMinor = 75_000L,
                progressPercent = 25u,
                progressBps = 2_500u,
                status = GoalStatus.ACTIVE,
                isOverfunded = false,
                overfundedMinor = 0L,
            ),
            activeEntryCount = 1,
        ),
    )

    private val sampleGoalEntryEntity = GoalEntryEntity(
        id = "ge_1",
        goalId = "goal_tokyo",
        kind = "contribution",
        amountMinor = 25_000L,
        note = "Initial deposit",
        occurredAtMs = 1_764_660_000_000L,
        deletedAtMs = null,
    )

    private val sampleGoalEntries = listOf(
        RecentGoalActivityItem(
            entry = sampleGoalEntryEntity,
            goalName = "Tokyo Trip",
            goalCurrency = "USD",
            goalIcon = "target",
            goalColor = "#f59e0b",
        ),
    )

    private val sampleAnalytics: AnalyticsSnapshot = (
        AnalyticsCalculator.calculate(
            period = AnalyticsPeriod.THIS_MONTH,
            todayIso = "2026-12-02",
            timezoneId = "UTC",
            activeCurrency = "USD",
            allTransactions = sampleTransactions,
            categories = sampleCategories,
            goals = listOf(sampleGoalEntity),
            goalEntries = listOf(sampleGoalEntryEntity),
            lucyCoreClient = testCoreClient,
        ) as com.lucy.app.core.error.AppResult.Success
    ).data

    private fun sampleReadyState(
        authState: CloudAuthState = CloudAuthState.SignedOut,
        ownerUid: String? = null,
        dashboardConfig: DashboardPreferencesConfig = DashboardPreferencesConfig.DEFAULT,
    ): MainUiState.Ready = MainUiState.Ready(
        preferences = UserPreferences(onboardingDone = true, themeId = "classic-lucy"),
        profile = ProfileEntity(1, "Sam", "USD", "UTC", "classic-lucy", 1L),
        activeCurrency = "USD",
        todayIsoDate = "2026-12-02",
        hourOfDay = 11,
        timezoneId = "UTC",
        categories = sampleCategories,
        recentTransactions = sampleTransactions,
        transactionCount = sampleTransactions.size,
        currencyTotals = CurrencyTransactionSummary(
            currency = "USD",
            incomeMinor = 250_000L,
            expenseMinor = 35_000L,
            netMinor = 215_000L,
            count = 2,
        ),
        financialOverview = FinancialOverview(
            currency = "USD",
            model = SavingsModel.VIRTUAL_ENVELOPE,
            totalIncomeMinor = 250_000L,
            totalExpenseMinor = 35_000L,
            spendableBalanceMinor = 215_000L,
            totalSavedActiveMinor = 25_000L,
            totalSavedArchivedMinor = 0L,
            netCashflowMinor = 215_000L,
            savingsRateBps = 8_600,
        ),
        goals = sampleGoals,
        upcomingDeadlineGoals = sampleGoals,
        recentGoalEntries = sampleGoalEntries,
        overallSavings = OverallSavingsSummary(
            currency = "USD",
            totalSavedActiveMinor = 25_000L,
            totalSavedArchivedMinor = 0L,
            totalTargetActiveMinor = 100_000L,
            activeGoalsCount = 1u,
            completedGoalsCount = 0u,
            archivedGoalsCount = 0u,
            overallProgressBps = 2_500u,
        ),
        totalXp = 120L,
        totalCoins = 100L,
        supportedCurrencies = listOf(CurrencyInfo("USD", 2u, "US$", "US Dollar")),
        coreVersion = "0.1.0",
        authState = authState,
        dashboardAnalytics = sampleAnalytics,
        activeDashboardOwnerUid = ownerUid,
        activeDashboardConfig = dashboardConfig,
    )

    private val testDestinationSlots = LucyDestinationSlots(
        transactions = { Text("Stub Transactions", modifier = Modifier.testTag("dest_transactions")) },
        goals = { Text("Stub Goals", modifier = Modifier.testTag("dest_goals")) },
        goalDetail = { id, _ -> Text("Goal Detail $id", modifier = Modifier.testTag("dest_goal_detail")) },
        analytics = { Text("Stub Analytics", modifier = Modifier.testTag("dest_analytics")) },
        rewards = { Text("Stub Rewards", modifier = Modifier.testTag("dest_rewards")) },
        cloudAccount = { Text("Stub Cloud", modifier = Modifier.testTag("dest_cloud")) },
    )

    private fun assertNoInternalLabels() {
        composeRule.onAllNodes(hasText("Full Unlock", substring = true, ignoreCase = true)).assertCountEquals(0)
        composeRule.onAllNodes(hasText("Entitlement", substring = true, ignoreCase = true)).assertCountEquals(0)
        composeRule.onAllNodes(hasText("Owner", substring = true, ignoreCase = true)).assertCountEquals(0)
    }

    @Test
    fun defaultDashboardDisplaysEditEntrypointSavingsHeroAndGenuineFinancialData() {
        val state = sampleReadyState()
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                HomeScreen(
                    state = state,
                    onOpenGoalDetail = {},
                    onOpenGoalsTab = {},
                    onOpenTransactionsTab = {},
                    onOpenAnalyticsTab = {},
                    onOpenAddTransaction = {},
                    onEditTransaction = {},
                )
            }
        }

        // Preserve default viewport compatibility: Edit Dashboard and Total Saved hero are visible immediately
        composeRule.onNodeWithTag("home_edit_dashboard_button").assertIsDisplayed()
        composeRule.onNodeWithText("Total Saved (Active Goals)").assertIsDisplayed()
        assertNoInternalLabels()

        // Verify genuine data across default widgets
        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("dashboard_widget_savings_goals"))
        composeRule.onNodeWithTag("dashboard_widget_savings_goals").assertIsDisplayed()
        composeRule.onAllNodesWithText("Tokyo Trip").onFirst().assertIsDisplayed()

        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("dashboard_widget_account_balance"))
        composeRule.onNodeWithTag("dashboard_widget_account_balance").assertIsDisplayed()
        composeRule.onNodeWithText("Spendable Balance (USD)").assertIsDisplayed()
        composeRule.onAllNodesWithText("US$2,500.00", substring = true).onFirst().assertIsDisplayed()

        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("dashboard_widget_recent_transactions"))
        composeRule.onNodeWithTag("dashboard_widget_recent_transactions").assertIsDisplayed()
        composeRule.onNodeWithText("Fresh Market").assertIsDisplayed()
    }

    @Test
    fun editModeSupportsAddRemoveDragAndButtonReorderResizeStyleSpacingLayoutLivePreviewCancelSaveAndReset() {
        var persistedConfig by mutableStateOf(DashboardPreferencesConfig.DEFAULT)
        var isEditMode by mutableStateOf(false)

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                HomeScreen(
                    state = sampleReadyState(dashboardConfig = persistedConfig),
                    onOpenGoalDetail = {},
                    onOpenGoalsTab = {},
                    onOpenTransactionsTab = {},
                    onOpenAnalyticsTab = {},
                    onOpenAddTransaction = {},
                    onEditTransaction = {},
                    isEditMode = isEditMode,
                    onEditModeChange = { isEditMode = it },
                    onSaveDashboardConfig = { persistedConfig = it },
                    onResetDashboardConfig = { persistedConfig = DashboardPreferencesConfig.DEFAULT },
                )
            }
        }

        // 1. Enter Edit Mode and verify unsupported resize constraints (Lucy Companion omits Expanded)
        composeRule.onNodeWithTag("home_edit_dashboard_button").performClick()
        composeRule.onNodeWithTag("dashboard_edit_mode_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_size_lucy_companion_compact").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_size_lucy_companion_medium").assertIsDisplayed()
        composeRule.onAllNodesWithTag("dashboard_size_lucy_companion_expanded").assertCountEquals(0)
        assertNoInternalLabels()

        // 2. Make draft changes and tap Cancel -> discards cleanly without saving
        composeRule.onNodeWithTag("dashboard_spacing_compact").performScrollTo().performClick()
        composeRule.onNodeWithTag("dashboard_remove_gamification_progress").performScrollTo().performClick()
        composeRule.onNodeWithTag("dashboard_edit_cancel_button").performScrollTo().performClick()
        assertFalse(isEditMode)
        assertEquals(DashboardPreferencesConfig.DEFAULT, persistedConfig)
        composeRule.onNodeWithTag("dashboard_widget_gamification_progress").assertExists()

        // 3. Re-enter Edit Mode: Add Income Overview + Spending Categories, resize/style/spacing/layout, reorder & preview
        composeRule.onNodeWithTag("home_edit_dashboard_button").performClick()
        composeRule.onNodeWithTag("dashboard_open_add_widget").performScrollTo().performClick()
        composeRule.onNodeWithTag("dashboard_add_widget_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_add_widget_income_overview").performScrollTo().performClick()
        composeRule.onNodeWithTag("dashboard_add_widget_spending_categories").performScrollTo().performClick()

        // Resize Income Overview to Expanded + Detailed style
        composeRule.onNodeWithTag("dashboard_size_income_overview_expanded").performScrollTo().performClick()
        composeRule.onNodeWithTag("dashboard_style_income_overview_detailed").performScrollTo().performClick()

        // Set Spending Categories to Category Bars style
        composeRule.onNodeWithTag("dashboard_style_spending_categories_bar_list").performScrollTo().performClick()

        // Adjust spacing & layout
        composeRule.onNodeWithTag("dashboard_spacing_comfortable").performScrollTo().performClick()
        composeRule.onNodeWithTag("dashboard_layout_adaptive_grid").performScrollTo().performClick()

        // Reorder Income Overview upward via drag handle + Up button
        composeRule.onNodeWithTag("dashboard_drag_handle_income_overview").performScrollTo().performTouchInput {
            swipeUp(startY = centerY, endY = centerY - 260f, durationMillis = 250L)
        }
        composeRule.onNodeWithTag("dashboard_move_up_income_overview").performScrollTo().performClick()

        // Toggle Live Preview layout and verify real data inside added widgets
        composeRule.onNodeWithTag("dashboard_preview_mode_toggle").performScrollTo().performClick()
        composeRule.onNodeWithTag("dashboard_live_preview_container").assertIsDisplayed()
        composeRule.onNodeWithText("Live Layout Preview (Comfortable · Two-Column Grid)").assertIsDisplayed()

        // Save layout and verify feedback banner & persisted config
        composeRule.onNodeWithTag("dashboard_edit_save_button").performScrollTo().performClick()
        assertFalse(isEditMode)
        assertEquals(DashboardSpacing.COMFORTABLE, persistedConfig.spacing)
        assertEquals(DashboardLayoutMode.ADAPTIVE_TWO_COLUMN, persistedConfig.layoutMode)
        assertTrue(persistedConfig.contains(DashboardWidgetId.INCOME_OVERVIEW))
        assertEquals(
            DashboardWidgetSize.EXPANDED,
            persistedConfig.widgets.first { it.id == DashboardWidgetId.INCOME_OVERVIEW }.size,
        )
        assertEquals(
            DashboardWidgetStyle.BAR_LIST,
            persistedConfig.widgets.first { it.id == DashboardWidgetId.SPENDING_CATEGORIES }.style,
        )
        assertTrue(
            persistedConfig.widgets.indexOfFirst { it.id == DashboardWidgetId.INCOME_OVERVIEW } <
                persistedConfig.widgets.indexOfFirst { it.id == DashboardWidgetId.SPENDING_CATEGORIES },
        )
        composeRule.onNodeWithTag("dashboard_feedback_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Dashboard layout saved.").assertIsDisplayed()

        // 4. Remove ALL widgets and save -> verify empty state + Restore Default button works
        composeRule.onNodeWithTag("home_edit_dashboard_button").performClick()
        DashboardWidgetId.entries.forEach { widgetId ->
            if (persistedConfig.contains(widgetId)) {
                composeRule.onNodeWithTag("dashboard_remove_${widgetId.storageKey}")
                    .performScrollTo()
                    .performClick()
            }
        }
        composeRule.onNodeWithTag("dashboard_editor_empty_state").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_edit_save_button").performScrollTo().performClick()
        assertTrue(persistedConfig.widgets.isEmpty())
        composeRule.onNodeWithTag("dashboard_empty_state").assertIsDisplayed()

        // Restore Default from empty state
        composeRule.onNodeWithTag("dashboard_empty_reset_button").performClick()
        assertEquals(DashboardPreferencesConfig.DEFAULT, persistedConfig)
        composeRule.onNodeWithTag("dashboard_widget_lucy_companion").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h568dp")
    fun compactPhoneViewportRendersDashboardAndEditModeCleanlyWithoutClipping() {
        var persistedConfig by mutableStateOf(DashboardPreferencesConfig.DEFAULT)
        var isEditMode by mutableStateOf(false)

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                HomeScreen(
                    state = sampleReadyState(dashboardConfig = persistedConfig),
                    onOpenGoalDetail = {},
                    onOpenGoalsTab = {},
                    onOpenTransactionsTab = {},
                    onOpenAnalyticsTab = {},
                    onOpenAddTransaction = {},
                    onEditTransaction = {},
                    isEditMode = isEditMode,
                    onEditModeChange = { isEditMode = it },
                    onSaveDashboardConfig = { persistedConfig = it },
                    onResetDashboardConfig = { persistedConfig = DashboardPreferencesConfig.DEFAULT },
                )
            }
        }

        composeRule.onNodeWithTag("home_edit_dashboard_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("dashboard_edit_mode_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_edit_save_button").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_edit_cancel_button").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_spacing_compact").performScrollTo().performClick()
        composeRule.onNodeWithTag("dashboard_layout_adaptive_grid").performScrollTo().performClick()
        composeRule.onNodeWithTag("dashboard_size_account_balance_compact").performScrollTo().performClick()
        composeRule.onNodeWithTag("dashboard_preview_mode_toggle").performScrollTo().performClick()
        composeRule.onNodeWithTag("dashboard_live_preview_container").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_edit_save_button").performScrollTo().performClick()

        assertFalse(isEditMode)
        assertEquals(DashboardSpacing.COMPACT, persistedConfig.spacing)
        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("dashboard_widget_account_balance"))
        composeRule.onNodeWithTag("dashboard_widget_account_balance").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w840dp-h900dp")
    fun wideScreenTwoColumnLayoutPlacesPairedWidgetsSideBySide() {
        val twoColConfig = DashboardPreferencesConfig(
            widgets = listOf(
                DashboardWidgetPlacement(DashboardWidgetId.INCOME_OVERVIEW, DashboardWidgetSize.MEDIUM),
                DashboardWidgetPlacement(DashboardWidgetId.EXPENSE_OVERVIEW, DashboardWidgetSize.MEDIUM),
            ),
            spacing = DashboardSpacing.STANDARD,
            layoutMode = DashboardLayoutMode.ADAPTIVE_TWO_COLUMN,
        )

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                HomeScreen(
                    state = sampleReadyState(dashboardConfig = twoColConfig),
                    onOpenGoalDetail = {},
                    onOpenGoalsTab = {},
                    onOpenTransactionsTab = {},
                    onOpenAnalyticsTab = {},
                    onOpenAddTransaction = {},
                    onEditTransaction = {},
                )
            }
        }

        val incomeBounds = composeRule.onNodeWithTag("dashboard_widget_income_overview").fetchSemanticsNode().boundsInRoot
        val expenseBounds = composeRule.onNodeWithTag("dashboard_widget_expense_overview").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected Income widget (${incomeBounds.left}) to be placed left of Expense widget (${expenseBounds.left})",
            incomeBounds.left < expenseBounds.left,
        )
    }

    @Test
    fun appRootSettingsShortcutEntersEditModeHidesFabHandlesBackAndIsolatesAccounts() {
        var guestConfig by mutableStateOf(DashboardPreferencesConfig.DEFAULT)
        val elenaConfig = DashboardPreferencesConfig(
            widgets = listOf(
                DashboardWidgetPlacement(DashboardWidgetId.INCOME_OVERVIEW, DashboardWidgetSize.COMPACT),
            ),
            spacing = DashboardSpacing.COMPACT,
            layoutMode = DashboardLayoutMode.SINGLE_COLUMN,
        )
        var ownerUid by mutableStateOf<String?>(null)
        var authState by mutableStateOf<CloudAuthState>(CloudAuthState.SignedOut)
        var backDispatcher: OnBackPressedDispatcher? = null

        composeRule.setContent {
            backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            val activeConfig = if (ownerUid == "uid_elena") elenaConfig else guestConfig
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                LucyAppRoot(
                    uiState = sampleReadyState(
                        authState = authState,
                        ownerUid = ownerUid,
                        dashboardConfig = activeConfig,
                    ),
                    celebrationQueue = emptyList(),
                    showDailyRewardDialog = false,
                    isClaimingDailyReward = false,
                    dailyClaimError = null,
                    tutorialSessionActive = false,
                    onCompleteOnboarding = { _, _, _ -> error("unused") },
                    onUpdateProfile = { _, _ -> error("unused") },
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
                    onSaveDashboardConfig = {
                        if (ownerUid == null) guestConfig = it
                    },
                    onResetDashboardConfig = {
                        if (ownerUid == null) guestConfig = DashboardPreferencesConfig.DEFAULT
                    },
                    destinationSlots = testDestinationSlots,
                )
            }
        }

        // Open Settings -> Dashboard Customization shortcut navigates to Home in Edit Mode & hides + FAB
        composeRule.onNodeWithTag("top_bar_settings_button").performClick()
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasText("Customize Dashboard"))
        composeRule.onNodeWithTag("open_dashboard_customization_button").performClick()
        composeRule.onNodeWithTag("home_dashboard_edit_mode").assertIsDisplayed()
        composeRule.onAllNodesWithTag("main_add_fab").assertCountEquals(0)

        // System Back inside Edit Mode exits back to normal Dashboard cleanly and restores + FAB
        composeRule.runOnUiThread { backDispatcher?.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_dashboard_view").assertIsDisplayed()
        composeRule.onAllNodesWithTag("main_add_fab").assertCountEquals(1)

        // Edit Guest dashboard via normal Home button and save
        composeRule.onNodeWithTag("home_edit_dashboard_button").performClick()
        composeRule.onNodeWithTag("dashboard_remove_lucy_companion").performScrollTo().performClick()
        composeRule.onNodeWithTag("dashboard_edit_save_button").performScrollTo().performClick()
        assertFalse(guestConfig.contains(DashboardWidgetId.LUCY_COMPANION))
        composeRule.onAllNodesWithTag("dashboard_widget_lucy_companion").assertCountEquals(0)

        // Switching to Elena shows Elena's isolated dashboard
        ownerUid = "uid_elena"
        authState = CloudAuthState.SignedIn(CloudAuthUser("uid_elena", "elena@lucy.test"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_widget_income_overview").assertIsDisplayed()
        composeRule.onAllNodesWithTag("dashboard_widget_savings_goals").assertCountEquals(0)

        // Signing out restores Guest's customized layout without Elena's widgets
        ownerUid = null
        authState = CloudAuthState.SignedOut
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_widget_savings_goals").assertIsDisplayed()
        composeRule.onAllNodesWithTag("dashboard_widget_income_overview").assertCountEquals(0)

        // Bottom navigation remains fully functional
        composeRule.onNodeWithTag("bottom_nav_transactions").performClick()
        composeRule.onNodeWithTag("dest_transactions").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_nav_home").performClick()
        composeRule.onNodeWithTag("home_dashboard_view").assertIsDisplayed()
    }

    @Test
    fun editModeAccessibilityCustomActionsPreviewIsolationRestoreHintAndFeedbackDismissWorkCorrectly() {
        var persistedConfig by mutableStateOf(DashboardPreferencesConfig.DEFAULT)
        var isEditMode by mutableStateOf(false)
        var openedGoalsCount = 0

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                HomeScreen(
                    state = sampleReadyState(dashboardConfig = persistedConfig),
                    onOpenGoalDetail = {},
                    onOpenGoalsTab = { openedGoalsCount += 1 },
                    onOpenTransactionsTab = {},
                    onOpenAnalyticsTab = {},
                    onOpenAddTransaction = {},
                    onEditTransaction = {},
                    isEditMode = isEditMode,
                    onEditModeChange = { isEditMode = it },
                    onSaveDashboardConfig = { persistedConfig = it },
                    onResetDashboardConfig = { persistedConfig = DashboardPreferencesConfig.DEFAULT },
                )
            }
        }

        // Verify Edit Dashboard button meets 48dp minimum touch target height
        val editBtnBounds = composeRule.onNodeWithTag("home_edit_dashboard_button").fetchSemanticsNode().boundsInRoot
        with(composeRule.density) {
            assertTrue(
                "Expected Edit Dashboard button height >= 48dp (${editBtnBounds.height}px)",
                editBtnBounds.height >= 48.dp.toPx() - 1f,
            )
        }

        composeRule.onNodeWithTag("home_edit_dashboard_button").performClick()

        // Drag handle meets 48x48dp target & exposes TalkBack CustomActions that reorder draft
        val handleNode = composeRule.onNodeWithTag("dashboard_drag_handle_quick_actions")
            .performScrollTo()
            .fetchSemanticsNode()
        with(composeRule.density) {
            assertTrue(handleNode.boundsInRoot.width >= 48.dp.toPx() - 1f)
            assertTrue(handleNode.boundsInRoot.height >= 48.dp.toPx() - 1f)
        }
        val actions = handleNode.config.getOrNull(SemanticsActions.CustomActions).orEmpty()
        assertTrue(actions.any { it.label == "Move Quick Actions up" })
        assertTrue(actions.any { it.label == "Move Quick Actions down" })
        composeRule.runOnUiThread {
            actions.first { it.label == "Move Quick Actions up" }.action.invoke()
        }
        composeRule.waitForIdle()

        // Tapping a widget action inside Live Preview does not navigate away & shows preview-only hint
        composeRule.onNodeWithTag("dashboard_preview_mode_toggle").performScrollTo().performClick()
        composeRule.onNodeWithTag("dashboard_live_preview_container").assertIsDisplayed()
        composeRule.onAllNodesWithText("Goals").onFirst().performScrollTo().performClick()
        assertEquals(0, openedGoalsCount)
        assertTrue(isEditMode)
        composeRule.onNodeWithTag("dashboard_edit_hint").assertIsDisplayed()
        composeRule.onNodeWithText("Preview only — tap Save to apply your layout before opening widgets.").assertIsDisplayed()

        // Switch back to Controls, remove all widgets, switch to Preview, Restore Default -> sets hint; changing spacing clears hint
        composeRule.onNodeWithTag("dashboard_editor_controls_tab").performScrollTo().performClick()
        DashboardWidgetId.entries.forEach { widgetId ->
            if (persistedConfig.contains(widgetId)) {
                composeRule.onNodeWithTag("dashboard_remove_${widgetId.storageKey}")
                    .performScrollTo()
                    .performClick()
            }
        }
        composeRule.onNodeWithTag("dashboard_preview_mode_toggle").performScrollTo().performClick()
        composeRule.onNodeWithTag("dashboard_empty_reset_button").performScrollTo().performClick()
        composeRule.onNodeWithText(
            "Default arrangement loaded. Tap Save to apply, or Cancel to keep your previous layout.",
        ).assertIsDisplayed()

        composeRule.onNodeWithTag("dashboard_editor_controls_tab").performScrollTo().performClick()
        composeRule.onNodeWithTag("dashboard_spacing_comfortable").performScrollTo().performClick()
        composeRule.onAllNodesWithTag("dashboard_edit_hint").assertCountEquals(0)

        // Save, verify persisted config updated cleanly, dismiss button >= 48dp, and dismisses feedback banner
        composeRule.onNodeWithTag("dashboard_edit_save_button").performScrollTo().performClick()
        assertEquals(DashboardSpacing.COMFORTABLE, persistedConfig.spacing)
        composeRule.onNodeWithTag("dashboard_feedback_banner").assertIsDisplayed()
        val dismissBounds = composeRule.onNodeWithTag("dashboard_dismiss_feedback_button")
            .fetchSemanticsNode()
            .boundsInRoot
        with(composeRule.density) {
            assertTrue(dismissBounds.width >= 48.dp.toPx() - 1f)
            assertTrue(dismissBounds.height >= 48.dp.toPx() - 1f)
        }
        composeRule.onNodeWithTag("dashboard_dismiss_feedback_button").performClick()
        composeRule.onAllNodesWithTag("dashboard_feedback_banner").assertCountEquals(0)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h568dp")
    fun widgetStylesMultiCurrencyGoalsAndCompactViewportQuickActionsRenderGenuineDataWithoutClipping() {
        val multiCurrencyState = sampleReadyState(
            dashboardConfig = DashboardPreferencesConfig(
                widgets = listOf(
                    DashboardWidgetPlacement(
                        DashboardWidgetId.QUICK_ACTIONS,
                        DashboardWidgetSize.COMPACT,
                        DashboardWidgetStyle.STANDARD,
                    ),
                    DashboardWidgetPlacement(
                        DashboardWidgetId.SAVINGS_GOALS,
                        DashboardWidgetSize.MEDIUM,
                        DashboardWidgetStyle.CARDS,
                    ),
                    DashboardWidgetPlacement(
                        DashboardWidgetId.ACCOUNT_BALANCE,
                        DashboardWidgetSize.COMPACT,
                        DashboardWidgetStyle.SPLIT,
                    ),
                    DashboardWidgetPlacement(
                        DashboardWidgetId.INCOME_OVERVIEW,
                        DashboardWidgetSize.COMPACT,
                        DashboardWidgetStyle.DETAILED,
                    ),
                    DashboardWidgetPlacement(
                        DashboardWidgetId.EXPENSE_OVERVIEW,
                        DashboardWidgetSize.COMPACT,
                        DashboardWidgetStyle.DETAILED,
                    ),
                    DashboardWidgetPlacement(
                        DashboardWidgetId.SPENDING_CATEGORIES,
                        DashboardWidgetSize.COMPACT,
                        DashboardWidgetStyle.DONUT_CHART,
                    ),
                    DashboardWidgetPlacement(
                        DashboardWidgetId.FINANCIAL_ACTIVITY,
                        DashboardWidgetSize.MEDIUM,
                        DashboardWidgetStyle.CHART_AND_GOALS,
                    ),
                ),
                spacing = DashboardSpacing.COMPACT,
                layoutMode = DashboardLayoutMode.SINGLE_COLUMN,
            ),
        ).copy(
            overallSavings = OverallSavingsSummary(
                currency = "USD",
                totalSavedActiveMinor = 0L,
                totalSavedArchivedMinor = 0L,
                totalTargetActiveMinor = 0L,
                activeGoalsCount = 0u,
                completedGoalsCount = 1u,
                archivedGoalsCount = 0u,
                overallProgressBps = 0u,
            ),
        )

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                HomeScreen(
                    state = multiCurrencyState,
                    onOpenGoalDetail = {},
                    onOpenGoalsTab = {},
                    onOpenTransactionsTab = {},
                    onOpenAnalyticsTab = {},
                    onOpenAddTransaction = {},
                    onEditTransaction = {},
                )
            }
        }

        // Quick Actions in COMPACT + STANDARD on w320dp wraps cleanly to 2x2 with full labels and 48dp height
        listOf("+ Entry", "Goals", "Themes", "Insights").forEach { label ->
            val node = composeRule.onNode(
                hasText(label) and hasAnyAncestor(hasTestTag("dashboard_widget_quick_actions")),
            ).assertIsDisplayed().fetchSemanticsNode()
            with(composeRule.density) {
                assertTrue("Expected $label height >= 48dp", node.boundsInRoot.height >= 48.dp.toPx() - 1f)
            }
        }

        // Savings Goals with zero target in active currency but active goal present avoids misleading empty prompt + shows 25% tile badge in CARDS style
        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("dashboard_widget_savings_goals"))
        composeRule.onNodeWithText("1 active goal in other currencies · 1 completed").assertIsDisplayed()
        composeRule.onNodeWithText("25%").assertIsDisplayed()

        // Compact style variants for Account Balance (SPLIT), Income Overview (DETAILED), Expense Overview (DETAILED), Spending Categories (DONUT_CHART)
        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("dashboard_widget_account_balance"))
        composeRule.onNode(
            hasText("Income") and hasAnyAncestor(hasTestTag("dashboard_widget_account_balance")),
        ).assertIsDisplayed()
        composeRule.onNode(
            hasText("Expenses") and hasAnyAncestor(hasTestTag("dashboard_widget_account_balance")),
        ).assertIsDisplayed()

        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("dashboard_widget_income_overview"))
        composeRule.onNodeWithText("Savings rate:", substring = true).assertIsDisplayed()

        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("dashboard_widget_expense_overview"))
        composeRule.onNodeWithText("Avg daily:", substring = true).assertIsDisplayed()

        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("dashboard_widget_spending_categories"))
        composeRule.onNodeWithText("100.0%").assertIsDisplayed()

        // Financial Activity in MEDIUM + CHART_AND_GOALS shows BOTH 7-Day Cashflow AND Recent Goal Activity
        composeRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("dashboard_widget_financial_activity"))
        composeRule.onNodeWithText("7-Day Cashflow").assertIsDisplayed()
        composeRule.onNodeWithText("Recent Goal Activity").assertIsDisplayed()
    }
}
