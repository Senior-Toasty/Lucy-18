package com.lucy.app.core.analytics

import com.lucy.app.core.error.AppResult
import com.lucy.app.core.rust.LucyCoreClient
import com.lucy.app.core.time.IsoDateValidator
import com.lucy.app.data.local.CategoryEntity
import com.lucy.app.data.local.GoalEntity
import com.lucy.app.data.local.GoalEntryEntity
import com.lucy.app.data.local.TransactionEntity
import uniffi.lucy_core.Money
import uniffi.lucy_core.TransactionKind
import uniffi.lucy_core.TransactionRecord
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

enum class AnalyticsPeriod(val label: String) {
    LAST_7_DAYS("7 Days"),
    THIS_MONTH("This Month"),
    LAST_90_DAYS("3 Months"),
    LAST_YEAR("1 Year"),
    LAST_30_DAYS("30 Days"),
    ALL_TIME("All Time"),
}

data class PeriodRange(
    val startIso: String,
    val endIso: String,
    val dayCount: Int,
)

data class CategorySpendSlice(
    val categoryId: String?,
    val name: String,
    val icon: String,
    val colorHex: String,
    val totalMinor: Long,
    val shareBps: Int,
    val count: Int,
)

data class DailyBarPoint(
    val localDate: String,
    val shortLabel: String,
    val incomeMinor: Long,
    val expenseMinor: Long,
)

enum class SavingsRateBand {
    NO_INCOME,
    AMAZING,
    GOOD,
    BREAKING_EVEN,
    OVERSPENDING,
}

data class CategoryTrendDelta(
    val categoryId: String?,
    val name: String,
    val icon: String,
    val currentMinor: Long,
    val previousMinor: Long,
    val deltaMinor: Long,
    val changePctBps: Int?,
)

data class PeriodComparisonSummary(
    val previousRange: PeriodRange,
    val previousTransactionCount: Int,
    val previousIncomeMinor: Long,
    val previousExpenseMinor: Long,
    val previousNetMinor: Long,
    val incomeDeltaMinor: Long,
    val expenseDeltaMinor: Long,
    val netDeltaMinor: Long,
    val incomeChangePctBps: Int?,
    val expenseChangePctBps: Int?,
    val hasPriorData: Boolean,
)

data class SpendingPatternSummary(
    val activeExpenseDays: Int,
    val avgSpendPerActiveDayMinor: Long,
    val weekdayExpenseMinor: Long,
    val weekendExpenseMinor: Long,
    val topCategory: CategorySpendSlice?,
    val topRisingCategory: CategoryTrendDelta?,
    val largestExpenseAmountMinor: Long?,
    val largestExpenseDescription: String?,
    val largestExpenseDate: String?,
    val largestExpenseCategoryName: String?,
)

data class WeeklyCashflowBucket(
    val label: String,
    val startIso: String,
    val endIso: String,
    val incomeMinor: Long,
    val expenseMinor: Long,
) {
    val netMinor: Long get() = incomeMinor - expenseMinor
}

data class AnalyticsSnapshot(
    val period: AnalyticsPeriod,
    val range: PeriodRange,
    val currency: String,
    val transactionCount: Int,
    val totalIncomeMinor: Long,
    val totalExpenseMinor: Long,
    val netCashflowMinor: Long,
    val avgDailySpendMinor: Long,
    val savingsRateBps: Int?,
    val savingsRateBand: SavingsRateBand,
    val goalContributedMinor: Long,
    val goalWithdrawnMinor: Long,
    val categorySlices: List<CategorySpendSlice>,
    val last7DaysSeries: List<DailyBarPoint>,
    val weeklyCashflow: List<WeeklyCashflowBucket> = emptyList(),
    val previousPeriodComparison: PeriodComparisonSummary? = null,
    val spendingPatterns: SpendingPatternSummary? = null,
)

