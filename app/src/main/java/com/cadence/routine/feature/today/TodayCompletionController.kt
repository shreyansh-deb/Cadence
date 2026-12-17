package com.cadence.routine.feature.today

import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.repository.CadenceRepository
import com.cadence.routine.core.alarm.HabitAlarmScheduler
import java.time.LocalDate

/**
 * Deterministic completion/unmark state transition shared between Today UI gestures and unit tests.
 */
object TodayCompletionController {

    suspend fun setHabitCompleted(
        habit: HabitEntity,
        completed: Boolean,
        date: LocalDate,
        cadenceRepository: CadenceRepository,
        habitAlarmScheduler: HabitAlarmScheduler,
        cancelNotification: (Long) -> Unit = {},
        stopAlarmService: () -> Unit = {},
        stopWatcherIfEmpty: suspend () -> Unit = {},
    ): Boolean {
        if (habit.id <= 0L) return false
        cancelNotification(habit.id)
        stopAlarmService()

        if (completed) {
            cadenceRepository.markHabitCompletedForToday(habit, date = date)
            cadenceRepository.removeFrozenReminder(habit.id)
            stopWatcherIfEmpty()
            habitAlarmScheduler.cancelPendingSnooze(habit.id)
        } else {
            cadenceRepository.setHabitLogState(
                habitId = habit.id,
                completedCount = 0,
                isCompleted = false,
                date = date,
            )
        }
        habitAlarmScheduler.scheduleHabit(habit)
        return completed
    }
}
