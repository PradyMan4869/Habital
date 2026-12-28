package com.habital.app

import com.habital.app.domain.analytics.AnalyticsEngine
import com.habital.app.domain.campaign.DamageCalculator
import com.habital.app.domain.campaign.RpgProgression
import com.habital.app.domain.model.CompletionEvent
import com.habital.app.domain.model.Habit
import com.habital.app.domain.model.HabitCategory
import com.habital.app.domain.model.HabitKind
import com.habital.app.domain.model.ScheduleRule
import com.habital.app.domain.model.ScheduleType
import com.habital.app.domain.model.SrhiInstrument
import com.habital.app.domain.model.SrhiResponse
import com.habital.app.domain.scheduling.ScheduleEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class V11FeaturesTest {

    private val today = LocalDate.of(2026, 12, 28)

    private fun dailyRule(
        id: String = "r-daily",
        habitId: String = "h-1",
        effectiveFrom: LocalDate = today,
        version: Int = 1
    ) = ScheduleRule(
        id = id,
        habitId = habitId,
        version = version,
        effectiveFromDate = effectiveFrom,
        type = ScheduleType.DAILY,
        anchorDate = effectiveFrom
    )

    @Test
    fun categoryMultiplier_scalesDamageCorrectly() {
        val rule = dailyRule()

        val general = DamageCalculator.calculate(
            rule = rule,
            missedCount = 0,
            category = HabitCategory.GENERAL
        )
        assertEquals(10, general.damageDealt)

        val study = DamageCalculator.calculate(
            rule = rule,
            missedCount = 0,
            category = HabitCategory.STUDY
        )
        assertEquals(13, study.damageDealt) // 10 * 1.25 = 12.5 -> 13

        val exercise = DamageCalculator.calculate(
            rule = rule,
            missedCount = 0,
            category = HabitCategory.EXERCISE
        )
        assertEquals(13, exercise.damageDealt)

        val health = DamageCalculator.calculate(
            rule = rule,
            missedCount = 0,
            category = HabitCategory.HEALTH
        )
        assertEquals(11, health.damageDealt)
    }

    @Test
    fun numericHabit_scalesProportionallyAndClampsUpperBound() {
        val rule = dailyRule()

        // 6000 / 8000 = 0.75 -> 10 * 0.75 = 7.5 -> 8
        val seventyFive = DamageCalculator.calculate(
            rule = rule,
            missedCount = 0,
            habitKind = HabitKind.NUMERIC,
            targetValue = 8000.0,
            recordedValue = 6000.0
        )
        assertEquals(8, seventyFive.damageDealt)

        // 6000 / 10000 = 0.60 -> 10 * 0.60 = 6
        val sixty = DamageCalculator.calculate(
            rule = rule,
            missedCount = 0,
            habitKind = HabitKind.NUMERIC,
            targetValue = 10000.0,
            recordedValue = 6000.0
        )
        assertEquals(6, sixty.damageDealt)

        // 20000 / 8000 = 2.5 -> clamped to 1.25 -> 10 * 1.25 = 12.5 -> 13
        val overTarget = DamageCalculator.calculate(
            rule = rule,
            missedCount = 0,
            habitKind = HabitKind.NUMERIC,
            targetValue = 8000.0,
            recordedValue = 20000.0
        )
        assertEquals(13, overTarget.damageDealt)

        // 0 logged -> 0 dmg
        val zero = DamageCalculator.calculate(
            rule = rule,
            missedCount = 0,
            habitKind = HabitKind.NUMERIC,
            targetValue = 8000.0,
            recordedValue = 0.0
        )
        assertEquals(0, zero.damageDealt)
    }

    @Test
    fun badHabit_escalatesCleanStreakToCapAndRelapseDealsZero() {
        val rule = dailyRule()

        assertEquals(
            1,
            DamageCalculator.calculate(
                rule = rule, missedCount = 0,
                habitKind = HabitKind.BAD_HABIT, cleanStreakDay = 1, badHabitMaxDamage = 10
            ).damageDealt
        )
        assertEquals(
            5,
            DamageCalculator.calculate(
                rule = rule, missedCount = 0,
                habitKind = HabitKind.BAD_HABIT, cleanStreakDay = 5, badHabitMaxDamage = 10
            ).damageDealt
        )
        assertEquals(
            10,
            DamageCalculator.calculate(
                rule = rule, missedCount = 0,
                habitKind = HabitKind.BAD_HABIT, cleanStreakDay = 10, badHabitMaxDamage = 10
            ).damageDealt
        )
        assertEquals(
            10,
            DamageCalculator.calculate(
                rule = rule, missedCount = 0,
                habitKind = HabitKind.BAD_HABIT, cleanStreakDay = 14, badHabitMaxDamage = 10
            ).damageDealt
        )
        assertEquals(
            0,
            DamageCalculator.calculate(
                rule = rule, missedCount = 0,
                habitKind = HabitKind.BAD_HABIT, cleanStreakDay = 14, badHabitMaxDamage = 10,
                isRelapse = true
            ).damageDealt
        )
    }

    @Test
    fun equipmentUnlocksAndMultipliers_matchThresholds() {
        assertEquals(1, RpgProgression.unlockedEquipment(0).size)
        assertEquals(1.00, RpgProgression.totalEquipmentMultiplier(0), 1e-6)
        assertEquals(7, RpgProgression.nextEquipment(0)?.requiredDays)

        assertEquals(2, RpgProgression.unlockedEquipment(7).size)
        assertEquals(1.00, RpgProgression.totalEquipmentMultiplier(7), 1e-6)

        assertEquals(3, RpgProgression.unlockedEquipment(21).size)
        assertEquals(1.00, RpgProgression.totalEquipmentMultiplier(21), 1e-6)

        assertEquals(4, RpgProgression.unlockedEquipment(45).size)
        assertEquals(1.00, RpgProgression.totalEquipmentMultiplier(45), 1e-6)

        assertEquals(5, RpgProgression.unlockedEquipment(90).size)
        assertEquals(1.00, RpgProgression.totalEquipmentMultiplier(90), 1e-6)
        assertNull(RpgProgression.nextEquipment(90))
    }

    @Test
    fun achievements_unlockWhenCriteriaMet() {
        val habits = listOf(
            Habit(id = "h1", title = "Walk", createdAtDate = today),
            Habit(id = "h2", title = "Read", createdAtDate = today),
            Habit(id = "h3", title = "Code", createdAtDate = today)
        )
        val events = listOf(
            CompletionEvent(
                id = "e1", habitId = "h1", logicalDate = today,
                completedAtEpochMs = 1L, utcOffsetMinutes = 0, scheduleRuleId = "r1",
                baseDamage = 10.0, penaltyMultiplier = 1.0, damageDealt = 500,
                missedCountBeforeTap = 0, cleanStreakDay = 7
            )
        )
        val srhi = listOf(
            SrhiResponse(
                id = "s1", habitId = "h1", instrument = SrhiInstrument.SRBAI_4,
                logicalDate = today, itemScores = listOf(4, 4, 4, 4), normalizedPercent = 75.0
            )
        )

        val achievements = RpgProgression.evaluateAchievements(
            habits = habits,
            events = events,
            srhiResponses = srhi,
            activeDays = 21,
            chaptersUnlocked = 1
        )
        val byId = achievements.associateBy { it.id }

        assertTrue(byId.getValue("first_step").isUnlocked)
        assertTrue(byId.getValue("trail_builder").isUnlocked)
        assertTrue(byId.getValue("seven_day_stride").isUnlocked)
        assertTrue(byId.getValue("three_week_pace").isUnlocked)
        assertFalse(byId.getValue("high_pass_walker").isUnlocked)
        assertTrue(byId.getValue("self_check").isUnlocked)
        assertTrue(byId.getValue("chapter_breaker").isUnlocked)
        assertTrue(byId.getValue("heavy_hitter").isUnlocked)
        assertTrue(byId.getValue("clean_week").isUnlocked)
    }

    @Test
    fun activeRuleOn_sameEffectiveDatePicksHighestVersion() {
        val v1 = dailyRule(id = "r-v1", effectiveFrom = today, version = 1)
        val v2 = dailyRule(id = "r-v2", effectiveFrom = today, version = 2)
        val v3 = dailyRule(id = "r-v3", effectiveFrom = today, version = 3)

        assertEquals("r-v3", ScheduleEvaluator.activeRuleOn(today, listOf(v1, v3, v2))?.id)
    }

    @Test
    fun buildHabitDamageTotals_ordersDescendingAndSumsEvents() {
        val h1 = Habit(id = "h1", title = "Walk", category = HabitCategory.EXERCISE, categoryColorHex = "#1A7F64", createdAtDate = today)
        val h2 = Habit(id = "h2", title = "Read", category = HabitCategory.STUDY, categoryColorHex = "#3B82A6", createdAtDate = today)
        val h3 = Habit(id = "h3", title = "Stretch", category = HabitCategory.HEALTH, categoryColorHex = "#C87D1A", createdAtDate = today)

        val events = listOf(
            CompletionEvent("e1", "h1", today, 1L, 0, "r1", 10.0, 1.0, 13, 0),
            CompletionEvent("e2", "h2", today, 2L, 0, "r2", 10.0, 1.0, 20, 0),
            CompletionEvent("e3", "h2", today.minusDays(1), 3L, 0, "r2", 10.0, 1.0, 15, 0)
        )

        val stats = AnalyticsEngine.buildHabitDamageTotals(listOf(h1, h2, h3), events)
        assertEquals(3, stats.size)
        assertEquals("h2", stats[0].habitId)
        assertEquals(35, stats[0].totalDamage)
        assertEquals(2, stats[0].eventCount)
        assertEquals("h1", stats[1].habitId)
        assertEquals(13, stats[1].totalDamage)
        assertEquals("h3", stats[2].habitId)
        assertEquals(0, stats[2].totalDamage)
    }
}
