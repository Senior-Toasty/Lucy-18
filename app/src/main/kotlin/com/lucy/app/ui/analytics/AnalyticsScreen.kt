package com.lucy.app.ui.analytics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.SouthWest
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lucy.app.MainUiState
import com.lucy.app.core.analytics.AnalyticsPeriod
import com.lucy.app.core.analytics.AnalyticsSnapshot
import com.lucy.app.core.analytics.CompanionNavigationTarget
import com.lucy.app.core.analytics.CompanionStatementKind
import com.lucy.app.core.analytics.LucyDashboardAdvisor
import com.lucy.app.core.analytics.LucyExpression
import com.lucy.app.core.analytics.PeriodComparisonSummary
import com.lucy.app.core.analytics.SavingsRateBand
import com.lucy.app.core.analytics.SpendingPatternSummary
import com.lucy.app.core.analytics.WeeklyCashflowBucket
import com.lucy.app.core.money.CurrencyFormatter
import com.lucy.app.core.time.DateLabelFormatter
import com.lucy.app.ui.components.CompanionStatementKindBadge
import com.lucy.app.ui.components.FinancialCompanionBriefDetails
import com.lucy.app.ui.components.Lucy2
import com.lucy.app.ui.components.Lucy2AppShellHeader
import com.lucy.app.ui.components.Lucy2Card
import com.lucy.app.ui.components.Lucy2Money
import com.lucy.app.ui.components.Lucy2PrimaryButton
import com.lucy.app.ui.components.Lucy2ProgressBar
import com.lucy.app.ui.components.Lucy2Segmented
import com.lucy.app.ui.components.Lucy2SectionHeader
import com.lucy.app.ui.components.Lucy2StatusPill
import com.lucy.app.ui.components.LucyCustomizedMascot
import com.lucy.app.ui.components.LucyDimens
import com.lucy.app.ui.components.LucyEmptyStateCard
import com.lucy.app.ui.components.LucyErrorState
import com.lucy.app.ui.components.LucyGroupedSection
import com.lucy.app.ui.components.LucyHairlineDivider
import com.lucy.app.ui.components.LucyLoadingState
import com.lucy.app.ui.components.LucySectionHeader
import com.lucy.app.ui.components.LucyTonalContainer
import com.lucy.app.ui.theme.LucyMono
import com.lucy.app.ui.theme.LocalLucySemanticColors
import com.lucy.app.ui.theme.LocalLucyTonalColors
import com.lucy.app.ui.theme.LocalThemeSpec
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
    shellState: MainUiState.Ready? = null,
    onOpenSettings: () -> Unit = {},
    onToggleTheme: () -> Unit = {},
    viewModel: AnalyticsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    when (val state = uiState) {
        AnalyticsUiState.Loading -> LucyLoadingState(message = "Analyzing your cashflow…")

        is AnalyticsUiState.Error -> LucyErrorState(
            message = state.error.userMessage,
            actionLabel = "Retry",
            onAction = viewModel::retry,
        )

        is AnalyticsUiState.Ready -> AnalyticsContent(
            state = state,
            onSelectPeriod = viewModel::selectPeriod,
            onOpenAddTransaction = onOpenAddTransaction,
            onOpenCurrencyViewer = onOpenCurrencyViewer,
            onOpenGoals = onOpenGoals,
            onOpenGoalDetail = onOpenGoalDetail,
            onOpenTransactions = onOpenTransactions,
            shellState = shellState,
            onOpenSettings = onOpenSettings,
            onToggleTheme = onToggleTheme,
        )
    }
}

private val AnalyticsSegments = listOf(
    AnalyticsPeriod.LAST_7_DAYS to "7D",
    AnalyticsPeriod.THIS_MONTH to "1M",
    AnalyticsPeriod.LAST_90_DAYS to "3M",
    AnalyticsPeriod.LAST_YEAR to "1Y",
)

