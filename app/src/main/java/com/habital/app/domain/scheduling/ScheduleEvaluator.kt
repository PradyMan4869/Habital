package com.habital.app.domain.scheduling

import com.habital.app.domain.model.DueStatus
import com.habital.app.domain.model.IntervalAnchorMode
import com.habital.app.domain.model.PausePeriod
import com.habital.app.domain.model.QuotaWindowMode
import com.habital.app.domain.model.ScheduleRule
import com.habital.app.domain.model.ScheduleType
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.min

object ScheduleEvaluator {

    fun logicalDate(instant: Instant, zoneId: ZoneId): LocalDate =
        instant.atZone(zoneId).toLocalDate()

    /**
     * Hard 00:00 local midnight cutoff: only today's date may be toggled.
     * Past dates are strictly read-only.
     */
    fun canToggle(date: LocalDate, today: LocalDate): Boolean = date == today

    fun isPausedOn(date: LocalDate, habitId: String, pauses: List<PausePeriod>): Boolean {
        return pauses.any { pause ->
            val appliesToHabit = pause.habitId == null || pause.habitId == habitId
            val afterStart = !date.isBefore(pause.startDate)
            val beforeEnd = pause.endDate == null || !date.isAfter(pause.endDate)
            appliesToHabit && afterStart && beforeEnd
        }
    }

    fun activeRuleOn(date: LocalDate, rules: List<ScheduleRule>): ScheduleRule? {
        return rules
            .filter { !it.effectiveFromDate.isAfter(date) }
            .maxWithOrNull(compareBy<ScheduleRule> { it.effectiveFromDate }.thenBy { it.version })
    }

    fun clampedMonthlyDay(anchorDay: Int, yearMonth: YearMonth): Int =
        min(anchorDay.coerceIn(1, 31), yearMonth.lengthOfMonth())

    fun isScheduledOn(
        date: LocalDate,
        habitId: String,
        rules: List<ScheduleRule>,
        completionDates: Set<LocalDate>,
        pauses: List<PausePeriod>
    ): Boolean {
        if (isPausedOn(date, habitId, pauses)) return false
        val rule = activeRuleOn(date, rules) ?: return false
        return isScheduledUnderRule(date, rule, completionDates)
    }

    fun isScheduledUnderRule(
        date: LocalDate,
        rule: ScheduleRule,
        completionDates: Set<LocalDate>
    ): Boolean {
        if (date.isBefore(rule.effectiveFromDate)) return false
        return when (rule.type) {
            ScheduleType.DAILY -> true
            ScheduleType.EVERY_N_DAYS -> {
                val interval = (rule.intervalDays ?: 1).coerceAtLeast(1).toLong()
                when (rule.intervalAnchorMode) {
                    IntervalAnchorMode.FIXED -> {
                        val daysSinceAnchor = ChronoUnit.DAYS.between(rule.anchorDate, date)
                        daysSinceAnchor >= 0L && daysSinceAnchor % interval == 0L
                    }
                    IntervalAnchorMode.FLOATING -> {
                        if (date in completionDates) {
                            true
                        } else {
                            val lastBefore = completionDates
                                .filter { it.isBefore(date) }
                                .maxOrNull()
                            val dueDate = lastBefore?.plusDays(interval) ?: rule.effectiveFromDate
                            date == dueDate
                        }
                    }
                }
            }
            ScheduleType.MONTHLY_DAY -> {
                val anchorDay = (rule.monthlyAnchorDay ?: rule.anchorDate.dayOfMonth).coerceIn(1, 31)
                date.dayOfMonth == clampedMonthlyDay(anchorDay, YearMonth.from(date))
            }
            ScheduleType.WEEKLY_QUOTA, ScheduleType.MONTHLY_QUOTA -> true
        }
    }

