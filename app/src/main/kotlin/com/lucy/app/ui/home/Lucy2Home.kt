package com.lucy.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.TrendingDown
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lucy.app.MainUiState
import com.lucy.app.core.analytics.CompanionNavigationTarget
import com.lucy.app.core.analytics.DailyBarPoint
import com.lucy.app.core.analytics.LucyExpression
import com.lucy.app.core.money.CurrencyFormatter
import com.lucy.app.core.time.IsoDateValidator
import com.lucy.app.data.local.CategoryEntity
import com.lucy.app.data.local.TransactionEntity
import com.lucy.app.data.repository.GoalWithSummary
import com.lucy.app.ui.components.GoalStyleCatalog
import com.lucy.app.ui.components.Lucy2
import com.lucy.app.ui.components.Lucy2Card
import com.lucy.app.ui.components.Lucy2Money
import com.lucy.app.ui.components.Lucy2PrimaryButton
import com.lucy.app.ui.components.Lucy2ProgressBar
import com.lucy.app.ui.components.Lucy2SectionHeader
import com.lucy.app.ui.components.Lucy2StatusPill
import com.lucy.app.ui.components.Lucy2TextButton
import com.lucy.app.ui.components.Lucy2AppShellHeader
import com.lucy.app.ui.components.LucyCustomizedMascot
import com.lucy.app.ui.theme.LucyMono
import com.lucy.app.ui.theme.LocalDarkTheme
import com.lucy.app.ui.theme.LocalLucySemanticColors
import com.lucy.app.ui.theme.LocalLucyTonalColors
import com.lucy.app.ui.theme.LocalThemeSpec
import uniffi.lucy_core.GoalStatus
import java.text.SimpleDateFormat
import java.util.Locale

private data class HomeCallbacks(
    val onOpenGoalDetail: (String) -> Unit,
    val onOpenGoalsTab: () -> Unit,
    val onOpenTransactionsTab: () -> Unit,
    val onOpenAnalyticsTab: () -> Unit,
    val onOpenAddTransaction: () -> Unit,
    val onEditTransaction: (TransactionEntity) -> Unit,
    val onOpenCurrency: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onToggleTheme: () -> Unit,
    val onOpenThemes: () -> Unit,
)

