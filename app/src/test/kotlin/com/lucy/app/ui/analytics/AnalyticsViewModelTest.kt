package com.lucy.app.ui.analytics

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lucy.app.core.analytics.AnalyticsPeriod
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.local.AppDatabase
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
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uniffi.lucy_core.CurrencyInfo

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AnalyticsViewModelTest {
    @get:Rule
    val tmpFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var db: AppDatabase
    private lateinit var prefsRepo: UserPreferencesRepository

    private val fixedClock = object : ClockProvider {
        override fun nowEpochMs(): Long = 1_700_000_000_000L
        override fun todayIsoLocalDate(): String = "2026-11-29"
        override fun timezoneId(): String = "UTC"
        override fun currentHourOfDay(): Int = 14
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
                produceFile = { tmpFolder.newFile("analytics_prefs.preferences_pb") },
            ),
        )
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun switchesPeriodsOver520TransactionsInRoomAndSeparatesCurrencies() = runTest(testDispatcher) {
        val client = FakeAnalyticsVmCoreClient()
        db.profileDao().upsert(
            ProfileEntity(
                id = 1,
                displayName = "Sam",
                currency = "USD",
                timezoneId = "UTC",
                themeId = "classic-lucy",
                createdAtMs = 1L,
            ),
        )
        // 510 USD transactions in November + 10 USD transactions in October + 1 JPY transaction
        for (i in 1..510) {
            db.transactionDao().insert(
                TransactionEntity(
                    id = "nov-$i",
                    kind = if (i % 10 == 0) "income" else "expense",
                    amountMinor = 500L,
                    currency = "USD",
                    categoryId = "cat_food",
                    description = "Nov $i",
                    notes = null,
                    localDate = if (i <= 100) "2026-11-29" else "2026-11-10",
                    timezoneId = "UTC",
                    createdAtMs = i.toLong(),
                ),
            )
        }
        for (i in 1..10) {
            db.transactionDao().insert(
                TransactionEntity(
                    id = "oct-$i",
                    kind = "expense",
                    amountMinor = 1_000L,
                    currency = "USD",
                    categoryId = "cat_transport",
                    description = "Oct $i",
                    notes = null,
                    localDate = "2026-10-15",
                    timezoneId = "UTC",
                    createdAtMs = (1000 + i).toLong(),
                ),
            )
        }
        db.transactionDao().insert(
            TransactionEntity(
                id = "jpy-1",
                kind = "expense",
                amountMinor = 1_500L,
                currency = "JPY",
                categoryId = "cat_food",
                description = "Ramen",
                notes = null,
                localDate = "2026-11-29",
                timezoneId = "Asia/Tokyo",
                createdAtMs = 2000L,
            ),
        )

        val gamificationRepository = GamificationRepository(
            db = db,
            rewardLedgerDao = db.rewardLedgerDao(),
            achievementDao = db.achievementDao(),
            dailyClaimDao = db.dailyClaimDao(),
            streakStateDao = db.streakStateDao(),
            profileDao = db.profileDao(),
            transactionDao = db.transactionDao(),
            goalDao = db.goalDao(),
            lucyCoreClient = client,
            clockProvider = fixedClock,
        )
        val viewModel = AnalyticsViewModel(
            profileRepository = ProfileRepository(db, db.profileDao(), prefsRepo, gamificationRepository, client, fixedClock),
            preferencesRepository = prefsRepo,
            transactionRepository = TransactionRepository(db, db.transactionDao(), db.categoryDao(), gamificationRepository, client, fixedClock),
            categoryRepository = CategoryRepository(db, db.categoryDao()),
            goalDao = db.goalDao(),
            lucyCoreClient = client,
            clockProvider = fixedClock,
        )

        val collector = launch { viewModel.uiState.collect { } }
        advanceUntilIdle()

        val monthReady = viewModel.uiState.first { it is AnalyticsUiState.Ready } as AnalyticsUiState.Ready
        assertEquals(AnalyticsPeriod.THIS_MONTH, monthReady.snapshot.period)
        assertEquals(510, monthReady.snapshot.transactionCount)
        assertEquals(listOf("JPY"), monthReady.otherCurrencies)

        viewModel.selectPeriod(AnalyticsPeriod.LAST_7_DAYS)
        advanceUntilIdle()
        val weekReady = viewModel.uiState.value as AnalyticsUiState.Ready
        assertEquals(AnalyticsPeriod.LAST_7_DAYS, weekReady.snapshot.period)
        assertEquals(100, weekReady.snapshot.transactionCount)

        viewModel.selectPeriod(AnalyticsPeriod.ALL_TIME)
        advanceUntilIdle()
        val allReady = viewModel.uiState.value as AnalyticsUiState.Ready
        assertEquals(AnalyticsPeriod.ALL_TIME, allReady.snapshot.period)
        assertEquals(520, allReady.snapshot.transactionCount)

        collector.cancel()
    }

    private class FakeAnalyticsVmCoreClient : FakeGamificationCoreClient() {
        override fun supportedCurrencies(): AppResult<List<CurrencyInfo>> = AppResult.Success(
            listOf(
                CurrencyInfo("USD", 2u, "US$", "US Dollar"),
                CurrencyInfo("JPY", 0u, "¥", "Japanese Yen"),
            ),
        )
    }
}
