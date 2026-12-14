package com.cadence.routine.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.cadence.routine.data.local.entity.ShieldRuleEntity

@Database(
    entities = [
        HabitEntity::class,
        HabitLogEntity::class,
        ShieldRuleEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
@TypeConverters(CadenceTypeConverters::class)
abstract class CadenceDatabase : RoomDatabase() {

    abstract fun cadenceDao(): CadenceDao

    abstract fun shieldRuleDao(): ShieldRuleDao

    companion object {
        @Volatile
        private var instance: CadenceDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shield_rules` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `ruleType` TEXT NOT NULL,
                        `blockedPackagesCsv` TEXT NOT NULL,
                        `startTimeMinutes` INTEGER NOT NULL,
                        `endTimeMinutes` INTEGER NOT NULL,
                        `daysOfWeekMask` INTEGER NOT NULL,
                        `dailyLimitMinutes` INTEGER NOT NULL,
                        `linkedHabitId` INTEGER,
                        `isActive` INTEGER NOT NULL,
                        `gracePassUntilEpochMs` INTEGER NOT NULL,
                        `gracePassesUsedToday` INTEGER NOT NULL,
                        `gracePassDateKey` TEXT NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE IF EXISTS `focus_shields`")
            }
        }

        fun getInstance(context: Context): CadenceDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CadenceDatabase::class.java,
                    "cadence_routine.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
