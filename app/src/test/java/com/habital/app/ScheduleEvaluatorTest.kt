package com.habital.app

import com.habital.app.domain.model.IntervalAnchorMode
import com.habital.app.domain.model.PausePeriod
import com.habital.app.domain.model.QuotaWindowMode
import com.habital.app.domain.model.ScheduleRule
import com.habital.app.domain.model.ScheduleType
import com.habital.app.domain.scheduling.ScheduleEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class ScheduleEvaluatorTest {

    private val habitId = "h-1"

    private fun dailyRule(
        id: String = "r-daily",
        effectiveFrom: LocalDate = LocalDate.of(2026, 12, 1),
        version: Int = 1
    ) = ScheduleRule(
        id = id,
        habitId = habitId,
        version = version,
        effectiveFromDate = effectiveFrom,
        type = ScheduleType.DAILY,
        anchorDate = effectiveFrom
    )

    private fun everyNDaysRule(
        intervalDays: Int,
        mode: IntervalAnchorMode,
        anchorDate: LocalDate,
        effectiveFrom: LocalDate = anchorDate
    ) = ScheduleRule(
        id = "r-n-$intervalDays-${mode.name}",
        habitId = habitId,
        effectiveFromDate = effectiveFrom,
        type = ScheduleType.EVERY_N_DAYS,
        intervalDays = intervalDays,
        intervalAnchorMode = mode,
        anchorDate = anchorDate
    )

    private fun monthlyRule(
        anchorDay: Int,
        effectiveFrom: LocalDate = LocalDate.of(2026, 1, 1)
    ) = ScheduleRule(
        id = "r-monthly-$anchorDay",
        habitId = habitId,
        effectiveFromDate = effectiveFrom,
        type = ScheduleType.MONTHLY_DAY,
        anchorDate = effectiveFrom,
        monthlyAnchorDay = anchorDay
    )

    private fun weeklyQuotaRule(
        target: Int,
        mode: QuotaWindowMode,
        effectiveFrom: LocalDate = LocalDate.of(2026, 12, 1)
    ) = ScheduleRule(
        id = "r-weekly-$target-${mode.name}",
        habitId = habitId,
        effectiveFromDate = effectiveFrom,
        type = ScheduleType.WEEKLY_QUOTA,
        anchorDate = effectiveFrom,
        quotaTarget = target,
        quotaWindowMode = mode
    )

    private fun monthlyQuotaRule(
        target: Int,
        effectiveFrom: LocalDate = LocalDate.of(2026, 12, 1)
    ) = ScheduleRule(
        id = "r-monthly-quota-$target",
        habitId = habitId,
        effectiveFromDate = effectiveFrom,
        type = ScheduleType.MONTHLY_QUOTA,
        anchorDate = effectiveFrom,
        quotaTarget = target,
        quotaWindowMode = QuotaWindowMode.CALENDAR
    )

    @Test
    fun canToggle_enforcesHardMidnightCutoff() {
        val today = LocalDate.of(2026, 12, 27)
        assertTrue(ScheduleEvaluator.canToggle(today, today))
        assertFalse(ScheduleEvaluator.canToggle(today.minusDays(1), today))
        assertFalse(ScheduleEvaluator.canToggle(today.plusDays(1), today))

        val zone = ZoneId.of("UTC")
        assertEquals(
            LocalDate.of(2026, 12, 26),
            ScheduleEvaluator.logicalDate(Instant.parse("2026-12-26T23:59:59Z"), zone)
        )
        assertEquals(
            LocalDate.of(2026, 12, 27),
            ScheduleEvaluator.logicalDate(Instant.parse("2026-12-27T00:00:00Z"), zone)
        )
    }

    @Test
    fun dailyHabit_dueMissedAndCompleted() {
        val rule = dailyRule(effectiveFrom = LocalDate.of(2026, 12, 24))
        val today = LocalDate.of(2026, 12, 27)

        // Completed only on Dec 24 -> missed Dec 25 and Dec 26 (2 misses)
        val statusBeforeTap = ScheduleEvaluator.evaluate(
            today = today,
            habitId = habitId,
            rules = listOf(rule),
            completionDates = setOf(LocalDate.of(2026, 12, 24)),
            pauses = emptyList()
        )
        assertTrue(statusBeforeTap.isDue)
        assertFalse(statusBeforeTap.isCompletedToday)
        assertEquals(2, statusBeforeTap.missedCount)
        assertEquals(today, statusBeforeTap.nextDueDate)

        // After completing today
        val statusAfterTap = ScheduleEvaluator.evaluate(
            today = today,
            habitId = habitId,
            rules = listOf(rule),
            completionDates = setOf(LocalDate.of(2026, 12, 24), today),
            pauses = emptyList()
        )
        assertTrue(statusAfterTap.isCompletedToday)
        assertEquals(today.plusDays(1), statusAfterTap.nextDueDate)
    }

    @Test
    fun floatingEveryNDays_resetsDueDateFromLastCompletion() {
        val start = LocalDate.of(2026, 12, 1)
        val rule = everyNDaysRule(5, IntervalAnchorMode.FLOATING, start)

        // Never completed -> due on effectiveFromDate
        val firstDay = ScheduleEvaluator.evaluate(start, habitId, listOf(rule), emptySet(), emptyList())
        assertTrue(firstDay.isDue)
        assertEquals(0, firstDay.missedCount)

        // Completed on Dec 3 -> next due Dec 8 (not Dec 6)
        val completions = setOf(LocalDate.of(2026, 12, 3))
        val dec6 = ScheduleEvaluator.evaluate(LocalDate.of(2026, 12, 6), habitId, listOf(rule), completions, emptyList())
        assertFalse(dec6.isDue)
        assertEquals(0, dec6.missedCount)
        assertEquals(LocalDate.of(2026, 12, 8), dec6.nextDueDate)

        // On Dec 10 -> overdue by 2 days (Dec 8, Dec 9)
        val dec10 = ScheduleEvaluator.evaluate(LocalDate.of(2026, 12, 10), habitId, listOf(rule), completions, emptyList())
        assertTrue(dec10.isDue)
        assertEquals(2, dec10.missedCount)
        assertEquals(LocalDate.of(2026, 12, 10), dec10.nextDueDate)
    }

    @Test
    fun fixedEveryNDays_staysAlignedToAnchorDate() {
        val anchor = LocalDate.of(2026, 12, 1)
        val rule = everyNDaysRule(5, IntervalAnchorMode.FIXED, anchor)

        assertTrue(ScheduleEvaluator.isScheduledUnderRule(LocalDate.of(2026, 12, 1), rule, emptySet()))
        assertFalse(ScheduleEvaluator.isScheduledUnderRule(LocalDate.of(2026, 12, 3), rule, emptySet()))
        assertTrue(ScheduleEvaluator.isScheduledUnderRule(LocalDate.of(2026, 12, 6), rule, emptySet()))
        assertTrue(ScheduleEvaluator.isScheduledUnderRule(LocalDate.of(2026, 12, 11), rule, emptySet()))

        // Missed Dec 1 and Dec 6 -> 2 misses on Dec 11
        val dec11 = ScheduleEvaluator.evaluate(LocalDate.of(2026, 12, 11), habitId, listOf(rule), emptySet(), emptyList())
        assertTrue(dec11.isDue)
        assertEquals(2, dec11.missedCount)

        // Dec 12 is not a scheduled slot
        val dec12 = ScheduleEvaluator.evaluate(LocalDate.of(2026, 12, 12), habitId, listOf(rule), emptySet(), emptyList())
        assertFalse(dec12.isDue)
        assertEquals(LocalDate.of(2026, 12, 16), dec12.nextDueDate)
    }

    @Test
    fun monthlyAnchorClamping_preservesDay31AcrossFebAndLeapYear2028() {
        val rule = monthlyRule(anchorDay = 31, effectiveFrom = LocalDate.of(2027, 1, 1))

        assertEquals(31, ScheduleEvaluator.clampedMonthlyDay(31, YearMonth.of(2027, 1)))
        assertEquals(28, ScheduleEvaluator.clampedMonthlyDay(31, YearMonth.of(2027, 2)))
        assertEquals(31, ScheduleEvaluator.clampedMonthlyDay(31, YearMonth.of(2027, 3)))
        assertEquals(30, ScheduleEvaluator.clampedMonthlyDay(31, YearMonth.of(2027, 4)))
        assertEquals(29, ScheduleEvaluator.clampedMonthlyDay(31, YearMonth.of(2028, 2)))
        assertEquals(31, ScheduleEvaluator.clampedMonthlyDay(31, YearMonth.of(2028, 3)))

        // Non-leap 2027: due Feb 28, not Feb 27; restores Mar 31
        assertFalse(ScheduleEvaluator.isScheduledUnderRule(LocalDate.of(2027, 2, 27), rule, emptySet()))
        assertTrue(ScheduleEvaluator.isScheduledUnderRule(LocalDate.of(2027, 2, 28), rule, emptySet()))
        assertTrue(ScheduleEvaluator.isScheduledUnderRule(LocalDate.of(2027, 3, 31), rule, emptySet()))

        // Leap year 2028: due Feb 29, not Feb 28; restores Mar 31
        assertFalse(ScheduleEvaluator.isScheduledUnderRule(LocalDate.of(2028, 2, 28), rule, emptySet()))
        assertTrue(ScheduleEvaluator.isScheduledUnderRule(LocalDate.of(2028, 2, 29), rule, emptySet()))
        assertTrue(ScheduleEvaluator.isScheduledUnderRule(LocalDate.of(2028, 3, 31), rule, emptySet()))
    }

    @Test
    fun weeklyQuota_calendarMonSunVsRolling7Days() {
        // 2026-12-27 is a Sunday; its ISO week is Mon 2026-12-21 .. Sun 2026-12-27
        val sunday = LocalDate.of(2026, 12, 27)
        val monday = LocalDate.of(2026, 12, 21)

        // Completion on previous Sunday (Dec 20) counts for rolling 7-day ONLY if within [Dec 21..Dec 27]
        val calendarRule = weeklyQuotaRule(3, QuotaWindowMode.CALENDAR, effectiveFrom = LocalDate.of(2026, 12, 14))
        val rollingRule = weeklyQuotaRule(3, QuotaWindowMode.ROLLING, effectiveFrom = LocalDate.of(2026, 12, 14))

        val completions = setOf(
            LocalDate.of(2026, 12, 21), // Mon
            LocalDate.of(2026, 12, 23)  // Wed
        )
        // On Mon Dec 28:
        // - Calendar week starts Mon Dec 28 -> progress = 0 / 3
        // - Rolling 7 days is [Dec 22..Dec 28] -> includes Dec 23 -> progress = 1 / 3
        val nextMonday = LocalDate.of(2026, 12, 28)
        val calendarStatus = ScheduleEvaluator.evaluate(nextMonday, habitId, listOf(calendarRule), completions, emptyList())
        assertEquals(0, calendarStatus.quotaProgress)
        assertEquals(3, calendarStatus.quotaTarget)
        assertTrue(calendarStatus.isDue)

        val rollingStatus = ScheduleEvaluator.evaluate(nextMonday, habitId, listOf(rollingRule), completions, emptyList())
        assertEquals(1, rollingStatus.quotaProgress)
        assertEquals(3, rollingStatus.quotaTarget)
        assertTrue(rollingStatus.isDue)

        // When target already met inside current Mon-Sun week, calendar is not due until next Mon
        val metCompletions = setOf(monday, monday.plusDays(1), monday.plusDays(2))
        val metCalendar = ScheduleEvaluator.evaluate(sunday, habitId, listOf(calendarRule), metCompletions, emptyList())
        assertFalse(metCalendar.isDue)
        assertEquals(3, metCalendar.quotaProgress)
        assertEquals(nextMonday, metCalendar.nextDueDate)
    }

    @Test
    fun monthlyQuota_tracksCurrentMonthProgressAndDeficit() {
        val rule = monthlyQuotaRule(target = 4, effectiveFrom = LocalDate.of(2026, 11, 1))
        val completions = setOf(
            LocalDate.of(2026, 11, 5),
            LocalDate.of(2026, 11, 15), // Nov deficit = 2
            LocalDate.of(2026, 12, 3)
        )
        val status = ScheduleEvaluator.evaluate(
            today = LocalDate.of(2026, 12, 27),
            habitId = habitId,
            rules = listOf(rule),
            completionDates = completions,
            pauses = emptyList()
        )
        assertTrue(status.isDue)
        assertEquals(1, status.quotaProgress)
        assertEquals(4, status.quotaTarget)
        assertEquals(2, status.missedCount)
    }

    @Test
    fun pausePeriods_globalAndPerHabitSkipMissedCount() {
        val rule = dailyRule(effectiveFrom = LocalDate.of(2026, 12, 20))
        val globalPause = PausePeriod(
            id = "p-global",
            habitId = null,
            startDate = LocalDate.of(2026, 12, 22),
            endDate = LocalDate.of(2026, 12, 25)
        )
        val today = LocalDate.of(2026, 12, 27)
        // Dec 20..26 without completion; Dec 22..25 paused -> missed Dec 20, 21, 26 = 3
        val status = ScheduleEvaluator.evaluate(today, habitId, listOf(rule), emptySet(), listOf(globalPause))
        assertTrue(status.isDue)
        assertFalse(status.isPaused)
        assertEquals(3, status.missedCount)

        // Open-ended pause covering today
        val activePause = PausePeriod(
            id = "p-open",
            habitId = habitId,
            startDate = LocalDate.of(2026, 12, 26),
            endDate = null
        )
        val pausedToday = ScheduleEvaluator.evaluate(today, habitId, listOf(rule), emptySet(), listOf(activePause))
        assertTrue(pausedToday.isPaused)
        assertFalse(pausedToday.isDue)
    }

    @Test
    fun activeRuleOn_respectsEffectiveFromDateAndVersion() {
        val v1 = dailyRule(id = "r-v1", effectiveFrom = LocalDate.of(2026, 12, 1), version = 1)
        val v2 = everyNDaysRule(3, IntervalAnchorMode.FLOATING, LocalDate.of(2026, 12, 15))
            .copy(id = "r-v2", version = 2)

        assertNull(ScheduleEvaluator.activeRuleOn(LocalDate.of(2026, 11, 30), listOf(v1, v2)))
        assertEquals("r-v1", ScheduleEvaluator.activeRuleOn(LocalDate.of(2026, 12, 14), listOf(v1, v2))?.id)
        assertEquals("r-v2", ScheduleEvaluator.activeRuleOn(LocalDate.of(2026, 12, 15), listOf(v1, v2))?.id)
    }
}
