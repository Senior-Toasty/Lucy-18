package com.lucy.app.core.analytics

import com.lucy.app.data.local.GoalEntity
import com.lucy.app.data.local.GoalMilestoneEntity
import com.lucy.app.data.repository.GoalWithSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import uniffi.lucy_core.GoalStatus
import uniffi.lucy_core.GoalSummary

class GoalIntelligenceCalculatorTest {

    private fun sampleGoal(
        id: String,
        name: String,
        targetMinor: Long,
        balanceMinor: Long,
        deadlineDate: String? = null,
        status: GoalStatus = GoalStatus.ACTIVE,
        createdAtMs: Long = 1_000L,
        description: String? = null,
        milestones: List<GoalMilestoneEntity> = emptyList(),
    ): GoalWithSummary {
        val goal = GoalEntity(
            id = id,
            name = name,
            description = description,
            targetMinor = targetMinor,
            currency = "USD",
            deadlineDate = deadlineDate,
            icon = "target",
            color = "#3b82f6",
            archivedAtMs = if (status == GoalStatus.ARCHIVED) 9_000L else null,
            completedAtMs = if (status == GoalStatus.COMPLETED) 9_000L else null,
            rewardGranted = status == GoalStatus.COMPLETED,
            createdAtMs = createdAtMs,
        )
        val remaining = (targetMinor - balanceMinor).coerceAtLeast(0L)
        val progressBps = if (targetMinor <= 0L) 0u else ((balanceMinor.coerceAtMost(targetMinor) * 10_000L) / targetMinor).toUInt()
        val progressPercent = ((progressBps.toInt()) / 100).toUByte()
        val summary = GoalSummary(
            balanceMinor = balanceMinor,
            targetMinor = targetMinor,
            remainingMinor = remaining,
            progressPercent = progressPercent,
            progressBps = progressBps,
            status = status,
            isOverfunded = balanceMinor > targetMinor,
            overfundedMinor = (balanceMinor - targetMinor).coerceAtLeast(0L),
        )
        return GoalWithSummary(
            goal = goal,
            summary = summary,
            activeEntryCount = 1,
            milestones = milestones,
        )
    }

    @Test
    fun deadlineAndPaceEvaluateExactCeilingMathWithoutFloats() {
        val dueIn20Days = sampleGoal(
            id = "g1",
            name = "Emergency",
            targetMinor = 10_000L, // $100.00
            balanceMinor = 2_000L, // $20.00 -> $80.00 remaining
            deadlineDate = "2026-12-21",
        )
        val pace = GoalOrganizer.evaluateDeadlineAndPace(dueIn20Days, "2026-12-01")

        assertEquals(GoalDeadlineUrgency.UPCOMING, pace.urgency)
        assertEquals(20, pace.daysRemaining)
        assertEquals("20d left", pace.deadlineStatusLabel)
        // Daily: ceil(8000 / 20) = 400 ($4.00/day)
        assertEquals(400L, pace.estimatedDailyNeededMinor)
        // Weekly: ceil(8000 * 7 / 20) = 2800 ($28.00/week)
        assertEquals(2_800L, pace.estimatedWeeklyNeededMinor)

        // Odd division within 14d -> DUE_SOON and rounds up cleanly (no truncation)
        val dueIn3Days = sampleGoal(
            id = "g2",
            name = "Ticket",
            targetMinor = 1_000L,
            balanceMinor = 0L,
            deadlineDate = "2026-12-04",
        )
        val pace3 = GoalOrganizer.evaluateDeadlineAndPace(dueIn3Days, "2026-12-01")
        assertEquals(GoalDeadlineUrgency.DUE_SOON, pace3.urgency)
        assertEquals(334L, pace3.estimatedDailyNeededMinor) // ceil(1000 / 3)
        assertNull(pace3.estimatedWeeklyNeededMinor) // < 7 days remaining -> weekly omitted
    }

