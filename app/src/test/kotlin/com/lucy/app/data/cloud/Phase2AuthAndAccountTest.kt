package com.lucy.app.data.cloud

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.local.DefaultCategories
import com.lucy.app.data.prefs.UserPreferencesRepository
import com.lucy.app.data.repository.CategoryRepository
import com.lucy.app.data.repository.GamificationRepository
import com.lucy.app.data.repository.GoalRepository
import com.lucy.app.data.repository.ProfileRepository
import com.lucy.app.data.repository.TransactionRepository
import com.lucy.app.testutil.FakeGamificationCoreClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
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
class Phase2AuthAndAccountTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private lateinit var db: AppDatabase
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var fakeAuthGateway: FakePhase2AuthGateway
    private lateinit var fakeFirestoreGateway: FakePhase2FirestoreGateway
    private lateinit var authRepo: AuthRepository
    private lateinit var outboxRecorder: RoomSyncOutboxRecorder
    private lateinit var gamificationRepo: GamificationRepository
    private lateinit var profileRepo: ProfileRepository
    private lateinit var categoryRepo: CategoryRepository
    private lateinit var txnRepo: TransactionRepository
    private lateinit var goalRepo: GoalRepository
    private lateinit var syncRepo: CloudSyncRepository

    private var nowTick = 1_764_600_000_000L
    private val clock = object : ClockProvider {
        override fun nowEpochMs(): Long {
            nowTick += 1_000L
            return nowTick
        }

        override fun todayIsoLocalDate(): String = "2026-12-01"
        override fun timezoneId(): String = "UTC"
    }

    private class FakePhase2AuthGateway : CloudAuthGateway {
        private val emailAccounts = linkedMapOf<String, Pair<String, String>>() // email -> (uid, password)
        private val googleAccounts = linkedMapOf<String, CloudAuthUser>() // idToken -> user
        private var current: CloudAuthUser? = null
        private val _state = MutableStateFlow<CloudAuthState>(CloudAuthState.SignedOut)
        var simulatedGoogleCollision = false

        override val authStateFlow: Flow<CloudAuthState> = _state
        override fun currentUser(): CloudAuthUser? = current

        fun seedExistingAccount(email: String, password: String, uid: String) {
            emailAccounts[email] = uid to password
        }

        fun seedExistingGoogleToken(idToken: String, uid: String, email: String, name: String? = null) {
            googleAccounts[idToken] = CloudAuthUser(
                uid = uid,
                email = email,
                displayName = name,
                providerIds = listOf(AuthProviderType.GOOGLE.providerId),
                isNewUser = false,
            )
        }

        override suspend fun signUp(email: String, password: String): AppResult<CloudAuthUser> {
            if (emailAccounts.containsKey(email)) {
                return AppResult.Failure(
                    AppError.Validation("An account with this email already exists. Try signing in or resetting your password."),
                )
            }
            val uid = "uid_email_${emailAccounts.size + 1}"
            emailAccounts[email] = uid to password
            val user = CloudAuthUser(
                uid = uid,
                email = email,
                providerIds = listOf(AuthProviderType.EMAIL_PASSWORD.providerId),
                isNewUser = true,
            )
            current = user
            _state.value = CloudAuthState.SignedIn(user)
            return AppResult.Success(user)
        }

        override suspend fun signIn(email: String, password: String): AppResult<CloudAuthUser> {
            val rec = emailAccounts[email]
                ?: return AppResult.Failure(AppError.Validation("Incorrect email or password."))
            if (rec.second != password) {
                return AppResult.Failure(AppError.Validation("Incorrect email or password."))
            }
            val user = CloudAuthUser(
                uid = rec.first,
                email = email,
                providerIds = listOf(AuthProviderType.EMAIL_PASSWORD.providerId),
                isNewUser = false,
            )
            current = user
            _state.value = CloudAuthState.SignedIn(user)
            return AppResult.Success(user)
        }

        override suspend fun signInWithGoogleIdToken(idToken: String): AppResult<CloudAuthUser> {
            if (simulatedGoogleCollision) {
                return AppResult.Failure(
                    AppError.Validation("An account already exists with this email using a different sign-in method."),
                )
            }
            val existing = googleAccounts[idToken]
            val user = if (existing != null) {
                existing.copy(isNewUser = false)
            } else {
                val newUid = "uid_google_${googleAccounts.size + 1}"
                val registered = CloudAuthUser(
                    uid = newUid,
                    email = "$newUid@lucy.test",
                    displayName = "Google User",
                    providerIds = listOf(AuthProviderType.GOOGLE.providerId),
                    isNewUser = true,
                )
                googleAccounts[idToken] = registered.copy(isNewUser = false)
                registered
            }
            current = user
            _state.value = CloudAuthState.SignedIn(user)
            return AppResult.Success(user)
        }

        override suspend fun sendPasswordReset(email: String): AppResult<Unit> =
            AppResult.Success(Unit)

        override suspend fun deleteAccount(): AppResult<AccountDeletionGatewayResult> {
            val u = current ?: return AppResult.Failure(AppError.Validation("Not signed in."))
            emailAccounts.remove(u.email)
            current = null
            _state.value = CloudAuthState.SignedOut
            return AppResult.Success(AccountDeletionGatewayResult.Deleted)
        }

        override suspend fun reauthenticateAndDeleteAccount(email: String, password: String): AppResult<Unit> =
            AppResult.Success(Unit)

        override suspend fun signOut(): AppResult<Unit> {
            current = null
            _state.value = CloudAuthState.SignedOut
            return AppResult.Success(Unit)
        }
    }

    private class FakePhase2FirestoreGateway : CloudFirestoreGateway {
        val syncDocsByUid = linkedMapOf<String, LinkedHashMap<String, RemoteSyncDocument>>()

        override suspend fun putStagingBackup(uid: String, envelope: EncryptedBackupEnvelope) =
            AppResult.Success(Unit)

        override suspend fun getBackupEnvelope(uid: String, backupId: String) =
            AppResult.Success<EncryptedBackupEnvelope?>(null)

        override suspend fun promoteBackupToComplete(uid: String, backupId: String) =
            AppResult.Success(Unit)

        override suspend fun listCompleteBackups(uid: String) =
            AppResult.Success<List<EncryptedBackupEnvelope>>(emptyList())

        override suspend fun deleteBackup(uid: String, backupId: String) =
            AppResult.Success(Unit)

        override suspend fun deleteAllBackups(uid: String) =
            AppResult.Success(Unit)

        override suspend fun listSyncDocuments(uid: String): AppResult<List<RemoteSyncDocument>> =
            AppResult.Success(syncDocsByUid[uid]?.values?.toList().orEmpty())

        override suspend fun upsertSyncDocument(
            uid: String,
            entityKey: String,
            entityType: String,
            entityId: String,
            operation: String,
            payloadJson: String,
            payloadHash: String,
            expectedBaseVersion: Long,
            updatedAtMs: Long,
        ): AppResult<UpsertSyncOutcome> {
            val map = syncDocsByUid.getOrPut(uid) { linkedMapOf() }
            val nextVersion = (map[entityKey]?.version ?: expectedBaseVersion) + 1L
            map[entityKey] = RemoteSyncDocument(
                entityKey = entityKey,
                entityType = entityType,
                entityId = entityId,
                operation = operation,
                payloadJson = payloadJson,
                payloadHash = payloadHash,
                version = nextVersion,
                updatedAtMs = updatedAtMs,
            )
            return AppResult.Success(UpsertSyncOutcome.Success(nextVersion))
        }
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        prefsRepo = UserPreferencesRepository(
            PreferenceDataStoreFactory.create(
                scope = TestScope(UnconfinedTestDispatcher()),
                produceFile = { tmpFolder.newFile("phase2_prefs.preferences_pb") },
            ),
        )
        fakeAuthGateway = FakePhase2AuthGateway()
        fakeFirestoreGateway = FakePhase2FirestoreGateway()
        val client = FakeGamificationCoreClient()
        outboxRecorder = RoomSyncOutboxRecorder(db.syncDao(), prefsRepo, NoOpCloudSyncScheduler, clock)
        authRepo = AuthRepository(
            authGateway = fakeAuthGateway,
            db = db,
            syncDao = db.syncDao(),
            preferencesRepository = prefsRepo,
            syncScheduler = NoOpCloudSyncScheduler,
        )
        gamificationRepo = GamificationRepository(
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
            syncOutboxRecorder = outboxRecorder,
        )
        profileRepo = ProfileRepository(
            db = db,
            profileDao = db.profileDao(),
            preferencesRepository = prefsRepo,
            gamificationRepository = gamificationRepo,
            lucyCoreClient = client,
            clockProvider = clock,
            syncOutboxRecorder = outboxRecorder,
        )
        categoryRepo = CategoryRepository(
            db = db,
            categoryDao = db.categoryDao(),
            syncOutboxRecorder = outboxRecorder,
            clockProvider = clock,
        )
        txnRepo = TransactionRepository(
            db = db,
            transactionDao = db.transactionDao(),
            categoryDao = db.categoryDao(),
            gamificationRepository = gamificationRepo,
            lucyCoreClient = client,
            clockProvider = clock,
            syncOutboxRecorder = outboxRecorder,
        )
        goalRepo = GoalRepository(
            db = db,
            goalDao = db.goalDao(),
            gamificationRepository = gamificationRepo,
            lucyCoreClient = client,
            clockProvider = clock,
            goalMilestoneDao = db.goalMilestoneDao(),
            syncOutboxRecorder = outboxRecorder,
        )
        syncRepo = CloudSyncRepository(
            db = db,
            syncDao = db.syncDao(),
            profileDao = db.profileDao(),
            categoryDao = db.categoryDao(),
            goalDao = db.goalDao(),
            goalMilestoneDao = db.goalMilestoneDao(),
            transactionDao = db.transactionDao(),
            rewardLedgerDao = db.rewardLedgerDao(),
            achievementDao = db.achievementDao(),
            dailyClaimDao = db.dailyClaimDao(),
            streakStateDao = db.streakStateDao(),
            authRepository = authRepo,
            firestoreGateway = fakeFirestoreGateway,
            preferencesRepository = prefsRepo,
            syncScheduler = NoOpCloudSyncScheduler,
            lucyCoreClient = client,
            clockProvider = clock,
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun emailValidatorAcceptsValidEmailsAndRejectsMalformedInputs() {
        assertTrue(AuthEmailValidator.isValid("elena@lucy.app"))
        assertTrue(AuthEmailValidator.isValid("  elena+savings@sub.domain.co.uk  "))
        assertEquals("elena@lucy.app", AuthEmailValidator.normalize("  elena@lucy.app "))

        assertFalse(AuthEmailValidator.isValid(""))
        assertFalse(AuthEmailValidator.isValid("elena"))
        assertFalse(AuthEmailValidator.isValid("elena@localhost"))
        assertFalse(AuthEmailValidator.isValid("elena..dev@lucy.app"))
        assertFalse(AuthEmailValidator.isValid("elena@.lucy.app"))
        assertFalse(AuthEmailValidator.isValid(".elena@lucy.app"))
        assertFalse(AuthEmailValidator.isValid("elena@-lucy.app"))
        assertNotNull(AuthEmailValidator.validationErrorOrNull("bad email@lucy.app"))
        assertNull(AuthEmailValidator.validationErrorOrNull("elena@lucy.app"))
    }

    @Test
    fun googleRegistrationVsExistingSignInDistinguishesNewUserAndHandlesErrorsSafely() = runTest {
        val regRes = authRepo.signInWithGoogleIdToken("new_google_token") as AppResult.Success
        assertTrue(regRes.data.isNewUser)

        assertTrue(authRepo.signOut() is AppResult.Success)
        val signInRes = authRepo.signInWithGoogleIdToken("new_google_token") as AppResult.Success
        assertFalse(signInRes.data.isNewUser)

        // Blank token rejected cleanly without raw SDK error details
        val blankRes = authRepo.signInWithGoogleIdToken("   ") as AppResult.Failure
        assertFalse(blankRes.error.userMessage.contains("Exception", ignoreCase = true))

        // Invalid email rejected cleanly before hitting gateway
        val badEmailSignUp = authRepo.signUp("not-an-email", "password123") as AppResult.Failure
        assertTrue(badEmailSignUp.error is AppError.Validation)
    }

    @Test
    fun guestCreatingNewAccountAutoAdoptsLocalDataWithoutPrompt() = runTest {
        assertTrue(profileRepo.completeOnboarding("Guest Sam", "USD", "classic-lucy") is AppResult.Success)
        assertTrue(
            txnRepo.addTransaction("t_guest", TransactionKind.INCOME, "75.00", "USD", "cat_salary", "Freelance", null, "2026-12-01") is AppResult.Success,
        )
        assertNull(prefsRepo.preferencesFlow.first().localLedgerOwnerUid)

        val regRes = authRepo.signUp("sam.new@lucy.test", "passphrase123") as AppResult.Success
        assertNull(authRepo.pendingAccountTransition.value)
        assertEquals(regRes.data.uid, prefsRepo.preferencesFlow.first().localLedgerOwnerUid)
        assertEquals("sam.new@lucy.test", prefsRepo.preferencesFlow.first().lastCloudAccountEmail)

        prefsRepo.acceptCloudConsent(clock.nowEpochMs())
        assertTrue(syncRepo.setCloudSyncEnabled(true) is AppResult.Success)
        val syncRes = syncRepo.syncNow() as AppResult.Success
        assertTrue(syncRes.data.pushedCount >= 1)
        assertTrue(fakeFirestoreGateway.syncDocsByUid[regRes.data.uid]?.isNotEmpty() == true)
    }

    @Test
    fun guestSigningIntoExistingAccountPromptsAndSupportsKeepOrClearChoices() = runTest {
        // Seed existing account on backend and local guest data on device
        fakeAuthGateway.seedExistingAccount("existing@lucy.test", "password123", "uid_existing")
        assertTrue(profileRepo.completeOnboarding("Local Guest", "EUR", "classic-lucy") is AppResult.Success)
        assertTrue(
            txnRepo.addTransaction("t_g1", TransactionKind.EXPENSE, "12.50", "EUR", "cat_food", "Coffee", null, "2026-12-01") is AppResult.Success,
        )

        val signInRes = authRepo.signIn("existing@lucy.test", "password123")
        assertTrue(signInRes is AppResult.Success)

        val transition = authRepo.pendingAccountTransition.value
        assertNotNull(transition)
        assertEquals(AccountTransitionKind.GUEST_DATA_ON_EXISTING_ACCOUNT_SIGN_IN, transition?.kind)
        assertEquals(1, transition?.localTransactionCount)

        // Sync is blocked until the user confirms Keep vs Clear
        prefsRepo.acceptCloudConsent(clock.nowEpochMs())
        assertTrue(syncRepo.setCloudSyncEnabled(true) is AppResult.Failure)
        val blockedSync = syncRepo.syncNow() as AppResult.Success
        assertNotNull(blockedSync.data.skippedReason)
        val existingGuestTxn = db.transactionDao().getAll().first()
        outboxRecorder.recordTransactionUpsertInTx(existingGuestTxn, clock.nowEpochMs())
        assertTrue(db.syncDao().getAllOutbox().isEmpty())

        // Choice 1: Keep Guest data in this existing account
        assertTrue(authRepo.confirmKeepLocalDataForSignedInAccount() is AppResult.Success)
        assertNull(authRepo.pendingAccountTransition.value)
        assertEquals("uid_existing", prefsRepo.preferencesFlow.first().localLedgerOwnerUid)
        assertEquals(1, db.transactionDao().getAll().size)

        // Now test Choice 2 using a fresh guest + existing Google sign-in
        assertTrue(authRepo.signOut() is AppResult.Success)
        prefsRepo.clearCloudSessionMetadata(resetConsent = false, clearLocalLedgerOwner = true)
        fakeAuthGateway.seedExistingGoogleToken("tok_g2", "uid_g2", "g2@lucy.test", "G2")
        assertTrue(
            txnRepo.addTransaction("t_g2", TransactionKind.INCOME, "100.00", "EUR", "cat_salary", "Gift", null, "2026-12-01") is AppResult.Success,
        )

        assertTrue(authRepo.signInWithGoogleIdToken("tok_g2") is AppResult.Success)
        assertEquals(
            AccountTransitionKind.GUEST_DATA_ON_EXISTING_ACCOUNT_SIGN_IN,
            authRepo.pendingAccountTransition.value?.kind,
        )

        // Clear guest data & start fresh resets Room tables and re-seeds default categories
        assertTrue(authRepo.confirmSwitchToCleanAccountLedger() is AppResult.Success)
        assertNull(authRepo.pendingAccountTransition.value)
        assertEquals("uid_g2", prefsRepo.preferencesFlow.first().localLedgerOwnerUid)
        assertTrue(db.transactionDao().getAll().isEmpty())
        assertNull(db.profileDao().getProfile())
        assertEquals(DefaultCategories.SEED.size, db.categoryDao().getAll().size)
    }

    @Test
    fun crossAccountSwitchBlocksSyncPreventsMixingAndAllowsCancelOrCleanSwitch() = runTest {
        fakeAuthGateway.seedExistingAccount("accountB@lucy.test", "password123", "uid_B")

        // User A setup & sync
        assertTrue(profileRepo.completeOnboarding("User A", "USD", "classic-lucy") is AppResult.Success)
        assertTrue(
            txnRepo.addTransaction("t_a1", TransactionKind.INCOME, "250.00", "USD", "cat_salary", "Pay A", null, "2026-12-01") is AppResult.Success,
        )
        assertTrue(authRepo.signUp("accountA@lucy.test", "password123") is AppResult.Success)
        val uidA = authRepo.currentUser()!!.uid
        assertEquals(uidA, prefsRepo.preferencesFlow.first().localLedgerOwnerUid)

        // Sign out retains Account A local data & ownership tag while clearing active cloud UID
        assertTrue(authRepo.signOut() is AppResult.Success)
        assertNull(authRepo.currentUser())
        assertNull(prefsRepo.preferencesFlow.first().lastCloudAccountUid)
        assertEquals(uidA, prefsRepo.preferencesFlow.first().localLedgerOwnerUid)
        assertEquals(1, db.transactionDao().getAll().size)

        // Sign into Account B -> must detect CROSS_ACCOUNT_SWITCH_REQUIRED and block sync + outbox
        assertTrue(authRepo.signIn("accountB@lucy.test", "password123") is AppResult.Success)
        val transition = authRepo.pendingAccountTransition.value
        assertNotNull(transition)
        assertEquals(AccountTransitionKind.CROSS_ACCOUNT_SWITCH_REQUIRED, transition?.kind)
        assertEquals(uidA, transition?.previousOwnerUid)
        assertEquals("uid_B", transition?.targetUid)
        assertEquals(uidA, prefsRepo.preferencesFlow.first().localLedgerOwnerUid)
        prefsRepo.setCloudSyncEnabled(true)
        outboxRecorder.recordTransactionUpsertInTx(db.transactionDao().getAll().first(), clock.nowEpochMs())
        assertTrue(db.syncDao().getAllOutbox().isEmpty())
        prefsRepo.setCloudSyncEnabled(false)
        assertTrue(syncRepo.setCloudSyncEnabled(true) is AppResult.Failure)

        // Cancel switch -> signs out of Account B and keeps Account A's local data completely intact
        assertTrue(authRepo.cancelAccountSwitchAndSignOut() is AppResult.Success)
        assertNull(authRepo.currentUser())
        assertNull(authRepo.pendingAccountTransition.value)
        assertEquals("User A", db.profileDao().getProfile()?.displayName)
        assertEquals(1, db.transactionDao().getAll().size)

        // Sign into Account B again and confirm clean switch -> resets local ledger safely for Account B
        assertTrue(authRepo.signIn("accountB@lucy.test", "password123") is AppResult.Success)
        assertEquals(AccountTransitionKind.CROSS_ACCOUNT_SWITCH_REQUIRED, authRepo.pendingAccountTransition.value?.kind)
        assertTrue(authRepo.confirmSwitchToCleanAccountLedger() is AppResult.Success)
        assertNull(authRepo.pendingAccountTransition.value)
        assertEquals("uid_B", prefsRepo.preferencesFlow.first().localLedgerOwnerUid)
        assertTrue(db.transactionDao().getAll().isEmpty())
        assertNull(db.profileDao().getProfile())
        assertEquals(DefaultCategories.SEED.size, db.categoryDao().getAll().size)
        // Account B sync now works cleanly
        prefsRepo.acceptCloudConsent(clock.nowEpochMs())
        assertTrue(syncRepo.setCloudSyncEnabled(true) is AppResult.Success)
    }

    @Test
    fun signedInSessionPersistsAcrossRepositoryRecreation() = runTest {
        val prefsFile = tmpFolder.newFile("restart_prefs.preferences_pb")
        val scope1 = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val dataStore1 = PreferenceDataStoreFactory.create(
            scope = scope1,
            produceFile = { prefsFile },
        )
        val prefsRepo1 = UserPreferencesRepository(dataStore1)
        val authRepo1 = AuthRepository(fakeAuthGateway, db, db.syncDao(), prefsRepo1, NoOpCloudSyncScheduler)

        val regRes = authRepo1.signUp("persist@lucy.test", "password123") as AppResult.Success
        assertEquals("persist@lucy.test", prefsRepo1.preferencesFlow.first().lastCloudAccountEmail)

        // Await full DataStore 1 file release before recreating DataStore 2 (simulating fresh app process)
        scope1.coroutineContext.job.cancelAndJoin()

        val scope2 = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val dataStore2 = PreferenceDataStoreFactory.create(
            scope = scope2,
            produceFile = { prefsFile },
        )
        val prefsRepo2 = UserPreferencesRepository(dataStore2)
        val authRepo2 = AuthRepository(fakeAuthGateway, db, db.syncDao(), prefsRepo2, NoOpCloudSyncScheduler)

        val restoredState = authRepo2.authState.first { it !is CloudAuthState.Loading }
        assertTrue(restoredState is CloudAuthState.SignedIn)
        assertEquals(regRes.data.uid, (restoredState as CloudAuthState.SignedIn).user.uid)
        assertEquals(regRes.data.uid, prefsRepo2.preferencesFlow.first().localLedgerOwnerUid)
        assertNull(authRepo2.pendingAccountTransition.value)
        scope2.coroutineContext.job.cancelAndJoin()
    }
}
