package com.cadence.routine.core.rewards

import androidx.compose.runtime.Immutable
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.HabitIconKey
import com.cadence.routine.data.local.HabitLogEntity
import java.time.LocalDate

enum class MilestoneId(
    val title: String,
    val subtitle: String,
    val badgeMetric: String,
) {
    FIRST_SIP("First Sip", "Log your very first glass of water", "1 glass"),
    SPARK_3D("3-Day Spark", "Keep daily momentum alive for 3 days", "3d"),
    RHYTHM_7D("7-Day Rhythm", "Hit a 7-day consistency streak", "7d"),
    LOCKED_IN_14D("14-Day Locked In", "Stay consistent for two full weeks", "14d"),
    UNBREAKABLE_30D("30-Day Unbreakable", "Complete a 30-day unbroken run", "30d"),
    HYDRATION_HERO("Hydration Hero", "Meet your hydration goal 5 days in a row", "5d water"),
    SHIELD_KEEPER("Shield Keeper", "Earn your first habit-gated app unlock", "1 unlock"),
    PERFECT_DAY("Perfect Day", "Finish 100% of a day's scheduled habits", "100%"),
}

@Immutable
data class RewardsSummary(
    val perHabitStreaks: Map<Long, Int> = emptyMap(),
    val momentumStreak: Int = 0,
    val hydrationGoalStreak: Int = 0,
    val perfectDaysCount: Int = 0,
    val bestHabitStreak: Int = 0,
    val unlockedMilestones: Set<MilestoneId> = emptySet(),
    val unlockedEasterEggs: Set<EasterEggId> = emptySet(),
)

/**
 * Pure, deterministic streak and milestone calculator over [HabitEntity] schedules
 * and [HabitLogEntity] completion history.
 */
object StreakAndRewardsEngine {

    private const val MAX_LOOKBACK_DAYS = 365L

    fun computeSummary(
        habits: List<HabitEntity>,
        logs: List<HabitLogEntity>,
        today: LocalDate = LocalDate.now(),
        persistedMilestoneKeys: Set<String> = emptySet(),
        persistedEasterEggKeys: Set<String> = emptySet(),
        shieldKeeperEarned: Boolean = false,
    ): RewardsSummary {
        val habitsById = habits.associateBy { it.id }
        val logsByHabitDate = logs.associateBy { it.habitId to it.dateKey }
        val logsByDate = logs.groupBy { it.dateKey }

        val perHabitStreaks = habits.associate { habit ->
            habit.id to computeHabitStreak(habit, logsByHabitDate, today)
        }

        val momentumStreak = computeMomentumStreak(habitsById, logsByDate, today)
        val hydrationHabits = habits.filter { isHydrationHabit(it) }
        val hydrationGoalStreak = hydrationHabits.maxOfOrNull { hydration ->
            computeHabitStreak(hydration, logsByHabitDate, today)
        } ?: 0

        val perfectDaysCount = computePerfectDaysCount(
            activeHabits = habits.filter { it.isActive },
            logsByHabitDate = logsByHabitDate,
            loggedDateKeys = logsByDate.keys,
            today = today,
        )

        val bestHabitStreak = perHabitStreaks.values.maxOrNull() ?: 0
        val peakStreak = maxOf(momentumStreak, bestHabitStreak)

        val anySipLogged = logs.any { log ->
            val h = habitsById[log.habitId]
            h != null && isHydrationHabit(h) && log.completedCount >= 1
        }

        val computedMilestones = buildSet {
            if (anySipLogged) add(MilestoneId.FIRST_SIP)
            if (peakStreak >= 3) add(MilestoneId.SPARK_3D)
            if (peakStreak >= 7) add(MilestoneId.RHYTHM_7D)
            if (peakStreak >= 14) add(MilestoneId.LOCKED_IN_14D)
            if (peakStreak >= 30) add(MilestoneId.UNBREAKABLE_30D)
            if (hydrationGoalStreak >= 5) add(MilestoneId.HYDRATION_HERO)
            if (shieldKeeperEarned) add(MilestoneId.SHIELD_KEEPER)
            if (perfectDaysCount >= 1) add(MilestoneId.PERFECT_DAY)
        }

        val restoredMilestones = persistedMilestoneKeys.mapNotNull { raw ->
            runCatching { MilestoneId.valueOf(raw) }.getOrNull()
        }.toSet()

        val restoredEggs = persistedEasterEggKeys.mapNotNull { raw ->
            runCatching { EasterEggId.valueOf(raw) }.getOrNull()
        }.toSet()

        return RewardsSummary(
            perHabitStreaks = perHabitStreaks,
            momentumStreak = momentumStreak,
            hydrationGoalStreak = hydrationGoalStreak,
            perfectDaysCount = perfectDaysCount,
            bestHabitStreak = bestHabitStreak,
            unlockedMilestones = computedMilestones + restoredMilestones,
            unlockedEasterEggs = restoredEggs,
        )
    }

