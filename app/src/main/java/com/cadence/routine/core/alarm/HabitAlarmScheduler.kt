package com.cadence.routine.core.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.cadence.routine.MainActivity
import com.cadence.routine.core.permissions.CadencePermissions
import com.cadence.routine.data.local.CadenceDao
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.HabitLogEntity
import com.cadence.routine.data.local.StrictnessTier
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Abstraction over system alarm scheduling so unit tests can exercise [HabitAlarmScheduler]
 * deterministically without mocking Android framework statics.
 */
interface AlarmDispatchTarget {
    fun canScheduleExactAlarms(): Boolean
    fun scheduleAlarmClock(
        habitId: Long,
        triggerAtMillis: Long,
        isTestTrigger: Boolean,
        isSnooze: Boolean,
    )
    fun scheduleExactIdle(
        habitId: Long,
        triggerAtMillis: Long,
        isTestTrigger: Boolean,
        isSnooze: Boolean,
    )
    fun scheduleFallbackIdle(
        habitId: Long,
        triggerAtMillis: Long,
        isTestTrigger: Boolean,
        isSnooze: Boolean,
    )
    fun cancelTrigger(
        habitId: Long,
        isTestTrigger: Boolean,
        isSnooze: Boolean,
    )

    fun scheduleTestTriggerWithStrictness(
        habitId: Long,
        strictness: StrictnessTier,
        triggerAtMillis: Long,
        canExact: Boolean,
    ) {
        if (canExact) {
            when (strictness) {
                StrictnessTier.ALARM, StrictnessTier.LOCKDOWN ->
                    scheduleAlarmClock(habitId, triggerAtMillis, isTestTrigger = true, isSnooze = false)
                StrictnessTier.GENTLE ->
                    scheduleExactIdle(habitId, triggerAtMillis, isTestTrigger = true, isSnooze = false)
            }
        } else {
            scheduleFallbackIdle(habitId, triggerAtMillis, isTestTrigger = true, isSnooze = false)
        }
    }
}

/**
 * Exact/resilient alarm scheduling engine for INTERVAL, DAILY, and WEEKLY habits.
 * Dispatches [AlarmManager.setAlarmClock] for ALARM/LOCKDOWN tiers,
 * [AlarmManager.setExactAndAllowWhileIdle] for GENTLE reminders, and degrades gracefully
 * to [AlarmManager.setAndAllowWhileIdle] when exact alarm permission is not yet granted.
 */
