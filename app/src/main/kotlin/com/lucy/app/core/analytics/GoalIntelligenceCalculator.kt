package com.lucy.app.core.analytics

import com.lucy.app.core.time.DateLabelFormatter
import com.lucy.app.core.time.IsoDateValidator
import com.lucy.app.data.repository.GoalWithSummary
import uniffi.lucy_core.GoalStatus
import java.math.BigDecimal
import java.math.RoundingMode

enum class GoalOrganizationFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    UPCOMING_DEADLINES("Deadlines"),
    COMPLETED("Completed"),
    ARCHIVED("Archived"),
}

enum class GoalSortOption(val label: String) {
    RECENT("Newest"),
    DEADLINE_SOONEST("Deadline"),
    PROGRESS_HIGH("Progress"),
    SAVED_HIGH("Saved"),
    NAME_AZ("Name"),
}

enum class GoalDeadlineUrgency {
    NONE,
    COMPLETED,
    OVERDUE,
    DUE_TODAY,
    DUE_SOON,
    UPCOMING,
}

data class GoalPaceEstimate(
    val goalId: String,
    val urgency: GoalDeadlineUrgency,
    val daysRemaining: Int?,
    val deadlineStatusLabel: String?,
    val remainingMinor: Long,
    val estimatedDailyNeededMinor: Long?,
    val estimatedWeeklyNeededMinor: Long?,
    val nextMilestonePercent: Int?,
    val remainingToNextMilestoneMinor: Long?,
)

object GoalOrganizer {

    private const val DUE_SOON_DAYS = 14

    fun evaluateDeadlineAndPace(
        item: GoalWithSummary,
        todayIsoDate: String,
    ): GoalPaceEstimate {
        val goal = item.goal
        val summary = item.summary
        val isCompleted = summary.status == GoalStatus.COMPLETED || summary.remainingMinor == 0L
        val isArchived = summary.status == GoalStatus.ARCHIVED

        val nextMilestone = listOf(25, 50, 75, 100).firstOrNull { pct ->
            val milestoneTarget = ceilPercentOfTarget(summary.targetMinor, pct)
            summary.balanceMinor < milestoneTarget
        }
        val remainingToNextMilestone = nextMilestone?.let { pct ->
            (ceilPercentOfTarget(summary.targetMinor, pct) - summary.balanceMinor).coerceAtLeast(0L)
        }

        val deadline = goal.deadlineDate?.takeIf { it.isNotBlank() }
        val daysLeft = deadline?.let { IsoDateValidator.daysBetween(todayIsoDate, it) }
        val statusLabel = deadline?.let { DateLabelFormatter.deadlineStatusLabel(it, todayIsoDate) }

        val urgency = when {
            isCompleted -> GoalDeadlineUrgency.COMPLETED
            daysLeft == null -> GoalDeadlineUrgency.NONE
            daysLeft < 0 -> GoalDeadlineUrgency.OVERDUE
            daysLeft == 0 -> GoalDeadlineUrgency.DUE_TODAY
            daysLeft <= DUE_SOON_DAYS -> GoalDeadlineUrgency.DUE_SOON
            else -> GoalDeadlineUrgency.UPCOMING
        }

        val dailyNeeded: Long?
        val weeklyNeeded: Long?
        if (!isArchived && !isCompleted && summary.remainingMinor > 0L && daysLeft != null && daysLeft >= 1) {
            val rem = BigDecimal.valueOf(summary.remainingMinor)
            val days = BigDecimal.valueOf(daysLeft.toLong())
            dailyNeeded = rem.divide(days, 0, RoundingMode.CEILING).toLong()
            weeklyNeeded = if (daysLeft >= 7) {
                rem.multiply(BigDecimal.valueOf(7L))
                    .divide(days, 0, RoundingMode.CEILING)
                    .toLong()
            } else {
                null
            }
        } else {
            dailyNeeded = null
            weeklyNeeded = null
        }

        return GoalPaceEstimate(
            goalId = goal.id,
            urgency = urgency,
            daysRemaining = daysLeft,
            deadlineStatusLabel = statusLabel,
            remainingMinor = summary.remainingMinor,
            estimatedDailyNeededMinor = dailyNeeded,
            estimatedWeeklyNeededMinor = weeklyNeeded,
            nextMilestonePercent = nextMilestone,
            remainingToNextMilestoneMinor = remainingToNextMilestone,
        )
    }

