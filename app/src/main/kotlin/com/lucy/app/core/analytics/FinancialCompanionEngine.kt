package com.lucy.app.core.analytics

import com.lucy.app.core.money.CurrencyFormatter
import com.lucy.app.core.time.DateLabelFormatter
import com.lucy.app.data.repository.GoalWithSummary
import uniffi.lucy_core.CurrencyInfo
import uniffi.lucy_core.GoalStatus
import kotlin.math.abs

enum class CompanionStatementKind(val badgeLabel: String) {
    FACT("Recorded fact"),
    ESTIMATE("Estimate"),
    SUGGESTION("Suggestion"),
}

sealed interface CompanionNavigationTarget {
    data object OpenAnalytics : CompanionNavigationTarget
    data object OpenGoals : CompanionNavigationTarget
    data class OpenGoalDetail(val goalId: String, val goalName: String) : CompanionNavigationTarget
    data object OpenTransactions : CompanionNavigationTarget
    data object OpenAddTransaction : CompanionNavigationTarget
}

data class CompanionInsightItem(
    val id: String,
    val title: String,
    val statementKind: CompanionStatementKind,
    val message: String,
    val actionLabel: String? = null,
    val actionTarget: CompanionNavigationTarget? = null,
)

data class FinancialCompanionBrief(
    val greeting: String,
    val expression: LucyExpression,
    val headline: String,
    val summaryFact: String,
    val items: List<CompanionInsightItem>,
    val dataGapsNote: String?,
)

object FinancialCompanionEngine {

