package com.habital.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        HabitEntity::class,
        ScheduleRuleEntity::class,
        CompletionEventEntity::class,
        PausePeriodEntity::class,
        SrhiResponseEntity::class,
        CampaignStateEntity::class,
    ],
    version = 1,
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
        const val SCHEMA_VERSION = 1

        fun create(context: Context): HabitalDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                HabitalDatabase::class.java,
                DATABASE_NAME,
            ).build()
    }
}
