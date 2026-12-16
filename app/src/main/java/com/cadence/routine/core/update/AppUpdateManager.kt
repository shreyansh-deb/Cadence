package com.cadence.routine.core.update

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import com.cadence.routine.BuildConfig
import com.cadence.routine.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

@Immutable
sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class UpToDate(val checkedAtMs: Long) : UpdateUiState
    data class Available(val release: GitHubReleaseInfo) : UpdateUiState
    data class Downloading(
        val release: GitHubReleaseInfo,
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : UpdateUiState

    data class PermissionRequired(
        val apkFile: File,
        val release: GitHubReleaseInfo,
    ) : UpdateUiState

    data class ReadyToInstall(
        val apkFile: File,
        val release: GitHubReleaseInfo,
    ) : UpdateUiState

    data class Error(
        val message: String,
        val release: GitHubReleaseInfo? = null,
    ) : UpdateUiState
}

/**
 * Coordinates GitHub Releases checks, streaming APK downloads, unknown-sources permission
 * handoff, and FileProvider in-place installation.
 */
class AppUpdateManager(
    context: Context,
    private val prefsRepo: UserPreferencesRepository,
    private val releaseClient: GitHubReleaseClient,
    private val scope: CoroutineScope,
) {
    private val appContext = context.applicationContext
    private val updatesDir = File(appContext.cacheDir, "updates")

    private val _uiState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    private val _pendingUpdateRelease = MutableStateFlow<GitHubReleaseInfo?>(null)
    val pendingUpdateRelease: StateFlow<GitHubReleaseInfo?> = _pendingUpdateRelease.asStateFlow()

    private var downloadJob: Job? = null
    private var pendingAutoInstallOnResume = false

    fun cleanupStaleUpdateFiles() {
        scope.launch(Dispatchers.IO) {
            if (!updatesDir.exists()) return@launch
            updatesDir.listFiles()?.forEach { file ->
                val name = file.name
                if (name.endsWith(".part", ignoreCase = true)) {
                    file.delete()
                } else if (name.startsWith("Cadence-", ignoreCase = true) && name.endsWith(".apk", ignoreCase = true)) {
                    val ver = name.removePrefix("Cadence-").removePrefix("cadence-").removeSuffix(".apk")
                    if (!UpdateVersionComparator.isRemoteNewer(BuildConfig.VERSION_NAME, ver)) {
                        file.delete()
                    }
                }
            }
        }
    }

    fun checkForUpdates(
        force: Boolean,
        silentLaunchCheck: Boolean = false,
        onAvailableFromLaunch: ((GitHubReleaseInfo) -> Unit)? = null,
    ) {
        if (!force && !isNetworkConnected()) return
        if (_uiState.value is UpdateUiState.Downloading) return

        scope.launch {
            val prefs = prefsRepo.userPreferencesFlow.first()
            val now = System.currentTimeMillis()
            if (!force && (now - prefs.lastUpdateCheckEpochMs) < SIX_HOURS_MS) {
                return@launch
            }

            if (force) {
                _uiState.value = UpdateUiState.Checking
            }

            when (val result = releaseClient.fetchLatestRelease()) {
                is GitHubReleaseFetchResult.Success -> {
                    prefsRepo.setLastUpdateCheckEpochMs(System.currentTimeMillis())
                    val release = result.release
                    val newer = UpdateVersionComparator.isRemoteNewer(
                        currentVersion = BuildConfig.VERSION_NAME,
                        remoteVersion = release.normalizedVersion,
                    )
                    if (!newer) {
                        _pendingUpdateRelease.value = null
                        if (force) {
                            _uiState.value = UpdateUiState.UpToDate(System.currentTimeMillis())
                        } else {
                            _uiState.value = UpdateUiState.Idle
                        }
                        cleanupStaleUpdateFiles()
                    } else {
                        _pendingUpdateRelease.value = release
                        val cachedApk = cachedApkFileFor(release)
                        if (cachedApk.exists() && (release.apkSizeBytes <= 0L || cachedApk.length() == release.apkSizeBytes)) {
                            _uiState.value = if (canRequestPackageInstalls()) {
                                UpdateUiState.ReadyToInstall(cachedApk, release)
                            } else {
                                UpdateUiState.PermissionRequired(cachedApk, release)
                            }
                        } else {
                            _uiState.value = UpdateUiState.Available(release)
                        }
                        if (!silentLaunchCheck || release.normalizedVersion != prefs.skippedVersion) {
                            onAvailableFromLaunch?.invoke(release)
                        }
                    }
                }

                is GitHubReleaseFetchResult.Error -> {
                    if (force) {
                        _uiState.value = UpdateUiState.Error(message = result.message)
                    }
                }
            }
        }
    }

    fun startDownload(release: GitHubReleaseInfo) {
        downloadJob?.cancel()
        downloadJob = scope.launch {
            if (release.isSimulated) {
                val total = release.apkSizeBytes.coerceAtLeast(4_200_000L)
                val steps = 40
                for (step in 1..steps) {
                    if (!isActive) return@launch
                    val progress = step / steps.toFloat()
                    _uiState.value = UpdateUiState.Downloading(
                        release = release,
                        progress = progress,
                        downloadedBytes = (total * progress).toLong(),
                        totalBytes = total,
                    )
                    delay(55L)
                }
                val mockApk = File(updatesDir, "Cadence-${release.normalizedVersion}.apk")
                _uiState.value = UpdateUiState.ReadyToInstall(mockApk, release)
                return@launch
            }

            if (!isNetworkConnected()) {
                _uiState.value = UpdateUiState.Error(
                    message = "Connect to the internet to download v${release.normalizedVersion}.",
                    release = release,
                )
                return@launch
            }

            val partFile = File(updatesDir, "Cadence-${release.normalizedVersion}.apk.part")
            val finalApk = cachedApkFileFor(release)

            val downloadError = withContext(Dispatchers.IO) {
                var connection: HttpURLConnection? = null
                try {
                    if (!updatesDir.exists()) {
                        updatesDir.mkdirs()
                    }
                    if (partFile.exists()) {
                        partFile.delete()
                    }
                    if (finalApk.exists()) {
                        finalApk.delete()
                    }

                    connection = (URL(release.apkDownloadUrl).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 12_000
                        readTimeout = 20_000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "Cadence-Android/${BuildConfig.VERSION_NAME}")
                    }

                    val code = connection.responseCode
                    if (code !in 200..299) {
                        return@withContext "Download failed with HTTP $code."
                    }

                    val contentLength = connection.contentLengthLong
                    val expectedTotal = when {
                        contentLength > 0L -> contentLength
                        release.apkSizeBytes > 0L -> release.apkSizeBytes
                        else -> 0L
                    }

                    _uiState.value = UpdateUiState.Downloading(
                        release = release,
                        progress = 0f,
                        downloadedBytes = 0L,
                        totalBytes = expectedTotal,
                    )

                    var downloaded = 0L
                    var lastEmitMs = 0L
                    var lastPercent = -1

                    connection.inputStream.use { input ->
                        FileOutputStream(partFile).use { output ->
                            val buffer = ByteArray(8192)
                            while (isActive) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read

                                val nowMs = System.currentTimeMillis()
                                val pct = if (expectedTotal > 0L) {
                                    ((downloaded * 100L) / expectedTotal).toInt().coerceIn(0, 100)
                                } else {
                                    0
                                }
                                if ((nowMs - lastEmitMs) >= 80L || pct > lastPercent) {
                                    lastEmitMs = nowMs
                                    lastPercent = pct
                                    val frac = if (expectedTotal > 0L) {
                                        (downloaded.toFloat() / expectedTotal.toFloat()).coerceIn(0f, 1f)
                                    } else {
                                        0f
                                    }
                                    _uiState.value = UpdateUiState.Downloading(
                                        release = release,
                                        progress = frac,
                                        downloadedBytes = downloaded,
                                        totalBytes = expectedTotal,
                                    )
                                }
                            }
                            output.flush()
                        }
                    }

                    if (!isActive) {
                        partFile.delete()
                        return@withContext null
                    }

                    if (contentLength > 0L && downloaded != contentLength) {
                        partFile.delete()
                        return@withContext "Incomplete APK download ($downloaded / $contentLength bytes)."
                    }
                    if (downloaded <= 0L) {
                        partFile.delete()
                        return@withContext "Downloaded APK file was empty."
                    }

                    if (!partFile.renameTo(finalApk)) {
                        partFile.copyTo(finalApk, overwrite = true)
                        partFile.delete()
                    }
                    null
                } catch (c: CancellationException) {
                    partFile.delete()
                    throw c
                } catch (e: Exception) {
                    partFile.delete()
                    e.message ?: "Download interrupted. Check connection and retry."
                } finally {
                    connection?.disconnect()
                }
            }

            if (!isActive) return@launch
            if (downloadError != null) {
                _uiState.value = UpdateUiState.Error(message = downloadError, release = release)
                return@launch
            }

            if (canRequestPackageInstalls()) {
                _uiState.value = UpdateUiState.ReadyToInstall(finalApk, release)
                launchApkInstaller(finalApk)
            } else {
                _uiState.value = UpdateUiState.PermissionRequired(finalApk, release)
            }
        }
    }

    fun cancelDownload() {
        val current = _uiState.value
        downloadJob?.cancel()
        downloadJob = null
        if (current is UpdateUiState.Downloading) {
            File(updatesDir, "Cadence-${current.release.normalizedVersion}.apk.part").delete()
            _uiState.value = UpdateUiState.Available(current.release)
        }
    }

    fun requestInstallPermissionAndAutoResume() {
        pendingAutoInstallOnResume = true
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}"),
            )
        } else {
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${appContext.packageName}"),
            )
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { appContext.startActivity(intent) }
    }

    fun recheckInstallPermissionAndAutoLaunch() {
        val current = _uiState.value
        if (current is UpdateUiState.PermissionRequired && canRequestPackageInstalls()) {
            val wasPending = pendingAutoInstallOnResume
            pendingAutoInstallOnResume = false
            if (current.apkFile.exists()) {
                _uiState.value = UpdateUiState.ReadyToInstall(current.apkFile, current.release)
                if (wasPending) {
                    launchApkInstaller(current.apkFile)
                }
            } else {
                _uiState.value = UpdateUiState.Available(current.release)
            }
        } else if (current !is UpdateUiState.PermissionRequired) {
            pendingAutoInstallOnResume = false
        }
    }

    fun launchInstallerOrRequestPermission(apkFile: File, release: GitHubReleaseInfo) {
        if (release.isSimulated) return
        if (!apkFile.exists()) {
            _uiState.value = UpdateUiState.Available(release)
            return
        }
        if (canRequestPackageInstalls()) {
            launchApkInstaller(apkFile)
        } else {
            _uiState.value = UpdateUiState.PermissionRequired(apkFile, release)
        }
    }

    fun skipVersion(version: String) {
        scope.launch {
            prefsRepo.setSkippedVersion(version)
        }
        _pendingUpdateRelease.value = null
        _uiState.value = UpdateUiState.Idle
    }

    fun openSimulatedUpdateSheet(): GitHubReleaseInfo {
        downloadJob?.cancel()
        val mockRelease = simulatedRelease()
        _uiState.value = UpdateUiState.Available(mockRelease)
        return mockRelease
    }

    fun triggerTestUpdateNotification(): Boolean {
        val release = _pendingUpdateRelease.value ?: simulatedRelease()
        return UpdateNotificationHelper.showUpdateAvailableNotification(
            context = appContext,
            release = release,
        )
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    private fun launchApkInstaller(apkFile: File) {
        if (!apkFile.exists()) return
        runCatching {
            val uri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                apkFile,
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(installIntent)
        }
    }

    private fun cachedApkFileFor(release: GitHubReleaseInfo): File {
        return File(updatesDir, "Cadence-${release.normalizedVersion}.apk")
    }

    private fun isNetworkConnected(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    companion object {
        private const val SIX_HOURS_MS = 6L * 60L * 60L * 1000L

        fun simulatedRelease(): GitHubReleaseInfo = GitHubReleaseInfo(
            tagName = "v9.9.9",
            normalizedVersion = "9.9.9",
            releaseTitle = "Cadence v9.9.9 Preview",
            changelogBody = """
                * **Liquid Glass Edge Optics** — Real-time AGSL edge refraction and directional specular rim highlights across floating controls.
                * **Background Auto-Updater** — Seamless streaming APK downloads and one-tap in-place installation.
                * **120fps Tuning** — Smoother scroll physics and battery-smart Focus Shields.
            """.trimIndent(),
            publishedAtIso = "2026-12-15T12:00:00Z",
            htmlUrl = "",
            apkAssetName = "Cadence-v9.9.9.apk",
            apkDownloadUrl = "",
            apkSizeBytes = 4_520_000L,
            isSimulated = true,
        )
    }
}
