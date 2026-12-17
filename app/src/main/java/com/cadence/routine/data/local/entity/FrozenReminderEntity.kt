package com.cadence.routine.data.local.entity

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitColorTone
import com.cadence.routine.data.local.StrictnessTier

/**
 * Persists reminders frozen while the device ringer is in Silent or Vibrate mode,
 * keyed cleanly by [habitId] so repeated interval/alarm triggers deduplicate without spam.
 */
@Immutable
@Entity(tableName = "frozen_reminders")
data class FrozenReminderEntity(
    @PrimaryKey
    val habitId: Long,
    val title: String,
    val subtitle: String,
    val colorTone: String = HabitColorTone.PLUM.name,
    val strictness: String = StrictnessTier.GENTLE.name,
    val frequencyType: String = FrequencyType.DAILY.name,
    val queuedAtEpochMs: Long,
    val dateKey: String,
    val isTestTrigger: Boolean = false,
) {
    fun resolvedStrictness(): StrictnessTier =
        runCatching { StrictnessTier.valueOf(strictness) }.getOrDefault(StrictnessTier.GENTLE)

    fun resolvedColorTone(): HabitColorTone =
        runCatching { HabitColorTone.valueOf(colorTone) }.getOrDefault(HabitColorTone.PLUM)

    fun resolvedFrequency(): FrequencyType =
        runCatching { FrequencyType.valueOf(frequencyType) }.getOrDefault(FrequencyType.DAILY)
}
