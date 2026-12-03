package com.lucy.app.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.rust.NativeLucyCoreClient
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.local.AppDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uniffi.lucy_core.GoalStatus

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GoalRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: GoalRepository
    private var nowTick = 1_700_000_000_000L

    private val clock = object : ClockProvider {
        override fun nowEpochMs(): Long {
            nowTick += 1_000L
            return nowTick
        }

        override fun todayIsoLocalDate(): String = "2026-11-29"
        override fun timezoneId(): String = "America/Los_Angeles"
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        val client = NativeLucyCoreClient()
        val gamificationRepo = GamificationRepository(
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
        repo = GoalRepository(
            db = db,
            goalDao = db.goalDao(),
            gamificationRepository = gamificationRepo,
            lucyCoreClient = client,
            clockProvider = clock,
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun goalLifecycleContributeWithdrawEditTargetArchiveRestoreAndNonNegativeHistory() = runTest {
        val create = repo.createGoal(
            id = "goal-1",
            name = "Emergency Fund",
            description = "6 months",
            targetInput = "100.00",
            currency = "USD",
            deadlineDate = "2027-06-01",
            icon = "emergency",
            colorHex = "#10b981",
        )
        assertTrue(create is AppResult.Success)

        // Contribute 100.00 -> goal completes
        val c1 = repo.contributeToGoal("goal-1", "e1", "100.00", "Initial deposit")
        assertTrue(c1 is AppResult.Success)
        assertEquals(GoalStatus.COMPLETED, (c1 as AppResult.Success).data.summary.status)
        assertTrue(c1.data.completedNow)
        assertNotNull(db.goalDao().getGoal("goal-1")?.completedAtMs)

        // Completed goal allows withdrawal and flips back to Active
        val w1 = repo.withdrawFromGoal("goal-1", "e2", "40.00", "Car repair")
        assertTrue(w1 is AppResult.Success)
        assertEquals(6_000L, (w1 as AppResult.Success).data.summary.balanceMinor)
        assertEquals(GoalStatus.ACTIVE, w1.data.summary.status)
        assertNull(db.goalDao().getGoal("goal-1")?.completedAtMs)

        // Over-withdrawal rejected without mutating DB
        val badWithdraw = repo.withdrawFromGoal("goal-1", "e3", "60.01", null)
        assertTrue(badWithdraw is AppResult.Failure && badWithdraw.error is AppError.FinancialRule)

        // Editing e1 below 40.00 would create negative balance at e2 -> rejected (AUD-17)
        val badEdit = repo.editGoalEntry("goal-1", "e1", "30.00", "Too small")
        assertTrue(badEdit is AppResult.Failure && badEdit.error is AppError.FinancialRule)

        // Deleting e1 while e2 withdrawal depends on it -> rejected (AUD-17)
        val badDelete = repo.deleteGoalEntry("goal-1", "e1")
        assertTrue(badDelete is AppResult.Failure && badDelete.error is AppError.FinancialRule)

        // Deleting e2 withdrawal succeeds cleanly and balance returns to 100.00 (completed)
        val goodDelete = repo.deleteGoalEntry("goal-1", "e2")
        assertTrue(goodDelete is AppResult.Success)
        assertEquals(10_000L, (goodDelete as AppResult.Success).data.summary.balanceMinor)
        assertEquals(GoalStatus.COMPLETED, goodDelete.data.summary.status)

        // Raising target to 200.00 re-derives completion -> back to Active, ledger intact (AUD-14)
        val raiseTarget = repo.updateGoal(
            goalId = "goal-1",
            name = "Emergency Fund",
            description = "6 months",
            targetInput = "200.00",
            deadlineDate = "2027-06-01",
            icon = "emergency",
            colorHex = "#10b981",
        )
        assertTrue(raiseTarget is AppResult.Success)
        assertNull(db.goalDao().getGoal("goal-1")?.completedAtMs)
        val detail = (repo.observeGoalDetail("goal-1").first() as AppResult.Success).data!!
        assertEquals(GoalStatus.ACTIVE, detail.summary.status)
        assertEquals(10_000L, detail.summary.balanceMinor)

        // Archive blocks contributions, restores cleanly keeping ledger (AUD-13)
        assertTrue(repo.archiveGoal("goal-1") is AppResult.Success)
        val blockedArchive = repo.contributeToGoal("goal-1", "e4", "10.00", null)
        assertTrue(blockedArchive is AppResult.Failure && blockedArchive.error is AppError.FinancialRule)

        assertTrue(repo.restoreGoal("goal-1") is AppResult.Success)
        val restoredDetail = (repo.observeGoalDetail("goal-1").first() as AppResult.Success).data!!
        assertEquals(GoalStatus.ACTIVE, restoredDetail.summary.status)
        assertEquals(10_000L, restoredDetail.summary.balanceMinor)
    }
}
