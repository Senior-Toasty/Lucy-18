package com.lucy.app.ui.analytics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lucy.app.core.analytics.AnalyticsPeriod
import com.lucy.app.core.analytics.AnalyticsSnapshot
import com.lucy.app.core.analytics.CompanionNavigationTarget
import com.lucy.app.core.analytics.CompanionStatementKind
import com.lucy.app.core.analytics.LucyDashboardAdvisor
import com.lucy.app.core.analytics.PeriodComparisonSummary
import com.lucy.app.core.analytics.SavingsRateBand
import com.lucy.app.core.analytics.SpendingPatternSummary
import com.lucy.app.core.money.CurrencyFormatter
import com.lucy.app.core.time.DateLabelFormatter
import com.lucy.app.ui.components.CategoryDonutChart
import com.lucy.app.ui.components.CompanionStatementKindBadge
import com.lucy.app.ui.components.DailyCashflowBarChart
import com.lucy.app.ui.components.FinancialCompanionBriefDetails
import com.lucy.app.ui.components.LucyCompanionPanel
import com.lucy.app.ui.components.LucyDimens
import com.lucy.app.ui.components.LucyEmptyStateCard
import com.lucy.app.ui.components.LucyErrorState
import com.lucy.app.ui.components.LucyGroupedSection
import com.lucy.app.ui.components.LucyHairlineDivider
import com.lucy.app.ui.components.LucyHeroSurface
import com.lucy.app.ui.components.LucyLoadingState
import com.lucy.app.ui.components.LucyMetricTile
import com.lucy.app.ui.components.LucyScreenHeader
import com.lucy.app.ui.components.LucySectionHeader
import com.lucy.app.ui.components.LucyTonalContainer
import com.lucy.app.ui.components.lucyPillChipColors
import com.lucy.app.ui.theme.LocalLucySemanticColors
import com.lucy.app.ui.theme.tabular
import uniffi.lucy_core.CurrencyInfo
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

@Composable
fun AnalyticsScreen(
    onOpenAddTransaction: () -> Unit,
    onOpenCurrencyViewer: () -> Unit = {},
    onOpenGoals: () -> Unit = {},
    onOpenGoalDetail: (String) -> Unit = {},
    onOpenTransactions: () -> Unit = {},
    viewModel: AnalyticsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    when (val state = uiState) {
        AnalyticsUiState.Loading -> {
            LucyLoadingState(message = "Analyzing your cashflow…")
        }

        is AnalyticsUiState.Error -> {
            LucyErrorState(
                message = state.error.userMessage,
                actionLabel = "Retry",
                onAction = viewModel::retry,
            )
        }

        is AnalyticsUiState.Ready -> {
            AnalyticsContent(
                state = state,
                onSelectPeriod = viewModel::selectPeriod,
                onOpenAddTransaction = onOpenAddTransaction,
                onOpenCurrencyViewer = onOpenCurrencyViewer,
                onOpenGoals = onOpenGoals,
                onOpenGoalDetail = onOpenGoalDetail,
                onOpenTransactions = onOpenTransactions,
            )
        }
    }
}

