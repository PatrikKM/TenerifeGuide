package cz.tenerife.guide.core.data.transport.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import cz.tenerife.guide.core.data.transport.gtfs.GtfsSyncController
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Periodic WorkManager job that silently refreshes the local Room GTFS database over Wi-Fi.
 */
class GtfsBackgroundSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface GtfsWorkerEntryPoint {
        fun gtfsSyncController(): GtfsSyncController
    }

    override suspend fun doWork(): Result {
        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            GtfsWorkerEntryPoint::class.java
        )
        val syncResult = entryPoint.gtfsSyncController().syncGtfs()
        return if (syncResult.isSuccess) {
            Result.success()
        } else if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
            Result.retry()
        } else {
            Result.failure()
        }
    }

    companion object {
        private const val MAX_RETRY_ATTEMPTS = 3
    }
}
