package com.habital.app.domain.agent

import com.habital.app.domain.model.Habit
import com.habital.app.domain.model.HabitCategory
import com.habital.app.domain.model.HabitKind
import com.habital.app.domain.model.ScheduleType
import com.habital.app.domain.model.TaskItem
import java.time.LocalDate
import java.time.format.DateTimeParseException

enum class AgentCommandType {
    CREATE_HABIT,
    CREATE_TASK,
    ADD_SUBTASK,
    COMPLETE_TASK
}

data class AgentAction(
    val type: AgentCommandType,
    val title: String = "",
    val notes: String = "",
    val description: String = "",
    val category: HabitCategory = HabitCategory.GENERAL,
    val habitKind: HabitKind = HabitKind.BOOLEAN,
    val scheduleType: ScheduleType = ScheduleType.DAILY,
    val intervalDays: Int? = null,
    val quotaTarget: Int? = null,
    val targetValue: Double = 1.0,
    val unitLabel: String = "",
    val linkedHabitId: String? = null,
    val taskId: String? = null,
    val dueDate: LocalDate? = null
)

data class AgentCommandBatch(
    val schemaVersion: Int = AgentBridgeSchema.SCHEMA_VERSION,
    val actions: List<AgentAction>,
    val format: String = AgentBridgeSchema.FORMAT_ID
)

sealed class AgentValidationResult {
    data class Valid(val batch: AgentCommandBatch, val summary: String) : AgentValidationResult()
    data class Invalid(val reason: String) : AgentValidationResult()
}

object AgentBridgeSchema {
    const val FORMAT_ID: String = "habital_agent_v1"
    const val SCHEMA_VERSION: Int = 1
    const val MAX_ACTIONS_PER_BATCH: Int = 25
    const val MAX_TITLE_LENGTH: Int = 80

    fun validateBatch(batch: AgentCommandBatch): AgentValidationResult {
        if (batch.format != FORMAT_ID) {
            return AgentValidationResult.Invalid("Unsupported format '${batch.format}'. Expected '$FORMAT_ID'.")
        }
        if (batch.schemaVersion != SCHEMA_VERSION) {
            return AgentValidationResult.Invalid("Unsupported schemaVersion ${batch.schemaVersion}. Expected $SCHEMA_VERSION.")
        }
        if (batch.actions.isEmpty()) {
            return AgentValidationResult.Invalid("Command batch has no actions.")
        }
        if (batch.actions.size > MAX_ACTIONS_PER_BATCH) {
            return AgentValidationResult.Invalid("Too many actions (${batch.actions.size}). Max is $MAX_ACTIONS_PER_BATCH.")
        }

        val counts = mutableMapOf<AgentCommandType, Int>()
        for ((index, action) in batch.actions.withIndex()) {
            val label = "Action #${index + 1} (${action.type})"
            when (action.type) {
                AgentCommandType.CREATE_HABIT -> {
                    val titleError = validateTitle(action.title, label)
                    if (titleError != null) return AgentValidationResult.Invalid(titleError)
                    if (action.scheduleType == ScheduleType.EVERY_N_DAYS) {
                        val days = action.intervalDays
                        if (days == null || days < 1 || days > 365) {
                            return AgentValidationResult.Invalid("$label requires intervalDays in 1..365.")
                        }
                    }
                    if (action.scheduleType == ScheduleType.WEEKLY_QUOTA || action.scheduleType == ScheduleType.MONTHLY_QUOTA) {
                        val quota = action.quotaTarget
                        if (quota == null || quota < 1 || quota > 31) {
                            return AgentValidationResult.Invalid("$label requires quotaTarget in 1..31.")
                        }
                    }
                    if (action.habitKind == HabitKind.NUMERIC && (action.targetValue <= 0.0 || action.targetValue.isNaN() || action.targetValue.isInfinite())) {
                        return AgentValidationResult.Invalid("$label requires positive numeric targetValue.")
                    }
                }

                AgentCommandType.CREATE_TASK -> {
                    val titleError = validateTitle(action.title, label)
                    if (titleError != null) return AgentValidationResult.Invalid(titleError)
                }

                AgentCommandType.ADD_SUBTASK -> {
                    val titleError = validateTitle(action.title, label)
                    if (titleError != null) return AgentValidationResult.Invalid(titleError)
                    if (action.taskId.isNullOrBlank()) {
                        return AgentValidationResult.Invalid("$label requires a non-blank taskId.")
                    }
                }

                AgentCommandType.COMPLETE_TASK -> {
                    if (action.taskId.isNullOrBlank()) {
                        return AgentValidationResult.Invalid("$label requires a non-blank taskId.")
                    }
                }
            }
            counts[action.type] = (counts[action.type] ?: 0) + 1
        }

        val summaryParts = mutableListOf<String>()
        counts[AgentCommandType.CREATE_HABIT]?.let { summaryParts.add("$it habit${if (it == 1) "" else "s"}") }
        counts[AgentCommandType.CREATE_TASK]?.let { summaryParts.add("$it task${if (it == 1) "" else "s"}") }
        counts[AgentCommandType.ADD_SUBTASK]?.let { summaryParts.add("$it sub-task${if (it == 1) "" else "s"}") }
        counts[AgentCommandType.COMPLETE_TASK]?.let { summaryParts.add("$it completion${if (it == 1) "" else "s"}") }
        val summary = "Ready to apply: ${summaryParts.joinToString(", ")}."
        return AgentValidationResult.Valid(batch = batch, summary = summary)
    }

