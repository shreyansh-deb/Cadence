package com.cadence.routine

import com.cadence.routine.core.shield.ShieldRuleEvaluator
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.HabitLogEntity
import com.cadence.routine.data.local.entity.ShieldRuleEntity
import com.cadence.routine.data.local.entity.ShieldRuleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId

class ShieldRuleEvaluatorTest {

    private val zone: ZoneId = ZoneId.of("UTC")

    private fun epochMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

    @Test
    fun scheduledNormalWindow_blocksInsideWindowAndAllowsOutside() {
        val rule = ShieldRuleEntity(
            id = 1L,
            title = "Deep Work",
            ruleType = ShieldRuleType.SCHEDULED,
            blockedPackagesCsv = "com.instagram.android",
            startTimeMinutes = 9 * 60,
            endTimeMinutes = 17 * 60,
            daysOfWeekMask = HabitEntity.dayBit(DayOfWeek.MONDAY),
            isActive = true,
        )

        // Monday 2026-06-01 at 10:30 UTC -> blocked
        val inside = ShieldRuleEvaluator.evaluate(
            packageName = "com.instagram.android",
            rules = listOf(rule),
            habitsById = emptyMap(),
            logsByHabitId = emptyMap(),
            usageMillisByPackage = emptyMap(),
            nowMillis = epochMillis(2026, 6, 1, 10, 30),
            zoneId = zone,
        )
        assertNotNull(inside)
        assertEquals(ShieldRuleType.SCHEDULED, inside?.ruleType)
        assertEquals("Deep Work active until 17:00", inside?.reasonSubtitle)

        // Monday 2026-06-01 at 17:00 UTC (end exclusive) -> allowed
        val atEnd = ShieldRuleEvaluator.evaluate(
            packageName = "com.instagram.android",
            rules = listOf(rule),
            habitsById = emptyMap(),
            logsByHabitId = emptyMap(),
            usageMillisByPackage = emptyMap(),
            nowMillis = epochMillis(2026, 6, 1, 17, 0),
            zoneId = zone,
        )
        assertNull(atEnd)

        // Tuesday 2026-06-02 at 10:30 UTC (weekday not selected) -> allowed
        val wrongDay = ShieldRuleEvaluator.evaluate(
            packageName = "com.instagram.android",
            rules = listOf(rule),
            habitsById = emptyMap(),
            logsByHabitId = emptyMap(),
            usageMillisByPackage = emptyMap(),
            nowMillis = epochMillis(2026, 6, 2, 10, 30),
            zoneId = zone,
        )
        assertNull(wrongDay)
    }

    @Test
    fun scheduledOvernightWindow_handlesWrapAroundAndYesterdaySpillover() {
        // Friday night 23:30 -> Saturday 07:00 ONLY (Friday bit set)
        val rule = ShieldRuleEntity(
            id = 2L,
            title = "Night Wind-Down",
            ruleType = ShieldRuleType.SCHEDULED,
            blockedPackagesCsv = "com.zhiliaoapp.musically",
            startTimeMinutes = 23 * 60 + 30,
            endTimeMinutes = 7 * 60,
            daysOfWeekMask = HabitEntity.dayBit(DayOfWeek.FRIDAY),
            isActive = true,
        )

        // Friday 2026-06-05 23:45 -> blocked
        val lateFriday = ShieldRuleEvaluator.evaluate(
            packageName = "com.zhiliaoapp.musically",
            rules = listOf(rule),
            habitsById = emptyMap(),
            logsByHabitId = emptyMap(),
            usageMillisByPackage = emptyMap(),
            nowMillis = epochMillis(2026, 6, 5, 23, 45),
            zoneId = zone,
        )
        assertNotNull(lateFriday)

        // Saturday 2026-06-06 06:15 (spilled over from Friday's overnight window) -> blocked
        val earlySaturday = ShieldRuleEvaluator.evaluate(
            packageName = "com.zhiliaoapp.musically",
            rules = listOf(rule),
            habitsById = emptyMap(),
            logsByHabitId = emptyMap(),
            usageMillisByPackage = emptyMap(),
            nowMillis = epochMillis(2026, 6, 6, 6, 15),
            zoneId = zone,
        )
        assertNotNull(earlySaturday)

        // Saturday 2026-06-06 07:00 -> unlocked
        val saturdaySeven = ShieldRuleEvaluator.evaluate(
            packageName = "com.zhiliaoapp.musically",
            rules = listOf(rule),
            habitsById = emptyMap(),
            logsByHabitId = emptyMap(),
            usageMillisByPackage = emptyMap(),
            nowMillis = epochMillis(2026, 6, 6, 7, 0),
            zoneId = zone,
        )
        assertNull(saturdaySeven)

        // Sunday 2026-06-07 02:00 (Saturday wasn't armed) -> unlocked
        val earlySunday = ShieldRuleEvaluator.evaluate(
            packageName = "com.zhiliaoapp.musically",
            rules = listOf(rule),
            habitsById = emptyMap(),
            logsByHabitId = emptyMap(),
            usageMillisByPackage = emptyMap(),
            nowMillis = epochMillis(2026, 6, 7, 2, 0),
            zoneId = zone,
        )
        assertNull(earlySunday)
    }

