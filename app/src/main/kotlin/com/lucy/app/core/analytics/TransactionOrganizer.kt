package com.lucy.app.core.analytics

import com.lucy.app.core.time.DateLabelFormatter
import com.lucy.app.core.time.IsoDateValidator
import com.lucy.app.data.local.CategoryEntity
import com.lucy.app.data.local.TransactionEntity
import com.lucy.app.data.repository.CurrencyTransactionSummary
import com.lucy.app.ui.transactions.TransactionTypeFilter
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

enum class TransactionPeriodFilter(val label: String) {
    ALL("All Time"),
    THIS_MONTH("This Month"),
    LAST_7_DAYS("7 Days"),
    LAST_30_DAYS("30 Days"),
}

enum class TransactionSortOption(val label: String) {
    DATE_NEWEST("Newest"),
    DATE_OLDEST("Oldest"),
    AMOUNT_HIGHEST("Highest"),
    AMOUNT_LOWEST("Lowest"),
}

enum class TransactionGroupingMode(val label: String) {
    BY_DAY("By Day"),
    BY_CATEGORY("By Category"),
    BY_MONTH("By Month"),
    BY_CURRENCY("By Currency"),
    NONE("Flat List"),
}

data class FilteredTransactionsSummary(
    val totalCount: Int,
    val perCurrencySummaries: List<CurrencyTransactionSummary>,
) {
    val hasMixedCurrencies: Boolean get() = perCurrencySummaries.size > 1
    val singleCurrencySummary: CurrencyTransactionSummary? get() = perCurrencySummaries.singleOrNull()
}

data class TransactionGroup(
    val key: String,
    val title: String,
    val items: List<TransactionEntity>,
    val perCurrencySummaries: List<CurrencyTransactionSummary>,
) {
    val singleCurrencySummary: CurrencyTransactionSummary? get() = perCurrencySummaries.singleOrNull()
}

object TransactionOrganizer {

    private val UTC_TZ: TimeZone = TimeZone.getTimeZone("UTC")
    private val threadLocalCalendar = object : ThreadLocal<Calendar>() {
        override fun initialValue(): Calendar = Calendar.getInstance(UTC_TZ)
    }
    private val threadLocalMonthFormatters = object : ThreadLocal<MutableMap<String, SimpleDateFormat>>() {
        override fun initialValue(): MutableMap<String, SimpleDateFormat> = HashMap(2)
    }

    fun filterAndSort(
        transactions: List<TransactionEntity>,
        categoryNameById: Map<String, String>,
        todayIsoDate: String,
        searchQuery: String,
        typeFilter: TransactionTypeFilter,
        selectedCategoryId: String?,
        periodFilter: TransactionPeriodFilter,
        selectedCurrency: String?,
        sortOption: TransactionSortOption,
    ): List<TransactionEntity> {
        val normalizedQuery = searchQuery.trim()
        val periodStartIso: String? = when (periodFilter) {
            TransactionPeriodFilter.ALL -> null
            TransactionPeriodFilter.THIS_MONTH -> {
                val normToday = IsoDateValidator.normalizeAndValidate(todayIsoDate) ?: todayIsoDate
                if (normToday.length >= 7) "${normToday.substring(0, 7)}-01" else null
            }
            TransactionPeriodFilter.LAST_7_DAYS -> IsoDateValidator.shiftIsoDate(todayIsoDate, -6)
            TransactionPeriodFilter.LAST_30_DAYS -> IsoDateValidator.shiftIsoDate(todayIsoDate, -29)
        }

        val filtered = transactions.filter { txn ->
            val matchesType = when (typeFilter) {
                TransactionTypeFilter.ALL -> true
                TransactionTypeFilter.INCOME -> txn.kind == "income"
                TransactionTypeFilter.EXPENSE -> txn.kind == "expense"
            }
            if (!matchesType) return@filter false

            if (selectedCategoryId != null && txn.categoryId != selectedCategoryId) {
                return@filter false
            }

            if (selectedCurrency != null && !txn.currency.equals(selectedCurrency, ignoreCase = true)) {
                return@filter false
            }

            if (periodStartIso != null && (txn.localDate < periodStartIso || txn.localDate > todayIsoDate)) {
                return@filter false
            }

            if (normalizedQuery.isNotEmpty()) {
                val matchesText = txn.description.contains(normalizedQuery, ignoreCase = true) ||
                    (txn.notes?.contains(normalizedQuery, ignoreCase = true) == true) ||
                    txn.currency.contains(normalizedQuery, ignoreCase = true) ||
                    (txn.categoryId?.let { categoryNameById[it]?.contains(normalizedQuery, ignoreCase = true) } == true)
                if (!matchesText) return@filter false
            }

            true
        }

        val comparator = when (sortOption) {
            TransactionSortOption.DATE_NEWEST -> compareByDescending<TransactionEntity> { it.localDate }
                .thenByDescending { it.createdAtMs }
                .thenBy { it.id }
            TransactionSortOption.DATE_OLDEST -> compareBy<TransactionEntity> { it.localDate }
                .thenBy { it.createdAtMs }
                .thenBy { it.id }
            TransactionSortOption.AMOUNT_HIGHEST -> compareByDescending<TransactionEntity> { it.amountMinor }
                .thenByDescending { it.localDate }
                .thenByDescending { it.createdAtMs }
                .thenBy { it.id }
            TransactionSortOption.AMOUNT_LOWEST -> compareBy<TransactionEntity> { it.amountMinor }
                .thenByDescending { it.localDate }
                .thenByDescending { it.createdAtMs }
                .thenBy { it.id }
        }
        return filtered.sortedWith(comparator)
    }

