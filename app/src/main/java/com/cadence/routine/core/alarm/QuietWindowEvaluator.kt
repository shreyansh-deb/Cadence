package com.cadence.routine.core.alarm

import android.content.Context
import androidx.compose.runtime.Immutable
import com.cadence.routine.CadenceApplication
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.QuietWindowDao
import com.cadence.routine.data.local.entity.FrozenReminderEntity
import com.cadence.routine.data.local.entity.QuietAfterWindowPolicy
import com.cadence.routine.data.local.entity.QuietWindowEntity
import com.cadence.routine.data.preferences.UserPreferences
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class QuietTriggerDisposition {
    FIRE_NORMALLY,
    DROP,
    HOLD_FOR_WINDOW_END,
}

@Immutable
data class ActiveQuietState(
    val isActive: Boolean = false,
    val label: String = "",
    val effectivePolicy: QuietAfterWindowPolicy = QuietAfterWindowPolicy.DROP,
    val endsAtEpochMs: Long = 0L,
    val isManual: Boolean = false,
    val isManualExpired: Boolean = false,
    val activeWindowNames: List<String> = emptyList(),
)

private data class ActiveQuietSource(
    val label: String,
    val policy: QuietAfterWindowPolicy,
    val endsAtEpochMs: Long,
    val isManual: Boolean,
)

/**
 * Pure evaluator resolving scheduled [QuietWindowEntity] spans (including overnight
 * weekday wrap-around), timed/manual pauses, and overlap precedence where `DROP`
 * strictly overrides `HOLD_AND_RESUME`.
 */
object QuietWindowEvaluator {

    private val hhmmFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    fun evaluate(
        windows: List<QuietWindowEntity>,
        manualPauseEnabled: Boolean,
        manualPauseUntilEpochMs: Long,
        manualPausePolicy: String,
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): ActiveQuietState {
        val nowZdt = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId)
        val today = nowZdt.toLocalDate()
        val nowMinute = nowZdt.hour * 60 + nowZdt.minute

        val isManualExpired = manualPauseEnabled &&
            manualPauseUntilEpochMs > 0L &&
            nowEpochMs >= manualPauseUntilEpochMs
        val isManualActive = manualPauseEnabled && !isManualExpired

        val activeSources = mutableListOf<ActiveQuietSource>()
        if (isManualActive) {
            val parsedManualPolicy = runCatching {
                QuietAfterWindowPolicy.valueOf(manualPausePolicy)
            }.getOrDefault(QuietAfterWindowPolicy.DROP)
            activeSources += ActiveQuietSource(
                label = "Reminders Paused",
                policy = parsedManualPolicy,
                endsAtEpochMs = manualPauseUntilEpochMs.coerceAtLeast(0L),
                isManual = true,
            )
        }

        val todayBit = HabitEntity.dayBit(today.dayOfWeek)
        val yesterdayBit = HabitEntity.dayBit(today.minusDays(1).dayOfWeek)

        for (window in windows) {
            if (!window.isEnabled || window.daysOfWeekMask == 0) continue
            val start = window.startMinuteOfDay.coerceIn(0, 23 * 60 + 59)
            val end = window.endMinuteOfDay.coerceIn(0, 23 * 60 + 59)
            if (start == end) continue

            val endMillis: Long? = if (start < end) {
                // Same-day window: inclusive start, exclusive end
                if ((window.daysOfWeekMask and todayBit) != 0 && nowMinute in start until end) {
                    today.atStartOfDay(zoneId)
                        .plusMinutes(end.toLong())
                        .toInstant()
                        .toEpochMilli()
                } else {
                    null
                }
            } else {
                // Overnight wrap-around (start > end): check today's bit after start, yesterday's bit before end
                when {
                    nowMinute >= start && (window.daysOfWeekMask and todayBit) != 0 -> {
                        today.plusDays(1)
                            .atStartOfDay(zoneId)
                            .plusMinutes(end.toLong())
                            .toInstant()
                            .toEpochMilli()
                    }

                    nowMinute < end && (window.daysOfWeekMask and yesterdayBit) != 0 -> {
                        today.atStartOfDay(zoneId)
                            .plusMinutes(end.toLong())
                            .toInstant()
                            .toEpochMilli()
                    }

                    else -> null
                }
            }

            if (endMillis != null && endMillis > nowEpochMs) {
                activeSources += ActiveQuietSource(
                    label = window.name.removePrefix(QuietWindowEntity.TEST_WINDOW_PREFIX).ifBlank { window.name },
                    policy = window.resolvedPolicy(),
                    endsAtEpochMs = endMillis,
                    isManual = false,
                )
            }
        }

        if (activeSources.isEmpty()) {
            return ActiveQuietState(
                isActive = false,
                isManualExpired = isManualExpired,
            )
        }

        // DROP always overrides HOLD_AND_RESUME; endsAtEpochMs resolves to latest active boundary
        val hasDrop = activeSources.any { it.policy == QuietAfterWindowPolicy.DROP }
        val effectivePolicy = if (hasDrop) {
            QuietAfterWindowPolicy.DROP
        } else {
            QuietAfterWindowPolicy.HOLD_AND_RESUME
        }
        val latestFiniteEnd = activeSources.mapNotNull { source ->
            source.endsAtEpochMs.takeIf { it > 0L }
        }.maxOrNull() ?: 0L

