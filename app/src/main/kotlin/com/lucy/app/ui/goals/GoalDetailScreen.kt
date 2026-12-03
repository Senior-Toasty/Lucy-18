package com.lucy.app.ui.goals

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.money.CurrencyFormatter
import com.lucy.app.core.time.DateLabelFormatter
import com.lucy.app.data.local.GoalEntryEntity
import com.lucy.app.ui.components.CircularProgressRing
import com.lucy.app.ui.components.ContributeWithdrawGoalSheet
import com.lucy.app.ui.components.CreateEditGoalSheet
import com.lucy.app.ui.components.EditGoalEntrySheet
import com.lucy.app.ui.components.GoalMilestonesDetailCard
import com.lucy.app.ui.components.GoalStyleCatalog
import com.lucy.app.ui.components.LucyDimens
import com.lucy.app.ui.components.LucyErrorState
import com.lucy.app.ui.components.LucyFeedbackBanner
import com.lucy.app.ui.components.LucyGroupedSection
import com.lucy.app.ui.components.LucyHairlineDivider
import com.lucy.app.ui.components.LucyHeroSurface
import com.lucy.app.ui.components.LucyLoadingState
import com.lucy.app.ui.components.LucySectionHeader
import com.lucy.app.ui.components.LucyStatusTag
import com.lucy.app.ui.theme.LocalLucySemanticColors
import com.lucy.app.ui.theme.tabular
import kotlinx.coroutines.launch
import uniffi.lucy_core.GoalStatus