    fun summarizeTransactions(
        transactions: List<TransactionEntity>,
        activeCurrency: String,
    ): FilteredTransactionsSummary {
        val perCurrency = computePerCurrencySummaries(transactions, activeCurrency)
        return FilteredTransactionsSummary(
            totalCount = transactions.size,
            perCurrencySummaries = perCurrency,
        )
    }

    fun groupTransactions(
        transactions: List<TransactionEntity>,
        mode: TransactionGroupingMode,
        todayIsoDate: String,
        categoryById: Map<String, CategoryEntity>,
        activeCurrency: String,
    ): List<TransactionGroup> {
        if (transactions.isEmpty()) return emptyList()

        return when (mode) {
            TransactionGroupingMode.NONE -> listOf(
                TransactionGroup(
                    key = "all",
                    title = "Matching Transactions (${transactions.size})",
                    items = transactions,
                    perCurrencySummaries = computePerCurrencySummaries(transactions, activeCurrency),
                ),
            )

            TransactionGroupingMode.BY_DAY -> {
                transactions.groupBy { it.localDate }
                    .entries
                    .map { (dateIso, dayItems) ->
                        TransactionGroup(
                            key = "day_$dateIso",
                            title = DateLabelFormatter.formatTransactionDayHeader(dateIso, todayIsoDate),
                            items = dayItems,
                            perCurrencySummaries = computePerCurrencySummaries(dayItems, activeCurrency),
                        )
                    }
            }

            TransactionGroupingMode.BY_MONTH -> {
                transactions.groupBy { txn ->
                    if (txn.localDate.length >= 7) txn.localDate.substring(0, 7) else txn.localDate
                }.entries.map { (monthKey, monthItems) ->
                    TransactionGroup(
                        key = "month_$monthKey",
                        title = formatMonthHeader(monthKey),
                        items = monthItems,
                        perCurrencySummaries = computePerCurrencySummaries(monthItems, activeCurrency),
                    )
                }
            }

            TransactionGroupingMode.BY_CATEGORY -> {
                val byCat = transactions.groupBy { it.categoryId ?: UNCATEGORIZED_KEY }
                byCat.entries
                    .sortedWith(
                        compareBy<Map.Entry<String, List<TransactionEntity>>>(
                            { it.key == UNCATEGORIZED_KEY },
                            { categoryById[it.key]?.sortOrder ?: Int.MAX_VALUE },
                            { categoryById[it.key]?.name?.lowercase() ?: "zzz" },
                        ),
                    )
                    .map { (catKey, catItems) ->
                        val cat = categoryById[catKey]
                        val title = if (cat != null) "${cat.icon} ${cat.name}" else "📦 Uncategorized"
                        TransactionGroup(
                            key = "cat_$catKey",
                            title = title,
                            items = catItems,
                            perCurrencySummaries = computePerCurrencySummaries(catItems, activeCurrency),
                        )
                    }
            }

            TransactionGroupingMode.BY_CURRENCY -> {
                transactions.groupBy { it.currency }
                    .entries
                    .sortedWith(
                        compareBy<Map.Entry<String, List<TransactionEntity>>>(
                            { !it.key.equals(activeCurrency, ignoreCase = true) },
                            { it.key },
                        ),
                    )
                    .map { (currency, currItems) ->
                        TransactionGroup(
                            key = "cur_$currency",
                            title = "$currency (${currItems.size})",
                            items = currItems,
                            perCurrencySummaries = computePerCurrencySummaries(currItems, activeCurrency),
                        )
                    }
            }
        }
    }

    private fun computePerCurrencySummaries(
        transactions: List<TransactionEntity>,
        activeCurrency: String,
    ): List<CurrencyTransactionSummary> {
        if (transactions.isEmpty()) return emptyList()
        val grouped = transactions.groupBy { it.currency }
        return grouped.entries
            .sortedWith(
                compareBy<Map.Entry<String, List<TransactionEntity>>>(
                    { !it.key.equals(activeCurrency, ignoreCase = true) },
                    { it.key },
                ),
            )
            .map { (currency, items) ->
                var income = 0L
                var expense = 0L
                for (txn in items) {
                    if (txn.kind == "income") {
                        income += txn.amountMinor
                    } else {
                        expense += txn.amountMinor
                    }
                }
                CurrencyTransactionSummary(
                    currency = currency,
                    incomeMinor = income,
                    expenseMinor = expense,
                    netMinor = income - expense,
                    count = items.size,
                )
            }
    }

    private fun formatMonthHeader(yearMonth: String): String {
        if (yearMonth.length != 7 || yearMonth[4] != '-') return yearMonth
        val year = yearMonth.substring(0, 4).toIntOrNull() ?: return yearMonth
        val month = yearMonth.substring(5, 7).toIntOrNull() ?: return yearMonth
        if (month !in 1..12) return yearMonth
        val cal = threadLocalCalendar.get()!!
        cal.clear()
        cal.set(year, month - 1, 1, 12, 0, 0)
        val locale = Locale.getDefault()
        val fmt = threadLocalMonthFormatters.get()!!.getOrPut(locale.toLanguageTag()) {
            SimpleDateFormat("MMMM yyyy", locale).apply {
                timeZone = UTC_TZ
            }
        }
        return fmt.format(cal.timeInMillis)
    }

    private const val UNCATEGORIZED_KEY = "__uncategorized__"
}
