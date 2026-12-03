package com.lucy.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.prefs.UserPreferencesRepository
import com.lucy.app.testutil.FakeGamificationCoreClient
import com.lucy.app.ui.mascot.MascotCatalog
import com.lucy.app.ui.mascot.MascotProgressionContext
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
class MissionAndCollectionRepositoryTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private lateinit var db: AppDatabase
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var gamificationRepo: GamificationRepository
    private lateinit var profileRepo: ProfileRepository
    private lateinit var transactionRepo: TransactionRepository
    private lateinit var goalRepo: GoalRepository

    private var fakeEpochMs = 1_764_590_400_000L
    private var fakeTodayIso = "2026-11-30"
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
                produceFile = { tmpFolder.newFile("mission_collection_prefs.preferences_pb") },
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
            goalMilestoneDao = db.goalMilestoneDao(),
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun organizedTransactionsAdvanceDailyAndChallengeMissionsIdempotently() = runTest {
        db.categoryDao().observeAll().first()
        profileRepo.completeOnboarding("Sam", "USD", "classic-lucy")

        assertTrue(
            transactionRepo.addTransaction(
                id = "txn-org-1",
                kind = TransactionKind.EXPENSE,
                amountInput = "12.00",
                currency = "USD",
                categoryId = "cat_food",
                description = "Lunch",
                notes = null,
                localDate = fakeTodayIso,
            ) is AppResult.Success,
        )
        assertTrue(
            transactionRepo.addTransaction(
                id = "txn-unorg-2",
                kind = TransactionKind.EXPENSE,
                amountInput = "8.00",
                currency = "USD",
                categoryId = "cat_other",
                description = "Misc",
                notes = null,
                localDate = fakeTodayIso,
            ) is AppResult.Success,
        )

        val midStatuses = gamificationRepo.observeMissionStatuses().first()
        assertEquals(1uL, midStatuses.first { it.id == "daily_organize_txns" }.currentValue)
        assertFalse(midStatuses.first { it.id == "daily_organize_txns" }.isClaimable)

        // Categorizing the second transaction advances daily_organize_txns cleanly without duplicate actions
        assertTrue(
            transactionRepo.updateTransaction(
                id = "txn-unorg-2",
                kind = TransactionKind.EXPENSE,
                amountInput = "8.00",
                currency = "USD",
                categoryId = "cat_food",
                description = "Snacks",
                notes = null,
                localDate = fakeTodayIso,
            ) is AppResult.Success,
        )
        val xpBeforeReEdit = db.rewardLedgerDao().getTotalXp()
        assertTrue(
            transactionRepo.updateTransaction(
                id = "txn-unorg-2",
                kind = TransactionKind.EXPENSE,
                amountInput = "9.00",
                currency = "USD",
                categoryId = "cat_transport",
                description = "Bus & Snacks",
                notes = null,
                localDate = fakeTodayIso,
            ) is AppResult.Success,
        )
        assertEquals(xpBeforeReEdit, db.rewardLedgerDao().getTotalXp())

        val afterStatuses = gamificationRepo.observeMissionStatuses().first()
        val dailyOrg = afterStatuses.first { it.id == "daily_organize_txns" }
        assertEquals(2uL, dailyOrg.currentValue)
        assertTrue(dailyOrg.isClaimable)
        assertEquals(2uL, afterStatuses.first { it.id == "challenge_organizer" }.currentValue)
    }

    @Test
    fun goalReviewAndLessonQuizUnlockMissionsCollectiblesAndWardrobeWithoutDuplicates() = runTest {
        db.categoryDao().observeAll().first()
        profileRepo.completeOnboarding("Sam", "USD", "classic-lucy")
        assertTrue(
            goalRepo.createGoal("goal-1", "Safety Net", null, "100.00", "USD", null, "target", "#10b981")
                is AppResult.Success,
        )

        // Goal review advances daily_review_goal once per goal per day without duplicates
        assertTrue(gamificationRepo.recordGoalReviewed("goal-1") is AppResult.Success)
        assertTrue(gamificationRepo.recordGoalReviewed("goal-1") is AppResult.Success)
        assertEquals(1, db.gamificationActionDao().countByTypeOnDate(GamificationRepository.ACTION_GOAL_REVIEWED, fakeTodayIso))
        val dailyReview = gamificationRepo.observeMissionStatuses().first().first { it.id == "daily_review_goal" }
        assertTrue(dailyReview.isClaimable)

        // Wrong lesson answer does not award XP or mark completion
        val xpBeforeWrong = db.rewardLedgerDao().getTotalXp()
        val coinsBeforeWrong = db.rewardLedgerDao().getTotalCoins()
        val wrongRes = gamificationRepo.completeConceptLesson("lesson_50_30_20", 0)
        assertTrue(wrongRes is AppResult.Failure && wrongRes.error is AppError.Validation)
        assertEquals(xpBeforeWrong, db.rewardLedgerDao().getTotalXp())
        assertEquals(coinsBeforeWrong, db.rewardLedgerDao().getTotalCoins())

        // Correct answer succeeds once, emits LessonCompleted, and blocks replay
        val lessons = (gamificationRepo.allConceptLessons() as AppResult.Success).data
        assertEquals(6, lessons.size)
        val firstOk = gamificationRepo.completeConceptLesson(lessons.first().id, lessons.first().correctOptionIndex.toInt())
        assertTrue(firstOk is AppResult.Success)
        assertTrue(gamificationRepo.celebrationQueue.value.any { it is GamificationCelebration.LessonCompleted })

        val replayRes = gamificationRepo.completeConceptLesson(lessons.first().id, lessons.first().correctOptionIndex.toInt())
        assertTrue(replayRes is AppResult.Failure && replayRes.error is AppError.FinancialRule)

        // Intro mission intro_first_lesson becomes claimable once and blocks duplicate claim
        val claimRes = gamificationRepo.claimMissionStep("intro_first_lesson")
        assertTrue(claimRes is AppResult.Success)
        assertTrue(gamificationRepo.celebrationQueue.value.any { it is GamificationCelebration.MissionClaimed })
        val xpAfterIntroClaim = db.rewardLedgerDao().getTotalXp()
        val coinsAfterIntroClaim = db.rewardLedgerDao().getTotalCoins()

        val dupClaim = gamificationRepo.claimMissionStep("intro_first_lesson")
        assertTrue(dupClaim is AppResult.Failure && dupClaim.error is AppError.FinancialRule)
        assertEquals(xpAfterIntroClaim, db.rewardLedgerDao().getTotalXp())
        assertEquals(coinsAfterIntroClaim, db.rewardLedgerDao().getTotalCoins())

        // Complete the remaining 5 lessons and claim all 3 steps of challenge_wisdom_seeker -> col_wisdom_scroll + hat_scholar_beret
        lessons.drop(1).forEach { lesson ->
            assertTrue(
                gamificationRepo.completeConceptLesson(lesson.id, lesson.correctOptionIndex.toInt()) is AppResult.Success,
            )
        }
        repeat(3) {
            assertTrue(gamificationRepo.claimMissionStep("challenge_wisdom_seeker") is AppResult.Success)
        }

        val unlockedCollectibles = gamificationRepo.observeUnlockedCollectibleIds().first()
        assertTrue("col_wisdom_scroll" in unlockedCollectibles)
        assertTrue(gamificationRepo.celebrationQueue.value.any {
            it is GamificationCelebration.CollectibleUnlocked && it.collectible.id == "col_wisdom_scroll"
        })

        val scholarBeret = MascotCatalog.findItemOrNull("hat_scholar_beret")!!
        assertFalse(
            MascotCatalog.isUnlocked(
                scholarBeret,
                MascotProgressionContext(unlockedCollectibleIds = emptySet()),
            ),
        )
        assertTrue(
            MascotCatalog.isUnlocked(
                scholarBeret,
                MascotProgressionContext(unlockedCollectibleIds = unlockedCollectibles),
            ),
        )
    }

    @Test
    fun completingStarterEssentialsCollectionUnlocksCollectibleWithoutDuplicateGrantsAndToleratesBreaks() = runTest {
        db.categoryDao().observeAll().first()
        profileRepo.completeOnboarding("Sam", "USD", "classic-lucy")

        assertTrue(
            transactionRepo.addTransaction(
                id = "t-starter",
                kind = TransactionKind.INCOME,
                amountInput = "25.00",
                currency = "USD",
                categoryId = "cat_salary",
                description = "Starter income",
                notes = null,
                localDate = fakeTodayIso,
            ) is AppResult.Success,
        )
        assertTrue(
            goalRepo.createGoal("g-starter", "Trip", null, "100.00", "USD", null, "target", "#10b981")
                is AppResult.Success,
        )
        assertTrue(goalRepo.contributeToGoal("g-starter", "ge-starter", "5.00", null) is AppResult.Success)
        assertTrue(gamificationRepo.claimDailyReward() is AppResult.Success)

        val unlockedBadges = db.achievementDao().getUnlockedCodes().toSet()
        assertTrue(
            setOf("first_step", "first_checkin", "goal_getter", "deposit_spark", "first_categorized")
                .all { it in unlockedBadges },
        )

        val unlockedCollectibles = gamificationRepo.observeUnlockedCollectibleIds().first()
        assertTrue("col_starter_compass" in unlockedCollectibles)

        // Calling reconcileExistingCollectibles must NOT re-grant XP/coins
        val xpBeforeReconcile = db.rewardLedgerDao().getTotalXp()
        val coinsBeforeReconcile = db.rewardLedgerDao().getTotalCoins()
        val reconcileRes = gamificationRepo.reconcileExistingCollectibles() as AppResult.Success
        assertTrue(reconcileRes.data.isEmpty())
        assertEquals(xpBeforeReconcile, db.rewardLedgerDao().getTotalXp())
        assertEquals(coinsBeforeReconcile, db.rewardLedgerDao().getTotalCoins())

        // Claim intro_first_entry, then jump 10 days across a week boundary: zero XP/coin deductions and lifetime progress intact
        assertTrue(gamificationRepo.claimMissionStep("intro_first_entry") is AppResult.Success)
        val xpBeforeBreak = db.rewardLedgerDao().getTotalXp()
        val coinsBeforeBreak = db.rewardLedgerDao().getTotalCoins()

        fakeTodayIso = "2026-12-10"
        val afterBreakStatuses = gamificationRepo.observeMissionStatuses().first()
        assertEquals(xpBeforeBreak, db.rewardLedgerDao().getTotalXp())
        assertEquals(coinsBeforeBreak, db.rewardLedgerDao().getTotalCoins())
        assertTrue(afterBreakStatuses.first { it.id == "intro_first_entry" }.allStepsClaimed)
        assertEquals(1uL, afterBreakStatuses.first { it.id == "challenge_ledger_master" }.currentValue)
        assertEquals(0uL, afterBreakStatuses.first { it.id == "daily_log_entry" }.currentValue)
    }
}
