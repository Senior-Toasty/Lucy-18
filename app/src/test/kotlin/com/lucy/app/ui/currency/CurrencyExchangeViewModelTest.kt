package com.lucy.app.ui.currency

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.cloud.NoOpAuthSessionService
import com.lucy.app.data.currency.CachedExchangeRateSnapshot
import com.lucy.app.data.currency.ConnectivityObserver
import com.lucy.app.data.currency.ExchangeRateJsonParser
import com.lucy.app.data.currency.ExchangeRateNetworkClient
import com.lucy.app.data.currency.ExchangeRateNetworkResponse
import com.lucy.app.data.currency.ExchangeRateRepository
import com.lucy.app.data.currency.HistoricalRatePoint
import com.lucy.app.data.currency.HistoryRange
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.local.GoalEntity
import com.lucy.app.data.local.TransactionEntity
import com.lucy.app.data.prefs.CurrencyPair
import com.lucy.app.data.prefs.UserPreferencesRepository
import com.lucy.app.data.repository.GamificationRepository
import com.lucy.app.data.repository.ProfileRepository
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
import org.junit.Assert.assertFalse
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
class CurrencyExchangeViewModelTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var db: AppDatabase
    private lateinit var prefsRepository: UserPreferencesRepository
    private val fakeCore = FakeGamificationCoreClient()
    private lateinit var networkClient: FakeVmNetworkClient
    private lateinit var clock: MutableTestClock

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        val dataStore = PreferenceDataStoreFactory.create(
            scope = TestScope(UnconfinedTestDispatcher(testDispatcher.scheduler)),
            produceFile = { tmpFolder.newFile("fx_vm_test.preferences_pb") },
        )
        prefsRepository = UserPreferencesRepository(dataStore)
        networkClient = FakeVmNetworkClient()
        clock = MutableTestClock()
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun convertsAmountsSwapsPairsManagesWatchlistAndNeverMutatesLedger() = runTest {
        val gamificationRepo = GamificationRepository(
            db = db,
            rewardLedgerDao = db.rewardLedgerDao(),
            achievementDao = db.achievementDao(),
            dailyClaimDao = db.dailyClaimDao(),
            streakStateDao = db.streakStateDao(),
            profileDao = db.profileDao(),
            transactionDao = db.transactionDao(),
            goalDao = db.goalDao(),
            lucyCoreClient = fakeCore,
            clockProvider = clock,
        )
        val profileRepo = ProfileRepository(
            db = db,
            profileDao = db.profileDao(),
            preferencesRepository = prefsRepository,
            gamificationRepository = gamificationRepo,
            lucyCoreClient = fakeCore,
            clockProvider = clock,
        )
        profileRepo.completeOnboarding("Sam", "USD", "classic-lucy")
        val initialTxn = TransactionEntity(
            id = "tx_guard_1",
            kind = "income",
            amountMinor = 50_000L,
            currency = "USD",
            categoryId = "cat_salary",
            description = "Salary",
            notes = null,
            localDate = "2026-12-01",
            timezoneId = "UTC",
            createdAtMs = 1_000L,
        )
        db.transactionDao().insert(initialTxn)
        val initialGoal = GoalEntity(
            id = "goal_guard_1",
            name = "Reserve",
            description = null,
            targetMinor = 100_000L,
            currency = "USD",
            deadlineDate = null,
            icon = "savings",
            color = "#22c55e",
            archivedAtMs = null,
            completedAtMs = null,
            rewardGranted = false,
            createdAtMs = 1_000L,
        )
        db.goalDao().insertGoal(initialGoal)

        val fxRepo = ExchangeRateRepository(
            networkClient = networkClient,
            preferencesRepository = prefsRepository,
            lucyCoreClient = fakeCore,
            connectivityObserver = object : ConnectivityObserver {
                override fun isOnline(): Boolean = true
            },
            clockProvider = clock,
        )
        val viewModel = CurrencyExchangeViewModel(
            lucyCoreClient = fakeCore,
            exchangeRateRepository = fxRepo,
            preferencesRepository = prefsRepository,
            profileRepository = profileRepo,
            authSessionService = NoOpAuthSessionService,
            clockProvider = clock,
        )

        val collectorJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }
        advanceUntilIdle()

        var state = viewModel.uiState.first { !it.isLoading && it.ratesState is CurrencyRatesSectionState.Ready }
        assertFalse(state.isLoading)
        assertEquals(50, state.currencies.size)
        assertEquals("USD", state.preferredBaseCurrency)
        assertEquals("USD", state.sourceCurrency)
        assertEquals("EUR", state.targetCurrency)

        // Default 100 USD -> 92.50 EUR at 0.925
        val initialValid = state.conversionState as ConversionOutputState.Valid
        assertEquals("€92.50", initialValid.formattedConverted)

        // Convert USD -> KWD (3-decimal currency)
        viewModel.setTargetCurrency("KWD")
        viewModel.onAmountInputChange("10.00")
        state = viewModel.uiState.first {
            it.targetCurrency == "KWD" &&
                (it.conversionState as? ConversionOutputState.Valid)?.formattedConverted == "KD3.080"
        }
        val kwdConversion = state.conversionState as ConversionOutputState.Valid
        assertEquals("KD3.080", kwdConversion.formattedConverted)

        // Swap KWD <-> USD and enter 3-decimal amount
        viewModel.swapSourceAndTarget()
        viewModel.onAmountInputChange("2.000")
        state = viewModel.uiState.first {
            it.sourceCurrency == "KWD" &&
                it.targetCurrency == "USD" &&
                it.conversionState is ConversionOutputState.Valid &&
                it.recentPairs.firstOrNull() == CurrencyPair("KWD", "USD")
        }
        assertEquals("KWD", state.sourceCurrency)
        assertEquals("USD", state.targetCurrency)
        assertTrue(state.conversionState is ConversionOutputState.Valid)
        assertEquals(CurrencyPair("KWD", "USD"), state.recentPairs.first())

        // Invalid over-precision input maps cleanly to ConversionOutputState.Error
        viewModel.onAmountInputChange("2.1234")
        state = viewModel.uiState.first { it.conversionState is ConversionOutputState.Error }
        assertTrue(state.conversionState is ConversionOutputState.Error)

        // Clear amount maps to ConversionOutputState.Empty
        viewModel.onClearAmount()
        state = viewModel.uiState.first { it.conversionState == ConversionOutputState.Empty }
        assertEquals(ConversionOutputState.Empty, state.conversionState)

        // Add/remove watchlist currency & change preferred base currency
        viewModel.addWatchlistCurrency("KWD")
        state = viewModel.uiState.first { "KWD" in it.watchlistCurrencies }
        assertTrue("KWD" in state.watchlistCurrencies)

        viewModel.removeWatchlistCurrency("KWD")
        state = viewModel.uiState.first { "KWD" !in it.watchlistCurrencies }
        assertFalse("KWD" in state.watchlistCurrencies)

        viewModel.setPreferredBaseCurrency("JPY")
        state = viewModel.uiState.first {
            it.preferredBaseCurrency == "JPY" &&
                (it.ratesState as? CurrencyRatesSectionState.Ready)?.snapshot?.baseCurrency == "JPY"
        }
        assertEquals("JPY", state.preferredBaseCurrency)
        assertEquals("JPY", (state.ratesState as CurrencyRatesSectionState.Ready).snapshot.baseCurrency)

        // Switch history range
        viewModel.onSelectHistoryRange(HistoryRange.YEAR_1Y)
        state = viewModel.uiState.first {
            it.historyRange == HistoryRange.YEAR_1Y &&
                it.historyState is CurrencyHistorySectionState.Ready
        }
        assertEquals(HistoryRange.YEAR_1Y, state.historyRange)
        assertTrue(state.historyState is CurrencyHistorySectionState.Ready)

        // Verify Room financial ledger was NEVER modified by any conversion, swap, or preference update
        val txns = db.transactionDao().observeAll().first()
        val goals = db.goalDao().observeGoals().first()
        assertEquals(listOf(initialTxn), txns)
        assertEquals(listOf(initialGoal), goals)

        collectorJob.cancel()
    }

    @Test
    fun manualRefreshForcesOncePerTapAndAutoCheckRespectsCacheAndCooldown() = runTest {
        val gamificationRepo = GamificationRepository(
            db = db,
            rewardLedgerDao = db.rewardLedgerDao(),
            achievementDao = db.achievementDao(),
            dailyClaimDao = db.dailyClaimDao(),
            streakStateDao = db.streakStateDao(),
            profileDao = db.profileDao(),
            transactionDao = db.transactionDao(),
            goalDao = db.goalDao(),
            lucyCoreClient = fakeCore,
            clockProvider = clock,
        )
        val profileRepo = ProfileRepository(
            db = db,
            profileDao = db.profileDao(),
            preferencesRepository = prefsRepository,
            gamificationRepository = gamificationRepo,
            lucyCoreClient = fakeCore,
            clockProvider = clock,
        )
        profileRepo.completeOnboarding("Sam", "USD", "classic-lucy")
        val fxRepo = ExchangeRateRepository(
            networkClient = networkClient,
            preferencesRepository = prefsRepository,
            lucyCoreClient = fakeCore,
            connectivityObserver = object : ConnectivityObserver {
                override fun isOnline(): Boolean = true
            },
            clockProvider = clock,
        )
        val viewModel = CurrencyExchangeViewModel(
            lucyCoreClient = fakeCore,
            exchangeRateRepository = fxRepo,
            preferencesRepository = prefsRepository,
            profileRepository = profileRepo,
            authSessionService = NoOpAuthSessionService,
            clockProvider = clock,
        )

        var collectorJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }
        advanceUntilIdle()
        viewModel.uiState.first { !it.isLoading && it.ratesState is CurrencyRatesSectionState.Ready }
        assertEquals(1, networkClient.openErCallCount)

        // Auto-check while cache is fresh (and cooldown repeated) triggers zero extra network calls
        viewModel.refreshIfCacheExpired()
        clock.nowMs += 60_000L
        viewModel.refreshIfCacheExpired()
        advanceUntilIdle()
        assertEquals(1, networkClient.openErCallCount)

        // Manual refresh increments network count once
        viewModel.refreshRates()
        advanceUntilIdle()
        assertEquals(2, networkClient.openErCallCount)

        // Switching away past WhileSubscribed(5_000) and returning does NOT re-force a manual refresh
        collectorJob.cancel()
        testScheduler.advanceTimeBy(6_000L)
        advanceUntilIdle()

        collectorJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }
        advanceUntilIdle()
        // StateFlow replays the stale LIVE snapshot on resubscribe, so wait for the cache-backed reload.
        val afterReturn = viewModel.uiState.first {
            (it.ratesState as? CurrencyRatesSectionState.Ready)?.snapshot?.freshness ==
                com.lucy.app.data.currency.RateFreshnessState.CACHED
        }
        assertEquals(
            com.lucy.app.data.currency.RateFreshnessState.CACHED,
            (afterReturn.ratesState as CurrencyRatesSectionState.Ready).snapshot.freshness,
        )
        assertEquals(2, networkClient.openErCallCount)

        collectorJob.cancel()
    }
}

