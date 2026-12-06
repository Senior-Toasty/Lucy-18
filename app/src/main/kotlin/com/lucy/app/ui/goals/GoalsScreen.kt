package com.lucy.app.ui.goals

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lucy.app.MainUiState
import com.lucy.app.core.analytics.GoalDeadlineUrgency
import com.lucy.app.core.analytics.GoalOrganizationFilter
import com.lucy.app.core.analytics.GoalOrganizer
import com.lucy.app.core.analytics.GoalPaceEstimate
import com.lucy.app.core.analytics.GoalSortOption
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
import com.lucy.app.ui.components.Lucy2
import com.lucy.app.ui.components.Lucy2AppShellHeader
import com.lucy.app.ui.components.Lucy2Card
import com.lucy.app.ui.components.Lucy2Money
import com.lucy.app.ui.components.Lucy2PrimaryButton
import com.lucy.app.ui.components.Lucy2ProgressBar
import com.lucy.app.ui.components.Lucy2SectionHeader
import com.lucy.app.ui.components.Lucy2SecondaryButton
import com.lucy.app.ui.components.Lucy2StatusPill
import com.lucy.app.ui.components.Lucy2TextButton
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
import com.lucy.app.ui.components.lucyPillChipColors
import com.lucy.app.ui.components.lucyTonalFieldColors
import com.lucy.app.ui.theme.LucyMono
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
    shellState: MainUiState.Ready? = null,
    onOpenCurrency: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onToggleTheme: () -> Unit = {},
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
        onDeleteGoal = viewModel::deleteGoal,
        onSearchQueryChange = viewModel::setSearchQuery,
        onFilterChange = viewModel::setFilter,
        onSortChange = viewModel::setSortOption,
        onClearFilters = viewModel::clearFilters,
        shellState = shellState,
        onOpenCurrency = onOpenCurrency,
        onOpenSettings = onOpenSettings,
        onToggleTheme = onToggleTheme,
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
    onDeleteGoal: suspend (goalId: String) -> AppResult<Unit> = { AppResult.Success(Unit) },
    onSearchQueryChange: (String) -> Unit = {},
    onFilterChange: (GoalOrganizationFilter) -> Unit = {},
    onSortChange: (GoalSortOption) -> Unit = {},
    onClearFilters: () -> Unit = {},
    shellState: MainUiState.Ready? = null,
    onOpenCurrency: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onToggleTheme: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var ledgerRequest by remember { mutableStateOf<LedgerSheetRequest?>(null) }
    var deletingGoal by remember { mutableStateOf<GoalWithSummary?>(null) }
    var isDeletingGoal by remember { mutableStateOf(false) }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var showCreateLocal by rememberSaveable { mutableStateOf(false) }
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
            val semanticColors = LocalLucySemanticColors.current
            val hasAnyGoals = state.totalGoalsCount > 0
            val visibleGoalsCount = state.activeGoals.size + state.completedGoals.size + state.archivedGoals.size
            val hasActiveFilters = state.searchQuery.isNotBlank() ||
                state.filter != GoalOrganizationFilter.ALL ||
                state.sortOption != GoalSortOption.RECENT

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("goals_lazy_column"),
                contentPadding = PaddingValues(
                    horizontal = LucyDimens.ScreenHorizontal,
                    vertical = LucyDimens.ScreenVertical,
                ),
                verticalArrangement = Arrangement.spacedBy(LucyDimens.SectionGap),
            ) {
                if (shellState != null) {
                    item {
                        Lucy2AppShellHeader(
                            greeting = shellState.companionBrief?.greeting
                                ?: greetingFor(shellState.hourOfDay, shellState.profile?.displayName),
                            level = shellState.levelInfo?.level?.toInt() ?: 1,
                            coins = shellState.totalCoins,
                            currency = shellState.activeCurrency,
                            expression = shellState.companionBrief?.expression ?: LucyExpression.HAPPY,
                            onProfileClick = onOpenSettings,
                            onCurrencyClick = onOpenCurrency,
                            onToggleTheme = onToggleTheme,
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Financial goals",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${state.activeGoals.size} active · ${state.completedGoals.size} completed",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Lucy2PrimaryButton(
                            label = "New goal",
                            onClick = { showCreateLocal = true },
                            icon = Icons.Outlined.Add,
                        )
                    }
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

                // Total allocated to goals
                item {
                    val overall = state.overallSavings
                    Lucy2Card(contentPadding = PaddingValues(24.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Total allocated to goals",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Lucy2StatusPill(
                                text = if (overall != null) "${overall.activeGoalsCount} active" else "No goals yet",
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        val savedActive = overall?.let {
                            CurrencyFormatter.formatMinor(it.totalSavedActiveMinor, it.currency, state.currencies)
                        } ?: CurrencyFormatter.formatMinor(0L, state.activeCurrency, state.currencies)
                        Lucy2Money(text = savedActive, large = true)
                        Spacer(Modifier.height(6.dp))
                        val weeklyPace = state.activeGoals.sumOf { goal ->
                            state.paceByGoalId[goal.goal.id]?.estimatedWeeklyNeededMinor ?: 0L
                        }
                        Text(
                            text = if (weeklyPace > 0L) {
                                "Estimated pace: ${
                                    CurrencyFormatter.formatMinor(weeklyPace, state.activeCurrency, state.currencies)
                                }/week based on your active deadlines."
                            } else {
                                "Add a contribution to keep your goals moving."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (overall != null) {
                            Spacer(Modifier.height(12.dp))
                            Lucy2ProgressBar(
                                progress = overall.overallProgressBps.toInt().coerceIn(0, 10_000) / 10_000f,
                                height = 10.dp,
                            )
                        }
                    }
                }

                // Upcoming & Overdue Deadlines Highlight Card
                if (state.upcomingDeadlineGoals.isNotEmpty() && state.searchQuery.isBlank()) {
                    item {
                        val previewDeadlines = state.upcomingDeadlineGoals.take(3)
                        LucyGroupedSection(
                            modifier = Modifier.testTag("goals_deadlines_card"),
                            contentPadding = PaddingValues(LucyDimens.CardPadding),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Schedule,
                                            contentDescription = null,
                                            tint = if (state.overdueCount > 0) {
                                                semanticColors.warning
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            },
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = "Upcoming Deadlines (${state.upcomingDeadlineGoals.size})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    if (state.overdueCount > 0) {
                                        LucyStatusTag(
                                            text = "${state.overdueCount} overdue",
                                            containerColor = semanticColors.warning.copy(alpha = 0.16f),
                                            contentColor = semanticColors.warning,
                                        )
                                    } else if (state.dueSoonCount > 0) {
                                        LucyStatusTag(
                                            text = "${state.dueSoonCount} due soon",
                                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                            contentColor = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }

                                previewDeadlines.forEachIndexed { idx, deadlineItem ->
                                    val pace = state.paceByGoalId[deadlineItem.goal.id]
                                        ?: GoalOrganizer.evaluateDeadlineAndPace(deadlineItem, state.todayIsoDate)
                                    val deadlineIso = deadlineItem.goal.deadlineDate ?: state.todayIsoDate
                                    val statusText = pace.deadlineStatusLabel
                                        ?: DateLabelFormatter.deadlineStatusLabel(deadlineIso, state.todayIsoDate)
                                    val urgent = pace.urgency == GoalDeadlineUrgency.OVERDUE ||
                                        pace.urgency == GoalDeadlineUrgency.DUE_TODAY
                                    val remainingText = CurrencyFormatter.formatMinor(
                                        deadlineItem.summary.remainingMinor,
                                        deadlineItem.goal.currency,
                                        state.currencies,
                                    )
                                    val paceNote = when {
                                        pace.estimatedWeeklyNeededMinor != null -> {
                                            val wk = CurrencyFormatter.formatMinor(
                                                pace.estimatedWeeklyNeededMinor,
                                                deadlineItem.goal.currency,
                                                state.currencies,
                                            )
                                            "Est. ~$wk/wk needed"
                                        }
                                        pace.estimatedDailyNeededMinor != null -> {
                                            val dy = CurrencyFormatter.formatMinor(
                                                pace.estimatedDailyNeededMinor,
                                                deadlineItem.goal.currency,
                                                state.currencies,
                                            )
                                            "Est. ~$dy/day needed"
                                        }
                                        else -> DateLabelFormatter.formatReadableDate(deadlineIso)
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                            .clickable { onOpenGoalDetail(deadlineItem.goal.id) }
                                            .padding(vertical = 4.dp),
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
                                                text = deadlineItem.goal.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "$remainingText remaining · $paceNote",
                                                style = MaterialTheme.typography.labelSmall.tabular(),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        LucyStatusTag(
                                            text = statusText,
                                            containerColor = (if (urgent) semanticColors.warning else MaterialTheme.colorScheme.primary).copy(alpha = 0.14f),
                                            contentColor = if (urgent) semanticColors.warning else MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    if (idx < previewDeadlines.lastIndex) {
                                        LucyHairlineDivider()
                                    }
                                }
                            }
                        }
                    }
                }

                // Organization Bar (Search, Filter & Sort)
                if (hasAnyGoals) {
                    item {
                        val pillColors = lucyPillChipColors()
                        LucyGroupedSection(contentPadding = PaddingValues(14.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = state.searchQuery,
                                    onValueChange = onSearchQueryChange,
                                    placeholder = { Text("Search goals by name or currency") },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.Search, contentDescription = null)
                                    },
                                    trailingIcon = {
                                        if (state.searchQuery.isNotEmpty()) {
                                            IconButton(
                                                onClick = { onSearchQueryChange("") },
                                                modifier = Modifier.defaultMinSize(
                                                    minWidth = LucyDimens.MinTouchTarget,
                                                    minHeight = LucyDimens.MinTouchTarget,
                                                ),
                                            ) {
                                                Icon(Icons.Outlined.Clear, contentDescription = "Clear goal search")
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                                    colors = lucyTonalFieldColors(),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("goals_search_field"),
                                )

                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    items(GoalOrganizationFilter.entries, key = { it.name }) { option ->
                                        FilterChip(
                                            selected = state.filter == option,
                                            onClick = { onFilterChange(option) },
                                            label = { Text(option.label) },
                                            shape = CircleShape,
                                            colors = pillColors,
                                            border = null,
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                                .testTag("goal_filter_${option.name}"),
                                        )
                                    }
                                }

                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    item(key = "sort_label") {
                                        Text(
                                            text = "Sort:",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    items(GoalSortOption.entries, key = { it.name }) { sort ->
                                        FilterChip(
                                            selected = state.sortOption == sort,
                                            onClick = { onSortChange(sort) },
                                            label = { Text(sort.label) },
                                            shape = CircleShape,
                                            colors = pillColors,
                                            border = null,
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                                .testTag("goal_sort_${sort.name}"),
                                        )
                                    }
                                }

                                if (hasActiveFilters) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Showing $visibleGoalsCount of ${state.totalGoalsCount} goals",
                                            style = MaterialTheme.typography.labelSmall.tabular(),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        TextButton(
                                            onClick = onClearFilters,
                                            modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                        ) {
                                            Text("Reset")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (!hasAnyGoals) {
                    item {
                        LucyEmptyStateCard(
                            title = "No goals yet",
                            message = "Start with one small target—like an emergency cushion or weekend trip—and Lucy will track your real progress.",
                            expression = LucyExpression.ENCOURAGING,
                            actionLabel = "Create first goal",
                            onAction = { showCreateLocal = true },
                        )
                    }
                } else if (visibleGoalsCount == 0) {
                    item {
                        LucyEmptyStateCard(
                            title = "No matching goals",
                            message = "Try adjusting your search or filter selection.",
                            expression = LucyExpression.THINKING,
                            actionLabel = "Reset Filters",
                            onAction = onClearFilters,
                        )
                    }
                }

                if (state.activeGoals.isNotEmpty()) {
                    item {
                        Lucy2SectionHeader(title = "Active goals")
                    }
                    items(state.activeGoals, key = { it.goal.id }) { item ->
                        val pace = state.paceByGoalId[item.goal.id]
                            ?: GoalOrganizer.evaluateDeadlineAndPace(item, state.todayIsoDate)
                        GoalCard(
                            item = item,
                            paceEstimate = pace,
                            todayIsoDate = state.todayIsoDate,
                            currencies = state.currencies,
                            onClick = { onOpenGoalDetail(item.goal.id) },
                            onContribute = { ledgerRequest = LedgerSheetRequest(item, isWithdrawal = false) },
                            onWithdraw = { ledgerRequest = LedgerSheetRequest(item, isWithdrawal = true) },
                            onRequestDelete = { deletingGoal = item },
                        )
                    }
                }

                if (state.completedGoals.isNotEmpty()) {
                    item {
                        Lucy2SectionHeader(title = "Completed milestones")
                    }
                    items(state.completedGoals, key = { it.goal.id }) { item ->
                        val pace = state.paceByGoalId[item.goal.id]
                            ?: GoalOrganizer.evaluateDeadlineAndPace(item, state.todayIsoDate)
                        GoalCard(
                            item = item,
                            paceEstimate = pace,
                            todayIsoDate = state.todayIsoDate,
                            currencies = state.currencies,
                            onClick = { onOpenGoalDetail(item.goal.id) },
                            onContribute = { ledgerRequest = LedgerSheetRequest(item, isWithdrawal = false) },
                            onWithdraw = { ledgerRequest = LedgerSheetRequest(item, isWithdrawal = true) },
                            onRequestDelete = { deletingGoal = item },
                        )
                    }
                }

                if (state.archivedGoals.isNotEmpty()) {
                    val archivedExpanded = showArchived || state.filter == GoalOrganizationFilter.ARCHIVED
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
                                    imageVector = if (archivedExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = if (archivedExpanded) "Collapse archived" else "Expand archived",
                                )
                            }
                            if (archivedExpanded) {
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
                                            onRequestDelete = { deletingGoal = item },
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

            if (showCreateGoalSheet || showCreateLocal) {
                CreateEditGoalSheet(
                    existing = null,
                    defaultCurrency = state.activeCurrency,
                    todayIsoDate = state.todayIsoDate,
                    currencies = state.currencies,
                    onSave = { id, name, desc, targetInput, currency, deadline, icon, color ->
                        onCreateGoal(id, name, desc, targetInput, currency, deadline, icon, color)
                    },
                    onDismiss = {
                        showCreateLocal = false
                        onDismissCreateGoalSheet()
                    },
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

            if (deletingGoal != null) {
                val targetGoal = deletingGoal!!
                val savedFormatted = CurrencyFormatter.formatMinor(
                    targetGoal.summary.balanceMinor,
                    targetGoal.goal.currency,
                    state.currencies,
                )
                AlertDialog(
                    onDismissRequest = { if (!isDeletingGoal) deletingGoal = null },
                    title = { Text("Delete \"${targetGoal.goal.name}\"?") },
                    text = {
                        Text(
                            "This permanently removes this goal, its $savedFormatted goal balance, and ${targetGoal.activeEntryCount} dedicated ledger entries. Regular transactions and previously earned XP or coins stay untouched.",
                        )
                    },
                    confirmButton = {
                        Button(
                            enabled = !isDeletingGoal,
                            onClick = {
                                if (isDeletingGoal) return@Button
                                isDeletingGoal = true
                                scope.launch {
                                    when (val res = onDeleteGoal(targetGoal.goal.id)) {
                                        is AppResult.Success -> actionError = null
                                        is AppResult.Failure -> actionError = res.error.userMessage
                                    }
                                    isDeletingGoal = false
                                    deletingGoal = null
                                }
                            },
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
                            onClick = { deletingGoal = null },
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

@Composable
private fun GoalCard(
    item: GoalWithSummary,
    paceEstimate: GoalPaceEstimate,
    todayIsoDate: String,
    currencies: List<uniffi.lucy_core.CurrencyInfo>,
    onClick: () -> Unit,
    onContribute: () -> Unit,
    onWithdraw: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val semanticColors = LocalLucySemanticColors.current
    val accent = GoalStyleCatalog.parseHexColor(item.goal.color)
    val iconOption = GoalStyleCatalog.iconFor(item.goal.icon)
    val savedText = CurrencyFormatter.formatMinor(item.summary.balanceMinor, item.goal.currency, currencies)
    val targetText = CurrencyFormatter.formatMinor(item.summary.targetMinor, item.goal.currency, currencies)
    val progress = (item.summary.progressBps.toInt().coerceIn(0, 10_000)) / 10_000f
    val isUrgentDeadline = paceEstimate.urgency == GoalDeadlineUrgency.OVERDUE ||
        paceEstimate.urgency == GoalDeadlineUrgency.DUE_TODAY
    val statusText = when {
        item.summary.status == uniffi.lucy_core.GoalStatus.COMPLETED -> "Complete"
        isUrgentDeadline -> "Needs attention"
        else -> "On track"
    }
    val nextMilestonePct = listOf(25, 50, 75, 100).firstOrNull {
        item.summary.balanceMinor * 100L < item.goal.targetMinor * it
    }
    val amountToNextMilestone = nextMilestonePct?.let {
        (item.goal.targetMinor * it / 100L) - item.summary.balanceMinor
    }?.coerceAtLeast(0L)
    val addLabel = amountToNextMilestone?.takeIf { it > 0L }?.let {
        "Add ${CurrencyFormatter.formatMinor(it, item.goal.currency, currencies)}"
    } ?: "Add money"

    Lucy2Card(
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag("goal_card_${item.goal.id}"),
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(Lucy2.RadiusTile),
                    color = accent.copy(alpha = 0.14f),
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(iconOption.icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = item.goal.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = item.goal.deadlineDate?.let { "Target: ${shortDate(it)}" } ?: "No target date",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Lucy2StatusPill(
                text = statusText,
                containerColor = (if (isUrgentDeadline) semanticColors.warning else MaterialTheme.colorScheme.primary)
                    .copy(alpha = 0.14f),
                contentColor = if (isUrgentDeadline) semanticColors.warning else MaterialTheme.colorScheme.primary,
            )
            IconButton(
                onClick = onRequestDelete,
                modifier = Modifier
                    .defaultMinSize(minWidth = LucyDimens.MinTouchTarget, minHeight = LucyDimens.MinTouchTarget)
                    .testTag("delete_goal_button_${item.goal.id}"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Delete ${item.goal.name}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Lucy2Money(text = savedText)
            Text(
                text = "${item.summary.progressPercent}% of $targetText",
                style = LucyMono.Small,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(8.dp))
        Lucy2ProgressBar(progress = progress, color = accent, height = 10.dp)

        Spacer(Modifier.height(12.dp))
        GoalMilestonesStrip(milestones = item.milestones, accentColor = accent)
        if (nextMilestonePct != null && amountToNextMilestone != null && amountToNextMilestone > 0L) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "$nextMilestonePct% milestone: ${
                    CurrencyFormatter.formatMinor(amountToNextMilestone, item.goal.currency, currencies)
                } away",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Lucy2PrimaryButton(
                label = addLabel,
                onClick = onContribute,
                modifier = Modifier
                    .weight(1f)
                    .testTag("goal_quick_add"),
            )
            Lucy2SecondaryButton(label = "Edit goal", onClick = onClick, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun ArchivedGoalRow(
    item: GoalWithSummary,
    currencies: List<uniffi.lucy_core.CurrencyInfo>,
    onClick: () -> Unit,
    onRestore: () -> Unit,
    onRequestDelete: () -> Unit,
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
        Row(verticalAlignment = Alignment.CenterVertically) {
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
            IconButton(
                onClick = onRequestDelete,
                modifier = Modifier.defaultMinSize(
                    minWidth = LucyDimens.MinTouchTarget,
                    minHeight = LucyDimens.MinTouchTarget,
                ),
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Delete ${item.goal.name}",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}


private fun shortDate(isoDate: String): String = runCatching {
    val normalized = com.lucy.app.core.time.IsoDateValidator.normalizeAndValidate(isoDate) ?: return@runCatching isoDate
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
    java.text.SimpleDateFormat("MMM d", java.util.Locale.getDefault()).format(cal.time)
}.getOrDefault(isoDate)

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
