package com.lucy.app.data.local

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppDatabaseTest {
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun seeds13DefaultCategoriesOnCreate() = runTest {
        // Trigger database open/onCreate
        val categories = db.categoryDao().observeAll().first()
        assertEquals(13, categories.size)
        assertEquals("Bills & Utilities", categories.first().name)
        assertEquals("Transportation", categories.last().name)
    }

    @Test
    fun enforcesUniqueCategoryNameAndIdempotentRewardEvents() = runTest {
        db.categoryDao().observeAll().first()

        // Duplicate name with IGNORE returns without duplicating row
        db.categoryDao().insertAllIgnore(
            listOf(
                CategoryEntity("cat_bills_dup", "Bills & Utilities", "⚡", "#f59e0b", false, 99),
            ),
        )
        assertEquals(13, db.categoryDao().observeAll().first().size)

        val reward1 = RewardEventEntity(
            id = "rew-1",
            kind = "daily_claim",
            xp = 50,
            coins = 10,
            sourceType = "daily_claim",
            sourceId = "2026-11-29",
            localDate = "2026-11-29",
            idempotencyKey = "daily:2026-11-29",
            createdAtMs = 1_000L,
        )
        val rewardDup = reward1.copy(id = "rew-2", xp = 999)

        val rowId1 = db.rewardLedgerDao().insertRewardEvent(reward1)
        val rowId2 = db.rewardLedgerDao().insertRewardEvent(rewardDup)

        assertEquals(true, rowId1 > 0L)
        assertEquals(-1L, rowId2)
        assertEquals(50L, db.rewardLedgerDao().observeTotalXp().first())
        assertEquals(10L, db.rewardLedgerDao().observeTotalCoins().first())
    }

    @Test
    fun goalEntryEnforcesForeignKeyConstraint() = runTest {
        val orphanEntry = GoalEntryEntity(
            id = "ge-1",
            goalId = "missing-goal",
            kind = "contribution",
            amountMinor = 5000L,
            note = null,
            occurredAtMs = 1_000L,
            deletedAtMs = null,
        )
        var failed = false
        try {
            db.goalDao().insertEntry(orphanEntry)
        } catch (_: SQLiteConstraintException) {
            failed = true
        }
        assertEquals(true, failed)
    }

    @Test
    fun aggregatesTransactionsBeyond100RowsAccurately() = runTest {
        db.categoryDao().observeAll().first()
        for (i in 1..150) {
            db.transactionDao().insert(
                TransactionEntity(
                    id = "txn-$i",
                    kind = if (i % 2 == 0) "income" else "expense",
                    amountMinor = 100L,
                    currency = "USD",
                    categoryId = "cat_food",
                    description = "Item $i",
                    notes = null,
                    localDate = "2026-11-29",
                    timezoneId = "UTC",
                    createdAtMs = i.toLong(),
                ),
            )
        }
        assertEquals(150, db.transactionDao().observeCount().first())
        assertEquals(7_500L, db.transactionDao().observeTotalByKind("income", "USD").first())
        assertEquals(7_500L, db.transactionDao().observeTotalByKind("expense", "USD").first())
    }
}
