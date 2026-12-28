package com.habital.app

import com.habital.app.domain.campaign.BossHpCalibrator
import com.habital.app.domain.campaign.CampaignSelector
import com.habital.app.domain.model.CampaignBoss
import com.habital.app.domain.model.CampaignDefinition
import com.habital.app.domain.model.Habit
import com.habital.app.domain.model.IntervalAnchorMode
import com.habital.app.domain.model.PausePeriod
import com.habital.app.domain.model.ScheduleRule
import com.habital.app.domain.model.ScheduleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BossHpCalibratorTest {

    private fun habit(id: String, created: LocalDate, archived: Boolean = false) = Habit(
        id = id,
        title = "Habit $id",
        createdAtDate = created,
        isArchived = archived
    )

    private fun dailyRule(habitId: String, effectiveFrom: LocalDate) = ScheduleRule(
        id = "r-$habitId",
        habitId = habitId,
        effectiveFromDate = effectiveFrom,
        type = ScheduleType.DAILY,
        anchorDate = effectiveFrom
    )

    @Test
    fun campaignSelector_picksWinterPrologueInLateDecAndAnnualOnJan1() {
        assertEquals(
            "winter_prologue_2026",
            CampaignSelector.selectCampaignId(LocalDate.of(2026, 12, 21))
        )
        assertEquals(
            "winter_prologue_2026",
            CampaignSelector.selectCampaignId(LocalDate.of(2026, 12, 27))
        )
        assertEquals(
            "winter_prologue_2026",
            CampaignSelector.selectCampaignId(LocalDate.of(2026, 12, 31))
        )
        assertEquals(
            "expedition_2027",
            CampaignSelector.selectCampaignId(LocalDate.of(2027, 1, 1))
        )
        assertEquals(
            "expedition_2027",
            CampaignSelector.selectCampaignId(LocalDate.of(2027, 12, 20))
        )

        val prologue = CampaignDefinition(
            campaignId = "winter_prologue_2026",
            title = "The Frostgate Watch",
            accentHex = "#4AC6A4",
            isPrologue = true,
            startDate = LocalDate.of(2026, 12, 21),
            endDate = LocalDate.of(2026, 12, 31),
            boss = CampaignBoss("Rime Warden", "Sentinel", "Intro", "Defeat"),
            chapters = emptyList()
        )
        val main2027 = prologue.copy(
            campaignId = "expedition_2027",
            title = "The Ashpeak Crossing",
            isPrologue = false,
            startDate = LocalDate.of(2027, 1, 1),
            endDate = LocalDate.of(2027, 12, 20)
        )
        assertEquals(
            "winter_prologue_2026",
            CampaignSelector.selectCampaign(LocalDate.of(2026, 12, 27), listOf(prologue, main2027))?.campaignId
        )
        assertEquals(
            "expedition_2027",
            CampaignSelector.selectCampaign(LocalDate.of(2027, 1, 1), listOf(prologue, main2027))?.campaignId
        )
    }

    @Test
    fun calibrate_dec27WinterPrologueUsesTomorrowThroughDec31At85Percent() {
        val today = LocalDate.of(2026, 12, 27)
        val endDate = LocalDate.of(2026, 12, 31)
        val h1 = habit("h1", today)
        // 4 remaining days (Dec 28..31) * 10 raw damage * 0.85 = 34 -> floor at MINIMUM_REMAINING_HP (50)
        val hpSingle = BossHpCalibrator.calibrate(
            damageDealtTotal = 0,
            today = today,
            endDate = endDate,
            habits = listOf(h1),
            rulesByHabit = mapOf("h1" to listOf(dailyRule("h1", today))),
            completionsByHabit = emptyMap(),
            pauses = emptyList()
        )
        assertEquals(BossHpCalibrator.MINIMUM_REMAINING_HP, hpSingle)

        // Two daily habits: 4 days * 2 * 10 * 0.85 = 68 -> above floor
        val h2 = habit("h2", today)
        val hpTwo = BossHpCalibrator.calibrate(
            damageDealtTotal = 0,
            today = today,
            endDate = endDate,
            habits = listOf(h1, h2),
            rulesByHabit = mapOf(
                "h1" to listOf(dailyRule("h1", today)),
                "h2" to listOf(dailyRule("h2", today))
            ),
            completionsByHabit = emptyMap(),
            pauses = emptyList()
        )
        assertEquals(68, hpTwo)
    }

    @Test
    fun calibrate_midCampaignAddAndArchiveLockDamageDealtTotal() {
        val today = LocalDate.of(2027, 6, 1)
        val endDate = LocalDate.of(2027, 6, 21) // 20 remaining days
        val lockedDamage = 400
        val h1 = habit("h1", LocalDate.of(2027, 1, 1))
        val h2 = habit("h2", today)
        val h2Archived = h2.copy(isArchived = true)

        val hpWithOne = BossHpCalibrator.calibrate(
            damageDealtTotal = lockedDamage,
            today = today,
            endDate = endDate,
            habits = listOf(h1),
            rulesByHabit = mapOf("h1" to listOf(dailyRule("h1", h1.createdAtDate))),
            completionsByHabit = emptyMap(),
            pauses = emptyList()
        )
        // 400 + (20 * 10 * 0.85 = 170) = 570
        assertEquals(570, hpWithOne)

        val hpWithTwo = BossHpCalibrator.calibrate(
            damageDealtTotal = lockedDamage,
            today = today,
            endDate = endDate,
            habits = listOf(h1, h2),
            rulesByHabit = mapOf(
                "h1" to listOf(dailyRule("h1", h1.createdAtDate)),
                "h2" to listOf(dailyRule("h2", today))
            ),
            completionsByHabit = emptyMap(),
            pauses = emptyList()
        )
        // 400 + (20 * 20 * 0.85 = 340) = 740
        assertEquals(740, hpWithTwo)
        assertTrue(hpWithTwo > hpWithOne)

        // Archiving h2 keeps lockedDamage and returns same HP as h1 alone
        val hpAfterArchive = BossHpCalibrator.calibrate(
            damageDealtTotal = lockedDamage,
            today = today,
            endDate = endDate,
            habits = listOf(h1, h2Archived),
            rulesByHabit = mapOf(
                "h1" to listOf(dailyRule("h1", h1.createdAtDate)),
                "h2" to listOf(dailyRule("h2", today))
            ),
            completionsByHabit = emptyMap(),
            pauses = emptyList()
        )
        assertEquals(hpWithOne, hpAfterArchive)
        assertTrue(hpAfterArchive >= lockedDamage + BossHpCalibrator.MINIMUM_REMAINING_HP)
    }

    @Test
    fun calibrate_skipsPausedDays() {
        val today = LocalDate.of(2027, 6, 1)
        val endDate = LocalDate.of(2027, 6, 21) // 20 days, 10 paused -> 10 active days
        val h1 = habit("h1", LocalDate.of(2027, 1, 1))
        val pause = PausePeriod("p1", null, LocalDate.of(2027, 6, 2), LocalDate.of(2027, 6, 11))

        val hp = BossHpCalibrator.calibrate(
            damageDealtTotal = 100,
            today = today,
            endDate = endDate,
            habits = listOf(h1),
            rulesByHabit = mapOf("h1" to listOf(dailyRule("h1", h1.createdAtDate))),
            completionsByHabit = emptyMap(),
            pauses = listOf(pause)
        )
        // 100 + (10 * 10 * 0.85 = 85) = 185
        assertEquals(185, hp)
    }
}
