package com.habital.app

import com.habital.app.data.audio.AmbientMixState
import com.habital.app.data.audio.AmbientPreset
import com.habital.app.domain.agent.AgentBridgeSchema
import com.habital.app.domain.agent.AgentValidationResult
import com.habital.app.domain.campaign.DamageCalculator
import com.habital.app.domain.campaign.RpgProgression
import com.habital.app.domain.model.CampaignBoss
import com.habital.app.domain.model.CampaignDefinition
import com.habital.app.domain.model.CampaignState
import com.habital.app.domain.model.IntervalAnchorMode
import com.habital.app.domain.model.ScheduleRule
import com.habital.app.domain.model.ScheduleType
import com.habital.app.domain.model.SubTaskItem
import com.habital.app.domain.model.TaskItem
import com.habital.app.domain.scheduling.ScheduleEvaluator
import com.habital.app.domain.tasks.TaskEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class V14FeaturesTest {

    private val today = LocalDate.of(2026, 12, 31)

    @Test
    fun earlyCompletion_everyNDaysEligibleTomorrowAndDeals85Percent() {
        val anchor = today.minusDays(2) // Dec 29; interval=3 -> next fixed slot is Jan 1 (today + 1)
        val fixedRule = ScheduleRule(
            id = "r-fixed",
            habitId = "h1",
            effectiveFromDate = anchor,
            type = ScheduleType.EVERY_N_DAYS,
            intervalDays = 3,
            intervalAnchorMode = IntervalAnchorMode.FIXED,
            anchorDate = anchor
        )
        val status = ScheduleEvaluator.evaluate(
            today = today,
            habitId = "h1",
            rules = listOf(fixedRule),
            completionDates = setOf(anchor),
            pauses = emptyList()
        )
        assertFalse(status.isDue)
        assertEquals(today.plusDays(1), status.nextDueDate)
        assertTrue(status.isEarlyEligible)

        val fullDamage = DamageCalculator.calculate(fixedRule, missedCount = 0)
        val earlyDamage = DamageCalculator.calculate(fixedRule, missedCount = 0, isEarlyCompletion = true)
        assertEquals(0.85, DamageCalculator.EARLY_COMPLETION_MULTIPLIER, 1e-6)
        assertTrue(earlyDamage.damageDealt < fullDamage.damageDealt)

        // EGM #79 regression: early completion on Dec 31 fulfills Jan 1 slot (no false miss on Jan 2)
        val afterEarly = ScheduleEvaluator.evaluate(
            today = today.plusDays(2), // Jan 2
            habitId = "h1",
            rules = listOf(fixedRule),
            completionDates = setOf(anchor, today),
            pauses = emptyList()
        )
        assertEquals(0, afterEarly.missedCount)

        // Daily habits are never early-eligible
        val dailyRule = ScheduleRule(
            id = "r-daily",
            habitId = "h2",
            effectiveFromDate = today,
            type = ScheduleType.DAILY,
            anchorDate = today
        )
        val dailyStatus = ScheduleEvaluator.evaluate(today, "h2", listOf(dailyRule), emptySet(), emptyList())
        assertFalse(dailyStatus.isEarlyEligible)
    }

    @Test
    fun bossSeal_blocksDamageWhenLinkedTaskOverdueOrDueToday() {
        val dueTodayTask = TaskItem(
            id = "t1",
            title = "Pay bill",
            linkedHabitId = "h1",
            dueDate = today,
            isCompleted = false,
            createdAtDate = today.minusDays(2)
        )
        val seal = TaskEngine.evaluateBossSeal("h1", today, listOf(dueTodayTask))
        assertTrue(seal.isSealed)
        assertEquals("t1", seal.blockingTaskId)

        val dailyRule = ScheduleRule(
            id = "r1",
            habitId = "h1",
            effectiveFromDate = today,
            type = ScheduleType.DAILY,
            anchorDate = today
        )
        val sealedDamage = DamageCalculator.calculate(dailyRule, missedCount = 0, isBossSealed = true)
        assertEquals(0, sealedDamage.damageDealt)
        assertEquals(0.0, sealedDamage.penaltyMultiplier, 1e-6)

        // Future dueDate does NOT seal
        val futureTask = dueTodayTask.copy(id = "t2", dueDate = today.plusDays(1))
        assertFalse(TaskEngine.evaluateBossSeal("h1", today, listOf(futureTask)).isSealed)

        // Completed task does NOT seal
        val completedTask = dueTodayTask.copy(isCompleted = true)
        assertFalse(TaskEngine.evaluateBossSeal("h1", today, listOf(completedTask)).isSealed)
    }

    @Test
    fun minionTasks_scaleCleanlyWithCompletedSubTasksFrom5To15() {
        assertEquals(5, TaskEngine.minionDamage(0))
        assertEquals(7, TaskEngine.minionDamage(1))
        assertEquals(9, TaskEngine.minionDamage(2))
        assertEquals(15, TaskEngine.minionDamage(5))
        assertEquals(15, TaskEngine.minionDamage(12))

        val standalone = TaskItem(id = "t1", title = "Clean desk", linkedHabitId = null, createdAtDate = today)
        val subs = listOf(
            SubTaskItem("s1", "t1", "Sort papers", isCompleted = true),
            SubTaskItem("s2", "t1", "Wipe monitor", isCompleted = true),
            SubTaskItem("s3", "t1", "Empty bin", isCompleted = false)
        )
        assertEquals(9, TaskEngine.standaloneMinionDamage(standalone, subs))

        val linked = standalone.copy(linkedHabitId = "h1")
        assertEquals(0, TaskEngine.standaloneMinionDamage(linked, subs))
    }

    @Test
    fun bossTrophies_persistForCompletedCampaignStates() {
        val state = CampaignState(
            campaignId = "winter_prologue_2026",
            year = 2026,
            isPrologue = true,
            startDate = LocalDate.of(2026, 12, 21),
            endDate = LocalDate.of(2026, 12, 31),
            bossMaxHp = 120,
            damageDealtTotal = 125,
            isCompleted = true,
            lastCalibratedDate = today
        )
        val def = CampaignDefinition(
            campaignId = "winter_prologue_2026",
            title = "The Frostgate Watch",
            accentHex = "#4AC6A4",
            isPrologue = true,
            startDate = LocalDate.of(2026, 12, 21),
            endDate = LocalDate.of(2026, 12, 31),
            boss = CampaignBoss("Rime Warden", "Sentinel", "Intro", "Defeat"),
            chapters = emptyList()
        )
        val trophies = RpgProgression.evaluateTrophies(listOf(state), listOf(def))
        assertEquals(1, trophies.size)
        assertEquals("winter_prologue_2026", trophies[0].campaignId)
        assertEquals("Rime Warden", trophies[0].bossName)
        assertEquals(today, trophies[0].defeatedDate)
        assertTrue(trophies[0].isPrologue)
    }

    @Test
    fun agentBridgeSchema_validatesBatchAndRejectsInvalidOrTrailingGarbage() {
        val validJson = """
            {
              "format": "habital_agent_v1",
              "schemaVersion": 1,
              "actions": [
                {"type": "CREATE_TASK", "title": "Prep gear", "dueDate": "2027-01-02"}
              ]
            }
        """.trimIndent()
        val ok = AgentBridgeSchema.parseAndValidate(validJson)
        assertTrue(ok is AgentValidationResult.Valid)

        // Trailing garbage rejected (EGM #79)
        assertTrue(AgentBridgeSchema.parseAndValidate("$validJson trailing") is AgentValidationResult.Invalid)

        // Blank title rejected
        val blankTitle = """{"format":"habital_agent_v1","schemaVersion":1,"actions":[{"type":"CREATE_TASK","title":"   "}]}"""
        assertTrue(AgentBridgeSchema.parseAndValidate(blankTitle) is AgentValidationResult.Invalid)

        // Unknown action type rejected
        val badType = """{"format":"habital_agent_v1","schemaVersion":1,"actions":[{"type":"NUKE_DB","title":"x"}]}"""
        assertTrue(AgentBridgeSchema.parseAndValidate(badType) is AgentValidationResult.Invalid)

        // >25 actions rejected
        val tooManyActions = (1..26).joinToString(",") { """{"type":"CREATE_TASK","title":"Task $it"}""" }
        val overLimit = """{"format":"habital_agent_v1","schemaVersion":1,"actions":[$tooManyActions]}"""
        assertTrue(AgentBridgeSchema.parseAndValidate(overLimit) is AgentValidationResult.Invalid)

        // Malformed JSON rejected
        assertTrue(AgentBridgeSchema.parseAndValidate("{broken") is AgentValidationResult.Invalid)
    }

    @Test
    fun ambientAudioV2_supports8ChannelsPerceptualGainAnd6Presets() {
        assertEquals(6, AmbientPreset.entries.size)
        for (preset in AmbientPreset.entries) {
            val state = AmbientMixState.fromPreset(preset)
            assertTrue(state.rain in 0f..1f)
            assertTrue(state.wind in 0f..1f)
            assertTrue(state.campfire in 0f..1f)
            assertTrue(state.crickets in 0f..1f)
            assertTrue(state.waves in 0f..1f)
            assertTrue(state.thunder in 0f..1f)
            assertTrue(state.stream in 0f..1f)
            assertTrue(state.chimes in 0f..1f)
            assertEquals(preset, state.matchingPreset())
        }

        val clamped = AmbientMixState(
            enabled = true,
            rain = -1f, wind = 2f, campfire = 0.5f, crickets = -0.2f,
            waves = 1.5f, thunder = 2f, stream = -1f, chimes = 3f
        ).clamped()
        assertEquals(0f, clamped.rain, 1e-6f)
        assertEquals(1f, clamped.wind, 1e-6f)
        assertEquals(1f, clamped.thunder, 1e-6f)
        assertEquals(0f, clamped.stream, 1e-6f)
        assertEquals(1f, clamped.chimes, 1e-6f)

        assertEquals(0f, AmbientMixState.perceptualGain(0f), 1e-6f)
        assertTrue(AmbientMixState.perceptualGain(0.5f) < 0.5f)
        assertTrue(AmbientMixState.perceptualGain(1f) > AmbientMixState.perceptualGain(0.5f))
    }
}
