package com.habital.app.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.habital.app.data.local.CampaignStateEntity
import com.habital.app.data.local.CompletionEventEntity
import com.habital.app.data.local.HabitEntity
import com.habital.app.data.local.HabitalDatabase
import com.habital.app.data.local.PausePeriodEntity
import com.habital.app.data.local.ScheduleRuleEntity
import com.habital.app.data.local.SrhiResponseEntity
import com.habital.app.data.local.SubTaskEntity
import com.habital.app.data.local.TaskEntity
import com.habital.app.domain.model.IntervalAnchorMode
import com.habital.app.domain.model.QuotaWindowMode
import com.habital.app.domain.model.ScheduleType
import com.habital.app.domain.model.SrhiInstrument
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.OutputStream
import java.time.LocalDate

@Serializable
data class BackupHabitDto(
    val id: String,
    val title: String,
    val description: String = "",
    val categoryColorHex: String,
    val iconKey: String = "leaf",
    val isArchived: Boolean = false,
    val createdAtDate: String,
    val reminderHour: Int? = null,
    val reminderMinute: Int? = null,
    val sortOrder: Int = 0,
    val habitKind: String = "BOOLEAN",
    val category: String = "GENERAL",
    val targetValue: Double = 1.0,
    val unitLabel: String = "",
    val badHabitMaxDamage: Int = 10,
)

@Serializable
data class BackupScheduleRuleDto(
    val id: String,
    val habitId: String,
    val version: Int,
    val effectiveFromDate: String,
    val type: String,
    val intervalDays: Int? = null,
    val intervalAnchorMode: String? = null,
    val anchorDate: String,
    val monthlyAnchorDay: Int? = null,
    val quotaTarget: Int? = null,
    val quotaWindowMode: String? = null,
)

@Serializable
data class BackupCompletionEventDto(
    val id: String,
    val habitId: String,
    val logicalDate: String,
    val completedAtEpochMs: Long,
    val utcOffsetMinutes: Int,
    val scheduleRuleId: String,
    val baseDamage: Double,
    val penaltyMultiplier: Double,
    val damageDealt: Int,
    val missedCountBeforeTap: Int,
    val recordedValue: Double = 1.0,
    val isRelapse: Boolean = false,
    val categoryMultiplier: Double = 1.0,
    val equipmentMultiplier: Double = 1.0,
    val cleanStreakDay: Int = 0,
)

@Serializable
data class BackupPausePeriodDto(
    val id: String,
    val habitId: String? = null,
    val startDate: String,
    val endDate: String? = null,
)

@Serializable
data class BackupSrhiResponseDto(
    val id: String,
    val habitId: String,
    val instrument: String,
    val logicalDate: String,
    val itemScores: List<Int>,
    val normalizedPercent: Double,
)

@Serializable
data class BackupCampaignStateDto(
    val campaignId: String,
    val year: Int,
    val isPrologue: Boolean,
    val startDate: String,
    val endDate: String,
    val bossMaxHp: Int,
    val damageDealtTotal: Int,
    val isCompleted: Boolean,
    val lastCalibratedDate: String,
)

@Serializable
data class BackupPreferencesDto(
    val themeMode: String = "SYSTEM",
    val notificationsEnabled: Boolean = false,
    val digestHour: Int = 20,
    val digestMinute: Int = 0,
    val activeCampaignId: String? = null,
    val onboardingCompleted: Boolean = false,
    val avatarName: String = "Traveler",
    val avatarClass: String = "SCOUT",
    val equippedWeaponId: String = "oak_staff",
    val equippedArmorId: String = "traveler_tunic",
    val equippedRelicId: String = "brass_lantern",
)

@Serializable
data class BackupTaskDto(
    val id: String,
    val title: String,
    val notes: String = "",
    val linkedHabitId: String? = null,
    val dueDate: String? = null,
    val isCompleted: Boolean = false,
    val completedAtEpochMs: Long? = null,
    val createdAtDate: String,
    val damageDealt: Int = 0,
)

@Serializable
data class BackupSubTaskDto(
    val id: String,
    val taskId: String,
    val title: String,
    val isCompleted: Boolean = false,
    val sortOrder: Int = 0,
)

