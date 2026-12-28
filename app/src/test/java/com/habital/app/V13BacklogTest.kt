package com.habital.app

import com.habital.app.data.audio.AmbientMixState
import com.habital.app.data.audio.AmbientPreset
import com.habital.app.data.campaigns.AssetCampaignRepository
import com.habital.app.domain.campaign.BossHpCalibrator
import com.habital.app.domain.campaign.DamageCalculator
import com.habital.app.domain.model.Habit
import com.habital.app.domain.model.ScheduleRule
import com.habital.app.domain.model.ScheduleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class V13BacklogTest {

    private fun readCampaignAsset(fileName: String): String {
        val candidates = listOf(
            File("src/main/assets/campaigns/$fileName"),
            File("app/src/main/assets/campaigns/$fileName")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Could not find campaign asset: $fileName")
        return file.readText(Charsets.UTF_8)
    }

    @Test
    fun ambientPresets_stayWithinUnitBoundsAndActivateExpectedChannels() {
        for (preset in AmbientPreset.entries) {
            assertTrue("${preset.name} rain out of bounds", preset.rain in 0f..1f)
            assertTrue("${preset.name} wind out of bounds", preset.wind in 0f..1f)
            assertTrue("${preset.name} campfire out of bounds", preset.campfire in 0f..1f)
            assertTrue("${preset.name} crickets out of bounds", preset.crickets in 0f..1f)
            assertTrue("${preset.name} waves out of bounds", preset.waves in 0f..1f)
        }

        val off = AmbientMixState.fromPreset(AmbientPreset.OFF)
        assertFalse(off.enabled)
        assertFalse(off.hasActiveAudio)
        assertEquals(0f, off.rain, 1e-6f)
        assertEquals(0f, off.wind, 1e-6f)
        assertEquals(0f, off.campfire, 1e-6f)
        assertEquals(0f, off.crickets, 1e-6f)
        assertEquals(0f, off.waves, 1e-6f)

        val quietCamp = AmbientMixState.fromPreset(AmbientPreset.QUIET_CAMP)
        assertTrue(quietCamp.enabled)
        assertTrue(quietCamp.hasActiveAudio)
        assertTrue(quietCamp.campfire > 0f)
        assertEquals(AmbientPreset.QUIET_CAMP, quietCamp.matchingPreset())

        val rainyWatch = AmbientMixState.fromPreset(AmbientPreset.RAINY_WATCH)
        assertTrue(rainyWatch.hasActiveAudio)
        assertTrue(rainyWatch.rain > 0f)
        assertEquals(AmbientPreset.RAINY_WATCH, rainyWatch.matchingPreset())

        val forestDusk = AmbientMixState.fromPreset(AmbientPreset.FOREST_DUSK)
        assertTrue(forestDusk.hasActiveAudio)
        assertTrue(forestDusk.crickets > 0f)
        assertEquals(AmbientPreset.FOREST_DUSK, forestDusk.matchingPreset())
    }

    @Test
    fun ambientMixState_clampsValuesAndChecksActiveAudio() {
        val raw = AmbientMixState(
            enabled = true,
            rain = -0.4f,
            wind = 1.8f,
            campfire = 0.5f,
            crickets = -1f,
            waves = 2.0f
        )
        val clamped = raw.clamped()
        assertEquals(0f, clamped.rain, 1e-6f)
        assertEquals(1f, clamped.wind, 1e-6f)
        assertEquals(0.5f, clamped.campfire, 1e-6f)
        assertEquals(0f, clamped.crickets, 1e-6f)
        assertEquals(1f, clamped.waves, 1e-6f)
        assertTrue(clamped.hasActiveAudio)

        // Disabled state never reports active audio even with non-zero channels
        assertFalse(clamped.copy(enabled = false).hasActiveAudio)
        // Enabled with all zero channels is silent
        assertFalse(AmbientMixState(enabled = true).hasActiveAudio)
    }

    @Test
    fun campaignJsonPacks_parseWithExpandedWorldLoreAndEnemyProfile() {
        val prologue = AssetCampaignRepository.parseCampaignJson(readCampaignAsset("winter_prologue_2026.json"))
        assertEquals("winter_prologue_2026", prologue.campaignId)
        assertTrue(prologue.worldIntro.isNotBlank())
        assertTrue(prologue.whyWeJourney.isNotBlank())
        assertTrue(prologue.boss.enemyProfile.isNotBlank())
        assertTrue(prologue.chapters.isNotEmpty())
        assertTrue(prologue.chapters.all { it.loreText.isNotBlank() })

        val main = AssetCampaignRepository.parseCampaignJson(readCampaignAsset("expedition_2027.json"))
        assertEquals("expedition_2027", main.campaignId)
        assertTrue(main.worldIntro.isNotBlank())
        assertTrue(main.whyWeJourney.isNotBlank())
        assertTrue(main.boss.enemyProfile.isNotBlank())
        assertEquals(6, main.chapters.size)
        assertTrue(main.chapters.all { it.loreText.isNotBlank() })
    }

    @Test
    fun deleteHabitRescale_recalculatesBossHpFromRemainingRosterAndDamage() {
        val today = LocalDate.of(2027, 3, 1)
        val endDate = LocalDate.of(2027, 3, 21) // 20 remaining days
        val h1 = Habit(id = "h1", title = "Walk", createdAtDate = LocalDate.of(2027, 1, 1))
        val h2 = Habit(id = "h2", title = "Read", createdAtDate = LocalDate.of(2027, 1, 1))
        val r1 = ScheduleRule(id = "r1", habitId = "h1", effectiveFromDate = h1.createdAtDate, type = ScheduleType.DAILY, anchorDate = h1.createdAtDate)
        val r2 = ScheduleRule(id = "r2", habitId = "h2", effectiveFromDate = h2.createdAtDate, type = ScheduleType.DAILY, anchorDate = h2.createdAtDate)

        // Before delete: 2 habits dealt 100 dmg each = 200; 20 days * 20 raw * 0.85 = 340 -> 540 HP
        val hpBeforeDelete = BossHpCalibrator.calibrate(
            damageDealtTotal = 200,
            today = today,
            endDate = endDate,
            habits = listOf(h1, h2),
            rulesByHabit = mapOf("h1" to listOf(r1), "h2" to listOf(r2)),
            completionsByHabit = emptyMap(),
            pauses = emptyList()
        )
        assertEquals(540, hpBeforeDelete)

        // After deleting h2 (removing h2's 100 dmg & rules): remaining damage = 100; 20 days * 10 * 0.85 = 170 -> 270 HP
        val remainingDamage = 100
        val singleHabitExpected = DamageCalculator.rawDamage(r1) * 20 * BossHpCalibrator.REALISTIC_COMPLETION_FACTOR
        val hpAfterDelete = BossHpCalibrator.calibrate(
            damageDealtTotal = remainingDamage,
            today = today,
            endDate = endDate,
            habits = listOf(h1),
            rulesByHabit = mapOf("h1" to listOf(r1)),
            completionsByHabit = emptyMap(),
            pauses = emptyList()
        )
        assertEquals(remainingDamage + singleHabitExpected.toInt(), hpAfterDelete)
        assertEquals(270, hpAfterDelete)
        assertTrue(hpAfterDelete < hpBeforeDelete)
    }
}
