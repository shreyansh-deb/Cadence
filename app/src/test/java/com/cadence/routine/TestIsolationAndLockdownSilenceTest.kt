package com.cadence.routine

import com.cadence.routine.core.alarm.AlarmDispatchTarget
import com.cadence.routine.core.alarm.AlarmNotificationHelper
import com.cadence.routine.core.alarm.CadenceAlarmService
import com.cadence.routine.core.alarm.HabitAlarmScheduler
import com.cadence.routine.core.alarm.NotificationChannels
import com.cadence.routine.core.alarm.ReminderResolutionCoordinator
import com.cadence.routine.core.alarm.TestTriggerConstants
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.HabitIconKey
import com.cadence.routine.data.local.HabitLogEntity
import com.cadence.routine.data.local.StrictnessTier
import com.cadence.routine.data.local.entity.FrozenReminderEntity
import com.cadence.routine.data.local.entity.ShieldRuleEntity
import com.cadence.routine.data.local.entity.ShieldRuleType
import com.cadence.routine.data.repository.CadenceRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class TestIsolationAndLockdownSilenceTest {

    private data class RecordedSchedule(
        val kind: String,
        val habitId: Long,
        val triggerAtMillis: Long,
        val isTestTrigger: Boolean,
        val isSnooze: Boolean,
    )

    private class RecordingAlarmDispatchTarget : AlarmDispatchTarget {
        val schedules = mutableListOf<RecordedSchedule>()
        val cancellations = mutableListOf<Triple<Long, Boolean, Boolean>>()

        override fun canScheduleExactAlarms(): Boolean = true

        override fun scheduleAlarmClock(
            habitId: Long,
            triggerAtMillis: Long,
            isTestTrigger: Boolean,
            isSnooze: Boolean,
        ) {
            schedules += RecordedSchedule("ALARM_CLOCK", habitId, triggerAtMillis, isTestTrigger, isSnooze)
        }

        override fun scheduleExactIdle(
            habitId: Long,
            triggerAtMillis: Long,
            isTestTrigger: Boolean,
            isSnooze: Boolean,
        ) {
            schedules += RecordedSchedule("EXACT_IDLE", habitId, triggerAtMillis, isTestTrigger, isSnooze)
        }

        override fun scheduleFallbackIdle(
            habitId: Long,
            triggerAtMillis: Long,
            isTestTrigger: Boolean,
            isSnooze: Boolean,
        ) {
            schedules += RecordedSchedule("FALLBACK_IDLE", habitId, triggerAtMillis, isTestTrigger, isSnooze)
        }

        override fun cancelTrigger(
            habitId: Long,
            isTestTrigger: Boolean,
            isSnooze: Boolean,
        ) {
            cancellations += Triple(habitId, isTestTrigger, isSnooze)
        }
    }

    @Test
    fun syntheticTestPayloadAndRequestCodes_neverCollideWithRealHabits() = runTest {
        assertEquals(-999L, TestTriggerConstants.TEST_HABIT_ID)
        assertEquals("Test Routine", TestTriggerConstants.TEST_TITLE)
        assertFalse(TestTriggerConstants.TEST_IS_INTERVAL)

        val testNotifId = AlarmNotificationHelper.notificationIdForHabit(
            habitId = TestTriggerConstants.TEST_HABIT_ID,
            isTestTrigger = true,
        )
        assertEquals(TestTriggerConstants.TEST_NOTIFICATION_ID, testNotifId)

        val testRequestCodes = StrictnessTier.entries.map { tier ->
            HabitAlarmScheduler.computeTriggerRequestCode(
                habitId = TestTriggerConstants.TEST_HABIT_ID,
                isTestTrigger = true,
                isSnooze = false,
                overrideStrictness = tier,
            )
        }.toSet()
        assertEquals(StrictnessTier.entries.size, testRequestCodes.size)

        for (realId in 1L..500L) {
            val realRegular = HabitAlarmScheduler.computeTriggerRequestCode(
                habitId = realId,
                isTestTrigger = false,
                isSnooze = false,
            )
            val realSnooze = HabitAlarmScheduler.computeTriggerRequestCode(
                habitId = realId,
                isTestTrigger = false,
                isSnooze = true,
            )
            assertFalse(realRegular in testRequestCodes)
            assertFalse(realSnooze in testRequestCodes)
            assertFalse(AlarmNotificationHelper.notificationIdForHabit(realId, isTestTrigger = false) == testNotifId)
        }

        val dao = InMemoryCadenceDao()
        val dispatchTarget = RecordingAlarmDispatchTarget()
        val scheduler = HabitAlarmScheduler(
            dao = dao,
            dispatchTarget = dispatchTarget,
            clockMillis = { 1_700_000_000_000L },
            zoneIdProvider = { ZoneId.of("UTC") },
        )
        scheduler.scheduleTestTrigger(
            habitId = TestTriggerConstants.TEST_HABIT_ID,
            delaySeconds = 3,
            overrideStrictness = StrictnessTier.LOCKDOWN,
        )
        assertEquals(1, dispatchTarget.schedules.size)
        assertEquals("ALARM_CLOCK", dispatchTarget.schedules.single().kind)
        assertEquals(TestTriggerConstants.TEST_HABIT_ID, dispatchTarget.schedules.single().habitId)
        assertTrue(dispatchTarget.schedules.single().isTestTrigger)
    }

    @Test
    fun completionGuard_skipsAllRoomWidgetShieldAndSchedulerMutationsForTests() = runTest {
        val dao = InMemoryCadenceDao()
        val shieldDao = InMemoryShieldRuleDao()
        val frozenDao = InMemoryFrozenReminderDao()
        val dispatchTarget = RecordingAlarmDispatchTarget()
        val today = LocalDate.of(2026, 12, 16)
        val repository = CadenceRepository(dao = dao, shieldDao = shieldDao, frozenDao = frozenDao)
        val scheduler = HabitAlarmScheduler(
            dao = dao,
            dispatchTarget = dispatchTarget,
            clockMillis = { 1_700_000_000_000L },
            zoneIdProvider = { ZoneId.of("UTC") },
        )

        val hydrationId = dao.insertHabit(
            HabitEntity(
                title = "Hydration",
                iconKey = HabitIconKey.WATER.name,
                frequencyType = FrequencyType.INTERVAL.name,
                targetCount = 8,
                strictness = StrictnessTier.GENTLE.name,
                isActive = true,
            ),
        )
        dao.upsertLog(
            HabitLogEntity(
                habitId = hydrationId,
                dateKey = today.toString(),
                completedCount = 2,
                isCompleted = false,
            ),
        )
        shieldDao.upsert(
            ShieldRuleEntity(
                title = "Social Shield",
                ruleType = ShieldRuleType.HABIT_GATED,
                blockedPackagesCsv = "com.example.social",
                linkedHabitId = hydrationId,
                isActive = true,
            ),
        )
        frozenDao.upsert(
            FrozenReminderEntity(
                habitId = hydrationId,
                title = "Hydration",
                subtitle = "Every 90m",
                queuedAtEpochMs = 1_700_000_000_000L,
                dateKey = today.toString(),
                isTestTrigger = false,
            ),
        )

        var shieldKeeperCalls = 0
        var widgetRefreshCalls = 0

        val testFlagResult = ReminderResolutionCoordinator.resolveCompletion(
            habitId = hydrationId,
            isTestTrigger = true,
            cadenceRepository = repository,
            habitAlarmScheduler = scheduler,
            today = today,
            onShieldKeeperEarned = { shieldKeeperCalls++ },
            onRefreshHydrationWidget = { widgetRefreshCalls++ },
        )
        val negativeIdResult = ReminderResolutionCoordinator.resolveCompletion(
            habitId = TestTriggerConstants.TEST_HABIT_ID,
            isTestTrigger = false,
            cadenceRepository = repository,
            habitAlarmScheduler = scheduler,
            today = today,
            onShieldKeeperEarned = { shieldKeeperCalls++ },
            onRefreshHydrationWidget = { widgetRefreshCalls++ },
        )

        assertTrue(testFlagResult.wasTestTrigger)
        assertTrue(negativeIdResult.wasTestTrigger)
        assertEquals(2, dao.getLogForHabitDate(hydrationId, today.toString())?.completedCount)
        assertEquals(1, frozenDao.countOnce())
        assertEquals(0, shieldKeeperCalls)
        assertEquals(0, widgetRefreshCalls)
        assertTrue(dispatchTarget.schedules.isEmpty())
        assertTrue(dispatchTarget.cancellations.isEmpty())

        val realResult = ReminderResolutionCoordinator.resolveCompletion(
            habitId = hydrationId,
            isTestTrigger = false,
            cadenceRepository = repository,
            habitAlarmScheduler = scheduler,
            today = today,
            onShieldKeeperEarned = { shieldKeeperCalls++ },
            onRefreshHydrationWidget = { widgetRefreshCalls++ },
        )
        assertFalse(realResult.wasTestTrigger)
        assertEquals(3, dao.getLogForHabitDate(hydrationId, today.toString())?.completedCount)
        assertEquals(0, frozenDao.countOnce())
        assertEquals(1, shieldKeeperCalls)
        assertEquals(1, widgetRefreshCalls)
        assertTrue(dispatchTarget.schedules.any { it.habitId == hydrationId && !it.isTestTrigger })
    }

    @Test
    fun snoozeGuard_neverSchedulesRealSnoozeWhenTestTriggerOrNonPositiveId() = runTest {
        val dao = InMemoryCadenceDao()
        val shieldDao = InMemoryShieldRuleDao()
        val frozenDao = InMemoryFrozenReminderDao()
        val dispatchTarget = RecordingAlarmDispatchTarget()
        val repository = CadenceRepository(dao = dao, shieldDao = shieldDao, frozenDao = frozenDao)
        val scheduler = HabitAlarmScheduler(
            dao = dao,
            dispatchTarget = dispatchTarget,
            clockMillis = { 1_700_000_000_000L },
            zoneIdProvider = { ZoneId.of("UTC") },
        )

        val realHabitId = dao.insertHabit(
            HabitEntity(
                title = "Hydration",
                frequencyType = FrequencyType.INTERVAL.name,
                strictness = StrictnessTier.ALARM.name,
                isActive = true,
            ),
        )

        var recordedSnoozes = 0
        val flagSnoozeExecuted = ReminderResolutionCoordinator.resolveSnooze(
            habitId = realHabitId,
            isTestTrigger = true,
            delayMinutes = 15,
            cadenceRepository = repository,
            habitAlarmScheduler = scheduler,
            onSnoozeRecorded = { _, _ -> recordedSnoozes++ },
        )
        val negativeSnoozeExecuted = ReminderResolutionCoordinator.resolveSnooze(
            habitId = TestTriggerConstants.TEST_HABIT_ID,
            isTestTrigger = false,
            delayMinutes = 10,
            cadenceRepository = repository,
            habitAlarmScheduler = scheduler,
            onSnoozeRecorded = { _, _ -> recordedSnoozes++ },
        )
        scheduler.scheduleSnooze(habitId = realHabitId, delayMinutes = 15, isTestTrigger = true)
        scheduler.scheduleSnooze(habitId = TestTriggerConstants.TEST_HABIT_ID, delayMinutes = 15)

        assertFalse(flagSnoozeExecuted)
        assertFalse(negativeSnoozeExecuted)
        assertEquals(0, recordedSnoozes)
        assertTrue(dispatchTarget.schedules.isEmpty())
    }

    @Test
    fun lockdownMode_configAndNotificationSpecAreSilentWithZeroActions() {
        val lockdownConfig = CadenceAlarmService.modeConfigFor(StrictnessTier.LOCKDOWN)
        assertFalse(lockdownConfig.playLoopingAudio)
        assertFalse(lockdownConfig.playRhythmicVibrationLoop)
        assertTrue(lockdownConfig.playSingleArrivalHaptic)
        assertFalse(lockdownConfig.includeNotificationActions)
        assertFalse(lockdownConfig.autoSafetyTimeout)

        val alarmConfig = CadenceAlarmService.modeConfigFor(StrictnessTier.ALARM)
        assertTrue(alarmConfig.playLoopingAudio)
        assertTrue(alarmConfig.playRhythmicVibrationLoop)
        assertFalse(alarmConfig.playSingleArrivalHaptic)
        assertTrue(alarmConfig.includeNotificationActions)
        assertTrue(alarmConfig.autoSafetyTimeout)

        val lockdownNotifSpec = AlarmNotificationHelper.buildAlarmNotificationSpec(
            habitId = TestTriggerConstants.TEST_HABIT_ID,
            habitTitle = TestTriggerConstants.TEST_TITLE,
            habitSubtitle = TestTriggerConstants.TEST_SUBTITLE,
            isLockdown = true,
            isTestTrigger = true,
        )
        assertEquals(TestTriggerConstants.TEST_NOTIFICATION_ID, lockdownNotifSpec.notificationId)
        assertEquals(NotificationChannels.CHANNEL_LOCKDOWN, lockdownNotifSpec.channelId)
        assertEquals("Lockdown active • Test Routine", lockdownNotifSpec.title)
        assertTrue(lockdownNotifSpec.isSilent)
        assertFalse(lockdownNotifSpec.includeActions)

        val alarmNotifSpec = AlarmNotificationHelper.buildAlarmNotificationSpec(
            habitId = 4L,
            habitTitle = "Reading",
            habitSubtitle = "20:00 Daily",
            isLockdown = false,
            isTestTrigger = false,
        )
        assertEquals(NotificationChannels.CHANNEL_ALARM, alarmNotifSpec.channelId)
        assertEquals("Reading", alarmNotifSpec.title)
        assertFalse(alarmNotifSpec.isSilent)
        assertTrue(alarmNotifSpec.includeActions)
    }
}