object AnalyticsCalculator {
    fun computePeriodRange(
        period: AnalyticsPeriod,
        todayIso: String,
        earliestTxnIso: String?,
    ): PeriodRange {
        val safeToday = IsoDateValidator.normalizeAndValidate(todayIso) ?: "2026-01-01"
        return when (period) {
            AnalyticsPeriod.LAST_7_DAYS -> PeriodRange(
                startIso = IsoDateValidator.shiftIsoDate(safeToday, -6) ?: safeToday,
                endIso = safeToday,
                dayCount = 7,
            )
            AnalyticsPeriod.LAST_30_DAYS -> PeriodRange(
                startIso = IsoDateValidator.shiftIsoDate(safeToday, -29) ?: safeToday,
                endIso = safeToday,
                dayCount = 30,
            )
            AnalyticsPeriod.LAST_90_DAYS -> PeriodRange(
                startIso = IsoDateValidator.shiftIsoDate(safeToday, -89) ?: safeToday,
                endIso = safeToday,
                dayCount = 90,
            )
            AnalyticsPeriod.LAST_YEAR -> PeriodRange(
                startIso = IsoDateValidator.shiftIsoDate(safeToday, -364) ?: safeToday,
                endIso = safeToday,
                dayCount = 365,
            )
            AnalyticsPeriod.THIS_MONTH -> {
                val dayOfMonth = safeToday.substring(8, 10).toIntOrNull()?.coerceAtLeast(1) ?: 1
                PeriodRange(
                    startIso = "${safeToday.substring(0, 7)}-01",
                    endIso = safeToday,
                    dayCount = dayOfMonth,
                )
            }
            AnalyticsPeriod.ALL_TIME -> {
                val earliest = earliestTxnIso
                    ?.let { IsoDateValidator.normalizeAndValidate(it) }
                    ?.takeIf { it <= safeToday }
                    ?: safeToday
                val span = ((IsoDateValidator.daysBetween(earliest, safeToday) ?: 0) + 1).coerceAtLeast(1)
                PeriodRange(
                    startIso = earliest,
                    endIso = safeToday,
                    dayCount = span,
                )
            }
        }
    }

    fun computePreviousPeriodRange(
        period: AnalyticsPeriod,
        currentRange: PeriodRange,
    ): PeriodRange? {
        return when (period) {
            AnalyticsPeriod.ALL_TIME -> null
            AnalyticsPeriod.LAST_7_DAYS -> {
                val prevEnd = IsoDateValidator.shiftIsoDate(currentRange.startIso, -1) ?: return null
                val prevStart = IsoDateValidator.shiftIsoDate(currentRange.startIso, -7) ?: return null
                PeriodRange(startIso = prevStart, endIso = prevEnd, dayCount = 7)
            }
            AnalyticsPeriod.LAST_30_DAYS -> {
                val prevEnd = IsoDateValidator.shiftIsoDate(currentRange.startIso, -1) ?: return null
                val prevStart = IsoDateValidator.shiftIsoDate(currentRange.startIso, -30) ?: return null
                PeriodRange(startIso = prevStart, endIso = prevEnd, dayCount = 30)
            }
            AnalyticsPeriod.LAST_90_DAYS -> {
                val prevEnd = IsoDateValidator.shiftIsoDate(currentRange.startIso, -1) ?: return null
                val prevStart = IsoDateValidator.shiftIsoDate(currentRange.startIso, -90) ?: return null
                PeriodRange(startIso = prevStart, endIso = prevEnd, dayCount = 90)
            }
            AnalyticsPeriod.LAST_YEAR -> {
                val prevEnd = IsoDateValidator.shiftIsoDate(currentRange.startIso, -1) ?: return null
                val prevStart = IsoDateValidator.shiftIsoDate(currentRange.startIso, -365) ?: return null
                PeriodRange(startIso = prevStart, endIso = prevEnd, dayCount = 365)
            }
            AnalyticsPeriod.THIS_MONTH -> {
                val endNorm = IsoDateValidator.normalizeAndValidate(currentRange.endIso) ?: return null
                val year = endNorm.substring(0, 4).toIntOrNull() ?: return null
                val month = endNorm.substring(5, 7).toIntOrNull() ?: return null
                val dayOfMonth = endNorm.substring(8, 10).toIntOrNull()?.coerceAtLeast(1) ?: 1
                val (prevYear, prevMonth) = if (month <= 1) (year - 1) to 12 else year to (month - 1)
                if (prevYear < 1900) return null
                val maxPrevDay = IsoDateValidator.daysInMonth(prevYear, prevMonth)
                val cappedDay = dayOfMonth.coerceIn(1, maxPrevDay)
                val prevStart = String.format(Locale.US, "%04d-%02d-01", prevYear, prevMonth)
                val prevEnd = String.format(Locale.US, "%04d-%02d-%02d", prevYear, prevMonth, cappedDay)
                PeriodRange(startIso = prevStart, endIso = prevEnd, dayCount = cappedDay)
            }
        }
    }

