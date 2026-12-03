package com.lucy.app

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.notifications.ReminderScheduler
import com.lucy.app.core.rust.LucyCoreClient
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.backup.BackupRepository
import com.lucy.app.data.cloud.EntitlementService
import com.lucy.app.data.cloud.EntitlementSource
import com.lucy.app.data.cloud.EntitlementState
import com.lucy.app.data.cloud.EntitlementTier
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.prefs.AppearanceMode
import com.lucy.app.data.prefs.UserPreferences
import com.lucy.app.data.prefs.UserPreferencesRepository
import com.lucy.app.data.repository.CategoryRepository
import com.lucy.app.data.repository.GamificationCelebration
import com.lucy.app.data.repository.GamificationRepository
import com.lucy.app.data.repository.GoalRepository
import com.lucy.app.data.repository.ProfileRepository
import com.lucy.app.data.repository.ShopRepository
import com.lucy.app.data.repository.TransactionRepository
import com.lucy.app.testutil.FakeGamificationCoreClient
import com.lucy.app.ui.theme.ThemeCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
import uniffi.lucy_core.TransactionTotals

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainViewModelTest {
    @get:Rule
    val tmpFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()
    private val viewModelStore = ViewModelStore()
    private var viewModelCount = 0
    private lateinit var dataStoreScope: TestScope
    private lateinit var db: AppDatabase
    private lateinit var prefsRepo: UserPreferencesRepository

    private var mutableHourOfDay = 15
    private var mutableIsoDate = "2026-11-29"
    private val fixedClock = object : ClockProvider {
        override fun nowEpochMs(): Long = 1_700_000_000_000L
        override fun todayIsoLocalDate(): String = mutableIsoDate
        override fun timezoneId(): String = "UTC"
        override fun currentHourOfDay(): Int = mutableHourOfDay
    }

    private class FakeEntitlementService : EntitlementService {
        val state = MutableStateFlow(EntitlementState())
        override val entitlementState: StateFlow<EntitlementState> = state
        override suspend fun refreshEntitlement(forceTokenRefresh: Boolean): AppResult<EntitlementState> =
            AppResult.Success(state.value)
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
                produceFile = { tmpFolder.newFile("vm_prefs.preferences_pb") },
            ),
        )
    }

    @After
    fun tearDown() {
        // Clear ViewModels before resetting Dispatchers.Main so viewModelScope jobs
        // cannot outlive the test and interfere with the next Robolectric test.
        viewModelStore.clear()
        testDispatcher.scheduler.advanceUntilIdle()
        dataStoreScope.cancel()
        db.close()
        Dispatchers.resetMain()
    }

    private val recordedSchedules = mutableListOf<UserPreferences>()
    private val recordingScheduler = object : ReminderScheduler {
        override fun syncSchedule(preferences: UserPreferences) {
            recordedSchedules += preferences
        }
    }

    private fun buildViewModel(
        client: LucyCoreClient,
        entitlementService: EntitlementService = FakeEntitlementService(),
    ): MainViewModel {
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
        val profileRepository = ProfileRepository(
            db = db,
            profileDao = db.profileDao(),
            preferencesRepository = prefsRepo,
            gamificationRepository = gamificationRepository,
            lucyCoreClient = client,
            clockProvider = fixedClock,
        )
        val categoryRepository = CategoryRepository(db, db.categoryDao())
        val transactionRepository = TransactionRepository(
            db = db,
            transactionDao = db.transactionDao(),
            categoryDao = db.categoryDao(),
            gamificationRepository = gamificationRepository,
            lucyCoreClient = client,
            clockProvider = fixedClock,
        )
        val goalRepository = GoalRepository(
            db = db,
            goalDao = db.goalDao(),
            gamificationRepository = gamificationRepository,
            lucyCoreClient = client,
            clockProvider = fixedClock,
        )
        val backupRepository = BackupRepository(
            db = db,
            profileDao = db.profileDao(),
            categoryDao = db.categoryDao(),
            goalDao = db.goalDao(),
            transactionDao = db.transactionDao(),
            rewardLedgerDao = db.rewardLedgerDao(),
            achievementDao = db.achievementDao(),
            dailyClaimDao = db.dailyClaimDao(),
            streakStateDao = db.streakStateDao(),
            preferencesRepository = prefsRepo,
            lucyCoreClient = client,
            clockProvider = fixedClock,
        )
        val shopRepository = ShopRepository(
            db = db,
            shopInventoryDao = db.shopInventoryDao(),
            rewardLedgerDao = db.rewardLedgerDao(),
            lucyCoreClient = client,
            clockProvider = fixedClock,
        )
        val viewModel = MainViewModel(
            preferencesRepository = prefsRepo,
            profileRepository = profileRepository,
            categoryRepository = categoryRepository,
            transactionRepository = transactionRepository,
            goalRepository = goalRepository,
            gamificationRepository = gamificationRepository,
            shopRepository = shopRepository,
            backupRepository = backupRepository,
            reminderScheduler = recordingScheduler,
            goalDao = db.goalDao(),
            rewardLedgerDao = db.rewardLedgerDao(),
            lucyCoreClient = client,
            clockProvider = fixedClock,
            entitlementService = entitlementService,
        )
        viewModelStore.put("main-view-model-${viewModelCount++}", viewModel)
        return viewModel
    }

    @Test
    fun loadsSeededDatabaseAndPersistsOnboardingSelectionWithStartingBonus() = runTest(testDispatcher) {
        val viewModel = buildViewModel(FakeLucyCoreClient())

        val collector = launch { viewModel.uiState.collect { } }
        advanceUntilIdle()

        val ready = viewModel.uiState.first { it is MainUiState.Ready } as MainUiState.Ready
        assertFalse(ready.preferences.onboardingDone)
        assertEquals(13, ready.categories.size)
        assertEquals(1, ready.supportedCurrencies.size)
        assertEquals("0.1.0", ready.coreVersion)
        assertEquals(1u, ready.levelInfo?.level)
        assertTrue(ready.streakEvaluation?.canClaimToday == true)

        val onboardRes = viewModel.completeOnboarding("Sam", "USD", "midnight-indigo")
        assertTrue(onboardRes is AppResult.Success)
        advanceUntilIdle()

        val afterOnboarding = viewModel.uiState.first {
            it is MainUiState.Ready &&
                it.preferences.onboardingDone &&
                it.profile?.displayName == "Sam" &&
                it.totalCoins == 100L
        } as MainUiState.Ready
        assertTrue(afterOnboarding.preferences.onboardingDone)
        assertEquals("midnight-indigo", afterOnboarding.preferences.themeId)
        assertEquals("Sam", afterOnboarding.profile?.displayName)
        assertEquals("USD", afterOnboarding.activeCurrency)
        assertEquals(15, afterOnboarding.hourOfDay)
        assertEquals(0L, afterOnboarding.financialOverview?.spendableBalanceMinor)
        assertEquals(100L, afterOnboarding.totalCoins)
        assertEquals(0L, afterOnboarding.totalXp)

        collector.cancel()
        advanceTimeBy(6_000L)
        advanceUntilIdle()
    }

    @Test
    fun dailyRewardClaimClosesPromptEnqueuesSummaryAndUpdatesTotals() = runTest(testDispatcher) {
        val viewModel = buildViewModel(FakeLucyCoreClient())
        val collector = launch { viewModel.uiState.collect { } }
        advanceUntilIdle()

        viewModel.openDailyRewardDialog()
        assertTrue(viewModel.showDailyRewardDialog.value)

        viewModel.claimDailyReward()
        viewModel.isClaimingDailyReward.first { !it }
        advanceUntilIdle()

        assertEquals(null, viewModel.dailyClaimError.value)
        assertFalse(viewModel.showDailyRewardDialog.value)
        val queue = viewModel.celebrationQueue.value
        assertEquals(2, queue.size)
        val daily = queue.first() as GamificationCelebration.DailyClaim
        assertEquals(1, daily.streakDay)
        assertEquals(10L, daily.baseCoins)
        assertEquals(25L, daily.baseXp)
        val unlockedFirstCheckin = queue[1] as GamificationCelebration.AchievementUnlocked
        assertEquals("first_checkin", unlockedFirstCheckin.achievement.code)

        val ready = viewModel.uiState.first {
            it is MainUiState.Ready &&
                it.totalCoins == 25L &&
                it.totalXp == 50L &&
                it.streakEvaluation?.canClaimToday == false
        } as MainUiState.Ready
        assertEquals(25L, ready.totalCoins)
        assertEquals(50L, ready.totalXp)
        assertNotNull(ready.streakEvaluation)
        assertFalse(ready.streakEvaluation!!.canClaimToday)
        assertEquals(1u, ready.streakEvaluation!!.effectiveCurrentStreak)

        viewModel.dismissCurrentCelebration()
        assertEquals(1, viewModel.celebrationQueue.value.size)
        viewModel.dismissCurrentCelebration()
        assertTrue(viewModel.celebrationQueue.value.isEmpty())

        collector.cancel()
    }

    @Test
    fun emitsErrorStateWhenNativeCoreFails() = runTest(testDispatcher) {
        val viewModel = buildViewModel(FakeLucyCoreClient(failCore = true))

        val collector = launch { viewModel.uiState.collect { } }
        advanceUntilIdle()

        val errorState = viewModel.uiState.first { it is MainUiState.Error } as MainUiState.Error
        assertTrue(errorState.error is AppError.NativeBridge)

        collector.cancel()
    }

    @Test
    fun reminderSettingsSyncSchedulerAndBackupExportImportRoundTripThroughViewModel() = runTest(testDispatcher) {
        val viewModel = buildViewModel(FakeLucyCoreClient())
        val collector = launch { viewModel.uiState.collect { } }
        advanceUntilIdle()

        viewModel.completeOnboarding("Sam", "USD", "classic-lucy")
        viewModel.setDailyReminderEnabled(true)
        viewModel.setDailyReminderHour(21)
        advanceUntilIdle()

        assertTrue(recordedSchedules.any { it.dailyReminderEnabled && it.dailyReminderHour == 21 })

        val exported = viewModel.exportBackupJson()
        assertTrue(exported is AppResult.Success)
        val backupJson = (exported as AppResult.Success).data

        viewModel.updateProfile("Changed", "USD")
        viewModel.setDailyReminderEnabled(false)
        advanceUntilIdle()

        val imported = viewModel.importBackupJson(backupJson)
        assertTrue(imported is AppResult.Success)
        advanceUntilIdle()

        val ready = viewModel.uiState.first {
            it is MainUiState.Ready && it.profile?.displayName == "Sam" && it.preferences.dailyReminderEnabled
        } as MainUiState.Ready
        assertEquals(21, ready.preferences.dailyReminderHour)
        assertTrue(recordedSchedules.last().dailyReminderEnabled)

        collector.cancel()
    }

    @Test
    fun clockRefreshFavoritesAndEntitlementThemeUnlockWorkCorrectly() = runTest(testDispatcher) {
        val fakeEntitlement = FakeEntitlementService()
        val viewModel = buildViewModel(FakeLucyCoreClient(), entitlementService = fakeEntitlement)
        val collector = launch { viewModel.uiState.collect { } }
        advanceUntilIdle()

        viewModel.completeOnboarding("Sam", "USD", "classic-lucy")
        advanceUntilIdle()

        // 1. Dynamic clock refresh updates hourOfDay and todayIsoDate
        mutableHourOfDay = 20
        mutableIsoDate = "2026-12-02"
        viewModel.refreshClockState()
        val afterClock = viewModel.uiState.first {
            it is MainUiState.Ready && it.hourOfDay == 20 && it.todayIsoDate == "2026-12-02"
        } as MainUiState.Ready
        assertEquals(20, afterClock.hourOfDay)

        // 2. Favorite theme toggle persists
        viewModel.toggleFavoriteTheme("cyber-mint")
        advanceUntilIdle()
        val afterFav = viewModel.uiState.first {
            it is MainUiState.Ready && it.preferences.favoriteThemeIds.contains("cyber-mint")
        } as MainUiState.Ready
        assertTrue(afterFav.preferences.favoriteThemeIds.contains("cyber-mint"))

        // 3. Locked high-level premium theme blocked at level 1 without entitlement, unlocked when Full Unlock activates
        val lockedPremium = ThemeCatalog.themes.first { it.isPremium && it.requiredLevel >= 10 }
        viewModel.selectTheme(lockedPremium.id)
        advanceUntilIdle()
        assertEquals("classic-lucy", (viewModel.uiState.value as MainUiState.Ready).preferences.themeId)

        fakeEntitlement.state.value = EntitlementState(
            uid = "owner_uid",
            tier = EntitlementTier.FULL_UNLOCK,
            isFullUnlock = true,
            source = EntitlementSource.CUSTOM_CLAIMS,
        )
        advanceUntilIdle()
        viewModel.selectTheme(lockedPremium.id)
        val afterUnlock = viewModel.uiState.first {
            it is MainUiState.Ready && it.preferences.themeId == lockedPremium.id
        } as MainUiState.Ready
        assertTrue(afterUnlock.entitlement.isFullUnlock)
        assertEquals(lockedPremium.id, afterUnlock.preferences.themeId)

        collector.cancel()
    }

    @Test
    fun phase1SkipOnboardingAppearanceCustomColorAndTutorialLifecycleWorkCleanly() = runTest(testDispatcher) {
        val viewModel = buildViewModel(FakeLucyCoreClient())
        val collector = launch { viewModel.uiState.collect { } }
        advanceUntilIdle()

        // Returning / startup must never auto-show the tutorial overlay
        assertFalse(viewModel.tutorialSessionActive.value)

        viewModel.setAppearanceMode(AppearanceMode.DARK)
        viewModel.setCustomThemeColor("#e95d8d")
        viewModel.setOnboardingStep(2)
        val skipRes = viewModel.skipOnboarding(displayName = "", currency = "USD", themeId = "classic-lucy")
        assertTrue(skipRes is AppResult.Success)
        advanceUntilIdle()

        val ready = viewModel.uiState.first {
            it is MainUiState.Ready && it.preferences.onboardingDone
        } as MainUiState.Ready
        assertEquals("Friend", ready.profile?.displayName)
        assertEquals(AppearanceMode.DARK, ready.preferences.appearanceMode)
        assertEquals("#E95D8D", ready.preferences.customThemeColorHex)
        assertEquals(100L, ready.totalCoins)
        assertFalse(viewModel.tutorialSessionActive.value)

        // Picking a curated catalog theme clears the custom colour override
        viewModel.selectTheme("midnight-indigo")
        advanceUntilIdle()
        val afterTheme = viewModel.uiState.first {
            it is MainUiState.Ready && it.preferences.themeId == "midnight-indigo" && it.preferences.customThemeColorHex == null
        } as MainUiState.Ready
        assertEquals(null, afterTheme.preferences.customThemeColorHex)

        // Tutorial replay -> step -> pause -> resume -> finish lifecycle
        viewModel.startTutorial(fromBeginning = true)
        advanceUntilIdle()
        assertTrue(viewModel.tutorialSessionActive.value)

        viewModel.setTutorialStep(3)
        advanceUntilIdle()
        assertEquals(3, (viewModel.uiState.value as MainUiState.Ready).preferences.tutorialStep)

        viewModel.pauseTutorial(3)
        advanceUntilIdle()
        assertFalse(viewModel.tutorialSessionActive.value)
        val pausedPrefs = (viewModel.uiState.value as MainUiState.Ready).preferences
        assertTrue(pausedPrefs.tutorialPaused)
        assertEquals(3, pausedPrefs.tutorialStep)

        viewModel.startTutorial(fromBeginning = false)
        advanceUntilIdle()
        assertTrue(viewModel.tutorialSessionActive.value)
        assertEquals(3, (viewModel.uiState.value as MainUiState.Ready).preferences.tutorialStep)

        viewModel.finishOrSkipTutorial()
        advanceUntilIdle()
        assertFalse(viewModel.tutorialSessionActive.value)
        val donePrefs = (viewModel.uiState.value as MainUiState.Ready).preferences
        assertTrue(donePrefs.tutorialDone)
        assertFalse(donePrefs.tutorialPaused)

        collector.cancel()
    }

    private class FakeLucyCoreClient(
        private val failCore: Boolean = false,
    ) : FakeGamificationCoreClient(failCore = failCore) {
        override fun supportedCurrencies(): AppResult<List<CurrencyInfo>> =
            if (failCore) {
                AppResult.Failure(AppError.NativeBridge("missing"))
            } else {
                AppResult.Success(listOf(CurrencyInfo("USD", 2u, "US$", "US Dollar")))
            }

        override fun summarizeOverallSavings(
            goals: List<GoalWithEntries>,
            currency: String,
        ): AppResult<OverallSavingsSummary> = AppResult.Success(
            OverallSavingsSummary(
                currency = currency,
                totalSavedActiveMinor = 0L,
                totalSavedArchivedMinor = 0L,
                totalTargetActiveMinor = 0L,
                activeGoalsCount = 0u,
                completedGoalsCount = 0u,
                archivedGoalsCount = 0u,
                overallProgressBps = 0u,
            ),
        )

        override fun calculateFinancialOverview(
            txnTotals: TransactionTotals,
            savings: OverallSavingsSummary,
            model: SavingsModel,
        ): AppResult<FinancialOverview> = AppResult.Success(
            FinancialOverview(
                currency = txnTotals.currency,
                model = model,
                totalIncomeMinor = txnTotals.incomeMinor,
                totalExpenseMinor = txnTotals.expenseMinor,
                spendableBalanceMinor = txnTotals.netBalanceMinor - savings.totalSavedActiveMinor,
                totalSavedActiveMinor = savings.totalSavedActiveMinor,
                totalSavedArchivedMinor = savings.totalSavedArchivedMinor,
                netCashflowMinor = txnTotals.netBalanceMinor,
                savingsRateBps = 0,
            ),
        )
    }
}
