package com.cadence.routine.core.rewards

import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.HabitIconKey
import com.cadence.routine.data.local.StrictnessTier
import com.cadence.routine.data.repository.HabitWithLog
import java.time.LocalDateTime

enum class EasterEggId(
    val badgeTitle: String,
    val snackbarTitle: String,
    val wittyMessage: String,
) {
    HYDRATION_200(
        badgeTitle = "Aquaman Mode",
        snackbarTitle = "Aquaman Mode Unlocked",
        wittyMessage = "Double your hydration goal. Your kidneys are writing you a thank-you note.",
    ),
    HYDRATION_300(
        badgeTitle = "Ocean Certified",
        snackbarTitle = "Ocean Certified",
        wittyMessage = "Easy there, you're basically 90% water now.",
    ),
    EARLY_BIRD(
        badgeTitle = "Early Bird",
        snackbarTitle = "Before the World Woke Up",
        wittyMessage = "Crushing a habit at dawn hits different.",
    ),
    MIDNIGHT_CLUTCH(
        badgeTitle = "Midnight Clutch",
        snackbarTitle = "Buzzer Beater",
        wittyMessage = "Locked it in right before midnight.",
    ),
    NUTRITION_CONNOISSEUR(
        badgeTitle = "Brain Fuel Connoisseur",
        snackbarTitle = "Brain Fuel Connoisseur",
        wittyMessage = "Future you approves this crunch.",
    ),
    CLEAN_SWEEP(
        badgeTitle = "Clean Sweep",
        snackbarTitle = "100% Clean Sweep",
        wittyMessage = "Every single task handled today. Go enjoy your evening.",
    ),
    IRON_WILL(
        badgeTitle = "Iron Will",
        snackbarTitle = "Zero Excuses",
        wittyMessage = "You beat Lockdown head-on.",
    ),
    SPEED_RUNNER(
        badgeTitle = "Speed Runner",
        snackbarTitle = "Ahead of Schedule",
        wittyMessage = "Done before the reminder even had a chance.",
    ),
}

data class EasterEggEvaluationResult(
    val newlyTriggeredEggs: List<EasterEggId>,
    val primaryToastEgg: EasterEggId?,
)

/**
 * Pure detector for hidden task & hydration Easter Eggs triggered upon completion.
 */
object EasterEggDetector {

    private val NUTRITION_KEYWORDS = listOf(
        "dry fruit",
        "dryfruit",
        "nut",
        "almond",
        "walnut",
        "raisin",
        "pistachio",
        "cashew",
        "snack",
    )

    fun detectOnAction(
        completedHabit: HabitEntity,
        newCompletedCount: Int,
        todayHabitsAfterAction: List<HabitWithLog>,
        habitStreakAfterAction: Int,
        nowDateTime: LocalDateTime = LocalDateTime.now(),
        alreadyPoppedToday: Set<EasterEggId> = emptySet(),
        snoozedToday: Boolean = false,
    ): EasterEggEvaluationResult {
        val triggered = mutableListOf<EasterEggId>()
        val target = completedHabit.targetCount.coerceAtLeast(1)
        val minuteOfDay = nowDateTime.hour * 60 + nowDateTime.minute
        val isHydration = completedHabit.resolvedFrequency() == FrequencyType.INTERVAL &&
            (completedHabit.resolvedIconKey() == HabitIconKey.WATER ||
                completedHabit.title.equals("Hydration", ignoreCase = true))

        if (isHydration) {
            if (newCompletedCount >= target * 3 && EasterEggId.HYDRATION_300 !in alreadyPoppedToday) {
                triggered += EasterEggId.HYDRATION_300
            }
            if (newCompletedCount >= target * 2 && EasterEggId.HYDRATION_200 !in alreadyPoppedToday) {
                triggered += EasterEggId.HYDRATION_200
            }
        }

        // 04:00 - 06:30 (240..390)
        if (minuteOfDay in 240..390 && EasterEggId.EARLY_BIRD !in alreadyPoppedToday) {
            triggered += EasterEggId.EARLY_BIRD
        }

        // 23:30 - 23:59 (1410..1439)
        if (minuteOfDay in 1410..1439 && EasterEggId.MIDNIGHT_CLUTCH !in alreadyPoppedToday) {
            triggered += EasterEggId.MIDNIGHT_CLUTCH
        }

        // Dry fruits / nutrition ritual with 3+ day streak
        val lowerTitle = completedHabit.title.lowercase()
        val isNutritionRitual = NUTRITION_KEYWORDS.any { it in lowerTitle }
        if (isNutritionRitual &&
            habitStreakAfterAction >= 3 &&
            EasterEggId.NUTRITION_CONNOISSEUR !in alreadyPoppedToday
        ) {
            triggered += EasterEggId.NUTRITION_CONNOISSEUR
        }

        // Iron Will: Lockdown habit completed without snoozing today
        if (completedHabit.resolvedStrictness() == StrictnessTier.LOCKDOWN &&
            !snoozedToday &&
            EasterEggId.IRON_WILL !in alreadyPoppedToday
        ) {
            triggered += EasterEggId.IRON_WILL
        }

        // Speed Runner: Daily or Weekly habit completed >= 30m before its scheduled reminder time
        if (completedHabit.resolvedFrequency() != FrequencyType.INTERVAL) {
            val leadMinutes = completedHabit.scheduledTimeMinutes - minuteOfDay
            if (leadMinutes >= 30 && EasterEggId.SPEED_RUNNER !in alreadyPoppedToday) {
                triggered += EasterEggId.SPEED_RUNNER
            }
        }

        // Perfect Clean Sweep: >= 2 today habits exist and ALL are now completed
        if (todayHabitsAfterAction.size >= 2 &&
            todayHabitsAfterAction.all { it.isCompleted } &&
            EasterEggId.CLEAN_SWEEP !in alreadyPoppedToday
        ) {
            triggered += EasterEggId.CLEAN_SWEEP
        }

        val toastPriority = listOf(
            EasterEggId.HYDRATION_300,
            EasterEggId.HYDRATION_200,
            EasterEggId.CLEAN_SWEEP,
            EasterEggId.IRON_WILL,
            EasterEggId.NUTRITION_CONNOISSEUR,
            EasterEggId.EARLY_BIRD,
            EasterEggId.MIDNIGHT_CLUTCH,
            EasterEggId.SPEED_RUNNER,
        ).firstOrNull { it in triggered }

        return EasterEggEvaluationResult(
            newlyTriggeredEggs = triggered,
            primaryToastEgg = toastPriority,
        )
    }
}