@Composable
internal fun AnalyticsContent(
    state: AnalyticsUiState.Ready,
    onSelectPeriod: (AnalyticsPeriod) -> Unit,
    onOpenAddTransaction: () -> Unit,
    onOpenCurrencyViewer: () -> Unit,
    onOpenGoals: () -> Unit = {},
    onOpenGoalDetail: (String) -> Unit = {},
    onOpenTransactions: () -> Unit = {},
    shellState: MainUiState.Ready? = null,
    onOpenSettings: () -> Unit = {},
    onToggleTheme: () -> Unit = {},
) {
    val snapshot = state.snapshot
    val semanticColors = LocalLucySemanticColors.current
    val (expression, insightMessage) = remember(snapshot) {
        LucyDashboardAdvisor.insightForAnalytics(snapshot)
    }
    val brief = state.companionBrief
    val hasAnyPeriodActivity = snapshot.transactionCount > 0 ||
        snapshot.goalContributedMinor > 0L ||
        snapshot.goalWithdrawnMinor > 0L
    val selectedIndex = AnalyticsSegments.indexOfFirst { it.first == snapshot.period }
    val savingsPct = snapshot.savingsRateBps?.let {
        BigDecimal.valueOf(it.toLong()).movePointLeft(2).setScale(1, RoundingMode.HALF_UP)
    }
    val netLabel = (if (snapshot.netCashflowMinor >= 0) "+" else "") +
        CurrencyFormatter.formatMinor(snapshot.netCashflowMinor, snapshot.currency, state.currencies)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("analytics_lazy_column"),
        contentPadding = PaddingValues(
            start = Lucy2.PageMargin,
            end = Lucy2.PageMargin,
            top = 24.dp,
            bottom = 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        if (shellState != null) {
            item(key = "analytics_shell_header") {
                Lucy2AppShellHeader(
                    greeting = shellState.companionBrief?.greeting
                        ?: greetingFor(shellState.hourOfDay, shellState.profile?.displayName),
                    level = shellState.levelInfo?.level?.toInt() ?: 1,
                    coins = shellState.totalCoins,
                    currency = shellState.activeCurrency,
                    expression = shellState.companionBrief?.expression ?: LucyExpression.HAPPY,
                    onProfileClick = onOpenSettings,
                    onCurrencyClick = onOpenCurrencyViewer,
                    onToggleTheme = onToggleTheme,
                )
            }
        }

        item(key = "analytics_title") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Analytics",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${DateLabelFormatter.formatReadableDate(snapshot.range.startIso)} – ${
                            DateLabelFormatter.formatReadableDate(snapshot.range.endIso)
                        } · ${snapshot.range.dayCount} days",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Lucy2Segmented(
                    options = AnalyticsSegments.map { it.second },
                    selectedIndex = selectedIndex,
                    onSelect = { index -> onSelectPeriod(AnalyticsSegments[index].first) },
                )
            }
        }

        if (state.otherCurrencies.isNotEmpty()) {
            item(key = "analytics_other_currencies") {
                Lucy2Card(tonal = true, contentPadding = PaddingValues(16.dp)) {
                    Text(
                        text = "Showing ${snapshot.currency} records. Other currencies recorded: ${
                            state.otherCurrencies.joinToString(", ")
                        } (switch default currency in Settings).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Lucy2PrimaryButton(label = "Open currency viewer", onClick = onOpenCurrencyViewer)
                }
            }
        }

        item(key = "analytics_overview") {
            Lucy2Card(contentPadding = PaddingValues(24.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Net cash flow",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Lucy2Money(text = netLabel, large = true)
                    }
                    val comparison = snapshot.previousPeriodComparison
                    if (comparison != null && comparison.hasPriorData) {
                        val pct = comparison.expenseChangePctBps?.let {
                            BigDecimal.valueOf(it.toLong()).movePointLeft(2).setScale(0, RoundingMode.HALF_UP)
                        }
                        Lucy2StatusPill(
                            text = pct?.let { "${if (it.toInt() > 0) "+" else ""}$it% vs prior" } ?: "Recorded data",
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OverviewMetric(
                        label = "Income",
                        value = CurrencyFormatter.formatMinor(snapshot.totalIncomeMinor, snapshot.currency, state.currencies),
                        icon = Icons.Outlined.SouthWest,
                        valueColor = semanticColors.income,
                        iconTint = semanticColors.income,
                        modifier = Modifier.weight(1f),
                    )
                    OverviewMetric(
                        label = "Expenses",
                        value = CurrencyFormatter.formatMinor(snapshot.totalExpenseMinor, snapshot.currency, state.currencies),
                        icon = Icons.Outlined.NorthEast,
                        valueColor = MaterialTheme.colorScheme.onSurface,
                        iconTint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Savings rate",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = savingsPct?.let { "$it% kept" } ?: formatSavingsRateLabel(snapshot),
                        style = LucyMono.Small,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Lucy2ProgressBar(
                    progress = (snapshot.savingsRateBps ?: 0) / 10_000f,
                    height = 10.dp,
                )
            }
        }

        if (!hasAnyPeriodActivity) {
            item(key = "analytics_empty") {
                LucyEmptyStateCard(
                    title = "No data for this period yet",
                    message = "Record your first income or expense to unlock cash-flow charts and category breakdowns.",
                    expression = expression,
                    actionLabel = "Add first transaction",
                    onAction = onOpenAddTransaction,
                )
            }
        } else {
            item(key = "analytics_cashflow") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Text("Cash-flow rhythm", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Weekly totals",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Lucy2Card(contentPadding = PaddingValues(24.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            LegendDot(color = MaterialTheme.colorScheme.primary, label = "Income")
                            LegendDot(color = MaterialTheme.colorScheme.secondary, label = "Spend")
                        }
                        Spacer(Modifier.height(16.dp))
                        WeeklyCashflowChart(
                            buckets = snapshot.weeklyCashflow,
                            currency = snapshot.currency,
                            currencies = state.currencies,
                        )
                    }
                }
            }

            item(key = "analytics_categories") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Text("Spending by category", style = MaterialTheme.typography.titleLarge)
                        Text(
                            CurrencyFormatter.formatMinor(snapshot.totalExpenseMinor, snapshot.currency, state.currencies),
                            style = LucyMono.Small,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Lucy2Card(contentPadding = PaddingValues(24.dp)) {
                        if (snapshot.categorySlices.isEmpty() || snapshot.totalExpenseMinor <= 0L) {
                            Text(
                                "No expenses in ${snapshot.period.label.lowercase()} yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            val palette = LocalLucyTonalColors.current
                            val barColors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.secondary,
                                palette.brandMarigold,
                            )
                            snapshot.categorySlices.take(4).forEachIndexed { index, slice ->
                                if (index > 0) Spacer(Modifier.height(16.dp))
                                CategoryRow(
                                    name = slice.name,
                                    icon = slice.icon,
                                    shareBps = slice.shareBps,
                                    amountMinor = slice.totalMinor,
                                    currency = snapshot.currency,
                                    currencies = state.currencies,
                                    barColor = barColors[index % barColors.size],
                                    iconTint = barColors[index % barColors.size],
                                )
                            }
                        }
                    }
                }
            }

            item(key = "analytics_companion") {
                Lucy2Card(tonal = true, contentPadding = PaddingValues(16.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                        Surface(
                            shape = RoundedCornerShape(Lucy2.RadiusInput),
                            color = LocalLucyTonalColors.current.cardElevated,
                            modifier = Modifier.size(56.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                LucyCustomizedMascot(
                                    expression = brief?.expression ?: expression,
                                    themeId = state.themeId,
                                    size = 50.dp,
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "Lucy's summary",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    "• Recorded data",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = brief?.summaryFact ?: insightMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    if (brief != null) {
                        Spacer(Modifier.height(8.dp))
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

            if (snapshot.previousPeriodComparison != null || snapshot.spendingPatterns != null) {
                item(key = "analytics_trends") {
                    TrendsAndPatternsSection(
                        snapshot = snapshot,
                        currencies = state.currencies,
                        comparison = snapshot.previousPeriodComparison,
                        patterns = snapshot.spendingPatterns,
                    )
                }
            }
        }
    }
}

@Composable
private fun OverviewMetric(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    valueColor: Color,
    iconTint: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(Lucy2.RadiusTile),
        color = LocalLucyTonalColors.current.containerLow,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Lucy2Money(text = value, color = valueColor)
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun WeeklyCashflowChart(
    buckets: List<WeeklyCashflowBucket>,
    currency: String,
    currencies: List<CurrencyInfo>,
) {
    if (buckets.isEmpty()) {
        Text(
            "No weekly totals yet.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val maxMinor = buckets.maxOfOrNull { maxOf(it.incomeMinor, it.expenseMinor) }?.coerceAtLeast(1L) ?: 1L
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        buckets.forEach { bucket ->
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = (if (bucket.netMinor >= 0) "+" else "") + CurrencyFormatter.formatMinor(
                        bucket.netMinor,
                        currency,
                        currencies,
                    ),
                    style = LucyMono.Small,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Row(
                    modifier = Modifier.height(104.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Box(
                        modifier = Modifier
                            .width(14.dp)
                            .height(((bucket.incomeMinor.toFloat() / maxMinor) * 104f).dp.coerceAtLeast(3.dp))
                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                            .background(MaterialTheme.colorScheme.primary),
                    )
                    Box(
                        modifier = Modifier
                            .width(14.dp)
                            .height(((bucket.expenseMinor.toFloat() / maxMinor) * 104f).dp.coerceAtLeast(3.dp))
                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                            .background(MaterialTheme.colorScheme.secondary),
                    )
                }
                Text(
                    text = bucket.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CategoryRow(
    name: String,
    icon: String,
    shareBps: Int,
    amountMinor: Long,
    currency: String,
    currencies: List<CurrencyInfo>,
    barColor: Color,
    iconTint: Color,
) {
    val pct = BigDecimal.valueOf(shareBps.toLong()).movePointLeft(2).setScale(0, RoundingMode.HALF_UP)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = CircleShape, color = LocalLucyTonalColors.current.containerLow, modifier = Modifier.size(32.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(icon, style = MaterialTheme.typography.titleSmall)
                    }
                }
                Text(
                    name,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "$pct%",
                    style = LucyMono.Small,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    CurrencyFormatter.formatMinor(amountMinor, currency, currencies),
                    style = LucyMono.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        Lucy2ProgressBar(progress = shareBps / 10_000f, color = barColor, height = 8.dp)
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
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompanionStatementKindBadge(kind = CompanionStatementKind.ESTIMATE)
                    Text("Spending cadence", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
                val activeAvg = CurrencyFormatter.formatMinor(patterns.avgSpendPerActiveDayMinor, snapshot.currency, currencies)
                val weekdayFormatted = CurrencyFormatter.formatMinor(patterns.weekdayExpenseMinor, snapshot.currency, currencies)
                val weekendFormatted = CurrencyFormatter.formatMinor(patterns.weekendExpenseMinor, snapshot.currency, currencies)
                Text(
                    text = "$activeAvg / active spending day across ${patterns.activeExpenseDays} ${
                        if (patterns.activeExpenseDays == 1) "day" else "days"
                    } · Weekdays $weekdayFormatted vs Weekends $weekendFormatted",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                patterns.topRisingCategory?.let { rising ->
                    if (rising.deltaMinor > 0L) {
                        val deltaFormatted = CurrencyFormatter.formatMinor(rising.deltaMinor, snapshot.currency, currencies)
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
        val pct = BigDecimal.valueOf(bps.toLong()).movePointLeft(2).setScale(1, RoundingMode.HALF_UP).toPlainString()
        if (bps > 0) "+$pct%" else "$pct%"
    }
    LucyTonalContainer(
        modifier = modifier,
        shape = RoundedCornerShape(LucyDimens.TileRadius),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
            val pct = BigDecimal.valueOf(bps.toLong()).movePointLeft(2).setScale(1, RoundingMode.HALF_UP).toPlainString()
            if (bps > 0) "+$pct%" else "$pct%"
        }
    }
}

private fun greetingFor(hour: Int, name: String?): String = buildString {
    append(
        when (hour) {
            in 5..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            else -> "Good evening"
        },
    )
    val trimmed = name?.trim().orEmpty()
    if (trimmed.isNotEmpty()) append(", $trimmed")
}
