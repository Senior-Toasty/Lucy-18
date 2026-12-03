package com.lucy.app.data.cloud

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.backup.BackupRepository
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.local.ProfileEntity
import com.lucy.app.data.prefs.UserPreferencesRepository
import com.lucy.app.data.repository.CategoryRepository
import com.lucy.app.data.repository.GamificationRepository
import com.lucy.app.data.repository.GoalRepository
import com.lucy.app.data.repository.ProfileRepository
import com.lucy.app.data.repository.TransactionRepository
import com.lucy.app.testutil.FakeGamificationCoreClient
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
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
class Stage8CloudRepositoriesTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private lateinit var db: AppDatabase
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var fakeAuthGateway: FakeCloudAuthGateway
    private lateinit var fakeFirestoreGateway: FakeCloudFirestoreGateway
    private lateinit var authRepo: AuthRepository
    private lateinit var backupRepo: BackupRepository
    private lateinit var cloudBackupRepo: CloudBackupRepository
    private lateinit var syncRepo: CloudSyncRepository
    private lateinit var outboxRecorder: RoomSyncOutboxRecorder
    private lateinit var gamificationRepo: GamificationRepository
    private lateinit var profileRepo: ProfileRepository
    private lateinit var categoryRepo: CategoryRepository
    private lateinit var txnRepo: TransactionRepository
    private lateinit var goalRepo: GoalRepository

    private var nowTick = 1_764_590_400_000L
    private val clock = object : ClockProvider {
        override fun nowEpochMs(): Long {
            nowTick += 1_000L
            return nowTick
        }

        override fun todayIsoLocalDate(): String = "2026-12-01"
        override fun timezoneId(): String = "UTC"
    }

    private class FakeCloudAuthGateway : CloudAuthGateway {
        private val accounts = linkedMapOf<String, Pair<String, String>>() // email -> (uid, password)
        private var current: CloudAuthUser? = null
        private val _state = MutableStateFlow<CloudAuthState>(CloudAuthState.SignedOut)
        var requireRecentLoginOnDelete = false
        var passwordResetsSent = mutableListOf<String>()

        override val authStateFlow: Flow<CloudAuthState> = _state
        override fun currentUser(): CloudAuthUser? = current

        override suspend fun signUp(email: String, password: String): AppResult<CloudAuthUser> {
            if (accounts.containsKey(email)) {
                return AppResult.Failure(AppError.Validation("Email already registered."))
            }
            val uid = "uid_${accounts.size + 1}"
            accounts[email] = uid to password
            val user = CloudAuthUser(uid, email)
            current = user
            _state.value = CloudAuthState.SignedIn(user)
            return AppResult.Success(user)
        }

        override suspend fun signIn(email: String, password: String): AppResult<CloudAuthUser> {
            val rec = accounts[email] ?: return AppResult.Failure(AppError.Validation("Invalid credentials."))
            if (rec.second != password) return AppResult.Failure(AppError.Validation("Invalid credentials."))
            val user = CloudAuthUser(rec.first, email)
            current = user
            _state.value = CloudAuthState.SignedIn(user)
            return AppResult.Success(user)
        }

        override suspend fun sendPasswordReset(email: String): AppResult<Unit> {
            passwordResetsSent += email
            return AppResult.Success(Unit)
        }

        override suspend fun deleteAccount(): AppResult<AccountDeletionGatewayResult> {
            val u = current ?: return AppResult.Failure(AppError.Validation("Not signed in."))
            if (requireRecentLoginOnDelete) {
                return AppResult.Success(AccountDeletionGatewayResult.RecentLoginRequired)
            }
            accounts.remove(u.email)
            current = null
            _state.value = CloudAuthState.SignedOut
            return AppResult.Success(AccountDeletionGatewayResult.Deleted)
        }

        override suspend fun reauthenticateAndDeleteAccount(email: String, password: String): AppResult<Unit> {
            val rec = accounts[email] ?: return AppResult.Failure(AppError.Validation("Wrong credentials."))
            if (rec.second != password) return AppResult.Failure(AppError.Validation("Wrong password."))
            accounts.remove(email)
            current = null
            _state.value = CloudAuthState.SignedOut
            return AppResult.Success(Unit)
        }

        override suspend fun signOut(): AppResult<Unit> {
            current = null
            _state.value = CloudAuthState.SignedOut
            return AppResult.Success(Unit)
        }
    }

    private class FakeCloudFirestoreGateway : CloudFirestoreGateway {
        val backupsByUid = linkedMapOf<String, LinkedHashMap<String, EncryptedBackupEnvelope>>()
        val syncDocsByUid = linkedMapOf<String, LinkedHashMap<String, RemoteSyncDocument>>()
        var failBackupReadBack = false
        var failSyncPush = false

        override suspend fun putStagingBackup(uid: String, envelope: EncryptedBackupEnvelope): AppResult<Unit> {
            val map = backupsByUid.getOrPut(uid) { linkedMapOf() }
            map[envelope.backupId] = envelope.copy(status = EncryptedBackupEnvelope.STATUS_STAGING)
            return AppResult.Success(Unit)
        }

        override suspend fun getBackupEnvelope(uid: String, backupId: String): AppResult<EncryptedBackupEnvelope?> {
            if (failBackupReadBack) return AppResult.Failure(AppError.Persistence("Simulated read-back failure"))
            return AppResult.Success(backupsByUid[uid]?.get(backupId))
        }

        override suspend fun promoteBackupToComplete(uid: String, backupId: String): AppResult<Unit> {
            val map = backupsByUid[uid] ?: return AppResult.Failure(AppError.Persistence("Missing backup"))
            val existing = map[backupId] ?: return AppResult.Failure(AppError.Persistence("Missing backup"))
            map[backupId] = existing.copy(status = EncryptedBackupEnvelope.STATUS_COMPLETE)
            return AppResult.Success(Unit)
        }

        override suspend fun listCompleteBackups(uid: String): AppResult<List<EncryptedBackupEnvelope>> {
            val list = backupsByUid[uid]?.values
                ?.filter { it.status == EncryptedBackupEnvelope.STATUS_COMPLETE }
                ?.sortedByDescending { it.createdAtMs }
                .orEmpty()
            return AppResult.Success(list)
        }

        override suspend fun deleteBackup(uid: String, backupId: String): AppResult<Unit> {
            backupsByUid[uid]?.remove(backupId)
            return AppResult.Success(Unit)
        }

        override suspend fun deleteAllBackups(uid: String): AppResult<Unit> {
            backupsByUid[uid]?.clear()
            return AppResult.Success(Unit)
        }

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
            if (failSyncPush) return AppResult.Failure(AppError.Persistence("Offline network"))
            val map = syncDocsByUid.getOrPut(uid) { linkedMapOf() }
            val existing = map[entityKey]
            if (existing != null &&
                existing.version > expectedBaseVersion &&
                (existing.payloadHash != payloadHash || existing.operation != operation)
            ) {
                return AppResult.Success(UpsertSyncOutcome.VersionConflict(existing))
            }
            val nextVersion = maxOf(existing?.version ?: 0L, expectedBaseVersion) + 1L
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
                produceFile = { tmpFolder.newFile("stage8_cloud_prefs.preferences_pb") },
            ),
        )
        fakeAuthGateway = FakeCloudAuthGateway()
        fakeFirestoreGateway = FakeCloudFirestoreGateway()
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
        backupRepo = BackupRepository(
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
            clockProvider = clock,
            goalMilestoneDao = db.goalMilestoneDao(),
            syncOutboxRecorder = outboxRecorder,
        )
        val cryptoManager = BackupCryptoManager(
            object : MasterKeyProvider {
                override val isAvailable: Boolean = false
                override fun wrapKey(rawKeyBytes: ByteArray): Pair<String, String>? = null
                override fun unwrapKey(wrappedKeyB64: String, ivB64: String): ByteArray? = null
            },
        )
        cloudBackupRepo = CloudBackupRepository(
            authRepository = authRepo,
            firestoreGateway = fakeFirestoreGateway,
            backupCryptoManager = cryptoManager,
            backupRepository = backupRepo,
            preferencesRepository = prefsRepo,
            clockProvider = clock,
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
        CloudSyncWorker.testDependenciesProvider = null
        db.close()
    }

    @Test
    fun authSignOutReauthDeleteAndUidSwitchPreserveLocalDataAndIsolateSyncMetadata() = runTest {
        assertTrue(profileRepo.completeOnboarding("Sam", "USD", "classic-lucy") is AppResult.Success)
        assertTrue(
            txnRepo.addTransaction("t1", TransactionKind.INCOME, "50.00", "USD", "cat_salary", "Pay", null, "2026-12-01") is AppResult.Success,
        )

        // Sign up user A, enable consent & sync, sync data
        assertTrue(authRepo.signUp("alpha@lucy.test", "secret-pass-1") is AppResult.Success)
        prefsRepo.acceptCloudConsent(clock.nowEpochMs())
        assertTrue(syncRepo.setCloudSyncEnabled(true) is AppResult.Success)
        val resA = syncRepo.syncNow() as AppResult.Success
        assertTrue(resA.data.pushedCount >= 1)
        assertTrue(db.syncDao().getAllMetadata().isNotEmpty())

        // Password reset
        assertTrue(authRepo.sendPasswordReset("alpha@lucy.test") is AppResult.Success)
        assertEquals(listOf("alpha@lucy.test"), fakeAuthGateway.passwordResetsSent)

        // Sign out clears sync metadata/outbox/conflicts & disables sync, while keeping ALL local Room data!
        assertTrue(authRepo.signOut() is AppResult.Success)
        assertNull(authRepo.currentUser())
        assertTrue(db.syncDao().getAllMetadata().isEmpty())
        assertTrue(db.syncDao().getAllOutbox().isEmpty())
        assertEquals("Sam", db.profileDao().getProfile()?.displayName)
        assertEquals(1, db.transactionDao().getAll().size)

        // Account deletion with RecentLoginRequired + re-authentication still preserves local Room records
        assertTrue(authRepo.signIn("alpha@lucy.test", "secret-pass-1") is AppResult.Success)
        fakeAuthGateway.requireRecentLoginOnDelete = true
        val delReq = authRepo.deleteAccount() as AppResult.Success
        assertEquals(AccountDeletionGatewayResult.RecentLoginRequired, delReq.data)
        assertTrue(authRepo.reauthenticateAndDeleteAccount("alpha@lucy.test", "secret-pass-1") is AppResult.Success)
        assertNull(authRepo.currentUser())
        assertFalse(prefsRepo.preferencesFlow.first().cloudConsentAccepted)
        assertEquals(1, db.transactionDao().getAll().size)
    }

    @Test
    fun encryptedCloudBackupStagingVerifyPromoteRestoreAndFailureSafety() = runTest {
        assertTrue(profileRepo.completeOnboarding("Sam", "USD", "classic-lucy") is AppResult.Success)
        assertTrue(
            txnRepo.addTransaction("t_local", TransactionKind.INCOME, "120.00", "USD", "cat_salary", "Bonus", null, "2026-12-01") is AppResult.Success,
        )
        assertTrue(authRepo.signUp("backup@lucy.test", "account-pass-1") is AppResult.Success)

        // Consent required before creating cloud backup
        val noConsent = cloudBackupRepo.createEncryptedBackup("backup-pass-123")
        assertTrue(noConsent is AppResult.Failure)

        prefsRepo.acceptCloudConsent(clock.nowEpochMs())
        // Verified creation -> promoted to complete
        val created = cloudBackupRepo.createEncryptedBackup("backup-pass-123") as AppResult.Success
        assertEquals(1, created.data.txnCount)
        assertEquals(1, (cloudBackupRepo.listCloudBackups() as AppResult.Success).data.size)

        // Failed staging verification cleans up staging and preserves previous complete backup
        fakeFirestoreGateway.failBackupReadBack = true
        val failedUpload = cloudBackupRepo.createEncryptedBackup("backup-pass-123")
        assertTrue(failedUpload is AppResult.Failure)
        fakeFirestoreGateway.failBackupReadBack = false
        assertEquals(1, (cloudBackupRepo.listCloudBackups() as AppResult.Success).data.size)

        // Mutate local DB, then test wrong passphrase does not touch local DB
        assertTrue(
            txnRepo.addTransaction("t_extra", TransactionKind.EXPENSE, "20.00", "USD", "cat_food", "Lunch", null, "2026-12-01") is AppResult.Success,
        )
        assertEquals(2, db.transactionDao().getAll().size)
        val badRestore = cloudBackupRepo.restoreCloudBackup(created.data.backupId, "wrong-passphrase")
        assertTrue(badRestore is AppResult.Failure)
        assertEquals(2, db.transactionDao().getAll().size)

        // Correct passphrase atomically restores snapshot (back to 1 transaction)
        val okRestore = cloudBackupRepo.restoreCloudBackup(created.data.backupId, "backup-pass-123")
        assertTrue(okRestore is AppResult.Success)
        assertEquals(1, db.transactionDao().getAll().size)
        assertEquals("t_local", db.transactionDao().getAll().first().id)

        // Delete backup
        assertTrue(cloudBackupRepo.deleteCloudBackup(created.data.backupId) is AppResult.Success)
        assertTrue((cloudBackupRepo.listCloudBackups() as AppResult.Success).data.isEmpty())
    }

    @Test
    fun offlineSyncConflictsValidationBackoffAndWorkerExecution() = runTest {
        assertTrue(profileRepo.completeOnboarding("Sam", "USD", "classic-lucy") is AppResult.Success)
        assertTrue(authRepo.signUp("sync@lucy.test", "sync-pass-123") is AppResult.Success)
        prefsRepo.acceptCloudConsent(clock.nowEpochMs())
        assertTrue(syncRepo.setCloudSyncEnabled(true) is AppResult.Success)

        // Initial push clears outbox
        assertTrue(syncRepo.syncNow() is AppResult.Success)
        assertEquals(0, syncRepo.observePendingOutboxCount().first())

        // Create goal locally and simulate offline failure -> outbox retries with backoff
        assertTrue(
            goalRepo.createGoal("g_sync", "Car", null, "100.00", "USD", null, "target", "#10b981") is AppResult.Success,
        )
        assertTrue(syncRepo.observePendingOutboxCount().first() > 0)

        fakeFirestoreGateway.failSyncPush = true
        val failedSync = syncRepo.syncNow() as AppResult.Success
        assertTrue(failedSync.data.failedCount > 0)
        assertTrue(db.syncDao().getAllOutbox().any { it.status == SyncOutboxStatus.FAILED.storageValue && it.attemptCount == 1 })

        // Worker should return retry() when sync fails
        val context = ApplicationProvider.getApplicationContext<Context>()
        CloudSyncWorker.testDependenciesProvider = {
            object : CloudSyncWorkerDependencies {
                override fun preferencesRepository(): UserPreferencesRepository = prefsRepo
                override fun authRepository(): AuthRepository = authRepo
                override fun cloudSyncRepository(): CloudSyncRepository = syncRepo
            }
        }
        nowTick += 60_000L // advance past 30s backoff
        val worker = TestListenableWorkerBuilder<CloudSyncWorker>(context).build()
        assertEquals(ListenableWorker.Result.retry(), worker.doWork())

        // Reconnect online -> worker succeeds & pushes outbox
        fakeFirestoreGateway.failSyncPush = false
        nowTick += 120_000L // advance past 60s backoff
        assertEquals(ListenableWorker.Result.success(), TestListenableWorkerBuilder<CloudSyncWorker>(context).build().doWork())
        assertEquals(0, syncRepo.observePendingOutboxCount().first())

        // Simulate concurrent edit: update local goal, AND simulate remote version 2 edit on server
        assertTrue(goalRepo.updateGoal("g_sync", "Local Car Name", null, "120.00", null, "target", "#10b981") is AppResult.Success)
        val uid = authRepo.currentUser()!!.uid
        val remoteGoal = db.goalDao().getGoal("g_sync")!!.copy(name = "Cloud Car Name")
        val remoteDto = SyncCodec.goalPayload(remoteGoal, nowTick)
        fakeFirestoreGateway.syncDocsByUid[uid]!!["goal:g_sync"] = RemoteSyncDocument(
            entityKey = "goal:g_sync",
            entityType = "goal",
            entityId = "g_sync",
            operation = SyncOperation.UPSERT.storageValue,
            payloadJson = SyncCodec.encodePayload(remoteDto),
            payloadHash = SyncCodec.contentHash(remoteDto),
            version = 99L,
            updatedAtMs = nowTick,
        )

        val conflictSync = syncRepo.syncNow() as AppResult.Success
        assertEquals(1, conflictSync.data.conflictCount)
        val conflicts = syncRepo.observeConflicts().first()
        assertEquals(1, conflicts.size)

        // Resolve conflict by choosing USE_CLOUD -> updates local Room goal & clears conflict + outbox
        assertTrue(syncRepo.resolveConflict(conflicts.first().id, ConflictResolutionChoice.USE_CLOUD) is AppResult.Success)
        assertEquals(0, syncRepo.observeConflicts().first().size)
        assertEquals("Cloud Car Name", db.goalDao().getGoal("g_sync")?.name)

        // Remote negative-balance goal withdrawal rejected cleanly on pull
        val badWithdrawalDto = SyncPayloadDto(
            entityType = SyncEntityType.GOAL_ENTRY.storageKey,
            entityId = "ge_bad",
            operation = SyncOperation.UPSERT.storageValue,
            updatedAtMs = nowTick,
            displayLabel = "Bad withdrawal",
            goalEntry = com.lucy.app.data.backup.BackupGoalEntry(
                id = "ge_bad",
                goalId = "g_sync",
                kind = "withdrawal",
                amountMinor = 999_999L,
                note = "Invalid",
                occurredAtMs = nowTick,
                deletedAtMs = null,
            ),
        )
        fakeFirestoreGateway.syncDocsByUid[uid]!!["goal_entry:ge_bad"] = RemoteSyncDocument(
            entityKey = "goal_entry:ge_bad",
            entityType = SyncEntityType.GOAL_ENTRY.storageKey,
            entityId = "ge_bad",
            operation = SyncOperation.UPSERT.storageValue,
            payloadJson = SyncCodec.encodePayload(badWithdrawalDto),
            payloadHash = SyncCodec.contentHash(badWithdrawalDto),
            version = 1L,
            updatedAtMs = nowTick,
        )
        val badPull = syncRepo.syncNow() as AppResult.Success
        assertEquals(1, badPull.data.failedCount)
        assertNull(db.goalDao().getEntry("ge_bad"))
    }

    @Test
    fun phase10MissionsActionsAndCollectiblesSyncRoundTripAndRejectMalformedRemotePayloads() = runTest {
        assertTrue(profileRepo.completeOnboarding("Sam", "USD", "classic-lucy") is AppResult.Success)
        assertTrue(
            txnRepo.addTransaction(
                "t_p10",
                TransactionKind.EXPENSE,
                "12.00",
                "USD",
                "cat_food",
                "Lunch",
                null,
                "2026-12-01",
            ) is AppResult.Success,
        )
        assertTrue(gamificationRepo.completeConceptLesson("lesson_50_30_20", 1) is AppResult.Success)
        assertTrue(gamificationRepo.claimMissionStep("intro_first_lesson") is AppResult.Success)

        assertTrue(authRepo.signUp("p10sync@lucy.test", "sync-pass-123") is AppResult.Success)
        prefsRepo.acceptCloudConsent(clock.nowEpochMs())
        assertTrue(syncRepo.setCloudSyncEnabled(true) is AppResult.Success)

        val pushRes = syncRepo.syncNow() as AppResult.Success
        assertTrue(pushRes.data.pushedCount > 0)
        val uid = authRepo.currentUser()!!.uid
        val remoteDocs = fakeFirestoreGateway.syncDocsByUid[uid]!!
        assertTrue(remoteDocs.keys.any { it.startsWith("mission_claim:") })
        assertTrue(remoteDocs.keys.any { it.startsWith("gamification_action:") })

        // Simulate remote collectible + valid reward pull alongside malformed Phase 10 remote documents
        val remoteReward = com.lucy.app.data.backup.BackupRewardEvent(
            id = "rew_col_remote",
            kind = "collectible_unlocked",
            xp = 50L,
            coins = 25L,
            sourceType = "collection",
            sourceId = "col_starter_compass",
            localDate = "2026-12-01",
            idempotencyKey = "collectible:col_starter_compass",
            createdAtMs = nowTick,
        )
        val remoteRewardDto = SyncPayloadDto(
            entityType = SyncEntityType.REWARD_EVENT.storageKey,
            entityId = remoteReward.id,
            operation = SyncOperation.UPSERT.storageValue,
            updatedAtMs = nowTick,
            displayLabel = "Remote collectible reward",
            rewardEvent = remoteReward,
        )
        val remoteCollectibleDto = SyncPayloadDto(
            entityType = SyncEntityType.COLLECTIBLE_UNLOCK.storageKey,
            entityId = "col_starter_compass",
            operation = SyncOperation.UPSERT.storageValue,
            updatedAtMs = nowTick,
            displayLabel = "Remote collectible",
            collectibleUnlock = com.lucy.app.data.backup.BackupCollectibleUnlock(
                collectibleId = "col_starter_compass",
                collectionId = "col_starter_essentials",
                sourceType = "collection",
                sourceId = "col_starter_essentials",
                rewardEventId = "rew_col_remote",
                unlockedAtMs = nowTick,
            ),
        )
        remoteDocs["reward_event:rew_col_remote"] = RemoteSyncDocument(
            entityKey = "reward_event:rew_col_remote",
            entityType = SyncEntityType.REWARD_EVENT.storageKey,
            entityId = "rew_col_remote",
            operation = SyncOperation.UPSERT.storageValue,
            payloadJson = SyncCodec.encodePayload(remoteRewardDto),
            payloadHash = SyncCodec.contentHash(remoteRewardDto),
            version = 1L,
            updatedAtMs = nowTick,
        )
        remoteDocs["collectible_unlock:col_starter_compass"] = RemoteSyncDocument(
            entityKey = "collectible_unlock:col_starter_compass",
            entityType = SyncEntityType.COLLECTIBLE_UNLOCK.storageKey,
            entityId = "col_starter_compass",
            operation = SyncOperation.UPSERT.storageValue,
            payloadJson = SyncCodec.encodePayload(remoteCollectibleDto),
            payloadHash = SyncCodec.contentHash(remoteCollectibleDto),
            version = 1L,
            updatedAtMs = nowTick,
        )

        val badMissionDto = SyncPayloadDto(
            entityType = SyncEntityType.MISSION_CLAIM.storageKey,
            entityId = "bad_claim",
            operation = SyncOperation.UPSERT.storageValue,
            updatedAtMs = nowTick,
            displayLabel = "Bad mission claim",
            missionClaim = com.lucy.app.data.backup.BackupMissionClaim(
                claimKey = "bad_claim",
                missionId = "intro_first_entry",
                cadence = "INVALID",
                periodKey = "lifetime",
                stepIndex = 0,
                rewardEventId = "missing_rew",
                claimedAtMs = nowTick,
            ),
        )
        val badActionDto = SyncPayloadDto(
            entityType = SyncEntityType.GAMIFICATION_ACTION.storageKey,
            entityId = "bad_action",
            operation = SyncOperation.UPSERT.storageValue,
            updatedAtMs = nowTick,
            displayLabel = "Bad action",
            gamificationAction = com.lucy.app.data.backup.BackupGamificationAction(
                actionKey = "bad_action",
                actionType = "lesson_completed",
                targetId = "lesson_50_30_20",
                localDate = "2026-12-01",
                weekKey = "bad-week",
                createdAtMs = nowTick,
            ),
        )
        remoteDocs["mission_claim:bad_claim"] = RemoteSyncDocument(
            entityKey = "mission_claim:bad_claim",
            entityType = SyncEntityType.MISSION_CLAIM.storageKey,
            entityId = "bad_claim",
            operation = SyncOperation.UPSERT.storageValue,
            payloadJson = SyncCodec.encodePayload(badMissionDto),
            payloadHash = SyncCodec.contentHash(badMissionDto),
            version = 1L,
            updatedAtMs = nowTick,
        )
        remoteDocs["gamification_action:bad_action"] = RemoteSyncDocument(
            entityKey = "gamification_action:bad_action",
            entityType = SyncEntityType.GAMIFICATION_ACTION.storageKey,
            entityId = "bad_action",
            operation = SyncOperation.UPSERT.storageValue,
            payloadJson = SyncCodec.encodePayload(badActionDto),
            payloadHash = SyncCodec.contentHash(badActionDto),
            version = 1L,
            updatedAtMs = nowTick,
        )

        val pullRes = syncRepo.syncNow() as AppResult.Success
        assertEquals(2, pullRes.data.pulledCount)
        assertEquals(2, pullRes.data.failedCount)
        assertNotNull(db.collectibleUnlockDao().getById("col_starter_compass"))
        assertNull(db.missionClaimDao().getByClaimKey("bad_claim"))
        assertNull(db.gamificationActionDao().getByActionKey("bad_action"))
    }
}
