package com.lucy.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lucy.app.MainUiState
import com.lucy.app.MainViewModel
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.notifications.ReminderScheduler
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.backup.BackupRepository
import com.lucy.app.data.cloud.AccountDeletionGatewayResult
import com.lucy.app.data.cloud.AccountTransitionKind
import com.lucy.app.data.cloud.AuthRepository
import com.lucy.app.data.cloud.CloudAuthGateway
import com.lucy.app.data.cloud.CloudAuthState
import com.lucy.app.data.cloud.CloudAuthUser
import com.lucy.app.data.cloud.NoOpCloudSyncScheduler
import com.lucy.app.data.cloud.NoOpEntitlementService
import com.lucy.app.data.cloud.PhoneVerificationOutcome
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.repository.CategoryRepository
import com.lucy.app.data.repository.GamificationRepository
import com.lucy.app.data.repository.GoalRepository
import com.lucy.app.data.repository.ProfileRepository
import com.lucy.app.data.repository.ShopRepository
import com.lucy.app.data.repository.TransactionRepository
import com.lucy.app.testutil.FakeGamificationCoreClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uniffi.lucy_core.TransactionKind

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase4DashboardIsolationTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var db: AppDatabase
    private lateinit var dataStoreScope: TestScope
    private lateinit var prefsFilePath: java.io.File
    private lateinit var fakeAuthGateway: FakeDashboardAuthGateway

    private val fixedClock = object : ClockProvider {
        override fun nowEpochMs(): Long = 1_764_700_000_000L
        override fun todayIsoLocalDate(): String = "2026-12-02"
        override fun timezoneId(): String = "UTC"
        override fun currentHourOfDay(): Int = 11
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        dataStoreScope = TestScope(UnconfinedTestDispatcher(testDispatcher.scheduler))
        prefsFilePath = tmpFolder.newFile("phase4_dashboard_isolation.preferences_pb")
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        fakeAuthGateway = FakeDashboardAuthGateway().apply {
            accounts["alice@lucy.test"] = "uid_alice" to "password123"
            accounts["bob@lucy.test"] = "uid_bob" to "password123"
        }
    }

    @After
    fun tearDown() {
        dataStoreScope.cancel()
        db.close()
        Dispatchers.resetMain()
    }

    private data class TestHarness(
        val vm: MainViewModel,
        val authRepo: AuthRepository,
        val goalRepository: GoalRepository,
        val backupRepository: BackupRepository,
    )

    private fun buildHarness(prefsRepo: UserPreferencesRepository): TestHarness {
        val core = FakeGamificationCoreClient()
        val gamificationRepository = GamificationRepository(
            db = db,
            rewardLedgerDao = db.rewardLedgerDao(),
            achievementDao = db.achievementDao(),
            dailyClaimDao = db.dailyClaimDao(),
            streakStateDao = db.streakStateDao(),
            profileDao = db.profileDao(),
            transactionDao = db.transactionDao(),
            goalDao = db.goalDao(),
            lucyCoreClient = core,
            clockProvider = fixedClock,
        )
        val profileRepository = ProfileRepository(
            db = db,
            profileDao = db.profileDao(),
            preferencesRepository = prefsRepo,
            gamificationRepository = gamificationRepository,
            lucyCoreClient = core,
            clockProvider = fixedClock,
        )
        val authRepo = AuthRepository(
            authGateway = fakeAuthGateway,
            db = db,
            syncDao = db.syncDao(),
            preferencesRepository = prefsRepo,
            syncScheduler = NoOpCloudSyncScheduler,
        )
        val goalRepo = GoalRepository(
            db = db,
            goalDao = db.goalDao(),
            gamificationRepository = gamificationRepository,
            lucyCoreClient = core,
            clockProvider = fixedClock,
        )
        val backupRepo = BackupRepository(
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
            lucyCoreClient = core,
            clockProvider = fixedClock,
        )
        val shopRepo = ShopRepository(
            db = db,
            shopInventoryDao = db.shopInventoryDao(),
            rewardLedgerDao = db.rewardLedgerDao(),
            lucyCoreClient = core,
            clockProvider = fixedClock,
            authSessionService = authRepo,
        )
        val vm = MainViewModel(
            preferencesRepository = prefsRepo,
            profileRepository = profileRepository,
            categoryRepository = CategoryRepository(db, db.categoryDao()),
            transactionRepository = TransactionRepository(
                db = db,
                transactionDao = db.transactionDao(),
                categoryDao = db.categoryDao(),
                gamificationRepository = gamificationRepository,
                lucyCoreClient = core,
                clockProvider = fixedClock,
            ),
            goalRepository = goalRepo,
            gamificationRepository = gamificationRepository,
            shopRepository = shopRepo,
            backupRepository = backupRepo,
            reminderScheduler = object : ReminderScheduler {
                override fun syncSchedule(preferences: UserPreferences) = Unit
            },
            goalDao = db.goalDao(),
            rewardLedgerDao = db.rewardLedgerDao(),
            lucyCoreClient = core,
            clockProvider = fixedClock,
            entitlementService = NoOpEntitlementService,
            authSessionService = authRepo,
        )
        return TestHarness(vm, authRepo, goalRepo, backupRepo)
    }

    @Test
    fun dashboardPreferencesPersistAcrossAppRestartAndCorruptedDiskValuesFallBackSafely() = runTest(testDispatcher) {
        val guestCustom = DashboardPreferencesConfig.DEFAULT
            .removeWidget(DashboardWidgetId.GAMIFICATION_PROGRESS)
            .addWidget(DashboardWidgetId.SPENDING_CATEGORIES)
            .setWidgetStyle(DashboardWidgetId.SPENDING_CATEGORIES, DashboardWidgetStyle.BAR_LIST)
            .resizeWidget(DashboardWidgetId.SPENDING_CATEGORIES, DashboardWidgetSize.EXPANDED)
            .withSpacing(DashboardSpacing.COMPACT)
        val aliceCustom = DashboardPreferencesConfig.DEFAULT
            .addWidget(DashboardWidgetId.INCOME_OVERVIEW)
            .moveWidgetBy(DashboardWidgetId.INCOME_OVERVIEW, -4)
            .resizeWidget(DashboardWidgetId.INCOME_OVERVIEW, DashboardWidgetSize.EXPANDED)
            .setWidgetStyle(DashboardWidgetId.INCOME_OVERVIEW, DashboardWidgetStyle.DETAILED)
            .withSpacing(DashboardSpacing.COMFORTABLE)
            .withLayoutMode(DashboardLayoutMode.ADAPTIVE_TWO_COLUMN)

        // Session 1: persist Guest and Alice configurations
        run {
            val scope1 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val ds1 = PreferenceDataStoreFactory.create(scope = scope1) { prefsFilePath }
            val repo1 = UserPreferencesRepository(ds1)
            repo1.saveDashboardConfig(ownerUid = null, config = guestCustom)
            repo1.saveDashboardConfig(ownerUid = "uid_alice", config = aliceCustom)
            assertEquals(guestCustom, repo1.preferencesFlow.first().dashboardConfigFor(null))
            assertEquals(aliceCustom, repo1.preferencesFlow.first().dashboardConfigFor("uid_alice"))
            scope1.coroutineContext[Job]?.cancelAndJoin()
        }

        // Session 2: cold restart reads exact configs, and corrupt disk values fall back safely
        run {
            val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val ds2 = PreferenceDataStoreFactory.create(scope = scope2) { prefsFilePath }
            val repo2 = UserPreferencesRepository(ds2)
            try {
                assertEquals(guestCustom, repo2.preferencesFlow.first().dashboardConfigFor(null))
                assertEquals(aliceCustom, repo2.preferencesFlow.first().dashboardConfigFor("uid_alice"))

                ds2.edit { prefs ->
                    prefs[stringPreferencesKey("guest_dashboard_config")] = "{corrupted_json"
                    prefs[stringPreferencesKey("account_dashboard_configs")] = "invalid_blob"
                }
                val recovered = repo2.preferencesFlow.first()
                assertEquals(DashboardPreferencesConfig.DEFAULT, recovered.guestDashboardConfig)
                assertTrue(recovered.accountDashboardConfigs.isEmpty())
            } finally {
                scope2.coroutineContext[Job]?.cancelAndJoin()
            }
        }
    }

    @Test
    fun guestAndMultipleAccountsRemainIsolatedAcrossSignInSignOutAccountSwitchBackupResetAndDeletion() =
        runTest(testDispatcher) {
            val prefsRepo = UserPreferencesRepository(
                PreferenceDataStoreFactory.create(scope = dataStoreScope) { prefsFilePath },
            )
            val harness = buildHarness(prefsRepo)
            val vm = harness.vm
            val collector = launch { vm.uiState.collect { } }
            advanceUntilIdle()

            assertTrue(vm.completeOnboarding("Sam", "USD", "classic-lucy") is AppResult.Success)
            advanceUntilIdle()

            // 1. Customize Guest dashboard
            val guestLayout = DashboardPreferencesConfig.DEFAULT
                .removeWidget(DashboardWidgetId.GAMIFICATION_PROGRESS)
                .addWidget(DashboardWidgetId.EXPENSE_OVERVIEW)
                .withSpacing(DashboardSpacing.COMPACT)
            vm.saveDashboardConfig(guestLayout)
            advanceUntilIdle()

            val guestReady = vm.uiState.first {
                it is MainUiState.Ready && it.activeDashboardConfig == guestLayout
            } as MainUiState.Ready
            assertNull(guestReady.activeDashboardOwnerUid)

            // 2. Sign in as Alice -> pending transition blocks leak onto Alice or overwriting Guest
            assertTrue(vm.signInWithEmail("alice@lucy.test", "password123") is AppResult.Success)
            advanceUntilIdle()
            val pendingToAlice = vm.uiState.first {
                it is MainUiState.Ready && it.pendingAccountTransition != null
            } as MainUiState.Ready
            assertEquals(
                AccountTransitionKind.GUEST_DATA_ON_EXISTING_ACCOUNT_SIGN_IN,
                pendingToAlice.pendingAccountTransition?.kind,
            )
            assertNull(pendingToAlice.activeDashboardOwnerUid)

            assertTrue(vm.confirmKeepLocalDataForSignedInAccount() is AppResult.Success)
            advanceUntilIdle()

            // Alice starts with clean DEFAULT dashboard (never inherits Guest's layout)
            val aliceInitial = vm.uiState.first {
                it is MainUiState.Ready &&
                    it.activeDashboardOwnerUid == "uid_alice" &&
                    it.pendingAccountTransition == null
            } as MainUiState.Ready
            assertEquals(DashboardPreferencesConfig.DEFAULT, aliceInitial.activeDashboardConfig)

            val aliceLayout = DashboardPreferencesConfig.DEFAULT
                .addWidget(DashboardWidgetId.INCOME_OVERVIEW)
                .addWidget(DashboardWidgetId.SPENDING_CATEGORIES)
                .setWidgetStyle(DashboardWidgetId.SPENDING_CATEGORIES, DashboardWidgetStyle.BAR_LIST)
                .withLayoutMode(DashboardLayoutMode.ADAPTIVE_TWO_COLUMN)
                .withSpacing(DashboardSpacing.COMFORTABLE)
            vm.saveDashboardConfig(aliceLayout)
            advanceUntilIdle()

            // 3. Sign out -> Guest layout returns immediately without Alice leakage
            assertTrue(vm.signOutAccount() is AppResult.Success)
            advanceUntilIdle()
            val backToGuest = vm.uiState.first {
                it is MainUiState.Ready &&
                    it.authState == CloudAuthState.SignedOut &&
                    it.activeDashboardOwnerUid == null
            } as MainUiState.Ready
            assertEquals(guestLayout, backToGuest.activeDashboardConfig)

            // 4. Sign in as Bob -> clean ledger -> starts with DEFAULT; customize Bob to empty dashboard
            assertTrue(vm.signInWithEmail("bob@lucy.test", "password123") is AppResult.Success)
            advanceUntilIdle()
            vm.uiState.first { it is MainUiState.Ready && it.pendingAccountTransition != null }
            assertTrue(vm.confirmSwitchToCleanAccountLedger() is AppResult.Success)
            advanceUntilIdle()

            val bobInitial = vm.uiState.first {
                it is MainUiState.Ready &&
                    it.activeDashboardOwnerUid == "uid_bob" &&
                    it.pendingAccountTransition == null
            } as MainUiState.Ready
            assertEquals(DashboardPreferencesConfig.DEFAULT, bobInitial.activeDashboardConfig)

            val bobEmptyLayout = DashboardPreferencesConfig(
                widgets = emptyList(),
                spacing = DashboardSpacing.COMPACT,
                layoutMode = DashboardLayoutMode.SINGLE_COLUMN,
            )
            vm.saveDashboardConfig(bobEmptyLayout)
            advanceUntilIdle()

            // 5. Financial backup import preserves per-account and guest dashboard configs
            val backupJson = (vm.exportBackupJson() as AppResult.Success).data
            assertTrue(vm.importBackupJson(backupJson) is AppResult.Success)
            advanceUntilIdle()
            val prefsAfterRestore = prefsRepo.preferencesFlow.first()
            assertEquals(guestLayout, prefsAfterRestore.guestDashboardConfig)
            assertEquals(aliceLayout, prefsAfterRestore.accountDashboardConfigs["uid_alice"])
            assertEquals(bobEmptyLayout, prefsAfterRestore.accountDashboardConfigs["uid_bob"])

            // 6. Reset Bob back to default -> Alice and Guest stay untouched
            vm.resetDashboardConfig()
            advanceUntilIdle()
            val bobReset = vm.uiState.first {
                it is MainUiState.Ready &&
                    it.activeDashboardOwnerUid == "uid_bob" &&
                    it.activeDashboardConfig == DashboardPreferencesConfig.DEFAULT
            } as MainUiState.Ready
            assertTrue(bobReset.activeDashboardConfig.isDefault())

            // Re-save Bob custom layout, sign out, sign in as Alice -> Alice's layout restores identically
            vm.saveDashboardConfig(bobEmptyLayout)
            advanceUntilIdle()
            assertTrue(vm.signOutAccount() is AppResult.Success)
            advanceUntilIdle()

            assertTrue(vm.signInWithEmail("alice@lucy.test", "password123") is AppResult.Success)
            advanceUntilIdle()
            val aliceRestored = vm.uiState.first {
                it is MainUiState.Ready &&
                    it.activeDashboardOwnerUid == "uid_alice" &&
                    it.pendingAccountTransition == null
            } as MainUiState.Ready
            assertEquals(aliceLayout, aliceRestored.activeDashboardConfig)

            // 7. Account deletion cleans up Alice's dashboard config without deleting Guest or Bob
            assertTrue(harness.authRepo.deleteAccount() is AppResult.Success)
            advanceUntilIdle()
            val prefsAfterDelete = prefsRepo.preferencesFlow.first()
            assertFalse(prefsAfterDelete.accountDashboardConfigs.containsKey("uid_alice"))
            assertEquals(bobEmptyLayout, prefsAfterDelete.accountDashboardConfigs["uid_bob"])
            assertEquals(guestLayout, prefsAfterDelete.guestDashboardConfig)

            collector.cancel()
        }

    @Test
    fun dashboardReceivesGenuineMonthlyTotalsCategoriesDailyActivityGoalsAndUpToFiveRecentTxns() =
        runTest(testDispatcher) {
            val prefsRepo = UserPreferencesRepository(
                PreferenceDataStoreFactory.create(scope = dataStoreScope) { prefsFilePath },
            )
            val harness = buildHarness(prefsRepo)
            val vm = harness.vm
            val collector = launch { vm.uiState.collect { } }
            advanceUntilIdle()

            assertTrue(vm.completeOnboarding("Sam", "USD", "classic-lucy") is AppResult.Success)
            advanceUntilIdle()

            // Create a goal and record a genuine contribution
            assertTrue(
                harness.goalRepository.createGoal(
                    id = "goal_tokyo",
                    name = "Tokyo Trip",
                    description = "Flights and hotel",
                    targetInput = "1000.00",
                    currency = "USD",
                    deadlineDate = "2026-12-20",
                    icon = "target",
                    colorHex = "#f59e0b",
                ) is AppResult.Success,
            )
            assertTrue(
                harness.goalRepository.contributeToGoal(
                    goalId = "goal_tokyo",
                    entryId = "entry_1",
                    amountInput = "250.00",
                    note = "Initial deposit",
                ) is AppResult.Success<*>,
            )

            // Add 6 genuine transactions in 2026-12 so we verify real totals + category split + 5 recent items
            assertTrue(
                vm.addTransaction(
                    id = "tx_income_1",
                    kind = TransactionKind.INCOME,
                    amountInput = "2500.00",
                    currency = "USD",
                    categoryId = "cat_salary",
                    description = "Monthly Salary",
                    notes = null,
                    localDate = "2026-12-01",
                ) is AppResult.Success,
            )
            assertTrue(
                vm.addTransaction(
                    id = "tx_exp_1",
                    kind = TransactionKind.EXPENSE,
                    amountInput = "350.00",
                    currency = "USD",
                    categoryId = "cat_food",
                    description = "Fresh Market",
                    notes = null,
                    localDate = "2026-12-01",
                ) is AppResult.Success,
            )
            assertTrue(
                vm.addTransaction(
                    id = "tx_exp_2",
                    kind = TransactionKind.EXPENSE,
                    amountInput = "150.00",
                    currency = "USD",
                    categoryId = "cat_transport",
                    description = "Metro Pass",
                    notes = null,
                    localDate = "2026-12-02",
                ) is AppResult.Success,
            )
            repeat(3) { idx ->
                assertTrue(
                    vm.addTransaction(
                        id = "tx_extra_$idx",
                        kind = TransactionKind.EXPENSE,
                        amountInput = "10.00",
                        currency = "USD",
                        categoryId = "cat_food",
                        description = "Coffee #$idx",
                        notes = null,
                        localDate = "2026-12-02",
                    ) is AppResult.Success,
                )
            }
            advanceUntilIdle()

            val ready = vm.uiState.first {
                it is MainUiState.Ready &&
                    it.transactionCount == 6 &&
                    it.recentGoalEntries.isNotEmpty() &&
                    (it.dashboardAnalytics?.totalExpenseMinor ?: 0L) == 53_000L
            } as MainUiState.Ready

            assertEquals(5, ready.recentTransactions.size)
            assertEquals(250_000L, ready.currencyTotals.incomeMinor)
            assertEquals(53_000L, ready.currencyTotals.expenseMinor)
            assertEquals(25_000L, ready.overallSavings?.totalSavedActiveMinor)

            val analytics = ready.dashboardAnalytics
            assertNotNull(analytics)
            assertEquals(250_000L, analytics!!.totalIncomeMinor)
            assertEquals(53_000L, analytics.totalExpenseMinor)
            assertEquals("cat_food", analytics.categorySlices.firstOrNull()?.categoryId)
            assertEquals(38_000L, analytics.categorySlices.firstOrNull()?.totalMinor)
            assertTrue(analytics.last7DaysSeries.isNotEmpty())

            collector.cancel()
        }

    private class FakeDashboardAuthGateway : CloudAuthGateway {
        val accounts = linkedMapOf<String, Pair<String, String>>()
        private var current: CloudAuthUser? = null
        private val _state = MutableStateFlow<CloudAuthState>(CloudAuthState.SignedOut)

        override val authStateFlow: Flow<CloudAuthState> = _state
        override fun currentUser(): CloudAuthUser? = current

        override suspend fun signUp(email: String, password: String): AppResult<CloudAuthUser> =
            AppResult.Failure(AppError.Unexpected("unused"))

        override suspend fun signIn(email: String, password: String): AppResult<CloudAuthUser> {
            val pair = accounts[email] ?: return AppResult.Failure(AppError.Validation("Not found"))
            if (pair.second != password) return AppResult.Failure(AppError.Validation("Wrong password"))
            val user = CloudAuthUser(uid = pair.first, email = email, isNewUser = false)
            current = user
            _state.value = CloudAuthState.SignedIn(user)
            return AppResult.Success(user)
        }

        override suspend fun signInWithGoogleIdToken(idToken: String): AppResult<CloudAuthUser> =
            AppResult.Failure(AppError.Unexpected("unused"))

        override suspend fun linkGoogleIdToken(idToken: String): AppResult<CloudAuthUser> =
            AppResult.Failure(AppError.Unexpected("unused"))

        override suspend fun signInWithApple(activity: android.app.Activity): AppResult<CloudAuthUser> =
            AppResult.Failure(AppError.Unexpected("unused"))

        override suspend fun linkAppleAccount(activity: android.app.Activity): AppResult<CloudAuthUser> =
            AppResult.Failure(AppError.Unexpected("unused"))

        override suspend fun startPhoneVerification(
            activity: android.app.Activity,
            phoneNumber: String,
            linkToCurrentUser: Boolean,
        ): AppResult<PhoneVerificationOutcome> = AppResult.Failure(AppError.Unexpected("unused"))

        override suspend fun verifyPhoneCodeAndSignIn(
            verificationId: String,
            smsCode: String,
        ): AppResult<CloudAuthUser> = AppResult.Failure(AppError.Unexpected("unused"))

        override suspend fun linkPhoneCode(
            verificationId: String,
            smsCode: String,
        ): AppResult<CloudAuthUser> = AppResult.Failure(AppError.Unexpected("unused"))

        override suspend fun unlinkProvider(providerId: String): AppResult<CloudAuthUser> =
            AppResult.Failure(AppError.Unexpected("unused"))

        override suspend fun sendPasswordReset(email: String): AppResult<Unit> = AppResult.Success(Unit)

        override suspend fun signOut(): AppResult<Unit> {
            current = null
            _state.value = CloudAuthState.SignedOut
            return AppResult.Success(Unit)
        }

        override suspend fun deleteAccount(): AppResult<AccountDeletionGatewayResult> {
            current = null
            _state.value = CloudAuthState.SignedOut
            return AppResult.Success(AccountDeletionGatewayResult.Deleted)
        }

        override suspend fun reauthenticateAndDeleteAccount(email: String, password: String): AppResult<Unit> =
            AppResult.Success(Unit)

        override suspend fun reauthenticateWithGoogleAndDeleteAccount(idToken: String): AppResult<Unit> =
            AppResult.Success(Unit)

        override suspend fun reauthenticateWithAppleAndDeleteAccount(activity: android.app.Activity): AppResult<Unit> =
            AppResult.Success(Unit)

        override suspend fun reauthenticateWithPhoneAndDeleteAccount(
            verificationId: String,
            smsCode: String,
        ): AppResult<Unit> = AppResult.Success(Unit)
    }
}
