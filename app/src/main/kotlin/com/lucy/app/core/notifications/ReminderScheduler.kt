package com.lucy.app.core.notifications

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.prefs.UserPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

interface ReminderScheduler {
    fun syncSchedule(preferences: UserPreferences)
}

@Singleton
class WorkManagerReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clockProvider: ClockProvider,
) : ReminderScheduler {

    override fun syncSchedule(preferences: UserPreferences) {
        val workManager = try {
            WorkManager.getInstance(context)
        } catch (_: IllegalStateException) {
            // WorkManager may be uninitialized in isolated unit-test environments without TestInit.
            return
        }

        if (!preferences.dailyReminderEnabled && !preferences.goalReminderEnabled) {
            workManager.cancelUniqueWork(UNIQUE_REMINDER_WORK)
            return
        }

        LucyNotificationHelper.ensureChannels(context)
        val initialDelayMinutes = LucyNotificationPlanner.computeInitialDelayMinutes(
            nowHour = clockProvider.currentHourOfDay(),
            nowMinute = clockProvider.currentMinuteOfHour(),
            targetHour = preferences.dailyReminderHour,
        )

        val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelayMinutes, TimeUnit.MINUTES)
            .build()

        workManager.enqueueUniquePeriodicWork(
            UNIQUE_REMINDER_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    companion object {
        const val UNIQUE_REMINDER_WORK = "lucy_daily_reminders"
    }
}
