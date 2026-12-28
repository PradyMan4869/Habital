package com.habital.app.domain.model

import java.time.LocalDate

enum class ScheduleType {
    DAILY,
    EVERY_N_DAYS,
    MONTHLY_DAY,
    WEEKLY_QUOTA,
    MONTHLY_QUOTA
}

enum class IntervalAnchorMode {
    FLOATING,
    FIXED
}

enum class QuotaWindowMode {
    CALENDAR,
    ROLLING
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class SrhiInstrument {
    SRBAI_4,
    SRHI_12
}

data class Habit(
    val id: String,
    val title: String,
    val description: String = "",
    val categoryColorHex: String = "#1A7F64",
    val iconKey: String = "leaf",
    val isArchived: Boolean = false,
    val createdAtDate: LocalDate,
    val reminderHour: Int? = null,
    val reminderMinute: Int? = null,
    val sortOrder: Int = 0
)

data class ScheduleRule(
    val id: String,
    val habitId: String,
    val version: Int = 1,
    val effectiveFromDate: LocalDate,
    val type: ScheduleType,
    val intervalDays: Int? = null,
    val intervalAnchorMode: IntervalAnchorMode = IntervalAnchorMode.FLOATING,
    val anchorDate: LocalDate,
    val monthlyAnchorDay: Int? = null,
    val quotaTarget: Int? = null,
    val quotaWindowMode: QuotaWindowMode = QuotaWindowMode.CALENDAR
)

data class CompletionEvent(
    val id: String,
    val habitId: String,
    val logicalDate: LocalDate,
    val completedAtEpochMs: Long,
    val utcOffsetMinutes: Int,
    val scheduleRuleId: String,
    val baseDamage: Double,
    val penaltyMultiplier: Double,
    val damageDealt: Int,
    val missedCountBeforeTap: Int
)

data class PausePeriod(
    val id: String,
    val habitId: String? = null,
    val startDate: LocalDate,
    val endDate: LocalDate? = null
)

data class SrhiResponse(
    val id: String,
    val habitId: String,
    val instrument: SrhiInstrument,
    val logicalDate: LocalDate,
    val itemScores: List<Int>,
    val normalizedPercent: Double
)

data class CampaignChapter(
    val id: String,
    val order: Int,
    val title: String,
    val landmark: String,
    val hpThresholdRatio: Double,
    val loreText: String
)

data class CampaignBoss(
    val name: String,
    val archetype: String,
    val introLore: String,
    val defeatLore: String
)

data class CampaignDefinition(
    val campaignId: String,
    val title: String,
    val accentHex: String,
    val isPrologue: Boolean,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val boss: CampaignBoss,
    val chapters: List<CampaignChapter>
)

data class CampaignState(
    val campaignId: String,
    val year: Int,
    val isPrologue: Boolean,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val bossMaxHp: Int,
    val damageDealtTotal: Int,
    val isCompleted: Boolean,
    val lastCalibratedDate: LocalDate
)

data class DueStatus(
    val isDue: Boolean,
    val isCompletedToday: Boolean,
    val missedCount: Int,
    val nextDueDate: LocalDate?,
    val quotaProgress: Int? = null,
    val quotaTarget: Int? = null,
    val activeRule: ScheduleRule? = null,
    val isPaused: Boolean = false
)
