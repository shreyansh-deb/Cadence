package com.cadence.routine.data.local.entity

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.cadence.routine.data.local.HabitEntity

enum class QuietAfterWindowPolicy(
    val label: String,
    val summary: String,
) {
    DROP(
        label = "Drop",
        summary = "Discard reminders silently during this window",
    ),
    HOLD_AND_RESUME(
        label = "Hold & Resume",
        summary = "Hold reminders quietly and deliver them when the window ends",
    ),
}

@Immutable
@Entity(tableName = "quiet_windows")
data class QuietWindowEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val iconKey: String = ICON_BEDTIME,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val daysOfWeekMask: Int = HabitEntity.ALL_DAYS_MASK,
    val afterWindowPolicy: String = QuietAfterWindowPolicy.DROP.name,
    val isEnabled: Boolean = false,
) {
    fun resolvedPolicy(): QuietAfterWindowPolicy =
        runCatching { QuietAfterWindowPolicy.valueOf(afterWindowPolicy) }
            .getOrDefault(QuietAfterWindowPolicy.DROP)

    fun isOvernight(): Boolean = startMinuteOfDay > endMinuteOfDay

    fun timeRangeLabel(): String {
        val start = HabitEntity.formatMinutes(startMinuteOfDay)
        val end = HabitEntity.formatMinutes(endMinuteOfDay)
        return "$start – $end"
    }

    fun isTestWindow(): Boolean = name.startsWith(TEST_WINDOW_PREFIX)

    companion object {
        const val ICON_BEDTIME = "bedtime"
        const val ICON_SCHOOL = "school"
        const val ICON_WORK = "work"
        const val ICON_SELF_IMPROVEMENT = "self_improvement"
        const val ICON_NOTIFICATIONS_PAUSED = "notifications_paused"

        const val TEST_WINDOW_PREFIX = "[Test] "

        val ALL_ICON_KEYS = listOf(
            ICON_BEDTIME,
            ICON_SCHOOL,
            ICON_WORK,
            ICON_SELF_IMPROVEMENT,
            ICON_NOTIFICATIONS_PAUSED,
        )

        fun defaultSeeds(): List<QuietWindowEntity> = listOf(
            QuietWindowEntity(
                name = "Sleep",
                iconKey = ICON_BEDTIME,
                startMinuteOfDay = 23 * 60 + 30,
                endMinuteOfDay = 7 * 60,
                daysOfWeekMask = HabitEntity.ALL_DAYS_MASK,
                afterWindowPolicy = QuietAfterWindowPolicy.DROP.name,
                isEnabled = false,
            ),
            QuietWindowEntity(
                name = "College",
                iconKey = ICON_SCHOOL,
                startMinuteOfDay = 9 * 60,
                endMinuteOfDay = 16 * 60,
                daysOfWeekMask = 31, // Mon-Fri
                afterWindowPolicy = QuietAfterWindowPolicy.HOLD_AND_RESUME.name,
                isEnabled = false,
            ),
        )
    }
}
