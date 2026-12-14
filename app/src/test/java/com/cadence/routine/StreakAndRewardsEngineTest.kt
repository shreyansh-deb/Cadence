package com.cadence.routine

import com.cadence.routine.core.rewards.EasterEggDetector
import com.cadence.routine.core.rewards.EasterEggId
import com.cadence.routine.core.rewards.MilestoneId
import com.cadence.routine.core.rewards.StreakAndRewardsEngine
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.HabitIconKey
import com.cadence.routine.data.local.HabitLogEntity
import com.cadence.routine.data.local.StrictnessTier
import com.cadence.routine.data.repository.HabitWithLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

class StreakAndRewardsEngineTest {

    @Test
    fun weeklyHabitStreak_preservesStreakAcrossNonScheduledDays() {
        // Friday Content Session (ONLY Fridays), tested on Monday Dec 14, 2026
        val weeklyHabit = HabitEntity(
            id = 10L,
            title = "Friday Content Session",
            frequencyType = FrequencyType.WEEKLY.name,
            daysOfWeekMask = HabitEntity.dayBit(DayOfWeek.FRIDAY),
            scheduledTimeMinutes = 18 * 60,
            isActive = true,
        )
        val mondayToday = LocalDate.of(2026, 12, 14)
        // Completed last 3 Fridays: Dec 11, Dec 4, Nov 27
        val logs = listOf(
            HabitLogEntity(habitId = 10L, dateKey = "2026-12-11", completedCount = 1, isCompleted = true),
            HabitLogEntity(habitId = 10L, dateKey = "2026-12-04", completedCount = 1, isCompleted = true),
            HabitLogEntity(habitId = 10L, dateKey = "2026-11-27", completedCount = 1, isCompleted = true),
        )

        val summary = StreakAndRewardsEngine.computeSummary(
            habits = listOf(weeklyHabit),
            logs = logs,
            today = mondayToday,
        )

        assertEquals(3, summary.perHabitStreaks[10L])
        assertTrue(MilestoneId.SPARK_3D in summary.unlockedMilestones)
    }

    @Test
    fun weeklyHabitStreak_breaksWhenPreviousScheduledDayWasMissed() {
        val weeklyHabit = HabitEntity(
            id = 10L,
            title = "Friday Content Session",
            frequencyType = FrequencyType.WEEKLY.name,
            daysOfWeekMask = HabitEntity.dayBit(DayOfWeek.FRIDAY),
            isActive = true,
        )
        val mondayToday = LocalDate.of(2026, 12, 14)
        // Missed Dec 11 (Friday), completed Dec 4 (Friday)
        val logs = listOf(
            HabitLogEntity(habitId = 10L, dateKey = "2026-12-04", completedCount = 1, isCompleted = true),
        )

        val summary = StreakAndRewardsEngine.computeSummary(
            habits = listOf(weeklyHabit),
            logs = logs,
            today = mondayToday,
        )

        assertEquals(0, summary.perHabitStreaks[10L])
    }

    @Test
    fun streaksAndMilestones_unlockHydrationHeroAndPerfectDaysCleanly() {
        val hydration = HabitEntity(
            id = 1L,
            title = "Hydration",
            iconKey = HabitIconKey.WATER.name,
            frequencyType = FrequencyType.INTERVAL.name,
            targetCount = 8,
            isActive = true,
        )
        val dryFruits = HabitEntity(
            id = 2L,
            title = "Evening Dry Fruits",
            iconKey = HabitIconKey.NUTRITION.name,
            frequencyType = FrequencyType.DAILY.name,
            targetCount = 1,
            isActive = true,
        )
        val today = LocalDate.of(2026, 12, 14)
        val logs = mutableListOf<HabitLogEntity>()
        // 5 consecutive days meeting hydration goal, 3 days also completing dry fruits (3 Perfect Days)
        for (offset in 0L..4L) {
            val dk = today.minusDays(offset).toString()
            logs += HabitLogEntity(habitId = 1L, dateKey = dk, completedCount = 8, isCompleted = true)
            if (offset <= 2L) {
                logs += HabitLogEntity(habitId = 2L, dateKey = dk, completedCount = 1, isCompleted = true)
            }
        }

        val summary = StreakAndRewardsEngine.computeSummary(
            habits = listOf(hydration, dryFruits),
            logs = logs,
            today = today,
            shieldKeeperEarned = true,
        )

        assertEquals(5, summary.hydrationGoalStreak)
        assertEquals(5, summary.momentumStreak)
        assertEquals(3, summary.perfectDaysCount)
        assertTrue(MilestoneId.FIRST_SIP in summary.unlockedMilestones)
        assertTrue(MilestoneId.SPARK_3D in summary.unlockedMilestones)
        assertTrue(MilestoneId.HYDRATION_HERO in summary.unlockedMilestones)
        assertTrue(MilestoneId.PERFECT_DAY in summary.unlockedMilestones)
        assertTrue(MilestoneId.SHIELD_KEEPER in summary.unlockedMilestones)
    }

