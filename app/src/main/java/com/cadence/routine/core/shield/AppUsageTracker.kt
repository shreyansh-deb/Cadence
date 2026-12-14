package com.cadence.routine.core.shield

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import com.cadence.routine.core.permissions.CadencePermissions
import java.time.Instant
import java.time.ZoneId

data class UsageEventSample(
    val packageName: String,
    val eventType: Int,
    val timeStamp: Long,
)

/**
 * Accurate `UsageStatsManager.queryEvents` foreground detector & midnight-to-now duration accumulator.
 * Sums exact RESUMED -> PAUSED/STOPPED pairs from local `00:00` rather than coarse `queryUsageStats`
 * buckets that bleed across midnight boundaries.
 */
object AppUsageTracker {

    fun hasUsageStatsPermission(context: Context): Boolean =
        CadencePermissions.hasUsageAccessPermission(context)

    fun getForegroundPackage(
        context: Context,
        lookbackMs: Long = 10_000L,
        nowMillis: Long = System.currentTimeMillis(),
    ): String? {
        if (!hasUsageStatsPermission(context)) return null
        val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return null

        return runCatching {
            val events = manager.queryEvents((nowMillis - lookbackMs).coerceAtLeast(0L), nowMillis)
                ?: return@runCatching null
            val event = UsageEvents.Event()
            var latestPkg: String? = null
            var latestTs = -1L

            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (isForegroundResume(event.eventType) && event.timeStamp >= latestTs) {
                    val pkg = event.packageName
                    if (!pkg.isNullOrBlank()) {
                        latestTs = event.timeStamp
                        latestPkg = pkg
                    }
                }
            }
            latestPkg
        }.getOrNull()
    }

    fun getTodayUsageMillis(
        context: Context,
        packages: Set<String>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        nowMillis: Long = System.currentTimeMillis(),
    ): Map<String, Long> {
        if (packages.isEmpty() || !hasUsageStatsPermission(context)) return emptyMap()
        val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return emptyMap()

        val dayStartMs = Instant.ofEpochMilli(nowMillis)
            .atZone(zoneId)
            .toLocalDate()
            .atStartOfDay(zoneId)
            .toInstant()
            .toEpochMilli()

        val collected = ArrayList<UsageEventSample>()
        runCatching {
            val events = manager.queryEvents(dayStartMs, nowMillis) ?: return emptyMap()
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val pkg = event.packageName ?: continue
                if (pkg in packages || isForegroundResume(event.eventType)) {
                    collected += UsageEventSample(
                        packageName = pkg,
                        eventType = event.eventType,
                        timeStamp = event.timeStamp,
                    )
                }
            }
        }.onFailure {
            return emptyMap()
        }

        return computeUsageMillisFromEvents(
            events = collected,
            targetPackages = packages,
            dayStartMs = dayStartMs,
            nowMs = nowMillis,
        )
    }

    internal fun computeUsageMillisFromEvents(
        events: List<UsageEventSample>,
        targetPackages: Set<String>,
        dayStartMs: Long,
        nowMs: Long,
    ): Map<String, Long> {
        if (targetPackages.isEmpty() || nowMs <= dayStartMs) return emptyMap()

        val totals = HashMap<String, Long>(targetPackages.size)
        val activeStartByPkg = HashMap<String, Long>()
        var currentForegroundPkg: String? = null

        val sorted = events.sortedBy { it.timeStamp }
        for (ev in sorted) {
            val ts = ev.timeStamp.coerceIn(dayStartMs, nowMs)
            when {
                isForegroundResume(ev.eventType) -> {
                    val prev = currentForegroundPkg
                    if (prev != null && prev != ev.packageName) {
                        activeStartByPkg.remove(prev)?.let { startedAt ->
                            if (prev in targetPackages) {
                                totals[prev] = (totals[prev] ?: 0L) + (ts - startedAt).coerceAtLeast(0L)
                            }
                        }
                    }
                    currentForegroundPkg = ev.packageName
                    if (ev.packageName in targetPackages && !activeStartByPkg.containsKey(ev.packageName)) {
                        activeStartByPkg[ev.packageName] = ts
                    }
                }

                isForegroundPauseOrStop(ev.eventType) -> {
                    activeStartByPkg.remove(ev.packageName)?.let { startedAt ->
                        if (ev.packageName in targetPackages) {
                            totals[ev.packageName] =
                                (totals[ev.packageName] ?: 0L) + (ts - startedAt).coerceAtLeast(0L)
                        }
                    }
                    if (currentForegroundPkg == ev.packageName) {
                        currentForegroundPkg = null
                    }
                }
            }
        }

        // Flush any tracked package still active at `nowMs`
        for ((pkg, startedAt) in activeStartByPkg) {
            if (pkg in targetPackages) {
                totals[pkg] = (totals[pkg] ?: 0L) + (nowMs - startedAt).coerceAtLeast(0L)
            }
        }

        return totals
    }

    private fun isForegroundResume(eventType: Int): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            eventType == UsageEvents.Event.ACTIVITY_RESUMED
        } else {
            @Suppress("DEPRECATION")
            eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
        }
    }

    private fun isForegroundPauseOrStop(eventType: Int): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            eventType == UsageEvents.Event.ACTIVITY_PAUSED ||
                eventType == UsageEvents.Event.ACTIVITY_STOPPED
        } else {
            @Suppress("DEPRECATION")
            eventType == UsageEvents.Event.MOVE_TO_BACKGROUND
        }
    }
}
