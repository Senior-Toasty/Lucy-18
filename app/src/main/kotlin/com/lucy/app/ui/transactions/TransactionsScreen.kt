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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.lucy.app.ui.components.LucyDimens
import com.lucy.app.ui.components.LucyEmptyStateCard
import com.lucy.app.ui.components.LucyErrorState
import com.lucy.app.ui.components.LucyGroupedSection
import com.lucy.app.ui.components.LucyHairlineDivider
import com.lucy.app.ui.components.LucyHeroSurface
import com.lucy.app.ui.components.LucyInfoNotice
import com.lucy.app.ui.components.LucyLoadingState
import com.lucy.app.ui.components.LucyMetricTile
import com.lucy.app.ui.components.LucyScreenHeader
import com.lucy.app.ui.components.LucyStatusTag
import com.lucy.app.ui.components.lucyPillChipColors
import com.lucy.app.ui.components.lucyTonalFieldColors
import com.lucy.app.ui.theme.LocalDarkTheme
import com.lucy.app.ui.theme.LocalLucySemanticColors
import com.lucy.app.ui.theme.LocalLucyTonalColors
import com.lucy.app.ui.theme.tabular

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionsScreen(
    onOpenAddTransaction: () -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var editingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }
    var showCategoryManager by rememberSaveable { mutableStateOf(false) }

    when (val state = uiState) {
        TransactionsUiState.Loading -> {
            LucyLoadingState(message = "Loading your transactions…")
        }

        is TransactionsUiState.Error -> {
            LucyErrorState(
                message = state.error.userMessage,
                actionLabel = null,
            )
        }

        is TransactionsUiState.Ready -> {
            val semanticColors = LocalLucySemanticColors.current
            val tonal = LocalLucyTonalColors.current
            val isDark = LocalDarkTheme.current
            val pillColors = lucyPillChipColors()
            val categoryById = remember(state.categories) {
                state.categories.associateBy { it.id }
            }
            val hasActiveFilters = state.searchQuery.isNotBlank() ||
                state.typeFilter != TransactionTypeFilter.ALL ||
                state.selectedCategoryId != null ||
                state.periodFilter != TransactionPeriodFilter.ALL ||
                state.selectedCurrencyFilter != null
            val hasNonDefaultOrganization = hasActiveFilters ||
                state.sortOption != TransactionSortOption.DATE_NEWEST ||
                state.groupingMode != TransactionGroupingMode.BY_DAY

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
                        title = "Transactions",
                        subtitle = "${state.totals.count} recorded in ${state.activeCurrency}",
                        trailing = {
                            OutlinedButton(
                                onClick = { showCategoryManager = true },
                                shape = RoundedCornerShape(LucyDimens.InputRadius),
                                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Tune,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text("Categories", modifier = Modifier.padding(start = 6.dp))
                            }
                        },
                    )
                }

                // Cashflow Hero Summary
                item {
                    LucyHeroSurface(accentColor = MaterialTheme.colorScheme.primary) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Net (${state.activeCurrency})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = CurrencyFormatter.formatMinor(
                                        state.totals.netMinor,
                                        state.activeCurrency,
                                        state.currencies,
                                    ),
                                    style = MaterialTheme.typography.headlineSmall.tabular(),
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            LucyStatusTag(
                                text = "${state.totals.count} in ${state.activeCurrency}",
                                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                contentColor = MaterialTheme.colorScheme.primary,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LucyMetricTile(
                                label = "Income",
                                value = CurrencyFormatter.formatMinor(
                                    state.totals.incomeMinor,
                                    state.activeCurrency,
                                    state.currencies,
                                ),
                                valueColor = semanticColors.income,
                                modifier = Modifier.weight(1f),
                            )
                            LucyMetricTile(
                                label = "Expenses",
                                value = CurrencyFormatter.formatMinor(
                                    state.totals.expenseMinor,
                                    state.activeCurrency,
                                    state.currencies,
                                ),
                                valueColor = semanticColors.expense,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        val flowSum = state.totals.incomeMinor + state.totals.expenseMinor
                        if (flowSum > 0L) {
                            val incomeFraction = (state.totals.incomeMinor.toFloat() / flowSum.toFloat())
                                .coerceIn(0.04f, 0.96f)
                            val expenseFraction = (1f - incomeFraction).coerceAtLeast(0.04f)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                if (state.totals.incomeMinor > 0L) {
                                    Box(
                                        modifier = Modifier
                                            .weight(incomeFraction)
                                            .height(6.dp)
                                            .background(semanticColors.income),
                                    )
                                }
                                if (state.totals.expenseMinor > 0L) {
                                    Box(
                                        modifier = Modifier
                                            .weight(expenseFraction)
                                            .height(6.dp)
                                            .background(semanticColors.expense),
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.distinctCurrencies.size > 1) {
                    item {
                        LucyInfoNotice(
                            message = "Overall card totals ${state.activeCurrency} only. Other recorded currencies (${state.distinctCurrencies.filterNot { it == state.activeCurrency }.joinToString()}) are tracked separately and never summed together.",
                        )
                    }
                }

                // Search, Filters, Sorting & Grouping Controls
                item {
                    LucyGroupedSection(contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = state.searchQuery,
                                onValueChange = viewModel::setSearchQuery,
                                placeholder = { Text("Search description, notes, category, currency") },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Search, contentDescription = null)
                                },
                                trailingIcon = {
                                    if (state.searchQuery.isNotEmpty()) {
                                        IconButton(
                                            onClick = { viewModel.setSearchQuery("") },
                                            modifier = Modifier.defaultMinSize(
                                                minWidth = LucyDimens.MinTouchTarget,
                                                minHeight = LucyDimens.MinTouchTarget,
                                            ),
                                        ) {
                                            Icon(Icons.Outlined.Clear, contentDescription = "Clear search")
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(LucyDimens.InputRadius),
                                colors = lucyTonalFieldColors(),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("txn_search_field"),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FilterChip(
                                    selected = state.typeFilter == TransactionTypeFilter.ALL,
                                    onClick = { viewModel.setTypeFilter(TransactionTypeFilter.ALL) },
                                    label = { Text("All") },
                                    shape = CircleShape,
                                    colors = pillColors,
                                    border = null,
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                        .testTag("txn_type_ALL"),
                                )
                                FilterChip(
                                    selected = state.typeFilter == TransactionTypeFilter.INCOME,
                                    onClick = { viewModel.setTypeFilter(TransactionTypeFilter.INCOME) },
                                    label = { Text("Income") },
                                    shape = CircleShape,
                                    colors = pillColors,
                                    border = null,
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                        .testTag("txn_type_INCOME"),
                                )
                                FilterChip(
                                    selected = state.typeFilter == TransactionTypeFilter.EXPENSE,
                                    onClick = { viewModel.setTypeFilter(TransactionTypeFilter.EXPENSE) },
                                    label = { Text("Expense") },
                                    shape = CircleShape,
                                    colors = pillColors,
                                    border = null,
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                        .testTag("txn_type_EXPENSE"),
                                )
                            }

                            // Period Filter
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(TransactionPeriodFilter.entries, key = { it.name }) { period ->
                                    FilterChip(
                                        selected = state.periodFilter == period,
                                        onClick = { viewModel.setPeriodFilter(period) },
                                        label = { Text(period.label) },
                                        shape = CircleShape,
                                        colors = pillColors,
                                        border = null,
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                            .testTag("txn_period_${period.name}"),
                                    )
                                }
                            }

                            // Currency Filter when multi-currency data exists
                            if (state.distinctCurrencies.size > 1) {
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    item(key = "cur_all") {
                                        FilterChip(
                                            selected = state.selectedCurrencyFilter == null,
                                            onClick = { viewModel.toggleCurrencyFilter(null) },
                                            label = { Text("All currencies") },
                                            shape = CircleShape,
                                            colors = pillColors,
                                            border = null,
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                                .testTag("txn_currency_ALL"),
                                        )
                                    }
                                    items(state.distinctCurrencies, key = { it }) { code ->
                                        FilterChip(
                                            selected = state.selectedCurrencyFilter.equals(code, ignoreCase = true),
                                            onClick = { viewModel.toggleCurrencyFilter(code) },
                                            label = { Text(code) },
                                            shape = CircleShape,
                                            colors = pillColors,
                                            border = null,
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                                .testTag("txn_currency_$code"),
                                        )
                                    }
                                }
                            }

                            if (state.categories.isNotEmpty()) {
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    items(state.categories, key = { it.id }) { category ->
                                        FilterChip(
                                            selected = state.selectedCategoryId == category.id,
                                            onClick = { viewModel.toggleCategoryFilter(category.id) },
                                            label = { Text("${category.icon} ${category.name}") },
                                            shape = CircleShape,
                                            colors = pillColors,
                                            border = null,
                                            modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                        )
                                    }
                                }
                            }

                            // Sort Selector Row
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
                                items(TransactionSortOption.entries, key = { it.name }) { sort ->
                                    FilterChip(
                                        selected = state.sortOption == sort,
                                        onClick = { viewModel.setSortOption(sort) },
                                        label = { Text(sort.label) },
                                        shape = CircleShape,
                                        colors = pillColors,
                                        border = null,
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                            .testTag("txn_sort_${sort.name}"),
                                    )
                                }
                            }

                            // Group Selector Row
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                item(key = "group_label") {
                                    Text(
                                        text = "Group:",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                items(TransactionGroupingMode.entries, key = { it.name }) { mode ->
                                    FilterChip(
                                        selected = state.groupingMode == mode,
                                        onClick = { viewModel.setGroupingMode(mode) },
                                        label = { Text(mode.label) },
                                        shape = CircleShape,
                                        colors = pillColors,
                                        border = null,
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                            .testTag("txn_group_${mode.name}"),
                                    )
                                }
                            }

                            if (state.allTransactionsCount > 0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (hasActiveFilters) {
                                            "Showing ${state.filteredTransactions.size} of ${state.allTransactionsCount} entries"
                                        } else {
                                            "${state.allTransactionsCount} total entries"
                                        },
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (hasNonDefaultOrganization) {
                                        TextButton(
                                            onClick = viewModel::clearFilters,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                                .testTag("txn_reset_filters"),
                                        ) {
                                            Text("Reset")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Filtered Summary Banner (when active filters exist & matching items non-empty)
                if (hasActiveFilters && state.filteredTransactions.isNotEmpty()) {
                    item {
                        val summary = state.filteredSummary
                        LucyGroupedSection(
                            modifier = Modifier.testTag("txn_filtered_summary_card"),
                            contentPadding = PaddingValues(LucyDimens.CardPadding),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Filtered Summary (${summary.totalCount} ${if (summary.totalCount == 1) "entry" else "entries"})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                val single = summary.singleCurrencySummary
                                if (single != null) {
                                    val inc = CurrencyFormatter.formatMinor(single.incomeMinor, single.currency, state.currencies)
                                    val exp = CurrencyFormatter.formatMinor(single.expenseMinor, single.currency, state.currencies)
                                    val net = CurrencyFormatter.formatMinor(single.netMinor, single.currency, state.currencies)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        LucyStatusTag(
                                            text = "+$inc income",
                                            containerColor = semanticColors.income.copy(alpha = 0.14f),
                                            contentColor = semanticColors.income,
                                        )
                                        LucyStatusTag(
                                            text = "-$exp expenses",
                                            containerColor = semanticColors.expense.copy(alpha = 0.14f),
                                            contentColor = semanticColors.expense,
                                        )
                                        LucyStatusTag(
                                            text = "Net $net",
                                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                            contentColor = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "Totals kept separate per currency:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        summary.perCurrencySummaries.forEach { per ->
                                            val net = CurrencyFormatter.formatMinor(per.netMinor, per.currency, state.currencies)
                                            LucyStatusTag(
                                                text = "${per.currency}: Net $net (${per.count})",
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.allTransactionsCount == 0) {
                    item {
                        LucyEmptyStateCard(
                            title = "No transactions recorded yet",
                            message = "Every transaction is validated in Rust before saving to your local database.",
                            expression = LucyExpression.WAVING,
                            actionLabel = "Add First Transaction",
                            onAction = onOpenAddTransaction,
                        )
                    }
                } else if (state.filteredTransactions.isEmpty()) {
                    item {
                        LucyEmptyStateCard(
                            title = "No matching transactions",
                            message = "Try adjusting your search, period, or category filters.",
                            expression = LucyExpression.THINKING,
                            actionLabel = "Reset Filters",
                            onAction = viewModel::clearFilters,
                        )
                    }
                } else {
                    state.groupedTransactions.forEach { group ->
                        item(key = "group_header_${group.key}") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = group.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                )
                                val single = group.singleCurrencySummary
                                val subtotalText = if (single != null) {
                                    when {
                                        single.incomeMinor > 0L && single.expenseMinor > 0L ->
                                            "Net ${CurrencyFormatter.formatMinor(single.netMinor, single.currency, state.currencies)}"
                                        single.incomeMinor > 0L ->
                                            "+${CurrencyFormatter.formatMinor(single.incomeMinor, single.currency, state.currencies)}"
                                        else ->
                                            "-${CurrencyFormatter.formatMinor(single.expenseMinor, single.currency, state.currencies)}"
                                    }
                                } else {
                                    "${group.perCurrencySummaries.size} currencies"
                                }
                                Text(
                                    text = subtotalText,
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                    color = if (single != null && single.netMinor > 0L) {
                                        semanticColors.income
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        itemsIndexed(
                            items = group.items,
                            key = { _, txn -> txn.id },
                        ) { index, txn ->
                            val isFirst = index == 0
                            val isLast = index == group.items.lastIndex
                            val shape = when {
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
                            Surface(
                                shape = shape,
                                color = tonal.cardElevated,
                                shadowElevation = if (isDark) 0.dp else 1.5.dp,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column {
                                    TransactionGroupedRow(
                                        txn = txn,
                                        category = txn.categoryId?.let { categoryById[it] },
                                        todayIsoDate = state.todayIsoDate,
                                        showDate = state.groupingMode != TransactionGroupingMode.BY_DAY,
                                        currencies = state.currencies,
                                        onClick = { editingTransaction = txn },
                                    )
                                    if (!isLast) {
                                        LucyHairlineDivider(insetStart = 68.dp)
                                    }
                                }
                            }
                        }
                    }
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

@Composable
private fun TransactionGroupedRow(
    txn: TransactionEntity,
    category: CategoryEntity?,
    todayIsoDate: String,
    showDate: Boolean,
    currencies: List<uniffi.lucy_core.CurrencyInfo>,
    onClick: () -> Unit,
) {
    val semanticColors = LocalLucySemanticColors.current
    val isIncome = txn.kind == "income"
    val formatted = CurrencyFormatter.formatMinor(txn.amountMinor, txn.currency, currencies)
    val signedAmount = if (isIncome) "+$formatted" else "-$formatted"
    val title = txn.description.ifBlank { category?.name ?: if (isIncome) "Income" else "Expense" }
    val tint = if (isIncome) semanticColors.income else semanticColors.expense

    val categoryLabel = category?.name ?: "Uncategorized"
    val dateSuffix = if (showDate) {
        " · ${DateLabelFormatter.formatTransactionDayHeader(txn.localDate, todayIsoDate)}"
    } else {
        ""
    }
    val secondaryLine = if (!txn.notes.isNullOrBlank()) {
        "$categoryLabel$dateSuffix · ${txn.notes}"
    } else {
        "$categoryLabel$dateSuffix"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = tint.copy(alpha = 0.12f),
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = category?.icon ?: if (isIncome) "💰" else "💸",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = secondaryLine,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Text(
            text = signedAmount,
            style = MaterialTheme.typography.titleSmall.tabular(),
            color = tint,
            fontWeight = FontWeight.Bold,
        )
    }
}