    fun evaluate(
        today: LocalDate,
        habitId: String,
        rules: List<ScheduleRule>,
        completionDates: Set<LocalDate>,
        pauses: List<PausePeriod>
    ): DueStatus {
        val activeRule = activeRuleOn(today, rules)
            ?: return DueStatus(
                isDue = false,
                isCompletedToday = today in completionDates,
                missedCount = 0,
                nextDueDate = null,
                activeRule = null,
                isPaused = isPausedOn(today, habitId, pauses)
            )

        val isCompletedToday = today in completionDates
        val isPaused = isPausedOn(today, habitId, pauses)
        val missedCount = computeMissedCount(today, habitId, rules, activeRule, completionDates, pauses)

        return when (activeRule.type) {
            ScheduleType.DAILY -> {
                val nextDue = if (isCompletedToday || isPaused) {
                    nextNonPausedDate(today.plusDays(1), habitId, rules, completionDates, pauses)
                } else {
                    today
                }
                DueStatus(
                    isDue = !isPaused,
                    isCompletedToday = isCompletedToday,
                    missedCount = missedCount,
                    nextDueDate = nextDue,
                    activeRule = activeRule,
                    isPaused = isPaused
                )
            }

            ScheduleType.EVERY_N_DAYS -> {
                val interval = (activeRule.intervalDays ?: 1).coerceAtLeast(1).toLong()
                when (activeRule.intervalAnchorMode) {
                    IntervalAnchorMode.FLOATING -> {
                        val lastBeforeToday = completionDates
                            .filter { it.isBefore(today) }
                            .maxOrNull()
                        val rawDue = lastBeforeToday?.plusDays(interval) ?: activeRule.effectiveFromDate
                        val isDueToday = !isPaused && (isCompletedToday || !today.isBefore(rawDue))
                        val nextDue = when {
                            isCompletedToday -> today.plusDays(interval)
                            isDueToday -> today
                            else -> rawDue
                        }
                        val isEarlyEligible = !isPaused &&
                            !isCompletedToday &&
                            !isDueToday &&
                            interval >= 2L &&
                            nextDue == today.plusDays(1)
                        DueStatus(
                            isDue = isDueToday,
                            isCompletedToday = isCompletedToday,
                            missedCount = missedCount,
                            nextDueDate = nextDue,
                            activeRule = activeRule,
                            isPaused = isPaused,
                            isEarlyEligible = isEarlyEligible
                        )
                    }

                    IntervalAnchorMode.FIXED -> {
                        val daysSinceAnchor = ChronoUnit.DAYS.between(activeRule.anchorDate, today)
                        val scheduledToday = daysSinceAnchor >= 0L && daysSinceAnchor % interval == 0L
                        val yesterday = today.minusDays(1)
                        val daysSinceAnchorYesterday = ChronoUnit.DAYS.between(activeRule.anchorDate, yesterday)
                        val fulfilledEarlyYesterday = interval >= 2L &&
                            yesterday in completionDates &&
                            (daysSinceAnchorYesterday < 0L || daysSinceAnchorYesterday % interval != 0L)
                        val isDueToday = !isPaused && scheduledToday && (!fulfilledEarlyYesterday || isCompletedToday)
                        val nextDue = if (isDueToday && !isCompletedToday) {
                            today
                        } else {
                            findNextFixedDueDate(today.plusDays(1), activeRule.anchorDate, interval, habitId, pauses)
                        }
                        val isEarlyEligible = !isPaused &&
                            !isCompletedToday &&
                            !isDueToday &&
                            interval >= 2L &&
                            nextDue == today.plusDays(1)
                        DueStatus(
                            isDue = isDueToday,
                            isCompletedToday = isCompletedToday,
                            missedCount = missedCount,
                            nextDueDate = nextDue,
                            activeRule = activeRule,
                            isPaused = isPaused,
                            isEarlyEligible = isEarlyEligible
                        )
                    }
                }
            }

            ScheduleType.MONTHLY_DAY -> {
                val anchorDay = (activeRule.monthlyAnchorDay ?: activeRule.anchorDate.dayOfMonth).coerceIn(1, 31)
                val scheduledToday = today.dayOfMonth == clampedMonthlyDay(anchorDay, YearMonth.from(today))
                val isDueToday = !isPaused && scheduledToday
                val nextDue = if (isDueToday && !isCompletedToday) {
                    today
                } else {
                    findNextMonthlyDueDate(today.plusDays(1), anchorDay, habitId, pauses)
                }
                DueStatus(
                    isDue = isDueToday,
                    isCompletedToday = isCompletedToday,
                    missedCount = missedCount,
                    nextDueDate = nextDue,
                    activeRule = activeRule,
                    isPaused = isPaused
                )
            }

            ScheduleType.WEEKLY_QUOTA -> {
                val target = (activeRule.quotaTarget ?: 1).coerceAtLeast(1)
                val windowStart = when (activeRule.quotaWindowMode) {
                    QuotaWindowMode.CALENDAR -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    QuotaWindowMode.ROLLING -> today.minusDays(6)
                }
                val progress = completionDates.count { !it.isBefore(windowStart) && !it.isAfter(today) }
                val isDueToday = !isPaused && (isCompletedToday || progress < target)
                val nextDue = when {
                    !isPaused && progress < target -> today
                    activeRule.quotaWindowMode == QuotaWindowMode.CALENDAR ->
                        today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks(1)
                    else -> {
                        val oldestInWindow = completionDates
                            .filter { !it.isBefore(windowStart) && !it.isAfter(today) }
                            .minOrNull()
                        oldestInWindow?.plusDays(7) ?: today.plusDays(1)
                    }
                }
                DueStatus(
                    isDue = isDueToday,
                    isCompletedToday = isCompletedToday,
                    missedCount = missedCount,
                    nextDueDate = nextDue,
                    quotaProgress = progress,
                    quotaTarget = target,
                    activeRule = activeRule,
                    isPaused = isPaused
                )
            }

            ScheduleType.MONTHLY_QUOTA -> {
                val target = (activeRule.quotaTarget ?: 1).coerceAtLeast(1)
                val monthStart = today.withDayOfMonth(1)
                val progress = completionDates.count { !it.isBefore(monthStart) && !it.isAfter(today) }
                val isDueToday = !isPaused && (isCompletedToday || progress < target)
                val nextDue = if (!isPaused && progress < target) {
                    today
                } else {
                    YearMonth.from(today).plusMonths(1).atDay(1)
                }
                DueStatus(
                    isDue = isDueToday,
                    isCompletedToday = isCompletedToday,
                    missedCount = missedCount,
                    nextDueDate = nextDue,
                    quotaProgress = progress,
                    quotaTarget = target,
                    activeRule = activeRule,
                    isPaused = isPaused
                )
            }
        }
    }

