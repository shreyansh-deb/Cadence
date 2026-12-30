package com.cadence.routine.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.cadence.routine.data.local.entity.FrozenReminderEntity
import com.cadence.routine.data.local.entity.QuietWindowEntity
import com.cadence.routine.data.local.entity.ShieldRuleEntity

@Database(
    entities = [
        HabitEntity::class,
        HabitLogEntity::class,
        ShieldRuleEntity::class,
        FrozenReminderEntity::class,
        QuietWindowEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
@TypeConverters(CadenceTypeConverters::class)
abstract class CadenceDatabase : RoomDatabase() {

    abstract fun cadenceDao(): CadenceDao

    abstract fun shieldRuleDao(): ShieldRuleDao

    abstract fun frozenReminderDao(): FrozenReminderDao

    abstract fun quietWindowDao(): QuietWindowDao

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

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `frozen_reminders` (
                        `habitId` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `subtitle` TEXT NOT NULL,
                        `colorTone` TEXT NOT NULL,
                        `strictness` TEXT NOT NULL,
                        `frequencyType` TEXT NOT NULL,
                        `queuedAtEpochMs` INTEGER NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `isTestTrigger` INTEGER NOT NULL,
                        PRIMARY KEY(`habitId`)
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `quiet_windows` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `iconKey` TEXT NOT NULL,
                        `startMinuteOfDay` INTEGER NOT NULL,
                        `endMinuteOfDay` INTEGER NOT NULL,
                        `daysOfWeekMask` INTEGER NOT NULL,
                        `afterWindowPolicy` TEXT NOT NULL,
                        `isEnabled` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                insertDefaultQuietWindowsSql(db)
            }
        }

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `habits` ADD COLUMN `linkedParentHabitId` INTEGER")
                db.execSQL("ALTER TABLE `habits` ADD COLUMN `linkedDelayMinutes` INTEGER NOT NULL DEFAULT 10")
                db.execSQL("ALTER TABLE `habits` ADD COLUMN `linkedFallbackToStartTime` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `habits` ADD COLUMN `nextScheduledEpochMs` INTEGER NOT NULL DEFAULT 0")
            }
        }

        private fun insertDefaultQuietWindowsSql(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                INSERT INTO `quiet_windows` (`name`, `iconKey`, `startMinuteOfDay`, `endMinuteOfDay`, `daysOfWeekMask`, `afterWindowPolicy`, `isEnabled`)
                SELECT 'Sleep', 'bedtime', 1410, 420, 127, 'DROP', 0
                WHERE NOT EXISTS (SELECT 1 FROM `quiet_windows` WHERE `name` = 'Sleep')
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO `quiet_windows` (`name`, `iconKey`, `startMinuteOfDay`, `endMinuteOfDay`, `daysOfWeekMask`, `afterWindowPolicy`, `isEnabled`)
                SELECT 'College', 'school', 540, 960, 31, 'HOLD_AND_RESUME', 0
                WHERE NOT EXISTS (SELECT 1 FROM `quiet_windows` WHERE `name` = 'College')
                """.trimIndent(),
            )
        }

        fun getInstance(context: Context): CadenceDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CadenceDatabase::class.java,
                    "cadence_routine.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .addCallback(
                        object : Callback() {
                            override fun onCreate(db: SupportSQLiteDatabase) {
                                super.onCreate(db)
                                insertDefaultQuietWindowsSql(db)
                            }
                        },
                    )
                    .build()
                    .also { instance = it }
            }
        }
    }
}
