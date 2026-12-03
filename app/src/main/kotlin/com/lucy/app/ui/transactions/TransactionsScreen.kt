package com.lucy.app.ui.transactions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lucy.app.core.analytics.LucyExpression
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
import com.lucy.app.ui.theme.LocalLucySemanticColors
import com.lucy.app.ui.theme.tabular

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
            val categoryById = remember(state.categories) {
                state.categories.associateBy { it.id }
            }
            val grouped = remember(state.filteredTransactions) {
                state.filteredTransactions.groupBy { it.localDate }
            }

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
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp)),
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
                            message = "Summary totals ${state.activeCurrency} transactions only. Transactions in ${state.distinctCurrencies.filterNot { it == state.activeCurrency }.joinToString()} remain preserved individually below.",
                        )
                    }
                }

                // Search & Filters
                item {
                    val hasActiveFilters = state.searchQuery.isNotBlank() ||
                        state.typeFilter != TransactionTypeFilter.ALL ||
                        state.selectedCategoryId != null
                    LucyGroupedSection(contentPadding = PaddingValues(10.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = state.searchQuery,
                                onValueChange = viewModel::setSearchQuery,
                                placeholder = { Text("Search description, notes, or category") },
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
                                shape = RoundedCornerShape(LucyDimens.SectionRadius),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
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
                                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                )
                                FilterChip(
                                    selected = state.typeFilter == TransactionTypeFilter.INCOME,
                                    onClick = { viewModel.setTypeFilter(TransactionTypeFilter.INCOME) },
                                    label = { Text("Income") },
                                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                )
                                FilterChip(
                                    selected = state.typeFilter == TransactionTypeFilter.EXPENSE,
                                    onClick = { viewModel.setTypeFilter(TransactionTypeFilter.EXPENSE) },
                                    label = { Text("Expense") },
                                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                )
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
                                            modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                        )
                                    }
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
                                    if (hasActiveFilters) {
                                        TextButton(
                                            onClick = viewModel::clearFilters,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                                        ) {
                                            Text("Clear filters")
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
                            message = "Try clearing your search or category filters.",
                            expression = LucyExpression.THINKING,
                            actionLabel = "Clear Filters",
                            onAction = viewModel::clearFilters,
                        )
                    }
                } else {
                    grouped.forEach { (dateIso, dayTxns) ->
                        item(key = "day_header_$dateIso") {
                            Text(
                                text = DateLabelFormatter.formatTransactionDayHeader(
                                    dateIso,
                                    state.todayIsoDate,
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            )
                        }
                        itemsIndexed(
                            items = dayTxns,
                            key = { _, txn -> txn.id },
                        ) { index, txn ->
                            val isFirst = index == 0
                            val isLast = index == dayTxns.lastIndex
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
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                border = BorderStroke(
                                    width = 0.75.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column {
                                    TransactionGroupedRow(
                                        txn = txn,
                                        category = txn.categoryId?.let { categoryById[it] },
                                        currencies = state.currencies,
                                        onClick = { editingTransaction = txn },
                                    )
                                    if (!isLast) {
                                        LucyHairlineDivider(insetStart = 64.dp)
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
    val secondaryLine = if (!txn.notes.isNullOrBlank()) {
        "$categoryLabel · ${txn.notes}"
    } else {
        categoryLabel
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(LucyDimens.TileRadius),
            color = tint.copy(alpha = 0.12f),
            modifier = Modifier.size(34.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = category?.icon ?: if (isIncome) "💰" else "💸",
                    style = MaterialTheme.typography.titleSmall,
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

