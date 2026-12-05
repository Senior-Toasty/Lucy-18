package com.lucy.app.ui.goals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lucy.app.core.analytics.GoalDeadlineUrgency
import com.lucy.app.core.analytics.GoalPaceEstimate
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.money.CurrencyFormatter
import com.lucy.app.core.time.DateLabelFormatter
import com.lucy.app.data.local.GoalEntity
import com.lucy.app.data.local.GoalEntryEntity
import com.lucy.app.data.repository.GoalMutationOutcome
import com.lucy.app.ui.components.CircularProgressRing
import com.lucy.app.ui.components.ContributeWithdrawGoalSheet
import com.lucy.app.ui.components.CreateEditGoalSheet
import com.lucy.app.ui.components.EditGoalEntrySheet
import com.lucy.app.ui.components.GoalMilestonesDetailCard
import com.lucy.app.ui.components.GoalStyleCatalog
import com.lucy.app.ui.components.Lucy2
import com.lucy.app.ui.components.Lucy2Card
import com.lucy.app.ui.components.Lucy2Header
import com.lucy.app.ui.components.Lucy2Money
import com.lucy.app.ui.components.Lucy2PrimaryButton
import com.lucy.app.ui.components.Lucy2ProgressBar
import com.lucy.app.ui.components.Lucy2SecondaryButton
import com.lucy.app.ui.components.Lucy2SectionHeader
import com.lucy.app.ui.components.Lucy2StatusPill
import com.lucy.app.ui.components.LucyDimens
import com.lucy.app.ui.components.LucyErrorState
import com.lucy.app.ui.components.LucyFeedbackBanner
import com.lucy.app.ui.components.LucyGroupedSection
import com.lucy.app.ui.components.LucyHairlineDivider
import com.lucy.app.ui.components.LucyHeroSurface
import com.lucy.app.ui.components.LucyLoadingState
import com.lucy.app.ui.components.LucySectionHeader
import com.lucy.app.ui.components.LucyStatusTag
import com.lucy.app.ui.theme.LocalDarkTheme
import com.lucy.app.ui.theme.LucyMono
import com.lucy.app.ui.theme.LocalLucySemanticColors
import com.lucy.app.ui.theme.LocalLucyTonalColors
import com.lucy.app.ui.theme.tabular
import kotlinx.coroutines.launch
import uniffi.lucy_core.GoalStatus

@Composable
fun GoalDetailScreen(
    onNavigateBack: () -> Unit,
    viewModel: GoalDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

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
            GoalDetailContent(
                state = state,
                onNavigateBack = onNavigateBack,
                onRecordGoalReview = viewModel::recordGoalReview,
                onUpdateGoal = viewModel::updateGoal,
                onContribute = viewModel::contribute,
                onWithdraw = viewModel::withdraw,
                onEditEntry = viewModel::editEntry,
                onDeleteEntry = viewModel::deleteEntry,
                onArchiveGoal = viewModel::archiveGoal,
                onRestoreGoal = viewModel::restoreGoal,
                onDeleteGoal = viewModel::deleteGoal,
            )
        }
    }
}

