package com.lucy.app.core.notifications

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.local.GoalEntity
import com.lucy.app.data.prefs.UserPreferences
import com.lucy.app.data.repository.GoalWithSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uniffi.lucy_core.GoalStatus
import uniffi.lucy_core.GoalSummary
import uniffi.lucy_core.StreakEvaluation

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NotificationPlannerTest {

    @Test
    fun plannerRespectsPermissionsAndProducesDailyAndDeadlineReminders() {
        val streakClaimable = StreakEvaluation(
            effectiveCurrentStreak = 6u,
            longestStreak = 6u,
            effectiveFreezeAvailable = true,
            freezeRefillsOn = null,
            canClaimToday = true,
            claimedToday = false,
            previewStreakDay = 7u,
            previewCoins = 50L,
            previewXp = 50L,
            previewMilestoneCoins = 100L,
            previewMilestoneXp = 100L,
            willConsumeFreeze = false,
        )
        val goals = listOf(
            goalWithDeadline("g_soon", "Emergency Fund", "2026-12-03", archivedAt = null, status = GoalStatus.ACTIVE),
            goalWithDeadline("g_far", "Car Fund", "2027-01-15", archivedAt = null, status = GoalStatus.ACTIVE),
            goalWithDeadline("g_done", "Laptop", "2026-12-02", archivedAt = null, status = GoalStatus.COMPLETED),
            goalWithDeadline("g_arch", "Old", "2026-12-01", archivedAt = 123L, status = GoalStatus.ARCHIVED),
        )
        val prefs = UserPreferences(
            dailyReminderEnabled = true,
            dailyReminderHour = 19,
            goalReminderEnabled = true,
        )

        val denied = LucyNotificationPlanner.planNotifications(
            todayIso = "2026-12-01",
            prefs = prefs,
            notificationsPermitted = false,
            streakEvaluation = streakClaimable,
            goals = goals,
        )
        assertTrue(denied.isEmpty())

        val planned = LucyNotificationPlanner.planNotifications(
            todayIso = "2026-12-01",
            prefs = prefs,
            notificationsPermitted = true,
            streakEvaluation = streakClaimable,
            goals = goals,
        )
        assertEquals(2, planned.size)
        assertEquals(LucyNotificationPlanner.NOTIFICATION_ID_DAILY, planned[0].id)
        assertTrue(planned[0].body.contains("+100 milestone bonus"))
        assertEquals(LucyNotificationPlanner.NOTIFICATION_ID_GOALS, planned[1].id)
        assertTrue(planned[1].body.contains("Emergency Fund"))
        assertTrue(planned[1].body.contains("2d left"))

        val claimed = streakClaimable.copy(canClaimToday = false, claimedToday = true)
        val onlyGoal = LucyNotificationPlanner.planNotifications(
            todayIso = "2026-12-01",
            prefs = prefs,
            notificationsPermitted = true,
            streakEvaluation = claimed,
            goals = goals,
        )
        assertEquals(1, onlyGoal.size)
        assertEquals(LucyNotificationPlanner.NOTIFICATION_ID_GOALS, onlyGoal[0].id)
    }

    @Test
    fun initialDelayComputesMinutesUntilNextTargetHour() {
        assertEquals(180L, LucyNotificationPlanner.computeInitialDelayMinutes(16, 0, 19))
        assertEquals(150L, LucyNotificationPlanner.computeInitialDelayMinutes(16, 30, 19))
        assertEquals(1440L, LucyNotificationPlanner.computeInitialDelayMinutes(19, 0, 19))
        assertEquals(1439L, LucyNotificationPlanner.computeInitialDelayMinutes(19, 1, 19))
    }

    @Test
    fun workManagerSchedulerEnqueuesAndCancelsUniquePeriodicWork() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().build(),
        )
        val clock = object : ClockProvider {
            override fun nowEpochMs(): Long = 1_700_000_000_000L
            override fun todayIsoLocalDate(): String = "2026-12-01"
            override fun timezoneId(): String = "UTC"
            override fun currentHourOfDay(): Int = 10
            override fun currentMinuteOfHour(): Int = 15
        }
        val scheduler = WorkManagerReminderScheduler(context, clock)
        val workManager = WorkManager.getInstance(context)

        scheduler.syncSchedule(UserPreferences(dailyReminderEnabled = true, dailyReminderHour = 19))
        val enqueued = workManager
            .getWorkInfosForUniqueWork(WorkManagerReminderScheduler.UNIQUE_REMINDER_WORK)
            .get()
        assertEquals(1, enqueued.size)
        assertEquals(WorkInfo.State.ENQUEUED, enqueued.first().state)

        scheduler.syncSchedule(UserPreferences(dailyReminderEnabled = false, goalReminderEnabled = false))
        val cancelled = workManager
            .getWorkInfosForUniqueWork(WorkManagerReminderScheduler.UNIQUE_REMINDER_WORK)
            .get()
        assertTrue(cancelled.isEmpty() || cancelled.all { it.state == WorkInfo.State.CANCELLED })
    }

    private fun goalWithDeadline(
        id: String,
        name: String,
        deadline: String,
        archivedAt: Long?,
        status: GoalStatus,
    ): GoalWithSummary = GoalWithSummary(
        goal = GoalEntity(
            id = id,
            name = name,
            description = null,
            targetMinor = 10_000L,
            currency = "USD",
            deadlineDate = deadline,
            icon = "target",
            color = "#f59e0b",
            archivedAtMs = archivedAt,
            completedAtMs = if (status == GoalStatus.COMPLETED) 1L else null,
            rewardGranted = status == GoalStatus.COMPLETED,
            createdAtMs = 1L,
        ),
        summary = GoalSummary(
            balanceMinor = 4_000L,
            targetMinor = 10_000L,
            remainingMinor = 6_000L,
            progressPercent = 40u,
            progressBps = 4_000u,
            status = status,
            isOverfunded = false,
            overfundedMinor = 0L,
        ),
        activeEntryCount = 1,
    )
}
