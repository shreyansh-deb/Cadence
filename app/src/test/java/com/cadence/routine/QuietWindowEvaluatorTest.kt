package com.cadence.routine

import com.cadence.routine.core.alarm.FrozenReminderResumer
import com.cadence.routine.core.alarm.QuietTriggerDisposition
import com.cadence.routine.core.alarm.QuietWindowEvaluator
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.StrictnessTier
import com.cadence.routine.data.local.entity.FrozenReminderEntity
import com.cadence.routine.data.local.entity.QuietAfterWindowPolicy
import com.cadence.routine.data.local.entity.QuietWindowEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class QuietWindowEvaluatorTest {

    private val zone: ZoneId = ZoneId.of("UTC")

    private fun epochMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun defaultSeedsMatchSleepAndCollegeDisabledSpecs() {
        val seeds = QuietWindowEntity.defaultSeeds()
        assertEquals(2, seeds.size)

        val sleep = seeds[0]
        assertEquals("Sleep", sleep.name)
        assertEquals("bedtime", sleep.iconKey)
        assertEquals(23 * 60 + 30, sleep.startMinuteOfDay)
        assertEquals(7 * 60, sleep.endMinuteOfDay)
        assertEquals(127, sleep.daysOfWeekMask)
        assertEquals(QuietAfterWindowPolicy.DROP.name, sleep.afterWindowPolicy)
        assertFalse(sleep.isEnabled)

        val college = seeds[1]
        assertEquals("College", college.name)
        assertEquals("school", college.iconKey)
        assertEquals(9 * 60, college.startMinuteOfDay)
        assertEquals(16 * 60, college.endMinuteOfDay)
        assertEquals(31, college.daysOfWeekMask)
        assertEquals(QuietAfterWindowPolicy.HOLD_AND_RESUME.name, college.afterWindowPolicy)
        assertFalse(college.isEnabled)
    }

    @Test
    fun sameDayWindowBoundaries_inclusiveStartExclusiveEndAndWeekdayMask() {
        val college = QuietWindowEntity.defaultSeeds()[1].copy(id = 2L, isEnabled = true)

        // 2026-12-14 is Monday (inside Mon-Fri mask = 31)
        val beforeStart = QuietWindowEvaluator.evaluate(
            windows = listOf(college),
            manualPauseEnabled = false,
            manualPauseUntilEpochMs = 0L,
            manualPausePolicy = QuietAfterWindowPolicy.DROP.name,
            nowEpochMs = epochMillis(2026, 12, 14, 8, 59),
            zoneId = zone,
        )
        assertFalse(beforeStart.isActive)

        val atStart = QuietWindowEvaluator.evaluate(
            windows = listOf(college),
            manualPauseEnabled = false,
            manualPauseUntilEpochMs = 0L,
            manualPausePolicy = QuietAfterWindowPolicy.DROP.name,
            nowEpochMs = epochMillis(2026, 12, 14, 9, 0),
            zoneId = zone,
        )
        assertTrue(atStart.isActive)
        assertEquals("College", atStart.label)
        assertEquals(QuietAfterWindowPolicy.HOLD_AND_RESUME, atStart.effectivePolicy)
        assertEquals(epochMillis(2026, 12, 14, 16, 0), atStart.endsAtEpochMs)

        val atEnd = QuietWindowEvaluator.evaluate(
            windows = listOf(college),
            manualPauseEnabled = false,
            manualPauseUntilEpochMs = 0L,
            manualPausePolicy = QuietAfterWindowPolicy.DROP.name,
            nowEpochMs = epochMillis(2026, 12, 14, 16, 0),
            zoneId = zone,
        )
        assertFalse(atEnd.isActive)

        // 2026-12-19 is Saturday (outside Mon-Fri mask)
        val saturdayMidday = QuietWindowEvaluator.evaluate(
            windows = listOf(college),
            manualPauseEnabled = false,
            manualPauseUntilEpochMs = 0L,
            manualPausePolicy = QuietAfterWindowPolicy.DROP.name,
            nowEpochMs = epochMillis(2026, 12, 19, 11, 0),
            zoneId = zone,
        )
        assertFalse(saturdayMidday.isActive)
    }

    @Test
    fun overnightWindow_wrapsFridayNightIntoSaturdayMorningViaYesterdayWeekdayMask() {
        val weekdaySleep = QuietWindowEntity(
            id = 1L,
            name = "Sleep",
            iconKey = QuietWindowEntity.ICON_BEDTIME,
            startMinuteOfDay = 23 * 60 + 30,
            endMinuteOfDay = 7 * 60,
            daysOfWeekMask = 31, // Mon-Fri nights only
            afterWindowPolicy = QuietAfterWindowPolicy.DROP.name,
            isEnabled = true,
        )

        // Friday 2026-12-18 at 23:30 -> active until Saturday 07:00
        val fridayNight = QuietWindowEvaluator.evaluate(
            windows = listOf(weekdaySleep),
            manualPauseEnabled = false,
            manualPauseUntilEpochMs = 0L,
            manualPausePolicy = QuietAfterWindowPolicy.DROP.name,
            nowEpochMs = epochMillis(2026, 12, 18, 23, 30),
            zoneId = zone,
        )
        assertTrue(fridayNight.isActive)
        assertEquals(QuietAfterWindowPolicy.DROP, fridayNight.effectivePolicy)
        assertEquals(epochMillis(2026, 12, 19, 7, 0), fridayNight.endsAtEpochMs)

        // Saturday 2026-12-19 at 02:00 AM -> still active because Friday night carried over
        val saturdayEarlyAm = QuietWindowEvaluator.evaluate(
            windows = listOf(weekdaySleep),
            manualPauseEnabled = false,
            manualPauseUntilEpochMs = 0L,
            manualPausePolicy = QuietAfterWindowPolicy.DROP.name,
            nowEpochMs = epochMillis(2026, 12, 19, 2, 0),
            zoneId = zone,
        )
        assertTrue(saturdayEarlyAm.isActive)
        assertEquals(epochMillis(2026, 12, 19, 7, 0), saturdayEarlyAm.endsAtEpochMs)

        // Saturday 2026-12-19 at 07:00 AM -> cleanly ended
        val saturdayAtEnd = QuietWindowEvaluator.evaluate(
            windows = listOf(weekdaySleep),
            manualPauseEnabled = false,
            manualPauseUntilEpochMs = 0L,
            manualPausePolicy = QuietAfterWindowPolicy.DROP.name,
            nowEpochMs = epochMillis(2026, 12, 19, 7, 0),
            zoneId = zone,
        )
        assertFalse(saturdayAtEnd.isActive)

        // Sunday 2026-12-20 at 02:00 AM -> inactive because Saturday bit is unset
        val sundayEarlyAm = QuietWindowEvaluator.evaluate(
            windows = listOf(weekdaySleep),
            manualPauseEnabled = false,
            manualPauseUntilEpochMs = 0L,
            manualPausePolicy = QuietAfterWindowPolicy.DROP.name,
            nowEpochMs = epochMillis(2026, 12, 20, 2, 0),
            zoneId = zone,
        )
        assertFalse(sundayEarlyAm.isActive)
    }

    @Test
    fun overlappingWindows_dropBeatsHoldAndResolvesLatestEndBoundary() {
        val sleep = QuietWindowEntity.defaultSeeds()[0].copy(id = 1L, isEnabled = true)
        val earlyStudy = QuietWindowEntity(
            id = 2L,
            name = "Morning Prep",
            iconKey = QuietWindowEntity.ICON_SCHOOL,
            startMinuteOfDay = 6 * 60 + 30,
            endMinuteOfDay = 10 * 60,
            daysOfWeekMask = 127,
            afterWindowPolicy = QuietAfterWindowPolicy.HOLD_AND_RESUME.name,
            isEnabled = true,
        )

        val overlap = QuietWindowEvaluator.evaluate(
            windows = listOf(earlyStudy, sleep),
            manualPauseEnabled = false,
            manualPauseUntilEpochMs = 0L,
            manualPausePolicy = QuietAfterWindowPolicy.HOLD_AND_RESUME.name,
            nowEpochMs = epochMillis(2026, 12, 16, 6, 45),
            zoneId = zone,
        )
        assertTrue(overlap.isActive)
        assertEquals(QuietAfterWindowPolicy.DROP, overlap.effectivePolicy)
        assertEquals("Sleep", overlap.label)
        assertEquals(epochMillis(2026, 12, 16, 10, 0), overlap.endsAtEpochMs)
    }

    @Test
    fun timedManualPause_autoExpiresAtBoundary() {
        val base = epochMillis(2026, 12, 16, 14, 0)
        val oneHourLater = base + 60L * 60_000L

        val beforeExpiry = QuietWindowEvaluator.evaluate(
            windows = emptyList(),
            manualPauseEnabled = true,
            manualPauseUntilEpochMs = oneHourLater,
            manualPausePolicy = QuietAfterWindowPolicy.HOLD_AND_RESUME.name,
            nowEpochMs = base + 59L * 60_000L,
            zoneId = zone,
        )
        assertTrue(beforeExpiry.isActive)
        assertTrue(beforeExpiry.isManual)
        assertFalse(beforeExpiry.isManualExpired)
        assertEquals(QuietAfterWindowPolicy.HOLD_AND_RESUME, beforeExpiry.effectivePolicy)
        assertEquals(oneHourLater, beforeExpiry.endsAtEpochMs)

        val atExpiry = QuietWindowEvaluator.evaluate(
            windows = emptyList(),
            manualPauseEnabled = true,
            manualPauseUntilEpochMs = oneHourLater,
            manualPausePolicy = QuietAfterWindowPolicy.HOLD_AND_RESUME.name,
            nowEpochMs = oneHourLater,
            zoneId = zone,
        )
        assertFalse(atExpiry.isActive)
        assertFalse(atExpiry.isManual)
        assertTrue(atExpiry.isManualExpired)
    }

    @Test
    fun snoozeAndResumerInterception_neverFireWhileQuietWindowActive() {
        val college = QuietWindowEntity.defaultSeeds()[1].copy(id = 2L, isEnabled = true)
        val sleep = QuietWindowEntity.defaultSeeds()[0].copy(id = 1L, isEnabled = true)

        val holdState = QuietWindowEvaluator.evaluate(
            windows = listOf(college),
            manualPauseEnabled = false,
            manualPauseUntilEpochMs = 0L,
            manualPausePolicy = QuietAfterWindowPolicy.DROP.name,
            nowEpochMs = epochMillis(2026, 12, 16, 11, 15),
            zoneId = zone,
        )
        assertEquals(
            QuietTriggerDisposition.HOLD_FOR_WINDOW_END,
            QuietWindowEvaluator.resolveTriggerDisposition(
                quietState = holdState,
                isTestTrigger = false,
                forceBypassFreeze = false,
            ),
        )

        val dropState = QuietWindowEvaluator.evaluate(
            windows = listOf(sleep),
            manualPauseEnabled = false,
            manualPauseUntilEpochMs = 0L,
            manualPausePolicy = QuietAfterWindowPolicy.DROP.name,
            nowEpochMs = epochMillis(2026, 12, 16, 23, 45),
            zoneId = zone,
        )
        assertEquals(
            QuietTriggerDisposition.DROP,
            QuietWindowEvaluator.resolveTriggerDisposition(
                quietState = dropState,
                isTestTrigger = false,
                forceBypassFreeze = false,
            ),
        )
        assertEquals(
            QuietTriggerDisposition.FIRE_NORMALLY,
            QuietWindowEvaluator.resolveTriggerDisposition(
                quietState = dropState,
                isTestTrigger = true,
                forceBypassFreeze = true,
            ),
        )

        val habit = HabitEntity(id = 5L, title = "Hydration", strictness = StrictnessTier.LOCKDOWN.name)
        val heldEntry = FrozenReminderEntity(
            habitId = 5L,
            title = "Hydration",
            subtitle = "Every 90m",
            strictness = StrictnessTier.LOCKDOWN.name,
            queuedAtEpochMs = 1_000L,
            dateKey = "2026-12-16",
        )
        val blockedPlan = FrozenReminderResumer.evaluateResumePlan(
            entries = listOf(heldEntry),
            todayDateKey = "2026-12-16",
            habitsById = mapOf(5L to habit),
            completedTodayHabitIds = emptySet(),
            isRingerNormal = true,
            isQuietWindowActive = true,
        )
        assertTrue(blockedPlan.toPruneHabitIds.isEmpty())
        assertTrue(blockedPlan.gentleToFire.isEmpty())
        assertNull(blockedPlan.nextUrgentToFire)
    }
}
