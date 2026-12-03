package com.lucy.app.data.cloud

import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.lucy.app.core.error.AppResult
import com.lucy.app.data.prefs.UserPreferencesRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first

interface CloudSyncWorkerDependencies {
    fun preferencesRepository(): UserPreferencesRepository
    fun authRepository(): AuthRepository
    fun cloudSyncRepository(): CloudSyncRepository
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface CloudSyncWorkerEntryPoint : CloudSyncWorkerDependencies

class CloudSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val deps = testDependenciesProvider?.invoke(applicationContext)
            ?: EntryPointAccessors.fromApplication(
                applicationContext,
                CloudSyncWorkerEntryPoint::class.java,
            )
        val prefs = deps.preferencesRepository().preferencesFlow.first()
        val user = deps.authRepository().currentUser()
        if (!prefs.cloudConsentAccepted || !prefs.cloudSyncEnabled || user == null) {
            return Result.success()
        }

        return when (val res = deps.cloudSyncRepository().syncNow()) {
            is AppResult.Success -> {
                if (res.data.failedCount > 0) Result.retry() else Result.success()
            }
            is AppResult.Failure -> Result.retry()
        }
    }

    companion object {
        @VisibleForTesting
        internal var testDependenciesProvider: ((Context) -> CloudSyncWorkerDependencies)? = null
    }
}
