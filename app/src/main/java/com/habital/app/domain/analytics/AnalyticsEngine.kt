package com.habital.app.domain.analytics

import com.habital.app.domain.model.CompletionEvent
import com.habital.app.domain.model.Habit
import com.habital.app.domain.model.HabitDamageStat
import com.habital.app.domain.model.PausePeriod
import com.habital.app.domain.model.ScheduleRule
import com.habital.app.domain.scheduling.ScheduleEvaluator
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.max

data class HeatmapCell(
    val date: LocalDate,
    val weekIndex: Int,
    val dayOfWeekIndex: Int,
    val completed: Int,
    val scheduled: Int,
    val intensity: Int
)

data class TimeWindow(
    val startHour: Int,
    val endHourExclusive: Int,
    val averageValue: Double
)

data class TimeOfDayCurve(
    val rawCounts: List<Int>,
    val smoothedValues: List<Double>,
    val strongestWindow: TimeWindow?,
    val weakestActiveWindow: TimeWindow?
)

data class DayOfWeekStat(
    val dayOfWeek: DayOfWeek,
    val completedCount: Int,
    val scheduledCount: Int,
    val completionRatePercent: Double
)

data class DayOfWeekBreakdown(
    val stats: List<DayOfWeekStat>,
    val strongestDay: DayOfWeek?,
    val weakestDay: DayOfWeek?
)

object AnalyticsEngine {
    const val DEFAULT_HEATMAP_WEEKS: Int = 53

    fun buildHeatmap(
        endDate: LocalDate,
        weeks: Int = DEFAULT_HEATMAP_WEEKS,
        habits: List<Habit>,
        rulesByHabit: Map<String, List<ScheduleRule>>,
        completionsByHabit: Map<String, Set<LocalDate>>,
        pauses: List<PausePeriod>
    ): List<HeatmapCell> {
        val safeWeeks = weeks.coerceAtLeast(1)
        val endWeekMonday = endDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val startDate = endWeekMonday.minusWeeks((safeWeeks - 1).toLong())
        val cells = ArrayList<HeatmapCell>(safeWeeks * 7)

        var cursor = startDate
        while (!cursor.isAfter(endDate)) {
            var scheduled = 0
            var completed = 0
            for (habit in habits) {
                if (cursor.isBefore(habit.createdAtDate)) continue
                val rules = rulesByHabit[habit.id].orEmpty()
                val completions = completionsByHabit[habit.id].orEmpty()
                val isScheduled = ScheduleEvaluator.isScheduledOn(cursor, habit.id, rules, completions, pauses)
                if (isScheduled) {
                    scheduled++
                    if (cursor in completions) {
                        completed++
                    }
                }
            }

            val weekIndex = (ChronoUnit.DAYS.between(startDate, cursor) / 7L).toInt()
            val dayOfWeekIndex = cursor.dayOfWeek.value - 1 // 0 = Mon .. 6 = Sun
            val intensity = quantizeIntensity(completed, scheduled)

            cells.add(
                HeatmapCell(
                    date = cursor,
                    weekIndex = weekIndex,
                    dayOfWeekIndex = dayOfWeekIndex,
                    completed = completed,
                    scheduled = scheduled,
                    intensity = intensity
                )
            )
            cursor = cursor.plusDays(1)
        }

        return cells
    }

    fun quantizeIntensity(completed: Int, scheduled: Int): Int {
        if (scheduled <= 0 || completed <= 0) return 0
        val rate = completed.toDouble() / max(1, scheduled).toDouble()
        return when {
            rate < 0.35 -> 1
            rate < 0.70 -> 2
            rate < 1.0 -> 3
            else -> 4
        }
    }