@Composable
fun GoalDetailContent(
    state: GoalDetailUiState.Ready,
    onNavigateBack: () -> Unit,
    onRecordGoalReview: suspend () -> Unit = {},
    onUpdateGoal: suspend (
        name: String,
        description: String?,
        targetInput: String,
        deadlineDate: String?,
        icon: String,
        colorHex: String,
    ) -> AppResult<GoalEntity>,
    onContribute: suspend (entryId: String, amountInput: String, note: String?) -> AppResult<GoalMutationOutcome>,
    onWithdraw: suspend (entryId: String, amountInput: String, note: String?) -> AppResult<GoalMutationOutcome>,
    onEditEntry: suspend (entryId: String, newAmountInput: String, newNote: String?) -> AppResult<GoalMutationOutcome>,
    onDeleteEntry: suspend (entryId: String) -> AppResult<GoalMutationOutcome>,
    onArchiveGoal: suspend () -> AppResult<Unit>,
    onRestoreGoal: suspend () -> AppResult<Unit>,
    onDeleteGoal: suspend () -> AppResult<Unit>,
) {
    val scope = rememberCoroutineScope()

    var showEditGoal by rememberSaveable { mutableStateOf(false) }
    var showContribute by rememberSaveable { mutableStateOf(false) }
    var showWithdraw by rememberSaveable { mutableStateOf(false) }
    var showDeleteGoalDialog by rememberSaveable { mutableStateOf(false) }
    var isDeletingGoal by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<GoalEntryEntity?>(null) }
    var deletingEntry by remember { mutableStateOf<GoalEntryEntity?>(null) }
    var bannerError by rememberSaveable { mutableStateOf<String?>(null) }

    val detail = state.detail
    val goal = detail.goal
    LaunchedEffect(goal.id) {
        onRecordGoalReview()
    }
    val summary = detail.summary
    val isArchived = summary.status == GoalStatus.ARCHIVED
    val semanticColors = LocalLucySemanticColors.current
    val tonal = LocalLucyTonalColors.current
    val isDark = LocalDarkTheme.current
    val accent = GoalStyleCatalog.parseHexColor(goal.color)
    val iconOption = GoalStyleCatalog.iconFor(goal.icon)

    val savedText = CurrencyFormatter.formatMinor(summary.balanceMinor, goal.currency, state.currencies)
    val targetText = CurrencyFormatter.formatMinor(summary.targetMinor, goal.currency, state.currencies)
    val remainingText = CurrencyFormatter.formatMinor(summary.remainingMinor, goal.currency, state.currencies)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("goal_detail_list"),
        contentPadding = PaddingValues(
            start = LucyDimens.ScreenHorizontal,
            end = LucyDimens.ScreenHorizontal,
            top = LucyDimens.ScreenVertical,
            bottom = 96.dp,
        ),
                verticalArrangement = Arrangement.spacedBy(LucyDimens.SectionGap),
            ) {
                item(key = "goal_detail_header") {
                    Lucy2Header(title = goal.name, onBack = onNavigateBack)
                }

                item {
                    Lucy2Card(contentPadding = PaddingValues(24.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(Lucy2.RadiusTile),
                                    color = accent.copy(alpha = 0.14f),
                                    modifier = Modifier.size(64.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(iconOption.icon, contentDescription = null, tint = accent, modifier = Modifier.size(30.dp))
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = goal.name,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = goal.deadlineDate?.let {
                                            "Target date: ${DateLabelFormatter.formatReadableDate(it)}"
                                        } ?: "No target date",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Lucy2StatusPill(
                                text = "${summary.progressPercent}%",
                                containerColor = tonal.containerLow,
                                contentColor = MaterialTheme.colorScheme.primary,
                            )
                        }

                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Lucy2Money(text = savedText, large = true)
                            Text(
                                text = "of $targetText",
                                style = LucyMono.Small,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Lucy2ProgressBar(
                            progress = (summary.progressBps.toInt().coerceIn(0, 10_000)) / 10_000f,
                            color = accent,
                            height = 12.dp,
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (isArchived) "Archived (ledger preserved)"
                                else "$remainingText remaining",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val weeks = state.paceEstimate?.estimatedWeeklyNeededMinor
                                ?.takeIf { it > 0L }
                                ?.let { (summary.remainingMinor + it - 1) / it }
                            if (weeks != null) {
                                Text(
                                    text = "Est. $weeks ${if (weeks == 1L) "week" else "weeks"} left",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (!goal.description.isNullOrBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = goal.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (!isArchived) {
                            Spacer(Modifier.height(16.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Lucy2PrimaryButton(
                                    label = "Add money",
                                    onClick = {
                                        bannerError = null
                                        showContribute = true
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                Lucy2SecondaryButton(
                                    label = "Withdraw",
                                    enabled = summary.balanceMinor > 0L,
                                    onClick = {
                                        bannerError = null
                                        showWithdraw = true
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Lucy2SecondaryButton(
                                label = "Edit goal",
                                onClick = {
                                    bannerError = null
                                    showEditGoal = true
                                },
                                modifier = Modifier.weight(1f),
                            )
                            Lucy2SecondaryButton(
                                label = if (isArchived) "Restore" else "Archive",
                                onClick = {
                                    scope.launch {
                                        val res = if (isArchived) onRestoreGoal() else onArchiveGoal()
                                        when (res) {
                                            is AppResult.Success -> bannerError = null
                                            is AppResult.Failure -> bannerError = res.error.userMessage
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // Goal Progress & Pace Insight Card
                state.paceEstimate?.let { pace ->
                    item {
                        GoalPaceInsightCard(
                            pace = pace,
                            currency = goal.currency,
                            savedText = savedText,
                            targetText = targetText,
                            remainingText = remainingText,
                            entryCount = detail.entries.size,
                            isArchived = isArchived,
                            currencies = state.currencies,
                        )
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
                    Lucy2SectionHeader(
                        title = "Contribution history",
                        subtitle = if (isArchived) "Preserved read-only while archived" else "${detail.entries.size} recorded",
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
                            color = tonal.cardElevated,
                            shadowElevation = if (isDark) 0.dp else 1.5.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                                    LucyHairlineDivider(insetStart = 16.dp)
                                }
                            }
                        }
                    }
                }

                item(key = "goal_detail_delete_footer") {
                    OutlinedButton(
                        onClick = {
                            bannerError = null
                            showDeleteGoalDialog = true
                        },
                        shape = RoundedCornerShape(LucyDimens.InputRadius),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .testTag("goal_detail_delete_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text("Delete Goal", modifier = Modifier.padding(start = 6.dp))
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
                        onUpdateGoal(name, desc, targetInput, deadline, icon, color)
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
                        onContribute(entryId, amountInput, note)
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
                        onWithdraw(entryId, amountInput, note)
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
                        onEditEntry(entryId, newAmountInput, newNote)
                    },
                    onDismiss = { editingEntry = null },
                )
            }

            if (showDeleteGoalDialog) {
                AlertDialog(
                    onDismissRequest = { if (!isDeletingGoal) showDeleteGoalDialog = false },
                    containerColor = tonal.cardElevated,
                    shape = RoundedCornerShape(24.dp),
                    title = { Text("Delete \"${goal.name}\"?") },
                    text = {
                        Text(
                            "This permanently deletes this goal, its $savedText goal balance, and ${detail.entries.size} ledger entries. Regular transactions and previously earned XP or coins stay untouched.",
                        )
                    },
                    confirmButton = {
                        Button(
                            enabled = !isDeletingGoal,
                            onClick = {
                                if (isDeletingGoal) return@Button
                                isDeletingGoal = true
                                scope.launch {
                                    when (val res = onDeleteGoal()) {
                                        is AppResult.Success -> {
                                            isDeletingGoal = false
                                            showDeleteGoalDialog = false
                                            onNavigateBack()
                                        }
                                        is AppResult.Failure -> {
                                            isDeletingGoal = false
                                            showDeleteGoalDialog = false
                                            bannerError = res.error.userMessage
                                        }
                                    }
                                }
                            },
                            shape = RoundedCornerShape(LucyDimens.InputRadius),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                .testTag("confirm_delete_goal_button"),
                        ) {
                            Text(if (isDeletingGoal) "Deleting…" else "Delete Goal")
                        }
                    },
                    dismissButton = {
                        TextButton(
                            enabled = !isDeletingGoal,
                            onClick = { showDeleteGoalDialog = false },
                            modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                        ) {
                            Text("Cancel")
                        }
                    },
                )
            }

            if (deletingEntry != null) {
                val targetEntry = deletingEntry!!
                AlertDialog(
                    onDismissRequest = { deletingEntry = null },
                    containerColor = tonal.cardElevated,
                    shape = RoundedCornerShape(24.dp),
                    title = { Text("Delete ledger entry?") },
                    text = {
                        Text("This entry will be removed from the goal balance if historical balances remain non-negative.")
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                scope.launch {
                                    when (val res = onDeleteEntry(targetEntry.id)) {
                                        is AppResult.Success -> bannerError = null
                                        is AppResult.Failure -> bannerError = res.error.userMessage
                                    }
                                    deletingEntry = null
                                }
                            },
                            shape = RoundedCornerShape(LucyDimens.InputRadius),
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

@Composable
private fun GoalPaceInsightCard(
    pace: GoalPaceEstimate,
    currency: String,
    savedText: String,
    targetText: String,
    remainingText: String,
    entryCount: Int,
    isArchived: Boolean,
    currencies: List<uniffi.lucy_core.CurrencyInfo>,
) {
    val semantic = LocalLucySemanticColors.current
    LucyGroupedSection(
        modifier = Modifier.testTag("goal_pace_insight_card"),
        contentPadding = PaddingValues(LucyDimens.CardPadding),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LucySectionHeader(title = "Progress & Deadline Guide")

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                LucyStatusTag(
                    text = "Recorded fact",
                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    contentColor = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Saved $savedText of $targetText across $entryCount ${if (entryCount == 1) "entry" else "entries"} ($remainingText left).",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
            }

            if (pace.nextMilestonePercent != null && pace.remainingToNextMilestoneMinor != null && !isArchived) {
                val nextMilestoneAmt = CurrencyFormatter.formatMinor(
                    pace.remainingToNextMilestoneMinor,
                    currency,
                    currencies,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    LucyStatusTag(
                        text = "Recorded fact",
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        contentColor = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "$nextMilestoneAmt away from your next ${pace.nextMilestonePercent}% milestone.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (!isArchived && pace.remainingMinor > 0L) {
                when {
                    pace.urgency == GoalDeadlineUrgency.OVERDUE -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            LucyStatusTag(
                                text = "Suggestion",
                                containerColor = semantic.warning.copy(alpha = 0.16f),
                                contentColor = semantic.warning,
                            )
                            Text(
                                text = "This goal's target date has passed (${pace.deadlineStatusLabel}). Consider updating the deadline in Edit Goal or contributing when your cashflow allows.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    pace.urgency == GoalDeadlineUrgency.DUE_TODAY -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            LucyStatusTag(
                                text = "Suggestion",
                                containerColor = semantic.warning.copy(alpha = 0.16f),
                                contentColor = semantic.warning,
                            )
                            Text(
                                text = "Target date is today with $remainingText remaining. Contribute only if comfortable, or extend the deadline to keep your plan realistic.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    pace.estimatedDailyNeededMinor != null -> {
                        val dailyText = CurrencyFormatter.formatMinor(
                            pace.estimatedDailyNeededMinor,
                            currency,
                            currencies,
                        )
                        val estimateSentence = if (pace.estimatedWeeklyNeededMinor != null) {
                            val weeklyText = CurrencyFormatter.formatMinor(
                                pace.estimatedWeeklyNeededMinor,
                                currency,
                                currencies,
                            )
                            "To reach $targetText in ${pace.daysRemaining} days, you would need about $weeklyText/week (or $dailyText/day)."
                        } else {
                            "To reach $targetText in ${pace.daysRemaining} days, you would need about $dailyText/day."
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            LucyStatusTag(
                                text = "Estimate",
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(
                                text = estimateSentence,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    else -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            LucyStatusTag(
                                text = "Suggestion",
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            Text(
                                text = "No deadline set yet. Adding a target date in Edit Goal lets Lucy estimate a weekly saving pace.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}
