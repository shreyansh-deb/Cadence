package com.cadence.routine.feature.migration

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class InhabitMigrationTest {

    private val testDispatcher = StandardTestDispatcher()
    private val fallbackUrl = "https://github.com/shreyansh-deb/Inhabit/releases/latest"

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun parsePrefersInhabitVersionedApkAndIgnoresNonApkAssets() {
        val json = """
            {
              "tag_name": "v1.4.0",
              "draft": false,
              "html_url": "https://github.com/shreyansh-deb/Inhabit/releases/tag/v1.4.0",
              "assets": [
                {
                  "name": "checksums.txt",
                  "size": 120,
                  "browser_download_url": "https://example.com/checksums.txt"
                },
                {
                  "name": "app-generic.apk",
                  "size": 4000000,
                  "browser_download_url": "https://example.com/app-generic.apk"
                },
                {
                  "name": "Inhabit-v1.4.0.apk",
                  "size": 4989780,
                  "browser_download_url": "https://example.com/Inhabit-v1.4.0.apk"
                }
              ]
            }
        """.trimIndent()

        val result = InhabitMigrationRepository.parseLatestReleaseJson(json, fallbackUrl)
        assertTrue(result is InhabitReleaseLookupResult.Success)
        val release = (result as InhabitReleaseLookupResult.Success).release
        assertEquals("1.4.0", release.versionName)
        assertEquals("Inhabit-v1.4.0.apk", release.apkAssetName)
        assertEquals(4989780L, release.apkSizeBytes)
        assertEquals("https://example.com/Inhabit-v1.4.0.apk", release.apkUrl)
    }

    @Test
    fun parseFallsBackToFirstApkWhenPreferredPrefixMissing() {
        val json = """
            {
              "tag_name": "v1.4.1",
              "draft": false,
              "assets": [
                { "name": "notes.md", "size": 50, "browser_download_url": "https://example.com/notes.md" },
                { "name": "release-signed.apk", "size": 5000000, "browser_download_url": "https://example.com/release-signed.apk" }
              ]
            }
        """.trimIndent()

        val result = InhabitMigrationRepository.parseLatestReleaseJson(json, fallbackUrl)
        assertTrue(result is InhabitReleaseLookupResult.Success)
        val release = (result as InhabitReleaseLookupResult.Success).release
        assertEquals("release-signed.apk", release.apkAssetName)
        assertEquals(fallbackUrl, release.releasePageUrl)
    }

    @Test
    fun parseHandlesMissingAssetsDraftsAndBadJsonGracefully() {
        val noApkJson = """{"tag_name":"v1.4.0","draft":false,"assets":[{"name":"notes.txt","size":10,"browser_download_url":"https://example.com/n"}]}"""
        assertTrue(InhabitMigrationRepository.parseLatestReleaseJson(noApkJson, fallbackUrl) is InhabitReleaseLookupResult.Failure)

        val draftJson = """{"tag_name":"v1.4.0","draft":true,"assets":[]}"""
        assertTrue(InhabitMigrationRepository.parseLatestReleaseJson(draftJson, fallbackUrl) is InhabitReleaseLookupResult.Failure)

        assertTrue(InhabitMigrationRepository.parseLatestReleaseJson("", fallbackUrl) is InhabitReleaseLookupResult.Failure)
        assertTrue(InhabitMigrationRepository.parseLatestReleaseJson("{broken", fallbackUrl) is InhabitReleaseLookupResult.Failure)
    }

    @Test
    fun stateTransitionsCoverPermissionHandoffAutoInstallAndInstalledDetection() = runTest(testDispatcher) {
        var installed = false
        var canInstall = false
        var launchedFile: File? = null
        var pausedCalls = mutableListOf<Boolean>()
        val fakeApk = File("/tmp/Inhabit-latest.apk")

        val vm = InhabitMigrationViewModel(
            fallbackReleaseUrl = fallbackUrl,
            checkInstalled = { installed },
            canInstallPackages = { canInstall },
            fetchLatestRelease = {
                InhabitReleaseLookupResult.Success(
                    InhabitReleaseInfo(
                        versionName = "1.4.0",
                        apkAssetName = "Inhabit-v1.4.0.apk",
                        apkUrl = "https://example.com/Inhabit-v1.4.0.apk",
                        apkSizeBytes = 4_989_780L,
                        releasePageUrl = fallbackUrl,
                    ),
                )
            },
            downloadApk = { _, onProgress ->
                onProgress(2_500_000L, 4_989_780L, 0.5f)
                onProgress(4_989_780L, 4_989_780L, 1.0f)
                Result.success(fakeApk)
            },
            launchInstaller = { launchedFile = it },
            onAutoPauseCadenceReminders = { pausedCalls.add(it) },
        )

        assertTrue(vm.state.value is InhabitMigrationState.CheckingRelease)
        advanceUntilIdle()
        assertTrue(vm.state.value is InhabitMigrationState.Ready)

        vm.startDownload()
        advanceUntilIdle()
        assertTrue(vm.state.value is InhabitMigrationState.NeedsInstallPermission)
        assertEquals(null, launchedFile)

        // User grants install permission and returns to Cadence
        canInstall = true
        vm.onResume()
        assertTrue(vm.state.value is InhabitMigrationState.ReadyToInstall)
        assertEquals(fakeApk, launchedFile)

        // User finishes installing Inhabit and returns to Cadence
        installed = true
        vm.onResume()
        assertTrue(vm.state.value is InhabitMigrationState.Installed)
        assertTrue(vm.remindersPaused.value)
        assertEquals(listOf(true), pausedCalls)
    }

    @Test
    fun stateTransitionsCoverErrorRetryAndCancelBackToReady() = runTest(testDispatcher) {
        var shouldFailFetch = true
        val gate = CompletableDeferred<Result<File>>()
        var cleaned = false

        val vm = InhabitMigrationViewModel(
            fallbackReleaseUrl = fallbackUrl,
            checkInstalled = { false },
            canInstallPackages = { true },
            fetchLatestRelease = {
                if (shouldFailFetch) {
                    InhabitReleaseLookupResult.Failure("Offline", fallbackUrl)
                } else {
                    InhabitReleaseLookupResult.Success(
                        InhabitReleaseInfo(
                            versionName = "1.4.0",
                            apkAssetName = "Inhabit-v1.4.0.apk",
                            apkUrl = "https://example.com/Inhabit-v1.4.0.apk",
                            apkSizeBytes = 1000L,
                            releasePageUrl = fallbackUrl,
                        ),
                    )
                }
            },
            downloadApk = { _, _ -> gate.await() },
            cleanupPartialDownload = { cleaned = true },
        )

        advanceUntilIdle()
        val errorState = vm.state.value as InhabitMigrationState.Error
        assertEquals("Offline", errorState.message)
        assertEquals(fallbackUrl, errorState.fallbackReleaseUrl)

        shouldFailFetch = false
        vm.refreshRelease()
        advanceUntilIdle()
        assertTrue(vm.state.value is InhabitMigrationState.Ready)

        vm.startDownload()
        testDispatcher.scheduler.runCurrent()
        assertTrue(vm.state.value is InhabitMigrationState.Downloading)

        vm.cancelDownload()
        advanceUntilIdle()
        assertTrue(cleaned)
        assertTrue(vm.state.value is InhabitMigrationState.Ready)
    }

    @Test
    fun installedOnLaunchSkipsReleaseCheckAndAutoPausesReminders() = runTest(testDispatcher) {
        var fetchCalled = false
        val pausedCalls = mutableListOf<Boolean>()
        val vm = InhabitMigrationViewModel(
            fallbackReleaseUrl = fallbackUrl,
            checkInstalled = { true },
            canInstallPackages = { true },
            fetchLatestRelease = {
                fetchCalled = true
                InhabitReleaseLookupResult.Failure("Should not run", fallbackUrl)
            },
            downloadApk = { _, _ -> throw CancellationException() },
            onAutoPauseCadenceReminders = { pausedCalls.add(it) },
        )
        advanceUntilIdle()
        assertTrue(vm.state.value is InhabitMigrationState.Installed)
        assertEquals(false, fetchCalled)
        assertEquals(listOf(true), pausedCalls)
    }
}
