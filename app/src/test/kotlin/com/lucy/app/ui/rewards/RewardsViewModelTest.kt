package com.lucy.app.ui.rewards

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.local.AchievementUnlockEntity
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.local.RewardEventEntity
import com.lucy.app.data.prefs.UserPreferencesRepository
import com.lucy.app.data.repository.GamificationRepository
import com.lucy.app.data.repository.ProfileRepository
import com.lucy.app.testutil.FakeGamificationCoreClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class RewardsViewModelTest {
    @get:Rule
    val tmpFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var db: AppDatabase
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var gamificationRepo: GamificationRepository
    private lateinit var profileRepo: ProfileRepository

    private val clock = object : ClockProvider {
        override fun nowEpochMs(): Long = 1_700_000_000_000L
        override fun todayIsoLocalDate(): String = "2026-11-30"
        override fun timezoneId(): String = "UTC"
        override fun currentHourOfDay(): Int = 12
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefsRepo = UserPreferencesRepository(
            PreferenceDataStoreFactory.create(
                scope = TestScope(UnconfinedTestDispatcher(testDispatcher.scheduler)),
                produceFile = { tmpFolder.newFile("rewards_vm_prefs.preferences_pb") },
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
            clockProvider = clock,
        )
        profileRepo = ProfileRepository(
            db = db,
            profileDao = db.profileDao(),
            preferencesRepository = prefsRepo,
            gamificationRepository = gamificationRepo,
            lucyCoreClient = client,
            clockProvider = clock,
        )
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun masksLockedSecretsExposesBudgetNoticesAndTracksStatsCaps() = runTest(testDispatcher) {
        val vm = RewardsViewModel(gamificationRepo, profileRepo, clock)
        val job = launch { vm.uiState.collect { } }
        advanceUntilIdle()

        val initial = vm.uiState.first { it is RewardsUiState.Ready } as RewardsUiState.Ready
        assertEquals(250, initial.totalBadgesCount)
        assertEquals(0, initial.unlockedCount)
        assertEquals(10, initial.categoryCounts.size)

        // Secret badge masked while locked
        val lockedNightOwl = initial.badges.single { it.definition.code == "night_owl" }
        assertFalse(lockedNightOwl.isUnlocked)
        assertTrue(lockedNightOwl.isMaskedSecret)
        assertEquals("❓", lockedNightOwl.displayIcon)
        assertEquals("???", lockedNightOwl.displayName)
        assertEquals("Secret achievement — keep exploring Lucy to unlock!", lockedNightOwl.displayDescription)

        // Budget badges flagged as upcoming
        val firstBudget = initial.badges.single { it.definition.code == "first_budget" }
        assertTrue(firstBudget.requiresBudgetsNotice)

        // Unlock night_owl + seed earned & spent events + daily txn XP
        db.achievementDao().insertIgnore(AchievementUnlockEntity("night_owl", 1_700_000_000_000L))
        db.rewardLedgerDao().insertRewardEvent(
            RewardEventEntity("ev-1", "onboarding_bonus", 0L, 100L, "onboarding", "profile_1", "2026-11-30", "onboarding:starting_bonus", 100L),
        )
        db.rewardLedgerDao().insertRewardEvent(
            RewardEventEntity("ev-2", "transaction_logged", 10L, 0L, "txn", "t1", "2026-11-30", "txn_xp:t1", 200L),
        )
        db.rewardLedgerDao().insertRewardEvent(
            RewardEventEntity("ev-3", "achievement_unlocked", 150L, 70L, "achievement", "night_owl", "2026-11-30", "achievement:night_owl", 300L),
        )
        db.rewardLedgerDao().insertRewardEvent(
            RewardEventEntity("ev-4", "shop_purchase", 0L, -30L, "shop", "badge_frame", "2026-11-30", "shop:ev-4", 400L),
        )
        advanceUntilIdle()

        val afterUnlock = vm.uiState.first {
            it is RewardsUiState.Ready &&
                it.unlockedCount == 1 &&
                it.coinsSpent == 30L &&
                it.todayTxnXp == 10L &&
                it.totalCoins == 140L
        } as RewardsUiState.Ready
        assertEquals(1, afterUnlock.unlockedCount)
        assertEquals(160L, afterUnlock.levelInfo.totalXp)
        assertEquals(140L, afterUnlock.totalCoins)
        assertEquals(170L, afterUnlock.coinsEarned)
        assertEquals(30L, afterUnlock.coinsSpent)
        assertEquals(10L, afterUnlock.todayTxnXp)
        assertEquals(50L, afterUnlock.todayTxnXpCap)
        assertEquals(45L, afterUnlock.todayGoalXpCap)

        val unlockedNightOwl = afterUnlock.badges.single { it.definition.code == "night_owl" }
        assertTrue(unlockedNightOwl.isUnlocked)
        assertFalse(unlockedNightOwl.isMaskedSecret)
        assertEquals("🦉", unlockedNightOwl.displayIcon)
        assertEquals("Night Owl", unlockedNightOwl.displayName)

        // Filters work accurately
        vm.selectFilter(BadgeFilter.UNLOCKED)
        advanceUntilIdle()
        assertEquals(listOf("night_owl"), (vm.uiState.value as RewardsUiState.Ready).badges.map { it.definition.code })

        vm.selectFilter(BadgeFilter.SECRET)
        advanceUntilIdle()
        val secretCodes = (vm.uiState.value as RewardsUiState.Ready).badges.map { it.definition.code }.toSet()
        assertEquals(22, secretCodes.size)
        assertTrue(setOf("early_bird", "night_owl", "big_spender", "comeback_kid").all { it in secretCodes })

        // Category & search filters work cleanly
        vm.resetBadgeFilters()
        vm.selectCategory(BadgeCategory.SAVING)
        advanceUntilIdle()
        val savingReady = vm.uiState.value as RewardsUiState.Ready
        assertTrue(savingReady.badges.isNotEmpty())
        assertTrue(savingReady.badges.all { it.category == BadgeCategory.SAVING })

        vm.resetBadgeFilters()
        vm.setSearchQuery("Night Owl")
        advanceUntilIdle()
        val searchReady = vm.uiState.value as RewardsUiState.Ready
        assertEquals(listOf("night_owl"), searchReady.badges.map { it.definition.code })

        vm.selectTab(RewardsTab.STATS)
        advanceUntilIdle()
        assertEquals(RewardsTab.STATS, (vm.uiState.value as RewardsUiState.Ready).selectedTab)

        job.cancel()
    }

    @Test
    fun missionsTabLessonsQuizAndCollectionsStateUpdateAndPreventDuplicates() = runTest(testDispatcher) {
        val vm = RewardsViewModel(gamificationRepo, profileRepo, clock)
        val job = launch { vm.uiState.collect { } }
        advanceUntilIdle()

        vm.selectTab(RewardsTab.MISSIONS)
        advanceUntilIdle()
        val missionsReady = vm.uiState.first {
            it is RewardsUiState.Ready && it.selectedTab == RewardsTab.MISSIONS
        } as RewardsUiState.Ready
        assertEquals(14, missionsReady.missions.size)
        assertEquals(6, missionsReady.lessons.size)
        assertTrue(missionsReady.completedLessonIds.isEmpty())

        // Incorrect quiz option is rejected without completing lesson
        val wrongAnswer = vm.completeLesson("lesson_50_30_20", 0)
        assertTrue(wrongAnswer is com.lucy.app.core.error.AppResult.Failure)
        advanceUntilIdle()
        assertTrue((vm.uiState.value as RewardsUiState.Ready).completedLessonIds.isEmpty())

        // Correct quiz option completes lesson, updates XP/coins, and unlocks intro_first_lesson mission
        val rightAnswer = vm.completeLesson("lesson_50_30_20", 1)
        assertTrue(rightAnswer is com.lucy.app.core.error.AppResult.Success)
        advanceUntilIdle()
        val afterLesson = vm.uiState.first {
            it is RewardsUiState.Ready &&
                "lesson_50_30_20" in it.completedLessonIds &&
                it.totalXp >= 60L &&
                it.totalCoins >= 30L &&
                it.missions.single { m -> m.id == "intro_first_lesson" }.isClaimable
        } as RewardsUiState.Ready
        assertTrue(afterLesson.totalXp >= 60L)
        assertTrue(afterLesson.totalCoins >= 30L)
        val introLessonMission = afterLesson.missions.single { it.id == "intro_first_lesson" }
        assertTrue(introLessonMission.isClaimable)

        // Claim mission step
        vm.claimMission("intro_first_lesson")
        advanceUntilIdle()
        val afterClaim = vm.uiState.first { ready ->
            ready is RewardsUiState.Ready &&
                ready.missions.single { it.id == "intro_first_lesson" }.allStepsClaimed &&
                ready.totalXp >= 105L &&
                ready.totalCoins >= 55L
        } as RewardsUiState.Ready
        assertFalse(afterClaim.missions.single { it.id == "intro_first_lesson" }.isClaimable)
        assertTrue(afterClaim.totalXp >= 105L)
        assertTrue(afterClaim.totalCoins >= 55L)

        // Collections & collectible showcase filter work accurately
        vm.selectTab(RewardsTab.COLLECTIONS)
        advanceUntilIdle()
        val colReady = vm.uiState.value as RewardsUiState.Ready
        assertEquals(8, colReady.collections.size)
        assertEquals(14, colReady.totalCollectiblesCount)
        assertEquals(14, colReady.collectibles.size)

        vm.selectCollectibleFilter(CollectibleFilter.UNLOCKED)
        advanceUntilIdle()
        assertEquals(0, (vm.uiState.value as RewardsUiState.Ready).collectibles.size)

        job.cancel()
    }
}
