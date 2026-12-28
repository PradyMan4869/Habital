package com.habital.app

import com.habital.app.domain.campaign.RpgProgression
import com.habital.app.domain.model.BattleEventType
import com.habital.app.domain.model.CompletionEvent
import com.habital.app.domain.model.EquipmentSet
import com.habital.app.domain.model.EquipmentSlot
import com.habital.app.domain.model.Habit
import com.habital.app.domain.model.ScheduleRule
import com.habital.app.domain.model.ScheduleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class V12HeroGearTest {

    private val today = LocalDate.of(2026, 12, 28)

    private fun event(
        id: String,
        date: LocalDate,
        habitId: String = "h1",
        isRelapse: Boolean = false,
        missedBefore: Int = 0
    ) = CompletionEvent(
        id = id,
        habitId = habitId,
        logicalDate = date,
        completedAtEpochMs = 1L,
        utcOffsetMinutes = 0,
        scheduleRuleId = "r1",
        baseDamage = 10.0,
        penaltyMultiplier = 1.0,
        damageDealt = if (isRelapse) 0 else 10,
        missedCountBeforeTap = missedBefore,
        isRelapse = isRelapse
    )

    private fun dailyHabit(id: String, created: LocalDate) =
        Habit(id = id, title = "Habit $id", createdAtDate = created)

    private fun dailyRule(habitId: String, effectiveFrom: LocalDate) = ScheduleRule(
        id = "r-$habitId",
        habitId = habitId,
        effectiveFromDate = effectiveFrom,
        type = ScheduleType.DAILY,
        anchorDate = effectiveFrom
    )

    @Test
    fun cosmeticGearCatalog_has12ItemsAcross4SetsAnd3Slots() {
        val catalog = RpgProgression.cosmeticGearCatalog
        assertEquals(12, catalog.size)
        assertEquals(12, catalog.map { it.id }.distinct().size)

        for (set in EquipmentSet.entries) {
            val itemsInSet = catalog.filter { it.set == set }
            assertEquals("Set $set should have 3 items", 3, itemsInSet.size)
            assertEquals(EquipmentSlot.entries.toSet(), itemsInSet.map { it.slot }.toSet())
        }
    }

    @Test
    fun bestStreakDays_computesLongestConsecutiveNonRelapseRun() {
        assertEquals(0, RpgProgression.bestStreakDays(emptyList()))

        val events = listOf(
            // Run 1: Dec 10, 11, 12 (3 days)
            event("e1", LocalDate.of(2026, 12, 10)),
            event("e2", LocalDate.of(2026, 12, 11)),
            event("e3", LocalDate.of(2026, 12, 12)),
            // Duplicate day should not inflate streak
            event("e3b", LocalDate.of(2026, 12, 12), habitId = "h2"),
            // Relapse on Dec 13 breaks non-relapse run
            event("e4", LocalDate.of(2026, 12, 13), isRelapse = true),
            // Run 2: Dec 14..18 (5 days)
            event("e5", LocalDate.of(2026, 12, 14)),
            event("e6", LocalDate.of(2026, 12, 15)),
            event("e7", LocalDate.of(2026, 12, 16)),
            event("e8", LocalDate.of(2026, 12, 17)),
            event("e9", LocalDate.of(2026, 12, 18))
        )
        assertEquals(5, RpgProgression.bestStreakDays(events))
    }

    @Test
    fun unlockedCosmeticGear_matchesAllStreakThresholds() {
        assertEquals(3, RpgProgression.unlockedCosmeticGear(0).size)   // starter x3
        assertEquals(4, RpgProgression.unlockedCosmeticGear(3).size)   // +iron_blade
        assertEquals(5, RpgProgression.unlockedCosmeticGear(5).size)   // +quill_rod
        assertEquals(6, RpgProgression.unlockedCosmeticGear(7).size)   // +starlight_staff
        assertEquals(7, RpgProgression.unlockedCosmeticGear(14).size)  // +shielded_mail
        assertEquals(8, RpgProgression.unlockedCosmeticGear(21).size)  // +inkbound_robe
        assertEquals(9, RpgProgression.unlockedCosmeticGear(28).size)  // +astral_cloak
        assertEquals(10, RpgProgression.unlockedCosmeticGear(30).size) // +crest_resolve
        assertEquals(11, RpgProgression.unlockedCosmeticGear(45).size) // +lantern_tome
        assertEquals(12, RpgProgression.unlockedCosmeticGear(60).size) // +ember_prism
        assertEquals(12, RpgProgression.unlockedCosmeticGear(120).size)
    }

    @Test
    fun totalEquipmentMultiplier_alwaysReturnsOne() {
        for (days in listOf(0, 3, 7, 14, 21, 30, 45, 60, 90, 365)) {
            assertEquals(1.0, RpgProgression.totalEquipmentMultiplier(days), 1e-6)
        }
    }

    @Test
    fun evaluateHeroHealth_handlesDropsFloorRecoveryAndRecoveryAttack() {
        // Fresh habit with no misses -> full HP, NONE
        val h1 = dailyHabit("h1", today)
        val fresh = RpgProgression.evaluateHeroHealth(
            today = today,
            habits = listOf(h1),
            rulesByHabit = mapOf("h1" to listOf(dailyRule("h1", today))),
            events = emptyList(),
            pauses = emptyList(),
            maxHp = 100
        )
        assertEquals(100, fresh.currentHp)
        assertEquals(BattleEventType.NONE, fresh.lastEventType)

        // Many missed days -> clamped at 10% floor (10 HP) and BOSS_ATTACK
        val oldHabit = dailyHabit("h1", today.minusDays(30))
        val battered = RpgProgression.evaluateHeroHealth(
            today = today,
            habits = listOf(oldHabit),
            rulesByHabit = mapOf("h1" to listOf(dailyRule("h1", oldHabit.createdAtDate))),
            events = emptyList(),
            pauses = emptyList(),
            maxHp = 100
        )
        assertEquals(10, battered.currentHp)
        assertEquals(BattleEventType.BOSS_ATTACK, battered.lastEventType)
        assertTrue(battered.recentDelta < 0)

        // Completion after miss -> heals HP and emits RECOVERY_ATTACK
        val missedTwoDays = dailyHabit("h1", today.minusDays(2))
        val recovered = RpgProgression.evaluateHeroHealth(
            today = today,
            habits = listOf(missedTwoDays),
            rulesByHabit = mapOf("h1" to listOf(dailyRule("h1", missedTwoDays.createdAtDate))),
            events = listOf(event("e-today", today, missedBefore = 2)),
            pauses = emptyList(),
            maxHp = 100
        )
        assertEquals(BattleEventType.RECOVERY_ATTACK, recovered.lastEventType)
        assertTrue(recovered.currentHp > 10)
        assertEquals(RpgProgression.COMPLETION_HP_RECOVERY, recovered.recentDelta)

        // Relapse today -> drops HP and emits BOSS_ATTACK
        val relapsed = RpgProgression.evaluateHeroHealth(
            today = today,
            habits = listOf(h1),
            rulesByHabit = mapOf("h1" to listOf(dailyRule("h1", today))),
            events = listOf(event("e-relapse", today, isRelapse = true)),
            pauses = emptyList(),
            maxHp = 100
        )
        assertEquals(100 - RpgProgression.RELAPSE_HP_PENALTY, relapsed.currentHp)
        assertEquals(BattleEventType.BOSS_ATTACK, relapsed.lastEventType)
    }
}
