package com.habital.app.domain.campaign

import com.habital.app.domain.model.HabitCategory
import com.habital.app.domain.model.HabitKind
import com.habital.app.domain.model.ScheduleRule
import com.habital.app.domain.model.ScheduleType
import kotlin.math.max
import kotlin.math.min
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
    const val EARLY_COMPLETION_MULTIPLIER: Double = 0.85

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

    fun calculate(
        rule: ScheduleRule,
        missedCount: Int,
        category: HabitCategory = HabitCategory.GENERAL,
        equipmentMultiplier: Double = 1.0,
        habitKind: HabitKind = HabitKind.BOOLEAN,
        targetValue: Double = 1.0,
        recordedValue: Double = 1.0,
        cleanStreakDay: Int = 0,
        badHabitMaxDamage: Int = 10,
        isRelapse: Boolean = false,
        isEarlyCompletion: Boolean = false,
        isBossSealed: Boolean = false
    ): DamageResult {
        if (isBossSealed) {
            return DamageResult(baseDamage = 0.0, penaltyMultiplier = 0.0, damageDealt = 0)
        }

        val safeCategoryMultiplier = category.damageMultiplier.coerceAtLeast(0.1)
        val safeEquipmentMultiplier = equipmentMultiplier.coerceAtLeast(0.1)
        val earlyMultiplier = if (isEarlyCompletion) EARLY_COMPLETION_MULTIPLIER else 1.0

        return when (habitKind) {
            HabitKind.BAD_HABIT -> {
                if (isRelapse) {
                    DamageResult(baseDamage = 0.0, penaltyMultiplier = 1.0, damageDealt = 0)
                } else {
                    val base = min(badHabitMaxDamage.coerceAtLeast(1), cleanStreakDay.coerceAtLeast(1)).toDouble()
                    val dealt = max(1, (base * earlyMultiplier * safeCategoryMultiplier * safeEquipmentMultiplier).roundToInt())
                    DamageResult(baseDamage = base, penaltyMultiplier = earlyMultiplier, damageDealt = dealt)
                }
            }

            HabitKind.NUMERIC -> {
                val base = rawDamage(rule)
                val multiplier = penaltyMultiplier(missedCount) * earlyMultiplier
                val ratio = if (targetValue > 0.0) (recordedValue / targetValue).coerceIn(0.0, 1.25) else 1.0
                val dealt = if (ratio <= 0.0) {
                    0
                } else {
                    max(1, (base * multiplier * ratio * safeCategoryMultiplier * safeEquipmentMultiplier).roundToInt())
                }
                DamageResult(baseDamage = base, penaltyMultiplier = multiplier, damageDealt = dealt)
            }

            HabitKind.BOOLEAN -> {
                val base = rawDamage(rule)
                val multiplier = penaltyMultiplier(missedCount) * earlyMultiplier
                val dealt = max(1, (base * multiplier * safeCategoryMultiplier * safeEquipmentMultiplier).roundToInt())
                DamageResult(baseDamage = base, penaltyMultiplier = multiplier, damageDealt = dealt)
            }
        }
    }
}
