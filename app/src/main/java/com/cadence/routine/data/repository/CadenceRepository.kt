package com.cadence.routine.data.repository

import androidx.compose.runtime.Immutable
import com.cadence.routine.data.local.CadenceDao
import com.cadence.routine.data.local.FrozenReminderDao
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitColorTone
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.HabitIconKey
import com.cadence.routine.data.local.HabitLogEntity
import com.cadence.routine.data.local.QuietWindowDao
import com.cadence.routine.data.local.ShieldRuleDao
import com.cadence.routine.data.local.StrictnessTier
import com.cadence.routine.data.local.entity.FrozenReminderEntity
import com.cadence.routine.data.local.entity.QuietWindowEntity
import com.cadence.routine.data.local.entity.ShieldRuleEntity
import com.cadence.routine.data.local.entity.ShieldRuleType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import java.time.DayOfWeek
import java.time.LocalDate

@Immutable
data class HabitWithLog(
    val habit: HabitEntity,
    val completedCount: Int,
    val isCompleted: Boolean,
)

class CadenceRepository(
    private val dao: CadenceDao,
    private val shieldDao: ShieldRuleDao,
    private val frozenDao: FrozenReminderDao? = null,
    private val quietWindowDao: QuietWindowDao? = null,
) {

    fun observeAllHabits(): Flow<List<HabitEntity>> = dao.observeAllHabits()

    suspend fun getAllHabitsOnce(): List<HabitEntity> = dao.getAllHabitsOnce()

    fun observeAllLogs(): Flow<List<HabitLogEntity>> = dao.observeAllLogs()

    suspend fun getAllLogsOnce(): List<HabitLogEntity> = dao.getAllLogsOnce()

    suspend fun getHabitById(habitId: Long): HabitEntity? = dao.getHabitById(habitId)

    suspend fun getTodayLog(habitId: Long, date: LocalDate = LocalDate.now()): HabitLogEntity? =
        dao.getLogForHabitDate(habitId, date.toString())

    suspend fun markHabitCompletedForToday(
        habit: HabitEntity,
        date: LocalDate = LocalDate.now(),
    ) {
        val dateKey = date.toString()
        val existing = dao.getLogForHabitDate(habit.id, dateKey)
        val target = habit.targetCount.coerceAtLeast(1)
        dao.upsertLog(
            HabitLogEntity(
                id = existing?.id ?: 0L,
                habitId = habit.id,
                dateKey = dateKey,
                completedCount = maxOf(existing?.completedCount ?: 0, target),
                isCompleted = true,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    fun observeTodayHabits(date: LocalDate = LocalDate.now()): Flow<List<HabitWithLog>> {
        val dateKey = date.toString()
        return combine(
            dao.observeActiveHabits(),
            dao.observeLogsForDate(dateKey),
        ) { habits, logs ->
            val logMap = logs.associateBy { it.habitId }
            habits
                .filter { it.isScheduledForDate(date) }
                .map { habit ->
                    val log = logMap[habit.id]
                    val count = log?.completedCount ?: 0
                    val done = log?.isCompleted ?: (count >= habit.targetCount && habit.targetCount > 0)
                    HabitWithLog(
                        habit = habit,
                        completedCount = count,
                        isCompleted = done,
                    )
                }
        }
    }

    fun observeShields(): Flow<List<ShieldRuleEntity>> = shieldDao.observeAllRules()

    fun observeActiveShields(): Flow<List<ShieldRuleEntity>> = shieldDao.observeActiveRules()

    suspend fun getShieldById(ruleId: Long): ShieldRuleEntity? = shieldDao.getRuleById(ruleId)

    suspend fun incrementIntervalHabit(
        habit: HabitEntity,
        delta: Int = 1,
        date: LocalDate = LocalDate.now(),
    ): Pair<Int, Int> {
        val dateKey = date.toString()
        val existing = dao.getLogForHabitDate(habit.id, dateKey)
        val previousCount = existing?.completedCount ?: 0
        val newCount = (previousCount + delta).coerceAtLeast(0)
        val completed = newCount >= habit.targetCount.coerceAtLeast(1)
        dao.upsertLog(
            HabitLogEntity(
                id = existing?.id ?: 0L,
                habitId = habit.id,
                dateKey = dateKey,
                completedCount = newCount,
                isCompleted = completed,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        return previousCount to newCount
    }

    suspend fun toggleHabitCompletion(
        habit: HabitEntity,
        date: LocalDate = LocalDate.now(),
    ): Boolean {
        val dateKey = date.toString()
        val existing = dao.getLogForHabitDate(habit.id, dateKey)
        val wasCompleted = existing?.isCompleted ?: false
        val nowCompleted = !wasCompleted
        val target = habit.targetCount.coerceAtLeast(1)
        dao.upsertLog(
            HabitLogEntity(
                id = existing?.id ?: 0L,
                habitId = habit.id,
                dateKey = dateKey,
                completedCount = if (nowCompleted) target else 0,
                isCompleted = nowCompleted,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        return nowCompleted
    }

    suspend fun setHabitLogState(
        habitId: Long,
        completedCount: Int,
        isCompleted: Boolean,
        date: LocalDate = LocalDate.now(),
    ) {
        val dateKey = date.toString()
        val existing = dao.getLogForHabitDate(habitId, dateKey)
        dao.upsertLog(
            HabitLogEntity(
                id = existing?.id ?: 0L,
                habitId = habitId,
                dateKey = dateKey,
                completedCount = completedCount.coerceAtLeast(0),
                isCompleted = isCompleted,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun saveHabit(habit: HabitEntity): Long {
        return if (habit.id == 0L) {
            dao.insertHabit(habit)
        } else {
            dao.updateHabit(habit)
            habit.id
        }
    }

    /**
     * Creates or updates the primary Hydration INTERVAL habit without duplicating rows
     * if the user replays the guided tutorial from Settings.
     */
    suspend fun upsertOnboardingHydrationHabit(
        startTimeMinutes: Int,
        endTimeMinutes: Int,
        intervalMinutes: Int,
        targetCount: Int,
        glassSizeMl: Int,
        strictness: StrictnessTier,
    ): HabitEntity {
        val allHabits = dao.getAllHabitsOnce()
        val existing = allHabits.firstOrNull {
            it.resolvedFrequency() == FrequencyType.INTERVAL &&
                (it.resolvedIconKey() == HabitIconKey.WATER ||
                    it.title.equals("Hydration", ignoreCase = true))
        }
        val entity = HabitEntity(
            id = existing?.id ?: 0L,
            title = existing?.title?.takeIf { it.isNotBlank() } ?: "Hydration",
            subtitle = "$glassSizeMl ml per glass across waking hours",
            iconKey = HabitIconKey.WATER.name,
            colorTone = existing?.colorTone ?: HabitColorTone.PLUM.name,
            frequencyType = FrequencyType.INTERVAL.name,
            startTimeMinutes = startTimeMinutes,
            endTimeMinutes = endTimeMinutes,
            intervalMinutes = intervalMinutes,
            targetCount = targetCount.coerceAtLeast(1),
            scheduledTimeMinutes = startTimeMinutes,
            daysOfWeekMask = HabitEntity.ALL_DAYS_MASK,
            strictness = strictness.name,
            isActive = true,
            sortOrder = existing?.sortOrder ?: 0,
        )
        val savedId = saveHabit(entity)
        return entity.copy(id = savedId)
    }

    suspend fun setHabitActive(habitId: Long, isActive: Boolean) {
        dao.setHabitActive(habitId, isActive)
        if (!isActive) {
            frozenDao?.deleteByHabitId(habitId)
        }
    }

    suspend fun deleteHabit(habitId: Long) {
        dao.deleteHabitById(habitId)
        frozenDao?.deleteByHabitId(habitId)
    }

    suspend fun seedStarterRoutineIfEmpty(): Boolean {
        if (dao.getHabitCount() > 0) return false
        dao.insertHabits(
            listOf(
                HabitEntity(
                    title = "Hydration",
                    subtitle = "300 ml per glass across waking hours",
                    iconKey = HabitIconKey.WATER.name,
                    colorTone = HabitColorTone.PLUM.name,
                    frequencyType = FrequencyType.INTERVAL.name,
                    startTimeMinutes = 8 * 60,
                    endTimeMinutes = 24 * 60,
                    intervalMinutes = 90,
                    targetCount = 8,
                    scheduledTimeMinutes = 8 * 60,
                    daysOfWeekMask = HabitEntity.ALL_DAYS_MASK,
                    strictness = StrictnessTier.GENTLE.name,
                    isActive = true,
                    sortOrder = 0,
                ),
                HabitEntity(
                    title = "Evening Dry Fruits",
                    subtitle = "Almonds, walnuts, and soaked raisins",
                    iconKey = HabitIconKey.NUTRITION.name,
                    colorTone = HabitColorTone.BRONZE.name,
                    frequencyType = FrequencyType.DAILY.name,
                    scheduledTimeMinutes = 19 * 60 + 30,
                    targetCount = 1,
                    daysOfWeekMask = HabitEntity.ALL_DAYS_MASK,
                    strictness = StrictnessTier.ALARM.name,
                    isActive = true,
                    sortOrder = 1,
                ),
                HabitEntity(
                    title = "Friday Content Session",
                    subtitle = "90 min deep focus and publishing block",
                    iconKey = HabitIconKey.FOCUS.name,
                    colorTone = HabitColorTone.TEAL.name,
                    frequencyType = FrequencyType.WEEKLY.name,
                    scheduledTimeMinutes = 18 * 60,
                    daysOfWeekMask = HabitEntity.dayBit(DayOfWeek.FRIDAY),
                    targetCount = 1,
                    strictness = StrictnessTier.LOCKDOWN.name,
                    isActive = true,
                    sortOrder = 2,
                ),
            ),
        )
        return true
    }

    suspend fun seedStarterShieldsIfEmpty(): Boolean {
        if (shieldDao.getRuleCount() > 0) return false
        val firstHabit = dao.getActiveHabitsOnce().firstOrNull()
        shieldDao.insertAll(
            listOf(
                ShieldRuleEntity(
                    title = "Night Wind-Down",
                    ruleType = ShieldRuleType.SCHEDULED,
                    blockedPackagesCsv = "",
                    startTimeMinutes = 23 * 60 + 30,
                    endTimeMinutes = 7 * 60,
                    daysOfWeekMask = HabitEntity.ALL_DAYS_MASK,
                    isActive = false,
                ),
                ShieldRuleEntity(
                    title = "Evening Earn Unlock",
                    ruleType = ShieldRuleType.HABIT_GATED,
                    blockedPackagesCsv = "",
                    startTimeMinutes = 18 * 60,
                    endTimeMinutes = 23 * 60,
                    daysOfWeekMask = HabitEntity.ALL_DAYS_MASK,
                    linkedHabitId = firstHabit?.id,
                    isActive = false,
                ),
            ),
        )
        return true
    }

    suspend fun saveShield(shield: ShieldRuleEntity): Long = shieldDao.upsert(shield)

    suspend fun setShieldActive(shieldId: Long, isActive: Boolean) {
        shieldDao.updateActive(shieldId, isActive)
    }

    suspend fun deleteShield(shieldId: Long) {
        shieldDao.delete(shieldId)
    }

    suspend fun grantShieldGracePass(
        ruleId: Long,
        nowMillis: Long = System.currentTimeMillis(),
        dateKey: String = LocalDate.now().toString(),
    ): Boolean {
        val rule = shieldDao.getRuleById(ruleId) ?: return false
        val usedToday = rule.usedGracePassesToday(dateKey)
        if (usedToday >= ShieldRuleEntity.MAX_DAILY_GRACE_PASSES) return false
        val untilEpochMs = nowMillis + 5 * 60_000L
        shieldDao.grantGracePass(
            ruleId = ruleId,
            untilEpochMs = untilEpochMs,
            usedToday = usedToday + 1,
            dateKey = dateKey,
        )
        return true
    }

    suspend fun resetAllGracePasses() {
        shieldDao.resetAllGracePasses()
    }

    suspend fun resetLogsForDate(date: LocalDate = LocalDate.now()) {
        dao.deleteLogsForDate(date.toString())
    }

    suspend fun setHydrationDoubleGoal(
        date: LocalDate = LocalDate.now(),
        unitMl: Int = 300,
    ): HabitEntity {
        val activeHabits = dao.getActiveHabitsOnce()
        val hydration = activeHabits.firstOrNull {
            it.resolvedFrequency() == FrequencyType.INTERVAL
        } ?: upsertOnboardingHydrationHabit(
            startTimeMinutes = 8 * 60,
            endTimeMinutes = 24 * 60,
            glassSizeMl = unitMl,
            targetCount = 8,
            intervalMinutes = 90,
            strictness = StrictnessTier.GENTLE,
        )
        val doubleCount = hydration.targetCount.coerceAtLeast(1) * 2
        setHabitLogState(
            habitId = hydration.id,
            completedCount = doubleCount,
            isCompleted = true,
            date = date,
        )
        return hydration
    }

    suspend fun simulateSevenDayStreak(today: LocalDate = LocalDate.now()): HabitEntity {
        if (dao.getHabitCount() == 0) {
            seedStarterRoutineIfEmpty()
        }
        val active = dao.getActiveHabitsOnce().ifEmpty { dao.getAllHabitsOnce() }
        val targetHabit = active.firstOrNull { it.resolvedFrequency() == FrequencyType.DAILY }
            ?: active.first()
        val targetCount = targetHabit.targetCount.coerceAtLeast(1)
        for (daysBack in 0L..6L) {
            val date = today.minusDays(daysBack)
            if (targetHabit.isScheduledForDate(date)) {
                setHabitLogState(
                    habitId = targetHabit.id,
                    completedCount = targetCount,
                    isCompleted = true,
                    date = date,
                )
            }
        }
        return targetHabit
    }

    fun observeFrozenReminders(): Flow<List<FrozenReminderEntity>> =
        frozenDao?.observeAll() ?: flowOf(emptyList())

    suspend fun getFrozenRemindersOnce(): List<FrozenReminderEntity> =
        frozenDao?.getAllOnce().orEmpty()

    suspend fun getFrozenReminderCount(): Int =
        frozenDao?.countOnce() ?: 0

    suspend fun enqueueFrozenReminder(entry: FrozenReminderEntity) {
        frozenDao?.upsert(entry)
    }

    suspend fun removeFrozenReminder(habitId: Long) {
        frozenDao?.deleteByHabitId(habitId)
    }

    suspend fun clearAllFrozenReminders() {
        frozenDao?.clearAll()
    }

    fun observeQuietWindows(): Flow<List<QuietWindowEntity>> =
        quietWindowDao?.observeAll() ?: flowOf(emptyList())

    suspend fun getAllQuietWindowsOnce(): List<QuietWindowEntity> =
        quietWindowDao?.getAllOnce().orEmpty()

    suspend fun getEnabledQuietWindowsOnce(): List<QuietWindowEntity> =
        quietWindowDao?.getAllEnabled().orEmpty()

    suspend fun saveQuietWindow(window: QuietWindowEntity): Long {
        val targetDao = quietWindowDao ?: return 0L
        return targetDao.upsert(window)
    }

    suspend fun setQuietWindowEnabled(windowId: Long, enabled: Boolean) {
        quietWindowDao?.setEnabled(windowId, enabled)
    }

    suspend fun deleteQuietWindow(windowId: Long) {
        quietWindowDao?.deleteById(windowId)
    }

    suspend fun deleteTestQuietWindows() {
        quietWindowDao?.deleteTestWindows()
    }

    suspend fun clearAllDatabaseData() {
        dao.deleteAllLogs()
        dao.deleteAllHabits()
        shieldDao.deleteAllRules()
        frozenDao?.clearAll()
        quietWindowDao?.let { qDao ->
            qDao.deleteAllWindows()
            qDao.insertAll(QuietWindowEntity.defaultSeeds())
        }
    }
}