    fun calculate(
        period: AnalyticsPeriod,
        todayIso: String,
        timezoneId: String,
        activeCurrency: String,
        allTransactions: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        goals: List<GoalEntity>,
        goalEntries: List<GoalEntryEntity>,
        lucyCoreClient: LucyCoreClient,
    ): AppResult<AnalyticsSnapshot> {
        var earliestIso: String? = null
        for (txn in allTransactions) {
            if (txn.currency == activeCurrency) {
                val d = txn.localDate
                if (earliestIso == null || d < earliestIso) {
                    earliestIso = d
                }
            }
        }
        val range = computePeriodRange(period, todayIso, earliestIso)
        val previousRange = computePreviousPeriodRange(period, range)
        val chartWindowStart = IsoDateValidator.shiftIsoDate(todayIso, -6) ?: todayIso

        val periodEntities = ArrayList<TransactionEntity>()
        val periodRecords = ArrayList<TransactionRecord>()
        val previousRecords = ArrayList<TransactionRecord>()
        val last7Records = ArrayList<TransactionRecord>()
        for (txn in allTransactions) {
            if (txn.currency != activeCurrency) continue
            val d = txn.localDate
            val inPeriod = d >= range.startIso && d <= range.endIso
            val inPrevious = previousRange != null && d >= previousRange.startIso && d <= previousRange.endIso
            val inChart = d >= chartWindowStart && d <= todayIso
            if (inPeriod || inPrevious || inChart) {
                val record = txn.toRustRecord()
                if (inPeriod) {
                    periodEntities.add(txn)
                    periodRecords.add(record)
                }
                if (inPrevious) {
                    previousRecords.add(record)
                }
                if (inChart) {
                    last7Records.add(record)
                }
            }
        }

        val totals = when (
            val res = lucyCoreClient.calculateTransactionTotals(periodRecords, activeCurrency)
        ) {
            is AppResult.Success -> res.data
            is AppResult.Failure -> return res
        }

        val categoryTotals = when (
            val res = lucyCoreClient.aggregateByCategory(
                periodRecords,
                TransactionKind.EXPENSE,
                activeCurrency,
            )
        ) {
            is AppResult.Success -> res.data
            is AppResult.Failure -> return res
        }

        val dailySummaries = when (
            val res = lucyCoreClient.aggregateByDay(last7Records, activeCurrency)
        ) {
            is AppResult.Success -> res.data
            is AppResult.Failure -> return res
        }

        val previousComparison: PeriodComparisonSummary?
        val previousCategoryById: Map<String?, Long>
        if (previousRange != null) {
            val prevTotals = when (
                val res = lucyCoreClient.calculateTransactionTotals(previousRecords, activeCurrency)
            ) {
                is AppResult.Success -> res.data
                is AppResult.Failure -> return res
            }
            val prevCatTotals = when (
                val res = lucyCoreClient.aggregateByCategory(
                    previousRecords,
                    TransactionKind.EXPENSE,
                    activeCurrency,
                )
            ) {
                is AppResult.Success -> res.data
                is AppResult.Failure -> return res
            }
            val prevCount = prevTotals.count.toInt()
            val hasPriorData = prevCount > 0
            previousCategoryById = prevCatTotals.associate { it.categoryId to it.totalMinor }
            previousComparison = PeriodComparisonSummary(
                previousRange = previousRange,
                previousTransactionCount = prevCount,
                previousIncomeMinor = prevTotals.incomeMinor,
                previousExpenseMinor = prevTotals.expenseMinor,
                previousNetMinor = prevTotals.netBalanceMinor,
                incomeDeltaMinor = totals.incomeMinor - prevTotals.incomeMinor,
                expenseDeltaMinor = totals.expenseMinor - prevTotals.expenseMinor,
                netDeltaMinor = totals.netBalanceMinor - prevTotals.netBalanceMinor,
                incomeChangePctBps = if (hasPriorData) {
                    percentChangeBps(totals.incomeMinor, prevTotals.incomeMinor)
                } else {
                    null
                },
                expenseChangePctBps = if (hasPriorData) {
                    percentChangeBps(totals.expenseMinor, prevTotals.expenseMinor)
                } else {
                    null
                },
                hasPriorData = hasPriorData,
            )
        } else {
            previousComparison = null
            previousCategoryById = emptyMap()
        }

        val avgDailySpendMinor = if (range.dayCount > 0) {
            totals.expenseMinor / range.dayCount
        } else {
            0L
        }

        val (rateBps, band) = computeSavingsRate(
            incomeMinor = totals.incomeMinor,
            expenseMinor = totals.expenseMinor,
        )

        val goalCurrencyById = goals.associate { it.id to it.currency }
        var contributedMinor = 0L
        var withdrawnMinor = 0L
        for (entry in goalEntries) {
            if (entry.deletedAtMs != null) continue
            if (goalCurrencyById[entry.goalId] != activeCurrency) continue
            val entryDate = IsoDateValidator.epochMsToIsoDate(entry.occurredAtMs, timezoneId)
            if (entryDate < range.startIso || entryDate > range.endIso) continue
            if (entry.kind == "withdrawal") {
                withdrawnMinor += entry.amountMinor
            } else {
                contributedMinor += entry.amountMinor
            }
        }

        val categoryById = categories.associateBy { it.id }
        val totalExpense = totals.expenseMinor
        val sortedSlices = categoryTotals.map { cat ->
            val entity = cat.categoryId?.let { categoryById[it] }
            val shareBps = if (totalExpense > 0L) {
                ((cat.totalMinor * 10_000L) / totalExpense).toInt().coerceIn(0, 10_000)
            } else {
                0
            }
            CategorySpendSlice(
                categoryId = cat.categoryId,
                name = entity?.name ?: "Uncategorized",
                icon = entity?.icon ?: "📦",
                colorHex = entity?.color ?: "#64748b",
                totalMinor = cat.totalMinor,
                shareBps = shareBps,
                count = cat.count.toInt(),
            )
        }.sortedByDescending { it.totalMinor }

        val topSlices = if (sortedSlices.size <= 6) {
            sortedSlices
        } else {
            val head = sortedSlices.take(5)
            val tail = sortedSlices.drop(5)
            val otherTotal = tail.sumOf { it.totalMinor }
            val otherCount = tail.sumOf { it.count }
            val otherShare = if (totalExpense > 0L) {
                ((otherTotal * 10_000L) / totalExpense).toInt().coerceIn(0, 10_000)
            } else {
                0
            }
            head + CategorySpendSlice(
                categoryId = null,
                name = "Other (${tail.size})",
                icon = "📦",
                colorHex = "#64748b",
                totalMinor = otherTotal,
                shareBps = otherShare,
                count = otherCount,
            )
        }

        val spendingPatterns = computeSpendingPatterns(
            periodEntities = periodEntities,
            sortedSlices = sortedSlices,
            previousComparison = previousComparison,
            previousCategoryById = previousCategoryById,
            categoryById = categoryById,
            totalExpenseMinor = totals.expenseMinor,
        )

        val weeklyCashflow = (3 downTo 0).map { weeksAgo ->
            val weekEnd = IsoDateValidator.shiftIsoDate(todayIso, -weeksAgo * 7) ?: todayIso
            val weekStart = IsoDateValidator.shiftIsoDate(weekEnd, -6) ?: weekEnd
            var weekIncome = 0L
            var weekExpense = 0L
            for (txn in allTransactions) {
                if (txn.currency != activeCurrency) continue
                if (txn.localDate < weekStart || txn.localDate > weekEnd) continue
                if (txn.kind.equals("income", ignoreCase = true)) {
                    weekIncome += txn.amountMinor
                } else {
                    weekExpense += txn.amountMinor
                }
            }
            WeeklyCashflowBucket(
                label = "Wk ${4 - weeksAgo}",
                startIso = weekStart,
                endIso = weekEnd,
                incomeMinor = weekIncome,
                expenseMinor = weekExpense,
            )
        }

        val summaryByDate = dailySummaries.associateBy { it.localDate }
        val last7DaysSeries = (6 downTo 0).map { offset ->
            val dateIso = IsoDateValidator.shiftIsoDate(todayIso, -offset) ?: todayIso
            val summary = summaryByDate[dateIso]
            DailyBarPoint(
                localDate = dateIso,
                shortLabel = shortWeekdayLabel(dateIso),
                incomeMinor = summary?.incomeMinor ?: 0L,
                expenseMinor = summary?.expenseMinor ?: 0L,
            )
        }

        return AppResult.Success(
            AnalyticsSnapshot(
                period = period,
                range = range,
                currency = activeCurrency,
                transactionCount = totals.count.toInt(),
                totalIncomeMinor = totals.incomeMinor,
                totalExpenseMinor = totals.expenseMinor,
                netCashflowMinor = totals.netBalanceMinor,
                avgDailySpendMinor = avgDailySpendMinor,
                savingsRateBps = rateBps,
                savingsRateBand = band,
                goalContributedMinor = contributedMinor,
                goalWithdrawnMinor = withdrawnMinor,
                categorySlices = topSlices,
                last7DaysSeries = last7DaysSeries,
                weeklyCashflow = weeklyCashflow,
                previousPeriodComparison = previousComparison,
                spendingPatterns = spendingPatterns,
            ),
        )
    }

