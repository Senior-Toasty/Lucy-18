package com.lucy.app.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lucy.app.MainUiState
import com.lucy.app.RecentGoalActivityItem
import com.lucy.app.core.analytics.AnalyticsSnapshot
import com.lucy.app.core.analytics.CompanionNavigationTarget
import com.lucy.app.core.analytics.GoalDeadlineUrgency
import com.lucy.app.core.analytics.GoalOrganizer
import com.lucy.app.core.analytics.LucyDashboardAdvisor
import com.lucy.app.core.analytics.SavingsRateBand
import com.lucy.app.core.money.CurrencyFormatter
import com.lucy.app.core.time.DateLabelFormatter
import com.lucy.app.data.local.CategoryEntity
import com.lucy.app.data.local.TransactionEntity
import com.lucy.app.data.prefs.DashboardWidgetId
import com.lucy.app.data.prefs.DashboardWidgetPlacement
import com.lucy.app.data.prefs.DashboardWidgetSize
import com.lucy.app.data.prefs.DashboardWidgetStyle
import com.lucy.app.data.repository.GoalWithSummary
import com.lucy.app.ui.components.CategoryDonutChart
import com.lucy.app.ui.components.CircularProgressRing
import com.lucy.app.ui.components.CoinBalanceChip
import com.lucy.app.ui.components.DailyCashflowBarChart
import com.lucy.app.ui.components.FinancialCompanionBriefDetails
import com.lucy.app.ui.components.GoalStyleCatalog
import com.lucy.app.ui.components.LucyAnimatedProgressBar
import com.lucy.app.ui.components.LucyCompanionPanel
import com.lucy.app.ui.components.LucyDimens
import com.lucy.app.ui.components.LucyGroupedSection
import com.lucy.app.ui.components.LucyHairlineDivider
import com.lucy.app.ui.components.LucyHeroSurface
import com.lucy.app.ui.components.LucyMetricTile
import com.lucy.app.ui.components.LucySectionHeader
import com.lucy.app.ui.components.LucyStatusTag
import com.lucy.app.ui.components.StreakFlameBadge
import com.lucy.app.ui.components.XpProgressCard
import com.lucy.app.ui.components.formatWholeNumber
import com.lucy.app.ui.theme.LocalDarkTheme
import com.lucy.app.ui.theme.LocalLucySemanticColors
import com.lucy.app.ui.theme.LocalLucyTonalColors
import com.lucy.app.ui.theme.LocalThemeSpec
import com.lucy.app.ui.theme.tabular
import uniffi.lucy_core.CurrencyInfo
import uniffi.lucy_core.GoalStatus
import java.math.BigDecimal
import java.math.RoundingMode

data class DashboardWidgetCallbacks(
    val onOpenGoalDetail: (String) -> Unit,
    val onOpenGoalsTab: () -> Unit,
    val onOpenTransactionsTab: () -> Unit,
    val onOpenAnalyticsTab: () -> Unit,
    val onOpenRewardsTab: () -> Unit,
    val onOpenDailyClaim: () -> Unit,
    val onOpenAddTransaction: () -> Unit,
    val onEditTransaction: (TransactionEntity) -> Unit,
    val onOpenThemes: () -> Unit,
)

fun DashboardWidgetId.icon(): ImageVector = when (this) {
    DashboardWidgetId.LUCY_COMPANION -> Icons.Outlined.Face
    DashboardWidgetId.QUICK_ACTIONS -> Icons.Outlined.Bolt
    DashboardWidgetId.GAMIFICATION_PROGRESS -> Icons.Outlined.EmojiEvents
    DashboardWidgetId.SAVINGS_GOALS -> Icons.Outlined.Flag
    DashboardWidgetId.ACCOUNT_BALANCE -> Icons.Outlined.AccountBalanceWallet
    DashboardWidgetId.INCOME_OVERVIEW -> Icons.AutoMirrored.Outlined.TrendingUp
    DashboardWidgetId.EXPENSE_OVERVIEW -> Icons.AutoMirrored.Outlined.TrendingDown
    DashboardWidgetId.SPENDING_CATEGORIES -> Icons.Outlined.PieChart
    DashboardWidgetId.FINANCIAL_ACTIVITY -> Icons.Outlined.BarChart
    DashboardWidgetId.RECENT_TRANSACTIONS -> Icons.AutoMirrored.Outlined.ReceiptLong
}

@Composable
fun DashboardWidgetContent(
    placement: DashboardWidgetPlacement,
    state: MainUiState.Ready,
    callbacks: DashboardWidgetCallbacks,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_widget_${placement.id.storageKey}"),
    ) {
        when (placement.id) {
            DashboardWidgetId.LUCY_COMPANION -> LucyCompanionWidget(placement, state, callbacks)
            DashboardWidgetId.QUICK_ACTIONS -> QuickActionsWidget(placement, callbacks)
            DashboardWidgetId.GAMIFICATION_PROGRESS -> GamificationProgressWidget(placement, state, callbacks)
            DashboardWidgetId.SAVINGS_GOALS -> SavingsGoalsWidget(placement, state, callbacks)
            DashboardWidgetId.ACCOUNT_BALANCE -> AccountBalanceWidget(placement, state, callbacks)
            DashboardWidgetId.INCOME_OVERVIEW -> IncomeOverviewWidget(placement, state, callbacks)
            DashboardWidgetId.EXPENSE_OVERVIEW -> ExpenseOverviewWidget(placement, state, callbacks)
            DashboardWidgetId.SPENDING_CATEGORIES -> SpendingCategoriesWidget(placement, state, callbacks)
            DashboardWidgetId.FINANCIAL_ACTIVITY -> FinancialActivityWidget(placement, state, callbacks)
            DashboardWidgetId.RECENT_TRANSACTIONS -> RecentTransactionsWidget(placement, state, callbacks)
        }
    }
}