    @Test
    fun dailyLimit_blocksAtOrAboveLimitAndAllowsBelow() {
        val rule = ShieldRuleEntity(
            id = 3L,
            title = "Social Limit",
            ruleType = ShieldRuleType.DAILY_LIMIT,
            blockedPackagesCsv = "com.instagram.android,com.google.android.youtube",
            dailyLimitMinutes = 45,
            isActive = true,
        )
        val now = epochMillis(2026, 6, 1, 14, 0)

        // 44m 59s combined usage -> allowed
        val underLimit = ShieldRuleEvaluator.evaluate(
            packageName = "com.instagram.android",
            rules = listOf(rule),
            habitsById = emptyMap(),
            logsByHabitId = emptyMap(),
            usageMillisByPackage = mapOf(
                "com.instagram.android" to 25 * 60_000L,
                "com.google.android.youtube" to 19 * 60_000L + 59_000L,
            ),
            nowMillis = now,
            zoneId = zone,
        )
        assertNull(underLimit)

        // Exactly 45m combined usage -> blocked
        val atLimit = ShieldRuleEvaluator.evaluate(
            packageName = "com.instagram.android",
            rules = listOf(rule),
            habitsById = emptyMap(),
            logsByHabitId = emptyMap(),
            usageMillisByPackage = mapOf(
                "com.instagram.android" to 25 * 60_000L,
                "com.google.android.youtube" to 20 * 60_000L,
            ),
            nowMillis = now,
            zoneId = zone,
        )
        assertNotNull(atLimit)
        assertEquals(ShieldRuleType.DAILY_LIMIT, atLimit?.ruleType)
        assertEquals("45m daily limit reached", atLimit?.reasonSubtitle)
    }

    @Test
    fun habitGated_blocksAfterActivationUntilHabitCompletedToday() {
        val habit = HabitEntity(
            id = 10L,
            title = "Evening Dry Fruits",
            frequencyType = FrequencyType.DAILY.name,
            scheduledTimeMinutes = 19 * 60 + 30,
            isActive = true,
        )
        val rule = ShieldRuleEntity(
            id = 4L,
            title = "Evening Focus",
            ruleType = ShieldRuleType.HABIT_GATED,
            blockedPackagesCsv = "com.reddit.frontpage",
            startTimeMinutes = 18 * 60,
            linkedHabitId = 10L,
            isActive = true,
        )

        // Before activation time (17:59) -> allowed
        val beforeActivation = ShieldRuleEvaluator.evaluate(
            packageName = "com.reddit.frontpage",
            rules = listOf(rule),
            habitsById = mapOf(10L to habit),
            logsByHabitId = emptyMap(),
            usageMillisByPackage = emptyMap(),
            nowMillis = epochMillis(2026, 6, 1, 17, 59),
            zoneId = zone,
        )
        assertNull(beforeActivation)

        // After activation (18:15) with no completion log -> blocked
        val afterActivationIncomplete = ShieldRuleEvaluator.evaluate(
            packageName = "com.reddit.frontpage",
            rules = listOf(rule),
            habitsById = mapOf(10L to habit),
            logsByHabitId = emptyMap(),
            usageMillisByPackage = emptyMap(),
            nowMillis = epochMillis(2026, 6, 1, 18, 15),
            zoneId = zone,
        )
        assertNotNull(afterActivationIncomplete)
        assertEquals(10L, afterActivationIncomplete?.linkedHabitId)
        assertEquals("Evening Dry Fruits", afterActivationIncomplete?.linkedHabitTitle)
        assertEquals("Complete Evening Dry Fruits to unlock", afterActivationIncomplete?.reasonSubtitle)

        // Habit checked off today -> unlocked immediately
        val completedLog = HabitLogEntity(
            habitId = 10L,
            dateKey = "2026-06-01",
            completedCount = 1,
            isCompleted = true,
        )
        val afterHabitCompleted = ShieldRuleEvaluator.evaluate(
            packageName = "com.reddit.frontpage",
            rules = listOf(rule),
            habitsById = mapOf(10L to habit),
            logsByHabitId = mapOf(10L to completedLog),
            usageMillisByPackage = emptyMap(),
            nowMillis = epochMillis(2026, 6, 1, 18, 16),
            zoneId = zone,
        )
        assertNull(afterHabitCompleted)
    }

