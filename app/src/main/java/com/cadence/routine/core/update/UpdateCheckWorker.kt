package com.cadence.routine.core.update

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.cadence.routine.BuildConfig
import com.cadence.routine.CadenceApplication
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Periodic 12-hour background update check worker that posts at most one
 * non-spammy notification per unseen release version.
 */
class UpdateCheckWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? CadenceApplication
        val prefsRepo = app?.container?.userPreferencesRepository
            ?: com.cadence.routine.data.preferences.UserPreferencesRepository(applicationContext)

        val prefs = prefsRepo.userPreferencesFlow.first()
        if (!prefs.autoUpdateNotificationsEnabled) {
            return Result.success()
        }

        val client = app?.container?.gitHubReleaseClient ?: GitHubReleaseClient()
        when (val result = client.fetchLatestRelease()) {
            is GitHubReleaseFetchResult.Success -> {
                val now = System.currentTimeMillis()
                prefsRepo.setLastUpdateCheckEpochMs(now)
                val release = result.release
                val isNewer = UpdateVersionComparator.isRemoteNewer(
                    currentVersion = BuildConfig.VERSION_NAME,
                    remoteVersion = release.normalizedVersion,
                )
                if (isNewer &&
                    release.normalizedVersion != prefs.skippedVersion &&
                    release.normalizedVersion != prefs.lastNotifiedVersion
                ) {
                    val posted = UpdateNotificationHelper.showUpdateAvailableNotification(
                        context = applicationContext,
                        release = release,
                    )
                    if (posted) {
                        prefsRepo.setLastNotifiedVersion(release.normalizedVersion)
                    }
                }
                return Result.success()
            }

            is GitHubReleaseFetchResult.Error -> {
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
