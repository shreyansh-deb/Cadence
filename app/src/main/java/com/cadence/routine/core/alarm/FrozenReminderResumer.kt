package com.cadence.routine.core.alarm

import android.content.Context
import android.media.AudioManager
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import com.cadence.routine.CadenceApplication
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.StrictnessTier
import com.cadence.routine.data.local.entity.FrozenReminderEntity
import com.cadence.routine.data.local.entity.QuietAfterWindowPolicy
import com.cadence.routine.feature.lockdown.LockdownActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

@Immutable
data class FrozenResumePlan(
    val toPruneHabitIds: List<Long>,
    val gentleToFire: List<FrozenReminderEntity>,
    val nextUrgentToFire: FrozenReminderEntity?,
    val deferredUrgentCount: Int,
)

/**
 * Pure priority planner and Android orchestrator for frozen Silent/Vibrate reminders:
 * - Prunes previous-day stale entries, deleted/paused habits, and habits already completed today.
 * - Fires all valid [StrictnessTier.GENTLE] reminders immediately.
 * - Pops only the single highest-priority urgent entry ([StrictnessTier.LOCKDOWN] before [StrictnessTier.ALARM],
 *   oldest first) so alarms never collide simultaneously, and leaves remaining ones queued for 3s sequential chaining.
 * - Re-checks [AudioManager.RINGER_MODE_NORMAL] before every dispatch so switching back to Silent/Vibrate
 *   mid-resume leaves remaining reminders safely frozen.
 */
object FrozenReminderResumer {

    private val resumeMutex = Mutex()
    private val resumerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var delayedChainJob: Job? = null

    fun isRingerNormal(context: Context): Boolean {
        val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return true
        return audioManager.ringerMode == AudioManager.RINGER_MODE_NORMAL
    }

    fun isDeviceSilenced(context: Context): Boolean = !isRingerNormal(context)

    fun evaluateResumePlan(
        entries: List<FrozenReminderEntity>,
        todayDateKey: String,
        habitsById: Map<Long, HabitEntity>,
        completedTodayHabitIds: Set<Long>,
        isRingerNormal: Boolean,
        isQuietWindowActive: Boolean = false,
    ): FrozenResumePlan {
        if (!isRingerNormal || isQuietWindowActive) {
            val pendingUrgent = entries.count { it.resolvedStrictness() != StrictnessTier.GENTLE }
            return FrozenResumePlan(
                toPruneHabitIds = emptyList(),
                gentleToFire = emptyList(),
                nextUrgentToFire = null,
                deferredUrgentCount = pendingUrgent,
            )
        }

        val toPrune = mutableListOf<Long>()
        val valid = mutableListOf<FrozenReminderEntity>()

        for (entry in entries) {
            if (entry.dateKey != todayDateKey) {
                toPrune += entry.habitId
                continue
            }
            if (!entry.isTestTrigger) {
                val habit = habitsById[entry.habitId]
                if (habit == null || !habit.isActive || entry.habitId in completedTodayHabitIds) {
                    toPrune += entry.habitId
                    continue
                }
            }
            valid += entry
        }

        val gentleToFire = valid
            .filter { it.resolvedStrictness() == StrictnessTier.GENTLE }
            .sortedBy { it.queuedAtEpochMs }

        val urgentSorted = valid
            .filter { it.resolvedStrictness() != StrictnessTier.GENTLE }
            .sortedWith(
                compareBy<FrozenReminderEntity>(
                    { if (it.resolvedStrictness() == StrictnessTier.LOCKDOWN) 0 else 1 },
                    { it.queuedAtEpochMs },
                ),
            )

        val topUrgent = urgentSorted.firstOrNull()
        val deferred = (urgentSorted.size - 1).coerceAtLeast(0)

        return FrozenResumePlan(
            toPruneHabitIds = toPrune,
            gentleToFire = gentleToFire,
            nextUrgentToFire = topUrgent,
            deferredUrgentCount = deferred,
        )
    }