    @Test
    fun overdueDueTodayCompletedArchivedAndNoDeadlineHandleBoundariesHonestly() {
        val overdue = sampleGoal("ov", "Old", 5_000L, 1_000L, deadlineDate = "2026-11-28")
        val today = sampleGoal("td", "Today", 5_000L, 1_000L, deadlineDate = "2026-12-01")
        val noDeadline = sampleGoal("nd", "Open", 5_000L, 1_000L, deadlineDate = null)
        val completed = sampleGoal("cp", "Done", 5_000L, 5_000L, deadlineDate = "2026-11-20", status = GoalStatus.COMPLETED)
        val archived = sampleGoal("ar", "Paused", 5_000L, 1_000L, deadlineDate = "2026-11-20", status = GoalStatus.ARCHIVED)

        val ovPace = GoalOrganizer.evaluateDeadlineAndPace(overdue, "2026-12-01")
        assertEquals(GoalDeadlineUrgency.OVERDUE, ovPace.urgency)
        assertEquals("3d overdue", ovPace.deadlineStatusLabel)
        assertNull(ovPace.estimatedDailyNeededMinor)

        val tdPace = GoalOrganizer.evaluateDeadlineAndPace(today, "2026-12-01")
        assertEquals(GoalDeadlineUrgency.DUE_TODAY, tdPace.urgency)
        assertEquals("Due today", tdPace.deadlineStatusLabel)
        assertNull(tdPace.estimatedDailyNeededMinor) // 0 days remaining -> omitted

        val ndPace = GoalOrganizer.evaluateDeadlineAndPace(noDeadline, "2026-12-01")
        assertEquals(GoalDeadlineUrgency.NONE, ndPace.urgency)
        assertNull(ndPace.estimatedDailyNeededMinor)

        assertEquals(GoalDeadlineUrgency.COMPLETED, GoalOrganizer.evaluateDeadlineAndPace(completed, "2026-12-01").urgency)
        val arPace = GoalOrganizer.evaluateDeadlineAndPace(archived, "2026-12-01")
        assertNull(arPace.estimatedDailyNeededMinor)

        // upcomingDeadlineGoals includes active overdue/today/upcoming sorted soonest-first and excludes completed/archived/no-deadline
        val soon = sampleGoal("sn", "Soon", 5_000L, 1_000L, deadlineDate = "2026-12-05")
        val upcoming = GoalOrganizer.upcomingDeadlineGoals(
            goals = listOf(noDeadline, completed, archived, soon, today, overdue),
            todayIsoDate = "2026-12-01",
            limit = 5,
        )
        assertEquals(listOf("ov", "td", "sn"), upcoming.map { it.goal.id })
    }

    @Test
    fun organizeGoalsFiltersSearchesAndSortsDeterministically() {
        val a = sampleGoal("a", "Trip to Kyoto", 10_000L, 8_000L, deadlineDate = "2026-12-15", description = "Flights", createdAtMs = 100L)
        val b = sampleGoal("b", "Camera Gear", 10_000L, 2_000L, deadlineDate = "2026-12-05", createdAtMs = 300L)
        val c = sampleGoal("c", "Backup Fund", 10_000L, 10_000L, status = GoalStatus.COMPLETED, createdAtMs = 200L)
        val d = sampleGoal("d", "Dream House", 50_000L, 0L, status = GoalStatus.ARCHIVED, createdAtMs = 400L)
        val list = listOf(a, b, c, d)

        // Search by description
        assertEquals(listOf("a"), GoalOrganizer.organizeGoals(list, "flights", GoalOrganizationFilter.ALL, GoalSortOption.RECENT, "2026-12-01").map { it.goal.id })

        // Filter modes
        assertEquals(listOf("b", "a"), GoalOrganizer.organizeGoals(list, "", GoalOrganizationFilter.ACTIVE, GoalSortOption.DEADLINE_SOONEST, "2026-12-01").map { it.goal.id })
        assertEquals(listOf("b", "a"), GoalOrganizer.organizeGoals(list, "", GoalOrganizationFilter.UPCOMING_DEADLINES, GoalSortOption.DEADLINE_SOONEST, "2026-12-01").map { it.goal.id })
        assertEquals(listOf("c"), GoalOrganizer.organizeGoals(list, "", GoalOrganizationFilter.COMPLETED, GoalSortOption.RECENT, "2026-12-01").map { it.goal.id })
        assertEquals(listOf("d"), GoalOrganizer.organizeGoals(list, "", GoalOrganizationFilter.ARCHIVED, GoalSortOption.RECENT, "2026-12-01").map { it.goal.id })

        // Sort modes
        assertEquals(listOf("c", "a", "b", "d"), GoalOrganizer.organizeGoals(list, "", GoalOrganizationFilter.ALL, GoalSortOption.PROGRESS_HIGH, "2026-12-01").map { it.goal.id })
        assertEquals(listOf("c", "a", "b", "d"), GoalOrganizer.organizeGoals(list, "", GoalOrganizationFilter.ALL, GoalSortOption.SAVED_HIGH, "2026-12-01").map { it.goal.id })
        assertEquals(listOf("c", "b", "d", "a"), GoalOrganizer.organizeGoals(list, "", GoalOrganizationFilter.ALL, GoalSortOption.NAME_AZ, "2026-12-01").map { it.goal.id })
        assertEquals(listOf("d", "b", "c", "a"), GoalOrganizer.organizeGoals(list, "", GoalOrganizationFilter.ALL, GoalSortOption.RECENT, "2026-12-01").map { it.goal.id })
    }
}
