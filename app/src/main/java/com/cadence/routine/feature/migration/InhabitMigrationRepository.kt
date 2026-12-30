package com.cadence.routine.feature.migration

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.cadence.routine.BuildConfig
import com.cadence.routine.core.update.UpdateVersionComparator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Fetches latest Inhabit GitHub release metadata, streams its APK into the FileProvider
 * cache directory, checks installation state, and builds system install/launch/uninstall intents.
 */
class InhabitMigrationRepository(
    val githubOwner: String = BuildConfig.GITHUB_OWNER.ifBlank { "shreyansh-deb" },
) {
    val apiLatestUrl: String = "https://api.github.com/repos/$githubOwner/Inhabit/releases/latest"
    val fallbackReleaseUrl: String = "https://github.com/$githubOwner/Inhabit/releases/latest"

    suspend fun fetchLatestInhabitRelease(): InhabitReleaseLookupResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(apiLatestUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("User-Agent", "Cadence-Migrator/${BuildConfig.VERSION_NAME}")
            }

            val status = connection.responseCode
            if (status == 403 || status == 429) {
                return@withContext InhabitReleaseLookupResult.Failure(
                    message = "GitHub rate limit reached. Try again shortly or open Releases in your browser.",
                    fallbackReleaseUrl = fallbackReleaseUrl,
                )
            }
            if (status == 404) {
                return@withContext InhabitReleaseLookupResult.Failure(
                    message = "No Inhabit release was found yet. Open GitHub Releases to check manually.",
                    fallbackReleaseUrl = fallbackReleaseUrl,
                )
            }
            if (status !in 200..299) {
                return@withContext InhabitReleaseLookupResult.Failure(
                    message = "GitHub returned HTTP $status while looking up Inhabit.",
                    fallbackReleaseUrl = fallbackReleaseUrl,
                )
            }

            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parseLatestReleaseJson(body, fallbackReleaseUrl)
        } catch (_: IOException) {
            InhabitReleaseLookupResult.Failure(
                message = "Could not reach GitHub. Check your connection and retry.",
                fallbackReleaseUrl = fallbackReleaseUrl,
            )
        } catch (t: Exception) {
            InhabitReleaseLookupResult.Failure(
                message = t.message ?: "Could not read the Inhabit release details.",
                fallbackReleaseUrl = fallbackReleaseUrl,
            )
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun downloadInhabitApk(
        context: Context,
        release: InhabitReleaseInfo,
        onProgress: (bytesDownloaded: Long, totalBytes: Long, progress: Float) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates")
        val partFile = File(updatesDir, "Inhabit-latest.apk.part")
        val finalFile = File(updatesDir, "Inhabit-latest.apk")

        var connection: HttpURLConnection? = null
        try {
            if (!updatesDir.exists()) updatesDir.mkdirs()
            if (partFile.exists()) partFile.delete()
            if (finalFile.exists()) finalFile.delete()

            connection = (URL(release.apkUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 20_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Cadence-Migrator/${BuildConfig.VERSION_NAME}")
            }

            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(IOException("Download failed with HTTP $code."))
            }

            val contentLength = connection.contentLengthLong
            val expectedTotal = when {
                contentLength > 0L -> contentLength
                release.apkSizeBytes > 0L -> release.apkSizeBytes
                else -> 0L
            }

            onProgress(0L, expectedTotal, 0f)

            var downloaded = 0L
            var lastEmitMs = 0L
            var lastPercent = -1

            connection.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(8192)
                    while (currentCoroutineContext().isActive) {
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
                        if ((nowMs - lastEmitMs) >= PROGRESS_THROTTLE_MS || pct > lastPercent) {
                            lastEmitMs = nowMs
                            lastPercent = pct
                            val frac = if (expectedTotal > 0L) {
                                (downloaded.toFloat() / expectedTotal.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            onProgress(downloaded, expectedTotal, frac)
                        }
                    }
                    output.flush()
                }
            }

            if (!currentCoroutineContext().isActive) {
                partFile.delete()
                throw CancellationException("Download cancelled")
            }

            if (contentLength > 0L && downloaded != contentLength) {
                partFile.delete()
                return@withContext Result.failure(
                    IOException("Incomplete download ($downloaded of $contentLength bytes)."),
                )
            }
            if (downloaded <= 0L) {
                partFile.delete()
                return@withContext Result.failure(IOException("Downloaded APK was empty."))
            }

            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }
            onProgress(downloaded, expectedTotal.coerceAtLeast(downloaded), 1f)
            Result.success(finalFile)
        } catch (c: CancellationException) {
            partFile.delete()
            throw c
        } catch (e: Exception) {
            partFile.delete()
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }

    fun cleanupPartialDownload(context: Context) {
        val partFile = File(File(context.cacheDir, "updates"), "Inhabit-latest.apk.part")
        if (partFile.exists()) {
            partFile.delete()
        }
    }

    companion object {
        const val INHABIT_PACKAGE = "com.inhabit.app"
        private const val TIMEOUT_MS = 10_000
        private const val PROGRESS_THROTTLE_MS = 80L

        fun isInhabitInstalled(context: Context): Boolean = runCatching {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(INHABIT_PACKAGE, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(INHABIT_PACKAGE, 0)
            }
            true
        }.getOrDefault(false)

        fun canRequestPackageInstalls(context: Context): Boolean =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.packageManager.canRequestPackageInstalls()
            } else {
                true
            }

        fun buildInstallPermissionIntent(context: Context): Intent =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                )
            } else {
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}"),
                )
            }.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

        fun buildInstallApkIntent(context: Context, apkFile: File): Intent {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile,
            )
            return Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        fun buildOpenInhabitIntent(context: Context): Intent? =
            context.packageManager.getLaunchIntentForPackage(INHABIT_PACKAGE)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

        fun buildUninstallCadenceIntent(context: Context): Intent =
            Intent(Intent.ACTION_DELETE, Uri.parse("package:${context.packageName}")).apply {
                if (context !is android.app.Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }

        fun buildAppInfoIntent(context: Context): Intent =
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                if (context !is android.app.Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }

        fun buildOpenUrlIntent(url: String): Intent =
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

        /**
         * Pure-Kotlin GitHub latest-release JSON parser (runs directly on JVM unit tests).
         * Prefers assets matching `Inhabit-v*.apk`, falling back to the first `.apk` asset.
         */
        @Suppress("UNCHECKED_CAST")
        fun parseLatestReleaseJson(
            jsonText: String,
            fallbackReleaseUrl: String,
        ): InhabitReleaseLookupResult {
            if (jsonText.isBlank()) {
                return InhabitReleaseLookupResult.Failure(
                    message = "Release response was empty.",
                    fallbackReleaseUrl = fallbackReleaseUrl,
                )
            }
            val root = runCatching { JsonReader(jsonText).parseValue() }.getOrElse {
                return InhabitReleaseLookupResult.Failure(
                    message = "Could not parse GitHub release metadata.",
                    fallbackReleaseUrl = fallbackReleaseUrl,
                )
            } as? Map<String, Any?> ?: return InhabitReleaseLookupResult.Failure(
                message = "Unexpected GitHub release payload.",
                fallbackReleaseUrl = fallbackReleaseUrl,
            )

            if ((root["draft"] as? Boolean) == true) {
                return InhabitReleaseLookupResult.Failure(
                    message = "Latest Inhabit release is still a draft.",
                    fallbackReleaseUrl = fallbackReleaseUrl,
                )
            }

            val tagName = (root["tag_name"] as? String)?.trim().orEmpty()
            val normalizedVersion = UpdateVersionComparator.normalizeVersion(tagName)
            if (normalizedVersion.isBlank()) {
                return InhabitReleaseLookupResult.Failure(
                    message = "Latest Inhabit release is missing a version tag.",
                    fallbackReleaseUrl = fallbackReleaseUrl,
                )
            }

            val htmlUrl = (root["html_url"] as? String)?.trim().orEmpty()
                .ifBlank { fallbackReleaseUrl }

            val assets = (root["assets"] as? List<Any?>).orEmpty()
            var preferred: InhabitReleaseInfo? = null
            var fallbackApk: InhabitReleaseInfo? = null

            for (entry in assets) {
                val map = entry as? Map<String, Any?> ?: continue
                val name = (map["name"] as? String)?.trim().orEmpty()
                val url = (map["browser_download_url"] as? String)?.trim().orEmpty()
                val size = (map["size"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
                if (!name.endsWith(".apk", ignoreCase = true) || url.isBlank()) continue

                val candidate = InhabitReleaseInfo(
                    versionName = normalizedVersion,
                    apkAssetName = name,
                    apkUrl = url,
                    apkSizeBytes = size,
                    releasePageUrl = htmlUrl,
                )
                if (name.startsWith("Inhabit-v", ignoreCase = true)) {
                    preferred = candidate
                    break
                } else if (fallbackApk == null) {
                    fallbackApk = candidate
                }
            }

            val chosen = preferred ?: fallbackApk
                ?: return InhabitReleaseLookupResult.Failure(
                    message = "Inhabit v$normalizedVersion does not have an APK attached yet.",
                    fallbackReleaseUrl = htmlUrl,
                )
            return InhabitReleaseLookupResult.Success(chosen)
        }

        private class JsonReader(private val input: String) {
            private var pos = 0

            fun parseValue(): Any? {
                skipWs()
                if (pos >= input.length) error("Unexpected EOF")
                return when (input[pos]) {
                    '{' -> parseObject()
                    '[' -> parseArray()
                    '"' -> parseString()
                    't' -> parseLiteral("true", true)
                    'f' -> parseLiteral("false", false)
                    'n' -> parseLiteral("null", null)
                    '-', in '0'..'9' -> parseNumber()
                    else -> error("Unexpected char '${input[pos]}' at $pos")
                }
            }

            private fun parseObject(): Map<String, Any?> {
                pos++
                val map = LinkedHashMap<String, Any?>()
                skipWs()
                if (pos < input.length && input[pos] == '}') {
                    pos++
                    return map
                }
                while (true) {
                    skipWs()
                    val key = parseString()
                    skipWs()
                    expect(':')
                    val value = parseValue()
                    map[key] = value
                    skipWs()
                    if (pos >= input.length) error("Unterminated object")
                    when (input[pos]) {
                        ',' -> pos++
                        '}' -> { pos++; return map }
                        else -> error("Expected , or } at $pos")
                    }
                }
            }

            private fun parseArray(): List<Any?> {
                pos++
                val list = ArrayList<Any?>()
                skipWs()
                if (pos < input.length && input[pos] == ']') {
                    pos++
                    return list
                }
                while (true) {
                    list.add(parseValue())
                    skipWs()
                    if (pos >= input.length) error("Unterminated array")
                    when (input[pos]) {
                        ',' -> pos++
                        ']' -> { pos++; return list }
                        else -> error("Expected , or ] at $pos")
                    }
                }
            }

            private fun parseString(): String {
                expect('"')
                val sb = StringBuilder()
                while (pos < input.length) {
                    val ch = input[pos++]
                    when (ch) {
                        '"' -> return sb.toString()
                        '\\' -> {
                            if (pos >= input.length) error("Unterminated escape")
                            when (val esc = input[pos++]) {
                                '"', '\\', '/' -> sb.append(esc)
                                'b' -> sb.append('\b')
                                'f' -> sb.append('\u000C')
                                'n' -> sb.append('\n')
                                'r' -> sb.append('\r')
                                't' -> sb.append('\t')
                                'u' -> {
                                    if (pos + 4 > input.length) error("Bad unicode escape")
                                    val hex = input.substring(pos, pos + 4)
                                    sb.append(hex.toInt(16).toChar())
                                    pos += 4
                                }
                                else -> error("Bad escape \\$esc")
                            }
                        }
                        else -> sb.append(ch)
                    }
                }
                error("Unterminated string")
            }

            private fun parseNumber(): Number {
                val start = pos
                if (input[pos] == '-') pos++
                while (pos < input.length && input[pos] in '0'..'9') pos++
                var isFloat = false
                if (pos < input.length && input[pos] == '.') {
                    isFloat = true
                    pos++
                    while (pos < input.length && input[pos] in '0'..'9') pos++
                }
                if (pos < input.length && (input[pos] == 'e' || input[pos] == 'E')) {
                    isFloat = true
                    pos++
                    if (pos < input.length && (input[pos] == '+' || input[pos] == '-')) pos++
                    while (pos < input.length && input[pos] in '0'..'9') pos++
                }
                val token = input.substring(start, pos)
                return if (isFloat) token.toDouble() else token.toLong()
            }

            private fun parseLiteral(lit: String, value: Any?): Any? {
                if (!input.startsWith(lit, pos)) error("Expected $lit at $pos")
                pos += lit.length
                return value
            }

            private fun expect(c: Char) {
                if (pos >= input.length || input[pos] != c) error("Expected '$c' at $pos")
                pos++
            }

            private fun skipWs() {
                while (pos < input.length && input[pos] <= ' ') pos++
            }
        }
    }
}