@Serializable
data class BackupPayload(
    val schemaVersion: Int,
    val exportedAtEpochMs: Long,
    val appVersion: String,
    val habits: List<BackupHabitDto> = emptyList(),
    val scheduleRules: List<BackupScheduleRuleDto> = emptyList(),
    val completionEvents: List<BackupCompletionEventDto> = emptyList(),
    val pausePeriods: List<BackupPausePeriodDto> = emptyList(),
    val srhiResponses: List<BackupSrhiResponseDto> = emptyList(),
    val campaignStates: List<BackupCampaignStateDto> = emptyList(),
    val tasks: List<BackupTaskDto> = emptyList(),
    val subTasks: List<BackupSubTaskDto> = emptyList(),
    val preferences: BackupPreferencesDto? = null,
)

data class BackupSummary(
    val habitCount: Int,
    val scheduleRuleCount: Int,
    val completionEventCount: Int,
    val srhiResponseCount: Int,
    val pausePeriodCount: Int,
    val campaignYears: List<Int>,
    val exportedAtEpochMs: Long,
)

sealed class BackupValidationResult {
    data class Valid(
        val payload: BackupPayload,
        val summary: BackupSummary,
    ) : BackupValidationResult()

    data class Invalid(
        val reason: String,
    ) : BackupValidationResult()
}

