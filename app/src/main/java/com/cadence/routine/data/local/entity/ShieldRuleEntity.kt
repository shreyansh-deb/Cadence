package com.cadence.routine.data.local.entity

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.cadence.routine.data.local.HabitColorTone
import com.cadence.routine.data.local.HabitEntity

enum class ShieldRuleType(
    val label: String,
    val summary: String,
) {
    SCHEDULED("Quiet Hours", "Lock apps during sleep or focus hours"),
    DAILY_LIMIT("Daily Cap", "Lock apps once daily time budget runs out"),
    HABIT_GATED("Earn Unlock", "Apps stay locked until you finish a habit"),
}

@Immutable
@Entity(tableName = "shield_rules")
data class ShieldRuleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val ruleType: ShieldRuleType = ShieldRuleType.SCHEDULED,
    val blockedPackagesCsv: String = "",
    val startTimeMinutes: Int = 23 * 60 + 30,
    val endTimeMinutes: Int = 7 * 60,
    val daysOfWeekMask: Int = HabitEntity.ALL_DAYS_MASK,
    val dailyLimitMinutes: Int = 45,
    val linkedHabitId: Long? = null,
    val isActive: Boolean = true,
    val gracePassUntilEpochMs: Long = 0L,
    val gracePassesUsedToday: Int = 0,
    val gracePassDateKey: String = "",
) {
    fun blockedPackages(): List<String> = blockedPackagesCsv
        .split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()

    fun remainingGracePassesToday(dateKey: String): Int {
        val used = if (gracePassDateKey == dateKey) gracePassesUsedToday.coerceAtLeast(0) else 0
        return (MAX_DAILY_GRACE_PASSES - used).coerceIn(0, MAX_DAILY_GRACE_PASSES)
    }

    fun usedGracePassesToday(dateKey: String): Int {
        return if (gracePassDateKey == dateKey) gracePassesUsedToday.coerceAtLeast(0) else 0
    }

    fun windowLabel(): String =
        "${HabitEntity.formatMinutes(startTimeMinutes)} - ${HabitEntity.formatMinutes(endTimeMinutes)}"

    fun resolvedTone(): HabitColorTone = when (ruleType) {
        ShieldRuleType.SCHEDULED -> HabitColorTone.PLUM
        ShieldRuleType.DAILY_LIMIT -> HabitColorTone.BRONZE
        ShieldRuleType.HABIT_GATED -> HabitColorTone.TEAL
    }

    companion object {
        const val MAX_DAILY_GRACE_PASSES = 2
    }
}
