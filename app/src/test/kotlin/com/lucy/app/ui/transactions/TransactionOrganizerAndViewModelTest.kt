package com.lucy.app.ui.transactions

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lucy.app.core.analytics.TransactionGroupingMode
import com.lucy.app.core.analytics.TransactionOrganizer
import com.lucy.app.core.analytics.TransactionPeriodFilter
import com.lucy.app.core.analytics.TransactionSortOption
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.local.CategoryEntity
import com.lucy.app.data.local.ProfileEntity
import com.lucy.app.data.local.TransactionEntity
import com.lucy.app.data.prefs.UserPreferencesRepository
import com.lucy.app.data.repository.CategoryRepository
import com.lucy.app.data.repository.GamificationRepository
import com.lucy.app.data.repository.ProfileRepository
import com.lucy.app.data.repository.TransactionRepository
import com.lucy.app.testutil.FakeGamificationCoreClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TransactionOrganizerAndViewModelTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var db: AppDatabase
    private lateinit var prefsRepo: UserPreferencesRepository

    private val clock = object : ClockProvider {
        override fun nowEpochMs(): Long = 1_764_590_400_000L
        override fun todayIsoLocalDate(): String = "2026-12-08"
        override fun timezoneId(): String = "UTC"
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        prefsRepo = UserPreferencesRepository(
            PreferenceDataStoreFactory.create(
                scope = TestScope(UnconfinedTestDispatcher(testDispatcher.scheduler)),
                produceFile = { tmpFolder.newFile("txn_vm_prefs.preferences_pb") },
            ),
        )
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun organizerFiltersSortsGroupsAndNeverMixesCurrencies() {
        val catFood = CategoryEntity("cat_food", "Food", "utensils", "#f97316", true, 1)
        val catSalary = CategoryEntity("cat_salary", "Salary", "briefcase", "#10b981", true, 2)
        val categoriesById = listOf(catFood, catSalary).associateBy { it.id }
        val categoryNames = categoriesById.mapValues { it.value.name }

        val txns = listOf(
            TransactionEntity("t1", "income", 200_000L, "USD", "cat_salary", "Payday", "Monthly", "2026-12-05", "UTC", 10L),
            TransactionEntity("t2", "expense", 4_500L, "USD", "cat_food", "Groceries", null, "2026-12-08", "UTC", 20L),
            TransactionEntity("t3", "expense", 1_200L, "EUR", "cat_food", "Espresso", "Cafe", "2026-12-07", "UTC", 15L),
            TransactionEntity("t4", "expense", 9_000L, "USD", "cat_food", "Old Dinner", null, "2026-11-15", "UTC", 5L),
        )

        // Period filter: THIS_MONTH excludes November txn
        val thisMonth = TransactionOrganizer.filterAndSort(
            transactions = txns,
            categoryNameById = categoryNames,
            todayIsoDate = "2026-12-08",
            searchQuery = "",
            typeFilter = TransactionTypeFilter.ALL,
            selectedCategoryId = null,
            periodFilter = TransactionPeriodFilter.THIS_MONTH,
            selectedCurrency = null,
            sortOption = TransactionSortOption.AMOUNT_HIGHEST,
        )
        assertEquals(listOf("t1", "t2", "t3"), thisMonth.map { it.id })

        // Mixed currency summary never mixes USD + EUR into a fake single sum
        val mixedSummary = TransactionOrganizer.summarizeTransactions(thisMonth, "USD")
        assertTrue(mixedSummary.hasMixedCurrencies)
        assertNull(mixedSummary.singleCurrencySummary)
        assertEquals(listOf("USD", "EUR"), mixedSummary.perCurrencySummaries.map { it.currency })

        // Grouping by category leaves multi-currency category group singleCurrencySummary null
        val byCat = TransactionOrganizer.groupTransactions(
            transactions = thisMonth,
            mode = TransactionGroupingMode.BY_CATEGORY,
            todayIsoDate = "2026-12-08",
            categoryById = categoriesById,
            activeCurrency = "USD",
        )
        val foodGroup = byCat.first { it.key == "cat_cat_food" }
        assertNull(foodGroup.singleCurrencySummary)
        assertEquals(2, foodGroup.perCurrencySummaries.size)

        // Currency filter USD yields exact single-currency subtotal
        val usdOnly = TransactionOrganizer.filterAndSort(
            transactions = txns,
            categoryNameById = categoryNames,
            todayIsoDate = "2026-12-08",
            searchQuery = "",
            typeFilter = TransactionTypeFilter.ALL,
            selectedCategoryId = null,
            periodFilter = TransactionPeriodFilter.THIS_MONTH,
            selectedCurrency = "USD",
            sortOption = TransactionSortOption.DATE_OLDEST,
        )
        assertEquals(listOf("t1", "t2"), usdOnly.map { it.id })
        val usdSummary = TransactionOrganizer.summarizeTransactions(usdOnly, "USD")
        assertEquals(195_500L, usdSummary.singleCurrencySummary?.netMinor)
    }

    @Test
    fun transactionsViewModelExposesSortingFilteringGroupingAndReset() = runTest(testDispatcher) {
        val client = FakeGamificationCoreClient()
        db.profileDao().upsert(
            ProfileEntity(1, "Sam", "USD", "UTC", "classic-lucy", 1L),
        )
        db.transactionDao().insert(
            TransactionEntity("t1", "income", 10_000L, "USD", "cat_salary", "Shift", null, "2026-12-07", "UTC", 1L),
        )
        db.transactionDao().insert(
            TransactionEntity("t2", "expense", 2_500L, "USD", "cat_food", "Lunch", null, "2026-12-08", "UTC", 2L),
        )
        db.transactionDao().insert(
            TransactionEntity("t3", "expense", 3_000L, "EUR", "cat_food", "Paris Coffee", null, "2026-11-20", "UTC", 3L),
        )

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
        val viewModel = TransactionsViewModel(
            profileRepository = ProfileRepository(db, db.profileDao(), prefsRepo, gamificationRepo, client, clock),
            transactionRepository = TransactionRepository(db, db.transactionDao(), db.categoryDao(), gamificationRepo, client, clock),
            categoryRepository = CategoryRepository(db, db.categoryDao()),
            lucyCoreClient = client,
            clockProvider = clock,
            computationDispatcher = testDispatcher,
        )

        val collector = launch { viewModel.uiState.collect { } }
        advanceUntilIdle()

        var ready = viewModel.uiState.first { it is TransactionsUiState.Ready } as TransactionsUiState.Ready
        assertEquals(3, ready.filteredTransactions.size)
        assertTrue(ready.filteredSummary.hasMixedCurrencies)

        viewModel.setPeriodFilter(TransactionPeriodFilter.LAST_7_DAYS)
        viewModel.setSortOption(TransactionSortOption.AMOUNT_HIGHEST)
        viewModel.setGroupingMode(TransactionGroupingMode.BY_CURRENCY)
        advanceUntilIdle()

        ready = viewModel.uiState.first {
            it is TransactionsUiState.Ready && it.groupingMode == TransactionGroupingMode.BY_CURRENCY
        } as TransactionsUiState.Ready
        assertEquals(listOf("t1", "t2"), ready.filteredTransactions.map { it.id })
        assertEquals(1, ready.groupedTransactions.size)
        assertEquals("USD", ready.groupedTransactions.first().singleCurrencySummary?.currency)

        viewModel.clearFilters()
        advanceUntilIdle()
        ready = viewModel.uiState.first {
            it is TransactionsUiState.Ready && it.groupingMode == TransactionGroupingMode.BY_DAY
        } as TransactionsUiState.Ready
        assertEquals(TransactionPeriodFilter.ALL, ready.periodFilter)
        assertEquals(3, ready.filteredTransactions.size)

        collector.cancel()
    }
}
