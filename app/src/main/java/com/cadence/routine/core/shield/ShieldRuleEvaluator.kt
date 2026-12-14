package com.cadence.routine.core.shield

import androidx.compose.runtime.Immutable
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.HabitLogEntity
import com.cadence.routine.data.local.entity.ShieldRuleEntity
import com.cadence.routine.data.local.entity.ShieldRuleType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Immutable
data class ShieldBlockDecision(
    val ruleId: Long,
    val ruleTitle: String,
    val ruleType: ShieldRuleType,
    val blockedPackage: String,
    val reasonSubtitle: String,
    val linkedHabitId: Long?,
    val linkedHabitTitle: String?,
    val gracePassesRemainingToday: Int,
)

/**
 * Pure, deterministic evaluator deciding whether the active foreground package
 * should be blocked right now across SCHEDULED, DAILY_LIMIT, and HABIT_GATED rules.
 */
object ShieldRuleEvaluator {

    const val CADENCE_PACKAGE = "com.cadence.routine"

    private val ALWAYS_ALLOWED_PACKAGES = setOf(
        CADENCE_PACKAGE,
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.emergency",
        "com.android.incallui",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.google.android.permissioncontroller",
        "com.android.permissioncontroller",
    )

    fun isPackageAlwaysAllowed(
        packageName: String,
        launcherPackages: Set<String> = emptySet(),
        imePackages: Set<String> = emptySet(),
    ): Boolean {
        if (packageName.isBlank()) return true
        return packageName in ALWAYS_ALLOWED_PACKAGES ||
            packageName in launcherPackages ||
            packageName in imePackages
    }

    fun evaluate(
        packageName: String?,
        rules: List<ShieldRuleEntity>,
        habitsById: Map<Long, HabitEntity>,
        logsByHabitId: Map<Long, HabitLogEntity>,
        usageMillisByPackage: Map<String, Long>,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        launcherPackages: Set<String> = emptySet(),
        imePackages: Set<String> = emptySet(),
    ): ShieldBlockDecision? {
        if (packageName.isNullOrBlank()) return null
        if (isPackageAlwaysAllowed(packageName, launcherPackages, imePackages)) return null

        val nowZdt = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val today = nowZdt.toLocalDate()
        val todayKey = today.toString()
        val nowMinute = nowZdt.hour * 60 + nowZdt.minute
        val todayBit = HabitEntity.dayBit(today.dayOfWeek)
        val yesterdayBit = HabitEntity.dayBit(today.minusDays(1).dayOfWeek)

        for (rule in rules) {
            if (!rule.isActive) continue
            val blocked = rule.blockedPackages()
            if (packageName !in blocked) continue
            if (nowMillis < rule.gracePassUntilEpochMs) continue

            val passesRemaining = rule.remainingGracePassesToday(todayKey)

            when (rule.ruleType) {
                ShieldRuleType.SCHEDULED -> {
                    val matchesSchedule = isWithinScheduledWindow(
                        startMinutes = rule.startTimeMinutes,
                        endMinutes = rule.endTimeMinutes,
                        daysOfWeekMask = rule.daysOfWeekMask,
                        nowMinute = nowMinute,
                        todayBit = todayBit,
                        yesterdayBit = yesterdayBit,
                    )
                    if (matchesSchedule) {
                        return ShieldBlockDecision(
                            ruleId = rule.id,
                            ruleTitle = rule.title,
                            ruleType = ShieldRuleType.SCHEDULED,
                            blockedPackage = packageName,
                            reasonSubtitle = "${rule.title} active until ${HabitEntity.formatMinutes(rule.endTimeMinutes)}",
                            linkedHabitId = null,
                            linkedHabitTitle = null,
                            gracePassesRemainingToday = passesRemaining,
                        )
                    }
                }

                ShieldRuleType.DAILY_LIMIT -> {
                    if (rule.daysOfWeekMask != 0 && (rule.daysOfWeekMask and todayBit) == 0) {
                        continue
                    }
                    val limitMinutes = rule.dailyLimitMinutes.coerceAtLeast(1)
                    val limitMillis = limitMinutes * 60_000L
                    val ruleUsageMillis = blocked.sumOf { usageMillisByPackage[it] ?: 0L }
                    if (ruleUsageMillis >= limitMillis) {
                        return ShieldBlockDecision(
                            ruleId = rule.id,
                            ruleTitle = rule.title,
                            ruleType = ShieldRuleType.DAILY_LIMIT,
                            blockedPackage = packageName,
                            reasonSubtitle = "${limitMinutes}m daily limit reached",
                            linkedHabitId = null,
                            linkedHabitTitle = null,
                            gracePassesRemainingToday = passesRemaining,
                        )
                    }
                }

                ShieldRuleType.HABIT_GATED -> {
                    if (rule.daysOfWeekMask != 0 && (rule.daysOfWeekMask and todayBit) == 0) {
                        continue
                    }
                    val activationMinute = rule.startTimeMinutes.coerceIn(0, 23 * 60 + 59)
                    if (nowMinute < activationMinute) continue

                    val linkedId = rule.linkedHabitId ?: continue
                    val linkedHabit = habitsById[linkedId] ?: continue
                    if (!linkedHabit.isScheduledForDate(today)) continue

                    if (!isHabitCompletedToday(linkedHabit, logsByHabitId[linkedId])) {
                        return ShieldBlockDecision(
                            ruleId = rule.id,
                            ruleTitle = rule.title,
                            ruleType = ShieldRuleType.HABIT_GATED,
                            blockedPackage = packageName,
                            reasonSubtitle = "Complete ${linkedHabit.title} to unlock",
                            linkedHabitId = linkedHabit.id,
                            linkedHabitTitle = linkedHabit.title,
                            gracePassesRemainingToday = passesRemaining,
                        )
                    }
                }
            }
        }

        return null
    }

    internal fun isHabitCompletedToday(habit: HabitEntity, log: HabitLogEntity?): Boolean {
        if (log == null) return false
        return if (habit.resolvedFrequency() == FrequencyType.INTERVAL) {
            log.isCompleted || log.completedCount >= habit.targetCount.coerceAtLeast(1)
        } else {
            log.isCompleted
        }
    }

    internal fun isWithinScheduledWindow(
        startMinutes: Int,
        endMinutes: Int,
        daysOfWeekMask: Int,
        nowMinute: Int,
        todayBit: Int,
        yesterdayBit: Int,
    ): Boolean {
        if (daysOfWeekMask == 0) return false
        val start = startMinutes.coerceIn(0, 24 * 60)
        val end = endMinutes.coerceIn(0, 24 * 60)
        return when {
            start == end -> (daysOfWeekMask and todayBit) != 0
            start < end -> (daysOfWeekMask and todayBit) != 0 && nowMinute in start until end
            else -> {
                // Overnight window (e.g. 23:30 -> 07:00): tonight from start..midnight OR last night's 00:00..end
                ((daysOfWeekMask and todayBit) != 0 && nowMinute >= start) ||
                    ((daysOfWeekMask and yesterdayBit) != 0 && nowMinute < end)
            }
        }
    }
}
