package com.cadence.routine.feature.migration

import androidx.compose.runtime.Immutable
import java.io.File

@Immutable
data class InhabitReleaseInfo(
    val versionName: String,
    val apkAssetName: String,
    val apkUrl: String,
    val apkSizeBytes: Long,
    val releasePageUrl: String,
)

sealed interface InhabitReleaseLookupResult {
    data class Success(val release: InhabitReleaseInfo) : InhabitReleaseLookupResult
    data class Failure(val message: String, val fallbackReleaseUrl: String) : InhabitReleaseLookupResult
}

@Immutable
sealed interface InhabitMigrationState {
    data object CheckingRelease : InhabitMigrationState

    data class Ready(
        val versionName: String,
        val apkUrl: String,
        val apkSizeBytes: Long,
        val releasePageUrl: String,
    ) : InhabitMigrationState

    data class Downloading(
        val versionName: String,
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val progress: Float,
    ) : InhabitMigrationState

    data class NeedsInstallPermission(
        val apkFile: File,
    ) : InhabitMigrationState

    data class ReadyToInstall(
        val apkFile: File,
    ) : InhabitMigrationState

    data object Installed : InhabitMigrationState

    data class Error(
        val message: String,
        val fallbackReleaseUrl: String,
    ) : InhabitMigrationState
}
