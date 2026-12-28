package com.habital.app

import com.habital.app.domain.campaign.DamageCalculator
import com.habital.app.domain.model.QuotaWindowMode
import com.habital.app.domain.model.ScheduleRule
import com.habital.app.domain.model.ScheduleType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class DamageCalculatorTest {

    private val anchor = LocalDate.of(2026, 12, 1)

    private fun rule(
        type: ScheduleType,
        intervalDays: Int? = null,
        quotaTarget: Int? = null
    ) = ScheduleRule(
        id = "r-${type.name}",
        habitId = "h-1",
        effectiveFromDate = anchor,
        type = type,
        intervalDays = intervalDays,
        anchorDate = anchor,
        quotaTarget = quotaTarget,
        quotaWindowMode = QuotaWindowMode.CALENDAR
    )

    @Test
    fun sublinearScaling_matchesDesignSpotChecks() {
        val daily = DamageCalculator.rawDamage(rule(ScheduleType.DAILY))
        assertEquals(10.0, daily, 0.01)

        val threePerWeek = DamageCalculator.rawDamage(rule(ScheduleType.WEEKLY_QUOTA, quotaTarget = 3))
        assertEquals(18.9, threePerWeek, 0.1)

        val fiveDay = DamageCalculator.rawDamage(rule(ScheduleType.EVERY_N_DAYS, intervalDays = 5))
        assertEquals(33.4, fiveDay, 0.1)

        val twentyDay = DamageCalculator.rawDamage(rule(ScheduleType.EVERY_N_DAYS, intervalDays = 20))
        assertEquals(94.6, twentyDay, 0.1)

        val thirtyDay = DamageCalculator.rawDamage(rule(ScheduleType.MONTHLY_DAY))
        assertEquals(128.2, thirtyDay, 0.1)
    }

    @Test
    fun penaltyMultiplier_stepsDownToFloorOfZeroPointFive() {
        assertEquals(1.00, DamageCalculator.penaltyMultiplier(0), 1e-6)
        assertEquals(0.85, DamageCalculator.penaltyMultiplier(1), 1e-6)
        assertEquals(0.70, DamageCalculator.penaltyMultiplier(2), 1e-6)
        assertEquals(0.55, DamageCalculator.penaltyMultiplier(3), 1e-6)
        assertEquals(0.50, DamageCalculator.penaltyMultiplier(4), 1e-6)
        assertEquals(0.50, DamageCalculator.penaltyMultiplier(20), 1e-6)
        assertEquals(1.00, DamageCalculator.penaltyMultiplier(-2), 1e-6)
    }

    @Test
    fun calculate_appliesPenaltyAndRecoversOnZeroMisses() {
        val dailyRule = rule(ScheduleType.DAILY)

        val onTime = DamageCalculator.calculate(dailyRule, missedCount = 0)
        assertEquals(1.0, onTime.penaltyMultiplier, 1e-6)
        assertEquals(10, onTime.damageDealt)

        val oneMiss = DamageCalculator.calculate(dailyRule, missedCount = 1)
        assertEquals(0.85, oneMiss.penaltyMultiplier, 1e-6)
        assertEquals(9, oneMiss.damageDealt)

        val fourMisses = DamageCalculator.calculate(dailyRule, missedCount = 4)
        assertEquals(0.50, fourMisses.penaltyMultiplier, 1e-6)
        assertEquals(5, fourMisses.damageDealt)

        // Recovery after completion resets missedCount to 0 -> full damage again
        val recovered = DamageCalculator.calculate(dailyRule, missedCount = 0)
        assertEquals(1.0, recovered.penaltyMultiplier, 1e-6)
        assertEquals(10, recovered.damageDealt)
    }

    @Test
    fun effectiveIntervalDays_handlesMonthlyQuota() {
        val sixPerMonth = rule(ScheduleType.MONTHLY_QUOTA, quotaTarget = 6)
        assertEquals(5.0, DamageCalculator.effectiveIntervalDays(sixPerMonth), 1e-6)
        assertEquals(33.4, DamageCalculator.rawDamage(sixPerMonth), 0.1)
    }
}
