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
import org.junit.Assert.assertNull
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
import uniffi.lucy_core.TransactionKind
import uniffi.lucy_core.TransactionTotals

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase3NavigationIsolationTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var db: AppDatabase
    private lateinit var dataStoreScope: TestScope
    private lateinit var prefsFilePath: java.io.File
    private lateinit var fakeAuthGateway: FakeIsolationAuthGateway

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
        prefsFilePath = tmpFolder.newFile("phase3_nav_isolation.preferences_pb")
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        fakeAuthGateway = FakeIsolationAuthGateway().apply {
            accounts["a@lucy.test"] = "uid_alice" to "password123"
            accounts["b@lucy.test"] = "uid_bob" to "password123"
        }
    }

    @After
    fun tearDown() {
        dataStoreScope.cancel()
        db.close()
        Dispatchers.resetMain()
    }

    private fun buildViewModelAndAuth(prefsRepo: UserPreferencesRepository): Pair<MainViewModel, AuthRepository> {
        val core = FakeNavigationCoreClient()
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
            goalRepository = GoalRepository(
                db = db,
                goalDao = db.goalDao(),
                gamificationRepository = gamificationRepository,
                lucyCoreClient = core,
                clockProvider = fixedClock,
            ),
            gamificationRepository = gamificationRepository,
            shopRepository = shopRepo,
            backupRepository = BackupRepository(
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
            ),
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
        return vm to authRepo
    }

    @Test
    fun preferencesPersistAcrossAppRestartAndCorruptedDiskValuesFallBackSafely() = runTest(testDispatcher) {
        val guestConfig = NavigationPreferencesConfig.DEFAULT
            .moveTab(fromIndex = 4, toIndex = 1)
            .setTabVisibility(NavTabId.ANALYTICS, visible = false)
        val aliceConfig = NavigationPreferencesConfig.DEFAULT
            .moveTab(fromIndex = 2, toIndex = 0)
            .setTabVisibility(NavTabId.TRANSACTIONS, visible = false)

        // Session 1: write Guest & Alice layouts
        run {
            val scope1 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val ds1 = PreferenceDataStoreFactory.create(scope = scope1) { prefsFilePath }
            val repo1 = UserPreferencesRepository(ds1)
            repo1.saveNavigationConfig(ownerUid = null, config = guestConfig)
            repo1.saveNavigationConfig(ownerUid = "uid_alice", config = aliceConfig)
            assertEquals(guestConfig, repo1.preferencesFlow.first().navigationConfigFor(null))
            assertEquals(aliceConfig, repo1.preferencesFlow.first().navigationConfigFor("uid_alice"))
            scope1.coroutineContext[Job]?.cancelAndJoin()
        }

        // Session 2 (simulated cold app restart with new DataStore & ViewModel)
        run {
            val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val ds2 = PreferenceDataStoreFactory.create(scope = scope2) { prefsFilePath }
            val repo2 = UserPreferencesRepository(ds2)
            try {
                assertEquals(guestConfig, repo2.preferencesFlow.first().navigationConfigFor(null))
                assertEquals(aliceConfig, repo2.preferencesFlow.first().navigationConfigFor("uid_alice"))

                // Simulate corrupted persisted JSON on disk -> falls back safely to defaults
                ds2.edit { prefs ->
                    prefs[stringPreferencesKey("guest_nav_config")] = "{corrupted_json"
                    prefs[stringPreferencesKey("account_nav_configs")] = "invalid_blob"
                }
                val recovered = repo2.preferencesFlow.first()
                assertEquals(NavigationPreferencesConfig.DEFAULT, recovered.guestNavigationConfig)
                assertTrue(recovered.accountNavigationConfigs.isEmpty())
            } finally {
                scope2.coroutineContext[Job]?.cancelAndJoin()
            }
        }
    }

    @Test
    fun guestAndMultipleAccountsRemainIsolatedAcrossSignInSignOutAccountSwitchResetAndDeletion() = runTest(testDispatcher) {
        val prefsRepo = UserPreferencesRepository(
            PreferenceDataStoreFactory.create(scope = dataStoreScope) { prefsFilePath },
        )
        val (vm, authRepo) = buildViewModelAndAuth(prefsRepo)
        val collector = launch { vm.uiState.collect { } }
        advanceUntilIdle()

        // Complete onboarding as Guest
        assertTrue(vm.completeOnboarding("Sam", "USD", "classic-lucy") is AppResult.Success)
        advanceUntilIdle()

        // 1. Customize Guest layout
        val guestLayout = NavigationPreferencesConfig.DEFAULT
            .setTabVisibility(NavTabId.REWARDS, false)
            .moveTab(fromIndex = 2, toIndex = 1)
        vm.saveNavigationConfig(guestLayout)
        advanceUntilIdle()

        val guestState = vm.uiState.first {
            it is MainUiState.Ready && it.activeNavigationConfig == guestLayout
        } as MainUiState.Ready
        assertNull(guestState.activeNavigationOwnerUid)
        assertEquals(guestLayout, guestState.activeNavigationConfig)

        // 2. Sign in as Alice (existing account + guest data -> pending transition blocks leak; confirm keep local data)
        assertTrue(vm.signInWithEmail("a@lucy.test", "password123") is AppResult.Success)
        advanceUntilIdle()
        val transitionGuestToAlice = vm.uiState.first {
            it is MainUiState.Ready && it.pendingAccountTransition != null
        } as MainUiState.Ready
        assertEquals(
            AccountTransitionKind.GUEST_DATA_ON_EXISTING_ACCOUNT_SIGN_IN,
            transitionGuestToAlice.pendingAccountTransition?.kind,
        )
        // While transition is pending, Alice does NOT get written onto Guest or vice-versa
        assertNull(transitionGuestToAlice.activeNavigationOwnerUid)

        assertTrue(vm.confirmKeepLocalDataForSignedInAccount() is AppResult.Success)
        advanceUntilIdle()

        // Alice starts with clean DEFAULT layout (does NOT inherit Guest's custom layout)
        val aliceInitial = vm.uiState.first {
            it is MainUiState.Ready &&
                it.activeNavigationOwnerUid == "uid_alice" &&
                it.pendingAccountTransition == null
        } as MainUiState.Ready
        assertEquals(NavigationPreferencesConfig.DEFAULT, aliceInitial.activeNavigationConfig)

        // Customize Alice's layout differently
        val aliceLayout = NavigationPreferencesConfig.DEFAULT
            .setTabVisibility(NavTabId.GOALS, false)
            .setTabVisibility(NavTabId.ANALYTICS, false)
            .moveTab(fromIndex = 4, toIndex = 1)
        vm.saveNavigationConfig(aliceLayout)
        advanceUntilIdle()

        val aliceCustomized = vm.uiState.first {
            it is MainUiState.Ready && it.activeNavigationConfig == aliceLayout
        } as MainUiState.Ready
        assertEquals(aliceLayout, aliceCustomized.activeNavigationConfig)

        // 3. Sign out -> returns immediately to Guest mode with Guest's saved layout (not Alice's, and Alice's is preserved!)
        assertTrue(vm.signOutAccount() is AppResult.Success)
        advanceUntilIdle()
        val backToGuest = vm.uiState.first {
            it is MainUiState.Ready &&
                it.authState == CloudAuthState.SignedOut &&
                it.activeNavigationOwnerUid == null
        } as MainUiState.Ready
        assertEquals(guestLayout, backToGuest.activeNavigationConfig)

        // 4. Sign in as Bob (cross-account switch required because local ledger belonged to Alice)
        assertTrue(vm.signInWithEmail("b@lucy.test", "password123") is AppResult.Success)
        advanceUntilIdle()
        val bobPending = vm.uiState.first {
            it is MainUiState.Ready && it.pendingAccountTransition != null
        } as MainUiState.Ready
        assertEquals(AccountTransitionKind.CROSS_ACCOUNT_SWITCH_REQUIRED, bobPending.pendingAccountTransition?.kind)

        // Switch to clean ledger for Bob -> Bob starts with DEFAULT (not Alice's or Guest's), AND Alice's nav config stays intact
        assertTrue(vm.confirmSwitchToCleanAccountLedger() is AppResult.Success)
        advanceUntilIdle()
        val bobClean = vm.uiState.first {
            it is MainUiState.Ready &&
                it.activeNavigationOwnerUid == "uid_bob" &&
                it.pendingAccountTransition == null
        } as MainUiState.Ready
        assertEquals(NavigationPreferencesConfig.DEFAULT, bobClean.activeNavigationConfig)

        // Customize Bob's layout
        val bobLayout = NavigationPreferencesConfig.DEFAULT
            .setTabVisibility(NavTabId.TRANSACTIONS, false)
            .moveTab(fromIndex = 3, toIndex = 1)
        vm.saveNavigationConfig(bobLayout)
        advanceUntilIdle()

        // Reset Bob back to default -> only Bob resets; Alice & Guest stay customized
        vm.resetNavigationConfig()
        advanceUntilIdle()
        val bobReset = vm.uiState.first {
            it is MainUiState.Ready &&
                it.activeNavigationOwnerUid == "uid_bob" &&
                it.activeNavigationConfig == NavigationPreferencesConfig.DEFAULT
        } as MainUiState.Ready
        assertTrue(bobReset.activeNavigationConfig.isDefault())

        // Sign out Bob, re-seed Bob with custom layout, switch back to Alice -> Alice's layout restores identically!
        vm.saveNavigationConfig(bobLayout)
        advanceUntilIdle()
        assertTrue(vm.signOutAccount() is AppResult.Success)
        advanceUntilIdle()

        assertTrue(vm.signInWithEmail("a@lucy.test", "password123") is AppResult.Success)
        advanceUntilIdle()
        val aliceRestored = vm.uiState.first {
            it is MainUiState.Ready &&
                it.activeNavigationOwnerUid == "uid_alice" &&
                it.pendingAccountTransition == null
        } as MainUiState.Ready
        assertEquals(aliceLayout, aliceRestored.activeNavigationConfig)

        // 5. Account deletion removes Alice's saved nav config while preserving Guest and Bob's
        assertTrue(authRepo.deleteAccount() is AppResult.Success)
        advanceUntilIdle()
        val prefsAfterDelete = prefsRepo.preferencesFlow.first()
        assertFalse(prefsAfterDelete.accountNavigationConfigs.containsKey("uid_alice"))
        assertEquals(bobLayout, prefsAfterDelete.accountNavigationConfigs["uid_bob"])
        assertEquals(guestLayout, prefsAfterDelete.guestNavigationConfig)

        collector.cancel()
    }

    private class FakeIsolationAuthGateway : CloudAuthGateway {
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

    private class FakeNavigationCoreClient : FakeGamificationCoreClient() {
        override fun supportedCurrencies(): AppResult<List<CurrencyInfo>> =
            AppResult.Success(listOf(CurrencyInfo("USD", 2u, "US$", "US Dollar")))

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
                spendableBalanceMinor = txnTotals.netBalanceMinor,
                totalSavedActiveMinor = 0L,
                totalSavedArchivedMinor = 0L,
                netCashflowMinor = txnTotals.netBalanceMinor,
                savingsRateBps = 0,
            ),
        )
    }
}
