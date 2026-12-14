package com.cadence.routine.core.shield

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.util.LruCache
import android.view.inputmethod.InputMethodManager
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

@Immutable
data class InstalledAppInfo(
    val packageName: String,
    val label: String,
)

/**
 * Enumerates user-launchable Android applications using manifest `<queries>` (no `QUERY_ALL_PACKAGES`),
 * excludes Cadence itself and active Home launchers, and memoizes labels + 96px app icons in memory.
 */
class InstalledAppsRepository(context: Context) {

    private val appContext = context.applicationContext
    private val pm = appContext.packageManager
    private val iconCache = LruCache<String, ImageBitmap>(120)
    private val labelCache = ConcurrentHashMap<String, String>()

    @Volatile
    private var cachedApps: List<InstalledAppInfo>? = null

    suspend fun getLaunchableApps(forceRefresh: Boolean = false): List<InstalledAppInfo> {
        cachedApps?.let { if (!forceRefresh) return it }
        return withContext(Dispatchers.IO) {
            val launcherPkgs = getLauncherPackages()
            val selfPkg = appContext.packageName
            val queryIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = queryActivities(queryIntent)

            val uniqueByPackage = LinkedHashMap<String, InstalledAppInfo>(resolved.size)
            for (info in resolved) {
                val pkg = info.activityInfo?.packageName ?: continue
                if (pkg == selfPkg || pkg in launcherPkgs) continue
                if (!uniqueByPackage.containsKey(pkg)) {
                    val label = runCatching { info.loadLabel(pm).toString().trim() }
                        .getOrNull()
                        .orEmpty()
                        .ifEmpty { pkg }
                    labelCache[pkg] = label
                    uniqueByPackage[pkg] = InstalledAppInfo(
                        packageName = pkg,
                        label = label,
                    )
                }
            }

            val sorted = uniqueByPackage.values
                .sortedBy { it.label.lowercase(Locale.ROOT) }
            cachedApps = sorted
            sorted
        }
    }

    fun getAppLabel(packageName: String): String {
        labelCache[packageName]?.let { return it }
        val resolved = runCatching {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(appInfo).toString().trim()
        }.getOrNull().orEmpty().ifEmpty { packageName }
        labelCache[packageName] = resolved
        return resolved
    }

    fun getCachedIcon(packageName: String): ImageBitmap? = iconCache.get(packageName)

    suspend fun loadAppIcon(packageName: String): ImageBitmap? {
        iconCache.get(packageName)?.let { return it }
        return withContext(Dispatchers.IO) {
            iconCache.get(packageName)?.let { return@withContext it }
            val loaded = runCatching {
                val drawable = pm.getApplicationIcon(packageName)
                val sizePx = 96
                val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
                bitmap.asImageBitmap()
            }.getOrNull()
            if (loaded != null) {
                iconCache.put(packageName, loaded)
            }
            loaded
        }
    }

    fun getLauncherPackages(): Set<String> {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val out = HashSet<String>()
        runCatching {
            val defaultResolve = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.resolveActivity(homeIntent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            defaultResolve?.activityInfo?.packageName?.let { out.add(it) }

            for (info in queryActivities(homeIntent)) {
                info.activityInfo?.packageName?.let { out.add(it) }
            }
        }
        return out
    }

    fun getActiveInputMethodPackages(): Set<String> {
        return runCatching {
            val imm = appContext.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.enabledInputMethodList
                ?.mapNotNull { it.packageName }
                ?.toSet()
                ?: emptySet()
        }.getOrDefault(emptySet())
    }

    private fun queryActivities(intent: Intent): List<ResolveInfo> {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
        }.getOrDefault(emptyList())
    }
}
