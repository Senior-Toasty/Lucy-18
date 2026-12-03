package com.lucy.app.performance

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lucy.app.MainUiState
import com.lucy.app.MainViewModel
import com.lucy.app.core.analytics.AnalyticsCalculator
import com.lucy.app.core.analytics.AnalyticsPeriod
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.money.CurrencyFormatter
import com.lucy.app.core.notifications.ReminderScheduler
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.core.time.DateLabelFormatter
import com.lucy.app.core.time.IsoDateValidator
import com.lucy.app.data.backup.BackupRepository
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.local.GoalEntity
import com.lucy.app.data.local.GoalEntryEntity
import com.lucy.app.data.local.TransactionEntity
import com.lucy.app.data.prefs.DashboardPreferencesConfig
import com.lucy.app.data.prefs.NavigationPreferencesConfig
import com.lucy.app.data.prefs.UserPreferences
import com.lucy.app.data.prefs.UserPreferencesRepository
import com.lucy.app.data.repository.CategoryRepository
import com.lucy.app.data.repository.GamificationRepository
import com.lucy.app.data.repository.GoalRepository
import com.lucy.app.data.repository.ProfileRepository
import com.lucy.app.data.repository.ShopRepository
import com.lucy.app.data.repository.TransactionRepository
import com.lucy.app.testutil.FakeGamificationCoreClient
import com.lucy.app.ui.analytics.AnalyticsUiState
import com.lucy.app.ui.analytics.AnalyticsViewModel
import com.lucy.app.ui.theme.DominantColorFamily
import com.lucy.app.ui.theme.ThemeAccessFilter
import com.lucy.app.ui.theme.ThemeCatalog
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uniffi.lucy_core.CurrencyInfo
import uniffi.lucy_core.FinancialOverview
import uniffi.lucy_core.GoalWithEntries
import uniffi.lucy_core.OverallSavingsSummary
import uniffi.lucy_core.SavingsModel
import uniffi.lucy_core.TransactionRecord
import uniffi.lucy_core.TransactionTotals
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlin.system.measureNanoTime

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Stage10PerformanceBenchmarkTest {
    @get:Rule
    val tmpFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var dataStoreScope: TestScope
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
        dataStoreScope = TestScope(UnconfinedTestDispatcher(testDispatcher.scheduler))
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        prefsRepo = UserPreferencesRepository(
            PreferenceDataStoreFactory.create(
                scope = dataStoreScope,
                produceFile = { tmpFolder.newFile("perf_prefs.preferences_pb") },
            ),
        )
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun benchmarkThemeColorSearchAndFormattingAndAnalytics() {
        val queries = listOf(
            "baby blue",
            "soft pink midnight",
            "sage green",
            "cream",
            "navy",
            "gold emerald",
            "cyber",
            "cherry red",
            "lavender",
            "charcoal",
        )
        // Warm up
        ThemeCatalog.filterThemes(query = "blue", dominantColor = DominantColorFamily.BLUE)

        var matchedCount = 0
        val themeSearchNs = measureNanoTime {
            repeat(50) {
                for (q in queries) {
                    matchedCount += ThemeCatalog.filterThemes(
                        query = q,
                        accessFilter = ThemeAccessFilter.ALL,
                    ).size
                }
            }
        }
        assertTrue(matchedCount > 0)

        val currencies = listOf(
            CurrencyInfo("USD", 2u, "$", "US Dollar"),
            CurrencyInfo("JPY", 0u, "¥", "Japanese Yen"),
            CurrencyInfo("KWD", 3u, "KD", "Kuwaiti Dinar"),
        )
        // Warm up formatter
        CurrencyFormatter.formatMinor(123456L, "USD", currencies, Locale.US)

        var formattedChecksum = 0
        val formatNs = measureNanoTime {
            repeat(10_000) { idx ->
                val cur = when (idx % 3) {
                    0 -> "USD"
                    1 -> "JPY"
                    else -> "KWD"
                }
                formattedChecksum += CurrencyFormatter.formatMinor(
                    minor = (idx * 137L) - 5000L,
                    currencyCode = cur,
                    currencies = currencies,
                    locale = Locale.US,
                ).length
            }
        }
        assertTrue(formattedChecksum > 0)

        val txns = List(500) { idx ->
            val day = (idx % 28) + 1
            TransactionEntity(
                id = "txn-$idx",
                kind = if (idx % 4 == 0) "income" else "expense",
                amountMinor = 1_000L + (idx * 25L),
                currency = "USD",
                categoryId = if (idx % 2 == 0) "cat_food" else "cat_shopping",
                description = "Entry $idx",
                notes = null,
                localDate = "2026-11-%02d".format(Locale.US, day),
                timezoneId = "UTC",
                createdAtMs = 1_700_000_000_000L + idx,
            )
        }
        val goal = GoalEntity(
            id = "goal-1",
            name = "Emergency",
            description = null,
            targetMinor = 500_000L,
            currency = "USD",
            deadlineDate = "2026-12-31",
            icon = "flag",
            color = "#2563EB",
            archivedAtMs = null,
            completedAtMs = null,
            rewardGranted = false,
            createdAtMs = 1_700_000_000_000L,
        )
        val entries = List(200) { idx ->
            GoalEntryEntity(
                id = "ge-$idx",
                goalId = "goal-1",
                kind = "contribution",
                amountMinor = 500L,
                note = null,
                occurredAtMs = 1_700_000_000_000L + (idx * 3_600_000L),
                deletedAtMs = null,
            )
        }
        val categories = db.run { emptyList<com.lucy.app.data.local.CategoryEntity>() }
        val core = FakeGamificationCoreClient()
        // Warm up analytics
        AnalyticsCalculator.calculate(
            period = AnalyticsPeriod.THIS_MONTH,
            todayIso = "2026-11-29",
            timezoneId = "UTC",
            activeCurrency = "USD",
            allTransactions = txns,
            categories = categories,
            goals = listOf(goal),
            goalEntries = entries,
            lucyCoreClient = core,
        )

        var dateLen = 0
        val analyticsNs = measureNanoTime {
            repeat(50) {
                val res = AnalyticsCalculator.calculate(
                    period = AnalyticsPeriod.THIS_MONTH,
                    todayIso = "2026-11-29",
                    timezoneId = "UTC",
                    activeCurrency = "USD",
                    allTransactions = txns,
                    categories = categories,
                    goals = listOf(goal),
                    goalEntries = entries,
                    lucyCoreClient = core,
                )
                assertTrue(res is AppResult.Success)
                dateLen += DateLabelFormatter.formatTransactionDayHeader("2026-11-20", "2026-11-29").length
                dateLen += IsoDateValidator.shiftIsoDate("2026-11-29", -7)?.length ?: 0
            }
        }
        assertTrue(dateLen > 0)

        println("STAGE10_BENCH themeSearch500QueriesMs=${themeSearchNs / 1_000_000.0}")
        println("STAGE10_BENCH currencyFormat10kMs=${formatNs / 1_000_000.0}")
        println("STAGE10_BENCH analytics50Runs500TxnsMs=${analyticsNs / 1_000_000.0}")
    }

    @Test
    fun mainViewModelRecomputationOnPreferenceMutation() = runTest(testDispatcher) {
        val calcTotalsCalls = AtomicInteger(0)
        val summarizeOverallCalls = AtomicInteger(0)
        val countingCore = object : FakeGamificationCoreClient() {
            override fun calculateTransactionTotals(
                records: List<TransactionRecord>,
                currency: String,
            ): AppResult<TransactionTotals> {
                calcTotalsCalls.incrementAndGet()
                return super.calculateTransactionTotals(records, currency)
            }

            override fun summarizeOverallSavings(
                goals: List<GoalWithEntries>,
                currency: String,
            ): AppResult<OverallSavingsSummary> {
                summarizeOverallCalls.incrementAndGet()
                return super.summarizeOverallSavings(goals, currency)
            }
        }
        val scheduler = object : ReminderScheduler {
            override fun syncSchedule(preferences: UserPreferences) = Unit
        }
        val gamificationRepo = GamificationRepository(
            db = db,
            rewardLedgerDao = db.rewardLedgerDao(),
            achievementDao = db.achievementDao(),
            dailyClaimDao = db.dailyClaimDao(),
            streakStateDao = db.streakStateDao(),
            profileDao = db.profileDao(),
            transactionDao = db.transactionDao(),
            goalDao = db.goalDao(),
            lucyCoreClient = countingCore,
            clockProvider = fixedClock,
        )
        val profileRepo = ProfileRepository(db, db.profileDao(), prefsRepo, gamificationRepo, countingCore, fixedClock)
        val categoryRepo = CategoryRepository(db, db.categoryDao())
        val txnRepo = TransactionRepository(db, db.transactionDao(), db.categoryDao(), gamificationRepo, countingCore, fixedClock)
        val goalRepo = GoalRepository(db, db.goalDao(), gamificationRepo, countingCore, fixedClock)
        val backupRepo = BackupRepository(
            db, db.profileDao(), db.categoryDao(), db.goalDao(), db.transactionDao(),
            db.rewardLedgerDao(), db.achievementDao(), db.dailyClaimDao(), db.streakStateDao(),
            prefsRepo, countingCore, fixedClock,
        )
        val shopRepo = ShopRepository(
            db = db,
            shopInventoryDao = db.shopInventoryDao(),
            rewardLedgerDao = db.rewardLedgerDao(),
            lucyCoreClient = countingCore,
            clockProvider = fixedClock,
        )
        val vm = MainViewModel(
            preferencesRepository = prefsRepo,
            profileRepository = profileRepo,
            categoryRepository = categoryRepo,
            transactionRepository = txnRepo,
            goalRepository = goalRepo,
            gamificationRepository = gamificationRepo,
            shopRepository = shopRepo,
            backupRepository = backupRepo,
            reminderScheduler = scheduler,
            goalDao = db.goalDao(),
            rewardLedgerDao = db.rewardLedgerDao(),
            lucyCoreClient = countingCore,
            clockProvider = fixedClock,
        )

        val collector = launch { vm.uiState.collect { } }
        advanceUntilIdle()
        vm.uiState.first { it is MainUiState.Ready }

        val initialTotalsCalls = calcTotalsCalls.get()
        val initialOverallCalls = summarizeOverallCalls.get()

        vm.setSoundEnabled(false)
        advanceUntilIdle()
        vm.setHapticsEnabled(false)
        advanceUntilIdle()
        vm.setParticlesEnabled(false)
        advanceUntilIdle()
        vm.saveNavigationConfig(NavigationPreferencesConfig.DEFAULT)
        advanceUntilIdle()
        vm.saveDashboardConfig(DashboardPreferencesConfig.DEFAULT)
        advanceUntilIdle()
        vm.toggleFavoriteTheme("midnight-indigo")
        advanceUntilIdle()

        val deltaTotals = calcTotalsCalls.get() - initialTotalsCalls
        val deltaOverall = summarizeOverallCalls.get() - initialOverallCalls
        println("STAGE10_BENCH mainVmPrefMutationsDelta calcTotals=$deltaTotals summarizeOverall=$deltaOverall")
        assertEquals(0, deltaTotals)
        assertEquals(0, deltaOverall)
        assertEquals(false, (vm.uiState.value as MainUiState.Ready).preferences.soundEnabled)

        collector.cancel()
    }

    @Test
    fun analyticsViewModelDoesNotRecomputeOnThemeMutation() = runTest(testDispatcher) {
        val supportedCurrenciesCalls = AtomicInteger(0)
        val countingCore = object : FakeGamificationCoreClient() {
            override fun supportedCurrencies(): AppResult<List<CurrencyInfo>> {
                supportedCurrenciesCalls.incrementAndGet()
                return super.supportedCurrencies()
            }
        }
        val gamificationRepo = GamificationRepository(
            db = db,
            rewardLedgerDao = db.rewardLedgerDao(),
            achievementDao = db.achievementDao(),
            dailyClaimDao = db.dailyClaimDao(),
            streakStateDao = db.streakStateDao(),
            profileDao = db.profileDao(),
            transactionDao = db.transactionDao(),
            goalDao = db.goalDao(),
            lucyCoreClient = countingCore,
            clockProvider = fixedClock,
        )
        val profileRepo = ProfileRepository(db, db.profileDao(), prefsRepo, gamificationRepo, countingCore, fixedClock)
        val categoryRepo = CategoryRepository(db, db.categoryDao())
        val txnRepo = TransactionRepository(db, db.transactionDao(), db.categoryDao(), gamificationRepo, countingCore, fixedClock)
        val vm = AnalyticsViewModel(
            profileRepository = profileRepo,
            preferencesRepository = prefsRepo,
            transactionRepository = txnRepo,
            categoryRepository = categoryRepo,
            goalDao = db.goalDao(),
            lucyCoreClient = countingCore,
            clockProvider = fixedClock,
        )

        val collector = launch { vm.uiState.collect { } }
        advanceUntilIdle()
        vm.uiState.first { it is AnalyticsUiState.Ready }

        val initialCalls = supportedCurrenciesCalls.get()
        prefsRepo.updateThemeConfig(null) { current ->
            current.copy(themeId = "forest-sage")
        }
        advanceUntilIdle()

        val deltaCalls = supportedCurrenciesCalls.get() - initialCalls
        println("STAGE10_BENCH analyticsThemeMutationDelta supportedCurrencies=$deltaCalls")
        assertEquals(0, deltaCalls)
        assertEquals("forest-sage", (vm.uiState.value as AnalyticsUiState.Ready).themeId)

        collector.cancel()
    }
}