    fun parseAndValidate(rawJson: String): AgentValidationResult {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return AgentValidationResult.Invalid("Paste a JSON command batch first.")
        }

        val root = try {
            val parser = MiniJsonParser(trimmed)
            val parsed = parser.parseValue()
            parser.expectEof()
            parsed as? Map<*, *> ?: return AgentValidationResult.Invalid("Root JSON value must be an object.")
        } catch (e: IllegalArgumentException) {
            return AgentValidationResult.Invalid("Malformed JSON: ${e.message}")
        }

        val format = (root["format"] as? String) ?: FORMAT_ID
        val versionNum = root["schemaVersion"] as? Number
            ?: return AgentValidationResult.Invalid("Missing or invalid schemaVersion.")
        val schemaVersion = versionNum.toInt()
        val rawActions = root["actions"] as? List<*>
            ?: return AgentValidationResult.Invalid("Missing or invalid 'actions' array.")

        val actions = ArrayList<AgentAction>(rawActions.size)
        for ((index, rawItem) in rawActions.withIndex()) {
            val obj = rawItem as? Map<*, *>
                ?: return AgentValidationResult.Invalid("Action #${index + 1} must be a JSON object.")

            val rawType = (obj["type"] as? String)?.trim()?.uppercase()
                ?: return AgentValidationResult.Invalid("Action #${index + 1} is missing 'type'.")
            val type = try {
                AgentCommandType.valueOf(rawType)
            } catch (_: IllegalArgumentException) {
                return AgentValidationResult.Invalid("Action #${index + 1} has unsupported type '$rawType'.")
            }

            val category = parseEnumOrError(
                raw = obj["category"] as? String,
                defaultValue = HabitCategory.GENERAL,
                field = "category",
                index = index
            ) { HabitCategory.valueOf(it) } ?: return AgentValidationResult.Invalid(
                "Action #${index + 1} has invalid category '${obj["category"]}'."
            )

            val habitKind = parseEnumOrError(
                raw = obj["habitKind"] as? String,
                defaultValue = HabitKind.BOOLEAN,
                field = "habitKind",
                index = index
            ) { HabitKind.valueOf(it) } ?: return AgentValidationResult.Invalid(
                "Action #${index + 1} has invalid habitKind '${obj["habitKind"]}'."
            )

            val scheduleType = parseEnumOrError(
                raw = obj["scheduleType"] as? String,
                defaultValue = ScheduleType.DAILY,
                field = "scheduleType",
                index = index
            ) { ScheduleType.valueOf(it) } ?: return AgentValidationResult.Invalid(
                "Action #${index + 1} has invalid scheduleType '${obj["scheduleType"]}'."
            )

            val dueDateRaw = obj["dueDate"] as? String
            val dueDate = if (dueDateRaw.isNullOrBlank()) {
                null
            } else {
                try {
                    LocalDate.parse(dueDateRaw.trim())
                } catch (_: DateTimeParseException) {
                    return AgentValidationResult.Invalid("Action #${index + 1} has invalid ISO dueDate '$dueDateRaw'.")
                }
            }

            val intervalDays = (obj["intervalDays"] as? Number)?.toInt()
            val quotaTarget = (obj["quotaTarget"] as? Number)?.toInt()
            val targetValue = (obj["targetValue"] as? Number)?.toDouble() ?: 1.0

            actions.add(
                AgentAction(
                    type = type,
                    title = (obj["title"] as? String)?.trim().orEmpty(),
                    notes = (obj["notes"] as? String)?.trim().orEmpty(),
                    description = (obj["description"] as? String)?.trim().orEmpty(),
                    category = category,
                    habitKind = habitKind,
                    scheduleType = scheduleType,
                    intervalDays = intervalDays,
                    quotaTarget = quotaTarget,
                    targetValue = targetValue,
                    unitLabel = (obj["unitLabel"] as? String)?.trim().orEmpty(),
                    linkedHabitId = (obj["linkedHabitId"] as? String)?.trim()?.takeIf { it.isNotEmpty() },
                    taskId = (obj["taskId"] as? String)?.trim()?.takeIf { it.isNotEmpty() },
                    dueDate = dueDate
                )
            )
        }

