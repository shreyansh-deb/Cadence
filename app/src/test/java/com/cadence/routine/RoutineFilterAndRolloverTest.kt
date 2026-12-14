package com.cadence.routine

import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitColorTone
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.HabitIconKey
import com.cadence.routine.data.local.StrictnessTier
import com.cadence.routine.data.local.TimeOfDayBucket
import com.cadence.routine.data.repository.CadenceRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class RoutineFilterAndRolloverTest {

    @Test
    fun todayFiltering_showsWeeklyHabitOnlyOnMatchingWeekdays() = runTest {
        val dao = InMemoryCadenceDao()
        val repo = CadenceRepository(dao, InMemoryShieldRuleDao())

        repo.saveHabit(
            HabitEntity(
                title = "Hydration",
                iconKey = HabitIconKey.WATER.name,
                frequencyType = FrequencyType.INTERVAL.name,
                targetCount = 8,
                isActive = true,
                sortOrder = 0,
            ),
        )
        repo.saveHabit(
            HabitEntity(
                title = "Evening Dry Fruits",
                iconKey = HabitIconKey.NUTRITION.name,
                frequencyType = FrequencyType.DAILY.name,
                scheduledTimeMinutes = 19 * 60 + 30,
                isActive = true,
                sortOrder = 1,
            ),
        )
        repo.saveHabit(
            HabitEntity(
                title = "Friday Content Session",
                iconKey = HabitIconKey.FOCUS.name,
                frequencyType = FrequencyType.WEEKLY.name,
                scheduledTimeMinutes = 18 * 60,
                daysOfWeekMask = HabitEntity.dayBit(DayOfWeek.FRIDAY),
                isActive = true,
                sortOrder = 2,
            ),
        )

        val thursday = LocalDate.of(2026, 12, 17) // Thursday
        val friday = LocalDate.of(2026, 12, 18) // Friday
        val saturday = LocalDate.of(2026, 12, 19) // Saturday

        val thursdayTitles = repo.observeTodayHabits(thursday).first().map { it.habit.title }
        val fridayTitles = repo.observeTodayHabits(friday).first().map { it.habit.title }
        val saturdayTitles = repo.observeTodayHabits(saturday).first().map { it.habit.title }

        assertEquals(listOf("Hydration", "Evening Dry Fruits"), thursdayTitles)
        assertEquals(listOf("Hydration", "Evening Dry Fruits", "Friday Content Session"), fridayTitles)
        assertEquals(listOf("Hydration", "Evening Dry Fruits"), saturdayTitles)
    }

    @Test
    fun todayFiltering_hidesPausedHabits() = runTest {
        val dao = InMemoryCadenceDao()
        val repo = CadenceRepository(dao, InMemoryShieldRuleDao())

        val activeId = repo.saveHabit(HabitEntity(title = "Active Habit", isActive = true))
        val pausedId = repo.saveHabit(HabitEntity(title = "Paused Habit", isActive = true))
        repo.setHabitActive(pausedId, false)

        val todayItems = repo.observeTodayHabits(LocalDate.of(2026, 12, 14)).first()
        assertEquals(listOf(activeId), todayItems.map { it.habit.id })
    }

    @Test
    fun midnightDateRollover_resetsTodayViewToZeroWithoutDeletingPreviousDayLogs() = runTest {
        val dao = InMemoryCadenceDao()
        val repo = CadenceRepository(dao, InMemoryShieldRuleDao())

        val hydrationId = repo.saveHabit(
            HabitEntity(
                title = "Hydration",
                iconKey = HabitIconKey.WATER.name,
                frequencyType = FrequencyType.INTERVAL.name,
                targetCount = 8,
                isActive = true,
                sortOrder = 0,
            ),
        )
        val dryFruitsId = repo.saveHabit(
            HabitEntity(
                title = "Evening Dry Fruits",
                frequencyType = FrequencyType.DAILY.name,
                targetCount = 1,
                isActive = true,
                sortOrder = 1,
            ),
        )

        val hydration = repo.getHabitById(hydrationId)!!
        val dryFruits = repo.getHabitById(dryFruitsId)!!

        val day1 = LocalDate.of(2026, 12, 14)
        val day2 = LocalDate.of(2026, 12, 15)

        // Log progress on Day 1
        repeat(5) { repo.incrementIntervalHabit(hydration, delta = 1, date = day1) }
        repo.toggleHabitCompletion(dryFruits, date = day1)

        val day1Items = repo.observeTodayHabits(day1).first().associateBy { it.habit.id }
        assertEquals(5, day1Items[hydrationId]?.completedCount)
        assertFalse(day1Items[hydrationId]?.isCompleted == true)
        assertEquals(1, day1Items[dryFruitsId]?.completedCount)
        assertTrue(day1Items[dryFruitsId]?.isCompleted == true)

        // Roll over past midnight into Day 2: UI sees clean 0 / incomplete state
        val day2Items = repo.observeTodayHabits(day2).first().associateBy { it.habit.id }
        assertEquals(0, day2Items[hydrationId]?.completedCount)
        assertFalse(day2Items[hydrationId]?.isCompleted == true)
        assertEquals(0, day2Items[dryFruitsId]?.completedCount)
        assertFalse(day2Items[dryFruitsId]?.isCompleted == true)

        // Previous day's logs remain preserved in persistence
        val preservedHydration = repo.getTodayLog(hydrationId, date = day1)
        val preservedDryFruits = repo.getTodayLog(dryFruitsId, date = day1)
        assertEquals(5, preservedHydration?.completedCount)
        assertTrue(preservedDryFruits?.isCompleted == true)
    }

    @Test
    fun onboardingHydrationUpsert_preventsDuplicateRowsWhenTutorialReplayed() = runTest {
        val dao = InMemoryCadenceDao()
        val repo = CadenceRepository(dao, InMemoryShieldRuleDao())

        val first = repo.upsertOnboardingHydrationHabit(
            startTimeMinutes = 8 * 60,
            endTimeMinutes = 24 * 60,
            intervalMinutes = 90,
            targetCount = 8,
            glassSizeMl = 300,
            strictness = StrictnessTier.GENTLE,
        )

        val updated = repo.upsertOnboardingHydrationHabit(
            startTimeMinutes = 7 * 60,
            endTimeMinutes = 22 * 60,
            intervalMinutes = 60,
            targetCount = 10,
            glassSizeMl = 250,
            strictness = StrictnessTier.ALARM,
        )

        val allHabits = repo.observeAllHabits().first()
        assertEquals(1, allHabits.size)
        assertEquals(first.id, updated.id)
        assertEquals(10, updated.targetCount)
        assertEquals(60, updated.intervalMinutes)
        assertEquals(StrictnessTier.ALARM.name, updated.strictness)
        assertEquals(HabitColorTone.PLUM.name, updated.colorTone)
    }

    @Test
    fun timeOfDayBucket_resolvesExactBoundaryMinutesCleanly() {
        assertEquals(TimeOfDayBucket.NIGHT, TimeOfDayBucket.fromMinutes(0))
        assertEquals(TimeOfDayBucket.NIGHT, TimeOfDayBucket.fromMinutes(3 * 60 + 59)) // 03:59
        assertEquals(TimeOfDayBucket.MORNING, TimeOfDayBucket.fromMinutes(4 * 60)) // 04:00
        assertEquals(TimeOfDayBucket.MORNING, TimeOfDayBucket.fromMinutes(11 * 60 + 59)) // 11:59
        assertEquals(TimeOfDayBucket.AFTERNOON, TimeOfDayBucket.fromMinutes(12 * 60)) // 12:00
        assertEquals(TimeOfDayBucket.AFTERNOON, TimeOfDayBucket.fromMinutes(16 * 60 + 59)) // 16:59
        assertEquals(TimeOfDayBucket.EVENING, TimeOfDayBucket.fromMinutes(17 * 60)) // 17:00
        assertEquals(TimeOfDayBucket.EVENING, TimeOfDayBucket.fromMinutes(20 * 60 + 59)) // 20:59
        assertEquals(TimeOfDayBucket.NIGHT, TimeOfDayBucket.fromMinutes(21 * 60)) // 21:00
        assertEquals(TimeOfDayBucket.NIGHT, TimeOfDayBucket.fromMinutes(23 * 60 + 59)) // 23:59
        assertEquals(TimeOfDayBucket.NIGHT, TimeOfDayBucket.fromMinutes(24 * 60)) // 24:00
    }
}
