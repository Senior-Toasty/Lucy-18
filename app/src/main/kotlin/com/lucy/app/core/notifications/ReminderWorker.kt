package com.lucy.app.core.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.rust.LucyCoreClient
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.local.StreakStateDao
import com.lucy.app.data.prefs.UserPreferencesRepository
import com.lucy.app.data.repository.GamificationRepository
import com.lucy.app.data.repository.GoalRepository
import com.lucy.app.data.repository.toRustState
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ReminderWorkerEntryPoint {
    fun preferencesRepository(): UserPreferencesRepository
    fun streakStateDao(): StreakStateDao
    fun goalRepository(): GoalRepository
    fun lucyCoreClient(): LucyCoreClient
    fun clockProvider(): ClockProvider
}

class ReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            ReminderWorkerEntryPoint::class.java,
        )
        val prefs = entryPoint.preferencesRepository().preferencesFlow.first()
        if (!prefs.dailyReminderEnabled && !prefs.goalReminderEnabled) {
            return Result.success()
        }

        val permitted = LucyNotificationHelper.areNotificationsPermitted(applicationContext)
        if (!permitted) {
            return Result.success()
        }

        val todayIso = entryPoint.clockProvider().todayIsoLocalDate()
        val streakEntity = entryPoint.streakStateDao().get()
            ?: GamificationRepository.defaultStreakEntity()
        val streakEval = (
            entryPoint.lucyCoreClient().evaluateStreak(streakEntity.toRustState(), todayIso)
                as? AppResult.Success
            )?.data
        val goals = (
            entryPoint.goalRepository().observeGoalsWithSummaries().first()
                as? AppResult.Success
            )?.data.orEmpty()

        val planned = LucyNotificationPlanner.planNotifications(
            todayIso = todayIso,
            prefs = prefs,
            notificationsPermitted = permitted,
            streakEvaluation = streakEval,
            goals = goals,
        )
        LucyNotificationHelper.postNotifications(applicationContext, planned)
        return Result.success()
    }
}