    fun buildBrief(
        hourOfDay: Int,
        displayName: String,
        todayIsoDate: String,
        snapshot: AnalyticsSnapshot?,
        goals: List<GoalWithSummary>,
        upcomingDeadlineGoals: List<GoalWithSummary>,
        currencies: List<CurrencyInfo>,
        otherCurrencies: List<String> = emptyList(),
        effectiveStreak: Int = 0,
    ): FinancialCompanionBrief {
        val greeting = LucyDashboardAdvisor.timeGreeting(hourOfDay, displayName)
        val activeCurrency = snapshot?.currency ?: "USD"
        val activeGoals = goals.filter { it.summary.status == GoalStatus.ACTIVE }
        val completedGoals = goals.filter { it.summary.status == GoalStatus.COMPLETED }
        val items = mutableListOf<CompanionInsightItem>()
        val gaps = mutableListOf<String>()

        if (otherCurrencies.isNotEmpty()) {
            gaps += "Amounts in ${otherCurrencies.joinToString(", ")} are tracked separately from $activeCurrency."
        }

        if (snapshot == null || (snapshot.transactionCount == 0 && goals.isEmpty())) {
            val noHistoryMsg = if (otherCurrencies.isNotEmpty()) {
                "No transactions or savings goals are recorded in $activeCurrency for this view yet."
            } else {
                "No transactions or savings goals are recorded yet."
            }
            items += CompanionInsightItem(
                id = "empty_ledger_fact",
                title = "Ledger status",
                statementKind = CompanionStatementKind.FACT,
                message = noHistoryMsg,
            )
            items += CompanionInsightItem(
                id = "empty_ledger_suggestion",
                title = "Getting started",
                statementKind = CompanionStatementKind.SUGGESTION,
                message = "Record your first real transaction or create a savings goal so Lucy can track trends and pace without guesswork.",
                actionLabel = "Add transaction",
                actionTarget = CompanionNavigationTarget.OpenAddTransaction,
            )
            return FinancialCompanionBrief(
                greeting = greeting,
                expression = LucyExpression.WAVING,
                headline = "Ready when you add your first record",
                summaryFact = noHistoryMsg,
                items = items,
                dataGapsNote = gaps.takeIf { it.isNotEmpty() }?.joinToString(" "),
            )
        }

        val incFormatted = CurrencyFormatter.formatMinor(snapshot.totalIncomeMinor, activeCurrency, currencies)
        val expFormatted = CurrencyFormatter.formatMinor(snapshot.totalExpenseMinor, activeCurrency, currencies)
        val netFormatted = CurrencyFormatter.formatMinor(snapshot.netCashflowMinor, activeCurrency, currencies)
        val periodLower = snapshot.period.label.lowercase()

        val summaryFact = if (snapshot.transactionCount == 0) {
            "0 transactions recorded in $activeCurrency during $periodLower."
        } else {
            "In $periodLower ($activeCurrency): +$incFormatted income, -$expFormatted expenses (net $netFormatted across ${snapshot.transactionCount} entries)."
        }

        // 1. Cashflow & Period Trend
        if (snapshot.transactionCount > 0) {
            val prev = snapshot.previousPeriodComparison
            val trendMessage = if (prev != null && prev.hasPriorData) {
                val deltaAbs = CurrencyFormatter.formatMinor(abs(prev.expenseDeltaMinor), activeCurrency, currencies)
                val prevWindow = "${DateLabelFormatter.formatReadableDate(prev.previousRange.startIso)}–${DateLabelFormatter.formatReadableDate(prev.previousRange.endIso)}"
                val expenseTrend = when {
                    prev.expenseDeltaMinor > 0L -> "Spending is up $deltaAbs vs $prevWindow."
                    prev.expenseDeltaMinor < 0L -> "Spending is down $deltaAbs vs $prevWindow."
                    else -> "Spending matches $prevWindow."
                }
                "$summaryFact $expenseTrend"
            } else {
                summaryFact
            }

            items += CompanionInsightItem(
                id = "cashflow_fact",
                title = "Period cashflow",
                statementKind = CompanionStatementKind.FACT,
                message = trendMessage,
            )

            if (prev != null && !prev.hasPriorData) {
                val prevWindow = "${DateLabelFormatter.formatReadableDate(prev.previousRange.startIso)}–${DateLabelFormatter.formatReadableDate(prev.previousRange.endIso)}"
                gaps += "No $activeCurrency records exist in the prior comparison window ($prevWindow), so period-over-period change is omitted."
            }

            if (snapshot.totalIncomeMinor == 0L && snapshot.totalExpenseMinor > 0L) {
                gaps += "No $activeCurrency income is logged in $periodLower, so a savings rate percentage cannot be calculated."
                items += CompanionInsightItem(
                    id = "missing_income_suggestion",
                    title = "Complete your cashflow",
                    statementKind = CompanionStatementKind.SUGGESTION,
                    message = "Log income entries if you received earnings during $periodLower so net cashflow reflects both sides.",
                    actionLabel = "Log income",
                    actionTarget = CompanionNavigationTarget.OpenAddTransaction,
                )
            } else if (snapshot.savingsRateBand == SavingsRateBand.OVERSPENDING) {
                val deficitFormatted = CurrencyFormatter.formatMinor(
                    (snapshot.totalExpenseMinor - snapshot.totalIncomeMinor).coerceAtLeast(0L),
                    activeCurrency,
                    currencies,
                )
                items += CompanionInsightItem(
                    id = "overspending_suggestion",
                    title = "Cashflow balance",
                    statementKind = CompanionStatementKind.SUGGESTION,
                    message = "Recorded expenses exceeded income by $deficitFormatted in $periodLower. Consider reviewing recent spending before committing extra funds.",
                    actionLabel = "Review transactions",
                    actionTarget = CompanionNavigationTarget.OpenTransactions,
                )
            }
        } else {
            items += CompanionInsightItem(
                id = "empty_period_fact",
                title = "Period activity",
                statementKind = CompanionStatementKind.FACT,
                message = summaryFact,
                actionLabel = "Add transaction",
                actionTarget = CompanionNavigationTarget.OpenAddTransaction,
            )
        }

        // 2. Spending Patterns & Drivers
        val patterns = snapshot.spendingPatterns
        if (patterns != null && snapshot.totalExpenseMinor > 0L) {
            val topCategory = patterns.topCategory
            if (topCategory != null) {
                val topAmt = CurrencyFormatter.formatMinor(topCategory.totalMinor, activeCurrency, currencies)
                val sharePct = topCategory.shareBps / 100
                val rising = patterns.topRisingCategory
                val driverDetail = if (rising != null && rising.deltaMinor > 0L) {
                    val deltaAmt = CurrencyFormatter.formatMinor(rising.deltaMinor, activeCurrency, currencies)
                    " ${rising.name} rose the most (+$deltaAmt vs prior period)."
                } else {
                    ""
                }
                items += CompanionInsightItem(
                    id = "top_category_fact",
                    title = "Top spending driver",
                    statementKind = CompanionStatementKind.FACT,
                    message = "${topCategory.icon} ${topCategory.name} accounts for $topAmt ($sharePct% of expenses across ${patterns.activeExpenseDays} active spending ${if (patterns.activeExpenseDays == 1) "day" else "days"}).$driverDetail",
                )
            }

            if (patterns.activeExpenseDays > 0) {
                val activeDayAvg = CurrencyFormatter.formatMinor(
                    patterns.avgSpendPerActiveDayMinor,
                    activeCurrency,
                    currencies,
                )
                val calendarAvg = CurrencyFormatter.formatMinor(
                    snapshot.avgDailySpendMinor,
                    activeCurrency,
                    currencies,
                )
                items += CompanionInsightItem(
                    id = "spending_pace_estimate",
                    title = "Spending pace",
                    statementKind = CompanionStatementKind.ESTIMATE,
                    message = "On days you recorded expenses, average spending was $activeDayAvg/day ($calendarAvg/day averaged over all ${snapshot.range.dayCount} days).",
                    actionLabel = "Open analytics",
                    actionTarget = CompanionNavigationTarget.OpenAnalytics,
                )
            }
        }

        // 3. Goals Progress, Deadlines & Pace
        val focusGoal = upcomingDeadlineGoals.firstOrNull() ?: activeGoals.firstOrNull()
        if (focusGoal != null) {
            val pace = GoalOrganizer.evaluateDeadlineAndPace(focusGoal, todayIsoDate)
            val gCur = focusGoal.goal.currency
            val gSaved = CurrencyFormatter.formatMinor(focusGoal.summary.balanceMinor, gCur, currencies)
            val gTarget = CurrencyFormatter.formatMinor(focusGoal.summary.targetMinor, gCur, currencies)
            val gRem = CurrencyFormatter.formatMinor(focusGoal.summary.remainingMinor, gCur, currencies)

            items += CompanionInsightItem(
                id = "goal_fact_${focusGoal.goal.id}",
                title = "Goal progress",
                statementKind = CompanionStatementKind.FACT,
                message = "\"${focusGoal.goal.name}\": $gSaved of $gTarget saved (${focusGoal.summary.progressPercent}%), $gRem left.",
            )

            when {
                pace.urgency == GoalDeadlineUrgency.OVERDUE -> {
                    items += CompanionInsightItem(
                        id = "goal_overdue_suggestion_${focusGoal.goal.id}",
                        title = "Deadline check-in",
                        statementKind = CompanionStatementKind.SUGGESTION,
                        message = "\"${focusGoal.goal.name}\" is ${pace.deadlineStatusLabel}. Review whether to contribute or adjust its target date.",
                        actionLabel = "Review goal",
                        actionTarget = CompanionNavigationTarget.OpenGoalDetail(focusGoal.goal.id, focusGoal.goal.name),
                    )
                }
                pace.urgency == GoalDeadlineUrgency.DUE_TODAY -> {
                    items += CompanionInsightItem(
                        id = "goal_duetoday_suggestion_${focusGoal.goal.id}",
                        title = "Due today",
                        statementKind = CompanionStatementKind.SUGGESTION,
                        message = "\"${focusGoal.goal.name}\" has a target date of today with $gRem remaining. Open it to contribute or extend the date.",
                        actionLabel = "Review goal",
                        actionTarget = CompanionNavigationTarget.OpenGoalDetail(focusGoal.goal.id, focusGoal.goal.name),
                    )
                }
                pace.estimatedWeeklyNeededMinor != null -> {
                    val wk = CurrencyFormatter.formatMinor(pace.estimatedWeeklyNeededMinor, gCur, currencies)
                    items += CompanionInsightItem(
                        id = "goal_pace_estimate_${focusGoal.goal.id}",
                        title = "Target pace",
                        statementKind = CompanionStatementKind.ESTIMATE,
                        message = "Reaching \"${focusGoal.goal.name}\" in ${pace.daysRemaining} days would take about ~$wk/week.",
                        actionLabel = "Open goal",
                        actionTarget = CompanionNavigationTarget.OpenGoalDetail(focusGoal.goal.id, focusGoal.goal.name),
                    )
                }
                pace.estimatedDailyNeededMinor != null -> {
                    val dy = CurrencyFormatter.formatMinor(pace.estimatedDailyNeededMinor, gCur, currencies)
                    items += CompanionInsightItem(
                        id = "goal_pace_estimate_${focusGoal.goal.id}",
                        title = "Target pace",
                        statementKind = CompanionStatementKind.ESTIMATE,
                        message = "Reaching \"${focusGoal.goal.name}\" in ${pace.daysRemaining} days would take about ~$dy/day.",
                        actionLabel = "Open goal",
                        actionTarget = CompanionNavigationTarget.OpenGoalDetail(focusGoal.goal.id, focusGoal.goal.name),
                    )
                }
                else -> {
                    gaps += "Goal \"${focusGoal.goal.name}\" has no target date yet, so deadline pace is omitted."
                    items += CompanionInsightItem(
                        id = "goal_deadline_suggestion_${focusGoal.goal.id}",
                        title = "Plan a target date",
                        statementKind = CompanionStatementKind.SUGGESTION,
                        message = "Adding an optional deadline to \"${focusGoal.goal.name}\" lets Lucy calculate a practical weekly pace.",
                        actionLabel = "Open goal",
                        actionTarget = CompanionNavigationTarget.OpenGoalDetail(focusGoal.goal.id, focusGoal.goal.name),
                    )
                }
            }
        } else if (completedGoals.isNotEmpty()) {
            items += CompanionInsightItem(
                id = "completed_goals_fact",
                title = "Completed goals",
                statementKind = CompanionStatementKind.FACT,
                message = "You have ${completedGoals.size} completed savings ${if (completedGoals.size == 1) "goal" else "goals"} recorded.",
                actionLabel = "View goals",
                actionTarget = CompanionNavigationTarget.OpenGoals,
            )
        }

        // Positive surplus cautious suggestion when cashflow is positive and no suggestion added yet
        if (snapshot.netCashflowMinor > 0L &&
            activeGoals.isNotEmpty() &&
            items.none { it.statementKind == CompanionStatementKind.SUGGESTION }
        ) {
            val targetGoal = focusGoal ?: activeGoals.first()
            items += CompanionInsightItem(
                id = "surplus_goal_suggestion",
                title = "Next step",
                statementKind = CompanionStatementKind.SUGGESTION,
                message = "Your $periodLower net is +$netFormatted in $activeCurrency. If upcoming bills are covered, consider reviewing a deposit to \"${targetGoal.goal.name}\".",
                actionLabel = "Open goal",
                actionTarget = CompanionNavigationTarget.OpenGoalDetail(targetGoal.goal.id, targetGoal.goal.name),
            )
        }

        val overdueCount = upcomingDeadlineGoals.count {
            GoalOrganizer.evaluateDeadlineAndPace(it, todayIsoDate).urgency == GoalDeadlineUrgency.OVERDUE
        }
        val expression = when {
            snapshot.savingsRateBand == SavingsRateBand.OVERSPENDING || overdueCount > 0 -> LucyExpression.CONCERNED
            completedGoals.isNotEmpty() && snapshot.netCashflowMinor >= 0L -> LucyExpression.CELEBRATING
            snapshot.savingsRateBand == SavingsRateBand.AMAZING || effectiveStreak >= 7 -> LucyExpression.PROUD
            snapshot.transactionCount > 0 -> LucyExpression.HAPPY
            else -> LucyExpression.ENCOURAGING
        }

        val headline = when {
            overdueCount > 0 -> "$overdueCount ${if (overdueCount == 1) "goal deadline needs" else "goal deadlines need"} review"
            snapshot.savingsRateBand == SavingsRateBand.OVERSPENDING -> "Expenses exceeded income in $periodLower"
            snapshot.savingsRateBand == SavingsRateBand.AMAZING -> "Strong $periodLower savings rate"
            snapshot.netCashflowMinor > 0L -> "Positive $periodLower cashflow ($netFormatted)"
            focusGoal != null -> "Tracking ${activeGoals.size} active ${if (activeGoals.size == 1) "goal" else "goals"}"
            else -> "Your local ledger snapshot"
        }

        return FinancialCompanionBrief(
            greeting = greeting,
            expression = expression,
            headline = headline,
            summaryFact = summaryFact,
            items = items,
            dataGapsNote = gaps.takeIf { it.isNotEmpty() }?.joinToString(" "),
        )
    }
}
