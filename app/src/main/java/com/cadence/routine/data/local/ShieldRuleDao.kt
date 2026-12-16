package com.cadence.routine.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.cadence.routine.data.local.entity.ShieldRuleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ShieldRuleDao {

    @Query("SELECT * FROM shield_rules ORDER BY id ASC")
    fun observeAllRules(): Flow<List<ShieldRuleEntity>>

    @Query("SELECT * FROM shield_rules WHERE isActive = 1 ORDER BY id ASC")
    fun observeActiveRules(): Flow<List<ShieldRuleEntity>>

    @Query("SELECT * FROM shield_rules WHERE isActive = 1 ORDER BY id ASC")
    suspend fun getActiveRules(): List<ShieldRuleEntity>

    @Query("SELECT * FROM shield_rules WHERE id = :ruleId LIMIT 1")
    suspend fun getRuleById(ruleId: Long): ShieldRuleEntity?

    @Query("SELECT COUNT(*) FROM shield_rules")
    suspend fun getRuleCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: ShieldRuleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rules: List<ShieldRuleEntity>)

    @Query("DELETE FROM shield_rules WHERE id = :ruleId")
    suspend fun delete(ruleId: Long)

    @Query("UPDATE shield_rules SET isActive = :isActive WHERE id = :ruleId")
    suspend fun updateActive(ruleId: Long, isActive: Boolean)

    @Query(
        "UPDATE shield_rules " +
            "SET gracePassUntilEpochMs = :untilEpochMs, " +
            "gracePassesUsedToday = :usedToday, " +
            "gracePassDateKey = :dateKey " +
            "WHERE id = :ruleId",
    )
    suspend fun grantGracePass(
        ruleId: Long,
        untilEpochMs: Long,
        usedToday: Int,
        dateKey: String,
    )

    @Query("UPDATE shield_rules SET gracePassUntilEpochMs = 0, gracePassesUsedToday = 0, gracePassDateKey = ''")
    suspend fun resetAllGracePasses()

    @Query("DELETE FROM shield_rules")
    suspend fun deleteAllRules()
}