    suspend fun resumeQueuedReminders(
        context: Context,
        bypassRingerCheck: Boolean = false,
    ): Int = resumeMutex.withLock {
        val appContext = context.applicationContext
        val app = appContext as? CadenceApplication ?: return 0
        val container = app.container
        val frozenDao = container.database.frozenReminderDao()
        val entries = frozenDao.getAllOnce()
        if (entries.isEmpty()) {
            ReminderFreezeWatcherService.stopWatcherServiceOnly(appContext)
            return 0
        }

        val prefs = runCatching { container.userPreferencesRepository.userPreferencesFlow.first() }.getOrNull()
        val quietState = QuietWindowEvaluator.evaluateCurrent(
            context = appContext,
            prefs = prefs,
            quietWindowDao = container.database.quietWindowDao(),
        )
        if (quietState.isActive) {
            if (quietState.effectivePolicy == QuietAfterWindowPolicy.HOLD_AND_RESUME &&
                quietState.endsAtEpochMs > 0L
            ) {
                QuietWindowEndReceiver.scheduleEndBoundary(appContext, quietState.endsAtEpochMs)
            }
            return 0
        }

        val enforceRinger = !bypassRingerCheck && (prefs?.respectRingerMode ?: true)
        if (enforceRinger && !isRingerNormal(appContext)) {
            return 0
        }

        val todayDateKey = LocalDate.now().toString()
        val habitsById = container.cadenceRepository.getAllHabitsOnce().associateBy { it.id }
        val logsToday = container.database.cadenceDao().getLogsForDateOnce(todayDateKey)
        val logsByHabitId = logsToday.associateBy { it.habitId }
        val completedHabitIds = habitsById.values.mapNotNull { habit ->
            val log = logsByHabitId[habit.id]
            val target = habit.targetCount.coerceAtLeast(1)
            val done = if (habit.resolvedFrequency() == FrequencyType.INTERVAL) {
                log != null && (log.isCompleted || log.completedCount >= target)
            } else {
                log?.isCompleted == true
            }
            if (done) habit.id else null
        }.toSet()

        val plan = evaluateResumePlan(
            entries = entries,
            todayDateKey = todayDateKey,
            habitsById = habitsById,
            completedTodayHabitIds = completedHabitIds,
            isRingerNormal = true,
        )

        if (plan.toPruneHabitIds.isNotEmpty()) {
            frozenDao.deleteByHabitIds(plan.toPruneHabitIds)
        }

        var dispatched = 0
        for (gentle in plan.gentleToFire) {
            if (enforceRinger && !isRingerNormal(appContext)) {
                ensureWatcherRunningIfNonEmpty(appContext)
                return dispatched
            }
            frozenDao.deleteByHabitId(gentle.habitId)
            val resolved = buildResumedHabit(gentle, habitsById[gentle.habitId])
            AlarmNotificationHelper.showGentleNotification(
                context = appContext,
                habit = resolved,
                isTestTrigger = gentle.isTestTrigger,
            )
            if (bypassRingerCheck) {
                container.soundEngine.playHabitComplete()
            }
            dispatched += 1
        }

        val urgent = plan.nextUrgentToFire
        if (urgent != null) {
            if (enforceRinger && !isRingerNormal(appContext)) {
                ensureWatcherRunningIfNonEmpty(appContext)
                return dispatched
            }
            if (!CadenceAlarmService.isRunningFlow.value) {
                frozenDao.deleteByHabitId(urgent.habitId)
                val resolved = buildResumedHabit(urgent, habitsById[urgent.habitId])
                val isLockdown = urgent.resolvedStrictness() == StrictnessTier.LOCKDOWN
                val started = runCatching {
                    ContextCompat.startForegroundService(
                        appContext,
                        CadenceAlarmService.startIntent(
                            context = appContext,
                            habit = resolved,
                            isLockdown = isLockdown,
                            isTestTrigger = urgent.isTestTrigger,
                        ),
                    )
                }.isSuccess
                if (!started) {
                    AlarmNotificationHelper.showUrgentNotificationFallback(
                        context = appContext,
                        habit = resolved,
                        isLockdown = isLockdown,
                        isTestTrigger = urgent.isTestTrigger,
                    )
                    if (isLockdown) {
                        runCatching {
                            appContext.startActivity(
                                LockdownActivity.createIntent(
                                    context = appContext,
                                    habitId = resolved.id,
                                    isTestTrigger = urgent.isTestTrigger,
                                    title = resolved.title,
                                    subtitle = resolved.subtitle,
                                    colorTone = resolved.colorTone,
                                    strictness = resolved.strictness,
                                    frequencyType = resolved.frequencyType,
                                ),
                            )
                        }
                    }
                }
                dispatched += 1
            }
        }

        val remainingCount = frozenDao.countOnce()
        if (remainingCount == 0) {
            ReminderFreezeWatcherService.stopWatcherServiceOnly(appContext)
        } else if (enforceRinger && !isRingerNormal(appContext)) {
            ensureWatcherRunningIfNonEmpty(appContext)
        }

        dispatched
    }