@Composable
fun Lucy2HomeDashboard(
    state: MainUiState.Ready,
    onOpenGoalDetail: (String) -> Unit,
    onOpenGoalsTab: () -> Unit,
    onOpenTransactionsTab: () -> Unit,
    onOpenAnalyticsTab: () -> Unit,
    onOpenAddTransaction: () -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onOpenCurrency: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenThemes: () -> Unit,
    onEditDashboard: () -> Unit = {},
    feedbackMessage: String? = null,
    onDismissFeedback: () -> Unit = {},
    showCompanion: Boolean = true,
    visibleWidgets: Set<com.lucy.app.data.prefs.DashboardWidgetId> =
        com.lucy.app.data.prefs.DashboardWidgetId.entries.toSet(),
    onResetDashboard: () -> Unit = {},
) {
    val callbacks = remember(
        onOpenGoalDetail,
        onOpenGoalsTab,
        onOpenTransactionsTab,
        onOpenAnalyticsTab,
        onOpenAddTransaction,
        onEditTransaction,
        onOpenCurrency,
        onOpenSettings,
        onToggleTheme,
        onOpenThemes,
    ) {
        HomeCallbacks(
            onOpenGoalDetail = onOpenGoalDetail,
            onOpenGoalsTab = onOpenGoalsTab,
            onOpenTransactionsTab = onOpenTransactionsTab,
            onOpenAnalyticsTab = onOpenAnalyticsTab,
            onOpenAddTransaction = onOpenAddTransaction,
            onEditTransaction = onEditTransaction,
            onOpenCurrency = onOpenCurrency,
            onOpenSettings = onOpenSettings,
            onToggleTheme = onToggleTheme,
            onOpenThemes = onOpenThemes,
        )
    }

    Box(modifier = Modifier.fillMaxSize().testTag("home_dashboard_view")) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val expanded = maxWidth >= 720.dp
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("home_dashboard_list"),
            contentPadding = PaddingValues(
                start = Lucy2.PageMargin,
                end = Lucy2.PageMargin,
                top = 24.dp,
                bottom = 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(Lucy2.SectionGap),
        ) {
            item(key = "lucy2_home_header") {
                Lucy2HomeHeader(state = state, callbacks = callbacks, onEditDashboard = onEditDashboard)
            }
            if (!feedbackMessage.isNullOrBlank()) {
                item(key = "lucy2_home_feedback") {
                    Lucy2Card(
                        modifier = Modifier.testTag("dashboard_feedback_banner"),
                        tonal = true,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = feedbackMessage,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            Lucy2TextButton(
                                label = "Dismiss",
                                onClick = onDismissFeedback,
                                modifier = Modifier.testTag("dashboard_dismiss_feedback_button"),
                            )
                        }
                    }
                }
            }

            val widgets = buildList<@Composable () -> Unit> {
                if (visibleWidgets.any {
                        it in setOf(
                            com.lucy.app.data.prefs.DashboardWidgetId.ACCOUNT_BALANCE,
                            com.lucy.app.data.prefs.DashboardWidgetId.INCOME_OVERVIEW,
                            com.lucy.app.data.prefs.DashboardWidgetId.EXPENSE_OVERVIEW,
                            com.lucy.app.data.prefs.DashboardWidgetId.SPENDING_CATEGORIES,
                        )
                    }
                ) {
                    add { Lucy2BalanceCard(state = state, visibleWidgets = visibleWidgets) }
                }
                if (visibleWidgets.contains(com.lucy.app.data.prefs.DashboardWidgetId.QUICK_ACTIONS)) {
                    add {
                        Lucy2QuickActions(
                            onAddTransaction = callbacks.onOpenAddTransaction,
                            onOpenGoals = callbacks.onOpenGoalsTab,
                            onOpenThemes = callbacks.onOpenThemes,
                            onOpenAnalytics = callbacks.onOpenAnalyticsTab,
                        )
                    }
                }
                if (showCompanion) {
                    add { Lucy2CompanionInsightCard(state = state, callbacks = callbacks) }
                }
                if (visibleWidgets.contains(com.lucy.app.data.prefs.DashboardWidgetId.SAVINGS_GOALS)) {
                    add { Lucy2ActiveGoalSnapshot(state = state, callbacks = callbacks) }
                }
                if (visibleWidgets.contains(com.lucy.app.data.prefs.DashboardWidgetId.SPENDING_CATEGORIES)) {
                    add { Lucy2SpendingCategories(state = state) }
                }
                if (visibleWidgets.contains(com.lucy.app.data.prefs.DashboardWidgetId.FINANCIAL_ACTIVITY)) {
                    add { Lucy2FinancialActivity(state = state) }
                }
                if (visibleWidgets.contains(com.lucy.app.data.prefs.DashboardWidgetId.RECENT_TRANSACTIONS)) {
                    add { Lucy2RecentActivity(state = state, callbacks = callbacks) }
                }
            }

            widgets.chunked(if (expanded) 2 else 1).forEachIndexed { index, rowWidgets ->
                item(key = "lucy2_home_widget_row_$index") {
                    if (rowWidgets.size == 2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            rowWidgets.forEach { widget ->
                                Box(modifier = Modifier.weight(1f)) { widget() }
                            }
                        }
                    } else {
                        rowWidgets.forEach { widget -> widget() }
                    }
                }
            }

            if (visibleWidgets.isEmpty()) {
                item(key = "lucy2_home_empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_empty_state")
                            .padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Your dashboard is empty",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Add widgets from Customize, or restore the default arrangement.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Lucy2PrimaryButton(
                            label = "Restore Default",
                            onClick = onResetDashboard,
                            modifier = Modifier.testTag("dashboard_empty_reset_button"),
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun Lucy2HomeHeader(
    state: MainUiState.Ready,
    callbacks: HomeCallbacks,
    onEditDashboard: () -> Unit = {},
) {
    val displayName = state.profile?.displayName?.trim().orEmpty()
    val greeting = state.companionBrief?.greeting
        ?: buildString {
            append(
                when (state.hourOfDay) {
                    in 5..11 -> "Good morning"
                    in 12..17 -> "Good afternoon"
                    else -> "Good evening"
                },
            )
            if (displayName.isNotEmpty()) append(", $displayName")
        }
    Lucy2AppShellHeader(
        greeting = greeting,
        level = state.levelInfo?.level?.toInt() ?: 1,
        coins = state.totalCoins,
        currency = state.activeCurrency,
        expression = state.companionBrief?.expression ?: LucyExpression.HAPPY,
        onProfileClick = callbacks.onOpenSettings,
        onCurrencyClick = callbacks.onOpenCurrency,
        onToggleTheme = callbacks.onToggleTheme,
        onEditDashboard = onEditDashboard,
        modifier = Modifier.testTag("home_shell_header"),
    )
}

@Composable
private fun Lucy2BalanceCard(
    state: MainUiState.Ready,
    visibleWidgets: Set<com.lucy.app.data.prefs.DashboardWidgetId>,
) {
    val palette = LocalLucyTonalColors.current
    val semantic = LocalLucySemanticColors.current
    val overview = state.financialOverview
    val analytics = state.dashboardAnalytics
    val balanceMinor = overview?.spendableBalanceMinor ?: state.currencyTotals.netMinor
    val incomeMinor = overview?.totalIncomeMinor ?: analytics?.totalIncomeMinor ?: state.currencyTotals.incomeMinor
    val expenseMinor = overview?.totalExpenseMinor ?: analytics?.totalExpenseMinor ?: state.currencyTotals.expenseMinor
    val currencies = state.supportedCurrencies
    val monthLabel = monthLabel(state.todayIsoDate)

    Lucy2Card(
        modifier = Modifier.testTag("dashboard_widget_account_balance"),
        contentPadding = PaddingValues(24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Available balance",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Lucy2Money(
                    text = CurrencyFormatter.formatMinor(balanceMinor, state.activeCurrency, currencies),
                    large = true,
                )
            }
            Lucy2StatusPill(
                text = monthLabel,
                containerColor = palette.containerLow,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BalanceMetric(
                label = "Income",
                value = "+${CurrencyFormatter.formatMinor(incomeMinor, state.activeCurrency, currencies)}",
                valueColor = semantic.income,
                icon = Icons.Outlined.TrendingUp,
                iconTint = semantic.income,
                detail = "Savings rate: ${
                    if (incomeMinor > 0L) ((incomeMinor - expenseMinor).coerceAtLeast(0L) * 100L / incomeMinor) else 0L
                }%",
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (visibleWidgets.contains(com.lucy.app.data.prefs.DashboardWidgetId.INCOME_OVERVIEW)) {
                            Modifier.testTag("dashboard_widget_income_overview")
                        } else {
                            Modifier
                        },
                    ),
            )
            BalanceMetric(
                label = "Spend",
                value = "-${CurrencyFormatter.formatMinor(kotlin.math.abs(expenseMinor), state.activeCurrency, currencies)}",
                valueColor = MaterialTheme.colorScheme.onSurface,
                icon = Icons.Outlined.TrendingDown,
                iconTint = MaterialTheme.colorScheme.secondary,
                detail = "Avg daily: ${CurrencyFormatter.formatMinor(expenseMinor / 30L, state.activeCurrency, currencies)}",
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (visibleWidgets.contains(com.lucy.app.data.prefs.DashboardWidgetId.EXPENSE_OVERVIEW)) {
                            Modifier.testTag("dashboard_widget_expense_overview")
                        } else {
                            Modifier
                        },
                    ),
            )
        }

        Spacer(Modifier.height(12.dp))
        SpendingRhythm(
            series = analytics?.last7DaysSeries.orEmpty(),
            state = state,
            modifier = Modifier.testTag("dashboard_widget_spending_categories"),
        )
    }
}