private class MutableTestClock : ClockProvider {
    var nowMs: Long = 1_764_700_000_000L
    override fun nowEpochMs(): Long = nowMs
    override fun todayIsoLocalDate(): String = "2026-12-02"
    override fun timezoneId(): String = "UTC"
}

private class FakeVmNetworkClient : ExchangeRateNetworkClient {
    var openErCallCount: Int = 0
    override suspend fun fetchLatestFromOpenErApi(
        baseCurrency: String,
        fetchedAtMs: Long,
    ): ExchangeRateNetworkResponse<CachedExchangeRateSnapshot> {
        openErCallCount += 1
        val rates = when (baseCurrency) {
            "USD" -> mapOf(
                "USD" to "1",
                "EUR" to "0.925",
                "GBP" to "0.79",
                "JPY" to "154.50",
                "ZAR" to "18.20",
                "KWD" to "0.308",
                "CAD" to "1.40",
                "AUD" to "1.53",
                "CHF" to "0.88",
                "INR" to "84.50",
            )
            "JPY" -> mapOf(
                "JPY" to "1",
                "USD" to "0.006472",
                "EUR" to "0.005987",
                "GBP" to "0.005113",
                "ZAR" to "0.1178",
                "KWD" to "0.001994",
            )
            else -> mapOf(baseCurrency to "1", "USD" to "1.0", "EUR" to "0.92")
        }
        return ExchangeRateNetworkResponse.Success(
            CachedExchangeRateSnapshot(
                baseCurrency = baseCurrency,
                rates = rates,
                providerName = ExchangeRateJsonParser.OPEN_ER_PROVIDER_NAME,
                providerAttributionUrl = ExchangeRateJsonParser.OPEN_ER_ATTRIBUTION_URL,
                providerUpdatedAtMs = fetchedAtMs - 60_000L,
                fetchedAtMs = fetchedAtMs,
            ),
        )
    }

    override suspend fun fetchLatestFromFrankfurter(
        baseCurrency: String,
        fetchedAtMs: Long,
    ): ExchangeRateNetworkResponse<CachedExchangeRateSnapshot> =
        fetchLatestFromOpenErApi(baseCurrency, fetchedAtMs)

    override suspend fun fetchHistoryFromFrankfurter(
        baseCurrency: String,
        targetCurrency: String,
        startDateIso: String,
        endDateIso: String,
    ): ExchangeRateNetworkResponse<List<HistoricalRatePoint>> =
        ExchangeRateNetworkResponse.Success(
            listOf(
                HistoricalRatePoint("2026-11-20", "0.915"),
                HistoricalRatePoint("2026-11-26", "0.920"),
                HistoricalRatePoint("2026-12-02", "0.925"),
            ),
        )
}