    @Test
    fun easterEggDetector_triggersDoubleHydrationAndOceanCertified() {
        val water = HabitEntity(
            id = 1L,
            title = "Hydration",
            iconKey = HabitIconKey.WATER.name,
            frequencyType = FrequencyType.INTERVAL.name,
            targetCount = 8,
        )
        val list = listOf(HabitWithLog(water, completedCount = 16, isCompleted = true))

        val doubleGoal = EasterEggDetector.detectOnAction(
            completedHabit = water,
            newCompletedCount = 16,
            todayHabitsAfterAction = list,
            habitStreakAfterAction = 1,
            nowDateTime = LocalDateTime.of(2026, 12, 14, 15, 0),
        )
        assertTrue(EasterEggId.HYDRATION_200 in doubleGoal.newlyTriggeredEggs)
        assertEquals(EasterEggId.HYDRATION_200, doubleGoal.primaryToastEgg)

        val tripleGoal = EasterEggDetector.detectOnAction(
            completedHabit = water,
            newCompletedCount = 24,
            todayHabitsAfterAction = listOf(HabitWithLog(water, completedCount = 24, isCompleted = true)),
            habitStreakAfterAction = 1,
            nowDateTime = LocalDateTime.of(2026, 12, 14, 18, 0),
            alreadyPoppedToday = setOf(EasterEggId.HYDRATION_200),
        )
        assertTrue(EasterEggId.HYDRATION_300 in tripleGoal.newlyTriggeredEggs)
        assertEquals(EasterEggId.HYDRATION_300, tripleGoal.primaryToastEgg)
    }

    @Test
    fun easterEggDetector_earlyBirdAndMidnightClutchBoundaries() {
        val habit = HabitEntity(
            id = 2L,
            title = "Stretch",
            frequencyType = FrequencyType.DAILY.name,
            scheduledTimeMinutes = 7 * 60,
        )
        val list = listOf(HabitWithLog(habit, completedCount = 1, isCompleted = true))

        val beforeDawn = EasterEggDetector.detectOnAction(
            completedHabit = habit,
            newCompletedCount = 1,
            todayHabitsAfterAction = list,
            habitStreakAfterAction = 1,
            nowDateTime = LocalDateTime.of(2026, 12, 14, 3, 59),
        )
        assertFalse(EasterEggId.EARLY_BIRD in beforeDawn.newlyTriggeredEggs)

        val earlyDawn = EasterEggDetector.detectOnAction(
            completedHabit = habit,
            newCompletedCount = 1,
            todayHabitsAfterAction = list,
            habitStreakAfterAction = 1,
            nowDateTime = LocalDateTime.of(2026, 12, 14, 4, 0),
        )
        assertTrue(EasterEggId.EARLY_BIRD in earlyDawn.newlyTriggeredEggs)

        val endEarlyWindow = EasterEggDetector.detectOnAction(
            completedHabit = habit,
            newCompletedCount = 1,
            todayHabitsAfterAction = list,
            habitStreakAfterAction = 1,
            nowDateTime = LocalDateTime.of(2026, 12, 14, 6, 30),
        )
        assertTrue(EasterEggId.EARLY_BIRD in endEarlyWindow.newlyTriggeredEggs)

        val beforeClutch = EasterEggDetector.detectOnAction(
            completedHabit = habit,
            newCompletedCount = 1,
            todayHabitsAfterAction = list,
            habitStreakAfterAction = 1,
            nowDateTime = LocalDateTime.of(2026, 12, 14, 23, 29),
        )
        assertFalse(EasterEggId.MIDNIGHT_CLUTCH in beforeClutch.newlyTriggeredEggs)

        val midnightClutch = EasterEggDetector.detectOnAction(
            completedHabit = habit,
            newCompletedCount = 1,
            todayHabitsAfterAction = list,
            habitStreakAfterAction = 1,
            nowDateTime = LocalDateTime.of(2026, 12, 14, 23, 45),
        )
        assertTrue(EasterEggId.MIDNIGHT_CLUTCH in midnightClutch.newlyTriggeredEggs)
    }

    @Test
    fun easterEggDetector_cleanSweepNutritionIronWillAndSpeedRunner() {
        val dryFruits = HabitEntity(
            id = 2L,
            title = "Evening Dry Fruits",
            frequencyType = FrequencyType.DAILY.name,
            scheduledTimeMinutes = 19 * 60 + 30,
            strictness = StrictnessTier.LOCKDOWN.name,
        )
        val walk = HabitEntity(
            id = 3L,
            title = "Evening Walk",
            frequencyType = FrequencyType.DAILY.name,
            scheduledTimeMinutes = 18 * 60,
        )
        val completedList = listOf(
            HabitWithLog(dryFruits, completedCount = 1, isCompleted = true),
            HabitWithLog(walk, completedCount = 1, isCompleted = true),
        )

        val result = EasterEggDetector.detectOnAction(
            completedHabit = dryFruits,
            newCompletedCount = 1,
            todayHabitsAfterAction = completedList,
            habitStreakAfterAction = 3,
            nowDateTime = LocalDateTime.of(2026, 12, 14, 18, 45), // 45m early!
            snoozedToday = false,
        )

        assertTrue(EasterEggId.NUTRITION_CONNOISSEUR in result.newlyTriggeredEggs)
        assertTrue(EasterEggId.IRON_WILL in result.newlyTriggeredEggs)
        assertTrue(EasterEggId.SPEED_RUNNER in result.newlyTriggeredEggs)
        assertTrue(EasterEggId.CLEAN_SWEEP in result.newlyTriggeredEggs)
        assertEquals(EasterEggId.CLEAN_SWEEP, result.primaryToastEgg)

        // Snoozing a Lockdown habit prevents Iron Will from triggering
        val snoozedResult = EasterEggDetector.detectOnAction(
            completedHabit = dryFruits,
            newCompletedCount = 1,
            todayHabitsAfterAction = listOf(HabitWithLog(dryFruits, 1, true)),
            habitStreakAfterAction = 1,
            nowDateTime = LocalDateTime.of(2026, 12, 14, 20, 0),
            snoozedToday = true,
        )
        assertFalse(EasterEggId.IRON_WILL in snoozedResult.newlyTriggeredEggs)
        assertNull(snoozedResult.primaryToastEgg)
    }
}