        return validateBatch(AgentCommandBatch(schemaVersion = schemaVersion, actions = actions, format = format))
    }

    fun formatSnapshotPrompt(
        today: LocalDate,
        habits: List<Habit>,
        tasks: List<TaskItem>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("Habital offline snapshot ($today)")
        sb.appendLine("Active habits (${habits.count { !it.isArchived }}):")
        habits.filter { !it.isArchived }.forEach { habit ->
            sb.appendLine("- id=${habit.id} | ${habit.title} | ${habit.category.name} | ${habit.habitKind.name}")
        }
        val openTasks = tasks.filter { !it.isCompleted }
        sb.appendLine("Open tasks (${openTasks.size}):")
        openTasks.forEach { task ->
            val link = task.linkedHabitId?.let { " | linkedHabitId=$it" }.orEmpty()
            val due = task.dueDate?.let { " | due=$it" }.orEmpty()
            sb.appendLine("- id=${task.id} | ${task.title}$due$link")
        }
        sb.appendLine()
        sb.appendLine("Reply with a JSON batch using format '$FORMAT_ID', schemaVersion $SCHEMA_VERSION:")
        sb.appendLine("Allowed types: CREATE_HABIT, CREATE_TASK, ADD_SUBTASK, COMPLETE_TASK (max $MAX_ACTIONS_PER_BATCH actions).")
        sb.appendLine("{\"format\":\"$FORMAT_ID\",\"schemaVersion\":$SCHEMA_VERSION,\"actions\":[]}")
        return sb.toString()
    }

    private fun validateTitle(title: String, label: String): String? {
        if (title.isBlank()) return "$label requires a non-blank title."
        if (title.length > MAX_TITLE_LENGTH) return "$label title exceeds $MAX_TITLE_LENGTH characters."
        return null
    }

    private fun <T> parseEnumOrError(
        raw: String?,
        defaultValue: T,
        @Suppress("UNUSED_PARAMETER") field: String,
        @Suppress("UNUSED_PARAMETER") index: Int,
        parser: (String) -> T
    ): T? {
        if (raw.isNullOrBlank()) return defaultValue
        return try {
            parser(raw.trim().uppercase())
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    /**
     * Minimal zero-dependency JSON parser so domain/ stays pure Kotlin.
     */
    private class MiniJsonParser(private val input: String) {
        private var pos = 0

        fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= input.length) throw IllegalArgumentException("Unexpected end of input")
            return when (input[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                '-', in '0'..'9' -> parseNumber()
                else -> throw IllegalArgumentException("Unexpected character '${input[pos]}' at index $pos")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            expect('{')
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (peek('}')) {
                pos++
                return map
            }
            while (true) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                expect(':')
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                when {
                    peek(',') -> pos++
                    peek('}') -> {
                        pos++
                        return map
                    }
                    else -> throw IllegalArgumentException("Expected ',' or '}' at index $pos")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expect('[')
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (peek(']')) {
                pos++
                return list
            }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                when {
                    peek(',') -> pos++
                    peek(']') -> {
                        pos++
                        return list
                    }
                    else -> throw IllegalArgumentException("Expected ',' or ']' at index $pos")
                }
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (pos < input.length) {
                val ch = input[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= input.length) throw IllegalArgumentException("Unterminated escape sequence")
                        when (val esc = input[pos++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > input.length) throw IllegalArgumentException("Invalid unicode escape")
                                val hex = input.substring(pos, pos + 4)
                                val code = hex.toIntOrNull(16)
                                    ?: throw IllegalArgumentException("Invalid unicode escape '\\u$hex'")
                                sb.append(code.toChar())
                                pos += 4
                            }
                            else -> throw IllegalArgumentException("Invalid escape '\\$esc'")
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated string")
        }

        private fun parseNumber(): Number {
            val start = pos
            if (peek('-')) pos++
            if (pos >= input.length) throw IllegalArgumentException("Invalid number at index $start")
            while (pos < input.length && input[pos] in '0'..'9') pos++
            var isDouble = false
            if (peek('.')) {
                isDouble = true
                pos++
                while (pos < input.length && input[pos] in '0'..'9') pos++
            }
            if (peek('e') || peek('E')) {
                isDouble = true
                pos++
                if (peek('+') || peek('-')) pos++
                while (pos < input.length && input[pos] in '0'..'9') pos++
            }
            val token = input.substring(start, pos)
            return if (isDouble) {
                token.toDoubleOrNull() ?: throw IllegalArgumentException("Invalid number '$token'")
            } else {
                token.toLongOrNull() ?: throw IllegalArgumentException("Invalid integer '$token'")
            }
        }

        private fun <T> parseLiteral(literal: String, value: T): T {
            if (!input.startsWith(literal, pos)) {
                throw IllegalArgumentException("Expected '$literal' at index $pos")
            }
            pos += literal.length
            return value
        }

        private fun skipWhitespace() {
            while (pos < input.length && input[pos].isWhitespace()) pos++
        }

        private fun peek(expected: Char): Boolean = pos < input.length && input[pos] == expected

        private fun expect(expected: Char) {
            skipWhitespace()
            if (!peek(expected)) {
                throw IllegalArgumentException("Expected '$expected' at index $pos")
            }
            pos++
        }

        fun expectEof() {
            skipWhitespace()
            if (pos < input.length) {
                throw IllegalArgumentException("Unexpected trailing character '${input[pos]}' at index $pos")
            }
        }
    }
}
