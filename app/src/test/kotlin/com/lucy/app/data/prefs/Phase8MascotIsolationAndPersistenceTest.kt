package com.lucy.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lucy.app.MainUiState
import com.lucy.app.MainViewModel
import com.lucy.app.core.analytics.LucyExpression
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
import com.lucy.app.data.local.AchievementUnlockEntity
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

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase8MascotIsolationAndPersistenceTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var db: AppDatabase
    private lateinit var dataStoreScope: TestScope
    private lateinit var prefsFilePath: java.io.File
    private lateinit var fakeAuthGateway: FakeMascotAuthGateway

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
        prefsFilePath = tmpFolder.newFile("phase8_mascot_isolation.preferences_pb")
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        fakeAuthGateway = FakeMascotAuthGateway().apply {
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
            goalRepository = GoalRepository(
                db = db,
                goalDao = db.goalDao(),
                gamificationRepository = gamificationRepository,
                lucyCoreClient = core,
                clockProvider = fixedClock,
            ),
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
        return TestHarness(vm, authRepo)
    }

    @Test
    fun mascotPreferencesPersistAcrossRestartAndRecoverFromCorruptData() = runTest(testDispatcher) {
        val guestMascot = MascotPreferencesConfig(
            outfitId = "outfit_harbor_navy",
            hatId = "hat_cozy_beanie",
            eyewearId = "eyewear_round_glasses",
            accessoryId = "acc_star_pin",
            environmentId = "env_botanical_garden",
            preferredExpressionName = LucyExpression.HAPPY.name,
            syncEyewearWithTheme = false,
        )
        val aliceMascot = MascotPreferencesConfig(
            outfitId = "outfit_zen_charcoal",
            hatId = "hat_none",
            eyewearId = "eyewear_prism_glasses",
            accessoryId = "acc_cyber_headset",
            environmentId = "env_starlight_night",
            preferredExpressionName = LucyExpression.WINKING.name,
            syncEyewearWithTheme = true,
        )

        // Session 1: persist Guest & Alice mascot configs
        run {
            val scope1 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val ds1 = PreferenceDataStoreFactory.create(scope = scope1) { prefsFilePath }
            val repo1 = UserPreferencesRepository(ds1)
            repo1.saveMascotConfig(ownerUid = null, config = guestMascot)
            repo1.saveMascotConfig(ownerUid = "uid_alice", config = aliceMascot)
            assertEquals(guestMascot, repo1.preferencesFlow.first().mascotConfigFor(null))
            assertEquals(aliceMascot, repo1.preferencesFlow.first().mascotConfigFor("uid_alice"))
            scope1.coroutineContext[Job]?.cancelAndJoin()
        }

        // Session 2: cold restart loads exact values, then corrupt disk entries recover cleanly
        run {
            val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val ds2 = PreferenceDataStoreFactory.create(scope = scope2) { prefsFilePath }
            val repo2 = UserPreferencesRepository(ds2)
            try {
                assertEquals(guestMascot, repo2.preferencesFlow.first().mascotConfigFor(null))
                assertEquals(aliceMascot, repo2.preferencesFlow.first().mascotConfigFor("uid_alice"))

                ds2.edit { prefs ->
                    prefs[stringPreferencesKey("guest_mascot_config")] = "{broken-json"
                    prefs[stringPreferencesKey("account_mascot_configs")] = "not-a-map"
                }
                val recovered = repo2.preferencesFlow.first()
                assertEquals(MascotPreferencesConfig.DEFAULT, recovered.guestMascotConfig)
                assertTrue(recovered.accountMascotConfigs.isEmpty())
            } finally {
                scope2.coroutineContext[Job]?.cancelAndJoin()
            }
        }
    }

    @Test
    fun guestAndAccountMascotPreferencesStayIsolatedAndValidateUnlocksAcrossAuthBackupAndDeletion() =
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

            // Locked cosmetic cannot be saved at starter level
            val lockedAttempt = vm.saveMascotConfig(
                MascotPreferencesConfig(hatId = "hat_wizard_hat"),
            )
            assertTrue(lockedAttempt is AppResult.Failure)

            // Save unlocked Guest look
            val guestLook = MascotPreferencesConfig(
                outfitId = "outfit_harbor_navy",
                hatId = "hat_cozy_beanie",
                eyewearId = "eyewear_round_glasses",
                accessoryId = "acc_star_pin",
                environmentId = "env_botanical_garden",
                preferredExpressionName = LucyExpression.WINKING.name,
            )
            assertTrue(vm.saveMascotConfig(guestLook) is AppResult.Success)
            advanceUntilIdle()
            val guestReady = vm.uiState.first {
                it is MainUiState.Ready && it.activeMascotConfig == guestLook
            } as MainUiState.Ready
            assertNull(guestReady.activeMascotOwnerUid)

            // Sign in as Alice -> pending account transition keeps Guest owner & avoids cross-contamination
            assertTrue(vm.signInWithEmail("alice@lucy.test", "password123") is AppResult.Success)
            advanceUntilIdle()
            val pendingAlice = vm.uiState.first {
                it is MainUiState.Ready && it.pendingAccountTransition != null
            } as MainUiState.Ready
            assertEquals(
                AccountTransitionKind.GUEST_DATA_ON_EXISTING_ACCOUNT_SIGN_IN,
                pendingAlice.pendingAccountTransition?.kind,
            )
            assertNull(pendingAlice.activeMascotOwnerUid)

            assertTrue(vm.confirmKeepLocalDataForSignedInAccount() is AppResult.Success)
            advanceUntilIdle()

            // Alice starts with clean DEFAULT mascot look (never inherits Guest's look!)
            val aliceInitial = vm.uiState.first {
                it is MainUiState.Ready &&
                    it.activeMascotOwnerUid == "uid_alice" &&
                    it.pendingAccountTransition == null
            } as MainUiState.Ready
            assertEquals(MascotPreferencesConfig.DEFAULT, aliceInitial.activeMascotConfig)

            // Unlock "first_step" badge in Alice's ledger so she can equip Explorer Cap
            db.achievementDao().insertIgnore(
                AchievementUnlockEntity(
                    code = "first_step",
                    unlockedAtMs = fixedClock.nowEpochMs(),
                ),
            )
            advanceUntilIdle()
            vm.uiState.first {
                it is MainUiState.Ready && "first_step" in it.unlockedBadgeCodes
            }

            val aliceLook = MascotPreferencesConfig(
                outfitId = "outfit_crimson_slate",
                hatId = "hat_explorer_cap",
                accessoryId = "acc_none",
                environmentId = "env_studio_default",
                preferredExpressionName = LucyExpression.THINKING.name,
            )
            assertTrue(vm.saveMascotConfig(aliceLook) is AppResult.Success)
            advanceUntilIdle()
            val aliceReady = vm.uiState.first {
                it is MainUiState.Ready &&
                    it.activeMascotOwnerUid == "uid_alice" &&
                    it.activeMascotConfig == aliceLook
            } as MainUiState.Ready
            assertEquals(aliceLook, aliceReady.activeMascotConfig)

            // Sign out -> Guest look returns unchanged
            assertTrue(vm.signOutAccount() is AppResult.Success)
            advanceUntilIdle()
            val backToGuest = vm.uiState.first {
                it is MainUiState.Ready &&
                    it.authState == CloudAuthState.SignedOut &&
                    it.activeMascotOwnerUid == null
            } as MainUiState.Ready
            assertEquals(guestLook, backToGuest.activeMascotConfig)

            // Sign in as Bob -> clean ledger -> starts with DEFAULT and saves his own look
            assertTrue(vm.signInWithEmail("bob@lucy.test", "password123") is AppResult.Success)
            advanceUntilIdle()
            vm.uiState.first { it is MainUiState.Ready && it.pendingAccountTransition != null }
            assertTrue(vm.confirmSwitchToCleanAccountLedger() is AppResult.Success)
            advanceUntilIdle()

            val bobInitial = vm.uiState.first {
                it is MainUiState.Ready &&
                    it.activeMascotOwnerUid == "uid_bob" &&
                    it.pendingAccountTransition == null
            } as MainUiState.Ready
            assertEquals(MascotPreferencesConfig.DEFAULT, bobInitial.activeMascotConfig)

            val bobLook = MascotPreferencesConfig(
                outfitId = "outfit_zen_charcoal",
                preferredExpressionName = LucyExpression.PROUD.name,
            )
            assertTrue(vm.saveMascotConfig(bobLook) is AppResult.Success)
            advanceUntilIdle()

            // Backup import preserves Guest, Alice, and Bob mascot configs
            val backupJson = (vm.exportBackupJson() as AppResult.Success).data
            assertTrue(vm.importBackupJson(backupJson) is AppResult.Success)
            advanceUntilIdle()
            val prefsAfterImport = prefsRepo.preferencesFlow.first()
            assertEquals(guestLook, prefsAfterImport.guestMascotConfig)
            assertEquals(aliceLook, prefsAfterImport.accountMascotConfigs["uid_alice"])
            assertEquals(bobLook, prefsAfterImport.accountMascotConfigs["uid_bob"])

            // Reset restores only Bob's active look while keeping Guest & Alice intact
            assertTrue(vm.resetMascotConfig() is AppResult.Success)
            advanceUntilIdle()
            val prefsAfterBobReset = prefsRepo.preferencesFlow.first()
            assertEquals(MascotPreferencesConfig.DEFAULT, prefsAfterBobReset.mascotConfigFor("uid_bob"))
            assertEquals(guestLook, prefsAfterBobReset.guestMascotConfig)
            assertEquals(aliceLook, prefsAfterBobReset.accountMascotConfigs["uid_alice"])

            // Sign in as Alice and delete account -> clears only Alice's mascot config
            assertTrue(vm.signOutAccount() is AppResult.Success)
            advanceUntilIdle()
            assertTrue(vm.signInWithEmail("alice@lucy.test", "password123") is AppResult.Success)
            advanceUntilIdle()
            vm.uiState.first {
                it is MainUiState.Ready &&
                    it.activeMascotOwnerUid == "uid_alice" &&
                    it.pendingAccountTransition == null
            }

            assertTrue(harness.authRepo.deleteAccount() is AppResult.Success)
            advanceUntilIdle()
            val prefsAfterDelete = prefsRepo.preferencesFlow.first()
            assertFalse(prefsAfterDelete.accountMascotConfigs.containsKey("uid_alice"))
            assertEquals(guestLook, prefsAfterDelete.guestMascotConfig)

            collector.cancel()
        }

    @Test
    fun shopPurchasesIsolateAcrossCleanAccountLedgerSwitchAndUpdateMainUiState() = runTest(testDispatcher) {
        val prefsRepo = UserPreferencesRepository(
            PreferenceDataStoreFactory.create(scope = dataStoreScope) { prefsFilePath },
        )
        val harness = buildHarness(prefsRepo)
        val vm = harness.vm
        val collector = launch { vm.uiState.collect { } }
        advanceUntilIdle()

        // Completing onboarding grants +100 coins
        assertTrue(vm.completeOnboarding("Sam", "USD", "classic-lucy") is AppResult.Success)
        advanceUntilIdle()

        val initialReady = vm.uiState.first {
            it is MainUiState.Ready && it.totalCoins == 100L
        } as MainUiState.Ready
        assertTrue(initialReady.ownedShopItemIds.isEmpty())

        // Purchase Chestnut Bob (80 coins) -> balance drops to 20 and item can be equipped
        val purchaseRes = vm.purchaseShopItem("hair_chestnut_bob")
        assertTrue(purchaseRes is AppResult.Success)
        advanceUntilIdle()

        val postBuyReady = vm.uiState.first {
            it is MainUiState.Ready && "hair_chestnut_bob" in it.ownedShopItemIds && it.totalCoins == 20L
        } as MainUiState.Ready
        assertEquals(20L, postBuyReady.totalCoins)
        assertTrue(
            vm.saveMascotConfig(MascotPreferencesConfig(hairstyleId = "hair_chestnut_bob")) is AppResult.Success,
        )
        advanceUntilIdle()

        // Sign in as Bob and switch to a clean account ledger -> shop inventory & coins are wiped for Bob
        assertTrue(vm.signInWithEmail("bob@lucy.test", "password123") is AppResult.Success)
        advanceUntilIdle()
        vm.uiState.first { it is MainUiState.Ready && it.pendingAccountTransition != null }
        // Buying while transition is pending must be rejected
        assertTrue(vm.purchaseShopItem("acc_coin_medallion") is AppResult.Failure)

        assertTrue(vm.confirmSwitchToCleanAccountLedger() is AppResult.Success)
        advanceUntilIdle()

        val bobCleanReady = vm.uiState.first {
            it is MainUiState.Ready &&
                it.activeMascotOwnerUid == "uid_bob" &&
                it.pendingAccountTransition == null &&
                it.ownedShopItemIds.isEmpty() &&
                it.totalCoins == 0L
        } as MainUiState.Ready
        assertEquals(0L, bobCleanReady.totalCoins)
        assertTrue(bobCleanReady.ownedShopItemIds.isEmpty())
        assertTrue(
            vm.saveMascotConfig(MascotPreferencesConfig(hairstyleId = "hair_chestnut_bob")) is AppResult.Failure,
        )

        collector.cancel()
    }

    private class FakeMascotAuthGateway : CloudAuthGateway {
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