    private fun computeMissedCount(
        today: LocalDate,
        habitId: String,
        rules: List<ScheduleRule>,
        activeRule: ScheduleRule,
        completionDates: Set<LocalDate>,
        pauses: List<PausePeriod>
    ): Int {
        val lastBeforeToday = completionDates
            .filter { it.isBefore(today) }
            .maxOrNull()

        return when (activeRule.type) {
            ScheduleType.DAILY -> {
                val start = maxDate(
                    activeRule.effectiveFromDate,
                    lastBeforeToday?.plusDays(1) ?: activeRule.effectiveFromDate
                )
                countNonPausedDates(start, today.minusDays(1), habitId, pauses) { date ->
                    date !in completionDates
                }
            }

            ScheduleType.EVERY_N_DAYS -> {
                val interval = (activeRule.intervalDays ?: 1).coerceAtLeast(1).toLong()
                when (activeRule.intervalAnchorMode) {
                    IntervalAnchorMode.FLOATING -> {
                        val expectedDue = lastBeforeToday?.plusDays(interval) ?: activeRule.effectiveFromDate
                        if (!today.isAfter(expectedDue)) {
                            0
                        } else {
                            countNonPausedDates(expectedDue, today.minusDays(1), habitId, pauses) { true }
                        }
                    }

                    IntervalAnchorMode.FIXED -> {
                        val start = maxDate(
                            activeRule.effectiveFromDate,
                            lastBeforeToday?.plusDays(1) ?: activeRule.effectiveFromDate
                        )
                        countNonPausedDates(start, today.minusDays(1), habitId, pauses) { date ->
                            val diff = ChronoUnit.DAYS.between(activeRule.anchorDate, date)
                            val isScheduled = diff >= 0L && diff % interval == 0L
                            val prev = date.minusDays(1)
                            val prevDiff = ChronoUnit.DAYS.between(activeRule.anchorDate, prev)
                            val fulfilledEarly = interval >= 2L &&
                                prev in completionDates &&
                                (prevDiff < 0L || prevDiff % interval != 0L)
                            isScheduled && date !in completionDates && !fulfilledEarly
                        }
                    }
                }
            }

            ScheduleType.MONTHLY_DAY -> {
                val anchorDay = (activeRule.monthlyAnchorDay ?: activeRule.anchorDate.dayOfMonth).coerceIn(1, 31)
                val start = maxDate(
                    activeRule.effectiveFromDate,
                    lastBeforeToday?.plusDays(1) ?: activeRule.effectiveFromDate
                )
                countNonPausedDates(start, today.minusDays(1), habitId, pauses) { date ->
                    date.dayOfMonth == clampedMonthlyDay(anchorDay, YearMonth.from(date)) &&
                        date !in completionDates
                }
            }

            ScheduleType.WEEKLY_QUOTA -> {
                val target = (activeRule.quotaTarget ?: 1).coerceAtLeast(1)
                when (activeRule.quotaWindowMode) {
                    QuotaWindowMode.CALENDAR -> {
                        val currentWeekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                        var weekStart = activeRule.effectiveFromDate
                            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                        var missed = 0
                        while (weekStart.isBefore(currentWeekStart)) {
                            val weekEnd = weekStart.plusDays(6)
                            val activeDays = countNonPausedDates(
                                maxDate(weekStart, activeRule.effectiveFromDate),
                                weekEnd,
                                habitId,
                                pauses
                            ) { true }
                            if (activeDays > 0) {
                                val done = completionDates.count {
                                    !it.isBefore(weekStart) && !it.isAfter(weekEnd)
                                }
                                if (done < target) {
                                    missed += (target - done)
                                } else {
                                    missed = 0
                                }
                            }
                            weekStart = weekStart.plusWeeks(1)
                        }
                        missed
                    }

                    QuotaWindowMode.ROLLING -> {
                        val reference = maxDate(
                            activeRule.effectiveFromDate,
                            lastBeforeToday ?: activeRule.effectiveFromDate
                        )
                        val overdueStart = reference.plusDays(7)
                        if (today.isBefore(overdueStart)) {
                            0
                        } else {
                            countNonPausedDates(overdueStart, today.minusDays(1), habitId, pauses) { true }
                        }
                    }
                }
            }

            ScheduleType.MONTHLY_QUOTA -> {
                val target = (activeRule.quotaTarget ?: 1).coerceAtLeast(1)
                val currentMonth = YearMonth.from(today)
                var month = YearMonth.from(activeRule.effectiveFromDate)
                var missed = 0
                while (month.isBefore(currentMonth)) {
                    val start = maxDate(month.atDay(1), activeRule.effectiveFromDate)
                    val end = month.atEndOfMonth()
                    val activeDays = countNonPausedDates(start, end, habitId, pauses) { true }
                    if (activeDays > 0) {
                        val done = completionDates.count {
                            !it.isBefore(month.atDay(1)) && !it.isAfter(end)
                        }
                        if (done < target) {
                            missed += (target - done)
                        } else {
                            missed = 0
                        }
                    }
                    month = month.plusMonths(1)
                }
                missed
            }
        }
    }

