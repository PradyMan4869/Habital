package com.habital.app

import com.habital.app.domain.analytics.AnalyticsEngine
import com.habital.app.domain.model.CompletionEvent
import com.habital.app.domain.model.Habit
import com.habital.app.domain.model.ScheduleRule
import com.habital.app.domain.model.ScheduleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

class AnalyticsEngineTest {

    @Test
    fun quantizeIntensity_mapsBuckets0Through4() {
        assertEquals(0, AnalyticsEngine.quantizeIntensity(completed = 0, scheduled = 0))
        assertEquals(0, AnalyticsEngine.quantizeIntensity(completed = 0, scheduled = 4))
        assertEquals(1, AnalyticsEngine.quantizeIntensity(completed = 1, scheduled = 4)) // 25%
        assertEquals(2, AnalyticsEngine.quantizeIntensity(completed = 2, scheduled = 4)) // 50%
        assertEquals(3, AnalyticsEngine.quantizeIntensity(completed = 3, scheduled = 4)) // 75%
        assertEquals(4, AnalyticsEngine.quantizeIntensity(completed = 4, scheduled = 4)) // 100%
    }

    @Test
    fun buildTimeOfDayCurve_respectsUtcOffsetAndSmooths() {
        // 06:00 UTC with +05:30 (+330 min) -> local hour 11
        val utcInstant = Instant.parse("2026-12-27T06:00:00Z").toEpochMilli()
        val eventPlus530 = CompletionEvent(
            id = "e1",
            habitId = "h1",
            logicalDate = LocalDate.of(2026, 12, 27),
            completedAtEpochMs = utcInstant,
            utcOffsetMinutes = 330,
            scheduleRuleId = "r1",
            baseDamage = 10.0,
            penaltyMultiplier = 1.0,
            damageDealt = 10,
            missedCountBeforeTap = 0
        )
        // 06:00 UTC with -05:00 (-300 min) -> local hour 1
        val eventMinus5 = eventPlus530.copy(id = "e2", utcOffsetMinutes = -300)

        val curve = AnalyticsEngine.buildTimeOfDayCurve(listOf(eventPlus530, eventMinus5))
        assertEquals(1, curve.rawCounts[11])
        assertEquals(1, curve.rawCounts[1])
        assertEquals(0.5, curve.smoothedValues[11], 1e-6)
        assertEquals(0.25, curve.smoothedValues[10], 1e-6)
        assertEquals(0.25, curve.smoothedValues[12], 1e-6)
    }

    @Test
    fun buildTimeOfDayCurve_handlesEmptyEvents() {
        val curve = AnalyticsEngine.buildTimeOfDayCurve(emptyList())
        assertEquals(24, curve.rawCounts.size)
        assertEquals(24, curve.smoothedValues.size)
        assertNull(curve.strongestWindow)
        assertNull(curve.weakestActiveWindow)
    }

    @Test
    fun buildDayOfWeekBreakdown_normalizesAgainstScheduledOpportunitiesAndGuardsZero() {
        val monday = LocalDate.of(2026, 12, 21)
        val sunday = LocalDate.of(2026, 12, 27)
        val habit = Habit(id = "h1", title = "Read", createdAtDate = monday)
        val rule = ScheduleRule(
            id = "r1",
            habitId = "h1",
            effectiveFromDate = monday,
            type = ScheduleType.DAILY,
            anchorDate = monday
        )
        val completions = setOf(monday, monday.plusDays(1)) // Mon & Tue done

        val breakdown = AnalyticsEngine.buildDayOfWeekBreakdown(
            startDate = monday,
            endDate = sunday,
            habits = listOf(habit),
            rulesByHabit = mapOf("h1" to listOf(rule)),
            completionsByHabit = mapOf("h1" to completions),
            pauses = emptyList()
        )
        assertEquals(7, breakdown.stats.size)
        val monStat = breakdown.stats.first { it.dayOfWeek == DayOfWeek.MONDAY }
        val wedStat = breakdown.stats.first { it.dayOfWeek == DayOfWeek.WEDNESDAY }
        assertEquals(100.0, monStat.completionRatePercent, 1e-6)
        assertEquals(0.0, wedStat.completionRatePercent, 1e-6)
        assertEquals(DayOfWeek.MONDAY, breakdown.strongestDay)

        // Zero scheduled days guard
        val emptyBreakdown = AnalyticsEngine.buildDayOfWeekBreakdown(
            startDate = monday,
            endDate = sunday,
            habits = emptyList(),
            rulesByHabit = emptyMap(),
            completionsByHabit = emptyMap(),
            pauses = emptyList()
        )
        assertNull(emptyBreakdown.strongestDay)
        assertNull(emptyBreakdown.weakestDay)
        assertEquals(0.0, emptyBreakdown.stats.first().completionRatePercent, 1e-6)
    }
}
