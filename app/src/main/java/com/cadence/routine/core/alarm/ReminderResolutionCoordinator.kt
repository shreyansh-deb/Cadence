package com.cadence.routine.core.alarm

import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.HabitIconKey
import com.cadence.routine.data.local.entity.ShieldRuleType
import com.cadence.routine.data.repository.CadenceRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDate

data class ReminderResolutionResult(
    val wasTestTrigger: Boolean,
    val resolvedHabit: HabitEntity?,
    val shouldRefreshHydrationWidget: Boolean,
    val earnedShieldKeeper: Boolean,
)

/**
 * Single authoritative completion/snooze gate shared by notifications, overlays, and LockdownActivity.
 * Enforces an unconditional write/schedule block whenever [isTestTrigger] is true or [habitId] <= 0.
 */
object ReminderResolutionCoordinator {

    suspend fun resolveCompletion(
        habitId: Long,
        isTestTrigger: Boolean,
        cadenceRepository: CadenceRepository,
        habitAlarmScheduler: HabitAlarmScheduler,
        fallbackHabit: HabitEntity? = null,
        today: LocalDate = LocalDate.now(),
        onShieldKeeperEarned: suspend () -> Unit = {},
        onRefreshHydrationWidget: suspend () -> Unit = {},
    ): ReminderResolutionResult {
        if (TestTriggerConstants.isTest(habitId, isTestTrigger)) {
            return ReminderResolutionResult(
                wasTestTrigger = true,
                resolvedHabit = fallbackHabit,
                shouldRefreshHydrationWidget = false,
                earnedShieldKeeper = false,
            )
        }

        val habit = fallbackHabit?.takeIf { it.id == habitId }
            ?: cadenceRepository.getHabitById(habitId)
            ?: return ReminderResolutionResult(
                wasTestTrigger = false,
                resolvedHabit = null,
                shouldRefreshHydrationWidget = false,
                earnedShieldKeeper = false,
            )

        var refreshWidget = false
        if (habit.resolvedFrequency() == FrequencyType.INTERVAL) {
            cadenceRepository.incrementIntervalHabit(habit, delta = 1, date = today)
            if (habit.resolvedIconKey() == HabitIconKey.WATER) {
                refreshWidget = true
                onRefreshHydrationWidget()
            }
        } else {
            cadenceRepository.markHabitCompletedForToday(habit, date = today)
        }

        cadenceRepository.removeFrozenReminder(habit.id)
        habitAlarmScheduler.cancelPendingSnooze(habit.id)
        habitAlarmScheduler.scheduleHabit(habit, minLeadMs = 15_000L)

        val linkedShield = cadenceRepository.observeActiveShields().first()
            .any { it.ruleType == ShieldRuleType.HABIT_GATED && it.linkedHabitId == habit.id }
        if (linkedShield) {
            onShieldKeeperEarned()
        }

        return ReminderResolutionResult(
            wasTestTrigger = false,
            resolvedHabit = habit,
            shouldRefreshHydrationWidget = refreshWidget,
            earnedShieldKeeper = linkedShield,
        )
    }

    suspend fun resolveSnooze(
        habitId: Long,
        isTestTrigger: Boolean,
        delayMinutes: Int,
        cadenceRepository: CadenceRepository,
        habitAlarmScheduler: HabitAlarmScheduler,
        today: LocalDate = LocalDate.now(),
        onSnoozeRecorded: suspend (habitId: Long, dateKey: String) -> Unit = { _, _ -> },
    ): Boolean {
        if (TestTriggerConstants.isTest(habitId, isTestTrigger)) {
            return false
        }

        cadenceRepository.removeFrozenReminder(habitId)
        onSnoozeRecorded(habitId, today.toString())
        habitAlarmScheduler.scheduleSnooze(
            habitId = habitId,
            delayMinutes = delayMinutes,
            isTestTrigger = false,
        )
        return true
    }
}