@Composable
private fun BalanceMetric(
    label: String,
    value: String,
    valueColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    modifier: Modifier = Modifier,
    detail: String? = null,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(Lucy2.RadiusTile),
        color = LocalLucyTonalColors.current.containerLow,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Lucy2Money(text = value, color = valueColor)
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SpendingRhythm(
    series: List<DailyBarPoint>,
    state: MainUiState.Ready,
    modifier: Modifier = Modifier,
) {
    var selectedIndex by remember(series) { mutableIntStateOf(series.lastIndex.coerceAtLeast(0)) }
    val maxSpend = series.maxOfOrNull { it.expenseMinor }?.coerceAtLeast(1L) ?: 1L
    val selected = series.getOrNull(selectedIndex)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "7-day spending rhythm",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = selected?.let {
                    "${weekdayLetter(it.localDate)}: ${
                        CurrencyFormatter.formatMinor(it.expenseMinor, state.activeCurrency, state.supportedCurrencies)
                    }"
                } ?: "No activity yet",
                style = LucyMono.Small,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            if (series.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(LocalLucyTonalColors.current.containerHigh),
                )
            } else {
                series.forEachIndexed { index, point ->
                    val fraction = (point.expenseMinor.toFloat() / maxSpend.toFloat()).coerceIn(0.08f, 1f)
                    val isSelected = index == selectedIndex
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedIndex = index },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height((48 * fraction).dp.coerceAtLeast(10.dp))
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary
                                    else LocalLucyTonalColors.current.containerHigh,
                                ),
                        )
                        Text(
                            text = weekdayLetter(point.localDate),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Lucy2QuickActions(
    onAddTransaction: () -> Unit,
    onOpenGoals: () -> Unit,
    onOpenThemes: () -> Unit,
    onOpenAnalytics: () -> Unit,
) {
    val palette = LocalLucyTonalColors.current
    val actions = listOf(
        Triple("+ Entry", Icons.Filled.Add, onAddTransaction),
        Triple("Goals", Icons.Outlined.Flag, onOpenGoals),
        Triple("Themes", Icons.Outlined.Palette, onOpenThemes),
        Triple("Insights", Icons.Outlined.Insights, onOpenAnalytics),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_widget_quick_actions"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        actions.forEach { (label, icon, action) ->
            Button(
                onClick = action,
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp),
                shape = RoundedCornerShape(Lucy2.RadiusInput),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.cardElevated,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                contentPadding = PaddingValues(0.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.height(2.dp))
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Lucy2CompanionInsightCard(state: MainUiState.Ready, callbacks: HomeCallbacks) {
    var dismissed by rememberSaveable(state.profile?.id) { mutableStateOf(false) }
    val item = state.companionBrief?.items?.firstOrNull { it.actionLabel != null }
        ?: state.companionBrief?.items?.firstOrNull()
    val message = item?.message
        ?: state.companionBrief?.summaryFact
        ?: "Record your first income or expense and Lucy will explain the trends in plain language."
    val badge = item?.statementKind?.badgeLabel ?: "Recorded fact"

    if (dismissed) return

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_widget_lucy_companion"),
        shape = RoundedCornerShape(Lucy2.RadiusCard),
        color = LocalLucyTonalColors.current.containerLow,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(shape = CircleShape, color = LocalLucyTonalColors.current.cardElevated, modifier = Modifier.size(28.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            LucyCustomizedMascot(
                                expression = state.companionBrief?.expression ?: LucyExpression.THINKING,
                                themeId = LocalThemeSpec.current.id,
                                size = 24.dp,
                            )
                        }
                    }
                    Text(
                        text = "Lucy's check-in",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Lucy2StatusPill(
                    text = badge,
                    containerColor = LocalLucyTonalColors.current.cardElevated,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (item?.actionLabel != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Lucy2PrimaryButton(
                        label = item.actionLabel,
                        onClick = {
                            when (val target = item.actionTarget) {
                                CompanionNavigationTarget.OpenAnalytics -> callbacks.onOpenAnalyticsTab()
                                CompanionNavigationTarget.OpenGoals -> callbacks.onOpenGoalsTab()
                                is CompanionNavigationTarget.OpenGoalDetail -> callbacks.onOpenGoalDetail(target.goalId)
                                CompanionNavigationTarget.OpenTransactions -> callbacks.onOpenTransactionsTab()
                                CompanionNavigationTarget.OpenAddTransaction -> callbacks.onOpenAddTransaction()
                                null -> callbacks.onOpenAnalyticsTab()
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    Lucy2TextButton(
                        label = "Not now",
                        onClick = { dismissed = true },
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun Lucy2ActiveGoalSnapshot(state: MainUiState.Ready, callbacks: HomeCallbacks) {
    val activeGoal = state.goals.firstOrNull { it.summary.status == GoalStatus.ACTIVE }
    val otherCurrencyActive = state.goals.count {
        it.summary.status == GoalStatus.ACTIVE && it.goal.currency != state.activeCurrency
    }
    val completedGoals = state.goals.count { it.summary.status == GoalStatus.COMPLETED }
    Column(
        modifier = Modifier.testTag("dashboard_widget_savings_goals"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Total Saved (Active Goals)",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (otherCurrencyActive > 0 || completedGoals > 0) {
            Text(
                text = "${if (otherCurrencyActive == 1) "1 active goal" else "$otherCurrencyActive active goals"} in other currencies · $completedGoals completed",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Lucy2SectionHeader(
            title = "Active goal",
            actionLabel = "All goals",
            onAction = callbacks.onOpenGoalsTab,
        )
        if (activeGoal == null) {
            Lucy2Card(contentPadding = PaddingValues(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Outlined.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("No active goal yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Set a target and Lucy will track every contribution.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Lucy2PrimaryButton(label = "Create a goal", onClick = callbacks.onOpenGoalsTab)
            }
        } else {
            GoalSnapshotCard(goal = activeGoal, state = state, onClick = { callbacks.onOpenGoalDetail(activeGoal.goal.id) })
        }
    }
}

@Composable
private fun GoalSnapshotCard(goal: GoalWithSummary, state: MainUiState.Ready, onClick: () -> Unit) {
    val icon = GoalStyleCatalog.iconFor(goal.goal.icon).icon
    val currencies = state.supportedCurrencies
    val progress = (goal.summary.progressBps.toFloat() / 10_000f).coerceIn(0f, 1f)
    Lucy2Card(
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag("home_active_goal_card"),
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(Lucy2.RadiusTile),
                    color = LocalLucyTonalColors.current.containerLow,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = goal.goal.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = goal.goal.deadlineDate?.let { "Target: ${shortDate(it)}" } ?: "No target date",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Lucy2StatusPill(
                text = "On track",
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Lucy2Money(
                text = CurrencyFormatter.formatMinor(goal.summary.balanceMinor, goal.goal.currency, currencies),
            )
            Text(
                text = "${goal.summary.progressPercent}% of ${
                    CurrencyFormatter.formatMinor(goal.goal.targetMinor, goal.goal.currency, currencies)
                }",
                style = LucyMono.Small,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(8.dp))
        Lucy2ProgressBar(progress = progress, height = 10.dp)
    }
}

@Composable
private fun Lucy2SpendingCategories(state: MainUiState.Ready) {
    val categories = remember(state.categories) { state.categories.associateBy { it.id } }
    val totals = remember(state.recentTransactions) {
        state.recentTransactions
            .filter { it.kind == "expense" }
            .groupBy { it.categoryId }
            .mapValues { (_, rows) -> rows.sumOf { it.amountMinor } }
            .toList()
            .sortedByDescending { it.second }
    }
    val grandTotal = totals.sumOf { it.second }.coerceAtLeast(1L)
    Column(
        modifier = Modifier.testTag("dashboard_widget_spending_categories"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Lucy2SectionHeader(title = "Spending Categories")
        Lucy2Card(contentPadding = PaddingValues(16.dp)) {
            if (totals.isEmpty()) {
                Text(
                    "No spending recorded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                totals.take(4).forEachIndexed { index, (categoryId, totalMinor) ->
                    if (index > 0) Spacer(Modifier.height(10.dp))
                    val share = totalMinor * 1000L / grandTotal
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = categories[categoryId]?.name ?: "Uncategorised",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = "%.1f%%".format(share / 10.0),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Lucy2ProgressBar(progress = share / 1000f)
                }
            }
        }
    }
}

@Composable
private fun Lucy2FinancialActivity(state: MainUiState.Ready) {
    val series = state.dashboardAnalytics?.last7DaysSeries.orEmpty()
    Column(
        modifier = Modifier.testTag("dashboard_widget_financial_activity"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Lucy2SectionHeader(title = "7-Day Cashflow")
        if (series.isNotEmpty()) {
            SpendingRhythm(series = series, state = state)
        }
        Lucy2SectionHeader(title = "Recent Goal Activity")
        Lucy2Card(contentPadding = PaddingValues(16.dp)) {
            val entries = state.recentGoalEntries.take(3)
            if (entries.isEmpty()) {
                Text(
                    "No goal activity yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                entries.forEachIndexed { index, item ->
                    if (index > 0) Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(item.goalName, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = CurrencyFormatter.formatMinor(item.entry.amountMinor, state.activeCurrency, state.supportedCurrencies),
                            style = MaterialTheme.typography.labelMedium,
                            color = LocalLucySemanticColors.current.income,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Lucy2RecentActivity(state: MainUiState.Ready, callbacks: HomeCallbacks) {
    val categories = remember(state.categories) { state.categories.associateBy { it.id } }
    val rows = state.recentTransactions.take(3)
    Column(
        modifier = Modifier.testTag("dashboard_widget_financial_activity"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(modifier = Modifier.testTag("dashboard_widget_recent_transactions")) {
        Lucy2SectionHeader(
            title = "Recent Transactions (${state.transactionCount})",
            actionLabel = "See all",
            onAction = callbacks.onOpenTransactionsTab,
            actionModifier = Modifier.testTag("home_recent_see_all"),
        )
        Lucy2Card(contentPadding = PaddingValues(8.dp)) {
            if (rows.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("No transactions yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Add your first income or expense to start your ledger.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Lucy2PrimaryButton(label = "Add transaction", onClick = callbacks.onOpenAddTransaction)
                }
            } else {
                rows.forEachIndexed { index, transaction ->
                    if (index > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .padding(horizontal = 8.dp)
                                .background(LocalLucyTonalColors.current.hairline.copy(alpha = 0.4f)),
                        )
                    }
                    TransactionRow(
                        transaction = transaction,
                        category = transaction.categoryId?.let(categories::get),
                        state = state,
                        onClick = { callbacks.onEditTransaction(transaction) },
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun TransactionRow(
    transaction: TransactionEntity,
    category: CategoryEntity?,
    state: MainUiState.Ready,
    onClick: () -> Unit,
) {
    val isIncome = transaction.kind.equals("income", ignoreCase = true)
    val semantic = LocalLucySemanticColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Lucy2.RadiusTile))
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(Lucy2.RadiusTile),
            color = if (isIncome) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            else LocalLucyTonalColors.current.containerLow,
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (isIncome) {
                    Icon(Icons.Outlined.Payments, contentDescription = null, tint = semantic.income, modifier = Modifier.size(20.dp))
                } else {
                    Text(text = category?.icon ?: "•", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = transaction.description.ifBlank { category?.name ?: "Transaction" },
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${category?.name ?: if (isIncome) "Income" else "Spend"} • ${relativeDate(transaction.localDate, state.todayIsoDate)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = (if (isIncome) "+" else "-") + CurrencyFormatter.formatMinor(
                kotlin.math.abs(transaction.amountMinor),
                transaction.currency,
                state.supportedCurrencies,
            ),
            style = LucyMono.Medium,
            color = if (isIncome) semantic.income else MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun monthLabel(isoDate: String): String = runCatching {
    val normalized = IsoDateValidator.normalizeAndValidate(isoDate) ?: return@runCatching "This month"
    val month = normalized.substring(5, 7).toInt()
    val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
    cal.clear()
    cal.set(2000, month - 1, 1, 12, 0, 0)
    SimpleDateFormat("MMMM", Locale.getDefault()).format(cal.time)
}.getOrDefault("This month")

private fun shortDate(isoDate: String): String = runCatching {
    val normalized = IsoDateValidator.normalizeAndValidate(isoDate) ?: return@runCatching isoDate
    val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
    cal.clear()
    cal.set(
        normalized.substring(0, 4).toInt(),
        normalized.substring(5, 7).toInt() - 1,
        normalized.substring(8, 10).toInt(),
        12,
        0,
        0,
    )
    SimpleDateFormat("MMM d", Locale.getDefault()).format(cal.time)
}.getOrDefault(isoDate)

private fun weekdayLetter(isoDate: String): String = runCatching {
    val normalized = IsoDateValidator.normalizeAndValidate(isoDate) ?: return@runCatching "?"
    val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
    cal.clear()
    cal.set(
        normalized.substring(0, 4).toInt(),
        normalized.substring(5, 7).toInt() - 1,
        normalized.substring(8, 10).toInt(),
        12,
        0,
        0,
    )
    SimpleDateFormat("EEEEE", Locale.getDefault()).format(cal.time)
}.getOrDefault("?")

private fun relativeDate(isoDate: String, todayIso: String): String {
    if (isoDate == todayIso) return "Today"
    val yesterday = IsoDateValidator.shiftIsoDate(todayIso, -1)
    if (isoDate == yesterday) return "Yesterday"
    return shortDate(isoDate)
}
