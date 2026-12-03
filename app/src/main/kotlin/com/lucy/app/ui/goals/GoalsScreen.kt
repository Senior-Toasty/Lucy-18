package com.lucy.app.ui.goals

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lucy.app.core.analytics.LucyExpression
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.money.CurrencyFormatter
import com.lucy.app.core.time.DateLabelFormatter
import com.lucy.app.data.repository.GoalWithSummary
import com.lucy.app.ui.components.CircularProgressRing
import com.lucy.app.ui.components.ContributeWithdrawGoalSheet
import com.lucy.app.ui.components.CreateEditGoalSheet
import com.lucy.app.ui.components.GoalMilestonesStrip
import com.lucy.app.ui.components.GoalStyleCatalog
import com.lucy.app.ui.components.LucyAnimatedProgressBar
import com.lucy.app.ui.components.LucyDimens
import com.lucy.app.ui.components.LucyEmptyStateCard
import com.lucy.app.ui.components.LucyErrorState
import com.lucy.app.ui.components.LucyFeedbackBanner
import com.lucy.app.ui.components.LucyGroupedSection
import com.lucy.app.ui.components.LucyHairlineDivider
import com.lucy.app.ui.components.LucyHeroSurface
import com.lucy.app.ui.components.LucyLoadingState
import com.lucy.app.ui.components.LucyScreenHeader
import com.lucy.app.ui.components.LucySectionHeader
import com.lucy.app.ui.components.LucyStatusTag
import com.lucy.app.ui.components.lucyAnimateSize
import com.lucy.app.ui.theme.LocalLucySemanticColors
import com.lucy.app.ui.theme.tabular
import kotlinx.coroutines.launch

private data class LedgerSheetRequest(
    val item: GoalWithSummary,
    val isWithdrawal: Boolean,
)

@Composable
fun GoalsScreen(
    onOpenGoalDetail: (String) -> Unit,
    showCreateGoalSheet: Boolean = false,
    onDismissCreateGoalSheet: () -> Unit = {},
    viewModel: GoalsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    GoalsContent(
        uiState = uiState,
        onOpenGoalDetail = onOpenGoalDetail,
        showCreateGoalSheet = showCreateGoalSheet,
        onDismissCreateGoalSheet = onDismissCreateGoalSheet,
        onCreateGoal = viewModel::createGoal,
        onContribute = viewModel::contribute,
        onWithdraw = viewModel::withdraw,
        onRestoreGoal = viewModel::restoreGoal,
    )
}

