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
import com.habital.app.data.local.SubTaskEntity
import com.habital.app.data.local.TaskEntity
import com.habital.app.data.preferences.UserPreferences
import com.habital.app.data.preferences.UserPreferencesData
import com.habital.app.domain.agent.AgentCommandBatch
import com.habital.app.domain.agent.AgentCommandType
import com.habital.app.domain.campaign.BossHpCalibrator
import com.habital.app.domain.campaign.CampaignSelector
import com.habital.app.domain.campaign.DamageCalculator
import com.habital.app.domain.campaign.DamageResult
import com.habital.app.domain.model.AvatarClass
import com.habital.app.domain.model.CampaignDefinition
import com.habital.app.domain.model.CampaignState
import com.habital.app.domain.model.CompletionEvent
import com.habital.app.domain.model.EquipmentSlot
import com.habital.app.domain.model.Habit
import com.habital.app.domain.model.HabitCategory
import com.habital.app.domain.model.HabitKind
import com.habital.app.domain.model.IntervalAnchorMode
import com.habital.app.domain.model.PausePeriod
import com.habital.app.domain.model.QuotaWindowMode
import com.habital.app.domain.model.ScheduleRule
import com.habital.app.domain.model.ScheduleType
import com.habital.app.domain.model.SrhiInstrument
import com.habital.app.domain.model.SrhiResponse
import com.habital.app.domain.model.SubTaskItem
import com.habital.app.domain.model.TaskItem
import com.habital.app.domain.model.ThemeMode
import com.habital.app.domain.scheduling.ScheduleEvaluator
import com.habital.app.domain.srhi.SrhiScorer
import com.habital.app.domain.tasks.TaskEngine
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

    val tasks: Flow<List<TaskItem>> = database.taskDao().observeAll().map { rows ->
        rows.map { it.toDomain() }
    }

    val subTasks: Flow<List<SubTaskItem>> = database.subTaskDao().observeAll().map { rows ->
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
        habitKind: HabitKind = HabitKind.BOOLEAN,
        category: HabitCategory = HabitCategory.GENERAL,
        targetValue: Double = 1.0,
        unitLabel: String = "",
        badHabitMaxDamage: Int = 10,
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
            habitKind = habitKind.name,
            category = category.name,
            targetValue = targetValue.coerceAtLeast(0.0),
            unitLabel = unitLabel.trim(),
            badHabitMaxDamage = badHabitMaxDamage.coerceAtLeast(1),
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
        habitKind: HabitKind? = null,
        category: HabitCategory? = null,
        targetValue: Double? = null,
        unitLabel: String? = null,
        badHabitMaxDamage: Int? = null,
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
                habitKind = habitKind?.name ?: current.habitKind,
                category = category?.name ?: current.category,
                targetValue = targetValue?.coerceAtLeast(0.0) ?: current.targetValue,
                unitLabel = unitLabel?.trim() ?: current.unitLabel,
                badHabitMaxDamage = badHabitMaxDamage?.coerceAtLeast(1) ?: current.badHabitMaxDamage,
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

    suspend fun deleteHabit(habitId: String) {
        val today = currentLogicalDate()
        database.withTransaction {
            database.taskDao().deleteByLinkedHabitId(habitId)
            database.completionEventDao().deleteByHabitId(habitId)
            database.scheduleRuleDao().deleteByHabitId(habitId)
            database.pausePeriodDao().deleteByHabitId(habitId)
            database.srhiResponseDao().deleteByHabitId(habitId)
            database.habitDao().deleteById(habitId)

            val remainingEvents = database.completionEventDao().getAll()
            val remainingTasks = database.taskDao().getAll()
            val states = database.campaignStateDao().getAll()
            for (state in states) {
                val start = LocalDate.parse(state.startDate)
                val end = LocalDate.parse(state.endDate)
                val eventDamage = remainingEvents.sumOf { evt ->
                    val date = LocalDate.parse(evt.logicalDate)
                    if (!date.isBefore(start) && !date.isAfter(end)) evt.damageDealt else 0
                }
                val minionDamage = remainingTasks.sumOf { task ->
                    if (task.isCompleted && task.linkedHabitId == null) {
                        val date = LocalDate.parse(task.createdAtDate)
                        if (!date.isBefore(start) && !date.isAfter(end)) task.damageDealt else 0
                    } else {
                        0
                    }
                }
                val recomputedDamage = eventDamage + minionDamage
                database.campaignStateDao().upsert(
                    state.copy(
                        damageDealtTotal = recomputedDamage,
                        isCompleted = recomputedDamage >= state.bossMaxHp,
                        lastCalibratedDate = today.toString(),
                    ),
                )
            }
        }
        recalibrateBossHp(today)
    }

    suspend fun resetProgressAndStreaks() {
        val today = currentLogicalDate()
        database.withTransaction {
            database.completionEventDao().deleteAll()
            database.srhiResponseDao().deleteAll()
            database.pausePeriodDao().deleteAll()
            val states = database.campaignStateDao().getAll()
            for (state in states) {
                database.campaignStateDao().upsert(
                    state.copy(
                        damageDealtTotal = 0,
                        isCompleted = false,
                        lastCalibratedDate = today.toString(),
                    ),
                )
            }
        }
        recalibrateBossHp(today)
    }

    suspend fun deleteAllLocalData() {
        database.withTransaction {
            database.subTaskDao().deleteAll()
            database.taskDao().deleteAll()
            database.completionEventDao().deleteAll()
            database.scheduleRuleDao().deleteAll()
            database.pausePeriodDao().deleteAll()
            database.srhiResponseDao().deleteAll()
            database.campaignStateDao().deleteAll()
            database.habitDao().deleteAll()
        }
        userPreferences.clearAll()
        ensureActiveCampaignInitialized(currentLogicalDate())
    }

    suspend fun completeHabitToday(
        habitId: String,
        targetDate: LocalDate = currentLogicalDate(),
        recordedValue: Double = 1.0,
        isRelapse: Boolean = false,
    ): DamageResult? {
        val today = currentLogicalDate()
        if (!ScheduleEvaluator.canToggle(targetDate, today)) {
            return null
        }

        val existing = database.completionEventDao().getForHabitOnDate(habitId, today.toString())
        if (existing != null) {
            return null
        }

        val habit = database.habitDao().getById(habitId)?.toDomain() ?: return null
        val allEvents = database.completionEventDao().getAll().map { it.toDomain() }
        val rules = database.scheduleRuleDao().getAll()
            .filter { it.habitId == habitId }
            .map { it.toDomain() }
        val completionDates = allEvents
            .filter { it.habitId == habitId && !it.isRelapse }
            .map { it.logicalDate }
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

        val equipmentMultiplier = 1.0
        val categoryMultiplier = habit.category.damageMultiplier
        val cleanStreakDay = if (habit.habitKind == HabitKind.BAD_HABIT) {
            if (isRelapse) 0 else cleanStreakDays(habitId, today.minusDays(1), allEvents) + 1
        } else {
            0
        }

        val allTasks = database.taskDao().getAll().map { it.toDomain() }
        val sealStatus = TaskEngine.evaluateBossSeal(habitId, today, allTasks)
        val isEarly = !dueStatus.isDue && dueStatus.isEarlyEligible

        val damage = DamageCalculator.calculate(
            rule = activeRule,
            missedCount = dueStatus.missedCount,
            category = habit.category,
            equipmentMultiplier = equipmentMultiplier,
            habitKind = habit.habitKind,
            targetValue = habit.targetValue,
            recordedValue = recordedValue,
            cleanStreakDay = cleanStreakDay,
            badHabitMaxDamage = habit.badHabitMaxDamage,
            isRelapse = isRelapse,
            isEarlyCompletion = isEarly,
            isBossSealed = sealStatus.isSealed,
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
            recordedValue = recordedValue,
            isRelapse = isRelapse,
            categoryMultiplier = categoryMultiplier,
            equipmentMultiplier = equipmentMultiplier,
            cleanStreakDay = cleanStreakDay,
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

    suspend fun setEquippedGear(slot: EquipmentSlot, gearId: String) {
        userPreferences.setEquippedGear(slot, gearId)
    }

    suspend fun setEquippedGear(slot: EquipmentSlot, gearId: String) {
        userPreferences.setEquippedGear(slot, gearId)
    }

    suspend fun createTask(
        title: String,
        notes: String = "",
        linkedHabitId: String? = null,
        dueDate: LocalDate? = null,
    ): TaskItem {
        val today = currentLogicalDate()
        val entity = TaskEntity(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            notes = notes.trim(),
            linkedHabitId = linkedHabitId?.takeIf { it.isNotBlank() },
            dueDate = dueDate?.toString(),
            isCompleted = false,
            completedAtEpochMs = null,
            createdAtDate = today.toString(),
            damageDealt = 0,
        )
        database.taskDao().upsert(entity)
        return entity.toDomain()
    }

    suspend fun toggleTaskCompleted(taskId: String): Int {
        val existing = database.taskDao().getById(taskId) ?: return 0
        val today = currentLogicalDate()
        val campaign = ensureActiveCampaignInitialized(today)

        return if (!existing.isCompleted) {
            val subTasks = database.subTaskDao().getForTask(taskId).map { it.toDomain() }
            val dmg = if (existing.linkedHabitId == null) {
                TaskEngine.minionDamage(subTasks.count { it.isCompleted })
            } else {
                0
            }
            val updatedTask = existing.copy(
                isCompleted = true,
                completedAtEpochMs = System.currentTimeMillis(),
                damageDealt = dmg,
            )
            database.withTransaction {
                database.taskDao().upsert(updatedTask)
                if (dmg > 0) {
                    val newTotal = campaign.damageDealtTotal + dmg
                    database.campaignStateDao().upsert(
                        CampaignStateEntity(
                            campaignId = campaign.campaignId,
                            year = campaign.year,
                            isPrologue = campaign.isPrologue,
                            startDate = campaign.startDate.toString(),
                            endDate = campaign.endDate.toString(),
                            bossMaxHp = campaign.bossMaxHp,
                            damageDealtTotal = newTotal,
                            isCompleted = newTotal >= campaign.bossMaxHp,
                            lastCalibratedDate = today.toString(),
                        ),
                    )
                }
            }
            dmg
        } else {
            val removedDmg = existing.damageDealt
            val updatedTask = existing.copy(
                isCompleted = false,
                completedAtEpochMs = null,
                damageDealt = 0,
            )
            database.withTransaction {
                database.taskDao().upsert(updatedTask)
                if (removedDmg > 0) {
                    val newTotal = (campaign.damageDealtTotal - removedDmg).coerceAtLeast(0)
                    database.campaignStateDao().upsert(
                        CampaignStateEntity(
                            campaignId = campaign.campaignId,
                            year = campaign.year,
                            isPrologue = campaign.isPrologue,
                            startDate = campaign.startDate.toString(),
                            endDate = campaign.endDate.toString(),
                            bossMaxHp = campaign.bossMaxHp,
                            damageDealtTotal = newTotal,
                            isCompleted = newTotal >= campaign.bossMaxHp,
                            lastCalibratedDate = today.toString(),
                        ),
                    )
                }
            }
            -removedDmg
        }
    }

    suspend fun deleteTask(taskId: String) {
        val existing = database.taskDao().getById(taskId) ?: return
        val today = currentLogicalDate()
        val campaign = ensureActiveCampaignInitialized(today)
        database.withTransaction {
            database.subTaskDao().deleteByTaskId(taskId)
            database.taskDao().deleteById(taskId)
            if (existing.isCompleted && existing.damageDealt > 0) {
                val newTotal = (campaign.damageDealtTotal - existing.damageDealt).coerceAtLeast(0)
                database.campaignStateDao().upsert(
                    CampaignStateEntity(
                        campaignId = campaign.campaignId,
                        year = campaign.year,
                        isPrologue = campaign.isPrologue,
                        startDate = campaign.startDate.toString(),
                        endDate = campaign.endDate.toString(),
                        bossMaxHp = campaign.bossMaxHp,
                        damageDealtTotal = newTotal,
                        isCompleted = newTotal >= campaign.bossMaxHp,
                        lastCalibratedDate = today.toString(),
                    ),
                )
            }
        }
    }

    suspend fun addSubTask(taskId: String, title: String): SubTaskItem {
        val existing = database.subTaskDao().getForTask(taskId)
        val nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val entity = SubTaskEntity(
            id = UUID.randomUUID().toString(),
            taskId = taskId,
            title = title.trim(),
            isCompleted = false,
            sortOrder = nextOrder,
        )
        database.subTaskDao().upsert(entity)
        return entity.toDomain()
    }

    suspend fun toggleSubTaskCompleted(subTaskId: String) {
        val existing = database.subTaskDao().getById(subTaskId) ?: return
        database.subTaskDao().upsert(existing.copy(isCompleted = !existing.isCompleted))
    }

    suspend fun deleteSubTask(subTaskId: String) {
        database.subTaskDao().deleteById(subTaskId)
    }

    suspend fun applyAgentCommandBatch(batch: AgentCommandBatch): Int {
        val today = currentLogicalDate()
        var appliedCount = 0

        database.withTransaction {
            val allHabits = database.habitDao().getAll().toMutableList()
            val allTasks = database.taskDao().getAll().toMutableList()

            for (action in batch.actions) {
                when (action.type) {
                    AgentCommandType.CREATE_HABIT -> {
                        val title = action.title.trim()
                        if (title.isEmpty()) continue
                        val habitId = UUID.randomUUID().toString()
                        val sortOrder = (allHabits.maxOfOrNull { it.sortOrder } ?: -1) + 1
                        val category = action.category
                        val kind = action.habitKind
                        val scheduleType = action.scheduleType
                        val desc = action.description.ifBlank { action.notes }.trim()
                        val habitEntity = HabitEntity(
                            id = habitId,
                            title = title,
                            description = desc,
                            categoryColorHex = "#1A7F64",
                            iconKey = "leaf",
                            isArchived = false,
                            createdAtDate = today.toString(),
                            reminderHour = null,
                            reminderMinute = null,
                            sortOrder = sortOrder,
                            habitKind = kind.name,
                            category = category.name,
                            targetValue = action.targetValue.coerceAtLeast(0.0),
                            unitLabel = action.unitLabel.trim(),
                            badHabitMaxDamage = 10,
                        )
                        val ruleEntity = ScheduleRuleEntity(
                            id = UUID.randomUUID().toString(),
                            habitId = habitId,
                            version = 1,
                            effectiveFromDate = today.toString(),
                            type = scheduleType.name,
                            intervalDays = action.intervalDays,
                            intervalAnchorMode = if (scheduleType == ScheduleType.EVERY_N_DAYS) {
                                IntervalAnchorMode.FLOATING.name
                            } else {
                                null
                            },
                            anchorDate = today.toString(),
                            monthlyAnchorDay = if (scheduleType == ScheduleType.MONTHLY_DAY) today.dayOfMonth else null,
                            quotaTarget = action.quotaTarget,
                            quotaWindowMode = if (scheduleType == ScheduleType.WEEKLY_QUOTA) {
                                QuotaWindowMode.CALENDAR.name
                            } else {
                                null
                            },
                        )
                        database.habitDao().insert(habitEntity)
                        database.scheduleRuleDao().insert(ruleEntity)
                        allHabits.add(habitEntity)
                        appliedCount += 1
                    }

                    AgentCommandType.CREATE_TASK -> {
                        val title = action.title.trim()
                        if (title.isEmpty()) continue
                        val linkedId = action.linkedHabitId?.takeIf { id ->
                            allHabits.any { it.id == id }
                        }
                        val taskId = UUID.randomUUID().toString()
                        val entity = TaskEntity(
                            id = taskId,
                            title = title,
                            notes = action.notes.trim(),
                            linkedHabitId = linkedId,
                            dueDate = action.dueDate?.toString(),
                            isCompleted = false,
                            completedAtEpochMs = null,
                            createdAtDate = today.toString(),
                            damageDealt = 0,
                        )
                        database.taskDao().upsert(entity)
                        allTasks.add(entity)
                        appliedCount += 1
                    }

                    AgentCommandType.ADD_SUBTASK -> {
                        val title = action.title.trim()
                        if (title.isEmpty()) continue
                        val targetTaskId = action.taskId?.takeIf { id ->
                            allTasks.any { it.id == id }
                        } ?: continue
                        val existingSubs = database.subTaskDao().getForTask(targetTaskId)
                        val nextOrder = (existingSubs.maxOfOrNull { it.sortOrder } ?: -1) + 1
                        database.subTaskDao().upsert(
                            SubTaskEntity(
                                id = UUID.randomUUID().toString(),
                                taskId = targetTaskId,
                                title = title,
                                isCompleted = false,
                                sortOrder = nextOrder,
                            ),
                        )
                        appliedCount += 1
                    }

                    AgentCommandType.COMPLETE_TASK -> {
                        val targetTask = action.taskId?.let { id ->
                            allTasks.firstOrNull { it.id == id }
                        } ?: continue
                        if (!targetTask.isCompleted) {
                            database.taskDao().upsert(
                                targetTask.copy(
                                    isCompleted = true,
                                    completedAtEpochMs = System.currentTimeMillis(),
                                ),
                            )
                            appliedCount += 1
                        }
                    }
                }
            }
        }

        if (appliedCount > 0) {
            recalibrateBossHp(today)
        }
        return appliedCount
    }

    suspend fun exportBackupJson(appVersion: String = "1.4.0"): String {
        val prefs = userPreferences.preferences.first()
        val payload = backupManager.buildCurrentPayload(
            appVersion = appVersion,
            preferences = BackupPreferencesDto(
                themeMode = prefs.themeMode.name,
                notificationsEnabled = prefs.notificationsEnabled,
                digestHour = prefs.digestHour,
                digestMinute = prefs.digestMinute,
                activeCampaignId = prefs.activeCampaignId,
                onboardingCompleted = prefs.onboardingCompleted,
                avatarName = prefs.avatarName,
                avatarClass = prefs.avatarClass.name,
                equippedWeaponId = prefs.equippedWeaponId,
                equippedArmorId = prefs.equippedArmorId,
                equippedRelicId = prefs.equippedRelicId,
            ),
        )
        return backupManager.encodePayload(payload)
    }

    fun validateImportJson(rawJson: String): BackupValidationResult =
        SafBackupManager.validateBackupJson(rawJson)

    suspend fun applyMergedImport(
        payload: BackupPayload,
        appVersion: String = "1.2.0",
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
                onboardingCompleted = prefs.onboardingCompleted,
                avatarName = prefs.avatarName,
                avatarClass = prefs.avatarClass.name,
                equippedWeaponId = prefs.equippedWeaponId,
                equippedArmorId = prefs.equippedArmorId,
                equippedRelicId = prefs.equippedRelicId,
            ),
        )
    }

    suspend fun applyValidatedImport(payload: BackupPayload) {
        backupManager.applyValidatedImport(payload)
        payload.preferences?.let { prefs ->
            val mode = ThemeMode.entries.firstOrNull { it.name == prefs.themeMode } ?: ThemeMode.SYSTEM
            val avatarClass = AvatarClass.entries.firstOrNull { it.name == prefs.avatarClass } ?: AvatarClass.SCOUT
            userPreferences.setThemeMode(mode)
            userPreferences.setNotificationsEnabled(prefs.notificationsEnabled)
            userPreferences.setDigestTime(prefs.digestHour, prefs.digestMinute)
            userPreferences.setActiveCampaignId(prefs.activeCampaignId)
            userPreferences.setOnboardingCompleted(prefs.onboardingCompleted)
            userPreferences.setAvatarName(prefs.avatarName)
            userPreferences.setAvatarClass(avatarClass)
            userPreferences.setEquippedGear(EquipmentSlot.WEAPON, prefs.equippedWeaponId)
            userPreferences.setEquippedGear(EquipmentSlot.ARMOR, prefs.equippedArmorId)
            userPreferences.setEquippedGear(EquipmentSlot.RELIC, prefs.equippedRelicId)
        }
    }

    fun cleanStreakDays(
        habitId: String,
        asOfDate: LocalDate,
        events: List<CompletionEvent>,
    ): Int {
        val byDate = events
            .filter { it.habitId == habitId }
            .associateBy { it.logicalDate }
        var streak = 0
        var cursor = asOfDate
        while (true) {
            val evt = byDate[cursor] ?: break
            if (evt.isRelapse) break
            streak += 1
            cursor = cursor.minusDays(1)
        }
        return streak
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
        habitKind = runCatching { HabitKind.valueOf(habitKind) }.getOrDefault(HabitKind.BOOLEAN),
        category = runCatching { HabitCategory.valueOf(category) }.getOrDefault(HabitCategory.GENERAL),
        targetValue = targetValue,
        unitLabel = unitLabel,
        badHabitMaxDamage = badHabitMaxDamage,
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
        recordedValue = recordedValue,
        isRelapse = isRelapse,
        categoryMultiplier = categoryMultiplier,
        equipmentMultiplier = equipmentMultiplier,
        cleanStreakDay = cleanStreakDay,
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

    private fun TaskEntity.toDomain(): TaskItem = TaskItem(
        id = id,
        title = title,
        notes = notes,
        linkedHabitId = linkedHabitId,
        dueDate = dueDate?.let { LocalDate.parse(it) },
        isCompleted = isCompleted,
        completedAtEpochMs = completedAtEpochMs,
        createdAtDate = LocalDate.parse(createdAtDate),
        damageDealt = damageDealt,
    )

    private fun SubTaskEntity.toDomain(): SubTaskItem = SubTaskItem(
        id = id,
        taskId = taskId,
        title = title,
        isCompleted = isCompleted,
        sortOrder = sortOrder,
    )
}
