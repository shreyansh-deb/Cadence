package com.cadence.routine

import com.cadence.routine.core.alarm.AlarmDispatchTarget
import com.cadence.routine.core.alarm.HabitAlarmScheduler
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.HabitIconKey
import com.cadence.routine.data.local.HabitLogEntity
import com.cadence.routine.data.local.StrictnessTier
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class HabitAlarmSchedulerTest {

    private val zone: ZoneId = ZoneId.of("UTC")

    private data class ScheduledCall(
        val method: String,
        val habitId: Long,
        val triggerAtMillis: Long,
        val isTestTrigger: Boolean,
        val isSnooze: Boolean,
    )

    private data class CancelCall(
        val habitId: Long,
        val isTestTrigger: Boolean,
        val isSnooze: Boolean,
    )

    private class FakeAlarmDispatchTarget(
        var exactAllowed: Boolean = true,
    ) : AlarmDispatchTarget {
        val scheduled = mutableListOf<ScheduledCall>()
        val cancelled = mutableListOf<CancelCall>()

        override fun canScheduleExactAlarms(): Boolean = exactAllowed

        override fun scheduleAlarmClock(
            habitId: Long,
            triggerAtMillis: Long,
            isTestTrigger: Boolean,
            isSnooze: Boolean,
        ) {
            scheduled += ScheduledCall("ALARM_CLOCK", habitId, triggerAtMillis, isTestTrigger, isSnooze)
        }

        override fun scheduleExactIdle(
            habitId: Long,
            triggerAtMillis: Long,
            isTestTrigger: Boolean,
            isSnooze: Boolean,
        ) {
            scheduled += ScheduledCall("EXACT_IDLE", habitId, triggerAtMillis, isTestTrigger, isSnooze)
        }

        override fun scheduleFallbackIdle(
            habitId: Long,
            triggerAtMillis: Long,
            isTestTrigger: Boolean,
            isSnooze: Boolean,
        ) {
            scheduled += ScheduledCall("FALLBACK_IDLE", habitId, triggerAtMillis, isTestTrigger, isSnooze)
        }

        override fun cancelTrigger(
            habitId: Long,
            isTestTrigger: Boolean,
            isSnooze: Boolean,
        ) {
            cancelled += CancelCall(habitId, isTestTrigger, isSnooze)
        }
    }

    private fun epochMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun createScheduler(
        dao: InMemoryCadenceDao = InMemoryCadenceDao(),
        dispatchTarget: FakeAlarmDispatchTarget = FakeAlarmDispatchTarget(),
        nowMillis: Long = epochMillis(2026, 12, 14, 10, 5),
    ): Pair<HabitAlarmScheduler, FakeAlarmDispatchTarget> {
        val scheduler = HabitAlarmScheduler(
            dao = dao,
            dispatchTarget = dispatchTarget,
            clockMillis = { nowMillis },
            zoneIdProvider = { zone },
        )
        return scheduler to dispatchTarget
    }

    @Test
    fun intervalHabit_triggersAtNextCadenceSlotWithinWindow() {
        val now = epochMillis(2026, 12, 14, 10, 5)
        val (scheduler, _) = createScheduler(nowMillis = now)
        val hydration = HabitEntity(
            id = 1L,
            title = "Hydration",
            iconKey = HabitIconKey.WATER.name,
            frequencyType = FrequencyType.INTERVAL.name,
            startTimeMinutes = 8 * 60, // 08:00
            endTimeMinutes = 24 * 60, // 24:00
            intervalMinutes = 90,
            targetCount = 8,
            strictness = StrictnessTier.GENTLE.name,
        )
        val partialLog = HabitLogEntity(
            habitId = 1L,
            dateKey = "2026-12-14",
            completedCount = 2,
            isCompleted = false,
        )

        val triggerAt = scheduler.computeNextTriggerMillis(hydration, partialLog, nowMillis = now, zoneId = zone)

        // Slots from 08:00 every 90m: 08:00, 09:30, 11:00...
        assertEquals(epochMillis(2026, 12, 14, 11, 0), triggerAt)
    }

    @Test
    fun intervalHabit_wrapsToTomorrowStartWhenPastEndTime() {
        val now = epochMillis(2026, 12, 14, 20, 15)
        val (scheduler, _) = createScheduler(nowMillis = now)
        val habit = HabitEntity(
            id = 1L,
            title = "Hydration",
            frequencyType = FrequencyType.INTERVAL.name,
            startTimeMinutes = 8 * 60,
            endTimeMinutes = 20 * 60, // 20:00
            intervalMinutes = 90,
            targetCount = 8,
        )

        val triggerAt = scheduler.computeNextTriggerMillis(habit, todayLog = null, nowMillis = now, zoneId = zone)

        assertEquals(epochMillis(2026, 12, 15, 8, 0), triggerAt)
    }

    @Test
    fun intervalHabit_wrapsToTomorrowStartWhenTargetCountReachedToday() {
        val now = epochMillis(2026, 12, 14, 13, 0)
        val (scheduler, _) = createScheduler(nowMillis = now)
        val habit = HabitEntity(
            id = 1L,
            title = "Hydration",
            frequencyType = FrequencyType.INTERVAL.name,
            startTimeMinutes = 8 * 60,
            endTimeMinutes = 24 * 60,
            intervalMinutes = 90,
            targetCount = 8,
        )
        val reachedLog = HabitLogEntity(
            habitId = 1L,
            dateKey = "2026-12-14",
            completedCount = 8,
            isCompleted = true,
        )

        val triggerAt = scheduler.computeNextTriggerMillis(habit, reachedLog, nowMillis = now, zoneId = zone)

        assertEquals(epochMillis(2026, 12, 15, 8, 0), triggerAt)
    }

    @Test
    fun dailyHabit_schedulesTodayWhenFutureAndIncomplete_andTomorrowOtherwise() {
        val (scheduler, _) = createScheduler()
        val dailyHabit = HabitEntity(
            id = 2L,
            title = "Evening Dry Fruits",
            frequencyType = FrequencyType.DAILY.name,
            scheduledTimeMinutes = 19 * 60 + 30, // 19:30
            strictness = StrictnessTier.ALARM.name,
        )

        val afternoonNow = epochMillis(2026, 12, 14, 15, 0)
        assertEquals(
            epochMillis(2026, 12, 14, 19, 30),
            scheduler.computeNextTriggerMillis(dailyHabit, todayLog = null, nowMillis = afternoonNow, zoneId = zone),
        )

        val pastNow = epochMillis(2026, 12, 14, 19, 35)
        assertEquals(
            epochMillis(2026, 12, 15, 19, 30),
            scheduler.computeNextTriggerMillis(dailyHabit, todayLog = null, nowMillis = pastNow, zoneId = zone),
        )

        val completedTodayLog = HabitLogEntity(
            habitId = 2L,
            dateKey = "2026-12-14",
            completedCount = 1,
            isCompleted = true,
        )
        assertEquals(
            epochMillis(2026, 12, 15, 19, 30),
            scheduler.computeNextTriggerMillis(dailyHabit, completedTodayLog, nowMillis = afternoonNow, zoneId = zone),
        )
    }

    @Test
    fun weeklyHabit_picksNearestUpcomingWeekdayIncludingWrapAround() {
        val (scheduler, _) = createScheduler()
        val fridaySession = HabitEntity(
            id = 3L,
            title = "Friday Content Session",
            frequencyType = FrequencyType.WEEKLY.name,
            scheduledTimeMinutes = 18 * 60, // 18:00
            daysOfWeekMask = HabitEntity.dayBit(DayOfWeek.FRIDAY),
            strictness = StrictnessTier.LOCKDOWN.name,
        )

        // 2026-12-19 is a Saturday -> next Friday is 2026-12-25 (+6 days)
        val saturdayNow = epochMillis(2026, 12, 19, 10, 0)
        assertEquals(DayOfWeek.SATURDAY, LocalDate.of(2026, 12, 19).dayOfWeek)
        assertEquals(
            epochMillis(2026, 12, 25, 18, 0),
            scheduler.computeNextTriggerMillis(fridaySession, todayLog = null, nowMillis = saturdayNow, zoneId = zone),
        )

        // 2026-12-14 is Monday -> nearest Friday is 2026-12-18
        val mondayNow = epochMillis(2026, 12, 14, 9, 0)
        assertEquals(DayOfWeek.MONDAY, LocalDate.of(2026, 12, 14).dayOfWeek)
        assertEquals(
            epochMillis(2026, 12, 18, 18, 0),
            scheduler.computeNextTriggerMillis(fridaySession, todayLog = null, nowMillis = mondayNow, zoneId = zone),
        )

        // Completed on Friday 2026-12-18 before 18:00 -> jumps to Friday next week 2026-12-25
        val fridayNow = epochMillis(2026, 12, 18, 14, 0)
        val doneFriday = HabitLogEntity(
            habitId = 3L,
            dateKey = "2026-12-18",
            completedCount = 1,
            isCompleted = true,
        )
        assertEquals(
            epochMillis(2026, 12, 25, 18, 0),
            scheduler.computeNextTriggerMillis(fridaySession, doneFriday, nowMillis = fridayNow, zoneId = zone),
        )
    }

    @Test
    fun snooze_schedulesNowPlusDelayWithoutOverwritingPermanentSchedule() = runTest {
        val dao = InMemoryCadenceDao()
        val now = epochMillis(2026, 12, 14, 17, 0)
        val dispatchTarget = FakeAlarmDispatchTarget(exactAllowed = true)
        val (scheduler, target) = createScheduler(dao = dao, dispatchTarget = dispatchTarget, nowMillis = now)

        val habitId = dao.insertHabit(
            HabitEntity(
                title = "Deep Focus",
                frequencyType = FrequencyType.DAILY.name,
                scheduledTimeMinutes = 18 * 60, // 18:00 permanent time
                strictness = StrictnessTier.LOCKDOWN.name,
                isActive = true,
            ),
        )
        val habit = dao.getHabitById(habitId)!!

        scheduler.scheduleHabit(habit)
        scheduler.scheduleSnooze(habitId, delayMinutes = 15)

        val permanentCall = target.scheduled.firstOrNull { !it.isSnooze && !it.isTestTrigger }
        val snoozeCall = target.scheduled.firstOrNull { it.isSnooze && !it.isTestTrigger }

        assertNotNull(permanentCall)
        assertNotNull(snoozeCall)
        assertEquals("ALARM_CLOCK", permanentCall!!.method)
        assertEquals(epochMillis(2026, 12, 14, 18, 0), permanentCall.triggerAtMillis)
        assertEquals(now + 15 * 60_000L, snoozeCall!!.triggerAtMillis)
        assertTrue(
            "Snooze must not cancel the habit's permanent trigger",
            target.cancelled.none { !it.isSnooze },
        )
    }

    @Test
    fun deniedExactAlarmPermission_fallsBackToInexactWithoutCrash() = runTest {
        val dao = InMemoryCadenceDao()
        val now = epochMillis(2026, 12, 14, 10, 0)
        val dispatchTarget = FakeAlarmDispatchTarget(exactAllowed = false)
        val (scheduler, target) = createScheduler(dao = dao, dispatchTarget = dispatchTarget, nowMillis = now)

        val habitId = dao.insertHabit(
            HabitEntity(
                title = "Night Focus",
                frequencyType = FrequencyType.DAILY.name,
                scheduledTimeMinutes = 20 * 60,
                strictness = StrictnessTier.LOCKDOWN.name,
                isActive = true,
            ),
        )
        scheduler.scheduleHabit(dao.getHabitById(habitId)!!)

        assertEquals(1, target.scheduled.size)
        assertEquals("FALLBACK_IDLE", target.scheduled.single().method)
        assertFalse(target.scheduled.single().isSnooze)
    }

    @Test
    fun inactiveOrEmptyMaskWeeklyHabit_returnsNullAndCancels() = runTest {
        val dao = InMemoryCadenceDao()
        val dispatchTarget = FakeAlarmDispatchTarget(exactAllowed = true)
        val (scheduler, target) = createScheduler(dao = dao, dispatchTarget = dispatchTarget)

        val zeroDays = HabitEntity(
            id = 9L,
            title = "Empty Weekly",
            frequencyType = FrequencyType.WEEKLY.name,
            daysOfWeekMask = 0,
            isActive = true,
        )
        assertNull(scheduler.computeNextTriggerMillis(zeroDays, todayLog = null))

        scheduler.scheduleHabit(zeroDays.copy(isActive = false))
        assertTrue(target.cancelled.any { it.habitId == 9L && !it.isSnooze })
    }
}