@Composable
fun GoalsContent(
    uiState: GoalsUiState,
    onOpenGoalDetail: (String) -> Unit,
    showCreateGoalSheet: Boolean = false,
    onDismissCreateGoalSheet: () -> Unit = {},
    onCreateGoal: suspend (
        id: String,
        name: String,
        description: String?,
        targetInput: String,
        currency: String,
        deadlineDate: String?,
        icon: String,
        colorHex: String,
    ) -> AppResult<com.lucy.app.data.local.GoalEntity>,
    onContribute: suspend (goalId: String, entryId: String, amountInput: String, note: String?) -> AppResult<com.lucy.app.data.repository.GoalMutationOutcome>,
    onWithdraw: suspend (goalId: String, entryId: String, amountInput: String, note: String?) -> AppResult<com.lucy.app.data.repository.GoalMutationOutcome>,
    onRestoreGoal: suspend (goalId: String) -> AppResult<Unit>,
) {
    val scope = rememberCoroutineScope()
    var ledgerRequest by remember { mutableStateOf<LedgerSheetRequest?>(null) }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var actionError by rememberSaveable { mutableStateOf<String?>(null) }

    when (val state = uiState) {
        GoalsUiState.Loading -> {
            LucyLoadingState(message = "Loading your savings goals…")
        }

        is GoalsUiState.Error -> {
            LucyErrorState(
                message = state.error.userMessage,
                actionLabel = null,
            )
        }

        is GoalsUiState.Ready -> {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    horizontal = LucyDimens.ScreenHorizontal,
                    vertical = LucyDimens.ScreenVertical,
                ),
                verticalArrangement = Arrangement.spacedBy(LucyDimens.SectionGap),
            ) {
                item {
                    LucyScreenHeader(
                        title = "Savings Goals",
                        subtitle = "Dedicated ledgers & milestone progress",
                    )
                }

                if (actionError != null) {
                    item {
                        LucyFeedbackBanner(
                            message = actionError!!,
                            isError = true,
                            onDismiss = { actionError = null },
                        )
                    }
                }

                // Overall Savings Hero Summary
                if (state.overallSavings != null) {
                    val overall = state.overallSavings
                    item {
                        val savedActive = CurrencyFormatter.formatMinor(
                            overall.totalSavedActiveMinor,
                            overall.currency,
                            state.currencies,
                        )
                        val targetActive = CurrencyFormatter.formatMinor(
                            overall.totalTargetActiveMinor,
                            overall.currency,
                            state.currencies,
                        )
                        val savedArchived = CurrencyFormatter.formatMinor(
                            overall.totalSavedArchivedMinor,
                            overall.currency,
                            state.currencies,
                        )
                        val progressRatio = (overall.overallProgressBps.toInt().coerceIn(0, 10_000)) / 10_000f
                        val pctLabel = "${(overall.overallProgressBps.toInt().coerceIn(0, 10_000)) / 100}%"

                        LucyHeroSurface(accentColor = MaterialTheme.colorScheme.primary) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Overall Savings (${overall.currency})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                LucyStatusTag(
                                    text = pctLabel,
                                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    contentColor = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Text(
                                text = savedActive,
                                style = MaterialTheme.typography.headlineMedium.tabular(),
                                fontWeight = FontWeight.Bold,
                            )
                            LucyAnimatedProgressBar(
                                progress = progressRatio,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "$savedActive of $targetActive across ${overall.activeGoalsCount + overall.completedGoalsCount} active/completed goals",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (overall.archivedGoalsCount > 0u) {
                                Text(
                                    text = "Archived savings (separate): $savedArchived",
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                if (state.activeGoals.isEmpty() && state.completedGoals.isEmpty() && state.archivedGoals.isEmpty()) {
                    item {
                        LucyEmptyStateCard(
                            title = "No savings goals yet",
                            message = "Tap the + button below to create a goal and track contributions, withdrawals, and exact ledger history.",
                            expression = LucyExpression.ENCOURAGING,
                            actionLabel = null,
                            onAction = null,
                        )
                    }
                }

                if (state.activeGoals.isNotEmpty()) {
                    item {
                        LucySectionHeader(title = "Active (${state.activeGoals.size})")
                    }
                    items(state.activeGoals, key = { it.goal.id }) { item ->
                        GoalCard(
                            item = item,
                            todayIsoDate = state.todayIsoDate,
                            currencies = state.currencies,
                            onClick = { onOpenGoalDetail(item.goal.id) },
                            onContribute = { ledgerRequest = LedgerSheetRequest(item, isWithdrawal = false) },
                            onWithdraw = { ledgerRequest = LedgerSheetRequest(item, isWithdrawal = true) },
                        )
                    }
                }

                if (state.completedGoals.isNotEmpty()) {
                    item {
                        LucySectionHeader(
                            title = "Completed (${state.completedGoals.size})",
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    items(state.completedGoals, key = { it.goal.id }) { item ->
                        GoalCard(
                            item = item,
                            todayIsoDate = state.todayIsoDate,
                            currencies = state.currencies,
                            onClick = { onOpenGoalDetail(item.goal.id) },
                            onContribute = { ledgerRequest = LedgerSheetRequest(item, isWithdrawal = false) },
                            onWithdraw = { ledgerRequest = LedgerSheetRequest(item, isWithdrawal = true) },
                        )
                    }
                }

                if (state.archivedGoals.isNotEmpty()) {
                    item {
                        Column(
                            modifier = Modifier.lucyAnimateSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                    .clickable { showArchived = !showArchived }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Archived (${state.archivedGoals.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Icon(
                                    imageVector = if (showArchived) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = if (showArchived) "Collapse archived" else "Expand archived",
                                )
                            }
                            if (showArchived) {
                                LucyGroupedSection {
                                    state.archivedGoals.forEachIndexed { index, item ->
                                        ArchivedGoalRow(
                                            item = item,
                                            currencies = state.currencies,
                                            onClick = { onOpenGoalDetail(item.goal.id) },
                                            onRestore = {
                                                scope.launch {
                                                    when (val res = onRestoreGoal(item.goal.id)) {
                                                        is AppResult.Success -> actionError = null
                                                        is AppResult.Failure -> actionError = res.error.userMessage
                                                    }
                                                }
                                            },
                                        )
                                        if (index < state.archivedGoals.lastIndex) {
                                            LucyHairlineDivider(insetStart = 16.dp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showCreateGoalSheet) {
                CreateEditGoalSheet(
                    existing = null,
                    defaultCurrency = state.activeCurrency,
                    todayIsoDate = state.todayIsoDate,
                    currencies = state.currencies,
                    onSave = { id, name, desc, targetInput, currency, deadline, icon, color ->
                        onCreateGoal(id, name, desc, targetInput, currency, deadline, icon, color)
                    },
                    onDismiss = onDismissCreateGoalSheet,
                )
            }

            if (ledgerRequest != null) {
                val req = ledgerRequest!!
                ContributeWithdrawGoalSheet(
                    goalName = req.item.goal.name,
                    currency = req.item.goal.currency,
                    isWithdrawal = req.isWithdrawal,
                    availableOrRemainingMinor = if (req.isWithdrawal) {
                        req.item.summary.balanceMinor
                    } else {
                        req.item.summary.remainingMinor
                    },
                    currencies = state.currencies,
                    onSubmit = { entryId, amountInput, note ->
                        if (req.isWithdrawal) {
                            onWithdraw(req.item.goal.id, entryId, amountInput, note)
                        } else {
                            onContribute(req.item.goal.id, entryId, amountInput, note)
                        }
                    },
                    onDismiss = { ledgerRequest = null },
                )
            }
        }
    }
}

@Composable
private fun GoalCard(
    item: GoalWithSummary,
    todayIsoDate: String,
    currencies: List<uniffi.lucy_core.CurrencyInfo>,
    onClick: () -> Unit,
    onContribute: () -> Unit,
    onWithdraw: () -> Unit,
) {
    val semanticColors = LocalLucySemanticColors.current
    val accent = GoalStyleCatalog.parseHexColor(item.goal.color)
    val iconOption = GoalStyleCatalog.iconFor(item.goal.icon)

    val savedText = CurrencyFormatter.formatMinor(item.summary.balanceMinor, item.goal.currency, currencies)
    val targetText = CurrencyFormatter.formatMinor(item.summary.targetMinor, item.goal.currency, currencies)
    val remainingText = CurrencyFormatter.formatMinor(item.summary.remainingMinor, item.goal.currency, currencies)

    LucyHeroSurface(
        modifier = Modifier.clickable(onClick = onClick),
        accentColor = accent,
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
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item.goal.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 6.dp),
                    )
                    if (!item.goal.deadlineDate.isNullOrBlank()) {
                        LucyStatusTag(
                            text = DateLabelFormatter.deadlineStatusLabel(
                                item.goal.deadlineDate,
                                todayIsoDate,
                            ),
                            containerColor = accent.copy(alpha = 0.12f),
                            contentColor = accent,
                        )
                    }
                }
                Text(
                    text = "$savedText of $targetText",
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = when {
                        item.summary.isOverfunded -> {
                            val overText = CurrencyFormatter.formatMinor(
                                item.summary.overfundedMinor,
                                item.goal.currency,
                                currencies,
                            )
                            "Target reached (+$overText extra)"
                        }
                        item.summary.remainingMinor == 0L -> "Target reached!"
                        else -> "$remainingText remaining"
                    },
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = if (item.summary.remainingMinor == 0L) {
                        semanticColors.income
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }

        GoalMilestonesStrip(
            milestones = item.milestones,
            accentColor = accent,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onContribute,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Contribute")
            }
            OutlinedButton(
                onClick = onWithdraw,
                enabled = item.summary.balanceMinor > 0L,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Withdraw")
            }
        }
    }
}

@Composable
private fun ArchivedGoalRow(
    item: GoalWithSummary,
    currencies: List<uniffi.lucy_core.CurrencyInfo>,
    onClick: () -> Unit,
    onRestore: () -> Unit,
) {
    val savedText = CurrencyFormatter.formatMinor(item.summary.balanceMinor, item.goal.currency, currencies)
    val targetText = CurrencyFormatter.formatMinor(item.summary.targetMinor, item.goal.currency, currencies)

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
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "$savedText of $targetText · ${item.activeEntryCount} entries preserved",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(
            onClick = onRestore,
            modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
        ) {
            Icon(
                imageVector = Icons.Outlined.Restore,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text("Restore", modifier = Modifier.padding(start = 4.dp))
        }
    }
}