@Composable
private fun LucyCompanionWidget(
    placement: DashboardWidgetPlacement,
    state: MainUiState.Ready,
    callbacks: DashboardWidgetCallbacks,
) {
    val displayName = state.profile?.displayName?.takeIf { it.isNotBlank() }
        ?: state.preferences.preferredName.takeIf { it.isNotBlank() }
        ?: "Friend"
    val effectiveStreak = state.streakEvaluation?.effectiveCurrentStreak?.toInt() ?: 0
    val brief = state.companionBrief
    val advisorInsight = remember(
        state.hourOfDay,
        displayName,
        state.currencyTotals,
        state.goals,
        state.overallSavings,
        effectiveStreak,
    ) {
        LucyDashboardAdvisor.advise(
            hourOfDay = state.hourOfDay,
            displayName = displayName,
            totals = state.currencyTotals,
            goals = state.goals,
            overallSavings = state.overallSavings,
            effectiveStreak = effectiveStreak,
        )
    }
    val timePeriodLabel = remember(state.hourOfDay, state.timezoneId) {
        LucyDashboardAdvisor.timePeriodSubheading(
            hourOfDay = state.hourOfDay,
            timezoneId = state.timezoneId,
        )
    }
    val dateLabel = remember(state.todayIsoDate) {
        DateLabelFormatter.formatReadableDate(state.todayIsoDate)
    }
    val resolvedGreeting = brief?.greeting ?: advisorInsight.greeting
    val resolvedExpression = brief?.expression ?: advisorInsight.expression
    val resolvedSummary = brief?.summaryFact ?: advisorInsight.message
    val resolvedHeadline = brief?.headline

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (placement.size != DashboardWidgetSize.COMPACT) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = timePeriodLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                )
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }

        if (placement.style == DashboardWidgetStyle.COMPACT_STRIP || placement.size == DashboardWidgetSize.COMPACT) {
            LucyGroupedSection(contentPadding = PaddingValues(LucyDimens.CardPadding)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = resolvedGreeting,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                        )
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        text = resolvedHeadline ?: resolvedSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (placement.size == DashboardWidgetSize.COMPACT) 2 else 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else {
            LucyCompanionPanel(
                title = resolvedGreeting,
                message = resolvedHeadline?.let { "$it · $resolvedSummary" } ?: advisorInsight.message,
                expression = resolvedExpression,
                themeId = LocalThemeSpec.current.id,
            )
            if (brief != null) {
                FinancialCompanionBriefDetails(
                    brief = brief,
                    maxItems = 3,
                    onAction = { target ->
                        when (target) {
                            CompanionNavigationTarget.OpenAnalytics -> callbacks.onOpenAnalyticsTab()
                            CompanionNavigationTarget.OpenGoals -> callbacks.onOpenGoalsTab()
                            is CompanionNavigationTarget.OpenGoalDetail -> callbacks.onOpenGoalDetail(target.goalId)
                            CompanionNavigationTarget.OpenTransactions -> callbacks.onOpenTransactionsTab()
                            CompanionNavigationTarget.OpenAddTransaction -> callbacks.onOpenAddTransaction()
                        }
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickActionsWidget(
    placement: DashboardWidgetPlacement,
    callbacks: DashboardWidgetCallbacks,
) {
    val actions = remember(callbacks) {
        listOf(
            Triple("+ Entry", "Log income or expense", callbacks.onOpenAddTransaction),
            Triple("Goals", "Manage savings targets", callbacks.onOpenGoalsTab),
            Triple("Themes", "Personalize look", callbacks.onOpenThemes),
            Triple("Insights", "Charts & cashflow", callbacks.onOpenAnalyticsTab),
        )
    }
    val actionPairs = remember(actions) { listOf(actions.take(2), actions.drop(2)) }

    if (placement.size == DashboardWidgetSize.MEDIUM) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            actionPairs.forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    pair.forEach { (label, subtitle, action) ->
                        val isPrimary = label == "+ Entry"
                        if (placement.style == DashboardWidgetStyle.CARDS) {
                            LucyGroupedSection(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 56.dp)
                                    .clip(RoundedCornerShape(LucyDimens.SectionRadius))
                                    .clickable(onClick = action),
                                containerColor = if (isPrimary) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                } else {
                                    null
                                },
                                contentPadding = PaddingValues(12.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isPrimary) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        } else {
                            if (isPrimary) {
                                FilledTonalButton(
                                    onClick = action,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp),
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            } else {
                                OutlinedButton(
                                    onClick = action,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp),
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    } else if (placement.style == DashboardWidgetStyle.CARDS) {
        val tonal = LocalLucyTonalColors.current
        val isDark = LocalDarkTheme.current
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            actions.forEach { (label, _, action) ->
                val isPrimary = label == "+ Entry"
                Surface(
                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                    color = if (isPrimary) {
                        MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.24f else 0.14f)
                    } else {
                        tonal.cardElevated
                    },
                    shadowElevation = if (isDark || isPrimary) 0.dp else 2.dp,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(LucyDimens.InputRadius))
                        .clickable(onClick = action),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (label == "Themes") {
                            Icon(
                                imageVector = Icons.Outlined.Palette,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    } else {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val useTwoRows = maxWidth < 360.dp
            if (useTwoRows) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(actions.take(2), actions.drop(2)).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            pair.forEach { (label, _, action) ->
                                if (label == "+ Entry") {
                                    FilledTonalButton(
                                        onClick = action,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp),
                                    ) {
                                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = action,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp),
                                    ) {
                                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = callbacks.onOpenAddTransaction,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text("+ Entry", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = callbacks.onOpenGoalsTab,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text("Goals", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = callbacks.onOpenThemes,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text("Themes", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = callbacks.onOpenAnalyticsTab,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text("Insights", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GamificationProgressWidget(
    placement: DashboardWidgetPlacement,
    state: MainUiState.Ready,
    callbacks: DashboardWidgetCallbacks,
) {
    val streakEval = state.streakEvaluation
    val semantic = LocalLucySemanticColors.current

    if (placement.style == DashboardWidgetStyle.COMPACT_STRIP || placement.size == DashboardWidgetSize.COMPACT) {
        LucyGroupedSection(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(LucyDimens.SectionRadius))
                .clickable(onClick = callbacks.onOpenRewardsTab),
            contentPadding = PaddingValues(LucyDimens.CardPadding),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StreakFlameBadge(
                        streakDays = streakEval?.effectiveCurrentStreak?.toInt() ?: 0,
                        freezeAvailable = streakEval?.effectiveFreezeAvailable ?: true,
                        freezeRefillsOn = streakEval?.freezeRefillsOn,
                        showFreezeStatus = placement.size == DashboardWidgetSize.EXPANDED,
                    )
                    CoinBalanceChip(coins = state.totalCoins)
                }

                state.levelInfo?.let { info ->
                    val progress = (info.progressBps.toInt().coerceIn(0, 10_000)) / 10_000f
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Lv. ${info.level} · ${info.title}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        LucyStatusTag(
                            text = "${formatWholeNumber(info.totalXp)} XP",
                            containerColor = semantic.xp.copy(alpha = 0.14f),
                            contentColor = semantic.xp,
                        )
                    }
                    LucyAnimatedProgressBar(
                        progress = progress,
                        color = semantic.xp,
                        trackColor = semantic.xp.copy(alpha = 0.16f),
                        height = 6.dp,
                    )
                    if (placement.size == DashboardWidgetSize.EXPANDED) {
                        val longest = streakEval?.longestStreak?.toInt() ?: 0
                        Text(
                            text = if (info.isMaxLevel) {
                                "Max level reached · Longest streak: $longest days"
                            } else {
                                "${formatWholeNumber(info.xpInLevel)} / ${formatWholeNumber(info.xpForNextLevel)} XP to Lv. ${info.level + 1u} · Longest streak: $longest d"
                            },
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (streakEval != null && streakEval.canClaimToday) {
                    val previewCoins = streakEval.previewCoins + streakEval.previewMilestoneCoins
                    val previewXp = streakEval.previewXp + streakEval.previewMilestoneXp
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Daily Check-In Ready (+${formatWholeNumber(previewCoins)}c · +${formatWholeNumber(previewXp)} XP)",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                        )
                        FilledTonalButton(
                            onClick = callbacks.onOpenDailyClaim,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Claim")
                        }
                    }
                }

                val missionSummary = state.featuredMissionSummary
                if (!missionSummary.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 32.dp)
                            .clickable(onClick = callbacks.onOpenRewardsTab),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = missionSummary,
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = if (state.claimableMissionsCount > 0) {
                                semantic.income
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontWeight = if (state.claimableMissionsCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (state.claimableMissionsCount > 0) {
                            LucyStatusTag(
                                text = "Rewards",
                                containerColor = semantic.income.copy(alpha = 0.16f),
                                contentColor = semantic.income,
                            )
                        }
                    }
                }
            }
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StreakFlameBadge(
                streakDays = streakEval?.effectiveCurrentStreak?.toInt() ?: 0,
                freezeAvailable = streakEval?.effectiveFreezeAvailable ?: true,
                freezeRefillsOn = streakEval?.freezeRefillsOn,
                showFreezeStatus = placement.size == DashboardWidgetSize.EXPANDED,
                modifier = Modifier.clickable(onClick = callbacks.onOpenRewardsTab),
            )
            CoinBalanceChip(
                coins = state.totalCoins,
                modifier = Modifier.clickable(onClick = callbacks.onOpenRewardsTab),
            )
        }
        state.levelInfo?.let { info ->
            XpProgressCard(
                levelInfo = info,
                compact = placement.size != DashboardWidgetSize.EXPANDED,
                modifier = Modifier.clickable(onClick = callbacks.onOpenRewardsTab),
            )
        }
        if (placement.size == DashboardWidgetSize.EXPANDED && streakEval != null) {
            Text(
                text = "Longest streak: ${streakEval.longestStreak} days · Total XP: ${formatWholeNumber(state.totalXp)}",
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (streakEval != null && streakEval.canClaimToday) {
            val previewCoins = streakEval.previewCoins + streakEval.previewMilestoneCoins
            val previewXp = streakEval.previewXp + streakEval.previewMilestoneXp
            LucyGroupedSection(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                contentPadding = PaddingValues(LucyDimens.CardPadding),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Daily Check-In Ready",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Day ${streakEval.previewStreakDay}: +${formatWholeNumber(previewCoins)} coins · +${formatWholeNumber(previewXp)} XP",
                            style = MaterialTheme.typography.bodyMedium.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = callbacks.onOpenDailyClaim,
                        shape = RoundedCornerShape(LucyDimens.InputRadius),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Claim")
                    }
                }
            }
        }
        val missionSummary = state.featuredMissionSummary
        if (!missionSummary.isNullOrBlank()) {
            LucyGroupedSection(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(LucyDimens.SectionRadius))
                    .clickable(onClick = callbacks.onOpenRewardsTab),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 36.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = missionSummary,
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        fontWeight = if (state.claimableMissionsCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (state.claimableMissionsCount > 0) {
                            semantic.income
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                    )
                    LucyStatusTag(
                        text = if (state.claimableMissionsCount > 0) "Claim" else "Missions",
                        containerColor = if (state.claimableMissionsCount > 0) {
                            semantic.income.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        contentColor = if (state.claimableMissionsCount > 0) {
                            semantic.income
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SavingsGoalsWidget(
    placement: DashboardWidgetPlacement,
    state: MainUiState.Ready,
    callbacks: DashboardWidgetCallbacks,
) {
    val semantic = LocalLucySemanticColors.current
    val savings = state.overallSavings
    val activeGoals = remember(state.goals) { state.goals.filter { it.summary.status == GoalStatus.ACTIVE } }
    val showCards = placement.style == DashboardWidgetStyle.CARDS

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val heroContent: @Composable () -> Unit = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Total Saved (Active Goals)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (showCards && savings != null && savings.totalTargetActiveMinor > 0L) {
                    LucyStatusTag(
                        text = "${savings.overallProgressBps.toInt() / 100}%",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                TextButton(
                    onClick = callbacks.onOpenGoalsTab,
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("All Goals")
                }
            }

            if (savings != null) {
                val savedFormatted = CurrencyFormatter.formatMinor(
                    savings.totalSavedActiveMinor,
                    savings.currency,
                    state.supportedCurrencies,
                )
                val targetFormatted = CurrencyFormatter.formatMinor(
                    savings.totalTargetActiveMinor,
                    savings.currency,
                    state.supportedCurrencies,
                )
                Text(
                    text = savedFormatted,
                    style = MaterialTheme.typography.headlineMedium.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                val progressFraction = (savings.overallProgressBps.toInt().coerceIn(0, 10_000)) / 10_000f
                LucyAnimatedProgressBar(
                    progress = progressFraction,
                    color = semantic.income,
                    trackColor = semantic.income.copy(alpha = 0.16f),
                )
                Text(
                    text = when {
                        savings.totalTargetActiveMinor > 0L ->
                            "$savedFormatted of $targetFormatted · ${savings.activeGoalsCount} active · ${savings.completedGoalsCount} completed"
                        activeGoals.isNotEmpty() -> {
                            val goalWord = if (activeGoals.size == 1) "goal" else "goals"
                            "${activeGoals.size} active $goalWord in other currencies · ${savings.completedGoalsCount} completed"
                        }
                        else -> "No active goals yet. Create a goal to track your savings."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (placement.size == DashboardWidgetSize.EXPANDED && savings.totalSavedArchivedMinor > 0L) {
                    val archivedFormatted = CurrencyFormatter.formatMinor(
                        savings.totalSavedArchivedMinor,
                        savings.currency,
                        state.supportedCurrencies,
                    )
                    Text(
                        text = "Archived goals hold $archivedFormatted separately.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Text(
                    text = "Create your first savings goal in Goals.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (showCards) {
            LucyGroupedSection(contentPadding = PaddingValues(LucyDimens.CardPadding)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { heroContent() }
            }
        } else {
            LucyHeroSurface(accentColor = semantic.income) { heroContent() }
        }

        if (placement.size == DashboardWidgetSize.COMPACT) return@Column

        if (placement.size == DashboardWidgetSize.MEDIUM && state.upcomingDeadlineGoals.isNotEmpty()) {
            val nextDeadline = state.upcomingDeadlineGoals.first()
            val pace = GoalOrganizer.evaluateDeadlineAndPace(nextDeadline, state.todayIsoDate)
            val statusLabel = pace.deadlineStatusLabel ?: ""
            Text(
                text = "Next deadline: ${nextDeadline.goal.name} ($statusLabel)",
                style = MaterialTheme.typography.labelMedium,
                color = if (pace.urgency == GoalDeadlineUrgency.OVERDUE || pace.urgency == GoalDeadlineUrgency.DUE_TODAY) {
                    semantic.warning
                } else {
                    MaterialTheme.colorScheme.primary
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { callbacks.onOpenGoalDetail(nextDeadline.goal.id) }
                    .padding(horizontal = 2.dp),
            )
        }

        if (placement.size == DashboardWidgetSize.EXPANDED && state.upcomingDeadlineGoals.isNotEmpty()) {
            val overdueCount = state.upcomingDeadlineGoals.count {
                GoalOrganizer.evaluateDeadlineAndPace(it, state.todayIsoDate).urgency == GoalDeadlineUrgency.OVERDUE
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LucySectionHeader(
                    title = "Upcoming Deadlines (${state.upcomingDeadlineGoals.size})",
                    modifier = Modifier.weight(1f),
                )
                if (overdueCount > 0) {
                    LucyStatusTag(
                        text = "$overdueCount overdue",
                        containerColor = semantic.warning.copy(alpha = 0.16f),
                        contentColor = semantic.warning,
                    )
                }
            }
            LucyGroupedSection {
                state.upcomingDeadlineGoals.forEachIndexed { idx, item ->
                    HomeDeadlineRow(
                        item = item,
                        todayIsoDate = state.todayIsoDate,
                        currencies = state.supportedCurrencies,
                        onClick = { callbacks.onOpenGoalDetail(item.goal.id) },
                    )
                    if (idx < state.upcomingDeadlineGoals.lastIndex) {
                        LucyHairlineDivider(insetStart = 14.dp)
                    }
                }
            }
        }

        val goalLimit = if (placement.size == DashboardWidgetSize.EXPANDED) 3 else 2
        val visibleGoals = activeGoals.take(goalLimit)
        if (visibleGoals.isNotEmpty()) {
            LucySectionHeader(
                title = "Active Goals",
                actionLabel = "See all",
                onAction = callbacks.onOpenGoalsTab,
            )
            visibleGoals.forEach { item ->
                if (showCards) {
                    HomeGoalTileCard(
                        item = item,
                        currencies = state.supportedCurrencies,
                        onClick = { callbacks.onOpenGoalDetail(item.goal.id) },
                    )
                } else {
                    HomeGoalPreviewCard(
                        item = item,
                        currencies = state.supportedCurrencies,
                        onClick = { callbacks.onOpenGoalDetail(item.goal.id) },
                    )
                }
            }
        } else {
            LucyGroupedSection(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(text = "Start a Savings Goal", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Track contributions and withdrawals with exact ledger history.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = callbacks.onOpenGoalsTab,
                        modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                    ) {
                        Text("Goals")
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountBalanceWidget(
    placement: DashboardWidgetPlacement,
    state: MainUiState.Ready,
    callbacks: DashboardWidgetCallbacks,
) {
    val semanticColors = LocalLucySemanticColors.current
    val currency = state.activeCurrency
    val overview = state.financialOverview
    val totals = state.currencyTotals
    val incomeMinor = overview?.totalIncomeMinor ?: totals.incomeMinor
    val expenseMinor = overview?.totalExpenseMinor ?: totals.expenseMinor
    val netMinor = overview?.netCashflowMinor ?: totals.netMinor
    val spendableMinor = overview?.spendableBalanceMinor ?: netMinor

    LucyHeroSurface(accentColor = MaterialTheme.colorScheme.primary) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Spendable Balance ($currency)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = callbacks.onOpenAnalyticsTab,
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Analytics")
            }
        }

        Text(
            text = CurrencyFormatter.formatMinor(
                spendableMinor,
                currency,
                state.supportedCurrencies,
            ),
            style = MaterialTheme.typography.displaySmall.tabular(),
            fontWeight = FontWeight.Bold,
            color = if (spendableMinor >= 0L) {
                MaterialTheme.colorScheme.onSurface
            } else {
                semanticColors.expense
            },
        )

        if (placement.size == DashboardWidgetSize.COMPACT) {
            if (placement.style == DashboardWidgetStyle.SPLIT) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LucyMetricTile(
                        label = "Income",
                        value = CurrencyFormatter.formatMinor(incomeMinor, currency, state.supportedCurrencies),
                        valueColor = semanticColors.income,
                        modifier = Modifier.weight(1f),
                    )
                    LucyMetricTile(
                        label = "Expenses",
                        value = CurrencyFormatter.formatMinor(expenseMinor, currency, state.supportedCurrencies),
                        valueColor = semanticColors.expense,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Text(
                    text = "${totals.count} recorded entries · Net ${CurrencyFormatter.formatMinor(netMinor, currency, state.supportedCurrencies)}",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@LucyHeroSurface
        }

        if (overview != null) {
            Text(
                text = "Net cashflow (savings goals tracked as virtual envelopes).",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (placement.style == DashboardWidgetStyle.SPLIT) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LucyMetricTile(
                    label = "Income",
                    value = CurrencyFormatter.formatMinor(incomeMinor, currency, state.supportedCurrencies),
                    valueColor = semanticColors.income,
                    modifier = Modifier.weight(1f),
                )
                LucyMetricTile(
                    label = "Expenses",
                    value = CurrencyFormatter.formatMinor(expenseMinor, currency, state.supportedCurrencies),
                    valueColor = semanticColors.expense,
                    modifier = Modifier.weight(1f),
                )
                LucyMetricTile(
                    label = "Net",
                    value = CurrencyFormatter.formatMinor(netMinor, currency, state.supportedCurrencies),
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            LucyHairlineDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Income",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = CurrencyFormatter.formatMinor(incomeMinor, currency, state.supportedCurrencies),
                        style = MaterialTheme.typography.titleSmall.tabular(),
                        color = semanticColors.income,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Expenses",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = CurrencyFormatter.formatMinor(expenseMinor, currency, state.supportedCurrencies),
                        style = MaterialTheme.typography.titleSmall.tabular(),
                        color = semanticColors.expense,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End,
                ) {
                    Text(
                        text = "Net",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = CurrencyFormatter.formatMinor(netMinor, currency, state.supportedCurrencies),
                        style = MaterialTheme.typography.titleSmall.tabular(),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (placement.size == DashboardWidgetSize.EXPANDED) {
            state.dashboardAnalytics?.let { snap ->
                val monthNet = CurrencyFormatter.formatMinor(
                    snap.netCashflowMinor,
                    snap.currency,
                    state.supportedCurrencies,
                )
                val rateLabel = formatDashboardSavingsRateLabel(snap)
                Text(
                    text = "This month net: $monthNet · Savings rate: $rateLabel",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun IncomeOverviewWidget(
    placement: DashboardWidgetPlacement,
    state: MainUiState.Ready,
    callbacks: DashboardWidgetCallbacks,
) {
    val semantic = LocalLucySemanticColors.current
    val currency = state.activeCurrency
    val snapshot = state.dashboardAnalytics
    val monthlyIncomeMinor = snapshot?.totalIncomeMinor ?: state.currencyTotals.incomeMinor
    val allTimeIncomeMinor = state.currencyTotals.incomeMinor

    LucyGroupedSection(contentPadding = PaddingValues(LucyDimens.CardPadding)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(semantic.income),
                    )
                    Text(
                        text = "Income Overview ($currency)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(
                    onClick = callbacks.onOpenAddTransaction,
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("+ Entry")
                }
            }

            Text(
                text = CurrencyFormatter.formatMinor(monthlyIncomeMinor, currency, state.supportedCurrencies),
                style = MaterialTheme.typography.headlineSmall.tabular(),
                fontWeight = FontWeight.Bold,
                color = semantic.income,
            )

            Text(
                text = if (snapshot != null) {
                    "This month (${snapshot.range.dayCount} days)"
                } else {
                    "Recorded income in $currency"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (placement.size == DashboardWidgetSize.COMPACT) {
                if (placement.style == DashboardWidgetStyle.DETAILED) {
                    val rateText = snapshot?.let(::formatDashboardSavingsRateLabel) ?: "—"
                    val allTimeText = CurrencyFormatter.formatMinor(
                        allTimeIncomeMinor,
                        currency,
                        state.supportedCurrencies,
                    )
                    Text(
                        text = "Savings rate: $rateText · All-time $allTimeText",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                return@Column
            }

            LucyHairlineDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "All-Time Income",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = CurrencyFormatter.formatMinor(
                            allTimeIncomeMinor,
                            currency,
                            state.supportedCurrencies,
                        ),
                        style = MaterialTheme.typography.titleSmall.tabular(),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End,
                ) {
                    Text(
                        text = "Savings Rate",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = snapshot?.let(::formatDashboardSavingsRateLabel) ?: "—",
                        style = MaterialTheme.typography.titleSmall.tabular(),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            if (placement.size == DashboardWidgetSize.EXPANDED || placement.style == DashboardWidgetStyle.DETAILED) {
                val peakIncomePoint = snapshot?.last7DaysSeries?.maxByOrNull { it.incomeMinor }
                val peakText = if (peakIncomePoint != null && peakIncomePoint.incomeMinor > 0L) {
                    "7-day peak: ${CurrencyFormatter.formatMinor(peakIncomePoint.incomeMinor, currency, state.supportedCurrencies)} (${peakIncomePoint.shortLabel})"
                } else {
                    "No income logged in the last 7 days."
                }
                Text(
                    text = peakText,
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (placement.size == DashboardWidgetSize.EXPANDED && snapshot != null) {
                val contribFormatted = CurrencyFormatter.formatMinor(
                    snapshot.goalContributedMinor,
                    currency,
                    state.supportedCurrencies,
                )
                Text(
                    text = "Saved into goals this month: $contribFormatted",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun ExpenseOverviewWidget(
    placement: DashboardWidgetPlacement,
    state: MainUiState.Ready,
    callbacks: DashboardWidgetCallbacks,
) {
    val semantic = LocalLucySemanticColors.current
    val currency = state.activeCurrency
    val snapshot = state.dashboardAnalytics
    val monthlyExpenseMinor = snapshot?.totalExpenseMinor ?: state.currencyTotals.expenseMinor
    val allTimeExpenseMinor = state.currencyTotals.expenseMinor
    val avgDailyMinor = snapshot?.avgDailySpendMinor ?: 0L

    LucyGroupedSection(contentPadding = PaddingValues(LucyDimens.CardPadding)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(semantic.expense),
                    )
                    Text(
                        text = "Expense Overview ($currency)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(
                    onClick = callbacks.onOpenAnalyticsTab,
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("Analytics")
                }
            }

            Text(
                text = CurrencyFormatter.formatMinor(monthlyExpenseMinor, currency, state.supportedCurrencies),
                style = MaterialTheme.typography.headlineSmall.tabular(),
                fontWeight = FontWeight.Bold,
                color = semantic.expense,
            )

            Text(
                text = if (snapshot != null) {
                    "This month (${snapshot.range.dayCount} days)"
                } else {
                    "Recorded expenses in $currency"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (placement.size == DashboardWidgetSize.COMPACT) {
                if (placement.style == DashboardWidgetStyle.DETAILED) {
                    val avgText = CurrencyFormatter.formatMinor(
                        avgDailyMinor,
                        currency,
                        state.supportedCurrencies,
                    )
                    val topSlice = snapshot?.categorySlices?.firstOrNull()
                    val detailLine = if (topSlice != null) {
                        "Avg daily: $avgText · Top: ${topSlice.icon} ${topSlice.name}"
                    } else {
                        "Avg daily: $avgText"
                    }
                    Text(
                        text = detailLine,
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                return@Column
            }

            LucyHairlineDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Avg Daily Spend",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = CurrencyFormatter.formatMinor(avgDailyMinor, currency, state.supportedCurrencies),
                        style = MaterialTheme.typography.titleSmall.tabular(),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End,
                ) {
                    Text(
                        text = "All-Time Expenses",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = CurrencyFormatter.formatMinor(
                            allTimeExpenseMinor,
                            currency,
                            state.supportedCurrencies,
                        ),
                        style = MaterialTheme.typography.titleSmall.tabular(),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            if (placement.size == DashboardWidgetSize.EXPANDED || placement.style == DashboardWidgetStyle.DETAILED) {
                val topSlice = snapshot?.categorySlices?.firstOrNull()
                Text(
                    text = if (topSlice != null) {
                        val topFormatted = CurrencyFormatter.formatMinor(
                            topSlice.totalMinor,
                            currency,
                            state.supportedCurrencies,
                        )
                        "Top category: ${topSlice.icon} ${topSlice.name} ($topFormatted)"
                    } else {
                        "No category expenses recorded this month."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (placement.size == DashboardWidgetSize.EXPANDED && snapshot != null) {
                val peakSpend = snapshot.last7DaysSeries.maxByOrNull { it.expenseMinor }
                if (peakSpend != null && peakSpend.expenseMinor > 0L) {
                    Text(
                        text = "7-day peak spend: ${CurrencyFormatter.formatMinor(peakSpend.expenseMinor, currency, state.supportedCurrencies)} (${peakSpend.shortLabel})",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun SpendingCategoriesWidget(
    placement: DashboardWidgetPlacement,
    state: MainUiState.Ready,
    callbacks: DashboardWidgetCallbacks,
) {
    val snapshot = state.dashboardAnalytics
    val slices = snapshot?.categorySlices.orEmpty()
    val totalExpense = snapshot?.totalExpenseMinor ?: 0L
    val limit = when (placement.size) {
        DashboardWidgetSize.COMPACT -> 2
        DashboardWidgetSize.MEDIUM -> 4
        DashboardWidgetSize.EXPANDED -> 6
    }
    val visibleSlices = slices.take(limit)

    LucyGroupedSection(contentPadding = PaddingValues(LucyDimens.CardPadding)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Spending Categories (This Month)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = callbacks.onOpenAnalyticsTab,
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("Analytics")
                }
            }

            if (visibleSlices.isEmpty() || totalExpense <= 0L) {
                Text(
                    text = "No expenses in ${state.activeCurrency} recorded this month yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = callbacks.onOpenAddTransaction,
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("Add Expense")
                }
            } else if (
                placement.style == DashboardWidgetStyle.DONUT_CHART &&
                placement.size == DashboardWidgetSize.COMPACT
            ) {
                val trackColor = MaterialTheme.colorScheme.surfaceVariant
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(72.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.size(72.dp)) {
                            val strokePx = 12.dp.toPx()
                            var startAngle = -90f
                            visibleSlices.forEachIndexed { index, slice ->
                                val isLast = index == visibleSlices.lastIndex && visibleSlices.size == slices.size
                                val sweep = if (isLast) {
                                    (270f - startAngle).coerceAtLeast(0f)
                                } else {
                                    360f * (slice.shareBps.coerceIn(0, 10_000) / 10_000f)
                                }
                                if (sweep > 0f) {
                                    drawArc(
                                        color = GoalStyleCatalog.parseHexColor(slice.colorHex),
                                        startAngle = startAngle,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        style = Stroke(width = strokePx, cap = StrokeCap.Butt),
                                    )
                                }
                                startAngle += sweep
                            }
                            if (startAngle < 270f) {
                                drawArc(
                                    color = trackColor,
                                    startAngle = startAngle,
                                    sweepAngle = (270f - startAngle).coerceAtLeast(0f),
                                    useCenter = false,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Butt),
                                )
                            }
                        }
                        Text(
                            text = "${slices.size}",
                            style = MaterialTheme.typography.titleSmall.tabular(),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        visibleSlices.forEach { slice ->
                            val pctText = BigDecimal.valueOf(slice.shareBps.toLong())
                                .movePointLeft(2)
                                .setScale(1, RoundingMode.HALF_UP)
                                .toPlainString()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f).padding(end = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(GoalStyleCatalog.parseHexColor(slice.colorHex)),
                                    )
                                    Text(
                                        text = "${slice.icon} ${slice.name}",
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = "$pctText%",
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            } else if (placement.style == DashboardWidgetStyle.DONUT_CHART) {
                CategoryDonutChart(
                    slices = visibleSlices,
                    totalExpenseMinor = totalExpense,
                    currency = state.activeCurrency,
                    currencies = state.supportedCurrencies,
                )
            } else {
                visibleSlices.forEach { slice ->
                    val pctText = BigDecimal.valueOf(slice.shareBps.toLong())
                        .movePointLeft(2)
                        .setScale(1, RoundingMode.HALF_UP)
                        .toPlainString()
                    val sliceColor = GoalStyleCatalog.parseHexColor(slice.colorHex)
                    val progress = (slice.shareBps.coerceIn(0, 10_000)) / 10_000f
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(sliceColor),
                                )
                                Text(text = slice.icon)
                                Text(
                                    text = slice.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "${CurrencyFormatter.formatMinor(slice.totalMinor, state.activeCurrency, state.supportedCurrencies)} · $pctText%",
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        LucyAnimatedProgressBar(
                            progress = progress,
                            color = sliceColor,
                            trackColor = sliceColor.copy(alpha = 0.16f),
                            height = 6.dp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FinancialActivityWidget(
    placement: DashboardWidgetPlacement,
    state: MainUiState.Ready,
    callbacks: DashboardWidgetCallbacks,
) {
    val snapshot = state.dashboardAnalytics
    val points = snapshot?.last7DaysSeries.orEmpty()
    val hasGoalEntries = state.recentGoalEntries.isNotEmpty()
    val showChart = placement.size == DashboardWidgetSize.EXPANDED ||
        (placement.size == DashboardWidgetSize.MEDIUM && placement.style == DashboardWidgetStyle.CHART_AND_GOALS)
    val showGoalEntries = placement.size == DashboardWidgetSize.EXPANDED ||
        placement.size == DashboardWidgetSize.MEDIUM
    val goalEntryLimit = if (placement.size == DashboardWidgetSize.MEDIUM && placement.style == DashboardWidgetStyle.CHART_AND_GOALS) 2 else 3
    val visibleGoalEntries = state.recentGoalEntries.take(goalEntryLimit)

    val chartSection: @Composable () -> Unit = {
        LucyGroupedSection(contentPadding = PaddingValues(LucyDimens.CardPadding)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "7-Day Cashflow",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    TextButton(
                        onClick = callbacks.onOpenAnalyticsTab,
                        modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                    ) {
                        Text("Analytics")
                    }
                }
                if (points.isNotEmpty()) {
                    DailyCashflowBarChart(
                        points = points,
                        currency = state.activeCurrency,
                        currencies = state.supportedCurrencies,
                    )
                } else {
                    Text(
                        text = "Log transactions to populate your 7-day cashflow chart.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    val goalEntriesSection: @Composable () -> Unit = {
        if (hasGoalEntries) {
            LucySectionHeader(
                title = "Recent Goal Activity",
                actionLabel = "Goals",
                onAction = callbacks.onOpenGoalsTab,
            )
            LucyGroupedSection {
                visibleGoalEntries.forEachIndexed { idx, item ->
                    HomeGoalEntryRow(
                        item = item,
                        timezoneId = state.timezoneId,
                        currencies = state.supportedCurrencies,
                        onClick = { callbacks.onOpenGoalDetail(item.entry.goalId) },
                    )
                    if (idx < visibleGoalEntries.lastIndex) {
                        LucyHairlineDivider(insetStart = 14.dp)
                    }
                }
            }
        } else {
            LucyGroupedSection(contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Recent Goal Activity",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Goal deposits and withdrawals will appear here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = callbacks.onOpenGoalsTab,
                        modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                    ) {
                        Text("Goals")
                    }
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (placement.size == DashboardWidgetSize.COMPACT) {
            LucyGroupedSection(contentPadding = PaddingValues(LucyDimens.CardPadding)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Financial Activity",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        TextButton(
                            onClick = callbacks.onOpenAnalyticsTab,
                            modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                        ) {
                            Text("Details")
                        }
                    }
                    val sevenDayIncome = points.sumOf { it.incomeMinor }
                    val sevenDayExpense = points.sumOf { it.expenseMinor }
                    Text(
                        text = "Last 7 days: +${CurrencyFormatter.formatMinor(sevenDayIncome, state.activeCurrency, state.supportedCurrencies)} / -${CurrencyFormatter.formatMinor(sevenDayExpense, state.activeCurrency, state.supportedCurrencies)}",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val latestEntry = state.recentGoalEntries.firstOrNull()
                    val goalSummaryText = when {
                        placement.style == DashboardWidgetStyle.ACTIVITY_LIST && latestEntry != null -> {
                            val sign = if (latestEntry.entry.kind == "withdrawal") "-" else "+"
                            val amt = CurrencyFormatter.formatMinor(
                                latestEntry.entry.amountMinor,
                                latestEntry.goalCurrency,
                                state.supportedCurrencies,
                            )
                            "Latest goal activity: ${latestEntry.goalName} ($sign$amt)"
                        }
                        hasGoalEntries -> "${state.recentGoalEntries.size} recent goal ledger entries"
                        else -> "No recent goal ledger entries yet"
                    }
                    Text(
                        text = goalSummaryText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            return@Column
        }

        if (placement.style == DashboardWidgetStyle.ACTIVITY_LIST) {
            if (placement.size == DashboardWidgetSize.MEDIUM) {
                val sevenDayIncome = points.sumOf { it.incomeMinor }
                val sevenDayExpense = points.sumOf { it.expenseMinor }
                LucyGroupedSection(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "7-Day Cashflow: +${CurrencyFormatter.formatMinor(sevenDayIncome, state.activeCurrency, state.supportedCurrencies)} / -${CurrencyFormatter.formatMinor(sevenDayExpense, state.activeCurrency, state.supportedCurrencies)}",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = callbacks.onOpenAnalyticsTab,
                            modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                        ) {
                            Text("Analytics")
                        }
                    }
                }
            }
            if (showGoalEntries) goalEntriesSection()
            if (showChart) chartSection()
        } else {
            if (showChart) chartSection()
            if (showGoalEntries) goalEntriesSection()
        }
    }
}

@Composable
private fun RecentTransactionsWidget(
    placement: DashboardWidgetPlacement,
    state: MainUiState.Ready,
    callbacks: DashboardWidgetCallbacks,
) {
    val categoryById = remember(state.categories) { state.categories.associateBy { it.id } }
    val limit = when (placement.size) {
        DashboardWidgetSize.COMPACT -> 2
        DashboardWidgetSize.MEDIUM -> 3
        DashboardWidgetSize.EXPANDED -> 5
    }
    val visibleTxns = remember(state.recentTransactions, limit) { state.recentTransactions.take(limit) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LucySectionHeader(
            title = "Recent Transactions (${state.transactionCount})",
            actionLabel = "View all",
            onAction = callbacks.onOpenTransactionsTab,
        )

        if (visibleTxns.isEmpty()) {
            LucyGroupedSection(contentPadding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "No transactions yet",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Log your first income or expense using the + button.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = callbacks.onOpenAddTransaction,
                        modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                    ) {
                        Text("Add Transaction")
                    }
                }
            }
        } else {
            LucyGroupedSection {
                visibleTxns.forEachIndexed { idx, txn ->
                    HomeTransactionRow(
                        txn = txn,
                        category = txn.categoryId?.let { categoryById[it] },
                        todayIsoDate = state.todayIsoDate,
                        currencies = state.supportedCurrencies,
                        detailed = placement.style == DashboardWidgetStyle.DETAILED,
                        onClick = { callbacks.onEditTransaction(txn) },
                    )
                    if (idx < visibleTxns.lastIndex) {
                        LucyHairlineDivider(insetStart = 64.dp)
                    }
                }
            }
        }
    }
}

private fun formatDashboardSavingsRateLabel(snapshot: AnalyticsSnapshot): String =
    when (snapshot.savingsRateBand) {
        SavingsRateBand.NO_INCOME -> "No income yet"
        SavingsRateBand.OVERSPENDING -> {
            val bps = snapshot.savingsRateBps
            if (bps != null) {
                val pct = BigDecimal.valueOf(bps.toLong())
                    .movePointLeft(2)
                    .setScale(1, RoundingMode.HALF_UP)
                    .toPlainString()
                "$pct% (Overspending)"
            } else {
                "Overspending"
            }
        }
        else -> {
            val bps = snapshot.savingsRateBps ?: 0
            val pct = BigDecimal.valueOf(bps.toLong())
                .movePointLeft(2)
                .setScale(1, RoundingMode.DOWN)
                .toPlainString()
            "$pct%"
        }
    }

@Composable
private fun HomeDeadlineRow(
    item: GoalWithSummary,
    todayIsoDate: String,
    currencies: List<CurrencyInfo>,
    onClick: () -> Unit,
) {
    val deadline = item.goal.deadlineDate ?: return
    val statusText = DateLabelFormatter.deadlineStatusLabel(deadline, todayIsoDate)
    val isOverdueOrToday = statusText.contains("overdue") || statusText == "Due today"
    val semanticColors = LocalLucySemanticColors.current
    val remainingText = CurrencyFormatter.formatMinor(
        item.summary.remainingMinor,
        item.goal.currency,
        currencies,
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.goal.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$remainingText remaining · ${DateLabelFormatter.formatReadableDate(deadline)}",
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        LucyStatusTag(
            text = statusText,
            containerColor = (if (isOverdueOrToday) semanticColors.warning else MaterialTheme.colorScheme.primary).copy(alpha = 0.14f),
            contentColor = if (isOverdueOrToday) semanticColors.warning else MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun HomeGoalPreviewCard(
    item: GoalWithSummary,
    currencies: List<CurrencyInfo>,
    onClick: () -> Unit,
) {
    val accent = GoalStyleCatalog.parseHexColor(item.goal.color)
    val iconOption = GoalStyleCatalog.iconFor(item.goal.icon)
    val savedText = CurrencyFormatter.formatMinor(item.summary.balanceMinor, item.goal.currency, currencies)
    val targetText = CurrencyFormatter.formatMinor(item.summary.targetMinor, item.goal.currency, currencies)

    LucyGroupedSection(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LucyDimens.SectionRadius))
            .clickable(onClick = onClick),
        contentPadding = PaddingValues(LucyDimens.CardPadding),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressRing(
                progressBps = item.summary.progressBps.toInt(),
                accentColor = accent,
                icon = iconOption.icon,
                goalName = item.goal.name,
                size = 56.dp,
                strokeWidth = 6.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = item.goal.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$savedText of $targetText",
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HomeGoalTileCard(
    item: GoalWithSummary,
    currencies: List<CurrencyInfo>,
    onClick: () -> Unit,
) {
    val accent = GoalStyleCatalog.parseHexColor(item.goal.color)
    val iconOption = GoalStyleCatalog.iconFor(item.goal.icon)
    val savedText = CurrencyFormatter.formatMinor(item.summary.balanceMinor, item.goal.currency, currencies)
    val targetText = CurrencyFormatter.formatMinor(item.summary.targetMinor, item.goal.currency, currencies)
    val progressFraction = (item.summary.progressBps.toInt().coerceIn(0, 10_000)) / 10_000f

    LucyGroupedSection(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LucyDimens.SectionRadius))
            .clickable(onClick = onClick),
        contentPadding = PaddingValues(LucyDimens.CardPadding),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = iconOption.icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = item.goal.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                LucyStatusTag(
                    text = "${item.summary.progressPercent}%",
                    containerColor = accent.copy(alpha = 0.14f),
                    contentColor = accent,
                )
            }
            LucyAnimatedProgressBar(
                progress = progressFraction,
                color = accent,
                trackColor = accent.copy(alpha = 0.16f),
                height = 7.dp,
            )
            Text(
                text = "$savedText of $targetText",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HomeGoalEntryRow(
    item: RecentGoalActivityItem,
    timezoneId: String,
    currencies: List<CurrencyInfo>,
    onClick: () -> Unit,
) {
    val semanticColors = LocalLucySemanticColors.current
    val isWithdrawal = item.entry.kind == "withdrawal"
    val formattedAmount = CurrencyFormatter.formatMinor(
        item.entry.amountMinor,
        item.goalCurrency,
        currencies,
    )
    val signedAmount = if (isWithdrawal) "-$formattedAmount" else "+$formattedAmount"
    val timestampText = DateLabelFormatter.formatTimestamp(item.entry.occurredAtMs, timezoneId)
    val subtitle = if (!item.entry.note.isNullOrBlank()) {
        "${item.entry.note} · $timestampText"
    } else {
        timestampText
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.goalName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = signedAmount,
            style = MaterialTheme.typography.titleMedium.tabular(),
            color = if (isWithdrawal) semanticColors.expense else semanticColors.income,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun HomeTransactionRow(
    txn: TransactionEntity,
    category: CategoryEntity?,
    todayIsoDate: String,
    currencies: List<CurrencyInfo>,
    detailed: Boolean,
    onClick: () -> Unit,
) {
    val semanticColors = LocalLucySemanticColors.current
    val isIncome = txn.kind == "income"
    val formatted = CurrencyFormatter.formatMinor(txn.amountMinor, txn.currency, currencies)
    val signedAmount = if (isIncome) "+$formatted" else "-$formatted"
    val title = txn.description.ifBlank { category?.name ?: if (isIncome) "Income" else "Expense" }
    val dayLabel = DateLabelFormatter.formatTransactionDayHeader(txn.localDate, todayIsoDate)
    val subtitle = if (detailed) {
        val catName = category?.name ?: if (isIncome) "Income" else "Expense"
        val notePart = txn.notes?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""
        "$catName · $dayLabel$notePart"
    } else {
        dayLabel
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = (if (isIncome) semanticColors.income else semanticColors.expense).copy(alpha = 0.12f),
                modifier = Modifier.size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(text = category?.icon ?: if (isIncome) "💰" else "💸")
                }
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (detailed) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            text = signedAmount,
            style = MaterialTheme.typography.titleMedium.tabular(),
            color = if (isIncome) semanticColors.income else semanticColors.expense,
            fontWeight = FontWeight.Bold,
        )
    }
}