@Composable
internal fun AnalyticsContent(
    state: AnalyticsUiState.Ready,
    onSelectPeriod: (AnalyticsPeriod) -> Unit,
    onOpenAddTransaction: () -> Unit,
    onOpenCurrencyViewer: () -> Unit,
    onOpenGoals: () -> Unit = {},
    onOpenGoalDetail: (String) -> Unit = {},
    onOpenTransactions: () -> Unit = {},
) {
    val snapshot = state.snapshot
    val semanticColors = LocalLucySemanticColors.current
    val (expression, insightMessage) = remember(snapshot) {
        LucyDashboardAdvisor.insightForAnalytics(snapshot)
    }
    val startFormatted = DateLabelFormatter.formatReadableDate(snapshot.range.startIso)
    val endFormatted = DateLabelFormatter.formatReadableDate(snapshot.range.endIso)
    val dayWord = if (snapshot.range.dayCount == 1) "day" else "days"
    val brief = state.companionBrief

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("analytics_lazy_column"),
        contentPadding = PaddingValues(
            horizontal = LucyDimens.ScreenHorizontal,
            vertical = LucyDimens.ScreenVertical,
        ),
        verticalArrangement = Arrangement.spacedBy(LucyDimens.SectionGap),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LucyScreenHeader(
                    title = "Analytics",
                    subtitle = "$startFormatted – $endFormatted · ${snapshot.range.dayCount} $dayWord (${snapshot.currency})",
                )
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(AnalyticsPeriod.entries, key = { it.name }) { period ->
                        FilterChip(
                            selected = snapshot.period == period,
                            onClick = { onSelectPeriod(period) },
                            label = { Text(period.label) },
                            shape = CircleShape,
                            colors = lucyPillChipColors(),
                            border = null,
                            modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                        )
                    }
                }
            }
        }

        if (state.otherCurrencies.isNotEmpty()) {
            item {
                LucyGroupedSection(contentPadding = PaddingValues(LucyDimens.CardPadding)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Showing ${snapshot.currency} records. Other currencies recorded: ${state.otherCurrencies.joinToString(", ")} (switch default currency in Settings).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = onOpenCurrencyViewer,
                            modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                        ) {
                            Text("Open Currency & Rate Viewer")
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LucyCompanionPanel(
                    title = brief?.headline ?: "Analytics Insight",
                    message = brief?.summaryFact ?: insightMessage,
                    expression = brief?.expression ?: expression,
                    themeId = state.themeId,
                    badgeText = snapshot.period.label,
                )
                if (brief != null) {
                    FinancialCompanionBriefDetails(
                        brief = brief,
                        maxItems = 5,
                        onAction = { target ->
                            when (target) {
                                CompanionNavigationTarget.OpenAnalytics -> Unit
                                CompanionNavigationTarget.OpenGoals -> onOpenGoals()
                                is CompanionNavigationTarget.OpenGoalDetail -> onOpenGoalDetail(target.goalId)
                                CompanionNavigationTarget.OpenTransactions -> onOpenTransactions()
                                CompanionNavigationTarget.OpenAddTransaction -> onOpenAddTransaction()
                            }
                        },
                    )
                }
            }
        }

        val hasAnyPeriodActivity = snapshot.transactionCount > 0 ||
            snapshot.goalContributedMinor > 0L ||
            snapshot.goalWithdrawnMinor > 0L

        if (!hasAnyPeriodActivity) {
            item {
                LucyEmptyStateCard(
                    title = "No activity in ${snapshot.period.label.lowercase()}",
                    message = "Add transactions in ${snapshot.currency} or choose All Time to see full history.",
                    expression = expression,
                    actionLabel = "Add Transaction",
                    onAction = onOpenAddTransaction,
                )
            }
        }

        // Decision-ready KPI overview
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LucySectionHeader(
                    title = "At a glance",
                    subtitle = "A quick read on your saving and spending",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                LucyMetricTile(
                    label = "Savings Rate",
                    value = formatSavingsRateLabel(snapshot),
                    supporting = "${snapshot.transactionCount} transactions",
                    valueColor = when (snapshot.savingsRateBand) {
                        SavingsRateBand.AMAZING, SavingsRateBand.GOOD -> semanticColors.income
                        SavingsRateBand.OVERSPENDING -> semanticColors.expense
                        SavingsRateBand.NO_INCOME, SavingsRateBand.BREAKING_EVEN -> MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.weight(1f),
                )
                LucyMetricTile(
                    label = "Avg Daily Spend",
                    value = CurrencyFormatter.formatMinor(
                        snapshot.avgDailySpendMinor,
                        snapshot.currency,
                        state.currencies,
                    ),
                    supporting = "Over ${snapshot.range.dayCount} $dayWord",
                    modifier = Modifier.weight(1f),
                )
                }
            }
        }

        // Period Cashflow & Goal Contributions Summary
        item {
            LucyHeroSurface(accentColor = MaterialTheme.colorScheme.primary) {
                LucySectionHeader(title = "Period Cashflow & Goal Activity")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Income",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = CurrencyFormatter.formatMinor(
                                snapshot.totalIncomeMinor,
                                snapshot.currency,
                                state.currencies,
                            ),
                            style = MaterialTheme.typography.titleMedium.tabular(),
                            color = semanticColors.income,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Expenses",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = CurrencyFormatter.formatMinor(
                                snapshot.totalExpenseMinor,
                                snapshot.currency,
                                state.currencies,
                            ),
                            style = MaterialTheme.typography.titleMedium.tabular(),
                            color = semanticColors.expense,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Net",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = CurrencyFormatter.formatMinor(
                                snapshot.netCashflowMinor,
                                snapshot.currency,
                                state.currencies,
                            ),
                            style = MaterialTheme.typography.titleMedium.tabular(),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                val periodSum = snapshot.totalIncomeMinor + snapshot.totalExpenseMinor
                if (periodSum > 0L) {
                    val incFraction = (snapshot.totalIncomeMinor.toFloat() / periodSum.toFloat())
                        .coerceIn(0.04f, 0.96f)
                    val expFraction = (1f - incFraction).coerceAtLeast(0.04f)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (snapshot.totalIncomeMinor > 0L) {
                            Box(
                                modifier = Modifier
                                    .weight(incFraction)
                                    .height(6.dp)
                                    .background(semanticColors.income),
                            )
                        }
                        if (snapshot.totalExpenseMinor > 0L) {
                            Box(
                                modifier = Modifier
                                    .weight(expFraction)
                                    .height(6.dp)
                                    .background(semanticColors.expense),
                            )
                        }
                    }
                }

                LucyHairlineDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Goal deposits: +${CurrencyFormatter.formatMinor(snapshot.goalContributedMinor, snapshot.currency, state.currencies)}",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = semanticColors.income,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "Withdrawals: -${CurrencyFormatter.formatMinor(snapshot.goalWithdrawnMinor, snapshot.currency, state.currencies)}",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Trends & Spending Patterns Card
        if (snapshot.previousPeriodComparison != null || snapshot.spendingPatterns != null) {
            item {
                TrendsAndPatternsSection(
                    snapshot = snapshot,
                    currencies = state.currencies,
                    comparison = snapshot.previousPeriodComparison,
                    patterns = snapshot.spendingPatterns,
                )
            }
        }

        // Category Spending Donut
        item {
            LucyGroupedSection(contentPadding = PaddingValues(LucyDimens.CardPadding)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LucySectionHeader(title = "Spending by Category")
                    if (snapshot.categorySlices.isEmpty() || snapshot.totalExpenseMinor <= 0L) {
                        Text(
                            text = "No expenses in ${snapshot.period.label.lowercase()} yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        CategoryDonutChart(
                            slices = snapshot.categorySlices,
                            totalExpenseMinor = snapshot.totalExpenseMinor,
                            currency = snapshot.currency,
                            currencies = state.currencies,
                        )
                    }
                }
            }
        }

        // 7-Day Cashflow Bar Chart
        item {
            LucyGroupedSection(contentPadding = PaddingValues(LucyDimens.CardPadding)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LucySectionHeader(title = "Last 7 Days Cashflow")
                    DailyCashflowBarChart(
                        points = snapshot.last7DaysSeries,
                        currency = snapshot.currency,
                        currencies = state.currencies,
                    )
                }
            }
        }
    }
}

