package com.habital.app.domain.campaign

import com.habital.app.domain.model.AchievementItem
import com.habital.app.domain.model.BattleEventType
import com.habital.app.domain.model.CompletionEvent
import com.habital.app.domain.model.CosmeticGear
import com.habital.app.domain.model.EquipmentItem
import com.habital.app.domain.model.EquipmentSet
import com.habital.app.domain.model.EquipmentSlot
import com.habital.app.domain.model.Habit
import com.habital.app.domain.model.HeroHealthState
import com.habital.app.domain.model.PausePeriod
import com.habital.app.domain.model.ScheduleRule
import com.habital.app.domain.model.SrhiResponse
import com.habital.app.domain.scheduling.ScheduleEvaluator
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.roundToInt

object RpgProgression {

    const val MISS_HP_PENALTY: Int = 8
    const val RELAPSE_HP_PENALTY: Int = 12
    const val COMPLETION_HP_RECOVERY: Int = 10

    val cosmeticGearCatalog: List<CosmeticGear> = listOf(
        // Starter (0 days)
        CosmeticGear(
            id = "oak_staff",
            name = "Oak Staff",
            slot = EquipmentSlot.WEAPON,
            set = EquipmentSet.STARTER,
            requiredStreakDays = 0,
            lore = "A plain staff cut for long trails.",
            spriteKey = "oak_staff"
        ),
        CosmeticGear(
            id = "traveler_tunic",
            name = "Traveler Tunic",
            slot = EquipmentSlot.ARMOR,
            set = EquipmentSet.STARTER,
            requiredStreakDays = 0,
            lore = "Light cloth built for daily miles.",
            spriteKey = "traveler_tunic"
        ),
        CosmeticGear(
            id = "brass_lantern",
            name = "Brass Lantern",
            slot = EquipmentSlot.RELIC,
            set = EquipmentSet.STARTER,
            requiredStreakDays = 0,
            lore = "Steady light for early starts.",
            spriteKey = "brass_lantern"
        ),
        // Knight
        CosmeticGear(
            id = "iron_blade",
            name = "Iron Blade",
            slot = EquipmentSlot.WEAPON,
            set = EquipmentSet.KNIGHT,
            requiredStreakDays = 3,
            lore = "Forged after three steady days.",
            spriteKey = "iron_blade"
        ),
        CosmeticGear(
            id = "shielded_mail",
            name = "Shielded Mail",
            slot = EquipmentSlot.ARMOR,
            set = EquipmentSet.KNIGHT,
            requiredStreakDays = 14,
            lore = "Linked steel worn through two full weeks.",
            spriteKey = "shielded_mail"
        ),
        CosmeticGear(
            id = "crest_resolve",
            name = "Crest of Resolve",
            slot = EquipmentSlot.RELIC,
            set = EquipmentSet.KNIGHT,
            requiredStreakDays = 30,
            lore = "A badge held by those who keep going.",
            spriteKey = "crest_resolve"
        ),
        // Scholar
        CosmeticGear(
            id = "quill_rod",
            name = "Quill Rod",
            slot = EquipmentSlot.WEAPON,
            set = EquipmentSet.SCHOLAR,
            requiredStreakDays = 5,
            lore = "A carved marker for sharp focus.",
            spriteKey = "quill_rod"
        ),
        CosmeticGear(
            id = "inkbound_robe",
            name = "Inkbound Robe",
            slot = EquipmentSlot.ARMOR,
            set = EquipmentSet.SCHOLAR,
            requiredStreakDays = 21,
            lore = "Stitched after three weeks of notes.",
            spriteKey = "inkbound_robe"
        ),
        CosmeticGear(
            id = "lantern_tome",
            name = "Lantern Tome",
            slot = EquipmentSlot.RELIC,
            set = EquipmentSet.SCHOLAR,
            requiredStreakDays = 45,
            lore = "A thick log filled with honest days.",
            spriteKey = "lantern_tome"
        ),
        // Mage
        CosmeticGear(
            id = "starlight_staff",
            name = "Starlight Staff",
            slot = EquipmentSlot.WEAPON,
            set = EquipmentSet.MAGE,
            requiredStreakDays = 7,
            lore = "Warm glass lit by a full week.",
            spriteKey = "starlight_staff"
        ),
        CosmeticGear(
            id = "astral_cloak",
            name = "Astral Cloak",
            slot = EquipmentSlot.ARMOR,
            set = EquipmentSet.MAGE,
            requiredStreakDays = 28,
            lore = "Deep weave earned over four weeks.",
            spriteKey = "astral_cloak"
        ),
        CosmeticGear(
            id = "ember_prism",
            name = "Ember Prism",
            slot = EquipmentSlot.RELIC,
            set = EquipmentSet.MAGE,
            requiredStreakDays = 60,
            lore = "A clear stone shaped by sixty days.",
            spriteKey = "ember_prism"
        )
    )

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
            damageBonus = 0.0
        ),
        EquipmentItem(
            id = "ironbound_journal",
            name = "Ironbound Journal",
            slot = "Satchel",
            description = "Field log that sharpens focus on daily work.",
            requiredDays = 21,
            damageBonus = 0.0
        ),
        EquipmentItem(
            id = "ashen_cloak",
            name = "Ashen Cloak",
            slot = "Cloak",
            description = "Windproof wool woven for the high pass.",
            requiredDays = 45,
            damageBonus = 0.0
        ),
        EquipmentItem(
            id = "summit_compass",
            name = "Summit Compass",
            slot = "Trinket",
            description = "Brass needle that holds true near the peak.",
            requiredDays = 90,
            damageBonus = 0.0
        )
    )

    fun bestStreakDays(events: List<CompletionEvent>): Int {
        val activeDates = events
            .asSequence()
            .filter { !it.isRelapse }
            .map { it.logicalDate }
            .distinct()
            .sorted()
            .toList()
        if (activeDates.isEmpty()) return 0

        var best = 1
        var current = 1
        for (i in 1 until activeDates.size) {
            if (ChronoUnit.DAYS.between(activeDates[i - 1], activeDates[i]) == 1L) {
                current++
                if (current > best) best = current
            } else {
                current = 1
            }
        }
        return best
    }

    fun unlockedCosmeticGear(bestStreakDays: Int): List<CosmeticGear> {
        val safeDays = bestStreakDays.coerceAtLeast(0)
        return cosmeticGearCatalog.filter { safeDays >= it.requiredStreakDays }
    }

    fun unlockedEquipment(distinctActiveDays: Int): List<EquipmentItem> {
        val safeDays = distinctActiveDays.coerceAtLeast(0)
        return equipmentCatalog.filter { safeDays >= it.requiredDays }
    }

    /**
     * Equipment is strictly cosmetic so every habit keeps fair, equal base damage.
     */
    fun totalEquipmentMultiplier(distinctActiveDays: Int): Double = 1.0

    fun nextEquipment(distinctActiveDays: Int): EquipmentItem? {
        val safeDays = distinctActiveDays.coerceAtLeast(0)
        return equipmentCatalog.firstOrNull { safeDays < it.requiredDays }
    }

    fun evaluateHeroHealth(
        today: LocalDate,
        habits: List<Habit>,
        rulesByHabit: Map<String, List<ScheduleRule>>,
        events: List<CompletionEvent>,
        pauses: List<PausePeriod>,
        maxHp: Int = 100
    ): HeroHealthState {
        val safeMaxHp = maxHp.coerceAtLeast(10)
        val floorHp = max(1, (safeMaxHp * 0.10).roundToInt())

        val completionsByHabit = events
            .filter { !it.isRelapse }
            .groupBy({ it.habitId }, { it.logicalDate })
            .mapValues { it.value.toSet() }

        val activeHabits = habits.filter { !it.isArchived }
        var totalMissed = 0
        for (habit in activeHabits) {
            val rules = rulesByHabit[habit.id].orEmpty()
            val completions = completionsByHabit[habit.id].orEmpty()
            val status = ScheduleEvaluator.evaluate(today, habit.id, rules, completions, pauses)
            if (!status.isPaused) {
                totalMissed += status.missedCount
            }
        }

        val relapseCount = events.count { it.isRelapse }
        val cleanCompletions = events.count { !it.isRelapse }
        val rawHp = safeMaxHp -
            (totalMissed * MISS_HP_PENALTY) -
            (relapseCount * RELAPSE_HP_PENALTY) +
            (cleanCompletions * COMPLETION_HP_RECOVERY)
        val currentHp = rawHp.coerceIn(floorHp, safeMaxHp)

        val todayEvents = events.filter { it.logicalDate == today }
        val yesterdayRelapse = events.any { it.logicalDate == today.minusDays(1) && it.isRelapse }
        val hadRecoveryToday = todayEvents.any { !it.isRelapse && it.missedCountBeforeTap > 0 } ||
            (todayEvents.any { !it.isRelapse } && (totalMissed > 0 || yesterdayRelapse))

        val (lastEventType, recentDelta) = when {
            todayEvents.any { it.isRelapse } -> BattleEventType.BOSS_ATTACK to -RELAPSE_HP_PENALTY
            hadRecoveryToday -> BattleEventType.RECOVERY_ATTACK to COMPLETION_HP_RECOVERY
            todayEvents.any { !it.isRelapse } -> BattleEventType.PLAYER_ATTACK to COMPLETION_HP_RECOVERY
            totalMissed > 0 -> BattleEventType.BOSS_ATTACK to -(totalMissed * MISS_HP_PENALTY)
            yesterdayRelapse -> BattleEventType.BOSS_ATTACK to -RELAPSE_HP_PENALTY
            else -> BattleEventType.NONE to 0
        }

        return HeroHealthState(
            currentHp = currentHp,
            maxHp = safeMaxHp,
            lastEventType = lastEventType,
            recentDelta = recentDelta
        )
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
