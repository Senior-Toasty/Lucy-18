package com.lucy.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.local.RewardEventEntity
import com.lucy.app.data.prefs.UserPreferencesRepository
import com.lucy.app.testutil.FakeGamificationCoreClient
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class GamificationRepositoryTest {
    @get:Rule
    val tmpFolder = TemporaryFolder()

    private lateinit var db: AppDatabase
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var gamificationRepo: GamificationRepository
    private lateinit var profileRepo: ProfileRepository
    private lateinit var transactionRepo: TransactionRepository
    private lateinit var goalRepo: GoalRepository

    private var fakeEpochMs = 1_700_000_000_000L
    private var fakeTodayIso = "2026-11-01"
    private var fakeHour = 14

    private val mutableClock = object : ClockProvider {
        override fun nowEpochMs(): Long = ++fakeEpochMs
        override fun todayIsoLocalDate(): String = fakeTodayIso
        override fun timezoneId(): String = "UTC"
        override fun currentHourOfDay(): Int = fakeHour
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
                produceFile = { tmpFolder.newFile("gamification_repo_prefs.preferences_pb") },
            ),
        )
        val client = FakeGamificationCoreClient()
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
            clockProvider = mutableClock,
        )
        profileRepo = ProfileRepository(
            db = db,
            profileDao = db.profileDao(),
            preferencesRepository = prefsRepo,
            gamificationRepository = gamificationRepo,
            lucyCoreClient = client,
            clockProvider = mutableClock,
        )
        transactionRepo = TransactionRepository(
            db = db,
            transactionDao = db.transactionDao(),
            categoryDao = db.categoryDao(),
            gamificationRepository = gamificationRepo,
            lucyCoreClient = client,
            clockProvider = mutableClock,
        )
        goalRepo = GoalRepository(
            db = db,
            goalDao = db.goalDao(),
            gamificationRepository = gamificationRepo,
            lucyCoreClient = client,
            clockProvider = mutableClock,
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun onboardingBonusIsIdempotentAndGrants100CoinsOnce() = runTest {
        assertTrue(profileRepo.completeOnboarding("Sam", "USD", "classic-lucy") is AppResult.Success)
        assertEquals(100L, db.rewardLedgerDao().getTotalCoins())
        assertEquals(0L, db.rewardLedgerDao().getTotalXp())

        // Re-running onboarding or calling recordOnboardingBonusInTx again does not duplicate bonus
        db.withTransaction {
            gamificationRepo.recordOnboardingBonusInTx("2026-11-01", 1_700_000_000_100L)
        }
        assertEquals(100L, db.rewardLedgerDao().getTotalCoins())
    }

    @Test
    fun transactionXpCapsAt50PerDayWithoutBlockingSaveOrClawingBackOnEditDelete() = runTest {
        db.categoryDao().observeAll().first()
        profileRepo.completeOnboarding("Sam", "USD", "classic-lucy")

        // 6 transactions on same local_date: first_step badge unlocks (+25 XP, +10c) on txn 1,
        // transaction XP = 10 + 10 + 10 + 10 + 10 + 0 = 50 XP total from source "txn".
        for (i in 1..6) {
            val res = transactionRepo.addTransaction(
                id = "t-$i",
                kind = TransactionKind.INCOME,
                amountInput = "10.00",
                currency = "USD",
                categoryId = "cat_salary",
                description = "Entry $i",
                notes = null,
                localDate = fakeTodayIso,
            )
            assertTrue("txn $i saved", res is AppResult.Success)
        }

        assertEquals(6, db.transactionDao().getCount().toInt())
        assertEquals(50L, db.rewardLedgerDao().getXpEarnedOnDateBySource(fakeTodayIso, GamificationRepository.SOURCE_TXN))
        // 50 txn XP + Stage 10 earned badges (first_step 25, five_entries 35, first_paycheck 30,
        // five_incomes 65, first_categorized 25, afternoon_focus 75) = 305 XP;
        // Coins: 100 onboarding + (10 + 15 + 15 + 30 + 10 + 35) = 215 coins.
        assertEquals(305L, db.rewardLedgerDao().getTotalXp())
        assertEquals(215L, db.rewardLedgerDao().getTotalCoins())

        // Editing and deleting a transaction does not claw back XP
        assertTrue(
            transactionRepo.updateTransaction(
                id = "t-1",
                kind = TransactionKind.INCOME,
                amountInput = "20.00",
                currency = "USD",
                categoryId = "cat_salary",
                description = "Edited",
                notes = null,
                localDate = fakeTodayIso,
            ) is AppResult.Success,
        )
        assertTrue(transactionRepo.deleteTransaction("t-1") is AppResult.Success)
        assertEquals(305L, db.rewardLedgerDao().getTotalXp())
    }

    @Test
    fun goalContributionMinimumDailyCapAndOneTimeCompletionBonus() = runTest {
        profileRepo.completeOnboarding("Sam", "USD", "classic-lucy")
        assertTrue(
            goalRepo.createGoal("g1", "Bike", null, "100.00", "USD", null, "target", "#f59e0b")
                is AppResult.Success,
        )
        // goal_getter badge (+50 XP, +25c)
        assertEquals(50L, db.rewardLedgerDao().getTotalXp())

        // Below 1.00 USD -> 0 XP, triggers deposit_spark (+30 XP, +15c)
        assertTrue(goalRepo.contributeToGoal("g1", "e-small", "0.50", null) is AppResult.Success)
        assertEquals(0L, db.rewardLedgerDao().getXpEarnedOnDateBySource(fakeTodayIso, GamificationRepository.SOURCE_GOAL_CONTRIB))

        // 4 contributions of 5.00 USD -> capped at 45 XP (15 + 15 + 15 + 0), triggers steady_feeder (+60 XP, +30c)
        for (i in 1..4) {
            assertTrue(goalRepo.contributeToGoal("g1", "e-$i", "5.00", null) is AppResult.Success)
        }
        assertEquals(45L, db.rewardLedgerDao().getXpEarnedOnDateBySource(fakeTodayIso, GamificationRepository.SOURCE_GOAL_CONTRIB))

        // Complete goal (target 100.00, balance currently 20.50 -> contribute 79.50)
        assertTrue(goalRepo.contributeToGoal("g1", "e-complete", "79.50", null) is AppResult.Success)
        assertTrue(db.goalDao().getGoal("g1")!!.rewardGranted)

        // Check XP & coins so far:
        // Previous 1015 XP + 235 milestone XP (25/50/75/100%) = 1250 XP (reaches Level 3);
        // Previous 440 coins + 115 milestone coins + 20 level-up coins (Lv2 +10, Lv3 +10) = 575 coins!
        val xpAfterComplete = db.rewardLedgerDao().getTotalXp()
        val coinsAfterComplete = db.rewardLedgerDao().getTotalCoins()
        assertEquals(1250L, xpAfterComplete)
        assertEquals(575L, coinsAfterComplete)
        val levelUps = gamificationRepo.celebrationQueue.value.filterIsInstance<GamificationCelebration.LevelUp>()
        assertTrue(levelUps.isNotEmpty())
        assertTrue(levelUps.sumOf { it.coinsAwarded } > 0L)

        // Withdraw 10.00 (0 XP), then re-complete next day -> MUST NOT award goal_completed or milestones again!
        fakeTodayIso = "2026-11-02"
        assertTrue(goalRepo.withdrawFromGoal("g1", "w-1", "10.00", "Temp") is AppResult.Success)
        assertTrue(goalRepo.contributeToGoal("g1", "e-recomplete", "10.00", "Back to 100") is AppResult.Success)

        // Only normal +15 XP contribution granted, NOT +500 XP / +100 coins or milestone duplicates
        assertEquals(xpAfterComplete + 15L, db.rewardLedgerDao().getTotalXp())
        assertEquals(coinsAfterComplete, db.rewardLedgerDao().getTotalCoins())

        // Micro-goal ($5.00 < $10.00 minimum) never grants milestone coins/XP or 500 XP completion jackpot
        assertTrue(
            goalRepo.createGoal("g-micro", "Tiny Coffee", null, "5.00", "USD", null, "target", "#f59e0b")
                is AppResult.Success,
        )
        assertTrue(goalRepo.contributeToGoal("g-micro", "e-micro", "5.00", null) is AppResult.Success)
        val events = db.rewardLedgerDao().getAllEvents()
        assertFalse(events.any { it.kind == "goal_completed" && it.sourceId == "g-micro" })
        assertTrue(events.filter { it.kind == "goal_milestone" && it.sourceId.startsWith("g-micro:") }.all { it.xp == 0L && it.coins == 0L })
        val microContrib = events.single { it.kind == "goal_contribution" && it.sourceId == "e-micro" }
        assertEquals(15L, microContrib.xp)
        assertEquals(0L, microContrib.coins)
    }

    @Test
    fun dailyStreakFreezeRecoveryRefillAndDoubleClaimPrevention() = runTest {
        fakeTodayIso = "2026-11-01"
        val d1 = gamificationRepo.claimDailyReward()
        assertTrue(d1 is AppResult.Success)
        assertEquals(1u, (d1 as AppResult.Success).data.plan.newStreakDay)
        assertEquals(10L, d1.data.plan.baseCoins)
        assertEquals(25L, d1.data.plan.baseXp)

        // Same-day duplicate blocked cleanly
        val dup = gamificationRepo.claimDailyReward()
        assertTrue(dup is AppResult.Failure && dup.error is AppError.FinancialRule)

        // Skip 2026-11-02, claim on 2026-11-03 -> Freeze consumed, streak continues to Day 2, refills 2026-11-10
        fakeTodayIso = "2026-11-03"
        val d2 = gamificationRepo.claimDailyReward() as AppResult.Success
        assertTrue(d2.data.plan.consumedFreeze)
        assertEquals(2u, d2.data.plan.newStreakDay)
        assertFalse(d2.data.plan.updatedState.freezeAvailable)
        assertEquals("2026-11-10", d2.data.plan.updatedState.freezeRefilledOn)

        // Advance day-by-day through Nov 10 -> freeze automatically refills
        val dates = listOf("2026-11-04", "2026-11-05", "2026-11-06", "2026-11-07", "2026-11-08", "2026-11-09", "2026-11-10")
        var lastOutcome: DailyClaimOutcome? = null
        for (date in dates) {
            fakeTodayIso = date
            lastOutcome = (gamificationRepo.claimDailyReward() as AppResult.Success).data
        }
        assertEquals(9u, lastOutcome!!.plan.newStreakDay)
        assertTrue(lastOutcome.plan.updatedState.freezeAvailable)
        assertEquals(null, lastOutcome.plan.updatedState.freezeRefilledOn)
    }

    @Test
    fun secretBadgesUnlockOnExactTriggersAndAreNeverDoubleGranted() = runTest {
        db.categoryDao().observeAll().first()
        profileRepo.completeOnboarding("Sam", "USD", "classic-lucy")

        // 06:00 AM triggers early_bird
        fakeHour = 6
        assertTrue(
            transactionRepo.addTransaction(
                id = "t-morning",
                kind = TransactionKind.EXPENSE,
                amountInput = "10000.00",
                currency = "USD",
                categoryId = "cat_food",
                description = "Big morning purchase",
                notes = null,
                localDate = "2026-11-01",
            ) is AppResult.Success,
        )

        // 02:00 AM with income turning net >= 0 triggers night_owl + comeback_kid
        fakeHour = 2
        assertTrue(
            transactionRepo.addTransaction(
                id = "t-night-recover",
                kind = TransactionKind.INCOME,
                amountInput = "10000.00",
                currency = "USD",
                categoryId = "cat_salary",
                description = "Night recovery",
                notes = null,
                localDate = "2026-11-01",
            ) is AppResult.Success,
        )

        val unlocked = db.achievementDao().getUnlockedCodes().toSet()
        assertTrue("first_step" in unlocked)
        assertTrue("early_bird" in unlocked)
        assertTrue("big_spender" in unlocked)
        assertTrue("night_owl" in unlocked)
        assertTrue("comeback_kid" in unlocked)

        // Seed manual coin spend row to confirm coinsSpent query compatibility
        db.rewardLedgerDao().insertRewardEvent(
            RewardEventEntity(
                id = "spend-1",
                kind = "shop_purchase",
                xp = 0L,
                coins = -25L,
                sourceType = "shop",
                sourceId = "theme",
                localDate = "2026-11-01",
                idempotencyKey = "shop:spend-1",
                createdAtMs = 999L,
            ),
        )
        assertEquals(25L, gamificationRepo.observeCoinsSpent().first())
    }
}
