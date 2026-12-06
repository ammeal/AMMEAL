package com.ammeal.widget.worker

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ammeal.widget.AmmealApplication
import com.ammeal.widget.data.repository.SyncResult
import com.ammeal.widget.ui.widget.AmmealGlanceWidget
import java.util.concurrent.TimeUnit

class MealSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as AmmealApplication
        val result = app.container.mealRepository.refreshCurrentWeek()
        AmmealGlanceWidget().updateAll(applicationContext)

        return when (result) {
            is SyncResult.Success -> Result.success()
            is SyncResult.Failure -> {
                if (runAttemptCount < 2) Result.retry() else Result.success()
            }
        }
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "ammeal_periodic_sync"

        fun schedulePeriodicSync(
            context: Context,
            intervalHours: Int = 6,
            replaceExisting: Boolean = false
        ) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<MealSyncWorker>(
                intervalHours.toLong().coerceAtLeast(1L),
                TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                if (replaceExisting) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
