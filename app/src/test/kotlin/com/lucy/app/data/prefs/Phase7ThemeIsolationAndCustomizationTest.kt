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

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase7ThemeIsolationAndCustomizationTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var db: AppDatabase
    private lateinit var dataStoreScope: TestScope
    private lateinit var prefsFilePath: java.io.File
    private lateinit var fakeAuthGateway: FakeThemeAuthGateway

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
        prefsFilePath = tmpFolder.newFile("phase7_theme_isolation.preferences_pb")
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        fakeAuthGateway = FakeThemeAuthGateway().apply {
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
    fun themePreferencesPersistAcrossRestartAndRecoverFromCorruptedDiskData() = runTest(testDispatcher) {
        val guestConfig = ThemePreferencesConfig(
            themeId = "sakura-blossom",
            appearanceMode = AppearanceMode.LIGHT,
            customPrimaryHex = "#E95D8D",
            customAccentHex = "#2B9BC8",
            customBackgroundHex = "#FDF2F6",
            customSurfaceHex = "#FFFFFF",
            colorIntensity = 1.25f,
            particlesEnabled = false,
            favoriteThemeIds = setOf("sakura-blossom", "cyber-mint"),
            recentThemeIds = listOf("sakura-blossom", "classic-lucy"),
            customThemes = listOf(
                UserCustomTheme(
                    id = "custom-guest-dawn",
                    name = "Guest Dawn",
                    isDarkDefault = false,
                    primaryHex = "#E95D8D",
                    accentHex = "#2B9BC8",
                ),
            ),
        )
        val aliceConfig = ThemePreferencesConfig(
            themeId = "midnight-indigo",
            appearanceMode = AppearanceMode.DARK,
            customPrimaryHex = "#8B5CF6",
            customAccentHex = "#10B981",
            customBackgroundHex = "#0B101B",
            customSurfaceHex = "#182234",
            colorIntensity = 0.75f,
            particlesEnabled = true,
            favoriteThemeIds = setOf("midnight-indigo"),
            recentThemeIds = listOf("midnight-indigo"),
        )

        // Session 1: persist Guest & Alice theme configs
        run {
            val scope1 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val ds1 = PreferenceDataStoreFactory.create(scope = scope1) { prefsFilePath }
            val repo1 = UserPreferencesRepository(ds1)
            repo1.saveThemeConfig(ownerUid = null, config = guestConfig)
            repo1.saveThemeConfig(ownerUid = "uid_alice", config = aliceConfig)
            assertEquals(guestConfig, repo1.preferencesFlow.first().themeConfigFor(null))
            assertEquals(aliceConfig, repo1.preferencesFlow.first().themeConfigFor("uid_alice"))
            scope1.coroutineContext[Job]?.cancelAndJoin()
        }

        // Session 2: cold restart loads exact values, then corrupt disk entries recover safely to defaults
        run {
            val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val ds2 = PreferenceDataStoreFactory.create(scope = scope2) { prefsFilePath }
            val repo2 = UserPreferencesRepository(ds2)
            try {
                assertEquals(guestConfig, repo2.preferencesFlow.first().themeConfigFor(null))
                assertEquals(aliceConfig, repo2.preferencesFlow.first().themeConfigFor("uid_alice"))

                ds2.edit { prefs ->
                    prefs[stringPreferencesKey("guest_theme_config")] = "{not-valid-json"
                    prefs[stringPreferencesKey("account_theme_configs")] = "broken_blob"
                    prefs[stringPreferencesKey("custom_theme_color_hex")] = "BADHEX"
                    prefs[stringPreferencesKey("theme_id")] = "nonexistent-theme-xyz"
                }
                val recovered = repo2.preferencesFlow.first()
                assertEquals(ThemePreferencesConfig.DEFAULT, recovered.guestThemeConfig)
                assertTrue(recovered.accountThemeConfigs.isEmpty())
                assertNull(recovered.customThemeColorHex)
            } finally {
                scope2.coroutineContext[Job]?.cancelAndJoin()
            }
        }
    }

    @Test
    fun guestAndAccountThemePreferencesStayIsolatedAcrossAuthTransitionsBackupAndDeletion() =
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

            // 1. Customize Guest theme and create a custom guest theme
            val guestTheme = UserCustomTheme(
                id = "custom-guest-rose",
                name = "Rose Velvet",
                isDarkDefault = false,
                primaryHex = "#E95D8D",
                accentHex = "#2B9BC8",
            )
            vm.saveCustomTheme(guestTheme)
            advanceUntilIdle()
            val guestReady = vm.uiState.first {
                it is MainUiState.Ready && it.activeThemeConfig.themeId == "custom-guest-rose"
            } as MainUiState.Ready
            assertNull(guestReady.activeThemeOwnerUid)
            val savedGuestConfig = guestReady.activeThemeConfig

            // 2. Sign in as Alice -> pending transition blocks Alice from reading/overwriting Guest theme
            assertTrue(vm.signInWithEmail("alice@lucy.test", "password123") is AppResult.Success)
            advanceUntilIdle()
            val pendingAlice = vm.uiState.first {
                it is MainUiState.Ready && it.pendingAccountTransition != null
            } as MainUiState.Ready
            assertEquals(
                AccountTransitionKind.GUEST_DATA_ON_EXISTING_ACCOUNT_SIGN_IN,
                pendingAlice.pendingAccountTransition?.kind,
            )
            assertNull(pendingAlice.activeThemeOwnerUid)

            assertTrue(vm.confirmKeepLocalDataForSignedInAccount() is AppResult.Success)
            advanceUntilIdle()

            // Alice starts with clean DEFAULT theme (never inherits Guest custom theme!)
            val aliceInitial = vm.uiState.first {
                it is MainUiState.Ready &&
                    it.activeThemeOwnerUid == "uid_alice" &&
                    it.pendingAccountTransition == null
            } as MainUiState.Ready
            assertEquals(ThemePreferencesConfig.DEFAULT, aliceInitial.activeThemeConfig)

            val aliceConfig = ThemePreferencesConfig(
                themeId = "cyber-mint",
                appearanceMode = AppearanceMode.DARK,
                customAccentHex = "#8B5CF6",
                colorIntensity = ThemeIntensityPreset.VIVID.intensity,
                particlesEnabled = false,
                favoriteThemeIds = setOf("cyber-mint"),
                recentThemeIds = listOf("cyber-mint"),
            )
            vm.updateThemeConfig(aliceConfig)
            advanceUntilIdle()

            // 3. Sign out -> Guest's custom theme returns without Alice contamination
            assertTrue(vm.signOutAccount() is AppResult.Success)
            advanceUntilIdle()
            val backToGuest = vm.uiState.first {
                it is MainUiState.Ready &&
                    it.authState == CloudAuthState.SignedOut &&
                    it.activeThemeOwnerUid == null
            } as MainUiState.Ready
            assertEquals(savedGuestConfig, backToGuest.activeThemeConfig)

            // 4. Sign in as Bob -> clean ledger -> Bob starts with DEFAULT, customizes his own
            assertTrue(vm.signInWithEmail("bob@lucy.test", "password123") is AppResult.Success)
            advanceUntilIdle()
            vm.uiState.first { it is MainUiState.Ready && it.pendingAccountTransition != null }
            assertTrue(vm.confirmSwitchToCleanAccountLedger() is AppResult.Success)
            advanceUntilIdle()

            val bobInitial = vm.uiState.first {
                it is MainUiState.Ready &&
                    it.activeThemeOwnerUid == "uid_bob" &&
                    it.pendingAccountTransition == null
            } as MainUiState.Ready
            assertEquals(ThemePreferencesConfig.DEFAULT, bobInitial.activeThemeConfig)

            vm.selectTheme("midnight-indigo")
            advanceUntilIdle()
            val bobReady = vm.uiState.first {
                it is MainUiState.Ready &&
                    it.activeThemeOwnerUid == "uid_bob" &&
                    it.activeThemeConfig.themeId == "midnight-indigo"
            } as MainUiState.Ready
            val savedBobConfig = bobReady.activeThemeConfig

            // 5. Financial backup import preserves Guest, Alice, and Bob theme configs
            val backupJson = (vm.exportBackupJson() as AppResult.Success).data
            assertTrue(vm.importBackupJson(backupJson) is AppResult.Success)
            advanceUntilIdle()
            val prefsAfterRestore = prefsRepo.preferencesFlow.first()
            assertEquals(savedGuestConfig, prefsAfterRestore.guestThemeConfig)
            assertEquals(aliceConfig, prefsAfterRestore.accountThemeConfigs["uid_alice"])
            assertEquals(savedBobConfig, prefsAfterRestore.accountThemeConfigs["uid_bob"])

            // 6. Sign in as Alice -> Alice's theme restores, then account deletion cleans only Alice
            assertTrue(vm.signOutAccount() is AppResult.Success)
            advanceUntilIdle()
            assertTrue(vm.signInWithEmail("alice@lucy.test", "password123") is AppResult.Success)
            advanceUntilIdle()
            val aliceRestored = vm.uiState.first {
                it is MainUiState.Ready &&
                    it.activeThemeOwnerUid == "uid_alice" &&
                    it.pendingAccountTransition == null
            } as MainUiState.Ready
            assertEquals(aliceConfig, aliceRestored.activeThemeConfig)

            assertTrue(harness.authRepo.deleteAccount() is AppResult.Success)
            advanceUntilIdle()
            val prefsAfterDelete = prefsRepo.preferencesFlow.first()
            assertFalse(prefsAfterDelete.accountThemeConfigs.containsKey("uid_alice"))
            assertEquals(savedBobConfig, prefsAfterDelete.accountThemeConfigs["uid_bob"])
            assertEquals(savedGuestConfig, prefsAfterDelete.guestThemeConfig)

            collector.cancel()
        }

    @Test
    fun mainViewModelCustomThemeDeleteAndResetDefaultRestoreSafeBaseline() = runTest(testDispatcher) {
        val prefsRepo = UserPreferencesRepository(
            PreferenceDataStoreFactory.create(scope = dataStoreScope) { prefsFilePath },
        )
        val harness = buildHarness(prefsRepo)
        val vm = harness.vm
        val collector = launch { vm.uiState.collect { } }
        advanceUntilIdle()

        assertTrue(vm.completeOnboarding("Sam", "USD", "classic-lucy") is AppResult.Success)
        advanceUntilIdle()

        val custom = UserCustomTheme(
            id = "custom-solar-sky",
            name = "Solar Sky",
            isDarkDefault = true,
            primaryHex = "#2B9BC8",
            accentHex = "#F59E0B",
        )
        vm.saveCustomTheme(custom)
        advanceUntilIdle()
        val withCustom = vm.uiState.first {
            it is MainUiState.Ready && it.activeThemeConfig.themeId == "custom-solar-sky"
        } as MainUiState.Ready
        assertEquals(AppearanceMode.DARK, withCustom.activeThemeConfig.appearanceMode)

        // Deleting active custom theme falls back to classic-lucy cleanly
        vm.deleteCustomTheme("custom-solar-sky")
        advanceUntilIdle()
        val afterDelete = vm.uiState.first {
            it is MainUiState.Ready && it.activeThemeConfig.themeId == "classic-lucy"
        } as MainUiState.Ready
        assertTrue(afterDelete.activeThemeConfig.customThemes.isEmpty())

        // Applying custom colors + resetThemeToDefault restores ThemePreferencesConfig.DEFAULT
        vm.updateThemeConfig(
            afterDelete.activeThemeConfig.copy(
                themeId = "cyber-mint",
                customPrimaryHex = "#E95D8D",
                colorIntensity = 1.28f,
            ),
        )
        advanceUntilIdle()
        vm.uiState.first {
            it is MainUiState.Ready &&
                it.activeThemeConfig.themeId == "cyber-mint" &&
                it.activeThemeConfig.customPrimaryHex == "#E95D8D"
        }
        vm.resetThemeToDefault()
        advanceUntilIdle()
        val reset = vm.uiState.first {
            it is MainUiState.Ready && it.activeThemeConfig == ThemePreferencesConfig.DEFAULT
        } as MainUiState.Ready
        assertTrue(reset.activeThemeConfig.isDefault())

        collector.cancel()
    }

    private class FakeThemeAuthGateway : CloudAuthGateway {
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