@Composable
fun GoalDetailScreen(
    onNavigateBack: () -> Unit,
    viewModel: GoalDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var showEditGoal by rememberSaveable { mutableStateOf(false) }
    var showContribute by rememberSaveable { mutableStateOf(false) }
    var showWithdraw by rememberSaveable { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<GoalEntryEntity?>(null) }
    var deletingEntry by remember { mutableStateOf<GoalEntryEntity?>(null) }
    var bannerError by rememberSaveable { mutableStateOf<String?>(null) }

    when (val state = uiState) {
        GoalDetailUiState.Loading -> {
            LucyLoadingState(message = "Loading goal ledger…")
        }

        GoalDetailUiState.NotFound -> {
            LucyErrorState(
                title = "Goal not found",
                message = "This goal may have been removed.",
                actionLabel = "Back to Goals",
                onAction = onNavigateBack,
            )
        }

        is GoalDetailUiState.Error -> {
            LucyErrorState(
                message = state.error.userMessage,
                actionLabel = "Back to Goals",
                onAction = onNavigateBack,
            )
        }

        is GoalDetailUiState.Ready -> {
            val detail = state.detail
            val goal = detail.goal
            LaunchedEffect(goal.id) {
                viewModel.recordGoalReview()
            }
            val summary = detail.summary
            val isArchived = summary.status == GoalStatus.ARCHIVED
            val semanticColors = LocalLucySemanticColors.current
            val accent = GoalStyleCatalog.parseHexColor(goal.color)
            val iconOption = GoalStyleCatalog.iconFor(goal.icon)

            val savedText = CurrencyFormatter.formatMinor(summary.balanceMinor, goal.currency, state.currencies)
            val targetText = CurrencyFormatter.formatMinor(summary.targetMinor, goal.currency, state.currencies)
            val remainingText = CurrencyFormatter.formatMinor(summary.remainingMinor, goal.currency, state.currencies)

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    horizontal = LucyDimens.ScreenHorizontal,
                    vertical = LucyDimens.ScreenVertical,
                ),
                verticalArrangement = Arrangement.spacedBy(LucyDimens.SectionGap),
            ) {
                item {
                    LucyHeroSurface(accentColor = accent) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressRing(
                                progressBps = summary.progressBps.toInt(),
                                accentColor = accent,
                                icon = iconOption.icon,
                                goalName = goal.name,
                                size = 80.dp,
                                strokeWidth = 8.dp,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = goal.name,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "$savedText of $targetText",
                                    style = MaterialTheme.typography.titleMedium.tabular(),
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = when {
                                        isArchived -> "Archived (ledger preserved)"
                                        summary.isOverfunded -> {
                                            val over = CurrencyFormatter.formatMinor(
                                                summary.overfundedMinor,
                                                goal.currency,
                                                state.currencies,
                                            )
                                            "Completed · +$over above target"
                                        }
                                        summary.remainingMinor == 0L -> "Target reached!"
                                        else -> "$remainingText remaining"
                                    },
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    color = if (summary.remainingMinor == 0L && !isArchived) {
                                        semanticColors.income
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                                if (!goal.deadlineDate.isNullOrBlank()) {
                                    LucyStatusTag(
                                        text = "${DateLabelFormatter.formatReadableDate(goal.deadlineDate)} · ${DateLabelFormatter.deadlineStatusLabel(goal.deadlineDate, state.todayIsoDate)}",
                                        containerColor = accent.copy(alpha = 0.12f),
                                        contentColor = accent,
                                    )
                                }
                            }
                        }

                        if (!goal.description.isNullOrBlank()) {
                            Text(
                                text = goal.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (!isArchived) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = {
                                        bannerError = null
                                        showContribute = true
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                ) {
                                    Text("Contribute")
                                }
                                OutlinedButton(
                                    onClick = {
                                        bannerError = null
                                        showWithdraw = true
                                    },
                                    enabled = summary.balanceMinor > 0L,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                ) {
                                    Text("Withdraw")
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    bannerError = null
                                    showEditGoal = true
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text("Edit Goal", modifier = Modifier.padding(start = 6.dp))
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val res = if (isArchived) {
                                            viewModel.restoreGoal()
                                        } else {
                                            viewModel.archiveGoal()
                                        }
                                        when (res) {
                                            is AppResult.Success -> bannerError = null
                                            is AppResult.Failure -> bannerError = res.error.userMessage
                                        }
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                            ) {
                                Icon(
                                    imageVector = if (isArchived) Icons.Outlined.Restore else Icons.Outlined.Archive,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = if (isArchived) "Restore" else "Archive",
                                    modifier = Modifier.padding(start = 6.dp),
                                )
                            }
                        }
                    }
                }

                item {
                    GoalMilestonesDetailCard(
                        milestones = detail.milestones,
                        accentColor = accent,
                        progressBps = summary.progressBps.toInt(),
                        timezoneId = state.timezoneId,
                    )
                }

                if (bannerError != null) {
                    item {
                        LucyFeedbackBanner(
                            message = bannerError!!,
                            isError = true,
                            onDismiss = { bannerError = null },
                        )
                    }
                }

                item {
                    LucySectionHeader(
                        title = "Ledger History (${detail.entries.size})",
                        subtitle = if (isArchived) "Preserved read-only while archived" else null,
                    )
                }

                if (detail.entries.isEmpty()) {
                    item {
                        LucyGroupedSection(contentPadding = PaddingValues(LucyDimens.CardPadding)) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "No ledger entries yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Add a contribution to start building toward your target.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(
                        items = detail.entries,
                        key = { _, entry -> entry.id },
                    ) { index, entry ->
                        val isFirst = index == 0
                        val isLast = index == detail.entries.lastIndex
                        val rowShape = when {
                            isFirst && isLast -> RoundedCornerShape(LucyDimens.SectionRadius)
                            isFirst -> RoundedCornerShape(
                                topStart = LucyDimens.SectionRadius,
                                topEnd = LucyDimens.SectionRadius,
                            )
                            isLast -> RoundedCornerShape(
                                bottomStart = LucyDimens.SectionRadius,
                                bottomEnd = LucyDimens.SectionRadius,
                            )
                            else -> RoundedCornerShape(0.dp)
                        }
                        val isWithdrawal = entry.kind == "withdrawal"
                        val formatted = CurrencyFormatter.formatMinor(
                            entry.amountMinor,
                            goal.currency,
                            state.currencies,
                        )
                        val signed = if (isWithdrawal) "-$formatted" else "+$formatted"
                        val entryColor = if (isWithdrawal) semanticColors.expense else semanticColors.income

                        Surface(
                            shape = rowShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                            border = BorderStroke(
                                width = 0.75.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = signed,
                                                style = MaterialTheme.typography.titleSmall.tabular(),
                                                fontWeight = FontWeight.Bold,
                                                color = entryColor,
                                            )
                                            LucyStatusTag(
                                                text = if (isWithdrawal) "Withdrawal" else "Contribution",
                                                containerColor = entryColor.copy(alpha = 0.12f),
                                                contentColor = entryColor,
                                            )
                                        }
                                        val timeText = DateLabelFormatter.formatTimestamp(
                                            entry.occurredAtMs,
                                            state.timezoneId,
                                        )
                                        Text(
                                            text = if (!entry.note.isNullOrBlank()) "${entry.note} · $timeText" else timeText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (!isArchived) {
                                        Row {
                                            IconButton(
                                                onClick = {
                                                    bannerError = null
                                                    editingEntry = entry
                                                },
                                                modifier = Modifier.defaultMinSize(
                                                    minWidth = LucyDimens.MinTouchTarget,
                                                    minHeight = LucyDimens.MinTouchTarget,
                                                ),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Edit,
                                                    contentDescription = "Edit entry",
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    bannerError = null
                                                    deletingEntry = entry
                                                },
                                                modifier = Modifier.defaultMinSize(
                                                    minWidth = LucyDimens.MinTouchTarget,
                                                    minHeight = LucyDimens.MinTouchTarget,
                                                ),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.DeleteOutline,
                                                    contentDescription = "Delete entry",
                                                    tint = MaterialTheme.colorScheme.error,
                                                )
                                            }
                                        }
                                    }
                                }
                                if (!isLast) {
                                    LucyHairlineDivider(insetStart = 12.dp)
                                }
                            }
                        }
                    }
                }
            }

            if (showEditGoal) {
                CreateEditGoalSheet(
                    existing = goal,
                    defaultCurrency = goal.currency,
                    todayIsoDate = state.todayIsoDate,
                    currencies = state.currencies,
                    onSave = { _, name, desc, targetInput, _, deadline, icon, color ->
                        viewModel.updateGoal(name, desc, targetInput, deadline, icon, color)
                    },
                    onDismiss = { showEditGoal = false },
                )
            }

            if (showContribute) {
                ContributeWithdrawGoalSheet(
                    goalName = goal.name,
                    currency = goal.currency,
                    isWithdrawal = false,
                    availableOrRemainingMinor = summary.remainingMinor,
                    currencies = state.currencies,
                    onSubmit = { entryId, amountInput, note ->
                        viewModel.contribute(entryId, amountInput, note)
                    },
                    onDismiss = { showContribute = false },
                )
            }

            if (showWithdraw) {
                ContributeWithdrawGoalSheet(
                    goalName = goal.name,
                    currency = goal.currency,
                    isWithdrawal = true,
                    availableOrRemainingMinor = summary.balanceMinor,
                    currencies = state.currencies,
                    onSubmit = { entryId, amountInput, note ->
                        viewModel.withdraw(entryId, amountInput, note)
                    },
                    onDismiss = { showWithdraw = false },
                )
            }

            if (editingEntry != null) {
                EditGoalEntrySheet(
                    entry = editingEntry!!,
                    currency = goal.currency,
                    currencies = state.currencies,
                    onSave = { entryId, newAmountInput, newNote ->
                        viewModel.editEntry(entryId, newAmountInput, newNote)
                    },
                    onDismiss = { editingEntry = null },
                )
            }

            if (deletingEntry != null) {
                val targetEntry = deletingEntry!!
                AlertDialog(
                    onDismissRequest = { deletingEntry = null },
                    title = { Text("Delete ledger entry?") },
                    text = {
                        Text("This entry will be removed from the goal balance if historical balances remain non-negative.")
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                scope.launch {
                                    when (val res = viewModel.deleteEntry(targetEntry.id)) {
                                        is AppResult.Success -> bannerError = null
                                        is AppResult.Failure -> bannerError = res.error.userMessage
                                    }
                                    deletingEntry = null
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                            ),
                            modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                        ) {
                            Text("Delete")
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { deletingEntry = null },
                            modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                        ) {
                            Text("Cancel")
                        }
                    },
                )
            }
        }
    }
}

