package com.lucy.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.backup.BackupRepository
import com.lucy.app.data.cloud.AccountTransitionKind
import com.lucy.app.data.cloud.AuthSessionService
import com.lucy.app.data.cloud.CloudAuthState
import com.lucy.app.data.cloud.CloudAuthUser
import com.lucy.app.data.cloud.NoOpCloudSyncScheduler
import com.lucy.app.data.cloud.PendingAccountTransition
import com.lucy.app.data.cloud.RoomSyncOutboxRecorder
import com.lucy.app.data.cloud.SyncEntityType
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.local.RewardEventEntity
import com.lucy.app.data.prefs.UserPreferencesRepository
import com.lucy.app.testutil.FakeGamificationCoreClient
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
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

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ShopRepositoryTest {
    @get:Rule
    val tmpFolder = TemporaryFolder()

    private lateinit var db: AppDatabase
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var authService: MutableFakeAuthSessionService
    private lateinit var coreClient: FakeGamificationCoreClient
    private lateinit var shopRepo: ShopRepository

    private var nowMs = 1_764_676_800_000L
    private val fixedClock = object : ClockProvider {
        override fun nowEpochMs(): Long = nowMs
        override fun todayIsoLocalDate(): String = "2026-12-02"
        override fun timezoneId(): String = "UTC"
        override fun currentHourOfDay(): Int = 11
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
                produceFile = { tmpFolder.newFile("shop_repo_prefs.preferences_pb") },
            ),
        )
        authService = MutableFakeAuthSessionService()
        coreClient = FakeGamificationCoreClient()
        shopRepo = ShopRepository(
            db = db,
            shopInventoryDao = db.shopInventoryDao(),
            rewardLedgerDao = db.rewardLedgerDao(),
            lucyCoreClient = coreClient,
            clockProvider = fixedClock,
            authSessionService = authService,
            syncOutboxRecorder = RoomSyncOutboxRecorder(
                syncDao = db.syncDao(),
                preferencesRepository = prefsRepo,
                syncScheduler = NoOpCloudSyncScheduler,
                clockProvider = fixedClock,
            ),
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun creditCoins(id: String, coins: Long, key: String) {
        db.rewardLedgerDao().insertRewardEvent(
            RewardEventEntity(
                id = id,
                kind = "daily_claim",
                xp = 10L,
                coins = coins,
                sourceType = "daily_claim",
                sourceId = key,
                localDate = "2026-12-02",
                idempotencyKey = key,
                createdAtMs = nowMs++,
            ),
        )
    }

    @Test
    fun ledgerBalanceAndSummaryStayConsistentAcrossEarnAndSpend() = runTest {
        creditCoins("ev-1", 100L, "onboarding:starting_bonus")
        creditCoins("ev-2", 60L, "achievement:goal_getter")

        val beforeSummary = (shopRepo.getCoinBalanceSummary() as AppResult.Success).data
        assertEquals(160L, beforeSummary.earnedCoins)
        assertEquals(0L, beforeSummary.spentCoins)
        assertEquals(160L, beforeSummary.availableBalance)

        val purchaseRes = shopRepo.purchaseItem("acc_coin_medallion")
        assertTrue(purchaseRes is AppResult.Success)
        val outcome = (purchaseRes as AppResult.Success).data
        assertEquals(80L, outcome.balanceAfter)
        assertEquals("acc_coin_medallion", outcome.inventoryEntry.itemId)
        assertEquals(80L, outcome.inventoryEntry.priceCoins)

        // Earned total stays intact while spent increases and available decreases atomically
        val afterSummary = (shopRepo.observeCoinBalanceSummary().first() as AppResult.Success).data
        assertEquals(160L, afterSummary.earnedCoins)
        assertEquals(80L, afterSummary.spentCoins)
        assertEquals(80L, afterSummary.availableBalance)
        assertEquals(setOf("acc_coin_medallion"), shopRepo.observeOwnedItemIds().first())

        val events = db.rewardLedgerDao().getAllEvents()
        val debit = events.single { it.kind == "shop_purchase" }
        assertEquals(-80L, debit.coins)
        assertEquals(0L, debit.xp)
        assertEquals("shop_item", debit.sourceType)
        assertEquals("acc_coin_medallion", debit.sourceId)
        assertEquals("shop_purchase:acc_coin_medallion", debit.idempotencyKey)
        assertEquals(debit.id, outcome.inventoryEntry.rewardEventId)
    }

    @Test
    fun duplicatePurchaseAndRetriesNeverChargeTwice() = runTest {
        creditCoins("ev-1", 200L, "onboarding:starting_bonus")

        val first = shopRepo.purchaseItem("hair_chestnut_bob")
        assertTrue(first is AppResult.Success)

        val second = shopRepo.purchaseItem("hair_chestnut_bob")
        assertTrue(second is AppResult.Failure)
        val error = (second as AppResult.Failure).error
        assertTrue(error is AppError.FinancialRule)
        assertTrue(error.userMessage.contains("already own", ignoreCase = true))

        val summary = (shopRepo.getCoinBalanceSummary() as AppResult.Success).data
        assertEquals(120L, summary.availableBalance)
        assertEquals(80L, summary.spentCoins)
        assertEquals(1, db.shopInventoryDao().getAll().size)
        assertEquals(1, db.rewardLedgerDao().getAllEvents().count { it.kind == "shop_purchase" })
    }

    @Test
    fun concurrentDoubleTapPurchasesOnlyChargeOnce() = runTest {
        creditCoins("ev-1", 200L, "onboarding:starting_bonus")

        val results = coroutineScope {
            listOf(
                async { shopRepo.purchaseItem("hat_artist_beret") },
                async { shopRepo.purchaseItem("hat_artist_beret") },
            ).awaitAll()
        }

        assertEquals(1, results.count { it is AppResult.Success })
        assertEquals(1, results.count { it is AppResult.Failure })

        val summary = (shopRepo.getCoinBalanceSummary() as AppResult.Success).data
        assertEquals(80L, summary.availableBalance)
        assertEquals(120L, summary.spentCoins)
        assertEquals(1, db.shopInventoryDao().getAll().size)
        assertEquals(1, db.rewardLedgerDao().getAllEvents().count { it.kind == "shop_purchase" })
    }

    @Test
    fun insufficientBalanceAndInvalidItemsLeaveLedgerAndInventoryUnchanged() = runTest {
        creditCoins("ev-1", 50L, "daily_claim:2026-12-01")

        val insufficient = shopRepo.purchaseItem("hair_chestnut_bob") // 80 coins
        assertTrue(insufficient is AppResult.Failure)
        val err = (insufficient as AppResult.Failure).error
        assertTrue(err is AppError.FinancialRule)
        assertTrue(err.userMessage.contains("Not enough Lucy coins", ignoreCase = true))

        val unknown = shopRepo.purchaseItem("does_not_exist")
        assertTrue(unknown is AppResult.Failure)
        assertTrue((unknown as AppResult.Failure).error is AppError.Validation)

        val progressionOnly = shopRepo.purchaseItem("hat_wizard_hat")
        assertTrue(progressionOnly is AppResult.Failure)
        assertTrue((progressionOnly as AppResult.Failure).error is AppError.Validation)

        val summary = (shopRepo.getCoinBalanceSummary() as AppResult.Success).data
        assertEquals(50L, summary.availableBalance)
        assertEquals(0L, summary.spentCoins)
        assertTrue(db.shopInventoryDao().getAll().isEmpty())
        assertEquals(1, db.rewardLedgerDao().getAllEvents().size)
    }

    @Test
    fun pendingAccountTransitionBlocksPurchaseUntilResolved() = runTest {
        creditCoins("ev-1", 200L, "onboarding:starting_bonus")
        authService.pendingAccountTransition.value = PendingAccountTransition(
            kind = AccountTransitionKind.GUEST_DATA_ON_EXISTING_ACCOUNT_SIGN_IN,
            targetUid = "uid_alice",
            targetEmail = "alice@lucy.test",
            previousOwnerUid = null,
            localTransactionCount = 0,
            localGoalCount = 0,
            isNewAccount = false,
        )

        val blocked = shopRepo.purchaseItem("hair_chestnut_bob")
        assertTrue(blocked is AppResult.Failure)
        assertTrue((blocked as AppResult.Failure).error is AppError.FinancialRule)
        assertTrue(db.shopInventoryDao().getAll().isEmpty())
        assertEquals(200L, (shopRepo.getCoinBalanceSummary() as AppResult.Success).data.availableBalance)
    }

    @Test
    fun syncOutboxAndBackupRoundTripHandleShopInventoryAtomicallyAndRejectTampering() = runTest {
        prefsRepo.setLastCloudAccountSession("uid_alice", "alice@lucy.test")
        prefsRepo.acceptCloudConsent(nowMs)
        prefsRepo.setCloudSyncEnabled(true)
        creditCoins("ev-1", 300L, "onboarding:starting_bonus")

        val purchased = shopRepo.purchaseItem("hat_bunny_ears") // 180 coins
        assertTrue(purchased is AppResult.Success)

        val outbox = db.syncDao().getAllOutbox()
        assertTrue(outbox.any { it.entityType == SyncEntityType.REWARD_EVENT.storageKey })
        val shopOutbox = outbox.firstOrNull { it.entityType == SyncEntityType.SHOP_INVENTORY.storageKey }
        assertNotNull(shopOutbox)
        assertEquals("hat_bunny_ears", shopOutbox!!.entityId)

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
            shopInventoryDao = db.shopInventoryDao(),
            preferencesRepository = prefsRepo,
            lucyCoreClient = coreClient,
            clockProvider = fixedClock,
        )

        val exportedJson = (backupRepo.exportBackupJson() as AppResult.Success).data
        assertTrue(exportedJson.contains("hat_bunny_ears"))

        // Clear local database cleanly, then restore from backup and verify inventory & balance return
        db.shopInventoryDao().deleteAll()
        db.rewardLedgerDao().deleteAll()
        assertTrue(db.shopInventoryDao().getAll().isEmpty())

        val imported = backupRepo.importBackupJson(exportedJson)
        assertTrue(imported is AppResult.Success)
        assertEquals(setOf("hat_bunny_ears"), shopRepo.observeOwnedItemIds().first())
        assertEquals(120L, (shopRepo.getCoinBalanceSummary() as AppResult.Success).data.availableBalance)

        // Tampered backup with mismatched price must fail validation without mutating local state
        val tampered = exportedJson.replace("\"price_coins\": 180", "\"price_coins\": 10")
        assertFalse(exportedJson == tampered)
        val tamperedResult = backupRepo.inspectBackupJson(tampered)
        assertTrue(tamperedResult is AppResult.Failure)
        assertFalse((tamperedResult as AppResult.Failure).error.userMessage.isBlank())
    }

    private class MutableFakeAuthSessionService : AuthSessionService {
        override val authState: StateFlow<CloudAuthState> = MutableStateFlow(CloudAuthState.SignedOut)
        override val pendingAccountTransition = MutableStateFlow<PendingAccountTransition?>(null)
        override fun currentUser(): CloudAuthUser? = null
        override suspend fun signIn(email: String, password: String): AppResult<CloudAuthUser> =
            AppResult.Failure(AppError.Unexpected("unused"))
        override suspend fun signUp(email: String, password: String): AppResult<CloudAuthUser> =
            AppResult.Failure(AppError.Unexpected("unused"))
        override suspend fun signInWithGoogleIdToken(idToken: String): AppResult<CloudAuthUser> =
            AppResult.Failure(AppError.Unexpected("unused"))
        override suspend fun sendPasswordReset(email: String): AppResult<Unit> = AppResult.Success(Unit)
        override suspend fun signOut(): AppResult<Unit> = AppResult.Success(Unit)
        override suspend fun confirmKeepLocalDataForSignedInAccount(): AppResult<Unit> = AppResult.Success(Unit)
        override suspend fun confirmSwitchToCleanAccountLedger(): AppResult<Unit> = AppResult.Success(Unit)
        override suspend fun cancelAccountSwitchAndSignOut(): AppResult<Unit> = AppResult.Success(Unit)
    }
}
