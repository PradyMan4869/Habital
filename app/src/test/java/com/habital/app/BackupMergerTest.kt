package com.habital.app

import com.habital.app.data.backup.BackupCampaignStateDto
import com.habital.app.data.backup.BackupCompletionEventDto
import com.habital.app.data.backup.BackupHabitDto
import com.habital.app.data.backup.BackupMerger
import com.habital.app.data.backup.BackupPayload
import com.habital.app.data.backup.BackupScheduleRuleDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupMergerTest {

    private fun baseHabit() = BackupHabitDto(
        id = "h1",
        title = "Read",
        categoryColorHex = "#1A7F64",
        createdAtDate = "2026-12-20",
    )

    private fun dailyRule() = BackupScheduleRuleDto(
        id = "r1",
        habitId = "h1",
        version = 1,
        effectiveFromDate = "2026-12-20",
        type = "DAILY",
        anchorDate = "2026-12-20",
    )

    private fun prologueState(damageTotal: Int) = BackupCampaignStateDto(
        campaignId = "winter_prologue_2026",
        year = 2026,
        isPrologue = true,
        startDate = "2026-12-21",
        endDate = "2026-12-31",
        bossMaxHp = 100,
        damageDealtTotal = damageTotal,
        isCompleted = false,
        lastCalibratedDate = "2026-12-27",
    )

    @Test
    fun `monday on tablet clears false tuesday miss penalty on phone`() {
        // Phone missed Monday offline, so Tuesday got penalized to 0.85x (9 dmg instead of 10).
        val phone = BackupPayload(
            schemaVersion = 1,
            exportedAtEpochMs = 2000L,
            appVersion = "1.0.0",
            habits = listOf(baseHabit()),
            scheduleRules = listOf(dailyRule()),
            completionEvents = listOf(
                BackupCompletionEventDto(
                    id = "e-tue",
                    habitId = "h1",
                    logicalDate = "2026-12-22",
                    completedAtEpochMs = 1_700_000_000_000L,
                    utcOffsetMinutes = 0,
                    scheduleRuleId = "r1",
                    baseDamage = 10.0,
                    penaltyMultiplier = 0.85,
                    damageDealt = 9,
                    missedCountBeforeTap = 1,
                ),
            ),
            campaignStates = listOf(prologueState(damageTotal = 9)),
        )

        // Tablet actually completed Monday (on-time, 1.0x, 10 dmg).
        val tablet = BackupPayload(
            schemaVersion = 1,
            exportedAtEpochMs = 1500L,
            appVersion = "1.0.0",
            habits = listOf(baseHabit()),
            scheduleRules = listOf(dailyRule()),
            completionEvents = listOf(
                BackupCompletionEventDto(
                    id = "e-mon",
                    habitId = "h1",
                    logicalDate = "2026-12-21",
                    completedAtEpochMs = 1_699_913_600_000L,
                    utcOffsetMinutes = 0,
                    scheduleRuleId = "r1",
                    baseDamage = 10.0,
                    penaltyMultiplier = 1.0,
                    damageDealt = 10,
                    missedCountBeforeTap = 0,
                ),
            ),
            campaignStates = listOf(prologueState(damageTotal = 10)),
        )

        val result = BackupMerger.merge(local = phone, incoming = tablet)

        assertEquals(2, result.payload.completionEvents.size)
        assertEquals(1, result.addedEventsCount)
        assertEquals(1, result.upgradedEventsCount)

        val tuesday = result.payload.completionEvents.first { it.logicalDate == "2026-12-22" }
        assertEquals(0, tuesday.missedCountBeforeTap)
        assertEquals(1.0, tuesday.penaltyMultiplier, 0.0001)
        assertEquals(10, tuesday.damageDealt)

        val campaign = result.payload.campaignStates.first()
        assertEquals(20, campaign.damageDealtTotal)
    }

    @Test
    fun `same-day conflict keeps higher damageDealt`() {
        val local = BackupPayload(
            schemaVersion = 1,
            exportedAtEpochMs = 1000L,
            appVersion = "1.0.0",
            habits = listOf(baseHabit()),
            scheduleRules = listOf(dailyRule()),
            completionEvents = listOf(
                BackupCompletionEventDto(
                    id = "e-low",
                    habitId = "h1",
                    logicalDate = "2026-12-22",
                    completedAtEpochMs = 100L,
                    utcOffsetMinutes = 0,
                    scheduleRuleId = "r1",
                    baseDamage = 10.0,
                    penaltyMultiplier = 0.70,
                    damageDealt = 7,
                    missedCountBeforeTap = 2,
                ),
            ),
            campaignStates = listOf(prologueState(damageTotal = 7)),
        )

        val incoming = local.copy(
            completionEvents = listOf(
                BackupCompletionEventDto(
                    id = "e-high",
                    habitId = "h1",
                    logicalDate = "2026-12-22",
                    completedAtEpochMs = 200L,
                    utcOffsetMinutes = 0,
                    scheduleRuleId = "r1",
                    baseDamage = 10.0,
                    penaltyMultiplier = 1.0,
                    damageDealt = 10,
                    missedCountBeforeTap = 0,
                ),
            ),
            campaignStates = listOf(prologueState(damageTotal = 10)),
        )

        val result = BackupMerger.merge(local = local, incoming = incoming)
        assertEquals(1, result.payload.completionEvents.size)
        assertEquals(10, result.payload.completionEvents.first().damageDealt)
        assertEquals("e-high", result.payload.completionEvents.first().id)
        assertEquals(10, result.payload.campaignStates.first().damageDealtTotal)
    }

    @Test
    fun `merge never lowers existing damage even if event looks penalized`() {
        val local = BackupPayload(
            schemaVersion = 1,
            exportedAtEpochMs = 1000L,
            appVersion = "1.0.0",
            habits = listOf(baseHabit()),
            scheduleRules = listOf(dailyRule()),
            completionEvents = listOf(
                BackupCompletionEventDto(
                    id = "e1",
                    habitId = "h1",
                    logicalDate = "2026-12-25",
                    completedAtEpochMs = 100L,
                    utcOffsetMinutes = 0,
                    scheduleRuleId = "r1",
                    baseDamage = 10.0,
                    penaltyMultiplier = 0.85,
                    damageDealt = 9,
                    missedCountBeforeTap = 1,
                ),
            ),
            campaignStates = listOf(prologueState(damageTotal = 9)),
        )

        val incoming = local.copy(completionEvents = emptyList())
        val result = BackupMerger.merge(local = local, incoming = incoming)

        assertTrue(result.payload.completionEvents.first().damageDealt >= 9)
        assertEquals(0, result.upgradedEventsCount)
    }
}
