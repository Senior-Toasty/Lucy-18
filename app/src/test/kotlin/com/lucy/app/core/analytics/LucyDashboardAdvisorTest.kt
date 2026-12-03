package com.lucy.app.core.analytics

import com.lucy.app.data.local.GoalEntity
import com.lucy.app.data.repository.CurrencyTransactionSummary
import com.lucy.app.data.repository.GoalWithSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.lucy_core.GoalStatus
import uniffi.lucy_core.GoalSummary
import uniffi.lucy_core.OverallSavingsSummary

class LucyDashboardAdvisorTest {
    @Test
    fun timeGreetingSelectsCorrectWindowAndFallbackName() {
        assertEquals("Good morning, Sam", LucyDashboardAdvisor.timeGreeting(7, "Sam"))
        assertEquals("Good morning, Friend", LucyDashboardAdvisor.timeGreeting(11, "   "))
        assertEquals("Good afternoon, Sam", LucyDashboardAdvisor.timeGreeting(12, "Sam"))
        assertEquals("Good afternoon, Sam", LucyDashboardAdvisor.timeGreeting(16, "Sam"))
        assertEquals("Good evening, Sam", LucyDashboardAdvisor.timeGreeting(17, "Sam"))
        assertEquals("Good evening, Sam", LucyDashboardAdvisor.timeGreeting(23, "Sam"))
    }

    @Test
    fun advisePrioritizesEmptyCompletedOverspendingAndSavingsStates() {
        val emptyInsight = LucyDashboardAdvisor.advise(
            hourOfDay = 9,
            displayName = "Sam",
            totals = CurrencyTransactionSummary("USD", 0L, 0L, 0L, 0),
            goals = emptyList(),
            overallSavings = null,
        )
        assertEquals(LucyExpression.WAVING, emptyInsight.expression)

        val completedGoal = GoalWithSummary(
            goal = GoalEntity("g1", "Bike", null, 10_000L, "USD", null, "target", "#f59e0b", null, 100L, false, 1L),
            summary = GoalSummary(10_000L, 10_000L, 0L, 100u, 10_000u, GoalStatus.COMPLETED, false, 0L),
            activeEntryCount = 1,
        )
        val celebrating = LucyDashboardAdvisor.advise(
            hourOfDay = 13,
            displayName = "Sam",
            totals = CurrencyTransactionSummary("USD", 0L, 50_000L, -50_000L, 1),
            goals = listOf(completedGoal),
            overallSavings = null,
        )
        assertEquals(LucyExpression.CELEBRATING, celebrating.expression)

        val activeGoal = GoalWithSummary(
            goal = GoalEntity("g2", "Emergency", null, 50_000L, "USD", null, "emergency", "#10b981", null, null, false, 2L),
            summary = GoalSummary(20_000L, 50_000L, 30_000L, 40u, 4_000u, GoalStatus.ACTIVE, false, 0L),
            activeEntryCount = 1,
        )
        val overspending = LucyDashboardAdvisor.advise(
            hourOfDay = 20,
            displayName = "Sam",
            totals = CurrencyTransactionSummary("USD", 10_000L, 25_000L, -15_000L, 2),
            goals = listOf(activeGoal),
            overallSavings = OverallSavingsSummary("USD", 20_000L, 0L, 50_000L, 1u, 0u, 0u, 4_000u),
        )
        assertEquals(LucyExpression.CONCERNED, overspending.expression)

        val proud = LucyDashboardAdvisor.advise(
            hourOfDay = 20,
            displayName = "Sam",
            totals = CurrencyTransactionSummary("USD", 30_000L, 10_000L, 20_000L, 2),
            goals = listOf(activeGoal),
            overallSavings = OverallSavingsSummary("USD", 20_000L, 0L, 50_000L, 1u, 0u, 0u, 4_000u),
        )
        assertEquals(LucyExpression.PROUD, proud.expression)

        val happy = LucyDashboardAdvisor.advise(
            hourOfDay = 10,
            displayName = "Sam",
            totals = CurrencyTransactionSummary("USD", 30_000L, 10_000L, 20_000L, 2),
            goals = emptyList(),
            overallSavings = OverallSavingsSummary("USD", 0L, 0L, 0L, 0u, 0u, 0u, 0u),
        )
        assertEquals(LucyExpression.HAPPY, happy.expression)

        val streakProud = LucyDashboardAdvisor.advise(
            hourOfDay = 10,
            displayName = "Sam",
            totals = CurrencyTransactionSummary("USD", 30_000L, 10_000L, 20_000L, 2),
            goals = emptyList(),
            overallSavings = OverallSavingsSummary("USD", 0L, 0L, 0L, 0u, 0u, 0u, 0u),
            effectiveStreak = 14,
        )
        assertEquals(LucyExpression.PROUD, streakProud.expression)
        assertTrue(streakProud.message.contains("14-day"))

        val overspendingStillConcerned = LucyDashboardAdvisor.advise(
            hourOfDay = 20,
            displayName = "Sam",
            totals = CurrencyTransactionSummary("USD", 10_000L, 25_000L, -15_000L, 2),
            goals = listOf(activeGoal),
            overallSavings = OverallSavingsSummary("USD", 20_000L, 0L, 50_000L, 1u, 0u, 0u, 4_000u),
            effectiveStreak = 14,
        )
        assertEquals(LucyExpression.CONCERNED, overspendingStillConcerned.expression)
    }

    @Test
    fun insightForAnalyticsCoversAllSavingsRateBands() {
        fun snapFor(band: SavingsRateBand) = AnalyticsSnapshot(
            period = AnalyticsPeriod.THIS_MONTH,
            range = PeriodRange("2026-11-01", "2026-11-29", 29),
            currency = "USD",
            transactionCount = 2,
            totalIncomeMinor = 10_000L,
            totalExpenseMinor = 5_000L,
            netCashflowMinor = 5_000L,
            avgDailySpendMinor = 172L,
            savingsRateBps = 5_000,
            savingsRateBand = band,
            goalContributedMinor = 0L,
            goalWithdrawnMinor = 0L,
            categorySlices = emptyList(),
            last7DaysSeries = emptyList(),
        )

        assertEquals(LucyExpression.THINKING, LucyDashboardAdvisor.insightForAnalytics(snapFor(SavingsRateBand.NO_INCOME)).first)
        assertEquals(LucyExpression.CELEBRATING, LucyDashboardAdvisor.insightForAnalytics(snapFor(SavingsRateBand.AMAZING)).first)
        assertEquals(LucyExpression.PROUD, LucyDashboardAdvisor.insightForAnalytics(snapFor(SavingsRateBand.GOOD)).first)
        assertEquals(LucyExpression.ENCOURAGING, LucyDashboardAdvisor.insightForAnalytics(snapFor(SavingsRateBand.BREAKING_EVEN)).first)
        val concerned = LucyDashboardAdvisor.insightForAnalytics(snapFor(SavingsRateBand.OVERSPENDING))
        assertEquals(LucyExpression.CONCERNED, concerned.first)
        assertTrue(concerned.second.contains("this month"))
    }
}
