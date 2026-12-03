package com.lucy.app.core.analytics

import com.lucy.app.data.repository.CurrencyTransactionSummary
import com.lucy.app.data.repository.GoalWithSummary
import uniffi.lucy_core.GoalStatus
import uniffi.lucy_core.OverallSavingsSummary

enum class LucyExpression {
    HAPPY,
    CELEBRATING,
    THINKING,
    CONCERNED,
    ENCOURAGING,
    PROUD,
    WAVING,
    EXCITED,
    SLEEPY,
    SURPRISED,
    SAD,
    LOVING,
    WINKING,
    COOL,
    DETERMINED,
}

data class LucyDashboardInsight(
    val greeting: String,
    val expression: LucyExpression,
    val message: String,
)

object LucyDashboardAdvisor {
    fun timeGreeting(hourOfDay: Int, displayName: String): String {
        val normalizedHour = ((hourOfDay % 24) + 24) % 24
        val name = displayName.trim().ifEmpty { "Friend" }
        return when {
            normalizedHour < 12 -> "Good morning, $name"
            normalizedHour < 17 -> "Good afternoon, $name"
            else -> "Good evening, $name"
        }
    }

    fun timePeriodSubheading(hourOfDay: Int, timezoneId: String): String {
        val normalizedHour = ((hourOfDay % 24) + 24) % 24
        val period = when {
            normalizedHour in 5..11 -> "Fresh morning focus"
            normalizedHour in 12..16 -> "Afternoon financial check-in"
            normalizedHour in 17..21 -> "Evening wrap-up"
            else -> "Late-night ledger view"
        }
        return "$period · $timezoneId"
    }

    fun advise(
        hourOfDay: Int,
        displayName: String,
        totals: CurrencyTransactionSummary,
        goals: List<GoalWithSummary>,
        overallSavings: OverallSavingsSummary?,
        effectiveStreak: Int = 0,
    ): LucyDashboardInsight {
        val greeting = timeGreeting(hourOfDay, displayName)
        val completedCount = goals.count { it.summary.status == GoalStatus.COMPLETED }
        val activeGoals = goals.filter { it.summary.status == GoalStatus.ACTIVE }
        val activeSaved = overallSavings?.totalSavedActiveMinor ?: 0L

        return when {
            totals.count == 0 && goals.isEmpty() -> LucyDashboardInsight(
                greeting = greeting,
                expression = LucyExpression.WAVING,
                message = "Welcome! Add your first savings goal or transaction to start tracking your progress.",
            )
            completedCount > 0 -> LucyDashboardInsight(
                greeting = greeting,
                expression = LucyExpression.CELEBRATING,
                message = if (completedCount == 1) {
                    "You've reached 1 savings goal! Keep the momentum going."
                } else {
                    "Amazing work — $completedCount savings goals completed!"
                },
            )
            totals.expenseMinor > totals.incomeMinor && totals.expenseMinor > 0L -> LucyDashboardInsight(
                greeting = greeting,
                expression = LucyExpression.CONCERNED,
                message = "Expenses are currently ahead of income in ${totals.currency}. Review your recent spending in Analytics.",
            )
            effectiveStreak >= 7 -> LucyDashboardInsight(
                greeting = greeting,
                expression = LucyExpression.PROUD,
                message = "You're on a $effectiveStreak-day check-in streak — fantastic consistency!",
            )
            activeSaved > 0L -> LucyDashboardInsight(
                greeting = greeting,
                expression = LucyExpression.PROUD,
                message = "You're actively building savings across ${activeGoals.size} ${if (activeGoals.size == 1) "goal" else "goals"}!",
            )
            totals.netMinor > 0L -> LucyDashboardInsight(
                greeting = greeting,
                expression = LucyExpression.HAPPY,
                message = "Your cashflow is positive in ${totals.currency}. Consider putting a slice into a savings goal!",
            )
            else -> LucyDashboardInsight(
                greeting = greeting,
                expression = LucyExpression.ENCOURAGING,
                message = "Every entry keeps your local financial ledger accurate and up to date.",
            )
        }
    }

    fun insightForAnalytics(snapshot: AnalyticsSnapshot): Pair<LucyExpression, String> =
        when (snapshot.savingsRateBand) {
            SavingsRateBand.NO_INCOME -> LucyExpression.THINKING to
                "Log income transactions in ${snapshot.currency} to calculate your cashflow savings rate for this period."
            SavingsRateBand.AMAZING -> LucyExpression.CELEBRATING to
                "Amazing! You kept at least 20% of your income during ${snapshot.period.label.lowercase()}."
            SavingsRateBand.GOOD -> LucyExpression.PROUD to
                "Solid pace — you're saving between 10% and 19% of your income this period."
            SavingsRateBand.BREAKING_EVEN -> LucyExpression.ENCOURAGING to
                "You're breaking even this period. Even small cuts can open room for your goals."
            SavingsRateBand.OVERSPENDING -> LucyExpression.CONCERNED to
                "Spending exceeded income in ${snapshot.period.label.lowercase()}. Check your top categories below."
        }

    fun expressionForRewardsHeader(
        streakDays: Int,
        canClaimToday: Boolean,
        unlockedCount: Int,
    ): LucyExpression = when {
        canClaimToday -> LucyExpression.EXCITED
        streakDays >= 30 -> LucyExpression.COOL
        streakDays >= 7 -> LucyExpression.DETERMINED
        unlockedCount > 0 -> LucyExpression.LOVING
        else -> LucyExpression.WINKING
    }

    fun expressionForTimeOfDay(hourOfDay: Int): LucyExpression = when {
        hourOfDay in 0..4 || hourOfDay >= 23 -> LucyExpression.SLEEPY
        hourOfDay in 5..11 -> LucyExpression.HAPPY
        hourOfDay in 12..17 -> LucyExpression.WAVING
        else -> LucyExpression.ENCOURAGING
    }

    fun accessibilityDescription(expression: LucyExpression): String = when (expression) {
        LucyExpression.HAPPY -> "Lucy smiling happily"
        LucyExpression.CELEBRATING -> "Lucy celebrating"
        LucyExpression.THINKING -> "Lucy thinking"
        LucyExpression.CONCERNED -> "Lucy looking concerned"
        LucyExpression.ENCOURAGING -> "Lucy encouraging you"
        LucyExpression.PROUD -> "Lucy feeling proud"
        LucyExpression.WAVING -> "Lucy waving hello"
        LucyExpression.EXCITED -> "Lucy looking excited"
        LucyExpression.SLEEPY -> "Lucy feeling sleepy"
        LucyExpression.SURPRISED -> "Lucy looking surprised"
        LucyExpression.SAD -> "Lucy looking sad"
        LucyExpression.LOVING -> "Lucy sending appreciation"
        LucyExpression.WINKING -> "Lucy winking"
        LucyExpression.COOL -> "Lucy looking cool in sunglasses"
        LucyExpression.DETERMINED -> "Lucy looking determined"
    }
}
