package com.lucy.app.core.analytics

import com.lucy.app.core.error.AppResult
import com.lucy.app.data.local.CategoryEntity
import com.lucy.app.data.local.GoalEntity
import com.lucy.app.data.local.TransactionEntity
import com.lucy.app.data.repository.GoalWithSummary
import com.lucy.app.testutil.FakeGamificationCoreClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.lucy_core.GoalStatus
import uniffi.lucy_core.GoalSummary

class AnalyticsComparisonAndCompanionTest {

    private val client = FakeGamificationCoreClient()
    private val usdOnly = (client.supportedCurrencies() as AppResult.Success).data

    private val categories = listOf(
        CategoryEntity("cat_food", "Food", "🍔", "#f97316", true, 1),
        CategoryEntity("cat_transport", "Transport", "🚌", "#06b6d4", true, 2),
        CategoryEntity("cat_salary", "Salary", "💼", "#10b981", true, 3),
    )

    private fun txn(
        id: String,
        kind: String,
        amountMinor: Long,
        date: String,
        categoryId: String,
        desc: String = id,
        currency: String = "USD",
    ) = TransactionEntity(
        id = id,
        kind = kind,
        amountMinor = amountMinor,
        currency = currency,
        categoryId = categoryId,
        description = desc,
        notes = null,
        localDate = date,
        timezoneId = "UTC",
        createdAtMs = 1_000L,
    )

    @Test
    fun analyticsCalculatorComputesPeriodComparisonsAndSpendingPatternsWithoutMixingCurrencies() {
        // Today = 2026-12-08 (Tuesday); 2026-12-06 is Sunday (weekend), 2026-12-07 is Monday (weekday)
        // THIS_MONTH = 2026-12-01..2026-12-08 (8 days); prior window = 2026-11-01..2026-11-08 (8 days)
        val txns = listOf(
            // Current month (Dec 1..8)
            txn("c_inc", "income", 100_000L, "2026-12-01", "cat_salary", "Pay"),
            txn("c_food_mon", "expense", 6_000L, "2026-12-07", "cat_food", "Market"),
            txn("c_food_sun", "expense", 4_000L, "2026-12-06", "cat_food", "Brunch"),
            txn("c_tr_tue", "expense", 2_000L, "2026-12-08", "cat_transport", "Metro"),
            // Prior comparison window (Nov 1..8)
            txn("p_inc", "income", 80_000L, "2026-11-02", "cat_salary", "Nov Pay"),
            txn("p_food", "expense", 5_000L, "2026-11-03", "cat_food", "Nov Food"),
            // Outside prior MTD comparison window (Nov 20) -> must NOT leak into MTD comparison
            txn("p_late", "expense", 99_000L, "2026-11-20", "cat_food", "Late Nov"),
            // Foreign currency -> must NEVER be mixed into USD totals
            txn("eur_exp", "expense", 50_000L, "2026-12-07", "cat_food", "Paris", currency = "EUR"),
        )

        val snap = (
            AnalyticsCalculator.calculate(
                period = AnalyticsPeriod.THIS_MONTH,
                todayIso = "2026-12-08",
                timezoneId = "UTC",
                activeCurrency = "USD",
                allTransactions = txns,
                categories = categories,
                goals = emptyList(),
                goalEntries = emptyList(),
                lucyCoreClient = client,
            ) as AppResult.Success
        ).data

        assertEquals(100_000L, snap.totalIncomeMinor)
        assertEquals(12_000L, snap.totalExpenseMinor)

        val comp = snap.previousPeriodComparison
        assertNotNull(comp)
        comp!!
        assertTrue(comp.hasPriorData)
        assertEquals("2026-11-01", comp.previousRange.startIso)
        assertEquals("2026-11-08", comp.previousRange.endIso)
        assertEquals(80_000L, comp.previousIncomeMinor)
        assertEquals(5_000L, comp.previousExpenseMinor)
        assertEquals(20_000L, comp.incomeDeltaMinor)
        assertEquals(7_000L, comp.expenseDeltaMinor)
        // +25.0% income, +140.0% expense -> bps 2500 and 14000
        assertEquals(2_500, comp.incomeChangePctBps)
        assertEquals(14_000, comp.expenseChangePctBps)

        val patterns = snap.spendingPatterns
        assertNotNull(patterns)
        patterns!!
        assertEquals(3, patterns.activeExpenseDays)
        assertEquals(4_000L, patterns.avgSpendPerActiveDayMinor) // 12,000 / 3
        assertEquals(8_000L, patterns.weekdayExpenseMinor) // Mon 6,000 + Tue 2,000
        assertEquals(4_000L, patterns.weekendExpenseMinor) // Sun 4,000
        assertEquals("cat_food", patterns.topRisingCategory?.categoryId)
        assertEquals(5_000L, patterns.topRisingCategory?.deltaMinor) // 10,000 vs 5,000
        assertEquals(6_000L, patterns.largestExpenseAmountMinor)
        assertEquals("Market", patterns.largestExpenseDescription)

        // ALL_TIME omits previousPeriodComparison cleanly
        val allTimeSnap = (
            AnalyticsCalculator.calculate(
                period = AnalyticsPeriod.ALL_TIME,
                todayIso = "2026-12-08",
                timezoneId = "UTC",
                activeCurrency = "USD",
                allTransactions = txns,
                categories = categories,
                goals = emptyList(),
                goalEntries = emptyList(),
                lucyCoreClient = client,
            ) as AppResult.Success
        ).data
        assertNull(allTimeSnap.previousPeriodComparison)
    }

