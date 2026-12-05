package com.lucy.app.ui.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lucy.app.MainUiState
import com.lucy.app.core.analytics.LucyExpression
import com.lucy.app.core.analytics.TransactionGroupingMode
import com.lucy.app.core.analytics.TransactionPeriodFilter
import com.lucy.app.core.analytics.TransactionSortOption
import com.lucy.app.core.money.CurrencyFormatter
import com.lucy.app.core.time.DateLabelFormatter
import com.lucy.app.data.local.CategoryEntity
import com.lucy.app.data.local.TransactionEntity
import com.lucy.app.ui.components.AddEditTransactionSheet
import com.lucy.app.ui.components.CategoryManagerSheet
import com.lucy.app.ui.components.Lucy2
import com.lucy.app.ui.components.Lucy2AppShellHeader
import com.lucy.app.ui.components.Lucy2Card
import com.lucy.app.ui.components.Lucy2Chip
import com.lucy.app.ui.components.Lucy2IconButton
import com.lucy.app.ui.components.Lucy2PrimaryButton
import com.lucy.app.ui.components.Lucy2TextField
import com.lucy.app.ui.components.Lucy2TextButton
import com.lucy.app.ui.components.LucyErrorState
import com.lucy.app.ui.components.LucyLoadingState
import com.lucy.app.ui.theme.LucyMono
import com.lucy.app.ui.theme.LocalLucySemanticColors
import com.lucy.app.ui.theme.LocalLucyTonalColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    onOpenAddTransaction: () -> Unit,
    shellState: MainUiState.Ready? = null,
    onOpenCurrency: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onToggleTheme: () -> Unit = {},
    viewModel: TransactionsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var editingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }
    var showCategoryManager by rememberSaveable { mutableStateOf(false) }
    var showAdvancedFilters by rememberSaveable { mutableStateOf(false) }

    when (val state = uiState) {
        TransactionsUiState.Loading -> LucyLoadingState(message = "Loading your transactions…")

        is TransactionsUiState.Error -> LucyErrorState(message = state.error.userMessage, actionLabel = null)

        is TransactionsUiState.Ready -> {
            val semanticColors = LocalLucySemanticColors.current
            val categoryById = remember(state.categories) { state.categories.associateBy { it.id } }
            val hasActiveFilters = state.searchQuery.isNotBlank() ||
                state.typeFilter != TransactionTypeFilter.ALL ||
                state.selectedCategoryId != null ||
                state.periodFilter != TransactionPeriodFilter.ALL ||
                state.selectedCurrencyFilter != null
            val incomeCount = state.filteredTransactions.count { it.kind == "income" }
            val expenseCount = state.filteredTransactions.count { it.kind != "income" }
            val topCategories = remember(state.filteredTransactions, state.categories) {
                state.filteredTransactions
                    .mapNotNull { it.categoryId }
                    .groupingBy { it }
                    .eachCount()
                    .entries
                    .sortedByDescending { it.value }
                    .take(2)
                    .mapNotNull { entry -> categoryById[entry.key]?.let { it to entry.value } }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = Lucy2.PageMargin,
                    end = Lucy2.PageMargin,
                    top = 24.dp,
                    bottom = 28.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (shellState != null) {
                    item(key = "txn_shell_header") {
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

                item(key = "txn_title") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Transactions",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${state.filteredTransactions.size} entries",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Lucy2IconButton(
                            icon = Icons.Outlined.Tune,
                            contentDescription = "Manage categories",
                            onClick = { showCategoryManager = true },
                        )
                    }
                }

                item(key = "txn_search") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Lucy2TextField(
                            value = state.searchQuery,
                            onValueChange = viewModel::setSearchQuery,
                            label = "Search transactions",
                            placeholder = "Merchant, note, category",
                            leadingIcon = Icons.Outlined.Search,
                            trailing = {
                                if (state.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                        Icon(Icons.Outlined.Clear, contentDescription = "Clear search")
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("txn_search_field"),
                        )
                        Lucy2IconButton(
                            icon = Icons.Outlined.FilterList,
                            contentDescription = "More filters",
                            onClick = { showAdvancedFilters = true },
                            modifier = Modifier.testTag("txn_advanced_filters_button"),
                        )
                    }
                }

                item(key = "txn_chips") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(end = 8.dp),
                    ) {
                        item(key = "chip_all") {
                            Lucy2Chip(
                                label = "All (${state.filteredTransactions.size})",
                                selected = state.typeFilter == TransactionTypeFilter.ALL && state.selectedCategoryId == null,
                                onClick = {
                                    viewModel.setTypeFilter(TransactionTypeFilter.ALL)
                                    state.selectedCategoryId?.let(viewModel::toggleCategoryFilter)
                                },
                                modifier = Modifier.testTag("txn_type_ALL"),
                            )
                        }
                        item(key = "chip_spend") {
                            Lucy2Chip(
                                label = "Spend ($expenseCount)",
                                selected = state.typeFilter == TransactionTypeFilter.EXPENSE,
                                onClick = { viewModel.setTypeFilter(TransactionTypeFilter.EXPENSE) },
                                modifier = Modifier.testTag("txn_type_EXPENSE"),
                            )
                        }
                        item(key = "chip_income") {
                            Lucy2Chip(
                                label = "Income ($incomeCount)",
                                selected = state.typeFilter == TransactionTypeFilter.INCOME,
                                onClick = { viewModel.setTypeFilter(TransactionTypeFilter.INCOME) },
                                modifier = Modifier.testTag("txn_type_INCOME"),
                            )
                        }
                        items(topCategories, key = { it.first.id }) { pair ->
                            val category = pair.first
                            val count = pair.second
                            Lucy2Chip(
                                label = "${category.name} ($count)",
                                selected = state.selectedCategoryId == category.id,
                                onClick = { viewModel.toggleCategoryFilter(category.id) },
                            )
                        }
                    }
                }

                if (hasActiveFilters) {
                    item(key = "txn_filtered_summary") {
                        val summary = state.filteredSummary
                        val single = summary.singleCurrencySummary
                        Lucy2Card(
                            modifier = Modifier.testTag("txn_filtered_summary_card"),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Filtered net",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (single != null) {
                                    Text(
                                        text = (if (single.netMinor >= 0) "+" else "") + CurrencyFormatter.formatMinor(
                                            single.netMinor,
                                            single.currency,
                                            state.currencies,
                                        ),
                                        style = LucyMono.Medium,
                                        color = if (single.netMinor >= 0) semanticColors.income else MaterialTheme.colorScheme.onSurface,
                                    )
                                } else {
                                    Text(
                                        text = "${summary.perCurrencySummaries.size} currencies",
                                        style = LucyMono.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Lucy2TextButton(
                                    label = "Reset",
                                    onClick = viewModel::clearFilters,
                                    modifier = Modifier.testTag("txn_reset_filters"),
                                )
                            }
                        }
                    }
                }

                if (state.allTransactionsCount == 0) {
                    item(key = "txn_empty") {
                        EmptyHistoryCard(
                            title = "No transactions yet",
                            message = "Add your first income or expense and it will appear here instantly.",
                            actionLabel = "Add transaction",
                            onAction = onOpenAddTransaction,
                        )
                    }
                } else if (state.filteredTransactions.isEmpty()) {
                    item(key = "txn_no_match") {
                        EmptyHistoryCard(
                            icon = Icons.Outlined.SearchOff,
                            title = "No matching transactions",
                            message = "Try clearing your search or switching back to all categories.",
                            actionLabel = "Reset filters",
                            onAction = viewModel::clearFilters,
                        )
                    }
                } else {
                    state.groupedTransactions.forEach { group ->
                        item(key = "group_header_${group.key}") {
                            Text(
                                text = group.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        item(key = "group_card_${group.key}") {
                            Lucy2Card(contentPadding = PaddingValues(8.dp)) {
                                group.items.forEachIndexed { index, txn ->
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
                                        txn = txn,
                                        category = txn.categoryId?.let { categoryById[it] },
                                        todayIsoDate = state.todayIsoDate,
                                        showDate = state.groupingMode != TransactionGroupingMode.BY_DAY,
                                        currencies = state.currencies,
                                        onClick = { editingTransaction = txn },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showAdvancedFilters) {
                ModalBottomSheet(
                    onDismissRequest = { showAdvancedFilters = false },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    containerColor = LocalLucyTonalColors.current.cardElevated,
                ) {
                    AdvancedFiltersSheet(
                        state = state,
                        onType = viewModel::setTypeFilter,
                        onPeriod = viewModel::setPeriodFilter,
                        onSort = viewModel::setSortOption,
                        onGrouping = viewModel::setGroupingMode,
                        onCurrency = viewModel::toggleCurrencyFilter,
                        onCategory = viewModel::toggleCategoryFilter,
                        onReset = viewModel::clearFilters,
                        onDone = { showAdvancedFilters = false },
                    )
                }
            }

            if (editingTransaction != null) {
                AddEditTransactionSheet(
                    existing = editingTransaction,
                    defaultCurrency = state.activeCurrency,
                    todayIsoDate = state.todayIsoDate,
                    currencies = state.currencies,
                    categories = state.categories,
                    onSave = { id, kind, amountInput, currency, categoryId, description, notes, localDate ->
                        viewModel.updateTransaction(
                            id = id,
                            kind = kind,
                            amountInput = amountInput,
                            currency = currency,
                            categoryId = categoryId,
                            description = description,
                            notes = notes,
                            localDate = localDate,
                        )
                    },
                    onDelete = { id -> viewModel.deleteTransaction(id) },
                    onOpenCategoryManager = { showCategoryManager = true },
                    onDismiss = { editingTransaction = null },
                )
            }

            if (showCategoryManager) {
                CategoryManagerSheet(
                    categories = state.categories,
                    onCreateCategory = viewModel::createCategory,
                    onUpdateCategory = viewModel::updateCategory,
                    onDeleteCategory = viewModel::deleteCategory,
                    onDismiss = { showCategoryManager = false },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdvancedFiltersSheet(
    state: TransactionsUiState.Ready,
    onType: (TransactionTypeFilter) -> Unit,
    onPeriod: (TransactionPeriodFilter) -> Unit,
    onSort: (TransactionSortOption) -> Unit,
    onGrouping: (TransactionGroupingMode) -> Unit,
    onCurrency: (String?) -> Unit,
    onCategory: (String) -> Unit,
    onReset: () -> Unit,
    onDone: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Lucy2.PageMargin)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Filters & sorting", style = MaterialTheme.typography.titleLarge)
        FilterGroup(title = "Type") {
            TransactionTypeFilter.entries.forEach { type ->
                Lucy2Chip(
                    label = when (type) {
                        TransactionTypeFilter.ALL -> "All"
                        TransactionTypeFilter.INCOME -> "Income"
                        TransactionTypeFilter.EXPENSE -> "Spend"
                    },
                    selected = state.typeFilter == type,
                    onClick = { onType(type) },
                    modifier = Modifier.testTag("txn_sheet_type_${type.name}"),
                )
            }
        }
        FilterGroup(title = "Period") {
            TransactionPeriodFilter.entries.forEach { period ->
                Lucy2Chip(
                    label = period.label,
                    selected = state.periodFilter == period,
                    onClick = { onPeriod(period) },
                    modifier = Modifier.testTag("txn_period_${period.name}"),
                )
            }
        }
        if (state.distinctCurrencies.size > 1) {
            FilterGroup(title = "Currency") {
                Lucy2Chip(
                    label = "All currencies",
                    selected = state.selectedCurrencyFilter == null,
                    onClick = { onCurrency(null) },
                    modifier = Modifier.testTag("txn_currency_ALL"),
                )
                state.distinctCurrencies.forEach { code ->
                    Lucy2Chip(
                        label = code,
                        selected = state.selectedCurrencyFilter.equals(code, ignoreCase = true),
                        onClick = { onCurrency(code) },
                        modifier = Modifier.testTag("txn_currency_$code"),
                    )
                }
            }
        }
        FilterGroup(title = "Sort") {
            TransactionSortOption.entries.forEach { sort ->
                Lucy2Chip(
                    label = sort.label,
                    selected = state.sortOption == sort,
                    onClick = { onSort(sort) },
                    modifier = Modifier.testTag("txn_sort_${sort.name}"),
                )
            }
        }
        FilterGroup(title = "Group by") {
            TransactionGroupingMode.entries.forEach { mode ->
                Lucy2Chip(
                    label = mode.label,
                    selected = state.groupingMode == mode,
                    onClick = { onGrouping(mode) },
                    modifier = Modifier.testTag("txn_group_${mode.name}"),
                )
            }
        }
        FilterGroup(title = "Category") {
            state.categories.forEach { category ->
                Lucy2Chip(
                    label = "${category.icon} ${category.name}",
                    selected = state.selectedCategoryId == category.id,
                    onClick = { onCategory(category.id) },
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Lucy2TextButton(label = "Reset all", onClick = onReset, modifier = Modifier.weight(1f))
            Lucy2PrimaryButton(label = "Done", onClick = onDone, modifier = Modifier.weight(1f))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterGroup(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}

@Composable
private fun TransactionRow(
    txn: TransactionEntity,
    category: CategoryEntity?,
    todayIsoDate: String,
    showDate: Boolean,
    currencies: List<uniffi.lucy_core.CurrencyInfo>,
    onClick: () -> Unit,
) {
    val semanticColors = LocalLucySemanticColors.current
    val isIncome = txn.kind == "income"
    val formatted = CurrencyFormatter.formatMinor(kotlin.math.abs(txn.amountMinor), txn.currency, currencies)
    val title = txn.description.ifBlank { category?.name ?: if (isIncome) "Income" else "Expense" }
    val categoryLabel = category?.name ?: "Uncategorized"
    val dateLabel = if (showDate) {
        DateLabelFormatter.formatTransactionDayHeader(txn.localDate, todayIsoDate)
    } else {
        timeLabel(txn.createdAtMs)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Lucy2.TouchTarget)
            .clip(RoundedCornerShape(Lucy2.RadiusTile))
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(Lucy2.RadiusTile),
            color = if (isIncome) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            else LocalLucyTonalColors.current.containerLow,
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = if (isIncome) "💰" else category?.icon ?: "•",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$categoryLabel • $dateLabel",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = (if (isIncome) "+" else "-") + formatted,
            style = LucyMono.Medium,
            color = if (isIncome) semanticColors.income else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun EmptyHistoryCard(
    title: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Outlined.SearchOff,
) {
    Lucy2Card(contentPadding = PaddingValues(24.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(36.dp))
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Lucy2PrimaryButton(label = actionLabel, onClick = onAction)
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

private fun timeLabel(epochMs: Long): String = runCatching {
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(epochMs))
}.getOrDefault("")