class HabitAlarmScheduler internal constructor(
    private val dao: CadenceDao,
    private val dispatchTarget: AlarmDispatchTarget,
    private val clockMillis: () -> Long = System::currentTimeMillis,
    private val zoneIdProvider: () -> ZoneId = ZoneId::systemDefault,
) {

    constructor(context: Context, dao: CadenceDao) : this(
        dao = dao,
        dispatchTarget = AndroidAlarmDispatchTarget(context.applicationContext),
    )

    private val scheduleMutex = Mutex()

    suspend fun scheduleHabit(
        habit: HabitEntity,
        minLeadMs: Long = 0L,
    ) {
        if (habit.id <= 0L) return
        if (!habit.isActive) {
            cancelHabit(habit.id)
            return
        }
        val zoneId = zoneIdProvider()
        val nowMillis = clockMillis()
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val todayLog = dao.getLogForHabitDate(habit.id, today.toString())
        val isCompletedToday = if (habit.resolvedFrequency() == FrequencyType.INTERVAL) {
            (todayLog?.completedCount ?: 0) >= habit.targetCount.coerceAtLeast(1) || todayLog?.isCompleted == true
        } else {
            todayLog?.isCompleted == true
        }
        if (isCompletedToday) {
            dispatchTarget.cancelTrigger(habitId = habit.id, isTestTrigger = false, isSnooze = true)
        }
        val triggerAt = computeNextTriggerMillis(
            habit = habit,
            todayLog = todayLog,
            nowMillis = nowMillis,
            minLeadMs = minLeadMs,
            zoneId = zoneId,
        ) ?: run {
            cancelRegularTrigger(habit.id)
            return
        }
        scheduleExactOrFallback(
            habitId = habit.id,
            strictness = habit.resolvedStrictness(),
            triggerAtMillis = triggerAt,
            isTestTrigger = false,
            isSnooze = false,
        )
    }

    fun cancelHabit(habitId: Long) {
        if (habitId <= 0L) return
        cancelRegularTrigger(habitId)
        dispatchTarget.cancelTrigger(habitId = habitId, isTestTrigger = false, isSnooze = true)
    }

    fun cancelPendingSnooze(habitId: Long) {
        if (habitId <= 0L) return
        dispatchTarget.cancelTrigger(habitId = habitId, isTestTrigger = false, isSnooze = true)
    }

    suspend fun scheduleSnooze(habitId: Long, delayMinutes: Int = 15) {
        if (habitId <= 0L) return
        val habit = dao.getHabitById(habitId) ?: return
        val triggerAt = clockMillis() + (delayMinutes.coerceAtLeast(1) * 60_000L)
        scheduleExactOrFallback(
            habitId = habit.id,
            strictness = habit.resolvedStrictness(),
            triggerAtMillis = triggerAt,
            isTestTrigger = false,
            isSnooze = true,
        )
    }

    suspend fun scheduleTestTrigger(
        habitId: Long,
        delaySeconds: Int = 5,
        overrideStrictness: StrictnessTier? = null,
    ) {
        if (habitId <= 0L) return
        val habit = dao.getHabitById(habitId) ?: return
        val effectiveStrictness = overrideStrictness ?: habit.resolvedStrictness()
        val triggerAt = clockMillis() + (delaySeconds.coerceAtLeast(1) * 1_000L)
        if (overrideStrictness != null) {
            dispatchTarget.scheduleTestTriggerWithStrictness(
                habitId = habit.id,
                strictness = effectiveStrictness,
                triggerAtMillis = triggerAt,
                canExact = dispatchTarget.canScheduleExactAlarms(),
            )
        } else {
            scheduleExactOrFallback(
                habitId = habit.id,
                strictness = effectiveStrictness,
                triggerAtMillis = triggerAt,
                isTestTrigger = true,
                isSnooze = false,
            )
        }
    }

    suspend fun rescheduleAllActiveHabits() {
        scheduleMutex.withLock {
            val zoneId = zoneIdProvider()
            val nowMillis = clockMillis()
            val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
            val allHabits = dao.getAllHabitsOnce()
            val logsByHabitId = dao.getLogsForDateOnce(today.toString()).associateBy { it.habitId }

            for (habit in allHabits) {
                if (habit.id <= 0L) continue
                if (!habit.isActive) {
                    cancelRegularTrigger(habit.id)
                    continue
                }
                val triggerAt = computeNextTriggerMillis(
                    habit = habit,
                    todayLog = logsByHabitId[habit.id],
                    nowMillis = nowMillis,
                    minLeadMs = 0L,
                    zoneId = zoneId,
                )
                if (triggerAt == null) {
                    cancelRegularTrigger(habit.id)
                } else {
                    scheduleExactOrFallback(
                        habitId = habit.id,
                        strictness = habit.resolvedStrictness(),
                        triggerAtMillis = triggerAt,
                        isTestTrigger = false,
                        isSnooze = false,
                    )
                }
            }
        }
    }

    fun computeNextTriggerMillis(
        habit: HabitEntity,
        todayLog: HabitLogEntity?,
        nowMillis: Long = clockMillis(),
        minLeadMs: Long = 0L,
        zoneId: ZoneId = zoneIdProvider(),
    ): Long? {
        if (!habit.isActive) return null
        val thresholdMillis = nowMillis + minLeadMs
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()

        return when (habit.resolvedFrequency()) {
            FrequencyType.INTERVAL -> {
                val start = habit.startTimeMinutes.coerceIn(0, 23 * 60 + 59)
                val end = habit.endTimeMinutes.coerceIn(start, 24 * 60)
                val step = habit.intervalMinutes.coerceAtLeast(1)
                val target = habit.targetCount.coerceAtLeast(1)
                val todayDone = todayLog != null && (todayLog.isCompleted || todayLog.completedCount >= target)

                if (!todayDone) {
                    var slot = start
                    while (slot <= end) {
                        val candidateMillis = today.atStartOfDay(zoneId)
                            .plusMinutes(slot.toLong())
                            .toInstant()
                            .toEpochMilli()
                        if (candidateMillis > thresholdMillis) {
                            return candidateMillis
                        }
                        slot += step
                    }
                }

                today.plusDays(1)
                    .atStartOfDay(zoneId)
                    .plusMinutes(start.toLong())
                    .toInstant()
                    .toEpochMilli()
            }

            FrequencyType.DAILY -> {
                val minute = habit.scheduledTimeMinutes.coerceIn(0, 23 * 60 + 59)
                val todayDone = todayLog?.isCompleted == true
                if (!todayDone) {
                    val todayMillis = today.atStartOfDay(zoneId)
                        .plusMinutes(minute.toLong())
                        .toInstant()
                        .toEpochMilli()
                    if (todayMillis > thresholdMillis) {
                        return todayMillis
                    }
                }
                today.plusDays(1)
                    .atStartOfDay(zoneId)
                    .plusMinutes(minute.toLong())
                    .toInstant()
                    .toEpochMilli()
            }

            FrequencyType.WEEKLY -> {
                val mask = habit.daysOfWeekMask
                if (mask == 0) return null
                val minute = habit.scheduledTimeMinutes.coerceIn(0, 23 * 60 + 59)
                val todayDone = todayLog?.isCompleted == true

                for (offset in 0..7) {
                    if (offset == 0 && todayDone) continue
                    val candidateDate = today.plusDays(offset.toLong())
                    val dayBit = HabitEntity.dayBit(candidateDate.dayOfWeek)
                    if ((mask and dayBit) == 0) continue

                    val candidateMillis = candidateDate.atStartOfDay(zoneId)
                        .plusMinutes(minute.toLong())
                        .toInstant()
                        .toEpochMilli()
                    if (candidateMillis > thresholdMillis) {
                        return candidateMillis
                    }
                }
                null
            }
        }
    }

    private fun scheduleExactOrFallback(
        habitId: Long,
        strictness: StrictnessTier,
        triggerAtMillis: Long,
        isTestTrigger: Boolean,
        isSnooze: Boolean,
    ) {
        if (dispatchTarget.canScheduleExactAlarms()) {
            when (strictness) {
                StrictnessTier.ALARM, StrictnessTier.LOCKDOWN ->
                    dispatchTarget.scheduleAlarmClock(habitId, triggerAtMillis, isTestTrigger, isSnooze)
                StrictnessTier.GENTLE ->
                    dispatchTarget.scheduleExactIdle(habitId, triggerAtMillis, isTestTrigger, isSnooze)
            }
        } else {
            dispatchTarget.scheduleFallbackIdle(habitId, triggerAtMillis, isTestTrigger, isSnooze)
        }
    }

    private fun cancelRegularTrigger(habitId: Long) {
        dispatchTarget.cancelTrigger(habitId = habitId, isTestTrigger = false, isSnooze = false)
    }

    private class AndroidAlarmDispatchTarget(
        private val appContext: Context,
    ) : AlarmDispatchTarget {

        private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

        override fun canScheduleExactAlarms(): Boolean =
            CadencePermissions.hasExactAlarmPermission(appContext)

        override fun scheduleAlarmClock(
            habitId: Long,
            triggerAtMillis: Long,
            isTestTrigger: Boolean,
            isSnooze: Boolean,
        ) {
            val manager = alarmManager ?: return
            val pi = buildTriggerPendingIntent(habitId, isTestTrigger, isSnooze)
            val showIntent = PendingIntent.getActivity(
                appContext,
                (habitId and 0x0FFFFFFFL).toInt(),
                Intent(appContext, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            runCatching {
                manager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent),
                    pi,
                )
            }
        }

        override fun scheduleExactIdle(
            habitId: Long,
            triggerAtMillis: Long,
            isTestTrigger: Boolean,
            isSnooze: Boolean,
        ) {
            val manager = alarmManager ?: return
            val pi = buildTriggerPendingIntent(habitId, isTestTrigger, isSnooze)
            runCatching {
                manager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pi,
                )
            }
        }

        override fun scheduleFallbackIdle(
            habitId: Long,
            triggerAtMillis: Long,
            isTestTrigger: Boolean,
            isSnooze: Boolean,
        ) {
            val manager = alarmManager ?: return
            val pi = buildTriggerPendingIntent(habitId, isTestTrigger, isSnooze)
            runCatching {
                manager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pi,
                )
            }
        }

        override fun cancelTrigger(
            habitId: Long,
            isTestTrigger: Boolean,
            isSnooze: Boolean,
        ) {
            val pi = buildTriggerPendingIntent(habitId, isTestTrigger, isSnooze)
            runCatching {
                alarmManager?.cancel(pi)
                pi.cancel()
            }
        }

        override fun scheduleTestTriggerWithStrictness(
            habitId: Long,
            strictness: StrictnessTier,
            triggerAtMillis: Long,
            canExact: Boolean,
        ) {
            val manager = alarmManager ?: return
            val pi = buildTriggerPendingIntent(
                habitId = habitId,
                isTestTrigger = true,
                isSnooze = false,
                overrideStrictness = strictness,
            )
            if (canExact) {
                when (strictness) {
                    StrictnessTier.ALARM, StrictnessTier.LOCKDOWN -> {
                        val showIntent = PendingIntent.getActivity(
                            appContext,
                            (habitId and 0x0FFFFFFFL).toInt(),
                            Intent(appContext, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                        )
                        runCatching {
                            manager.setAlarmClock(
                                AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent),
                                pi,
                            )
                        }
                    }

                    StrictnessTier.GENTLE -> {
                        runCatching {
                            manager.setExactAndAllowWhileIdle(
                                AlarmManager.RTC_WAKEUP,
                                triggerAtMillis,
                                pi,
                            )
                        }
                    }
                }
            } else {
                runCatching {
                    manager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAtMillis,
                        pi,
                    )
                }
            }
        }

        private fun buildTriggerPendingIntent(
            habitId: Long,
            isTestTrigger: Boolean,
            isSnooze: Boolean,
            overrideStrictness: StrictnessTier? = null,
        ): PendingIntent {
            val action = when {
                isTestTrigger -> ACTION_TRIGGER_TEST
                isSnooze -> ACTION_TRIGGER_SNOOZE
                else -> ACTION_TRIGGER_HABIT
            }
            val kindOffset = when {
                isTestTrigger && overrideStrictness != null -> 3
                isTestTrigger -> 2
                isSnooze -> 1
                else -> 0
            }
            val requestCode = ((habitId and 0x0FFFFFFFL).toInt() * 4) + kindOffset
            val intent = Intent(appContext, AlarmTriggerReceiver::class.java).apply {
                this.action = action
                putExtra(EXTRA_HABIT_ID, habitId)
                putExtra(EXTRA_IS_TEST_TRIGGER, isTestTrigger)
                putExtra(EXTRA_IS_SNOOZE, isSnooze)
                if (overrideStrictness != null) {
                    putExtra(EXTRA_OVERRIDE_STRICTNESS, overrideStrictness.name)
                }
            }
            return PendingIntent.getBroadcast(
                appContext,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }

    companion object {
        const val ACTION_TRIGGER_HABIT = "com.cadence.routine.action.TRIGGER_HABIT"
        const val ACTION_TRIGGER_SNOOZE = "com.cadence.routine.action.TRIGGER_SNOOZE"
        const val ACTION_TRIGGER_TEST = "com.cadence.routine.action.TRIGGER_TEST"

        const val EXTRA_HABIT_ID = "extra_habit_id"
        const val EXTRA_IS_TEST_TRIGGER = "extra_is_test_trigger"
        const val EXTRA_IS_SNOOZE = "extra_is_snooze"
        const val EXTRA_OVERRIDE_STRICTNESS = "extra_override_strictness"
    }
}
