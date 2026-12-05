package com.lucy.app.ui

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.lucy.app.MainUiState
import com.lucy.app.core.analytics.AnalyticsCalculator
import com.lucy.app.core.analytics.AnalyticsPeriod
import com.lucy.app.core.analytics.FinancialCompanionEngine
import com.lucy.app.core.analytics.GoalOrganizationFilter
import com.lucy.app.core.analytics.GoalOrganizer
import com.lucy.app.core.analytics.GoalSortOption
import com.lucy.app.core.error.AppResult
import com.lucy.app.data.local.CategoryEntity
import com.lucy.app.data.local.GoalEntity
import com.lucy.app.data.local.ProfileEntity
import com.lucy.app.data.local.TransactionEntity
import com.lucy.app.data.prefs.DashboardWidgetId
import com.lucy.app.data.prefs.DashboardWidgetPlacement
import com.lucy.app.data.prefs.DashboardWidgetSize
import com.lucy.app.data.prefs.DashboardWidgetStyle
import com.lucy.app.data.prefs.UserPreferences
import com.lucy.app.data.repository.CurrencyTransactionSummary
import com.lucy.app.data.repository.GoalWithSummary
import com.lucy.app.testutil.FakeGamificationCoreClient
import com.lucy.app.ui.analytics.AnalyticsContent
import com.lucy.app.ui.analytics.AnalyticsUiState
import com.lucy.app.ui.goals.GoalsContent
import com.lucy.app.ui.goals.GoalsUiState
import com.lucy.app.ui.home.DashboardWidgetCallbacks
import com.lucy.app.ui.home.DashboardWidgetContent
import com.lucy.app.ui.theme.LucyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uniffi.lucy_core.GoalStatus
import uniffi.lucy_core.GoalSummary

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w320dp-h568dp")
class Phase12GoalsAndIntelligenceUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val coreClient = FakeGamificationCoreClient()
    private val currencies = (coreClient.supportedCurrencies() as AppResult.Success).data

    private fun sampleGoal(
        id: String,
        name: String,
        targetMinor: Long,
        balanceMinor: Long,
        deadline: String?,
        status: GoalStatus = GoalStatus.ACTIVE,
    ): GoalWithSummary {
        val goal = GoalEntity(
            id = id,
            name = name,
            description = "Saved goal",
            targetMinor = targetMinor,
            currency = "USD",
            deadlineDate = deadline,
            icon = "target",
            color = "#3b82f6",
            archivedAtMs = if (status == GoalStatus.ARCHIVED) 9_000L else null,
            completedAtMs = if (status == GoalStatus.COMPLETED) 9_000L else null,
            rewardGranted = status == GoalStatus.COMPLETED,
            createdAtMs = 1_000L,
        )
        val remaining = (targetMinor - balanceMinor).coerceAtLeast(0L)
        val bps = ((balanceMinor.coerceAtMost(targetMinor) * 10_000L) / targetMinor).toUInt()
        val summary = GoalSummary(
            balanceMinor = balanceMinor,
            targetMinor = targetMinor,
            remainingMinor = remaining,
            progressPercent = (bps.toInt() / 100).toUByte(),
            progressBps = bps,
            status = status,
            isOverfunded = balanceMinor > targetMinor,
            overfundedMinor = (balanceMinor - targetMinor).coerceAtLeast(0L),
        )
        return GoalWithSummary(goal = goal, summary = summary, activeEntryCount = 1)
    }

    private fun assertNoForbiddenUiStrings() {
        val forbidden = listOf("Full Unlock", "Entitlement", "Owner", "Money Adventure")
        forbidden.forEach { term ->
            val matches = composeRule.onAllNodesWithText(term, substring = true, ignoreCase = true)
                .fetchSemanticsNodes()
            assertTrue("Unexpected internal UI text '$term'", matches.isEmpty())
        }
    }

    @Test
    fun goalsScreenShowsDeadlinesOrganizationControlsAndConfirmationBeforeDelete() {
        val g1 = sampleGoal("g_soon", "Emergency Fund", 10_000L, 4_000L, "2026-12-10")
        val g2 = sampleGoal("g_late", "Vacation", 20_000L, 5_000L, "2026-11-28")
        val goals = listOf(g2, g1)
        val paceMap = goals.associate { it.goal.id to GoalOrganizer.evaluateDeadlineAndPace(it, "2026-12-01") }
        var deletedId: String? = null
        var selectedFilter: GoalOrganizationFilter? = null
        var selectedSort: GoalSortOption? = null

        val uiState = GoalsUiState.Ready(
            activeCurrency = "USD",
            todayIsoDate = "2026-12-01",
            overallSavings = null,
            activeGoals = goals,
            completedGoals = emptyList(),
            archivedGoals = emptyList(),
            currencies = currencies,
            upcomingDeadlineGoals = goals,
            overdueCount = 1,
            dueSoonCount = 0,
            paceByGoalId = paceMap,
        )

        composeRule.setContent {
            LucyTheme {
                GoalsContent(
                    uiState = uiState,
                    onOpenGoalDetail = {},
                    onCreateGoal = { _, _, _, _, _, _, _, _ -> AppResult.Success(g1.goal) },
                    onContribute = { _, _, _, _ -> throw AssertionError() },
                    onWithdraw = { _, _, _, _ -> throw AssertionError() },
                    onRestoreGoal = { AppResult.Success(Unit) },
                    onDeleteGoal = { id ->
                        deletedId = id
                        AppResult.Success(Unit)
                    },
                    onFilterChange = { selectedFilter = it },
                    onSortChange = { selectedSort = it },
                )
            }
        }

        composeRule.onNodeWithTag("goals_deadlines_card").assertIsDisplayed()
        composeRule.onNodeWithTag("goals_lazy_column")
            .performScrollToNode(hasTestTag("goal_filter_${GoalOrganizationFilter.UPCOMING_DEADLINES.name}"))
        composeRule.onNodeWithTag("goal_filter_${GoalOrganizationFilter.UPCOMING_DEADLINES.name}")
            .assertHeightIsAtLeast(48.dp)
            .assertIsDisplayed()
            .performClick()
        assertEquals(GoalOrganizationFilter.UPCOMING_DEADLINES, selectedFilter)

        composeRule.onNodeWithTag("goals_lazy_column")
            .performScrollToNode(hasTestTag("goal_sort_${GoalSortOption.DEADLINE_SOONEST.name}"))
        composeRule.onNodeWithTag("goal_sort_${GoalSortOption.DEADLINE_SOONEST.name}")
            .assertHeightIsAtLeast(48.dp)
            .assertIsDisplayed()
            .performClick()
        assertEquals(GoalSortOption.DEADLINE_SOONEST, selectedSort)

        // Scroll to goal card before tapping Delete -> Cancel leaves goal untouched; Confirm triggers delete callback
        composeRule.onNodeWithTag("goals_lazy_column")
            .performScrollToNode(hasTestTag("delete_goal_button_g_late"))
        composeRule.onNodeWithTag("delete_goal_button_g_late")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.onNodeWithText("Delete \"Vacation\"?").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        assertNull(deletedId)

        composeRule.onNodeWithTag("delete_goal_button_g_late").performClick()
        composeRule.onNodeWithTag("confirm_delete_goal_button").performClick()
        assertEquals("g_late", deletedId)
        assertNoForbiddenUiStrings()
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun analyticsContentDisplaysTrendsPatternsAndFactEstimateSuggestionDistinctions() {
        val categories = listOf(
            CategoryEntity("cat_food", "Food", "🍔", "#f97316", true, 1),
            CategoryEntity("cat_salary", "Salary", "💼", "#10b981", true, 2),
        )
        val txns = listOf(
            TransactionEntity("c1", "income", 100_000L, "USD", "cat_salary", "Pay", null, "2026-12-01", "UTC", 1L),
            TransactionEntity("c2", "expense", 12_000L, "USD", "cat_food", "Supermarket", null, "2026-12-07", "UTC", 2L),
            TransactionEntity("p1", "expense", 5_000L, "USD", "cat_food", "Nov Shop", null, "2026-11-05", "UTC", 3L),
        )
        val snapshot = (
            AnalyticsCalculator.calculate(
                period = AnalyticsPeriod.THIS_MONTH,
                todayIso = "2026-12-08",
                timezoneId = "UTC",
                activeCurrency = "USD",
                allTransactions = txns,
                categories = categories,
                goals = emptyList(),
                goalEntries = emptyList(),
                lucyCoreClient = coreClient,
            ) as AppResult.Success
        ).data

        val goal = sampleGoal("g1", "Emergency", 20_000L, 5_000L, "2026-12-22")
        val brief = FinancialCompanionEngine.buildBrief(
            hourOfDay = 11,
            displayName = "Sam",
            todayIsoDate = "2026-12-08",
            snapshot = snapshot,
            goals = listOf(goal),
            upcomingDeadlineGoals = listOf(goal),
            currencies = currencies,
            otherCurrencies = listOf("EUR"),
        )

        var openedGoalId: String? = null
        composeRule.setContent {
            LucyTheme {
                AnalyticsContent(
                    state = AnalyticsUiState.Ready(
                        snapshot = snapshot,
                        themeId = "classic-lucy",
                        currencies = currencies,
                        otherCurrencies = listOf("EUR"),
                        companionBrief = brief,
                    ),
                    onSelectPeriod = {},
                    onOpenAddTransaction = {},
                    onOpenCurrencyViewer = {},
                    onOpenGoalDetail = { openedGoalId = it },
                )
            }
        }

        composeRule.onNodeWithTag("analytics_lazy_column")
            .performScrollToNode(hasTestTag("financial_companion_brief_details"))
        composeRule.onNodeWithTag("financial_companion_brief_details").assertIsDisplayed()
        composeRule.onNodeWithTag("analytics_lazy_column")
            .performScrollToNode(hasTestTag("companion_data_gaps_note"))
        composeRule.onNodeWithTag("companion_data_gaps_note").assertIsDisplayed()
        composeRule.onNodeWithText("Open goal").assertHeightIsAtLeast(48.dp).performClick()
        assertEquals("g1", openedGoalId)

        composeRule.onNodeWithTag("analytics_lazy_column")
            .performScrollToNode(hasTestTag("analytics_trends_patterns_card"))
        composeRule.onNodeWithTag("analytics_trends_patterns_card").assertIsDisplayed()
        composeRule.onNodeWithText("Trends & Spending Patterns").assertIsDisplayed()
        assertNoForbiddenUiStrings()
    }

    @Test
    fun dashboardCompanionAndGoalsWidgetsRenderPhase12IntelligenceCompactly() {
        val goal = sampleGoal("g_home", "Laptop", 50_000L, 15_000L, "2026-12-20")
        val brief = FinancialCompanionEngine.buildBrief(
            hourOfDay = 14,
            displayName = "Sam",
            todayIsoDate = "2026-12-08",
            snapshot = null,
            goals = listOf(goal),
            upcomingDeadlineGoals = listOf(goal),
            currencies = currencies,
        )
        val readyState = MainUiState.Ready(
            preferences = UserPreferences(),
            profile = ProfileEntity(1, "Sam", "USD", "UTC", "classic-lucy", 1L),
            activeCurrency = "USD",
            todayIsoDate = "2026-12-08",
            hourOfDay = 14,
            timezoneId = "UTC",
            categories = emptyList(),
            recentTransactions = emptyList(),
            transactionCount = 0,
            currencyTotals = CurrencyTransactionSummary("USD", 0L, 0L, 0L, 0),
            financialOverview = null,
            goals = listOf(goal),
            upcomingDeadlineGoals = listOf(goal),
            recentGoalEntries = emptyList(),
            overallSavings = null,
            totalXp = 0L,
            totalCoins = 0L,
            supportedCurrencies = currencies,
            coreVersion = "test",
            companionBrief = brief,
        )
        val callbacks = DashboardWidgetCallbacks(
            onOpenGoalDetail = {},
            onOpenGoalsTab = {},
            onOpenTransactionsTab = {},
            onOpenAnalyticsTab = {},
            onOpenRewardsTab = {},
            onOpenDailyClaim = {},
            onOpenAddTransaction = {},
            onEditTransaction = {},
            onOpenThemes = {},
        )

        composeRule.setContent {
            LucyTheme {
                androidx.compose.foundation.layout.Column {
                    DashboardWidgetContent(
                        placement = DashboardWidgetPlacement(
                            id = DashboardWidgetId.LUCY_COMPANION,
                            size = DashboardWidgetSize.MEDIUM,
                            style = DashboardWidgetStyle.STANDARD,
                        ),
                        state = readyState,
                        callbacks = callbacks,
                    )
                    DashboardWidgetContent(
                        placement = DashboardWidgetPlacement(
                            id = DashboardWidgetId.SAVINGS_GOALS,
                            size = DashboardWidgetSize.EXPANDED,
                            style = DashboardWidgetStyle.STANDARD,
                        ),
                        state = readyState,
                        callbacks = callbacks,
                    )
                }
            }
        }

        composeRule.onNodeWithTag("dashboard_widget_${DashboardWidgetId.LUCY_COMPANION.storageKey}")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("financial_companion_brief_details").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_widget_${DashboardWidgetId.SAVINGS_GOALS.storageKey}")
            .assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Laptop", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertNoForbiddenUiStrings()
    }
}