    @Test
    fun companionEngineDistinguishesFactEstimateSuggestionAndHandlesGapsHonestly() {
        // 1. Empty ledger -> honest empty fact + suggestion, zero fabricated numbers
        val emptyBrief = FinancialCompanionEngine.buildBrief(
            hourOfDay = 9,
            displayName = "Sam",
            todayIsoDate = "2026-12-08",
            snapshot = null,
            goals = emptyList(),
            upcomingDeadlineGoals = emptyList(),
            currencies = usdOnly,
            otherCurrencies = listOf("EUR"),
        )
        assertTrue(emptyBrief.items.any { it.statementKind == CompanionStatementKind.FACT })
        assertTrue(emptyBrief.items.any { it.statementKind == CompanionStatementKind.SUGGESTION })
        assertTrue(emptyBrief.items.none { it.statementKind == CompanionStatementKind.ESTIMATE })
        assertTrue(emptyBrief.dataGapsNote?.contains("EUR") == true)
        assertEquals(CompanionNavigationTarget.OpenAddTransaction, emptyBrief.items.last().actionTarget)

        // 2. Expense-only month (no income, no prior window) + active goal with target date -> Fact + Estimate + Suggestion + honest gap note
        val txns = listOf(
            txn("e1", "expense", 3_000L, "2026-12-08", "cat_food", "Dinner"),
        )
        val snap = (
            AnalyticsCalculator.calculate(
                period = AnalyticsPeriod.THIS_MONTH,
                todayIso = "2026-12-08",
                timezoneId = "UTC",
                activeCurrency = "USD",
                allTransactions = txns,
                categories = categories,
                goals = emptyList(),
                goalEntries = emptyList(),
                lucyCoreClient = client,
            ) as AppResult.Success
        ).data
        assertFalse(snap.previousPeriodComparison!!.hasPriorData)

        val goal = GoalEntity(
            id = "g1",
            name = "Reserve",
            description = null,
            targetMinor = 10_000L,
            currency = "USD",
            deadlineDate = "2026-12-22",
            icon = "target",
            color = "#3b82f6",
            archivedAtMs = null,
            completedAtMs = null,
            rewardGranted = false,
            createdAtMs = 1L,
        )
        val goalWithSummary = GoalWithSummary(
            goal = goal,
            summary = GoalSummary(
                balanceMinor = 3_000L,
                targetMinor = 10_000L,
                remainingMinor = 7_000L,
                progressPercent = 30u,
                progressBps = 3_000u,
                status = GoalStatus.ACTIVE,
                isOverfunded = false,
                overfundedMinor = 0L,
            ),
            activeEntryCount = 1,
        )

        val brief = FinancialCompanionEngine.buildBrief(
            hourOfDay = 15,
            displayName = "Sam",
            todayIsoDate = "2026-12-08",
            snapshot = snap,
            goals = listOf(goalWithSummary),
            upcomingDeadlineGoals = listOf(goalWithSummary),
            currencies = usdOnly,
            otherCurrencies = emptyList(),
        )

        val kinds = brief.items.map { it.statementKind }.toSet()
        assertTrue(CompanionStatementKind.FACT in kinds)
        assertTrue(CompanionStatementKind.ESTIMATE in kinds)
        assertTrue(CompanionStatementKind.SUGGESTION in kinds)
        assertTrue(brief.dataGapsNote?.contains("prior comparison window") == true)
        assertTrue(brief.dataGapsNote?.contains("No USD income is logged") == true)
        // Goal pace estimate: 7,000 remaining over 14 days -> ~3,500 ($35.00/week)
        val goalPaceItem = brief.items.first { it.id == "goal_pace_estimate_g1" }
        assertTrue(goalPaceItem.message.contains("$35.00/week"))
        assertEquals(
            CompanionNavigationTarget.OpenGoalDetail("g1", "Reserve"),
            goalPaceItem.actionTarget,
        )
    }
}
