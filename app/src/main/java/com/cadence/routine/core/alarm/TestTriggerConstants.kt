package com.cadence.routine.core.alarm

import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitColorTone
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.HabitIconKey
import com.cadence.routine.data.local.StrictnessTier

/**
 * Dedicated synthetic payload constants and disjoint PendingIntent / notification ID ranges
 * so Developer Lab & sandbox tests can never collide with or mutate real user habits.
 */
object TestTriggerConstants {

    const val TEST_HABIT_ID: Long = -999L
    const val TEST_TITLE: String = "Test Routine"
    const val TEST_SUBTITLE: String = "Sandbox test — no real data will change"
    const val TEST_IS_INTERVAL: Boolean = false
    const val EXTRA_IS_TEST_TRIGGER: String = "extra_is_test_trigger"

    const val TEST_DISMISSED_TOAST: String = "Test dismissed — no real data modified"

    const val TEST_REQUEST_CODE_BASE: Int = 999_000
    const val TEST_NOTIFICATION_ID: Int = 999_100

    fun isTest(habitId: Long, isTestTrigger: Boolean): Boolean =
        isTestTrigger || habitId <= 0L

    fun requestCodeForStrictness(strictness: StrictnessTier): Int =
        TEST_REQUEST_CODE_BASE + strictness.ordinal

    fun frozenKeyForStrictness(strictness: StrictnessTier): Long =
        TEST_HABIT_ID - strictness.ordinal

    fun syntheticHabit(strictness: StrictnessTier = StrictnessTier.GENTLE): HabitEntity =
        HabitEntity(
            id = TEST_HABIT_ID,
            title = TEST_TITLE,
            subtitle = TEST_SUBTITLE,
            iconKey = HabitIconKey.FOCUS.name,
            colorTone = HabitColorTone.PLUM.name,
            frequencyType = if (TEST_IS_INTERVAL) {
                FrequencyType.INTERVAL.name
            } else {
                FrequencyType.DAILY.name
            },
            strictness = strictness.name,
            isActive = true,
        )
}
