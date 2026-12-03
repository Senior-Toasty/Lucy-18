package com.lucy.app.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.rust.NativeLucyCoreClient
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.local.AppDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uniffi.lucy_core.TransactionKind

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TransactionRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: TransactionRepository
    private var nowTick = 1_700_000_000_000L

    private val clock = object : ClockProvider {
        override fun nowEpochMs(): Long = ++nowTick
        override fun todayIsoLocalDate(): String = "2026-11-29"
        override fun timezoneId(): String = "America/Los_Angeles"
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        val client = NativeLucyCoreClient()
        val gamificationRepo = GamificationRepository(
            db = db,
            rewardLedgerDao = db.rewardLedgerDao(),
            achievementDao = db.achievementDao(),
            dailyClaimDao = db.dailyClaimDao(),
            streakStateDao = db.streakStateDao(),
            profileDao = db.profileDao(),
            transactionDao = db.transactionDao(),
            goalDao = db.goalDao(),
            lucyCoreClient = client,
            clockProvider = clock,
        )
        repo = TransactionRepository(
            db = db,
            transactionDao = db.transactionDao(),
            categoryDao = db.categoryDao(),
            gamificationRepository = gamificationRepo,
            lucyCoreClient = client,
            clockProvider = clock,
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun validatesBeforeSavePreventsDuplicatesAndUpdatesTotalsOnEditAndDelete() = runTest {
        db.categoryDao().observeAll().first()

        val invalidZero = repo.addTransaction(
            id = "t-invalid-0",
            kind = TransactionKind.EXPENSE,
            amountInput = "0.00",
            currency = "USD",
            categoryId = "cat_food",
            description = "Zero",
            notes = null,
            localDate = "2026-11-29",
        )
        assertTrue(invalidZero is AppResult.Failure && invalidZero.error is AppError.Validation)
        assertEquals(0, repo.observeTransactions().first().size)

        val invalidJpyDecimal = repo.addTransaction(
            id = "t-invalid-jpy",
            kind = TransactionKind.EXPENSE,
            amountInput = "100.50",
            currency = "JPY",
            categoryId = "cat_food",
            description = "Ramen",
            notes = null,
            localDate = "2026-11-29",
        )
        assertTrue(invalidJpyDecimal is AppResult.Failure && invalidJpyDecimal.error is AppError.Validation)

        val addIncome = repo.addTransaction(
            id = "t-1",
            kind = TransactionKind.INCOME,
            amountInput = "1000.00",
            currency = "USD",
            categoryId = "cat_salary",
            description = "Salary",
            notes = "Monthly",
            localDate = "2026-11-29",
        )
        assertTrue(addIncome is AppResult.Success)

        // Duplicate ID rejected cleanly
        val dup = repo.addTransaction(
            id = "t-1",
            kind = TransactionKind.INCOME,
            amountInput = "1000.00",
            currency = "USD",
            categoryId = "cat_salary",
            description = "Salary",
            notes = null,
            localDate = "2026-11-29",
        )
        assertTrue(dup is AppResult.Failure && dup.error is AppError.FinancialRule)

        val addExpense = repo.addTransaction(
            id = "t-2",
            kind = TransactionKind.EXPENSE,
            amountInput = "250.25",
            currency = "USD",
            categoryId = "cat_groceries",
            description = "Groceries",
            notes = null,
            localDate = "2026-11-29",
        )
        assertTrue(addExpense is AppResult.Success)

        val afterAdd = repo.observeTotalsForCurrency("USD").first()
        assertEquals(100_000L, afterAdd.incomeMinor)
        assertEquals(25_025L, afterAdd.expenseMinor)
        assertEquals(74_975L, afterAdd.netMinor)

        // Edit updates derived balance
        val editRes = repo.updateTransaction(
            id = "t-2",
            kind = TransactionKind.EXPENSE,
            amountInput = "100.00",
            currency = "USD",
            categoryId = "cat_groceries",
            description = "Groceries adjusted",
            notes = "Corrected",
            localDate = "2026-11-28",
        )
        assertTrue(editRes is AppResult.Success)
        val afterEdit = repo.observeTotalsForCurrency("USD").first()
        assertEquals(10_000L, afterEdit.expenseMinor)
        assertEquals(90_000L, afterEdit.netMinor)

        // Delete updates derived balance
        val delRes = repo.deleteTransaction("t-2")
        assertTrue(delRes is AppResult.Success)
        val afterDelete = repo.observeTotalsForCurrency("USD").first()
        assertEquals(0L, afterDelete.expenseMinor)
        assertEquals(100_000L, afterDelete.netMinor)
        assertEquals(1, afterDelete.count)
    }

    @Test
    fun aggregatesBeyond100RowsUncapped() = runTest {
        db.categoryDao().observeAll().first()
        for (i in 1..150) {
            val res = repo.addTransaction(
                id = "bulk-$i",
                kind = TransactionKind.EXPENSE,
                amountInput = "1.00",
                currency = "USD",
                categoryId = "cat_food",
                description = "Item $i",
                notes = null,
                localDate = "2026-11-29",
            )
            assertTrue(res is AppResult.Success)
        }
        val totals = repo.observeTotalsForCurrency("USD").first()
        assertEquals(150, totals.count)
        assertEquals(15_000L, totals.expenseMinor)
    }
}
