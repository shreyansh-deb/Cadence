package com.cadence.routine.data.local

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import com.cadence.routine.data.local.entity.ShieldRuleType
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

enum class FrequencyType(val label: String) {
    INTERVAL("Interval"),
    DAILY("Daily"),
    WEEKLY("Weekly"),
}

enum class StrictnessTier(val label: String, val summary: String) {
    GENTLE("Gentle", "Quiet visual cue and droplet chime"),
    ALARM("Alarm", "Persistent chime until checked off"),
    LOCKDOWN("Lockdown", "Full-screen focus lock with 3s hold"),
}

enum class HabitColorTone(val label: String) {
    ROYAL_BLUE("Royal"),
    PLUM("Plum"),
    TEAL("Teal"),
    BRONZE("Bronze"),
    ROSE("Rose"),
}

enum class HabitIconKey(val label: String) {
    WATER("Hydration"),
    NUTRITION("Nutrition"),
    FOCUS("Focus"),
    FITNESS("Movement"),
    READ("Reading"),
    SLEEP("Rest"),
}

enum class TimeOfDayBucket(val label: String) {
    MORNING("Morning"),
    AFTERNOON("Afternoon"),
    EVENING("Evening"),
    NIGHT("Night");

    companion object {
        fun fromMinutes(minutesOfDay: Int): TimeOfDayBucket {
            val normalized = ((minutesOfDay % 1440) + 1440) % 1440
            return when (normalized) {
                in 240..719 -> MORNING
                in 720..1019 -> AFTERNOON
                in 1020..1259 -> EVENING
                else -> NIGHT
            }
        }
    }
}

@Immutable
@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val subtitle: String = "",
    val iconKey: String = HabitIconKey.FOCUS.name,
    val colorTone: String = HabitColorTone.ROYAL_BLUE.name,
    val frequencyType: String = FrequencyType.DAILY.name,
    val startTimeMinutes: Int = 8 * 60,
    val endTimeMinutes: Int = 24 * 60,
    val intervalMinutes: Int = 90,
    val targetCount: Int = 1,
    val scheduledTimeMinutes: Int = 9 * 60,
    val daysOfWeekMask: Int = ALL_DAYS_MASK,
    val strictness: String = StrictnessTier.GENTLE.name,
    val isActive: Boolean = true,
    val sortOrder: Int = 0,
    val linkedParentHabitId: Long? = null,
    val linkedDelayMinutes: Int = 10,
    val linkedFallbackToStartTime: Boolean = true,
    val nextScheduledEpochMs: Long = 0L,
) {
    fun resolvedFrequency(): FrequencyType =
        runCatching { FrequencyType.valueOf(frequencyType) }.getOrDefault(FrequencyType.DAILY)

    fun resolvedStrictness(): StrictnessTier =
        runCatching { StrictnessTier.valueOf(strictness) }.getOrDefault(StrictnessTier.GENTLE)

    fun resolvedColorTone(): HabitColorTone =
        runCatching { HabitColorTone.valueOf(colorTone) }.getOrDefault(HabitColorTone.ROYAL_BLUE)

    fun resolvedIconKey(): HabitIconKey =
        runCatching { HabitIconKey.valueOf(iconKey) }.getOrDefault(HabitIconKey.FOCUS)

    fun isScheduledForDate(date: LocalDate): Boolean {
        if (!isActive) return false
        return when (resolvedFrequency()) {
            FrequencyType.INTERVAL, FrequencyType.DAILY -> true
            FrequencyType.WEEKLY -> {
                val bit = 1 shl (date.dayOfWeek.value - 1)
                (daysOfWeekMask and bit) != 0
            }
        }
    }

    fun timeOfDayBucket(): TimeOfDayBucket {
        val minute = when (resolvedFrequency()) {
            FrequencyType.INTERVAL -> startTimeMinutes
            FrequencyType.DAILY, FrequencyType.WEEKLY -> scheduledTimeMinutes
        }
        return TimeOfDayBucket.fromMinutes(minute)
    }

    fun scheduleSummary(): String = when (resolvedFrequency()) {
        FrequencyType.INTERVAL ->
            "${formatMinutes(startTimeMinutes)} - ${formatMinutes(endTimeMinutes)}  •  Every ${intervalMinutes}m"
        FrequencyType.DAILY ->
            "${formatMinutes(scheduledTimeMinutes)} Daily"
        FrequencyType.WEEKLY ->
            "${formatDaysMask(daysOfWeekMask)} at ${formatMinutes(scheduledTimeMinutes)}"
    }

    companion object {
        const val ALL_DAYS_MASK = 0b1111111

        fun dayBit(day: DayOfWeek): Int = 1 shl (day.value - 1)

        fun formatMinutes(minutes: Int): String {
            val clamped = minutes.coerceIn(0, 24 * 60)
            if (clamped == 24 * 60) return "24:00"
            val h = clamped / 60
            val m = clamped % 60
            return String.format(Locale.US, "%02d:%02d", h, m)
        }

        fun formatDaysMask(mask: Int): String {
            val shortNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            val active = shortNames.indices.filter { (mask and (1 shl it)) != 0 }.map { shortNames[it] }
            return when {
                active.isEmpty() -> "No days"
                active.size == 7 -> "Every day"
                else -> active.joinToString(", ")
            }
        }
    }
}

@Immutable
@Entity(
    tableName = "habit_logs",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["habitId", "dateKey"], unique = true),
        Index(value = ["dateKey"]),
    ],
)
data class HabitLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val habitId: Long,
    val dateKey: String,
    val completedCount: Int = 0,
    val isCompleted: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
)

class CadenceTypeConverters {
    @TypeConverter
    fun fromFrequency(value: FrequencyType): String = value.name

    @TypeConverter
    fun toFrequency(raw: String): FrequencyType =
        runCatching { FrequencyType.valueOf(raw) }.getOrDefault(FrequencyType.DAILY)

    @TypeConverter
    fun fromShieldRuleType(value: ShieldRuleType): String = value.name

    @TypeConverter
    fun toShieldRuleType(raw: String): ShieldRuleType =
        runCatching { ShieldRuleType.valueOf(raw) }.getOrDefault(ShieldRuleType.SCHEDULED)
}