    private fun computeSpendingPatterns(
        periodEntities: List<TransactionEntity>,
        sortedSlices: List<CategorySpendSlice>,
        previousComparison: PeriodComparisonSummary?,
        previousCategoryById: Map<String?, Long>,
        categoryById: Map<String, CategoryEntity>,
        totalExpenseMinor: Long,
    ): SpendingPatternSummary {
        val expenseTxns = periodEntities.filter { it.kind == "expense" }
        val activeExpenseDays = expenseTxns.map { it.localDate }.toHashSet().size
        val avgSpendPerActiveDay = if (activeExpenseDays > 0) {
            totalExpenseMinor / activeExpenseDays
        } else {
            0L
        }

        var weekdayExpenseMinor = 0L
        var weekendExpenseMinor = 0L
        var largestTxn: TransactionEntity? = null
        for (txn in expenseTxns) {
            if (isWeekendIsoDate(txn.localDate)) {
                weekendExpenseMinor += txn.amountMinor
            } else {
                weekdayExpenseMinor += txn.amountMinor
            }
            val currentMax = largestTxn
            if (currentMax == null ||
                txn.amountMinor > currentMax.amountMinor ||
                (txn.amountMinor == currentMax.amountMinor && txn.localDate > currentMax.localDate)
            ) {
                largestTxn = txn
            }
        }

        val topRisingCategory = if (previousComparison?.hasPriorData == true) {
            sortedSlices
                .map { slice ->
                    val prevMinor = previousCategoryById[slice.categoryId] ?: 0L
                    val delta = slice.totalMinor - prevMinor
                    CategoryTrendDelta(
                        categoryId = slice.categoryId,
                        name = slice.name,
                        icon = slice.icon,
                        currentMinor = slice.totalMinor,
                        previousMinor = prevMinor,
                        deltaMinor = delta,
                        changePctBps = percentChangeBps(slice.totalMinor, prevMinor),
                    )
                }
                .filter { it.deltaMinor > 0L }
                .maxWithOrNull(
                    compareBy<CategoryTrendDelta> { it.deltaMinor }.thenBy { it.currentMinor },
                )
        } else {
            null
        }

        val largestCategoryName = largestTxn?.let { txn ->
            txn.categoryId?.let { categoryById[it]?.name } ?: "Uncategorized"
        }

        return SpendingPatternSummary(
            activeExpenseDays = activeExpenseDays,
            avgSpendPerActiveDayMinor = avgSpendPerActiveDay,
            weekdayExpenseMinor = weekdayExpenseMinor,
            weekendExpenseMinor = weekendExpenseMinor,
            topCategory = sortedSlices.firstOrNull(),
            topRisingCategory = topRisingCategory,
            largestExpenseAmountMinor = largestTxn?.amountMinor,
            largestExpenseDescription = largestTxn?.description?.takeIf { it.isNotBlank() } ?: largestCategoryName,
            largestExpenseDate = largestTxn?.localDate,
            largestExpenseCategoryName = largestCategoryName,
        )
    }