class SafBackupManager(
    private val database: HabitalDatabase? = null,
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodePayload(payload: BackupPayload): String = json.encodeToString(payload)

    suspend fun exportToStream(
        outputStream: OutputStream,
        appVersion: String = "1.0.0",
        preferences: BackupPreferencesDto? = null,
    ) {
        val payload = buildCurrentPayload(appVersion = appVersion, preferences = preferences)
        val encoded = encodePayload(payload)
        outputStream.use { stream ->
            stream.write(encoded.toByteArray(Charsets.UTF_8))
            stream.flush()
        }
    }

    suspend fun exportToUri(
        context: Context,
        uri: Uri,
        appVersion: String = "1.0.0",
        preferences: BackupPreferencesDto? = null,
    ) {
        val stream = context.contentResolver.openOutputStream(uri)
            ?: error("Could not open selected file for writing.")
        exportToStream(stream, appVersion = appVersion, preferences = preferences)
    }

    fun readJsonFromUri(context: Context, uri: Uri): String {
        val input = context.contentResolver.openInputStream(uri)
            ?: error("Could not open selected backup file.")
        return input.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    suspend fun buildCurrentPayload(
        appVersion: String = "1.0.0",
        preferences: BackupPreferencesDto? = null,
    ): BackupPayload {
        val db = requireNotNull(database) { "HabitalDatabase is required for export." }
        return BackupPayload(
            schemaVersion = SUPPORTED_SCHEMA_VERSION,
            exportedAtEpochMs = System.currentTimeMillis(),
            appVersion = appVersion,
            habits = db.habitDao().getAll().map {
                BackupHabitDto(
                    id = it.id,
                    title = it.title,
                    description = it.description,
                    categoryColorHex = it.categoryColorHex,
                    iconKey = it.iconKey,
                    isArchived = it.isArchived,
                    createdAtDate = it.createdAtDate,
                    reminderHour = it.reminderHour,
                    reminderMinute = it.reminderMinute,
                    sortOrder = it.sortOrder,
                    habitKind = it.habitKind,
                    category = it.category,
                    targetValue = it.targetValue,
                    unitLabel = it.unitLabel,
                    badHabitMaxDamage = it.badHabitMaxDamage,
                )
            },
            scheduleRules = db.scheduleRuleDao().getAll().map {
                BackupScheduleRuleDto(
                    id = it.id,
                    habitId = it.habitId,
                    version = it.version,
                    effectiveFromDate = it.effectiveFromDate,
                    type = it.type,
                    intervalDays = it.intervalDays,
                    intervalAnchorMode = it.intervalAnchorMode,
                    anchorDate = it.anchorDate,
                    monthlyAnchorDay = it.monthlyAnchorDay,
                    quotaTarget = it.quotaTarget,
                    quotaWindowMode = it.quotaWindowMode,
                )
            },
            completionEvents = db.completionEventDao().getAll().map {
                BackupCompletionEventDto(
                    id = it.id,
                    habitId = it.habitId,
                    logicalDate = it.logicalDate,
                    completedAtEpochMs = it.completedAtEpochMs,
                    utcOffsetMinutes = it.utcOffsetMinutes,
                    scheduleRuleId = it.scheduleRuleId,
                    baseDamage = it.baseDamage,
                    penaltyMultiplier = it.penaltyMultiplier,
                    damageDealt = it.damageDealt,
                    missedCountBeforeTap = it.missedCountBeforeTap,
                    recordedValue = it.recordedValue,
                    isRelapse = it.isRelapse,
                    categoryMultiplier = it.categoryMultiplier,
                    equipmentMultiplier = it.equipmentMultiplier,
                    cleanStreakDay = it.cleanStreakDay,
                )
            },
            pausePeriods = db.pausePeriodDao().getAll().map {
                BackupPausePeriodDto(
                    id = it.id,
                    habitId = it.habitId,
                    startDate = it.startDate,
                    endDate = it.endDate,
                )
            },
            srhiResponses = db.srhiResponseDao().getAll().map {
                val parsedScores = runCatching {
                    json.decodeFromString<List<Int>>(it.itemScoresJson)
                }.getOrDefault(emptyList())
                BackupSrhiResponseDto(
                    id = it.id,
                    habitId = it.habitId,
                    instrument = it.instrument,
                    logicalDate = it.logicalDate,
                    itemScores = parsedScores,
                    normalizedPercent = it.normalizedPercent,
                )
            },
            campaignStates = db.campaignStateDao().getAll().map {
                BackupCampaignStateDto(
                    campaignId = it.campaignId,
                    year = it.year,
                    isPrologue = it.isPrologue,
                    startDate = it.startDate,
                    endDate = it.endDate,
                    bossMaxHp = it.bossMaxHp,
                    damageDealtTotal = it.damageDealtTotal,
                    isCompleted = it.isCompleted,
                    lastCalibratedDate = it.lastCalibratedDate,
                )
            },
            tasks = db.taskDao().getAll().map {
                BackupTaskDto(
                    id = it.id,
                    title = it.title,
                    notes = it.notes,
                    linkedHabitId = it.linkedHabitId,
                    dueDate = it.dueDate,
                    isCompleted = it.isCompleted,
                    completedAtEpochMs = it.completedAtEpochMs,
                    createdAtDate = it.createdAtDate,
                    damageDealt = it.damageDealt,
                )
            },
            subTasks = db.subTaskDao().getAll().map {
                BackupSubTaskDto(
                    id = it.id,
                    taskId = it.taskId,
                    title = it.title,
                    isCompleted = it.isCompleted,
                    sortOrder = it.sortOrder,
                )
            },
            preferences = preferences,
        )
    }

    suspend fun applyMergedImport(
        incoming: BackupPayload,
        appVersion: String = "1.0.0",
        localPreferences: BackupPreferencesDto? = null,
    ): MergeResult {
        val local = buildCurrentPayload(appVersion = appVersion, preferences = localPreferences)
        val merged = BackupMerger.merge(local = local, incoming = incoming)
        applyValidatedImport(merged.payload)
        return merged
    }

    suspend fun applyValidatedImport(payload: BackupPayload) {
        val db = requireNotNull(database) { "HabitalDatabase is required for import." }
        val habitEntities = payload.habits.map {
            HabitEntity(
                id = it.id,
                title = it.title,
                description = it.description,
                categoryColorHex = it.categoryColorHex,
                iconKey = it.iconKey,
                isArchived = it.isArchived,
                createdAtDate = it.createdAtDate,
                reminderHour = it.reminderHour,
                reminderMinute = it.reminderMinute,
                sortOrder = it.sortOrder,
                habitKind = it.habitKind,
                category = it.category,
                targetValue = it.targetValue,
                unitLabel = it.unitLabel,
                badHabitMaxDamage = it.badHabitMaxDamage,
            )
        }
        val ruleEntities = payload.scheduleRules.map {
            ScheduleRuleEntity(
                id = it.id,
                habitId = it.habitId,
                version = it.version,
                effectiveFromDate = it.effectiveFromDate,
                type = it.type,
                intervalDays = it.intervalDays,
                intervalAnchorMode = it.intervalAnchorMode,
                anchorDate = it.anchorDate,
                monthlyAnchorDay = it.monthlyAnchorDay,
                quotaTarget = it.quotaTarget,
                quotaWindowMode = it.quotaWindowMode,
            )
        }
        val eventEntities = payload.completionEvents.map {
            CompletionEventEntity(
                id = it.id,
                habitId = it.habitId,
                logicalDate = it.logicalDate,
                completedAtEpochMs = it.completedAtEpochMs,
                utcOffsetMinutes = it.utcOffsetMinutes,
                scheduleRuleId = it.scheduleRuleId,
                baseDamage = it.baseDamage,
                penaltyMultiplier = it.penaltyMultiplier,
                damageDealt = it.damageDealt,
                missedCountBeforeTap = it.missedCountBeforeTap,
                recordedValue = it.recordedValue,
                isRelapse = it.isRelapse,
                categoryMultiplier = it.categoryMultiplier,
                equipmentMultiplier = it.equipmentMultiplier,
                cleanStreakDay = it.cleanStreakDay,
            )
        }
        val pauseEntities = payload.pausePeriods.map {
            PausePeriodEntity(
                id = it.id,
                habitId = it.habitId,
                startDate = it.startDate,
                endDate = it.endDate,
            )
        }
        val srhiEntities = payload.srhiResponses.map {
            SrhiResponseEntity(
                id = it.id,
                habitId = it.habitId,
                instrument = it.instrument,
                logicalDate = it.logicalDate,
                itemScoresJson = json.encodeToString(it.itemScores),
                normalizedPercent = it.normalizedPercent,
            )
        }
        val campaignEntities = payload.campaignStates.map {
            CampaignStateEntity(
                campaignId = it.campaignId,
                year = it.year,
                isPrologue = it.isPrologue,
                startDate = it.startDate,
                endDate = it.endDate,
                bossMaxHp = it.bossMaxHp,
                damageDealtTotal = it.damageDealtTotal,
                isCompleted = it.isCompleted,
                lastCalibratedDate = it.lastCalibratedDate,
            )
        }
        val taskEntities = payload.tasks.map {
            TaskEntity(
                id = it.id,
                title = it.title,
                notes = it.notes,
                linkedHabitId = it.linkedHabitId,
                dueDate = it.dueDate,
                isCompleted = it.isCompleted,
                completedAtEpochMs = it.completedAtEpochMs,
                createdAtDate = it.createdAtDate,
                damageDealt = it.damageDealt,
            )
        }
        val subTaskEntities = payload.subTasks.map {
            SubTaskEntity(
                id = it.id,
                taskId = it.taskId,
                title = it.title,
                isCompleted = it.isCompleted,
                sortOrder = it.sortOrder,
            )
        }

        db.withTransaction {
            db.subTaskDao().deleteAll()
            db.taskDao().deleteAll()
            db.completionEventDao().deleteAll()
            db.scheduleRuleDao().deleteAll()
            db.pausePeriodDao().deleteAll()
            db.srhiResponseDao().deleteAll()
            db.campaignStateDao().deleteAll()
            db.habitDao().deleteAll()

            db.habitDao().insertAll(habitEntities)
            db.scheduleRuleDao().insertAll(ruleEntities)
            db.completionEventDao().insertAll(eventEntities)
            db.pausePeriodDao().insertAll(pauseEntities)
            db.srhiResponseDao().insertAll(srhiEntities)
            db.campaignStateDao().insertAll(campaignEntities)
            db.taskDao().insertAll(taskEntities)
            db.subTaskDao().insertAll(subTaskEntities)
        }
    }

    companion object {
        const val MIN_SUPPORTED_SCHEMA_VERSION = 1
        const val SUPPORTED_SCHEMA_VERSION = 3

        private val parser = Json {
            ignoreUnknownKeys = true
        }

        fun validateBackupJson(rawJson: String): BackupValidationResult {
            if (rawJson.isBlank()) {
                return BackupValidationResult.Invalid("Backup file is empty.")
            }

            val payload = try {
                parser.decodeFromString<BackupPayload>(rawJson)
            } catch (e: Exception) {
                return BackupValidationResult.Invalid("Invalid JSON format: ${e.message ?: "parse error"}")
            }

            if (payload.schemaVersion !in MIN_SUPPORTED_SCHEMA_VERSION..SUPPORTED_SCHEMA_VERSION) {
                return BackupValidationResult.Invalid(
                    "Unsupported backup schema version ${payload.schemaVersion}. Expected $MIN_SUPPORTED_SCHEMA_VERSION or $SUPPORTED_SCHEMA_VERSION.",
                )
            }

            if (payload.appVersion.isBlank()) {
                return BackupValidationResult.Invalid("Missing appVersion field.")
            }

            val habitIds = mutableSetOf<String>()
            for (habit in payload.habits) {
                if (habit.id.isBlank()) return BackupValidationResult.Invalid("Habit has an empty id.")
                if (habit.title.isBlank()) return BackupValidationResult.Invalid("Habit ${habit.id} has an empty title.")
                if (!habitIds.add(habit.id)) {
                    return BackupValidationResult.Invalid("Duplicate habit id: ${habit.id}.")
                }
                if (!isValidIsoDate(habit.createdAtDate)) {
                    return BackupValidationResult.Invalid("Habit ${habit.id} has invalid createdAtDate.")
                }
            }

            val validScheduleTypes = ScheduleType.entries.map { it.name }.toSet()
            val validAnchorModes = IntervalAnchorMode.entries.map { it.name }.toSet()
            val validWindowModes = QuotaWindowMode.entries.map { it.name }.toSet()

            val ruleIds = mutableSetOf<String>()
            val habitVersions = mutableSetOf<Pair<String, Int>>()
            for (rule in payload.scheduleRules) {
                if (rule.id.isBlank()) return BackupValidationResult.Invalid("Schedule rule has an empty id.")
                if (!ruleIds.add(rule.id)) {
                    return BackupValidationResult.Invalid("Duplicate schedule rule id: ${rule.id}.")
                }
                if (rule.habitId !in habitIds) {
                    return BackupValidationResult.Invalid("Schedule rule ${rule.id} references unknown habit ${rule.habitId}.")
                }
                if (!habitVersions.add(rule.habitId to rule.version)) {
                    return BackupValidationResult.Invalid("Duplicate rule version ${rule.version} for habit ${rule.habitId}.")
                }
                if (!isValidIsoDate(rule.effectiveFromDate) || !isValidIsoDate(rule.anchorDate)) {
                    return BackupValidationResult.Invalid("Schedule rule ${rule.id} has an invalid date.")
                }
                if (rule.type !in validScheduleTypes) {
                    return BackupValidationResult.Invalid("Schedule rule ${rule.id} has unknown type ${rule.type}.")
                }
                if (rule.intervalAnchorMode != null && rule.intervalAnchorMode !in validAnchorModes) {
                    return BackupValidationResult.Invalid("Schedule rule ${rule.id} has unknown intervalAnchorMode.")
                }
                if (rule.quotaWindowMode != null && rule.quotaWindowMode !in validWindowModes) {
                    return BackupValidationResult.Invalid("Schedule rule ${rule.id} has unknown quotaWindowMode.")
                }
            }

            val eventIds = mutableSetOf<String>()
            val habitDateKeys = mutableSetOf<Pair<String, String>>()
            for (event in payload.completionEvents) {
                if (event.id.isBlank()) return BackupValidationResult.Invalid("Completion event has an empty id.")
                if (!eventIds.add(event.id)) {
                    return BackupValidationResult.Invalid("Duplicate completion event id: ${event.id}.")
                }
                if (event.habitId !in habitIds) {
                    return BackupValidationResult.Invalid("Completion event ${event.id} references unknown habit ${event.habitId}.")
                }
                if (event.scheduleRuleId !in ruleIds) {
                    return BackupValidationResult.Invalid("Completion event ${event.id} references unknown rule ${event.scheduleRuleId}.")
                }
                if (!isValidIsoDate(event.logicalDate)) {
                    return BackupValidationResult.Invalid("Completion event ${event.id} has invalid logicalDate.")
                }
                if (!habitDateKeys.add(event.habitId to event.logicalDate)) {
                    return BackupValidationResult.Invalid(
                        "Duplicate completion event for habit ${event.habitId} on ${event.logicalDate}.",
                    )
                }
            }

            val pauseIds = mutableSetOf<String>()
            for (pause in payload.pausePeriods) {
                if (pause.id.isBlank()) return BackupValidationResult.Invalid("Pause period has an empty id.")
                if (!pauseIds.add(pause.id)) {
                    return BackupValidationResult.Invalid("Duplicate pause period id: ${pause.id}.")
                }
                if (pause.habitId != null && pause.habitId !in habitIds) {
                    return BackupValidationResult.Invalid("Pause period ${pause.id} references unknown habit ${pause.habitId}.")
                }
                if (!isValidIsoDate(pause.startDate)) {
                    return BackupValidationResult.Invalid("Pause period ${pause.id} has invalid startDate.")
                }
                if (pause.endDate != null && !isValidIsoDate(pause.endDate)) {
                    return BackupValidationResult.Invalid("Pause period ${pause.id} has invalid endDate.")
                }
            }

            val validInstruments = SrhiInstrument.entries.map { it.name }.toSet()
            val srhiIds = mutableSetOf<String>()
            for (resp in payload.srhiResponses) {
                if (resp.id.isBlank()) return BackupValidationResult.Invalid("SRHI response has an empty id.")
                if (!srhiIds.add(resp.id)) {
                    return BackupValidationResult.Invalid("Duplicate SRHI response id: ${resp.id}.")
                }
                if (resp.habitId !in habitIds) {
                    return BackupValidationResult.Invalid("SRHI response ${resp.id} references unknown habit ${resp.habitId}.")
                }
                if (resp.instrument !in validInstruments) {
                    return BackupValidationResult.Invalid("SRHI response ${resp.id} has unknown instrument ${resp.instrument}.")
                }
                if (!isValidIsoDate(resp.logicalDate)) {
                    return BackupValidationResult.Invalid("SRHI response ${resp.id} has invalid logicalDate.")
                }
                if (resp.itemScores.any { it !in 1..5 }) {
                    return BackupValidationResult.Invalid("SRHI response ${resp.id} contains scores outside 1..5.")
                }
            }

            val campaignIds = mutableSetOf<String>()
            for (campaign in payload.campaignStates) {
                if (campaign.campaignId.isBlank()) {
                    return BackupValidationResult.Invalid("Campaign state has an empty campaignId.")
                }
                if (!campaignIds.add(campaign.campaignId)) {
                    return BackupValidationResult.Invalid("Duplicate campaignId: ${campaign.campaignId}.")
                }
                if (!isValidIsoDate(campaign.startDate) || !isValidIsoDate(campaign.endDate) || !isValidIsoDate(campaign.lastCalibratedDate)) {
                    return BackupValidationResult.Invalid("Campaign ${campaign.campaignId} has an invalid date.")
                }
                if (campaign.bossMaxHp < 1) {
                    return BackupValidationResult.Invalid("Campaign ${campaign.campaignId} has invalid bossMaxHp.")
                }
            }

            val taskIds = mutableSetOf<String>()
            for (task in payload.tasks) {
                if (task.id.isBlank()) return BackupValidationResult.Invalid("Task has an empty id.")
                if (task.title.isBlank()) return BackupValidationResult.Invalid("Task ${task.id} has an empty title.")
                if (!taskIds.add(task.id)) return BackupValidationResult.Invalid("Duplicate task id: ${task.id}.")
                if (task.linkedHabitId != null && task.linkedHabitId !in habitIds) {
                    return BackupValidationResult.Invalid("Task ${task.id} references unknown habit ${task.linkedHabitId}.")
                }
                if (!isValidIsoDate(task.createdAtDate)) {
                    return BackupValidationResult.Invalid("Task ${task.id} has invalid createdAtDate.")
                }
                if (task.dueDate != null && !isValidIsoDate(task.dueDate)) {
                    return BackupValidationResult.Invalid("Task ${task.id} has invalid dueDate.")
                }
            }

            val subTaskIds = mutableSetOf<String>()
            for (subTask in payload.subTasks) {
                if (subTask.id.isBlank()) return BackupValidationResult.Invalid("Sub-task has an empty id.")
                if (subTask.title.isBlank()) return BackupValidationResult.Invalid("Sub-task ${subTask.id} has an empty title.")
                if (!subTaskIds.add(subTask.id)) return BackupValidationResult.Invalid("Duplicate sub-task id: ${subTask.id}.")
                if (subTask.taskId !in taskIds) {
                    return BackupValidationResult.Invalid("Sub-task ${subTask.id} references unknown task ${subTask.taskId}.")
                }
            }

            val summary = BackupSummary(
                habitCount = payload.habits.size,
                scheduleRuleCount = payload.scheduleRules.size,
                completionEventCount = payload.completionEvents.size,
                srhiResponseCount = payload.srhiResponses.size,
                pausePeriodCount = payload.pausePeriods.size,
                campaignYears = payload.campaignStates.map { it.year }.distinct().sorted(),
                exportedAtEpochMs = payload.exportedAtEpochMs,
            )
            return BackupValidationResult.Valid(payload = payload, summary = summary)
        }

        private fun isValidIsoDate(value: String): Boolean =
            runCatching { LocalDate.parse(value) }.isSuccess
    }
}
