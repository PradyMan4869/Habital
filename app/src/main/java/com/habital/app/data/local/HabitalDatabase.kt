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
    ],
    version = 2,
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

    companion object {
        const val DATABASE_NAME = "habital.db"
        const val SCHEMA_VERSION = 2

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

        fun create(context: Context): HabitalDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                HabitalDatabase::class.java,
                DATABASE_NAME,
            )
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