    fun buildTimeOfDayCurve(events: List<CompletionEvent>): TimeOfDayCurve {
        val raw = IntArray(24)
        for (event in events) {
            val offset = ZoneOffset.ofTotalSeconds(event.utcOffsetMinutes * 60)
            val hour = Instant.ofEpochMilli(event.completedAtEpochMs)
                .atOffset(offset)
                .hour
            raw[hour]++
        }

        val smoothed = List(24) { h ->
            val prev = raw[(h + 23) % 24]
            val curr = raw[h]
            val next = raw[(h + 1) % 24]
            0.25 * prev + 0.5 * curr + 0.25 * next
        }

        if (events.isEmpty()) {
            return TimeOfDayCurve(
                rawCounts = raw.toList(),
                smoothedValues = smoothed,
                strongestWindow = null,
                weakestActiveWindow = null
            )
        }

        var strongest: TimeWindow? = null
        var weakestActive: TimeWindow? = null

        for (startHour in 0 until 24) {
            val h1 = (startHour + 1) % 24
            val h2 = (startHour + 2) % 24
            val rawSum = raw[startHour] + raw[h1] + raw[h2]
            val avg = (smoothed[startHour] + smoothed[h1] + smoothed[h2]) / 3.0
            val window = TimeWindow(
                startHour = startHour,
                endHourExclusive = (startHour + 3) % 24,
                averageValue = avg
            )

            if (strongest == null || window.averageValue > strongest.averageValue) {
                strongest = window
            }
            if (rawSum > 0 && (weakestActive == null || window.averageValue < weakestActive.averageValue)) {
                weakestActive = window
            }
        }

        return TimeOfDayCurve(
            rawCounts = raw.toList(),
            smoothedValues = smoothed,
            strongestWindow = strongest,
            weakestActiveWindow = weakestActive
        )
    }

    fun buildDayOfWeekBreakdown(
        startDate: LocalDate,
        endDate: LocalDate,
        habits: List<Habit>,
        rulesByHabit: Map<String, List<ScheduleRule>>,
        completionsByHabit: Map<String, Set<LocalDate>>,
        pauses: List<PausePeriod>
    ): DayOfWeekBreakdown {
        val scheduledCounts = IntArray(7)
        val completedCounts = IntArray(7)

        if (!startDate.isAfter(endDate)) {
            var cursor = startDate
            while (!cursor.isAfter(endDate)) {
                val dowIndex = cursor.dayOfWeek.value - 1
                for (habit in habits) {
                    if (cursor.isBefore(habit.createdAtDate)) continue
                    val rules = rulesByHabit[habit.id].orEmpty()
                    val completions = completionsByHabit[habit.id].orEmpty()
                    if (ScheduleEvaluator.isScheduledOn(cursor, habit.id, rules, completions, pauses)) {
                        scheduledCounts[dowIndex]++
                        if (cursor in completions) {
                            completedCounts[dowIndex]++
                        }
                    }
                }
                cursor = cursor.plusDays(1)
            }
        }

        val stats = DayOfWeek.entries.mapIndexed { index, dow ->
            val scheduled = scheduledCounts[index]
            val completed = completedCounts[index]
            val ratePercent = if (scheduled == 0) {
                0.0
            } else {
                ((completed.toDouble() / scheduled.toDouble()) * 100.0).coerceIn(0.0, 100.0)
            }
            DayOfWeekStat(
                dayOfWeek = dow,
                completedCount = completed,
                scheduledCount = scheduled,
                completionRatePercent = ratePercent
            )
        }

        val activeStats = stats.filter { it.scheduledCount > 0 }
        val strongest = activeStats.maxByOrNull { it.completionRatePercent }?.dayOfWeek
        val weakest = activeStats.minByOrNull { it.completionRatePercent }?.dayOfWeek

        return DayOfWeekBreakdown(
            stats = stats,
            strongestDay = strongest,
            weakestDay = weakest
        )
    }

    fun buildHabitDamageTotals(
        habits: List<Habit>,
        events: List<CompletionEvent>
    ): List<HabitDamageStat> {
        val eventsByHabit = events.groupBy { it.habitId }
        return habits
            .map { habit ->
                val habitEvents = eventsByHabit[habit.id].orEmpty()
                HabitDamageStat(
                    habitId = habit.id,
                    title = habit.title,
                    category = habit.category,
                    colorHex = habit.categoryColorHex,
                    totalDamage = habitEvents.sumOf { it.damageDealt },
                    eventCount = habitEvents.size
                )
            }
            .sortedWith(compareByDescending<HabitDamageStat> { it.totalDamage }.thenBy { it.title })
    }
}