    fun upcomingDeadlineGoals(
        goals: List<GoalWithSummary>,
        todayIsoDate: String,
        limit: Int = Int.MAX_VALUE,
    ): List<GoalWithSummary> {
        if (limit <= 0) return emptyList()
        return goals
            .asSequence()
            .filter {
                it.goal.archivedAtMs == null &&
                    it.summary.status == GoalStatus.ACTIVE &&
                    !it.goal.deadlineDate.isNullOrBlank()
            }
            .sortedWith(
                compareBy<GoalWithSummary>(
                    { IsoDateValidator.daysBetween(todayIsoDate, it.goal.deadlineDate!!) ?: Int.MAX_VALUE },
                    { it.goal.deadlineDate ?: "" },
                    { -it.summary.remainingMinor },
                ),
            )
            .take(limit)
            .toList()
    }

    fun organizeGoals(
        goals: List<GoalWithSummary>,
        query: String,
        filter: GoalOrganizationFilter,
        sortOption: GoalSortOption,
        todayIsoDate: String,
    ): List<GoalWithSummary> {
        val normalizedQuery = query.trim()
        val filtered = goals.filter { item ->
            val matchesFilter = when (filter) {
                GoalOrganizationFilter.ALL -> true
                GoalOrganizationFilter.ACTIVE -> item.summary.status == GoalStatus.ACTIVE
                GoalOrganizationFilter.UPCOMING_DEADLINES ->
                    item.summary.status == GoalStatus.ACTIVE && !item.goal.deadlineDate.isNullOrBlank()
                GoalOrganizationFilter.COMPLETED -> item.summary.status == GoalStatus.COMPLETED
                GoalOrganizationFilter.ARCHIVED -> item.summary.status == GoalStatus.ARCHIVED
            }
            if (!matchesFilter) return@filter false
            normalizedQuery.isEmpty() ||
                item.goal.name.contains(normalizedQuery, ignoreCase = true) ||
                (item.goal.description?.contains(normalizedQuery, ignoreCase = true) == true) ||
                item.goal.currency.contains(normalizedQuery, ignoreCase = true)
        }

        val comparator = when (sortOption) {
            GoalSortOption.RECENT -> compareByDescending<GoalWithSummary> { it.goal.createdAtMs }
                .thenBy { it.goal.name.lowercase() }
            GoalSortOption.DEADLINE_SOONEST -> compareBy<GoalWithSummary>(
                { it.goal.deadlineDate.isNullOrBlank() },
                {
                    it.goal.deadlineDate
                        ?.takeIf { d -> d.isNotBlank() }
                        ?.let { d -> IsoDateValidator.daysBetween(todayIsoDate, d) ?: Int.MAX_VALUE }
                        ?: Int.MAX_VALUE
                },
                { -it.goal.createdAtMs },
            )
            GoalSortOption.PROGRESS_HIGH -> compareByDescending<GoalWithSummary> { it.summary.progressBps.toInt() }
                .thenByDescending { it.summary.balanceMinor }
            GoalSortOption.SAVED_HIGH -> compareByDescending<GoalWithSummary> { it.summary.balanceMinor }
                .thenByDescending { it.summary.progressBps.toInt() }
            GoalSortOption.NAME_AZ -> compareBy<GoalWithSummary> { it.goal.name.lowercase() }
                .thenByDescending { it.goal.createdAtMs }
        }
        return filtered.sortedWith(comparator)
    }

    private fun ceilPercentOfTarget(targetMinor: Long, percent: Int): Long {
        if (targetMinor <= 0L) return 0L
        return BigDecimal.valueOf(targetMinor)
            .multiply(BigDecimal.valueOf(percent.toLong()))
            .divide(BigDecimal.valueOf(100L), 0, RoundingMode.CEILING)
            .toLong()
    }
}
