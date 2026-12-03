package com.lucy.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.backup.BackupRepository
import com.lucy.app.data.local.AppDatabase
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
class GoalMilestoneRepositoryTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private lateinit var db: AppDatabase
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var gamificationRepo: GamificationRepository
    private lateinit var goalRepo: GoalRepository
    private lateinit var backupRepo: BackupRepository
    private var nowTick = 1_700_000_000_000L

    private val clock = object : ClockProvider {
        override fun nowEpochMs(): Long {
            nowTick += 1_000L
            return nowTick
        }

        override fun todayIsoLocalDate(): String = "2026-12-01"
        override fun timezoneId(): String = "UTC"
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
                produceFile = { tmpFolder.newFile("milestone_prefs.preferences_pb") },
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
        goalRepo = GoalRepository(
            db = db,
            goalDao = db.goalDao(),
            gamificationRepository = gamificationRepo,
            lucyCoreClient = client,
            clockProvider = clock,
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
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun milestoneProgressionWithdrawReCrossEditTargetAndBackupRoundTrip() = runTest {
        assertTrue(
            goalRepo.createGoal(
                id = "g_m",
                name = "Laptop",
                description = null,
                targetInput = "100.01",
                currency = "USD",
                deadlineDate = null,
                icon = "target",
                colorHex = "#3b82f6",
            ) is AppResult.Success,
        )

        // Exact boundary: 25.00 < 25% of 100.01 -> none reached yet
        assertTrue(goalRepo.contributeToGoal("g_m", "e1", "25.00", "Almost 25").isSuccess())
        var milestones = db.goalMilestoneDao().getForGoal("g_m").associateBy { it.percent }
        assertTrue(milestones.values.none { it.currentlyReached })
        assertTrue(gamificationRepo.celebrationQueue.value.none { it is GamificationCelebration.GoalMilestoneReached })

        // +0.01 crosses 25% exact threshold
        assertTrue(goalRepo.contributeToGoal("g_m", "e2", "0.01", "Hit 25").isSuccess())
        milestones = db.goalMilestoneDao().getForGoal("g_m").associateBy { it.percent }
        assertTrue(milestones[25]!!.currentlyReached)
        assertTrue(milestones[25]!!.rewardGranted)
        val first25At = milestones[25]!!.firstReachedAtMs
        assertNotNull(first25At)
        val celeb1 = gamificationRepo.celebrationQueue.value.filterIsInstance<GamificationCelebration.GoalMilestoneReached>()
        assertEquals(1, celeb1.size)
        assertEquals(25, celeb1.first().milestonePercent)
        gamificationRepo.dismissCurrentCelebration()

        // Single jump from 25.01 to 100.01 crosses 50, 75, 100 together
        assertTrue(goalRepo.contributeToGoal("g_m", "e3", "75.00", "Full").isSuccess())
        milestones = db.goalMilestoneDao().getForGoal("g_m").associateBy { it.percent }
        assertTrue(listOf(25, 50, 75, 100).all { milestones[it]!!.currentlyReached && milestones[it]!!.rewardGranted })

        // Withdrawal drops balance to 40.01 -> 50, 75, 100 currentlyReached = false, rewardGranted stays true!
        assertTrue(goalRepo.withdrawFromGoal("g_m", "w1", "60.00", "Partial").isSuccess())
        milestones = db.goalMilestoneDao().getForGoal("g_m").associateBy { it.percent }
        assertTrue(milestones[25]!!.currentlyReached)
        assertFalse(milestones[50]!!.currentlyReached)
        assertFalse(milestones[75]!!.currentlyReached)
        assertFalse(milestones[100]!!.currentlyReached)
        assertTrue(listOf(25, 50, 75, 100).all { milestones[it]!!.rewardGranted })

        // Re-contributing back to 100.01 sets currentlyReached=true WITHOUT duplicate reward_event rows
        val milestoneEventsBeforeRefill = db.rewardLedgerDao().getAllEvents().filter { it.kind == "goal_milestone" }
        assertEquals(4, milestoneEventsBeforeRefill.size)
        assertEquals(235L, milestoneEventsBeforeRefill.sumOf { it.xp })
        assertEquals(115L, milestoneEventsBeforeRefill.sumOf { it.coins })
        while (gamificationRepo.celebrationQueue.value.isNotEmpty()) {
            gamificationRepo.dismissCurrentCelebration()
        }
        assertTrue(goalRepo.contributeToGoal("g_m", "e4", "60.00", "Refill").isSuccess())
        val milestoneEventsAfterRefill = db.rewardLedgerDao().getAllEvents().filter { it.kind == "goal_milestone" }
        assertEquals(4, milestoneEventsAfterRefill.size)
        assertEquals(235L, milestoneEventsAfterRefill.sumOf { it.xp })
        assertEquals(115L, milestoneEventsAfterRefill.sumOf { it.coins })
        assertEquals(first25At, db.goalMilestoneDao().getForGoal("g_m").first { it.percent == 25 }.firstReachedAtMs)
        assertTrue(gamificationRepo.celebrationQueue.value.none { it is GamificationCelebration.GoalMilestoneReached })

        // Backup export + import preserves all 4 milestones and rewardGranted state
        val exportedJson = (backupRepo.exportBackupJson() as AppResult.Success).data
        assertTrue(exportedJson.contains("goal_milestones"))
        assertTrue(backupRepo.importBackupJson(exportedJson) is AppResult.Success)
        val restoredMilestones = db.goalMilestoneDao().getForGoal("g_m").associateBy { it.percent }
        assertEquals(4, restoredMilestones.size)
        assertTrue(restoredMilestones.values.all { it.currentlyReached && it.rewardGranted })

        // Raising target via updateGoal clears 100/75 currentlyReached cleanly
        assertTrue(
            goalRepo.updateGoal("g_m", "Laptop Pro", null, "200.00", null, "target", "#3b82f6") is AppResult.Success,
        )
        val detailRes = goalRepo.observeGoalDetail("g_m").first() as AppResult.Success
        val detailAfterRaise = detailRes.data!!
        val raisedMap = detailAfterRaise.milestones.associateBy { it.percent }
        assertTrue(raisedMap[25]!!.currentlyReached)
        assertTrue(raisedMap[50]!!.currentlyReached)
        assertFalse(raisedMap[75]!!.currentlyReached)
        assertFalse(raisedMap[100]!!.currentlyReached)
    }

    private fun <T> AppResult<T>.isSuccess(): Boolean = this is AppResult.Success
}