    private fun percentChangeBps(currentMinor: Long, previousMinor: Long): Int? {
        if (previousMinor <= 0L) return null
        val diff = currentMinor - previousMinor
        return BigDecimal.valueOf(diff)
            .multiply(BigDecimal.valueOf(10_000L))
            .divide(BigDecimal.valueOf(previousMinor), 0, RoundingMode.HALF_UP)
            .toInt()
    }

    fun computeSavingsRate(incomeMinor: Long, expenseMinor: Long): Pair<Int?, SavingsRateBand> {
        if (incomeMinor <= 0L) {
            return if (expenseMinor > 0L) {
                null to SavingsRateBand.OVERSPENDING
            } else {
                null to SavingsRateBand.NO_INCOME
            }
        }
        val net = incomeMinor - expenseMinor
        val exactBps = ((BigDecimal.valueOf(net)
            .multiply(BigDecimal.valueOf(10_000L)))
            .divide(BigDecimal.valueOf(incomeMinor), 0, RoundingMode.DOWN))
            .toInt()
        val band = when {
            exactBps >= 2_000 -> SavingsRateBand.AMAZING
            exactBps >= 1_000 -> SavingsRateBand.GOOD
            exactBps >= 0 -> SavingsRateBand.BREAKING_EVEN
            else -> SavingsRateBand.OVERSPENDING
        }
        return exactBps to band
    }

