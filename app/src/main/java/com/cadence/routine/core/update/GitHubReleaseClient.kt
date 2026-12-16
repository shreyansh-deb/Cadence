package com.cadence.routine.core.update

import androidx.compose.runtime.Immutable
import com.cadence.routine.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

@Immutable
data class GitHubReleaseInfo(
    val tagName: String,
    val normalizedVersion: String,
    val releaseTitle: String,
    val changelogBody: String,
    val publishedAtIso: String,
    val htmlUrl: String,
    val apkAssetName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val isSimulated: Boolean = false,
)

sealed interface GitHubReleaseFetchResult {
    data class Success(val release: GitHubReleaseInfo) : GitHubReleaseFetchResult
    data class Error(val message: String, val isNetworkOrRateLimit: Boolean = false) : GitHubReleaseFetchResult
}

/**
 * Lightweight GitHub Releases client backed by [HttpURLConnection] and [org.json.JSONObject].
 */
class GitHubReleaseClient(
    private val owner: String = BuildConfig.GITHUB_OWNER,
    private val repo: String = BuildConfig.GITHUB_REPO,
    private val currentVersion: String = BuildConfig.VERSION_NAME,
) {

    suspend fun fetchLatestRelease(): GitHubReleaseFetchResult = withContext(Dispatchers.IO) {
        if (owner.isBlank() || repo.isBlank()) {
            return@withContext GitHubReleaseFetchResult.Error(
                message = "Update repository is not configured for this build.",
            )
        }

        var connection: HttpURLConnection? = null
        try {
            val endpoint = URL("https://api.github.com/repos/$owner/$repo/releases/latest")
            connection = (endpoint.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("User-Agent", "Cadence-Android/$currentVersion")
            }

            val status = connection.responseCode
            if (status == 403 || status == 429) {
                return@withContext GitHubReleaseFetchResult.Error(
                    message = "GitHub rate limit reached. Try checking again shortly.",
                    isNetworkOrRateLimit = true,
                )
            }
            if (status == 404) {
                return@withContext GitHubReleaseFetchResult.Error(
                    message = "No published releases are available yet.",
                )
            }
            if (status !in 200..299) {
                return@withContext GitHubReleaseFetchResult.Error(
                    message = "GitHub returned HTTP $status while checking for updates.",
                    isNetworkOrRateLimit = true,
                )
            }

            val bodyText = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(bodyText)
            if (json.optBoolean("draft", false)) {
                return@withContext GitHubReleaseFetchResult.Error(
                    message = "No public release is published yet.",
                )
            }

            val tagName = json.optString("tag_name").trim()
            val normalizedVersion = UpdateVersionComparator.normalizeVersion(tagName)
            if (normalizedVersion.isBlank() || UpdateVersionComparator.parse(normalizedVersion) == null) {
                return@withContext GitHubReleaseFetchResult.Error(
                    message = "Latest release tag ($tagName) is not a valid version.",
                )
            }

            val assets = json.optJSONArray("assets")
            var chosenApkName: String? = null
            var chosenApkUrl: String? = null
            var chosenApkSize = 0L

            if (assets != null) {
                var fallbackIdx = -1
                for (i in 0 until assets.length()) {
                    val item = assets.optJSONObject(i) ?: continue
                    val name = item.optString("name").trim()
                    val url = item.optString("browser_download_url").trim()
                    if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                        if (name.startsWith("Cadence-", ignoreCase = true)) {
                            chosenApkName = name
                            chosenApkUrl = url
                            chosenApkSize = item.optLong("size", 0L).coerceAtLeast(0L)
                            break
                        } else if (fallbackIdx == -1) {
                            fallbackIdx = i
                        }
                    }
                }
                if (chosenApkUrl == null && fallbackIdx >= 0) {
                    val item = assets.getJSONObject(fallbackIdx)
                    chosenApkName = item.optString("name").trim()
                    chosenApkUrl = item.optString("browser_download_url").trim()
                    chosenApkSize = item.optLong("size", 0L).coerceAtLeast(0L)
                }
            }

            if (chosenApkName.isNullOrBlank() || chosenApkUrl.isNullOrBlank()) {
                return@withContext GitHubReleaseFetchResult.Error(
                    message = "Release v$normalizedVersion has no APK download attached yet.",
                )
            }

            val releaseTitle = json.optString("name").trim().ifBlank { "Cadence v$normalizedVersion" }
            val releaseBody = json.optString("body").trim()
            val publishedAt = json.optString("published_at").trim()
            val htmlUrl = json.optString("html_url").trim()

            GitHubReleaseFetchResult.Success(
                GitHubReleaseInfo(
                    tagName = tagName,
                    normalizedVersion = normalizedVersion,
                    releaseTitle = releaseTitle,
                    changelogBody = releaseBody,
                    publishedAtIso = publishedAt,
                    htmlUrl = htmlUrl,
                    apkAssetName = chosenApkName,
                    apkDownloadUrl = chosenApkUrl,
                    apkSizeBytes = chosenApkSize,
                    isSimulated = false,
                ),
            )
        } catch (_: IOException) {
            GitHubReleaseFetchResult.Error(
                message = "Could not connect to GitHub. Check your internet connection.",
                isNetworkOrRateLimit = true,
            )
        } catch (t: Exception) {
            GitHubReleaseFetchResult.Error(
                message = t.message ?: "Unable to parse release details.",
            )
        } finally {
            connection?.disconnect()
        }
    }

    companion object {
        private const val TIMEOUT_MS = 10_000
    }
}
