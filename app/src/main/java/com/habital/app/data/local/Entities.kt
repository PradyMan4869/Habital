package com.habital.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val categoryColorHex: String,
    val iconKey: String,
    val isArchived: Boolean,
    val createdAtDate: String,
    val reminderHour: Int?,
    val reminderMinute: Int?,
    val sortOrder: Int,
    val habitKind: String = "BOOLEAN",
    val category: String = "GENERAL",
    val targetValue: Double = 1.0,
    val unitLabel: String = "",
    val badHabitMaxDamage: Int = 10,
)

@Entity(
    tableName = "schedule_rules",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["habitId"]),
        Index(value = ["habitId", "effectiveFromDate"]),
        Index(value = ["habitId", "version"], unique = true),
    ],
)
data class ScheduleRuleEntity(
    @PrimaryKey val id: String,
    val habitId: String,
    val version: Int,
    val effectiveFromDate: String,
    val type: String,
    val intervalDays: Int?,
    val intervalAnchorMode: String?,
    val anchorDate: String,
    val monthlyAnchorDay: Int?,
    val quotaTarget: Int?,
    val quotaWindowMode: String?,
)

@Entity(
    tableName = "completion_events",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ScheduleRuleEntity::class,
            parentColumns = ["id"],
            childColumns = ["scheduleRuleId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["habitId"]),
        Index(value = ["logicalDate"]),
        Index(value = ["scheduleRuleId"]),
        Index(value = ["habitId", "logicalDate"], unique = true),
    ],
)
data class CompletionEventEntity(
    @PrimaryKey val id: String,
    val habitId: String,
    val logicalDate: String,
    val completedAtEpochMs: Long,
    val utcOffsetMinutes: Int,
    val scheduleRuleId: String,
    val baseDamage: Double,
    val penaltyMultiplier: Double,
    val damageDealt: Int,
    val missedCountBeforeTap: Int,
    val recordedValue: Double = 1.0,
    val isRelapse: Boolean = false,
    val categoryMultiplier: Double = 1.0,
    val equipmentMultiplier: Double = 1.0,
    val cleanStreakDay: Int = 0,
)

@Entity(
    tableName = "pause_periods",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["habitId"]),
        Index(value = ["startDate"]),
    ],
)
data class PausePeriodEntity(
    @PrimaryKey val id: String,
    val habitId: String?,
    val startDate: String,
    val endDate: String?,
)

@Entity(
    tableName = "srhi_responses",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["habitId"]),
        Index(value = ["logicalDate"]),
    ],
)
data class SrhiResponseEntity(
    @PrimaryKey val id: String,
    val habitId: String,
    val instrument: String,
    val logicalDate: String,
    val itemScoresJson: String,
    val normalizedPercent: Double,
)

@Entity(tableName = "campaign_states")
data class CampaignStateEntity(
    @PrimaryKey val campaignId: String,
    val year: Int,
    val isPrologue: Boolean,
    val startDate: String,
    val endDate: String,
    val bossMaxHp: Int,
    val damageDealtTotal: Int,
    val isCompleted: Boolean,
    val lastCalibratedDate: String,
)

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    @ColumnInfo(defaultValue = "''") val notes: String = "",
    val linkedHabitId: String? = null,
    val dueDate: String? = null,
    @ColumnInfo(defaultValue = "0") val isCompleted: Boolean = false,
    val completedAtEpochMs: Long? = null,
    val createdAtDate: String,
    @ColumnInfo(defaultValue = "0") val damageDealt: Int = 0,
)

@Entity(
    tableName = "sub_tasks",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["taskId"]),
    ],
)
data class SubTaskEntity(
    @PrimaryKey val id: String,
    val taskId: String,
    val title: String,
    @ColumnInfo(defaultValue = "0") val isCompleted: Boolean = false,
    @ColumnInfo(defaultValue = "0") val sortOrder: Int = 0,
)