    suspend fun forceResumeAllNow(context: Context): Int {
        val appContext = context.applicationContext
        val app = appContext as? CadenceApplication ?: return 0
        val countBefore = app.container.database.frozenReminderDao().countOnce()
        if (countBefore == 0) {
            ReminderFreezeWatcherService.stopWatcherServiceOnly(appContext)
            return 0
        }
        return resumeQueuedReminders(appContext, bypassRingerCheck = true)
    }

    fun scheduleNextFrozenIfQueued(context: Context, delayMs: Long = 3_000L) {
        val appContext = context.applicationContext
        delayedChainJob?.cancel()
        delayedChainJob = resumerScope.launch {
            val app = appContext as? CadenceApplication ?: return@launch
            val count = app.container.database.frozenReminderDao().countOnce()
            if (count <= 0) {
                ReminderFreezeWatcherService.stopWatcherServiceOnly(appContext)
                return@launch
            }
            if (!isRingerNormal(appContext)) {
                ensureWatcherRunningIfNonEmpty(appContext)
                return@launch
            }
            delay(delayMs.coerceAtLeast(0L))
            if (isRingerNormal(appContext)) {
                resumeQueuedReminders(appContext, bypassRingerCheck = false)
            } else {
                ensureWatcherRunningIfNonEmpty(appContext)
            }
        }
    }

    suspend fun stopWatcherIfQueueEmpty(context: Context) {
        val appContext = context.applicationContext
        val app = appContext as? CadenceApplication ?: return
        if (app.container.database.frozenReminderDao().countOnce() == 0) {
            ReminderFreezeWatcherService.stopWatcherServiceOnly(appContext)
        }
    }

    private suspend fun ensureWatcherRunningIfNonEmpty(context: Context) {
        val app = context.applicationContext as? CadenceApplication ?: return
        if (app.container.database.frozenReminderDao().countOnce() > 0) {
            runCatching {
                ContextCompat.startForegroundService(
                    context.applicationContext,
                    ReminderFreezeWatcherService.startWatchIntent(context.applicationContext),
                )
            }
        }
    }

    private fun buildResumedHabit(
        entry: FrozenReminderEntity,
        liveHabit: HabitEntity?,
    ): HabitEntity {
        val base = liveHabit ?: HabitEntity(
            id = entry.habitId,
            title = entry.title.ifBlank { "Routine Check-In" },
            subtitle = entry.subtitle,
            colorTone = entry.colorTone,
            frequencyType = entry.frequencyType,
            strictness = entry.strictness,
        )
        val rawSub = base.subtitle.ifBlank { entry.subtitle }
        val resumedSub = if (rawSub.contains("Resumed after Silent mode", ignoreCase = true)) {
            rawSub
        } else if (rawSub.isNotBlank()) {
            "Resumed after Silent mode • $rawSub"
        } else {
            "Resumed after Silent mode"
        }
        return base.copy(
            subtitle = resumedSub,
            strictness = entry.strictness,
        )
    }
}
