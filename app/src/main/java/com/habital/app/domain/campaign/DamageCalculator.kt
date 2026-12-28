package com.habital.app.domain.campaign

import com.habital.app.domain.model.ScheduleRule
import com.habital.app.domain.model.ScheduleType
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

data class DamageResult(
    val baseDamage: Double,
    val penaltyMultiplier: Double,
    val damageDealt: Int
)

object DamageCalculator {
    const val BASE_DAMAGE: Double = 10.0
    const val EXPONENT: Double = 0.75
    const val MIN_PENALTY_MULTIPLIER: Double = 0.50
    const val MISS_PENALTY_STEP: Double = 0.15

    fun effectiveIntervalDays(rule: ScheduleRule): Double = when (rule.type) {
        ScheduleType.DAILY -> 1.0
        ScheduleType.EVERY_N_DAYS -> (rule.intervalDays ?: 1).coerceAtLeast(1).toDouble()
        ScheduleType.MONTHLY_DAY -> 30.0
        ScheduleType.WEEKLY_QUOTA -> 7.0 / (rule.quotaTarget ?: 1).coerceAtLeast(1).toDouble()
        ScheduleType.MONTHLY_QUOTA -> 30.0 / (rule.quotaTarget ?: 1).coerceAtLeast(1).toDouble()
    }

    fun rawDamage(effectiveIntervalDays: Double): Double =
        BASE_DAMAGE * effectiveIntervalDays.coerceAtLeast(0.1).pow(EXPONENT)

    fun rawDamage(rule: ScheduleRule): Double =
        rawDamage(effectiveIntervalDays(rule))

    fun penaltyMultiplier(missedCount: Int): Double =
        max(MIN_PENALTY_MULTIPLIER, 1.0 - MISS_PENALTY_STEP * missedCount.coerceAtLeast(0))

    fun calculate(rule: ScheduleRule, missedCount: Int): DamageResult {
        val base = rawDamage(rule)
        val multiplier = penaltyMultiplier(missedCount)
        val dealt = max(1, (base * multiplier).roundToInt())
        return DamageResult(
            baseDamage = base,
            penaltyMultiplier = multiplier,
            damageDealt = dealt
        )
    }
}
