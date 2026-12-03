package com.lucy.app.core.analytics

import com.lucy.app.core.error.AppResult
import com.lucy.app.data.local.CategoryEntity
import com.lucy.app.data.local.GoalEntity
import com.lucy.app.data.local.GoalEntryEntity
import com.lucy.app.data.local.TransactionEntity
import com.lucy.app.testutil.FakeGamificationCoreClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class AnalyticsCalculatorTest {
    private val client = FakeGamificationCoreClient()

    @Test
    fun calculatesUncappedTotalsOver550Transactions() {
        val txns = (1..550).map { idx ->
            TransactionEntity(
                id = "txn-$idx",
                kind = if (idx % 5 == 0) "income" else "expense",
                amountMinor = 1_000L, // $10.00
                currency = "USD",
                categoryId = "cat_food",
                description = "Entry $idx",
                notes = null,
                localDate = if (idx % 2 == 0) "2026-11-29" else "2026-11-25",
                timezoneId = "UTC",
                createdAtMs = idx.toLong(),
            )
        }
        val categories = listOf(
            CategoryEntity("cat_food", "Food", "🍔", "#f59e0b", isDefault = true, sortOrder = 1),
        )

        val res = AnalyticsCalculator.calculate(
            period = AnalyticsPeriod.THIS_MONTH,
            todayIso = "2026-11-29",
            timezoneId = "UTC",
            activeCurrency = "USD",
            allTransactions = txns,
            categories = categories,
            goals = emptyList(),
            goalEntries = emptyList(),
            lucyCoreClient = client,
        )
        assertTrue(res is AppResult.Success)
        val snap = (res as AppResult.Success).data
        assertEquals(550, snap.transactionCount)
        assertEquals(110_000L, snap.totalIncomeMinor)
        assertEquals(440_000L, snap.totalExpenseMinor)
        assertEquals(-330_000L, snap.netCashflowMinor)
        assertEquals(29, snap.range.dayCount)
        // 440_000 / 29 = 15_172
        assertEquals(15_172L, snap.avgDailySpendMinor)
    }

    @Test
    fun periodRangesUseActualDaysRatherThanHardcodedThirty() {
        val seven = AnalyticsCalculator.computePeriodRange(
            AnalyticsPeriod.LAST_7_DAYS,
            todayIso = "2026-11-29",
            earliestTxnIso = "2026-01-01",
        )
        assertEquals("2026-11-23", seven.startIso)
        assertEquals("2026-11-29", seven.endIso)
        assertEquals(7, seven.dayCount)

        val monthDay1 = AnalyticsCalculator.computePeriodRange(
            AnalyticsPeriod.THIS_MONTH,
            todayIso = "2026-11-01",
            earliestTxnIso = "2026-01-01",
        )
        assertEquals("2026-11-01", monthDay1.startIso)
        assertEquals("2026-11-01", monthDay1.endIso)
        assertEquals(1, monthDay1.dayCount)

        val thirty = AnalyticsCalculator.computePeriodRange(
            AnalyticsPeriod.LAST_30_DAYS,
            todayIso = "2026-11-29",
            earliestTxnIso = null,
        )
        assertEquals("2026-10-31", thirty.startIso)
        assertEquals("2026-11-29", thirty.endIso)
        assertEquals(30, thirty.dayCount)

        val allTime = AnalyticsCalculator.computePeriodRange(
            AnalyticsPeriod.ALL_TIME,
            todayIso = "2026-11-29",
            earliestTxnIso = "2026-11-20",
        )
        assertEquals("2026-11-20", allTime.startIso)
        assertEquals("2026-11-29", allTime.endIso)
        assertEquals(10, allTime.dayCount)
    }

    @Test
    fun goalEntriesRespectNonUtcLocalDateBoundariesAndZeroFill7Days() {
        // 2026-11-30T03:00:00Z -> 2026-11-29 19:00 in America/Los_Angeles, 2026-11-30 12:00 in Asia/Tokyo
        val utcFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val boundaryEpochMs = utcFmt.parse("2026-11-30T03:00:00Z")!!.time

        val goals = listOf(
            GoalEntity("g1", "Trip", null, 50_000L, "USD", null, "travel", "#3b82f6", null, null, false, 1L),
        )
        val entries = listOf(
            GoalEntryEntity("e1", "g1", "contribution", 5_000L, "deposit", boundaryEpochMs, null),
            GoalEntryEntity("e2", "g1", "withdrawal", 1_000L, "refund", boundaryEpochMs, null),
            GoalEntryEntity("e3", "g1", "contribution", 9_999L, "deleted", boundaryEpochMs, 100L),
        )

        val laSnap = (
            AnalyticsCalculator.calculate(
                period = AnalyticsPeriod.LAST_7_DAYS,
                todayIso = "2026-11-29",
                timezoneId = "America/Los_Angeles",
                activeCurrency = "USD",
                allTransactions = emptyList(),
                categories = emptyList(),
                goals = goals,
                goalEntries = entries,
                lucyCoreClient = client,
            ) as AppResult.Success
            ).data

        assertEquals(5_000L, laSnap.goalContributedMinor)
        assertEquals(1_000L, laSnap.goalWithdrawnMinor)
        assertEquals(7, laSnap.last7DaysSeries.size)
        assertEquals("2026-11-23", laSnap.last7DaysSeries.first().localDate)
        assertEquals("2026-11-29", laSnap.last7DaysSeries.last().localDate)

        val tokyoSnap = (
            AnalyticsCalculator.calculate(
                period = AnalyticsPeriod.LAST_7_DAYS,
                todayIso = "2026-11-29",
                timezoneId = "Asia/Tokyo",
                activeCurrency = "USD",
                allTransactions = emptyList(),
                categories = emptyList(),
                goals = goals,
                goalEntries = entries,
                lucyCoreClient = client,
            ) as AppResult.Success
            ).data

        assertEquals(0L, tokyoSnap.goalContributedMinor)
        assertEquals(0L, tokyoSnap.goalWithdrawnMinor)
    }

    @Test
    fun savingsRateBandsCoverAllBoundaryCases() {
        assertEquals(null to SavingsRateBand.NO_INCOME, AnalyticsCalculator.computeSavingsRate(0L, 0L))
        assertEquals(null to SavingsRateBand.OVERSPENDING, AnalyticsCalculator.computeSavingsRate(0L, 500L))
        assertEquals(2_000 to SavingsRateBand.AMAZING, AnalyticsCalculator.computeSavingsRate(10_000L, 8_000L))
        assertEquals(1_999 to SavingsRateBand.GOOD, AnalyticsCalculator.computeSavingsRate(10_000L, 8_001L))
        assertEquals(1_000 to SavingsRateBand.GOOD, AnalyticsCalculator.computeSavingsRate(10_000L, 9_000L))
        assertEquals(0 to SavingsRateBand.BREAKING_EVEN, AnalyticsCalculator.computeSavingsRate(10_000L, 10_000L))
        assertEquals(-2_500 to SavingsRateBand.OVERSPENDING, AnalyticsCalculator.computeSavingsRate(10_000L, 12_500L))
    }

    @Test
    fun groupsCategoriesAboveFiveIntoOtherAndFiltersCurrency() {
        val categories = (1..7).map { i ->
            CategoryEntity("c$i", "Cat $i", "📦", "#3b82f6", false, i)
        }
        val txns = (1..7).map { i ->
            TransactionEntity(
                id = "t$i",
                kind = "expense",
                amountMinor = (8 - i) * 100L,
                currency = "JPY",
                categoryId = "c$i",
                description = "D$i",
                notes = null,
                localDate = "2026-11-29",
                timezoneId = "Asia/Tokyo",
                createdAtMs = i.toLong(),
            )
        } + TransactionEntity(
            id = "usd_ignored",
            kind = "expense",
            amountMinor = 99_999L,
            currency = "USD",
            categoryId = "c1",
            description = "Other currency",
            notes = null,
            localDate = "2026-11-29",
            timezoneId = "UTC",
            createdAtMs = 99L,
        )

        val snap = (
            AnalyticsCalculator.calculate(
                period = AnalyticsPeriod.THIS_MONTH,
                todayIso = "2026-11-29",
                timezoneId = "Asia/Tokyo",
                activeCurrency = "JPY",
                allTransactions = txns,
                categories = categories,
                goals = emptyList(),
                goalEntries = emptyList(),
                lucyCoreClient = client,
            ) as AppResult.Success
            ).data

        // 700 + 600 + 500 + 400 + 300 + 200 + 100 = 2800 JPY (USD row excluded)
        assertEquals("JPY", snap.currency)
        assertEquals(2_800L, snap.totalExpenseMinor)
        assertEquals(6, snap.categorySlices.size)
        assertEquals("Other (2)", snap.categorySlices.last().name)
        assertNull(snap.categorySlices.last().categoryId)
        assertEquals(300L, snap.categorySlices.last().totalMinor)
    }

}
