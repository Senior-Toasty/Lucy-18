package com.lucy.app.data.cloud

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

interface CloudSyncScheduler {
    fun enqueueImmediateSync()
    fun ensurePeriodicSync(enabled: Boolean)
    fun cancelAllSyncWork()
}

object NoOpCloudSyncScheduler : CloudSyncScheduler {
    override fun enqueueImmediateSync() = Unit
    override fun ensurePeriodicSync(enabled: Boolean) = Unit
    override fun cancelAllSyncWork() = Unit
}

@Singleton
class WorkManagerCloudSyncScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) : CloudSyncScheduler {

    override fun enqueueImmediateSync() {
        val workManager = getWorkManagerOrNull() ?: return
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<CloudSyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                30L,
                TimeUnit.SECONDS,
            )
            .build()
        workManager.enqueueUniqueWork(
            UNIQUE_IMMEDIATE_SYNC_WORK,
            ExistingWorkPolicy.KEEP,
            request,
        )
    }

    override fun ensurePeriodicSync(enabled: Boolean) {
        val workManager = getWorkManagerOrNull() ?: return
        if (!enabled) {
            workManager.cancelUniqueWork(UNIQUE_PERIODIC_SYNC_WORK)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<CloudSyncWorker>(6L, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                30L,
                TimeUnit.SECONDS,
            )
            .build()
        workManager.enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_SYNC_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    override fun cancelAllSyncWork() {
        val workManager = getWorkManagerOrNull() ?: return
        workManager.cancelUniqueWork(UNIQUE_IMMEDIATE_SYNC_WORK)
        workManager.cancelUniqueWork(UNIQUE_PERIODIC_SYNC_WORK)
    }

    private fun getWorkManagerOrNull(): WorkManager? =
        try {
            WorkManager.getInstance(context)
        } catch (_: IllegalStateException) {
            null
        }

    companion object {
        const val UNIQUE_IMMEDIATE_SYNC_WORK = "lucy_cloud_sync_immediate"
        const val UNIQUE_PERIODIC_SYNC_WORK = "lucy_cloud_sync_periodic"
    }
}
