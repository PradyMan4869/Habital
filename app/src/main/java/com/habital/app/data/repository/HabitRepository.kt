package com.habital.app.data.repository

import androidx.room.withTransaction
import com.habital.app.data.backup.BackupPayload
import com.habital.app.data.backup.BackupPreferencesDto
import com.habital.app.data.backup.BackupValidationResult
import com.habital.app.data.backup.SafBackupManager
import com.habital.app.data.campaigns.AssetCampaignRepository
import com.habital.app.data.local.CampaignStateEntity
import com.habital.app.data.local.CompletionEventEntity
import com.habital.app.data.local.HabitEntity
import com.habital.app.data.local.HabitalDatabase
import com.habital.app.data.local.PausePeriodEntity
import com.habital.app.data.local.ScheduleRuleEntity
import com.habital.app.data.local.SrhiResponseEntity
import com.habital.app.data.preferences.UserPreferences
import com.habital.app.data.preferences.UserPreferencesData
import com.habital.app.domain.campaign.BossHpCalibrator
import com.habital.app.domain.campaign.CampaignSelector
import com.habital.app.domain.campaign.DamageCalculator
import com.habital.app.domain.campaign.DamageResult
import com.habital.app.domain.model.CampaignDefinition
import com.habital.app.domain.model.CampaignState
import com.habital.app.domain.model.CompletionEvent
import com.habital.app.domain.model.Habit
import com.habital.app.domain.model.IntervalAnchorMode
import com.habital.app.domain.model.PausePeriod
import com.habital.app.domain.model.QuotaWindowMode
import com.habital.app.domain.model.ScheduleRule
import com.habital.app.domain.model.ScheduleType
import com.habital.app.domain.model.SrhiInstrument
import com.habital.app.domain.model.SrhiResponse
import com.habital.app.domain.model.ThemeMode
import com.habital.app.domain.scheduling.ScheduleEvaluator
import com.habital.app.domain.srhi.SrhiScorer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