        val primarySource = activeSources.firstOrNull { !it.isManual && it.policy == effectivePolicy }
            ?: activeSources.firstOrNull { !it.isManual }
            ?: activeSources.first()

        return ActiveQuietState(
            isActive = true,
            label = primarySource.label,
            effectivePolicy = effectivePolicy,
            endsAtEpochMs = latestFiniteEnd,
            isManual = activeSources.any { it.isManual },
            isManualExpired = isManualExpired,
            activeWindowNames = activeSources.filter { !it.isManual }.map { it.label }.distinct(),
        )
    }

    fun resolveTriggerDisposition(
        quietState: ActiveQuietState,
        isTestTrigger: Boolean,
        forceBypassFreeze: Boolean,
    ): QuietTriggerDisposition {
        if (isTestTrigger && forceBypassFreeze) {
            return QuietTriggerDisposition.FIRE_NORMALLY
        }
        if (!quietState.isActive) {
            return QuietTriggerDisposition.FIRE_NORMALLY
        }
        return when (quietState.effectivePolicy) {
            QuietAfterWindowPolicy.DROP -> QuietTriggerDisposition.DROP
            QuietAfterWindowPolicy.HOLD_AND_RESUME -> QuietTriggerDisposition.HOLD_FOR_WINDOW_END
        }
    }

    suspend fun evaluateCurrent(
        context: Context,
        prefs: UserPreferences? = null,
        quietWindowDao: QuietWindowDao? = null,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): ActiveQuietState {
        val app = context.applicationContext as? CadenceApplication
        val resolvedPrefs = prefs
            ?: app?.container?.userPreferencesRepository?.userPreferencesFlow?.first()
            ?: UserPreferences()
        val resolvedDao = quietWindowDao ?: app?.container?.database?.quietWindowDao()
        val enabledWindows = resolvedDao?.getAllEnabled().orEmpty()

        val state = evaluate(
            windows = enabledWindows,
            manualPauseEnabled = resolvedPrefs.manualPauseEnabled,
            manualPauseUntilEpochMs = resolvedPrefs.manualPauseUntilEpochMs,
            manualPausePolicy = resolvedPrefs.manualPausePolicy,
            nowEpochMs = nowEpochMs,
        )
        if (state.isManualExpired) {
            app?.container?.userPreferencesRepository?.clearExpiredManualPauseIfNeeded(nowEpochMs)
        }
        return state
    }

    suspend fun setManualPauseState(
        context: Context,
        enabled: Boolean,
        untilEpochMs: Long = 0L,
        policy: QuietAfterWindowPolicy,
    ) {
        val appContext = context.applicationContext
        val app = appContext as? CadenceApplication ?: return
        val container = app.container

        if (enabled) {
            container.userPreferencesRepository.setManualPause(
                enabled = true,
                untilEpochMs = untilEpochMs,
                policy = policy.name,
            )

            // If an alarm or Lockdown is currently active, dismiss or park it immediately
            val runningSnapshot = CadenceAlarmService.currentActiveSnapshot()
            if (CadenceAlarmService.isRunningFlow.value && runningSnapshot != null) {
                if (policy == QuietAfterWindowPolicy.HOLD_AND_RESUME) {
                    val keyId = if (!runningSnapshot.isTestTrigger && runningSnapshot.habitId > 0L) {
                        runningSnapshot.habitId
                    } else {
                        TestTriggerConstants.frozenKeyForStrictness(runningSnapshot.strictness)
                    }
                    container.cadenceRepository.enqueueFrozenReminder(
                        FrozenReminderEntity(
                            habitId = keyId,
                            title = runningSnapshot.title,
                            subtitle = runningSnapshot.subtitle,
                            colorTone = runningSnapshot.colorTone,
                            strictness = runningSnapshot.strictness.name,
                            frequencyType = runningSnapshot.frequencyType,
                            queuedAtEpochMs = System.currentTimeMillis(),
                            dateKey = LocalDate.now().toString(),
                            isTestTrigger = runningSnapshot.isTestTrigger,
                        ),
                    )
                }
                AlarmNotificationHelper.cancelNotification(
                    appContext,
                    runningSnapshot.habitId,
                    runningSnapshot.isTestTrigger,
                )
                CadenceAlarmService.stop(appContext)
            }

            QuietWindowEndReceiver.reconcileEndBoundarySchedule(appContext)
        } else {
            container.userPreferencesRepository.clearManualPause()
            val nextState = QuietWindowEndReceiver.reconcileEndBoundarySchedule(appContext)
            if (!nextState.isActive && container.cadenceRepository.getFrozenReminderCount() > 0) {
                FrozenReminderResumer.resumeQueuedReminders(appContext)
            }
        }
    }

    fun formatEpochTime(
        epochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String = Instant.ofEpochMilli(epochMs).atZone(zoneId).format(hhmmFormatter)

    fun computeTomorrowMorningMillis(
        hour: Int = 7,
        minute: Int = 0,
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val nowZdt = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId)
        val todayTarget = nowZdt.toLocalDate()
            .atTime(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()
        return if (todayTarget > nowEpochMs + 60_000L) {
            todayTarget
        } else {
            nowZdt.toLocalDate().plusDays(1)
                .atTime(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
                .atZone(zoneId)
                .toInstant()
                .toEpochMilli()
        }
    }
}