@Composable
private fun TrendsAndPatternsSection(
    snapshot: AnalyticsSnapshot,
    currencies: List<CurrencyInfo>,
    comparison: PeriodComparisonSummary?,
    patterns: SpendingPatternSummary?,
) {
    val semanticColors = LocalLucySemanticColors.current
    LucyGroupedSection(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("analytics_trends_patterns_card"),
        contentPadding = PaddingValues(LucyDimens.CardPadding),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LucySectionHeader(title = "Trends & Spending Patterns")

            if (comparison == null) {
                Text(
                    text = "All Time includes your complete recorded ${snapshot.currency} history.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (!comparison.hasPriorData) {
                val prevStart = DateLabelFormatter.formatReadableDate(comparison.previousRange.startIso)
                val prevEnd = DateLabelFormatter.formatReadableDate(comparison.previousRange.endIso)
                Text(
                    text = "No recorded ${snapshot.currency} transactions in the prior comparison window ($prevStart – $prevEnd) yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("analytics_no_prior_data_note"),
                )
            } else {
                val prevStart = DateLabelFormatter.formatReadableDate(comparison.previousRange.startIso)
                val prevEnd = DateLabelFormatter.formatReadableDate(comparison.previousRange.endIso)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompanionStatementKindBadge(kind = CompanionStatementKind.FACT)
                    Text(
                        text = "vs $prevStart – $prevEnd",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DeltaMiniColumn(
                        label = "Income Δ",
                        deltaMinor = comparison.incomeDeltaMinor,
                        pctBps = comparison.incomeChangePctBps,
                        currency = snapshot.currency,
                        currencies = currencies,
                        positiveIsGood = true,
                        modifier = Modifier.weight(1f),
                    )
                    DeltaMiniColumn(
                        label = "Expense Δ",
                        deltaMinor = comparison.expenseDeltaMinor,
                        pctBps = comparison.expenseChangePctBps,
                        currency = snapshot.currency,
                        currencies = currencies,
                        positiveIsGood = false,
                        modifier = Modifier.weight(1f),
                    )
                    DeltaMiniColumn(
                        label = "Net Δ",
                        deltaMinor = comparison.netDeltaMinor,
                        pctBps = null,
                        currency = snapshot.currency,
                        currencies = currencies,
                        positiveIsGood = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (patterns != null && patterns.activeExpenseDays > 0 && snapshot.totalExpenseMinor > 0L) {
                LucyHairlineDivider()

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CompanionStatementKindBadge(kind = CompanionStatementKind.ESTIMATE)
                    Text(
                        text = "Spending cadence",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                val activeAvg = CurrencyFormatter.formatMinor(
                    patterns.avgSpendPerActiveDayMinor,
                    snapshot.currency,
                    currencies,
                )
                val weekdayFormatted = CurrencyFormatter.formatMinor(
                    patterns.weekdayExpenseMinor,
                    snapshot.currency,
                    currencies,
                )
                val weekendFormatted = CurrencyFormatter.formatMinor(
                    patterns.weekendExpenseMinor,
                    snapshot.currency,
                    currencies,
                )

                Text(
                    text = "$activeAvg / active spending day across ${patterns.activeExpenseDays} ${if (patterns.activeExpenseDays == 1) "day" else "days"} · Weekdays $weekdayFormatted vs Weekends $weekendFormatted",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                patterns.topRisingCategory?.let { rising ->
                    if (rising.deltaMinor > 0L) {
                        val deltaFormatted = CurrencyFormatter.formatMinor(
                            rising.deltaMinor,
                            snapshot.currency,
                            currencies,
                        )
                        Text(
                            text = "Largest category rise: ${rising.icon} ${rising.name} (+$deltaFormatted vs prior window)",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = semanticColors.expense,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }

                val largestAmt = patterns.largestExpenseAmountMinor
                val largestDesc = patterns.largestExpenseDescription
                if (largestAmt != null && !largestDesc.isNullOrBlank()) {
                    val amtText = CurrencyFormatter.formatMinor(largestAmt, snapshot.currency, currencies)
                    val dateText = patterns.largestExpenseDate?.let { DateLabelFormatter.formatReadableDate(it) }
                    val catText = patterns.largestExpenseCategoryName ?: "Uncategorized"
                    val suffix = listOfNotNull(catText, dateText).joinToString(" · ")
                    Text(
                        text = "Largest expense: $largestDesc ($amtText · $suffix)",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun DeltaMiniColumn(
    label: String,
    deltaMinor: Long,
    pctBps: Int?,
    currency: String,
    currencies: List<CurrencyInfo>,
    positiveIsGood: Boolean,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalLucySemanticColors.current
    val formattedAbs = CurrencyFormatter.formatMinor(abs(deltaMinor), currency, currencies)
    val signedText = when {
        deltaMinor > 0L -> "+$formattedAbs"
        deltaMinor < 0L -> "-$formattedAbs"
        else -> formattedAbs
    }
    val deltaColor = when {
        deltaMinor == 0L -> MaterialTheme.colorScheme.onSurface
        (deltaMinor > 0L) == positiveIsGood -> semanticColors.income
        else -> semanticColors.expense
    }
    val pctLabel = pctBps?.let { bps ->
        val pct = BigDecimal.valueOf(bps.toLong())
            .movePointLeft(2)
            .setScale(1, RoundingMode.HALF_UP)
            .toPlainString()
        if (bps > 0) "+$pct%" else "$pct%"
    }
    LucyTonalContainer(
        modifier = modifier,
        shape = RoundedCornerShape(LucyDimens.TileRadius),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = signedText,
                style = MaterialTheme.typography.labelLarge.tabular(),
                color = deltaColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (pctLabel != null) {
                Text(
                    text = pctLabel,
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun formatSavingsRateLabel(snapshot: AnalyticsSnapshot): String {
    val bps = snapshot.savingsRateBps
    return when {
        bps == null && snapshot.savingsRateBand == SavingsRateBand.OVERSPENDING -> "Overspending"
        bps == null -> "No income"
        else -> {
            val pct = BigDecimal.valueOf(bps.toLong())
                .movePointLeft(2)
                .setScale(1, RoundingMode.HALF_UP)
                .toPlainString()
            if (bps > 0) "+$pct%" else "$pct%"
        }
    }
}


