package com.cadence.routine

import com.cadence.routine.core.alarm.FrozenReminderResumer
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.StrictnessTier
import com.cadence.routine.data.local.entity.FrozenReminderEntity
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FrozenReminderResumerTest {

    private val today = "2026-12-16"
    private val yesterday = "2026-12-15"

    private fun habit(
        id: Long,
        title: String = "Habit $id",
        strictness: StrictnessTier = StrictnessTier.GENTLE,
        isActive: Boolean = true,
    ) = HabitEntity(
        id = id,
        title = title,
        frequencyType = FrequencyType.DAILY.name,
        strictness = strictness.name,
        isActive = isActive,
    )

    private fun frozen(
        habitId: Long,
        strictness: StrictnessTier,
        queuedAt: Long,
        dateKey: String = today,
        isTest: Boolean = false,
    ) = FrozenReminderEntity(
        habitId = habitId,
        title = "Title $habitId",
        subtitle = "Sub $habitId",
        strictness = strictness.name,
        queuedAtEpochMs = queuedAt,
        dateKey = dateKey,
        isTestTrigger = isTest,
    )

    @Test
    fun deduplicatesRepeatedHabitTriggersByHabitId() = runTest {
        val frozenDao = InMemoryFrozenReminderDao()
        frozenDao.upsert(frozen(habitId = 10L, strictness = StrictnessTier.GENTLE, queuedAt = 1000L))
        frozenDao.upsert(frozen(habitId = 10L, strictness = StrictnessTier.ALARM, queuedAt = 2500L))
        frozenDao.upsert(frozen(habitId = 20L, strictness = StrictnessTier.LOCKDOWN, queuedAt = 1500L))

        val stored = frozenDao.getAllOnce()
        assertEquals(2, stored.size)
        val habit10 = stored.first { it.habitId == 10L }
        assertEquals(StrictnessTier.ALARM.name, habit10.strictness)
        assertEquals(2500L, habit10.queuedAtEpochMs)
    }

    @Test
    fun prunesStaleDeletedPausedAndCompletedButKeepsSyntheticTest() = runTest {
        val entries = listOf(
            frozen(habitId = 1L, strictness = StrictnessTier.GENTLE, queuedAt = 100L, dateKey = yesterday),
            frozen(habitId = 2L, strictness = StrictnessTier.ALARM, queuedAt = 200L), // deleted
            frozen(habitId = 3L, strictness = StrictnessTier.ALARM, queuedAt = 300L), // paused
            frozen(habitId = 4L, strictness = StrictnessTier.LOCKDOWN, queuedAt = 400L), // completed today
            frozen(habitId = 5L, strictness = StrictnessTier.GENTLE, queuedAt = 500L), // valid gentle
            frozen(habitId = -3L, strictness = StrictnessTier.LOCKDOWN, queuedAt = 600L, isTest = true), // valid test
        )
        val habitsById = mapOf(
            1L to habit(1L),
            3L to habit(3L, strictness = StrictnessTier.ALARM, isActive = false),
            4L to habit(4L, strictness = StrictnessTier.LOCKDOWN, isActive = true),
            5L to habit(5L, strictness = StrictnessTier.GENTLE, isActive = true),
        )

        val plan = FrozenReminderResumer.evaluateResumePlan(
            entries = entries,
            todayDateKey = today,
            habitsById = habitsById,
            completedTodayHabitIds = setOf(4L),
            isRingerNormal = true,
        )

        assertEquals(listOf(1L, 2L, 3L, 4L), plan.toPruneHabitIds)
        assertEquals(listOf(5L), plan.gentleToFire.map { it.habitId })
        assertEquals(-3L, plan.nextUrgentToFire?.habitId)
        assertEquals(0, plan.deferredUrgentCount)
    }

    @Test
    fun prioritizesGentleImmediateAndPopsSingleHighestUrgentLockdownBeforeAlarm() = runTest {
        val frozenDao = InMemoryFrozenReminderDao()
        frozenDao.upsert(frozen(habitId = 1L, strictness = StrictnessTier.ALARM, queuedAt = 1000L))
        frozenDao.upsert(frozen(habitId = 2L, strictness = StrictnessTier.LOCKDOWN, queuedAt = 2000L))
        frozenDao.upsert(frozen(habitId = 3L, strictness = StrictnessTier.LOCKDOWN, queuedAt = 1500L))
        frozenDao.upsert(frozen(habitId = 4L, strictness = StrictnessTier.GENTLE, queuedAt = 2500L))
        frozenDao.upsert(frozen(habitId = 5L, strictness = StrictnessTier.GENTLE, queuedAt = 500L))

        val habitsById = mapOf(
            1L to habit(1L, strictness = StrictnessTier.ALARM),
            2L to habit(2L, strictness = StrictnessTier.LOCKDOWN),
            3L to habit(3L, strictness = StrictnessTier.LOCKDOWN),
            4L to habit(4L, strictness = StrictnessTier.GENTLE),
            5L to habit(5L, strictness = StrictnessTier.GENTLE),
        )

        val pass1 = FrozenReminderResumer.evaluateResumePlan(
            entries = frozenDao.getAllOnce(),
            todayDateKey = today,
            habitsById = habitsById,
            completedTodayHabitIds = emptySet(),
            isRingerNormal = true,
        )
        assertEquals(listOf(5L, 4L), pass1.gentleToFire.map { it.habitId })
        assertEquals(3L, pass1.nextUrgentToFire?.habitId) // oldest LOCKDOWN wins over ALARM 1000L and LOCKDOWN 2000L
        assertEquals(2, pass1.deferredUrgentCount)

        // Simulate firing gentle items and top urgent item, leaving the remaining 2 queued for 3s chain
        frozenDao.deleteByHabitIds(listOf(5L, 4L, 3L))
        val pass2 = FrozenReminderResumer.evaluateResumePlan(
            entries = frozenDao.getAllOnce(),
            todayDateKey = today,
            habitsById = habitsById,
            completedTodayHabitIds = emptySet(),
            isRingerNormal = true,
        )
        assertTrue(pass2.gentleToFire.isEmpty())
        assertEquals(2L, pass2.nextUrgentToFire?.habitId) // remaining LOCKDOWN before older ALARM
        assertEquals(1, pass2.deferredUrgentCount)

        frozenDao.deleteByHabitId(2L)
        val pass3 = FrozenReminderResumer.evaluateResumePlan(
            entries = frozenDao.getAllOnce(),
            todayDateKey = today,
            habitsById = habitsById,
            completedTodayHabitIds = emptySet(),
            isRingerNormal = true,
        )
        assertEquals(1L, pass3.nextUrgentToFire?.habitId)
        assertEquals(0, pass3.deferredUrgentCount)
    }

    @Test
    fun reFreezeGuardHaltsAndPreservesQueueWhenRingerNotNormal() = runTest {
        val frozenDao = InMemoryFrozenReminderDao()
        frozenDao.upsert(frozen(habitId = 1L, strictness = StrictnessTier.GENTLE, queuedAt = 1000L))
        frozenDao.upsert(frozen(habitId = 2L, strictness = StrictnessTier.LOCKDOWN, queuedAt = 2000L))

        val plan = FrozenReminderResumer.evaluateResumePlan(
            entries = frozenDao.getAllOnce(),
            todayDateKey = today,
            habitsById = mapOf(
                1L to habit(1L, strictness = StrictnessTier.GENTLE),
                2L to habit(2L, strictness = StrictnessTier.LOCKDOWN),
            ),
            completedTodayHabitIds = emptySet(),
            isRingerNormal = false,
        )

        assertTrue(plan.toPruneHabitIds.isEmpty())
        assertTrue(plan.gentleToFire.isEmpty())
        assertNull(plan.nextUrgentToFire)
        assertEquals(2, frozenDao.countOnce())
    }
}
