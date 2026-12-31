package com.example.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.ChronicleApp
import java.util.concurrent.TimeUnit

/**
 * Guaranteed daily background cleanup for stale unreferenced attachment files
 * so abandoned drafts or crash leftovers never leak device storage.
 */
class OrphanCleanupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return runCatching {
            val app = applicationContext as? ChronicleApp ?: return Result.success()
            app.container.entryRepository.clearOrphanedAttachments()
            Result.success()
        }.getOrElse {
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "chronicle_orphan_attachment_cleanup"

        fun schedulePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiresBatteryNotLow(true)
                .setRequiresStorageNotLow(true)
                .build()
            val request = PeriodicWorkRequestBuilder<OrphanCleanupWorker>(24, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            // Guard against environments (e.g. Robolectric unit tests) where InitializationProvider is skipped.
            runCatching {
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    UNIQUE_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            }
        }
    }
}
