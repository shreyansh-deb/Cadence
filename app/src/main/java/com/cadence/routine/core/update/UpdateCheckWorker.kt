package com.cadence.routine.core.update

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.cadence.routine.CadenceApplication
import com.cadence.routine.feature.migration.InhabitMigrationRepository
import com.cadence.routine.feature.migration.InhabitReleaseLookupResult
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Final migration check worker: checks if Inhabit is already installed; if not, notifies
 * the user once about the move to Inhabit and opens the built-in migration installer on tap.
 */
class UpdateCheckWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (InhabitMigrationRepository.isInhabitInstalled(applicationContext)) {
            return Result.success()
        }

        val app = applicationContext as? CadenceApplication
        val prefsRepo = app?.container?.userPreferencesRepository
            ?: com.cadence.routine.data.preferences.UserPreferencesRepository(applicationContext)

        val prefs = prefsRepo.userPreferencesFlow.first()
        if (!prefs.autoUpdateNotificationsEnabled) {
            return Result.success()
        }

        val migrationRepo = InhabitMigrationRepository()
        when (val result = migrationRepo.fetchLatestInhabitRelease()) {
            is InhabitReleaseLookupResult.Success -> {
                prefsRepo.setLastUpdateCheckEpochMs(System.currentTimeMillis())
                val notifyKey = "inhabit-${result.release.versionName}"
                if (notifyKey != prefs.lastNotifiedVersion) {
                    val posted = UpdateNotificationHelper.showMoveToInhabitNotification(
                        context = applicationContext,
                        versionName = result.release.versionName,
                    )
                    if (posted) {
                        prefsRepo.setLastNotifiedVersion(notifyKey)
                    }
                }
                return Result.success()
            }

            is InhabitReleaseLookupResult.Failure -> {
                return Result.success()
            }
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "cadence_periodic_update_check"

        fun scheduleOrCancel(context: Context, enabled: Boolean) {
            val workManager = WorkManager.getInstance(context.applicationContext)
            if (!enabled) {
                workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
                return
            }

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(
                12L,
                TimeUnit.HOURS,
            )
                .setConstraints(constraints)
                .build()

            workManager.enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