    private val utcTimeZone = TimeZone.getTimeZone("UTC")
    private val threadLocalUtcCalendar = object : ThreadLocal<Calendar>() {
        override fun initialValue(): Calendar = Calendar.getInstance(utcTimeZone)
    }
    private val threadLocalWeekdayFormatters = object : ThreadLocal<MutableMap<String, SimpleDateFormat>>() {
        override fun initialValue(): MutableMap<String, SimpleDateFormat> = HashMap(2)
    }

    private fun isWeekendIsoDate(isoDate: String): Boolean {
        val normalized = IsoDateValidator.normalizeAndValidate(isoDate) ?: return false
        val year = normalized.substring(0, 4).toInt()
        val month = normalized.substring(5, 7).toInt()
        val day = normalized.substring(8, 10).toInt()
        val cal = threadLocalUtcCalendar.get()!!
        cal.clear()
        cal.set(year, month - 1, day, 12, 0, 0)
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        return dow == Calendar.SATURDAY || dow == Calendar.SUNDAY
    }

    private fun shortWeekdayLabel(isoDate: String): String {
        val normalized = IsoDateValidator.normalizeAndValidate(isoDate) ?: return isoDate
        val year = normalized.substring(0, 4).toInt()
        val month = normalized.substring(5, 7).toInt()
        val day = normalized.substring(8, 10).toInt()
        val cal = threadLocalUtcCalendar.get()!!
        cal.clear()
        cal.set(year, month - 1, day, 12, 0, 0)
        val locale = Locale.getDefault()
        val fmt = threadLocalWeekdayFormatters.get()!!.getOrPut(locale.toLanguageTag()) {
            SimpleDateFormat("EEE", locale).apply {
                timeZone = utcTimeZone
            }
        }
        return fmt.format(cal.timeInMillis)
    }
}

fun TransactionEntity.toRustRecord(): TransactionRecord = TransactionRecord(
    id = id,
    kind = if (kind == "income") TransactionKind.INCOME else TransactionKind.EXPENSE,
    amount = Money(minor = amountMinor, currency = currency),
    categoryId = categoryId,
    description = description,
    notes = notes,
    localDate = localDate,
    timezoneId = timezoneId,
    createdAtMs = createdAtMs,
)
