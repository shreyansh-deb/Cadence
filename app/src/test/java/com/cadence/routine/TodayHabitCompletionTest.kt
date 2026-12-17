package com.cadence.routine

import com.cadence.routine.core.alarm.AlarmDispatchTarget
import com.cadence.routine.core.alarm.HabitAlarmScheduler
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.StrictnessTier
import com.cadence.routine.data.local.entity.FrozenReminderEntity
import com.cadence.routine.data.repository.CadenceRepository
import com.cadence.routine.feature.today.TodayCompletionController
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class TodayHabitCompletionTest {

    private val zone: ZoneId = ZoneId.of("UTC")

    private class FakeDispatchTarget : AlarmDispatchTarget {
        val scheduled = mutableListOf<Triple<Long, Long, Boolean>>() // habitId, triggerAtMs, isSnooze
        val cancelled = mutableListOf<Triple<Long, Boolean, Boolean>>()

        override fun canScheduleExactAlarms(): Boolean = true

        override fun scheduleAlarmClock(habitId: Long, triggerAtMillis: Long, isTestTrigger: Boolean, isSnooze: Boolean) {
            scheduled += Triple(habitId, triggerAtMillis, isSnooze)
        }

        override fun scheduleExactIdle(habitId: Long, triggerAtMillis: Long, isTestTrigger: Boolean, isSnooze: Boolean) {
            scheduled += Triple(habitId, triggerAtMillis, isSnooze)
        }

        override fun scheduleFallbackIdle(habitId: Long, triggerAtMillis: Long, isTestTrigger: Boolean, isSnooze: Boolean) {
            scheduled += Triple(habitId, triggerAtMillis, isSnooze)
        }

        override fun cancelTrigger(habitId: Long, isTestTrigger: Boolean, isSnooze: Boolean) {
            cancelled += Triple(habitId, isTestTrigger, isSnooze)
        }
    }

    @Test
    fun dailyHabitCompletion_persistsRoomLogCancelsSnoozeClearsFrozenAndSchedulesTomorrow() = runTest {
        val dao = InMemoryCadenceDao()
        val frozenDao = InMemoryFrozenReminderDao()
        val repo = CadenceRepository(dao, InMemoryShieldRuleDao(), frozenDao = frozenDao)
        val dispatchTarget = FakeDispatchTarget()
        val today = LocalDate.of(2026, 12, 17)
        val nowMillis = LocalDateTime.of(2026, 12, 17, 8, 25).atZone(zone).toInstant().toEpochMilli()
        val scheduler = HabitAlarmScheduler(
            dao = dao,
            dispatchTarget = dispatchTarget,
            clockMillis = { nowMillis },
            zoneIdProvider = { zone },
        )

        val wakeUpId = repo.saveHabit(
            HabitEntity(
                title = "Wake Up",
                frequencyType = FrequencyType.DAILY.name,
                scheduledTimeMinutes = 8 * 60 + 30,
                strictness = StrictnessTier.ALARM.name,
                isActive = true,
            ),
        )
        val wakeUp = dao.getHabitById(wakeUpId)!!
        frozenDao.upsert(
            FrozenReminderEntity(
                habitId = wakeUpId,
                title = "Wake Up",
                subtitle = "08:30 Daily",
                strictness = StrictnessTier.ALARM.name,
                queuedAtEpochMs = nowMillis,
                dateKey = today.toString(),
            ),
        )

        val cancelledNotifications = mutableListOf<Long>()
        var stoppedAlarmService = false
        var stoppedWatcherCheck = false

        val nowCompleted = TodayCompletionController.setHabitCompleted(
            habit = wakeUp,
            completed = true,
            date = today,
            cadenceRepository = repo,
            habitAlarmScheduler = scheduler,
            cancelNotification = { id -> cancelledNotifications += id },
            stopAlarmService = { stoppedAlarmService = true },
            stopWatcherIfEmpty = { stoppedWatcherCheck = true },
        )

        assertTrue(nowCompleted)
        assertEquals(listOf(wakeUpId), cancelledNotifications)
        assertTrue(stoppedAlarmService)
        assertTrue(stoppedWatcherCheck)

        // Room log persisted & observeTodayHabits emits completed immediately
        val storedLog = dao.getLogForHabitDate(wakeUpId, today.toString())
        assertNotNull(storedLog)
        assertTrue(storedLog!!.isCompleted)
        assertEquals(1, storedLog.completedCount)
        assertTrue(repo.observeTodayHabits(today).first().single { it.habit.id == wakeUpId }.isCompleted)

        // Frozen entry removed, today's snooze cancelled, tomorrow 08:30 scheduled
        assertEquals(0, frozenDao.countOnce())
        assertTrue(dispatchTarget.cancelled.any { it.first == wakeUpId && !it.second && it.third })
        val tomorrow830 = LocalDateTime.of(2026, 12, 18, 8, 30).atZone(zone).toInstant().toEpochMilli()
        assertTrue(dispatchTarget.scheduled.any { it.first == wakeUpId && it.second == tomorrow830 && !it.third })

        // Undo reverts completion cleanly
        val afterUndo = TodayCompletionController.setHabitCompleted(
            habit = wakeUp,
            completed = false,
            date = today,
            cadenceRepository = repo,
            habitAlarmScheduler = scheduler,
        )
        assertFalse(afterUndo)
        assertFalse(dao.getLogForHabitDate(wakeUpId, today.toString())!!.isCompleted)
        assertFalse(repo.observeTodayHabits(today).first().single { it.habit.id == wakeUpId }.isCompleted)
    }

    @Test
    fun weeklyHabitCompletion_persistsLogAndSchedulesNextWeek() = runTest {
        val dao = InMemoryCadenceDao()
        val repo = CadenceRepository(dao, InMemoryShieldRuleDao())
        val dispatchTarget = FakeDispatchTarget()
        val friday = LocalDate.of(2026, 12, 18) // Friday
        val nowMillis = LocalDateTime.of(2026, 12, 18, 17, 50).atZone(zone).toInstant().toEpochMilli()
        val scheduler = HabitAlarmScheduler(
            dao = dao,
            dispatchTarget = dispatchTarget,
            clockMillis = { nowMillis },
            zoneIdProvider = { zone },
        )

        val sessionId = repo.saveHabit(
            HabitEntity(
                title = "Friday Content Session",
                frequencyType = FrequencyType.WEEKLY.name,
                scheduledTimeMinutes = 18 * 60,
                daysOfWeekMask = HabitEntity.dayBit(DayOfWeek.FRIDAY),
                strictness = StrictnessTier.LOCKDOWN.name,
                isActive = true,
            ),
        )
        val session = dao.getHabitById(sessionId)!!

        val completed = TodayCompletionController.setHabitCompleted(
            habit = session,
            completed = true,
            date = friday,
            cadenceRepository = repo,
            habitAlarmScheduler = scheduler,
        )

        assertTrue(completed)
        assertTrue(repo.observeTodayHabits(friday).first().single { it.habit.id == sessionId }.isCompleted)
        val nextFriday1800 = LocalDateTime.of(2026, 12, 25, 18, 0).atZone(zone).toInstant().toEpochMilli()
        assertTrue(dispatchTarget.scheduled.any { it.first == sessionId && it.second == nextFriday1800 && !it.third })
    }
}
