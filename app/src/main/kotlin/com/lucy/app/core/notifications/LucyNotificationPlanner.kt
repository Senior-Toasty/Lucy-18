package com.lucy.app.core.notifications

import com.lucy.app.core.time.DateLabelFormatter
import com.lucy.app.core.time.IsoDateValidator
import com.lucy.app.data.prefs.UserPreferences
import com.lucy.app.data.repository.GoalWithSummary
import uniffi.lucy_core.GoalStatus
import uniffi.lucy_core.StreakEvaluation

data class PlannedNotification(
    val id: Int,
    val channelId: String,
    val title: String,
    val body: String,
)

/**
 * Pure deterministic planner for Lucy's local reminder notifications.
 */
object LucyNotificationPlanner {
    const val CHANNEL_DAILY_REMINDER = "lucy_daily_reminder"
    const val CHANNEL_GOAL_REMINDER = "lucy_goal_reminder"
    const val NOTIFICATION_ID_DAILY = 7001
    const val NOTIFICATION_ID_GOALS = 7002
    const val DEADLINE_WINDOW_DAYS = 3

    fun planNotifications(
        todayIso: String,
        prefs: UserPreferences,
        notificationsPermitted: Boolean,
        streakEvaluation: StreakEvaluation?,
        goals: List<GoalWithSummary>,
    ): List<PlannedNotification> {
        if (!notificationsPermitted) return emptyList()

        val result = mutableListOf<PlannedNotification>()

        if (prefs.dailyReminderEnabled && streakEvaluation != null && streakEvaluation.canClaimToday) {
            val streak = streakEvaluation.effectiveCurrentStreak.toInt()
            val title = when {
                streakEvaluation.willConsumeFreeze -> "Keep your $streak-day streak alive"
                streak > 0 -> "Claim your Day ${streakEvaluation.previewStreakDay} check-in"
                else -> "Daily check-in waiting"
            }
            val bonusSuffix = if (streakEvaluation.previewMilestoneCoins > 0L) {
                " (+${streakEvaluation.previewMilestoneCoins} milestone bonus)"
            } else {
                ""
            }
            val body = "Check in with Lucy today to earn ${streakEvaluation.previewCoins} coins and ${streakEvaluation.previewXp} XP$bonusSuffix."
            result += PlannedNotification(
                id = NOTIFICATION_ID_DAILY,
                channelId = CHANNEL_DAILY_REMINDER,
                title = title,
                body = body,
            )
        }

        if (prefs.goalReminderEnabled) {
            val dueGoals = goals
                .asSequence()
                .filter { item ->
                    item.goal.archivedAtMs == null &&
                        item.summary.status == GoalStatus.ACTIVE &&
                        !item.goal.deadlineDate.isNullOrBlank()
                }
                .mapNotNull { item ->
                    val deadline = item.goal.deadlineDate ?: return@mapNotNull null
                    val daysLeft = IsoDateValidator.daysBetween(todayIso, deadline) ?: return@mapNotNull null
                    if (daysLeft <= DEADLINE_WINDOW_DAYS) item to daysLeft else null
                }
                .sortedBy { it.second }
                .toList()

            if (dueGoals.isNotEmpty()) {
                val (nearestGoal, nearestDays) = dueGoals.first()
                val nearestDeadline = nearestGoal.goal.deadlineDate!!
                val statusLabel = DateLabelFormatter.deadlineStatusLabel(nearestDeadline, todayIso)
                val title = if (nearestDays < 0) {
                    "Savings goal needs attention"
                } else {
                    "Goal deadline approaching"
                }
                val body = if (dueGoals.size == 1) {
                    "\"${nearestGoal.goal.name}\" ($statusLabel) is at ${nearestGoal.summary.progressPercent}%."
                } else {
                    "\"${nearestGoal.goal.name}\" ($statusLabel) and ${dueGoals.size - 1} other goal(s) are coming due."
                }
                result += PlannedNotification(
                    id = NOTIFICATION_ID_GOALS,
                    channelId = CHANNEL_GOAL_REMINDER,
                    title = title,
                    body = body,
                )
            }
        }

        return result
    }

    /**
     * Computes initial delay in whole minutes (1..1440) until the next occurrence of [targetHour]:00 local time.
     */
    fun computeInitialDelayMinutes(
        nowHour: Int,
        nowMinute: Int,
        targetHour: Int,
    ): Long {
        val cleanTargetHour = targetHour.coerceIn(0, 23)
        val cleanNowHour = nowHour.coerceIn(0, 23)
        val cleanNowMinute = nowMinute.coerceIn(0, 59)

        val nowTotalMinutes = cleanNowHour * 60 + cleanNowMinute
        val targetTotalMinutes = cleanTargetHour * 60
        val diff = targetTotalMinutes - nowTotalMinutes
        return if (diff > 0) diff.toLong() else (1440 + diff).toLong()
    }
}
