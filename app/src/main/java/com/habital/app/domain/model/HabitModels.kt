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

enum class HabitKind {
    BOOLEAN,
    NUMERIC,
    BAD_HABIT
}

enum class HabitCategory(val label: String, val damageMultiplier: Double) {
    GENERAL("General", 1.0),
    HEALTH("Health", 1.10),
    STUDY("Study", 1.25),
    EXERCISE("Exercise", 1.25),
    MINDFULNESS("Mindfulness", 1.10),
    FINANCE("Finance", 1.15),
    CREATIVE("Creative", 1.20)
}

enum class AvatarClass(val label: String, val description: String) {
    SCOUT("Scout", "Built for steady daily walks and outdoor habits."),
    SCHOLAR("Scholar", "Focused on study, reading, and deep work."),
    WARDEN("Warden", "Steady guardian focused on health and self-control.")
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
    val sortOrder: Int = 0,
    val habitKind: HabitKind = HabitKind.BOOLEAN,
    val category: HabitCategory = HabitCategory.GENERAL,
    val targetValue: Double = 1.0,
    val unitLabel: String = "",
    val badHabitMaxDamage: Int = 10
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
    val missedCountBeforeTap: Int,
    val recordedValue: Double = 1.0,
    val isRelapse: Boolean = false,
    val categoryMultiplier: Double = 1.0,
    val equipmentMultiplier: Double = 1.0,
    val cleanStreakDay: Int = 0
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
    val loreText: String,
    val miniBossName: String? = null,
    val miniBossArchetype: String? = null
)

data class CampaignBoss(
    val name: String,
    val archetype: String,
    val introLore: String,
    val defeatLore: String,
    val enemyProfile: String = ""
)

data class CampaignDefinition(
    val campaignId: String,
    val title: String,
    val accentHex: String,
    val isPrologue: Boolean,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val boss: CampaignBoss,
    val chapters: List<CampaignChapter>,
    val worldIntro: String = "",
    val whyWeJourney: String = ""
)

data class EquipmentItem(
    val id: String,
    val name: String,
    val slot: String,
    val description: String,
    val requiredDays: Int,
    val damageBonus: Double
)

data class AchievementItem(
    val id: String,
    val title: String,
    val description: String,
    val isUnlocked: Boolean,
    val progressText: String
)

data class HabitDamageStat(
    val habitId: String,
    val title: String,
    val category: HabitCategory,
    val colorHex: String,
    val totalDamage: Int,
    val eventCount: Int
)

enum class EquipmentSlot {
    WEAPON,
    ARMOR,
    RELIC
}

enum class EquipmentSet {
    STARTER,
    KNIGHT,
    SCHOLAR,
    MAGE
}

enum class BattleEventType {
    NONE,
    PLAYER_ATTACK,
    BOSS_ATTACK,
    RECOVERY_ATTACK
}

data class CosmeticGear(
    val id: String,
    val name: String,
    val slot: EquipmentSlot,
    val set: EquipmentSet,
    val requiredStreakDays: Int,
    val lore: String,
    val spriteKey: String
)

data class HeroHealthState(
    val currentHp: Int,
    val maxHp: Int,
    val lastEventType: BattleEventType,
    val recentDelta: Int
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
    val isPaused: Boolean = false,
    val isEarlyEligible: Boolean = false
)

data class TaskItem(
    val id: String,
    val title: String,
    val notes: String = "",
    val linkedHabitId: String? = null,
    val dueDate: LocalDate? = null,
    val isCompleted: Boolean = false,
    val completedAtEpochMs: Long? = null,
    val createdAtDate: LocalDate,
    val damageDealt: Int = 0
)

data class SubTaskItem(
    val id: String,
    val taskId: String,
    val title: String,
    val isCompleted: Boolean = false,
    val sortOrder: Int = 0
)

data class BossSealStatus(
    val isSealed: Boolean,
    val blockingTaskId: String? = null,
    val blockingTaskTitle: String? = null
)

data class BossTrophy(
    val campaignId: String,
    val bossName: String,
    val campaignTitle: String,
    val isPrologue: Boolean,
    val defeatedDate: LocalDate,
    val damageDealt: Int
)