    @Test
    fun gracePass_suppressesBlockUntilExpiryThenReBlocksAndTracksRemainingPasses() {
        val now = epochMillis(2026, 6, 1, 14, 0)
        val fiveMinutesLater = now + 5 * 60_000L

        val activePassRule = ShieldRuleEntity(
            id = 5L,
            title = "Focus Block",
            ruleType = ShieldRuleType.SCHEDULED,
            blockedPackagesCsv = "com.instagram.android",
            startTimeMinutes = 0,
            endTimeMinutes = 24 * 60,
            isActive = true,
            gracePassUntilEpochMs = fiveMinutesLater,
            gracePassesUsedToday = 1,
            gracePassDateKey = "2026-06-01",
        )

        // 1ms before pass expiry -> still unlocked
        val duringPass = ShieldRuleEvaluator.evaluate(
            packageName = "com.instagram.android",
            rules = listOf(activePassRule),
            habitsById = emptyMap(),
            logsByHabitId = emptyMap(),
            usageMillisByPackage = emptyMap(),
            nowMillis = fiveMinutesLater - 1L,
            zoneId = zone,
        )
        assertNull(duringPass)

        // At pass expiry -> re-blocked with 1 grace pass remaining today
        val atExpiry = ShieldRuleEvaluator.evaluate(
            packageName = "com.instagram.android",
            rules = listOf(activePassRule),
            habitsById = emptyMap(),
            logsByHabitId = emptyMap(),
            usageMillisByPackage = emptyMap(),
            nowMillis = fiveMinutesLater,
            zoneId = zone,
        )
        assertNotNull(atExpiry)
        assertEquals(1, atExpiry?.gracePassesRemainingToday)

        // When 2 passes already used today, next day resets back to 2 remaining
        val exhaustedToday = activePassRule.copy(
            gracePassUntilEpochMs = fiveMinutesLater,
            gracePassesUsedToday = 2,
            gracePassDateKey = "2026-06-01",
        )
        val nextDayDecision = ShieldRuleEvaluator.evaluate(
            packageName = "com.instagram.android",
            rules = listOf(exhaustedToday),
            habitsById = emptyMap(),
            logsByHabitId = emptyMap(),
            usageMillisByPackage = emptyMap(),
            nowMillis = epochMillis(2026, 6, 2, 10, 0),
            zoneId = zone,
        )
        assertNotNull(nextDayDecision)
        assertEquals(2, nextDayDecision?.gracePassesRemainingToday)
    }

    @Test
    fun alwaysAllowedPackages_neverBlockedEvenIfListedInRule() {
        val rule = ShieldRuleEntity(
            id = 6L,
            title = "Lock Everything",
            ruleType = ShieldRuleType.SCHEDULED,
            blockedPackagesCsv = listOf(
                "com.cadence.routine",
                "com.android.systemui",
                "com.android.settings",
                "com.motorola.launcher3",
                "com.google.android.inputmethod.latin",
            ).joinToString(","),
            startTimeMinutes = 0,
            endTimeMinutes = 24 * 60,
            isActive = true,
        )
        val now = epochMillis(2026, 6, 1, 12, 0)
        val launchers = setOf("com.motorola.launcher3")
        val imes = setOf("com.google.android.inputmethod.latin")

        listOf(
            "com.cadence.routine",
            "com.android.systemui",
            "com.android.settings",
            "com.motorola.launcher3",
            "com.google.android.inputmethod.latin",
        ).forEach { pkg ->
            val decision = ShieldRuleEvaluator.evaluate(
                packageName = pkg,
                rules = listOf(rule),
                habitsById = emptyMap(),
                logsByHabitId = emptyMap(),
                usageMillisByPackage = emptyMap(),
                nowMillis = now,
                zoneId = zone,
                launcherPackages = launchers,
                imePackages = imes,
            )
            assertNull("Expected $pkg to never be blocked", decision)
        }
    }
}
