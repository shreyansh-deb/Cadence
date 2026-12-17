package com.cadence.routine.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.cadence.routine.data.local.entity.FrozenReminderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FrozenReminderDao {

    @Query("SELECT * FROM frozen_reminders ORDER BY queuedAtEpochMs ASC")
    fun observeAll(): Flow<List<FrozenReminderEntity>>

    @Query("SELECT * FROM frozen_reminders ORDER BY queuedAtEpochMs ASC")
    suspend fun getAllOnce(): List<FrozenReminderEntity>

    @Query("SELECT COUNT(*) FROM frozen_reminders")
    suspend fun countOnce(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: FrozenReminderEntity)

    @Query("DELETE FROM frozen_reminders WHERE habitId = :habitId")
    suspend fun deleteByHabitId(habitId: Long)

    @Query("DELETE FROM frozen_reminders WHERE habitId IN (:habitIds)")
    suspend fun deleteByHabitIds(habitIds: List<Long>)

    @Query("DELETE FROM frozen_reminders WHERE dateKey != :todayDateKey")
    suspend fun deleteStaleBeforeDate(todayDateKey: String)

    @Query("DELETE FROM frozen_reminders")
    suspend fun clearAll()
}
