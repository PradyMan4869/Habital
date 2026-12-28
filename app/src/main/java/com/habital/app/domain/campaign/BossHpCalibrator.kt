package com.habital.app.domain.campaign

import com.habital.app.domain.model.Habit
import com.habital.app.domain.model.IntervalAnchorMode
import com.habital.app.domain.model.PausePeriod
import com.habital.app.domain.model.ScheduleRule
import com.habital.app.domain.model.ScheduleType
import com.habital.app.domain.scheduling.ScheduleEvaluator
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.roundToInt

object BossHpCalibrator {
    const val REALISTIC_COMPLETION_FACTOR: Double = 0.85
    const val MINIMUM_REMAINING_HP: Int = 50

    fun calibrate(
        damageDealtTotal: Int,
        today: LocalDate,
        endDate: LocalDate,
        habits: List<Habit>,
        rulesByHabit: Map<String, List<ScheduleRule>>,
        completionsByHabit: Map<String, Set<LocalDate>>,
        pauses: List<PausePeriod>
    ): Int {
        val lockedDamage = damageDealtTotal.coerceAtLeast(0)
        val start = today.plusDays(1)
        if (start.isAfter(endDate)) {
            return lockedDamage + MINIMUM_REMAINING_HP
        }

        val activeHabits = habits.filter { !it.isArchived }
        var expectedRawSum = 0.0

        for (habit in activeHabits) {
            val rules = rulesByHabit[habit.id].orEmpty()
            if (rules.isEmpty()) continue
            val completions = completionsByHabit[habit.id].orEmpty()
            var lastFloatingDate = completions.maxOrNull()

            var date = start
            while (!date.isAfter(endDate)) {
                if (!ScheduleEvaluator.isPausedOn(date, habit.id, pauses)) {
                    val rule = ScheduleEvaluator.activeRuleOn(date, rules)
                    if (rule != null) {
                        val damage = DamageCalculator.rawDamage(rule)
                        when (rule.type) {
                            ScheduleType.DAILY -> {
                                expectedRawSum += damage
                            }

                            ScheduleType.EVERY_N_DAYS -> {
                                val interval = (rule.intervalDays ?: 1).coerceAtLeast(1).toLong()
                                when (rule.intervalAnchorMode) {
                                    IntervalAnchorMode.FIXED -> {
                                        val diff = ChronoUnit.DAYS.between(rule.anchorDate, date)
                                        if (diff >= 0L && diff % interval == 0L) {
                                            expectedRawSum += damage
                                        }
                                    }

                                    IntervalAnchorMode.FLOATING -> {
                                        val expectedDue = lastFloatingDate?.plusDays(interval)
                                            ?: rule.effectiveFromDate
                                        if (!date.isBefore(expectedDue)) {
                                            expectedRawSum += damage
                                            lastFloatingDate = date
                                        }
                                    }
                                }
                            }

                            ScheduleType.MONTHLY_DAY -> {
                                val anchorDay = (rule.monthlyAnchorDay ?: rule.anchorDate.dayOfMonth)
                                    .coerceIn(1, 31)
                                if (date.dayOfMonth == ScheduleEvaluator.clampedMonthlyDay(anchorDay, YearMonth.from(date))) {
                                    expectedRawSum += damage
                                }
                            }

                            ScheduleType.WEEKLY_QUOTA -> {
                                val target = (rule.quotaTarget ?: 1).coerceAtLeast(1).toDouble()
                                expectedRawSum += damage * (target / 7.0)
                            }

                            ScheduleType.MONTHLY_QUOTA -> {
                                val target = (rule.quotaTarget ?: 1).coerceAtLeast(1).toDouble()
                                val monthLength = YearMonth.from(date).lengthOfMonth().toDouble()
                                expectedRawSum += damage * (target / monthLength)
                            }
                        }
                    }
                }
                date = date.plusDays(1)
            }
        }

        val expectedRemaining = (expectedRawSum * REALISTIC_COMPLETION_FACTOR).roundToInt()
        return max(lockedDamage + MINIMUM_REMAINING_HP, lockedDamage + expectedRemaining)
    }
}
