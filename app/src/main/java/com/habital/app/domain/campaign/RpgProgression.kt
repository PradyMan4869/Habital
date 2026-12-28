package com.habital.app.domain.campaign

import com.habital.app.domain.model.AchievementItem
import com.habital.app.domain.model.CompletionEvent
import com.habital.app.domain.model.EquipmentItem
import com.habital.app.domain.model.Habit
import com.habital.app.domain.model.SrhiResponse

object RpgProgression {

    val equipmentCatalog: List<EquipmentItem> = listOf(
        EquipmentItem(
            id = "lantern_first_steps",
            name = "Lantern of First Steps",
            slot = "Hand",
            description = "Basic trail lantern issued to every traveler.",
            requiredDays = 0,
            damageBonus = 0.0
        ),
        EquipmentItem(
            id = "scouts_boots",
            name = "Scout's Boots",
            slot = "Feet",
            description = "Light leather boots built for steady miles.",
            requiredDays = 7,
            damageBonus = 0.05
        ),
        EquipmentItem(
            id = "ironbound_journal",
            name = "Ironbound Journal",
            slot = "Satchel",
            description = "Field log that sharpens focus on daily work.",
            requiredDays = 21,
            damageBonus = 0.08
        ),
        EquipmentItem(
            id = "ashen_cloak",
            name = "Ashen Cloak",
            slot = "Cloak",
            description = "Windproof wool woven for the high pass.",
            requiredDays = 45,
            damageBonus = 0.12
        ),
        EquipmentItem(
            id = "summit_compass",
            name = "Summit Compass",
            slot = "Trinket",
            description = "Brass needle that holds true near the peak.",
            requiredDays = 90,
            damageBonus = 0.15
        )
    )

    fun unlockedEquipment(distinctActiveDays: Int): List<EquipmentItem> {
        val safeDays = distinctActiveDays.coerceAtLeast(0)
        return equipmentCatalog.filter { safeDays >= it.requiredDays }
    }

    fun totalEquipmentMultiplier(distinctActiveDays: Int): Double {
        return 1.0 + unlockedEquipment(distinctActiveDays).sumOf { it.damageBonus }
    }

    fun nextEquipment(distinctActiveDays: Int): EquipmentItem? {
        val safeDays = distinctActiveDays.coerceAtLeast(0)
        return equipmentCatalog.firstOrNull { safeDays < it.requiredDays }
    }

    fun evaluateAchievements(
        habits: List<Habit>,
        events: List<CompletionEvent>,
        srhiResponses: List<SrhiResponse>,
        activeDays: Int,
        chaptersUnlocked: Int
    ): List<AchievementItem> {
        val safeActiveDays = activeDays.coerceAtLeast(0)
        val safeChapters = chaptersUnlocked.coerceAtLeast(0)
        val cleanEvents = events.count { !it.isRelapse }
        val totalDamage = events.sumOf { it.damageDealt }
        val bestCleanStreak = events.maxOfOrNull { it.cleanStreakDay } ?: 0
        val habitCount = habits.size
        val srhiCount = srhiResponses.size

        return listOf(
            AchievementItem(
                id = "first_step",
                title = "First Step",
                description = "Log your first check-in.",
                isUnlocked = cleanEvents >= 1,
                progressText = "${cleanEvents.coerceAtMost(1)} / 1 check-in"
            ),
            AchievementItem(
                id = "trail_builder",
                title = "Trail Builder",
                description = "Track 3 habits in your pack.",
                isUnlocked = habitCount >= 3,
                progressText = "${habitCount.coerceAtMost(3)} / 3 habits"
            ),
            AchievementItem(
                id = "seven_day_stride",
                title = "Seven-Day Stride",
                description = "Stay active for 7 distinct days.",
                isUnlocked = safeActiveDays >= 7,
                progressText = "${safeActiveDays.coerceAtMost(7)} / 7 days"
            ),
            AchievementItem(
                id = "three_week_pace",
                title = "Three-Week Pace",
                description = "Stay active for 21 distinct days.",
                isUnlocked = safeActiveDays >= 21,
                progressText = "${safeActiveDays.coerceAtMost(21)} / 21 days"
            ),
            AchievementItem(
                id = "high_pass_walker",
                title = "High Pass Walker",
                description = "Stay active for 45 distinct days.",
                isUnlocked = safeActiveDays >= 45,
                progressText = "${safeActiveDays.coerceAtMost(45)} / 45 days"
            ),
            AchievementItem(
                id = "quarter_year",
                title = "Quarter-Year Pace",
                description = "Stay active for 90 distinct days.",
                isUnlocked = safeActiveDays >= 90,
                progressText = "${safeActiveDays.coerceAtMost(90)} / 90 days"
            ),
            AchievementItem(
                id = "self_check",
                title = "Self-Check",
                description = "Complete a habit automaticity check.",
                isUnlocked = srhiCount >= 1,
                progressText = "${srhiCount.coerceAtMost(1)} / 1 check"
            ),
            AchievementItem(
                id = "chapter_breaker",
                title = "Chapter Breaker",
                description = "Unlock your first campaign chapter.",
                isUnlocked = safeChapters >= 1,
                progressText = "${safeChapters.coerceAtMost(1)} / 1 chapter"
            ),
            AchievementItem(
                id = "heavy_hitter",
                title = "Heavy Hitter",
                description = "Deal 500 total damage to the boss.",
                isUnlocked = totalDamage >= 500,
                progressText = "${totalDamage.coerceAtMost(500)} / 500 dmg"
            ),
            AchievementItem(
                id = "clean_week",
                title = "Clean Week",
                description = "Hold a bad habit clean for 7 straight days.",
                isUnlocked = bestCleanStreak >= 7,
                progressText = "${bestCleanStreak.coerceAtMost(7)} / 7 days"
            )
        )
    }
}