class HabitRepository(
    private val database: HabitalDatabase,
    private val campaignRepository: AssetCampaignRepository,
    private val backupManager: SafBackupManager,
    private val userPreferences: UserPreferences,
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() },
) {
    private val json = Json { ignoreUnknownKeys = true }

    val habits: Flow<List<Habit>> = database.habitDao().observeAll().map { rows ->
        rows.map { it.toDomain() }
    }

    val scheduleRules: Flow<List<ScheduleRule>> = database.scheduleRuleDao().observeAll().map { rows ->
        rows.map { it.toDomain() }
    }

    val completionEvents: Flow<List<CompletionEvent>> = database.completionEventDao().observeAll().map { rows ->
        rows.map { it.toDomain() }
    }

    val pausePeriods: Flow<List<PausePeriod>> = database.pausePeriodDao().observeAll().map { rows ->
        rows.map { it.toDomain() }
    }

    val srhiResponses: Flow<List<SrhiResponse>> = database.srhiResponseDao().observeAll().map { rows ->
        rows.map { it.toDomain() }
    }

    val campaignStates: Flow<List<CampaignState>> = database.campaignStateDao().observeAll().map { rows ->
        rows.map { it.toDomain() }
    }

    val preferences: Flow<UserPreferencesData> = userPreferences.preferences

    val campaignDefinitions: List<CampaignDefinition>
        get() = campaignRepository.loadAllCampaigns()

    val activeCampaignState: Flow<CampaignState?> = combine(
        campaignStates,
        userPreferences.preferences,
    ) { states, prefs ->
        val today = ScheduleEvaluator.logicalDate(Instant.now(), zoneIdProvider())
        val selectedId = CampaignSelector.selectCampaignId(
            date = today,
            availableCampaignIds = campaignDefinitions.map { it.campaignId }.toSet(),
        )
        states.firstOrNull { it.campaignId == selectedId }
            ?: states.firstOrNull { it.campaignId == prefs.activeCampaignId }
            ?: states.lastOrNull()
    }

    suspend fun ensureActiveCampaignInitialized(today: LocalDate = currentLogicalDate()): CampaignState {
        val definitions = campaignRepository.loadAllCampaigns()
        val selected = CampaignSelector.selectCampaign(today, definitions)
            ?: definitions.lastOrNull()
            ?: error("No campaign definitions found in assets/campaigns/.")

        val existing = database.campaignStateDao().getById(selected.campaignId)
        if (existing != null) {
            userPreferences.setActiveCampaignId(selected.campaignId)
            return existing.toDomain()
        }

        val initial = CampaignStateEntity(
            campaignId = selected.campaignId,
            year = selected.startDate.year,
            isPrologue = selected.isPrologue,
            startDate = selected.startDate.toString(),
            endDate = selected.endDate.toString(),
            bossMaxHp = 50,
            damageDealtTotal = 0,
            isCompleted = false,
            lastCalibratedDate = today.toString(),
        )
        database.campaignStateDao().upsert(initial)
        userPreferences.setActiveCampaignId(selected.campaignId)
        return recalibrateBossHp(today = today)
    }

    suspend fun createHabit(
        title: String,
        description: String = "",
        categoryColorHex: String = "#1A7F64",
        iconKey: String = "leaf",
        scheduleType: ScheduleType = ScheduleType.DAILY,
        intervalDays: Int? = null,
        intervalAnchorMode: IntervalAnchorMode? = null,
        monthlyAnchorDay: Int? = null,
        quotaTarget: Int? = null,
        quotaWindowMode: QuotaWindowMode? = null,
        reminderHour: Int? = null,
        reminderMinute: Int? = null,
    ): Habit {
        val today = currentLogicalDate()
        val existing = database.habitDao().getAll()
        val habitId = UUID.randomUUID().toString()
        val habitEntity = HabitEntity(
            id = habitId,
            title = title.trim(),
            description = description.trim(),
            categoryColorHex = categoryColorHex,
            iconKey = iconKey,
            isArchived = false,
            createdAtDate = today.toString(),
            reminderHour = reminderHour,
            reminderMinute = reminderMinute,
            sortOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1,
        )
        val ruleEntity = ScheduleRuleEntity(
            id = UUID.randomUUID().toString(),
            habitId = habitId,
            version = 1,
            effectiveFromDate = today.toString(),
            type = scheduleType.name,
            intervalDays = intervalDays,
            intervalAnchorMode = intervalAnchorMode?.name,
            anchorDate = today.toString(),
            monthlyAnchorDay = monthlyAnchorDay,
            quotaTarget = quotaTarget,
            quotaWindowMode = quotaWindowMode?.name,
        )
        database.withTransaction {
            database.habitDao().insert(habitEntity)
            database.scheduleRuleDao().insert(ruleEntity)
        }
        recalibrateBossHp(today)
        return habitEntity.toDomain()
    }

    suspend fun updateHabitMetadata(
        habitId: String,
        title: String,
        description: String,
        categoryColorHex: String,
        iconKey: String = "leaf",
        reminderHour: Int? = null,
        reminderMinute: Int? = null,
    ) {
        val current = database.habitDao().getById(habitId) ?: return
        database.habitDao().update(
            current.copy(
                title = title.trim(),
                description = description.trim(),
                categoryColorHex = categoryColorHex,
                iconKey = iconKey,
                reminderHour = reminderHour,
                reminderMinute = reminderMinute,
            ),
        )
    }

    suspend fun updateScheduleRule(
        habitId: String,
        scheduleType: ScheduleType,
        intervalDays: Int? = null,
        intervalAnchorMode: IntervalAnchorMode? = null,
        monthlyAnchorDay: Int? = null,
        quotaTarget: Int? = null,
        quotaWindowMode: QuotaWindowMode? = null,
    ): ScheduleRule {
        val today = currentLogicalDate()
        val latest = database.scheduleRuleDao().getLatestForHabit(habitId)
        val nextVersion = (latest?.version ?: 0) + 1
        val entity = ScheduleRuleEntity(
            id = UUID.randomUUID().toString(),
            habitId = habitId,
            version = nextVersion,
            effectiveFromDate = today.toString(),
            type = scheduleType.name,
            intervalDays = intervalDays,
            intervalAnchorMode = intervalAnchorMode?.name,
            anchorDate = today.toString(),
            monthlyAnchorDay = monthlyAnchorDay,
            quotaTarget = quotaTarget,
            quotaWindowMode = quotaWindowMode?.name,
        )
        database.scheduleRuleDao().insert(entity)
        recalibrateBossHp(today)
        return entity.toDomain()
    }

    suspend fun archiveHabit(habitId: String, archived: Boolean = true) {
        database.habitDao().setArchived(habitId, archived)
        recalibrateBossHp(currentLogicalDate())
    }

    suspend fun completeHabitToday(
        habitId: String,
        targetDate: LocalDate = currentLogicalDate(),
    ): DamageResult? {
        val today = currentLogicalDate()
        if (!ScheduleEvaluator.canToggle(targetDate, today)) {
            return null
        }

        val existing = database.completionEventDao().getForHabitOnDate(habitId, today.toString())
        if (existing != null) {
            return null
        }

        val rules = database.scheduleRuleDao().getAll()
            .filter { it.habitId == habitId }
            .map { it.toDomain() }
        val completionDates = database.completionEventDao().getAll()
            .filter { it.habitId == habitId }
            .map { LocalDate.parse(it.logicalDate) }
            .toSet()
        val pauses = database.pausePeriodDao().getAll().map { it.toDomain() }

        val dueStatus = ScheduleEvaluator.evaluate(
            today = today,
            habitId = habitId,
            rules = rules,
            completionDates = completionDates,
            pauses = pauses,
        )
        val activeRule = dueStatus.activeRule ?: return null
        val damage = DamageCalculator.calculate(
            rule = activeRule,
            missedCount = dueStatus.missedCount,
        )

        val now = Instant.now()
        val zone = zoneIdProvider()
        val offsetMinutes = zone.rules.getOffset(now).totalSeconds / 60

        val event = CompletionEventEntity(
            id = UUID.randomUUID().toString(),
            habitId = habitId,
            logicalDate = today.toString(),
            completedAtEpochMs = now.toEpochMilli(),
            utcOffsetMinutes = offsetMinutes,
            scheduleRuleId = activeRule.id,
            baseDamage = damage.baseDamage,
            penaltyMultiplier = damage.penaltyMultiplier,
            damageDealt = damage.damageDealt,
            missedCountBeforeTap = dueStatus.missedCount,
        )

        val campaign = ensureActiveCampaignInitialized(today)
        database.withTransaction {
            database.completionEventDao().insert(event)
            val newDamageTotal = campaign.damageDealtTotal + damage.damageDealt
            val updated = CampaignStateEntity(
                campaignId = campaign.campaignId,
                year = campaign.year,
                isPrologue = campaign.isPrologue,
                startDate = campaign.startDate.toString(),
                endDate = campaign.endDate.toString(),
                bossMaxHp = campaign.bossMaxHp,
                damageDealtTotal = newDamageTotal,
                isCompleted = newDamageTotal >= campaign.bossMaxHp,
                lastCalibratedDate = today.toString(),
            )
            database.campaignStateDao().upsert(updated)
        }
        return damage
    }

    suspend fun undoCompletionToday(
        habitId: String,
        targetDate: LocalDate = currentLogicalDate(),
    ): Boolean {
        val today = currentLogicalDate()
        if (!ScheduleEvaluator.canToggle(targetDate, today)) {
            return false
        }

        val event = database.completionEventDao().getForHabitOnDate(habitId, today.toString())
            ?: return false

        val campaign = ensureActiveCampaignInitialized(today)
        database.withTransaction {
            database.completionEventDao().deleteForHabitOnDate(habitId, today.toString())
            val newDamageTotal = (campaign.damageDealtTotal - event.damageDealt).coerceAtLeast(0)
            val updated = CampaignStateEntity(
                campaignId = campaign.campaignId,
                year = campaign.year,
                isPrologue = campaign.isPrologue,
                startDate = campaign.startDate.toString(),
                endDate = campaign.endDate.toString(),
                bossMaxHp = campaign.bossMaxHp,
                damageDealtTotal = newDamageTotal,
                isCompleted = newDamageTotal >= campaign.bossMaxHp,
                lastCalibratedDate = today.toString(),
            )
            database.campaignStateDao().upsert(updated)
        }
        return true
    }

    suspend fun setGlobalPause(enabled: Boolean) {
        val today = currentLogicalDate()
        val activePause = database.pausePeriodDao().getActiveGlobalPause()
        if (enabled) {
            if (activePause == null) {
                database.pausePeriodDao().insert(
                    PausePeriodEntity(
                        id = UUID.randomUUID().toString(),
                        habitId = null,
                        startDate = today.toString(),
                        endDate = null,
                    ),
                )
            }
        } else if (activePause != null) {
            database.pausePeriodDao().closePause(activePause.id, today.minusDays(1).toString())
        }
        recalibrateBossHp(today)
    }

    suspend fun saveSrhiResponse(
        habitId: String,
        instrument: SrhiInstrument,
        itemScores: List<Int>,
        logicalDate: LocalDate = currentLogicalDate(),
    ): SrhiResponse {
        val normalized = SrhiScorer.score(itemScores, instrument)
        val entity = SrhiResponseEntity(
            id = UUID.randomUUID().toString(),
            habitId = habitId,
            instrument = instrument.name,
            logicalDate = logicalDate.toString(),
            itemScoresJson = json.encodeToString(itemScores),
            normalizedPercent = normalized,
        )
        database.srhiResponseDao().insert(entity)
        return entity.toDomain()
    }

    suspend fun recalibrateBossHp(today: LocalDate = currentLogicalDate()): CampaignState {
        val definitions = campaignRepository.loadAllCampaigns()
        val selected = CampaignSelector.selectCampaign(today, definitions)
            ?: definitions.lastOrNull()
            ?: error("No campaign definitions found in assets/campaigns/.")

        val existing = database.campaignStateDao().getById(selected.campaignId)
        val damageDealtTotal = existing?.damageDealtTotal ?: 0

        val allHabits = database.habitDao().getAll().map { it.toDomain() }
        val rulesByHabit = database.scheduleRuleDao().getAll()
            .map { it.toDomain() }
            .groupBy { it.habitId }
        val completionsByHabit = database.completionEventDao().getAll()
            .groupBy { it.habitId }
            .mapValues { (_, events) -> events.map { LocalDate.parse(it.logicalDate) }.toSet() }
        val pauses = database.pausePeriodDao().getAll().map { it.toDomain() }

        val newMaxHp = BossHpCalibrator.calibrate(
            damageDealtTotal = damageDealtTotal,
            today = today,
            endDate = selected.endDate,
            habits = allHabits,
            rulesByHabit = rulesByHabit,
            completionsByHabit = completionsByHabit,
            pauses = pauses,
        )

        val updated = CampaignStateEntity(
            campaignId = selected.campaignId,
            year = selected.startDate.year,
            isPrologue = selected.isPrologue,
            startDate = selected.startDate.toString(),
            endDate = selected.endDate.toString(),
            bossMaxHp = newMaxHp,
            damageDealtTotal = damageDealtTotal,
            isCompleted = damageDealtTotal >= newMaxHp,
            lastCalibratedDate = today.toString(),
        )
        database.campaignStateDao().upsert(updated)
        return updated.toDomain()
    }

    suspend fun exportBackupJson(appVersion: String = "1.0.0"): String {
        val prefs = userPreferences.preferences.first()
        val payload = backupManager.buildCurrentPayload(
            appVersion = appVersion,
            preferences = BackupPreferencesDto(
                themeMode = prefs.themeMode.name,
                notificationsEnabled = prefs.notificationsEnabled,
                digestHour = prefs.digestHour,
                digestMinute = prefs.digestMinute,
                activeCampaignId = prefs.activeCampaignId,
            ),
        )
        return backupManager.encodePayload(payload)
    }

    fun validateImportJson(rawJson: String): BackupValidationResult =
        SafBackupManager.validateBackupJson(rawJson)

    suspend fun applyMergedImport(
        payload: BackupPayload,
        appVersion: String = "1.0.0",
    ): com.habital.app.data.backup.MergeResult {
        val prefs = userPreferences.preferences.first()
        return backupManager.applyMergedImport(
            incoming = payload,
            appVersion = appVersion,
            localPreferences = BackupPreferencesDto(
                themeMode = prefs.themeMode.name,
                notificationsEnabled = prefs.notificationsEnabled,
                digestHour = prefs.digestHour,
                digestMinute = prefs.digestMinute,
                activeCampaignId = prefs.activeCampaignId,
            ),
        )
    }

    suspend fun applyValidatedImport(payload: BackupPayload) {
        backupManager.applyValidatedImport(payload)
        payload.preferences?.let { prefs ->
            val mode = ThemeMode.entries.firstOrNull { it.name == prefs.themeMode } ?: ThemeMode.SYSTEM
            userPreferences.setThemeMode(mode)
            userPreferences.setNotificationsEnabled(prefs.notificationsEnabled)
            userPreferences.setDigestTime(prefs.digestHour, prefs.digestMinute)
            userPreferences.setActiveCampaignId(prefs.activeCampaignId)
        }
    }

    private fun currentLogicalDate(): LocalDate =
        ScheduleEvaluator.logicalDate(Instant.now(), zoneIdProvider())

    private fun HabitEntity.toDomain(): Habit = Habit(
        id = id,
        title = title,
        description = description,
        categoryColorHex = categoryColorHex,
        iconKey = iconKey,
        isArchived = isArchived,
        createdAtDate = LocalDate.parse(createdAtDate),
        reminderHour = reminderHour,
        reminderMinute = reminderMinute,
        sortOrder = sortOrder,
    )

    private fun ScheduleRuleEntity.toDomain(): ScheduleRule = ScheduleRule(
        id = id,
        habitId = habitId,
        version = version,
        effectiveFromDate = LocalDate.parse(effectiveFromDate),
        type = ScheduleType.valueOf(type),
        intervalDays = intervalDays,
        intervalAnchorMode = intervalAnchorMode?.let { IntervalAnchorMode.valueOf(it) } ?: IntervalAnchorMode.FLOATING,
        anchorDate = LocalDate.parse(anchorDate),
        monthlyAnchorDay = monthlyAnchorDay,
        quotaTarget = quotaTarget,
        quotaWindowMode = quotaWindowMode?.let { QuotaWindowMode.valueOf(it) } ?: QuotaWindowMode.CALENDAR,
    )

    private fun CompletionEventEntity.toDomain(): CompletionEvent = CompletionEvent(
        id = id,
        habitId = habitId,
        logicalDate = LocalDate.parse(logicalDate),
        completedAtEpochMs = completedAtEpochMs,
        utcOffsetMinutes = utcOffsetMinutes,
        scheduleRuleId = scheduleRuleId,
        baseDamage = baseDamage,
        penaltyMultiplier = penaltyMultiplier,
        damageDealt = damageDealt,
        missedCountBeforeTap = missedCountBeforeTap,
    )

    private fun PausePeriodEntity.toDomain(): PausePeriod = PausePeriod(
        id = id,
        habitId = habitId,
        startDate = LocalDate.parse(startDate),
        endDate = endDate?.let { LocalDate.parse(it) },
    )

    private fun SrhiResponseEntity.toDomain(): SrhiResponse {
        val scores = runCatching {
            json.decodeFromString<List<Int>>(itemScoresJson)
        }.getOrDefault(emptyList())
        return SrhiResponse(
            id = id,
            habitId = habitId,
            instrument = SrhiInstrument.valueOf(instrument),
            logicalDate = LocalDate.parse(logicalDate),
            itemScores = scores,
            normalizedPercent = normalizedPercent,
        )
    }

    private fun CampaignStateEntity.toDomain(): CampaignState = CampaignState(
        campaignId = campaignId,
        year = year,
        isPrologue = isPrologue,
        startDate = LocalDate.parse(startDate),
        endDate = LocalDate.parse(endDate),
        bossMaxHp = bossMaxHp,
        damageDealtTotal = damageDealtTotal,
        isCompleted = isCompleted,
        lastCalibratedDate = LocalDate.parse(lastCalibratedDate),
    )
}