    private fun countNonPausedDates(
        startInclusive: LocalDate,
        endInclusive: LocalDate,
        habitId: String,
        pauses: List<PausePeriod>,
        predicate: (LocalDate) -> Boolean
    ): Int {
        if (startInclusive.isAfter(endInclusive)) return 0
        var count = 0
        var cursor = startInclusive
        while (!cursor.isAfter(endInclusive)) {
            if (!isPausedOn(cursor, habitId, pauses) && predicate(cursor)) {
                count++
            }
            cursor = cursor.plusDays(1)
        }
        return count
    }

    private fun nextNonPausedDate(
        startInclusive: LocalDate,
        habitId: String,
        rules: List<ScheduleRule>,
        completionDates: Set<LocalDate>,
        pauses: List<PausePeriod>
    ): LocalDate? {
        var cursor = startInclusive
        repeat(400) {
            if (isScheduledOn(cursor, habitId, rules, completionDates, pauses)) {
                return cursor
            }
            cursor = cursor.plusDays(1)
        }
        return null
    }

    private fun findNextFixedDueDate(
        startInclusive: LocalDate,
        anchorDate: LocalDate,
        interval: Long,
        habitId: String,
        pauses: List<PausePeriod>
    ): LocalDate? {
        var cursor = startInclusive
        repeat(1000) {
            val diff = ChronoUnit.DAYS.between(anchorDate, cursor)
            if (diff >= 0L && diff % interval == 0L && !isPausedOn(cursor, habitId, pauses)) {
                return cursor
            }
            cursor = cursor.plusDays(1)
        }
        return null
    }

    private fun findNextMonthlyDueDate(
        startInclusive: LocalDate,
        anchorDay: Int,
        habitId: String,
        pauses: List<PausePeriod>
    ): LocalDate? {
        var month = YearMonth.from(startInclusive)
        repeat(24) {
            val candidate = month.atDay(clampedMonthlyDay(anchorDay, month))
            if (!candidate.isBefore(startInclusive) && !isPausedOn(candidate, habitId, pauses)) {
                return candidate
            }
            month = month.plusMonths(1)
        }
        return null
    }

    private fun maxDate(a: LocalDate, b: LocalDate): LocalDate = if (a.isAfter(b)) a else b
}
