package com.cadence.routine.feature.migration

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * Pure state machine driving the Cadence -> Inhabit release check, download, permission handoff,
 * installation trigger, and post-install detection.
 */
class InhabitMigrationViewModel(
    private val fallbackReleaseUrl: String,
    private val checkInstalled: () -> Boolean,
    private val canInstallPackages: () -> Boolean,
    private val fetchLatestRelease: suspend () -> InhabitReleaseLookupResult,
    private val downloadApk: suspend (
        release: InhabitReleaseInfo,
        onProgress: (bytesDownloaded: Long, totalBytes: Long, progress: Float) -> Unit,
    ) -> Result<File>,
    private val cleanupPartialDownload: () -> Unit = {},
    private val launchInstaller: (File) -> Unit = {},
    private val onAutoPauseCadenceReminders: (Boolean) -> Unit = {},
) : ViewModel() {

    private val _state = MutableStateFlow<InhabitMigrationState>(
        if (checkInstalled()) {
            InhabitMigrationState.Installed
        } else {
            InhabitMigrationState.CheckingRelease
        },
    )
    val state: StateFlow<InhabitMigrationState> = _state.asStateFlow()

    private val _remindersPaused = MutableStateFlow(false)
    val remindersPaused: StateFlow<Boolean> = _remindersPaused.asStateFlow()

    private var cachedRelease: InhabitReleaseInfo? = null
    private var downloadJob: Job? = null
    private var pendingAutoInstallOnResume = false
    private var autoPausedOnce = false

    init {
        if (_state.value is InhabitMigrationState.Installed) {
            triggerAutoPauseOnce()
        } else {
            refreshRelease()
        }
    }

    fun onResume() {
        if (checkInstalled()) {
            downloadJob?.cancel()
            _state.value = InhabitMigrationState.Installed
            triggerAutoPauseOnce()
            return
        }
        val current = _state.value
        if (current is InhabitMigrationState.NeedsInstallPermission && canInstallPackages()) {
            val shouldLaunch = pendingAutoInstallOnResume
            pendingAutoInstallOnResume = false
            _state.value = InhabitMigrationState.ReadyToInstall(current.apkFile)
            if (shouldLaunch) {
                launchInstaller(current.apkFile)
            }
        }
    }

    fun refreshRelease() {
        if (checkInstalled()) {
            _state.value = InhabitMigrationState.Installed
            triggerAutoPauseOnce()
            return
        }
        if (_state.value is InhabitMigrationState.Downloading) return

        _state.value = InhabitMigrationState.CheckingRelease
        viewModelScope.launch {
            when (val result = fetchLatestRelease()) {
                is InhabitReleaseLookupResult.Success -> {
                    val release = result.release
                    cachedRelease = release
                    _state.value = InhabitMigrationState.Ready(
                        versionName = release.versionName,
                        apkUrl = release.apkUrl,
                        apkSizeBytes = release.apkSizeBytes,
                        releasePageUrl = release.releasePageUrl,
                    )
                }

                is InhabitReleaseLookupResult.Failure -> {
                    _state.value = InhabitMigrationState.Error(
                        message = result.message,
                        fallbackReleaseUrl = result.fallbackReleaseUrl,
                    )
                }
            }
        }
    }

    fun startDownload() {
        val current = _state.value
        val release = when (current) {
            is InhabitMigrationState.Ready -> InhabitReleaseInfo(
                versionName = current.versionName,
                apkAssetName = "Inhabit-v${current.versionName}.apk",
                apkUrl = current.apkUrl,
                apkSizeBytes = current.apkSizeBytes,
                releasePageUrl = current.releasePageUrl,
            )
            else -> cachedRelease
        } ?: return

        cachedRelease = release
        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            _state.value = InhabitMigrationState.Downloading(
                versionName = release.versionName,
                bytesDownloaded = 0L,
                totalBytes = release.apkSizeBytes,
                progress = 0f,
            )
            try {
                val downloadResult = downloadApk(release) { downloaded, total, progress ->
                    _state.value = InhabitMigrationState.Downloading(
                        versionName = release.versionName,
                        bytesDownloaded = downloaded,
                        totalBytes = total,
                        progress = progress,
                    )
                }
                downloadResult.onSuccess { apkFile ->
                    if (canInstallPackages()) {
                        _state.value = InhabitMigrationState.ReadyToInstall(apkFile)
                        launchInstaller(apkFile)
                    } else {
                        pendingAutoInstallOnResume = true
                        _state.value = InhabitMigrationState.NeedsInstallPermission(apkFile)
                    }
                }.onFailure { err ->
                    _state.value = InhabitMigrationState.Error(
                        message = err.message ?: "Download failed. Please retry.",
                        fallbackReleaseUrl = release.releasePageUrl.ifBlank { fallbackReleaseUrl },
                    )
                }
            } catch (_: CancellationException) {
                cleanupPartialDownload()
                _state.value = InhabitMigrationState.Ready(
                    versionName = release.versionName,
                    apkUrl = release.apkUrl,
                    apkSizeBytes = release.apkSizeBytes,
                    releasePageUrl = release.releasePageUrl,
                )
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        cleanupPartialDownload()
        val release = cachedRelease
        if (release != null) {
            _state.value = InhabitMigrationState.Ready(
                versionName = release.versionName,
                apkUrl = release.apkUrl,
                apkSizeBytes = release.apkSizeBytes,
                releasePageUrl = release.releasePageUrl,
            )
        } else {
            refreshRelease()
        }
    }

    fun markWaitingForInstallPermission() {
        pendingAutoInstallOnResume = true
    }

    fun retryInstallOrRequestPermission(apkFile: File) {
        if (canInstallPackages()) {
            _state.value = InhabitMigrationState.ReadyToInstall(apkFile)
            launchInstaller(apkFile)
        } else {
            pendingAutoInstallOnResume = true
            _state.value = InhabitMigrationState.NeedsInstallPermission(apkFile)
        }
    }

    fun setCadenceRemindersPaused(paused: Boolean) {
        _remindersPaused.value = paused
        onAutoPauseCadenceReminders(paused)
    }

    private fun triggerAutoPauseOnce() {
        if (!autoPausedOnce) {
            autoPausedOnce = true
            _remindersPaused.value = true
            onAutoPauseCadenceReminders(true)
        }
    }
}
