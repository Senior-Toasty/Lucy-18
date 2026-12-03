package com.lucy.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.cloud.AccountDeletionGatewayResult
import com.lucy.app.data.cloud.AuthRepository
import com.lucy.app.data.cloud.CloudAuthGateway
import com.lucy.app.data.cloud.CloudAuthState
import com.lucy.app.data.cloud.CloudAuthUser
import com.lucy.app.data.cloud.CloudFirestoreGateway
import com.lucy.app.data.cloud.CloudSyncRepository
import com.lucy.app.data.cloud.EncryptedBackupEnvelope
import com.lucy.app.data.cloud.NoOpCloudSyncScheduler
import com.lucy.app.data.cloud.RemoteSyncDocument
import com.lucy.app.data.cloud.RoomSyncOutboxRecorder
import com.lucy.app.data.cloud.SyncCodec
import com.lucy.app.data.cloud.SyncEntityType
import com.lucy.app.data.cloud.SyncOperation
import com.lucy.app.data.cloud.UpsertSyncOutcome
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.prefs.UserPreferencesRepository
import com.lucy.app.testutil.FakeGamificationCoreClient
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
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
import uniffi.lucy_core.TransactionKind

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GoalDeleteAndSyncTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private lateinit var db: AppDatabase
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var fakeAuthGateway: FakeAuthGateway
    private lateinit var fakeFirestoreGateway: FakeFirestoreGateway
    private lateinit var authRepo: AuthRepository
    private lateinit var syncRepo: CloudSyncRepository
    private lateinit var outboxRecorder: RoomSyncOutboxRecorder
    private lateinit var gamificationRepo: GamificationRepository
    private lateinit var profileRepo: ProfileRepository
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

    private class FakeAuthGateway : CloudAuthGateway {
        private var current: CloudAuthUser? = null
        private val _state = MutableStateFlow<CloudAuthState>(CloudAuthState.SignedOut)

        override val authStateFlow: Flow<CloudAuthState> = _state
        override fun currentUser(): CloudAuthUser? = current

        override suspend fun signUp(email: String, password: String): AppResult<CloudAuthUser> =
            signIn(email, password)

        override suspend fun signIn(email: String, password: String): AppResult<CloudAuthUser> {
            val uid = "uid_${email.substringBefore('@')}"
            val user = CloudAuthUser(uid, email)
            current = user
            _state.value = CloudAuthState.SignedIn(user)
            return AppResult.Success(user)
        }

        override suspend fun sendPasswordReset(email: String): AppResult<Unit> = AppResult.Success(Unit)

        override suspend fun deleteAccount(): AppResult<AccountDeletionGatewayResult> =
            AppResult.Success(AccountDeletionGatewayResult.Deleted)

        override suspend fun reauthenticateAndDeleteAccount(email: String, password: String): AppResult<Unit> =
            AppResult.Success(Unit)

        override suspend fun signOut(): AppResult<Unit> {
            current = null
            _state.value = CloudAuthState.SignedOut
            return AppResult.Success(Unit)
        }
    }

    private class FakeFirestoreGateway : CloudFirestoreGateway {
        val syncDocsByUid = linkedMapOf<String, LinkedHashMap<String, RemoteSyncDocument>>()

        override suspend fun putStagingBackup(uid: String, envelope: EncryptedBackupEnvelope): AppResult<Unit> =
            AppResult.Success(Unit)

        override suspend fun getBackupEnvelope(uid: String, backupId: String): AppResult<EncryptedBackupEnvelope?> =
            AppResult.Success(null)

        override suspend fun promoteBackupToComplete(uid: String, backupId: String): AppResult<Unit> =
            AppResult.Success(Unit)

        override suspend fun listCompleteBackups(uid: String): AppResult<List<EncryptedBackupEnvelope>> =
            AppResult.Success(emptyList())

        override suspend fun deleteBackup(uid: String, backupId: String): AppResult<Unit> =
            AppResult.Success(Unit)

        override suspend fun deleteAllBackups(uid: String): AppResult<Unit> =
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
            val existing = map[entityKey]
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
                produceFile = { tmpFolder.newFile("goal_delete_sync_prefs.preferences_pb") },
            ),
        )
        fakeAuthGateway = FakeAuthGateway()
        fakeFirestoreGateway = FakeFirestoreGateway()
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
    fun deleteGoalRemovesGoalEntriesAndMilestonesWhilePreservingTransactionsRewardsAndSyncTombstones() = runTest {
        assertTrue(profileRepo.completeOnboarding("Sam", "USD", "classic-lucy") is AppResult.Success)
        assertTrue(
            txnRepo.addTransaction("t1", TransactionKind.INCOME, "500.00", "USD", "cat_salary", "Pay", null, "2026-12-01") is AppResult.Success,
        )
        assertTrue(
            goalRepo.createGoal("g_del", "Emergency", "Safety", "100.00", "USD", "2026-12-20", "target", "#3b82f6") is AppResult.Success,
        )
        assertTrue(goalRepo.contributeToGoal("g_del", "e1", "60.00", "First save") is AppResult.Success)
        assertTrue(
            goalRepo.createGoal("g_keep", "Laptop", null, "200.00", "USD", "2026-12-30", "laptop", "#10b981") is AppResult.Success,
        )

        val totalXpBefore = db.rewardLedgerDao().getTotalXp()
        val totalCoinsBefore = db.rewardLedgerDao().getTotalCoins()
        assertTrue(totalXpBefore > 0L)
        assertTrue(totalCoinsBefore > 0L)

        // Sign in, confirm keeping local data for account, and enable sync so outbox records delete tombstones
        assertTrue(authRepo.signIn("alice@lucy.test", "pass-123") is AppResult.Success)
        assertTrue(authRepo.confirmKeepLocalDataForSignedInAccount() is AppResult.Success)
        prefsRepo.acceptCloudConsent(clock.nowEpochMs())
        assertTrue(syncRepo.setCloudSyncEnabled(true) is AppResult.Success)
        assertTrue(syncRepo.syncNow() is AppResult.Success)

        // Delete g_del atomically
        val delRes = goalRepo.deleteGoal("g_del")
        assertTrue(delRes is AppResult.Success)

        // g_del, its entries, and its milestones are completely deleted despite ForeignKey.RESTRICT
        assertNull(db.goalDao().getGoal("g_del"))
        assertTrue(db.goalDao().getEntriesForGoal("g_del").isEmpty())
        assertTrue(db.goalMilestoneDao().getForGoal("g_del").isEmpty())

        // Other goal, transactions, and historical XP/coins remain untouched
        assertEquals("Laptop", db.goalDao().getGoal("g_keep")?.name)
        assertEquals(1, db.transactionDao().getAll().size)
        assertEquals(totalXpBefore, db.rewardLedgerDao().getTotalXp())
        assertEquals(totalCoinsBefore, db.rewardLedgerDao().getTotalCoins())

        // Outbox contains DELETE tombstones for goal, entry, and milestones before sync
        val outbox = db.syncDao().getAllOutbox()
        assertTrue(outbox.any { it.entityType == SyncEntityType.GOAL.storageKey && it.entityId == "g_del" && it.operation == SyncOperation.DELETE.storageValue })
        assertTrue(outbox.any { it.entityType == SyncEntityType.GOAL_ENTRY.storageKey && it.entityId == "e1" && it.operation == SyncOperation.DELETE.storageValue })
        assertTrue(outbox.any { it.entityType == SyncEntityType.GOAL_MILESTONE.storageKey && it.entityId == "g_del" && it.operation == SyncOperation.DELETE.storageValue || (it.entityType == SyncEntityType.GOAL_MILESTONE.storageKey && it.operation == SyncOperation.DELETE.storageValue) })

        // Pushing tombstones removes g_del remotely; deleting missing goal fails cleanly
        assertTrue(syncRepo.syncNow() is AppResult.Success)
        val missingRes = goalRepo.deleteGoal("g_del")
        assertTrue(missingRes is AppResult.Failure)
    }

    @Test
    fun syncPullsRemoteGoalDeleteWithoutForeignKeyFailureAndPreservesAccountIsolation() = runTest {
        assertTrue(profileRepo.completeOnboarding("Alice", "USD", "classic-lucy") is AppResult.Success)
        assertTrue(authRepo.signIn("alice@lucy.test", "pass-123") is AppResult.Success)
        assertTrue(authRepo.confirmKeepLocalDataForSignedInAccount() is AppResult.Success)
        prefsRepo.acceptCloudConsent(clock.nowEpochMs())
        assertTrue(syncRepo.setCloudSyncEnabled(true) is AppResult.Success)

        assertTrue(
            goalRepo.createGoal("g_remote", "Trip", null, "300.00", "USD", "2026-12-28", "flight", "#8b5cf6") is AppResult.Success,
        )
        assertTrue(goalRepo.contributeToGoal("g_remote", "e_r1", "100.00", "Seed") is AppResult.Success)
        assertTrue(syncRepo.syncNow() is AppResult.Success)

        // Simulate remote DELETE tombstone for g_remote from another device
        val uid = authRepo.currentUser()!!.uid
        val docs = fakeFirestoreGateway.syncDocsByUid[uid]!!
        val goalDoc = docs["goal:g_remote"]!!
        val deleteTs = clock.nowEpochMs()
        val deleteDto = SyncCodec.deletePayload(SyncEntityType.GOAL, "g_remote", "Goal: Trip", deleteTs)
        docs["goal:g_remote"] = goalDoc.copy(
            operation = SyncOperation.DELETE.storageValue,
            payloadJson = SyncCodec.encodePayload(deleteDto),
            payloadHash = SyncCodec.contentHash(deleteDto),
            version = goalDoc.version + 1L,
            updatedAtMs = deleteTs,
        )

        val pullRes = syncRepo.syncNow()
        assertTrue(pullRes is AppResult.Success)
        assertNull(db.goalDao().getGoal("g_remote"))
        assertTrue(db.goalDao().getEntriesForGoal("g_remote").isEmpty())
        assertTrue(db.goalMilestoneDao().getForGoal("g_remote").isEmpty())

        // Sign out and verify clean local-guest isolation on account switch
        assertTrue(authRepo.signOut() is AppResult.Success)
        assertTrue(
            goalRepo.createGoal("g_guest", "Guest Save", null, "50.00", "USD", null, "target", "#3b82f6") is AppResult.Success,
        )
        assertTrue(authRepo.signIn("bob@lucy.test", "pass-123") is AppResult.Success)
        assertTrue(authRepo.confirmSwitchToCleanAccountLedger() is AppResult.Success)
        assertNull(db.goalDao().getGoal("g_guest"))
        assertFalse(db.goalDao().getGoals().any { it.id == "g_remote" })
    }
}