    /**
     * Counts consecutive scheduled days completed up to [today], skipping non-scheduled days
     * cleanly for [FrequencyType.WEEKLY] habits without breaking their streak.
     * If [today] is scheduled and still pending, yesterday's completed chain remains intact.
     */
    fun computeHabitStreak(
        habit: HabitEntity,
        logsByHabitDate: Map<Pair<Long, String>, HabitLogEntity>,
        today: LocalDate = LocalDate.now(),
    ): Int {
        var streak = 0
        for (offset in 0L..MAX_LOOKBACK_DAYS) {
            val date = today.minusDays(offset)
            if (!isHabitScheduledIgnoreActive(habit, date)) {
                continue
            }
            val log = logsByHabitDate[habit.id to date.toString()]
            if (isLogComplete(habit, log)) {
                streak += 1
            } else if (offset == 0L) {
                // Today is still in progress; keep yesterday's completed streak intact.
                continue
            } else {
                break
            }
        }
        return streak
    }

    private fun computeMomentumStreak(
        habitsById: Map<Long, HabitEntity>,
        logsByDate: Map<String, List<HabitLogEntity>>,
        today: LocalDate,
    ): Int {
        var streak = 0
        for (offset in 0L..MAX_LOOKBACK_DAYS) {
            val date = today.minusDays(offset)
            val dayLogs = logsByDate[date.toString()].orEmpty()
            val completedAny = dayLogs.any { log ->
                val habit = habitsById[log.habitId]
                if (habit != null) isLogComplete(habit, log) else log.isCompleted
            }
            if (completedAny) {
                streak += 1
            } else if (offset == 0L) {
                continue
            } else {
                break
            }
        }
        return streak
    }

    private fun computePerfectDaysCount(
        activeHabits: List<HabitEntity>,
        logsByHabitDate: Map<Pair<Long, String>, HabitLogEntity>,
        loggedDateKeys: Set<String>,
        today: LocalDate,
    ): Int {
        if (activeHabits.isEmpty()) return 0
        val candidateDates = (loggedDateKeys + today.toString())
            .mapNotNull { raw -> runCatching { LocalDate.parse(raw) }.getOrNull() }
            .distinct()

        var perfectDays = 0
        for (date in candidateDates) {
            val scheduledForDay = activeHabits.filter { it.isScheduledForDate(date) }
            if (scheduledForDay.isEmpty()) continue
            val allCompleted = scheduledForDay.all { habit ->
                isLogComplete(habit, logsByHabitDate[habit.id to date.toString()])
            }
            if (allCompleted) {
                perfectDays += 1
            }
        }
        return perfectDays
    }

    internal fun isLogComplete(habit: HabitEntity, log: HabitLogEntity?): Boolean {
        if (log == null) return false
        return if (habit.resolvedFrequency() == FrequencyType.INTERVAL) {
            log.isCompleted || log.completedCount >= habit.targetCount.coerceAtLeast(1)
        } else {
            log.isCompleted
        }
    }

    internal fun isHydrationHabit(habit: HabitEntity): Boolean =
        habit.resolvedFrequency() == FrequencyType.INTERVAL &&
            (habit.resolvedIconKey() == HabitIconKey.WATER ||
                habit.title.equals("Hydration", ignoreCase = true))

    private fun isHabitScheduledIgnoreActive(habit: HabitEntity, date: LocalDate): Boolean {
        return when (habit.resolvedFrequency()) {
            FrequencyType.INTERVAL, FrequencyType.DAILY -> true
            FrequencyType.WEEKLY -> {
                val bit = 1 shl (date.dayOfWeek.value - 1)
                (habit.daysOfWeekMask and bit) != 0
            }
        }
    }
}
