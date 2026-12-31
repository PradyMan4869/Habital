package com.habital.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        HabitEntity::class,
        ScheduleRuleEntity::class,
        CompletionEventEntity::class,
        PausePeriodEntity::class,
        SrhiResponseEntity::class,
        CampaignStateEntity::class,
        TaskEntity::class,
        SubTaskEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class HabitalDatabase : RoomDatabase() {
    abstract fun habitDao(): HabitDao
    abstract fun scheduleRuleDao(): ScheduleRuleDao
    abstract fun completionEventDao(): CompletionEventDao
    abstract fun pausePeriodDao(): PausePeriodDao
    abstract fun srhiResponseDao(): SrhiResponseDao
    abstract fun campaignStateDao(): CampaignStateDao
    abstract fun taskDao(): TaskDao
    abstract fun subTaskDao(): SubTaskDao

    companion object {
        const val DATABASE_NAME = "habital.db"
        const val SCHEMA_VERSION = 3

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE habits ADD COLUMN habitKind TEXT NOT NULL DEFAULT 'BOOLEAN'")
                db.execSQL("ALTER TABLE habits ADD COLUMN category TEXT NOT NULL DEFAULT 'GENERAL'")
                db.execSQL("ALTER TABLE habits ADD COLUMN targetValue REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE habits ADD COLUMN unitLabel TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE habits ADD COLUMN badHabitMaxDamage INTEGER NOT NULL DEFAULT 10")

                db.execSQL("ALTER TABLE completion_events ADD COLUMN recordedValue REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE completion_events ADD COLUMN isRelapse INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE completion_events ADD COLUMN categoryMultiplier REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE completion_events ADD COLUMN equipmentMultiplier REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE completion_events ADD COLUMN cleanStreakDay INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tasks` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `notes` TEXT NOT NULL DEFAULT '',
                        `linkedHabitId` TEXT,
                        `dueDate` TEXT,
                        `isCompleted` INTEGER NOT NULL DEFAULT 0,
                        `completedAtEpochMs` INTEGER,
                        `createdAtDate` TEXT NOT NULL,
                        `damageDealt` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sub_tasks` (
                        `id` TEXT NOT NULL,
                        `taskId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `isCompleted` INTEGER NOT NULL DEFAULT 0,
                        `sortOrder` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`taskId`) REFERENCES `tasks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sub_tasks_taskId` ON `sub_tasks` (`taskId`)")
            }
        }

        fun create(context: Context): HabitalDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                HabitalDatabase::class.java,
                DATABASE_NAME,
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
