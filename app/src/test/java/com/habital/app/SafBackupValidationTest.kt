package com.habital.app

import com.habital.app.data.backup.BackupCampaignStateDto
import com.habital.app.data.backup.BackupCompletionEventDto
import com.habital.app.data.backup.BackupHabitDto
import com.habital.app.data.backup.BackupPayload
import com.habital.app.data.backup.BackupPausePeriodDto
import com.habital.app.data.backup.BackupPreferencesDto
import com.habital.app.data.backup.BackupScheduleRuleDto
import com.habital.app.data.backup.BackupSrhiResponseDto
import com.habital.app.data.backup.BackupValidationResult
import com.habital.app.data.backup.SafBackupManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SafBackupValidationTest {

    private val manager = SafBackupManager(database = null)

    private fun validPayload() = BackupPayload(
        schemaVersion = SafBackupManager.SUPPORTED_SCHEMA_VERSION,
        exportedAtEpochMs = 1798380000000L,
        appVersion = "1.0.0",
        habits = listOf(
            BackupHabitDto(
                id = "h1",
                title = "Morning Walk",
                description = "Walk 20 minutes",
                categoryColorHex = "#1A7F64",
                createdAtDate = "2026-12-27"
            )
        ),
        scheduleRules = listOf(
            BackupScheduleRuleDto(
                id = "r1",
                habitId = "h1",
                version = 1,
                effectiveFromDate = "2026-12-27",
                type = "DAILY",
                anchorDate = "2026-12-27"
            )
        ),
        completionEvents = listOf(
            BackupCompletionEventDto(
                id = "e1",
                habitId = "h1",
                logicalDate = "2026-12-27",
                completedAtEpochMs = 1798380000000L,
                utcOffsetMinutes = 330,
                scheduleRuleId = "r1",
                baseDamage = 10.0,
                penaltyMultiplier = 1.0,
                damageDealt = 10,
                missedCountBeforeTap = 0
            )
        ),
        pausePeriods = listOf(
            BackupPausePeriodDto(
                id = "p1",
                habitId = null,
                startDate = "2026-12-29",
                endDate = "2026-12-30"
            )
        ),
        srhiResponses = listOf(
            BackupSrhiResponseDto(
                id = "s1",
                habitId = "h1",
                instrument = "SRBAI_4",
                logicalDate = "2026-12-27",
                itemScores = listOf(4, 3, 4, 5),
                normalizedPercent = 75.0
            )
        ),
        campaignStates = listOf(
            BackupCampaignStateDto(
                campaignId = "winter_prologue_2026",
                year = 2026,
                isPrologue = true,
                startDate = "2026-12-21",
                endDate = "2026-12-31",
                bossMaxHp = 120,
                damageDealtTotal = 10,
                isCompleted = false,
                lastCalibratedDate = "2026-12-27"
            )
        ),
        preferences = BackupPreferencesDto(
            themeMode = "DARK",
            notificationsEnabled = true,
            digestHour = 20,
            digestMinute = 0,
            activeCampaignId = "winter_prologue_2026"
        )
    )

    @Test
    fun validateBackupJson_validRoundTripEnvelopePasses() {
        val json = manager.encodePayload(validPayload())
        val result = SafBackupManager.validateBackupJson(json)
        assertTrue(result is BackupValidationResult.Valid)

        val valid = result as BackupValidationResult.Valid
        assertEquals(1, valid.summary.habitCount)
        assertEquals(1, valid.summary.scheduleRuleCount)
        assertEquals(1, valid.summary.completionEventCount)
        assertEquals(1, valid.summary.srhiResponseCount)
        assertEquals(1, valid.summary.pausePeriodCount)
        assertEquals(listOf(2026), valid.summary.campaignYears)
        assertEquals("Morning Walk", valid.payload.habits.first().title)
    }

    @Test
    fun validateBackupJson_rejectsWrongSchemaVersion() {
        val json = manager.encodePayload(validPayload().copy(schemaVersion = 99))
        val result = SafBackupManager.validateBackupJson(json)
        assertTrue(result is BackupValidationResult.Invalid)
        assertTrue((result as BackupValidationResult.Invalid).reason.contains("schema version", ignoreCase = true))
    }

    @Test
    fun validateBackupJson_rejectsDuplicateIds() {
        val base = validPayload()
        val dupHabit = base.copy(habits = listOf(base.habits[0], base.habits[0]))
        val result = SafBackupManager.validateBackupJson(manager.encodePayload(dupHabit))
        assertTrue(result is BackupValidationResult.Invalid)
        assertTrue((result as BackupValidationResult.Invalid).reason.contains("Duplicate", ignoreCase = true))

        val dupEventDate = base.copy(
            completionEvents = listOf(
                base.completionEvents[0],
                base.completionEvents[0].copy(id = "e2") // same habitId + logicalDate
            )
        )
        val dateResult = SafBackupManager.validateBackupJson(manager.encodePayload(dupEventDate))
        assertTrue(dateResult is BackupValidationResult.Invalid)
        assertTrue((dateResult as BackupValidationResult.Invalid).reason.contains("Duplicate", ignoreCase = true))
    }

    @Test
    fun validateBackupJson_rejectsDanglingForeignKeys() {
        val base = validPayload()

        val badRuleFk = base.copy(
            scheduleRules = listOf(base.scheduleRules[0].copy(habitId = "missing-habit"))
        )
        assertTrue(SafBackupManager.validateBackupJson(manager.encodePayload(badRuleFk)) is BackupValidationResult.Invalid)

        val badEventRuleFk = base.copy(
            completionEvents = listOf(base.completionEvents[0].copy(scheduleRuleId = "missing-rule"))
        )
        assertTrue(SafBackupManager.validateBackupJson(manager.encodePayload(badEventRuleFk)) is BackupValidationResult.Invalid)

        val badSrhiFk = base.copy(
            srhiResponses = listOf(base.srhiResponses[0].copy(habitId = "missing-habit"))
        )
        assertTrue(SafBackupManager.validateBackupJson(manager.encodePayload(badSrhiFk)) is BackupValidationResult.Invalid)
    }

    @Test
    fun validateBackupJson_rejectsMalformedAndEmptyJson() {
        assertTrue(SafBackupManager.validateBackupJson("") is BackupValidationResult.Invalid)
        assertTrue(SafBackupManager.validateBackupJson("   ") is BackupValidationResult.Invalid)
        assertTrue(SafBackupManager.validateBackupJson("{not valid json") is BackupValidationResult.Invalid)
    }
}
