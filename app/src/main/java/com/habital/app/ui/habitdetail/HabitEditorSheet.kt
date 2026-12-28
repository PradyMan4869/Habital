package com.habital.app.ui.habitdetail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.habital.app.domain.model.Habit
import com.habital.app.domain.model.IntervalAnchorMode
import com.habital.app.domain.model.QuotaWindowMode
import com.habital.app.domain.model.ScheduleRule
import com.habital.app.domain.model.ScheduleType
import com.habital.app.domain.model.ThemeMode
import com.habital.app.ui.theme.HabitalTheme
import com.habital.app.ui.theme.HabitalThemeTokens
import java.time.LocalDate
import java.util.Locale

data class HabitEditorInput(
    val title: String,
    val description: String,
    val categoryColorHex: String,
    val scheduleType: ScheduleType,
    val intervalDays: Int?,
    val intervalAnchorMode: IntervalAnchorMode,
    val monthlyAnchorDay: Int?,
    val quotaTarget: Int?,
    val quotaWindowMode: QuotaWindowMode,
    val reminderHour: Int?,
    val reminderMinute: Int?,
)

private val ColorSwatches = listOf(
    "#1A7F64" to "Emerald",
    "#2F6F9F" to "Slate Blue",
    "#C87D1A" to "Ochre",
    "#C94B43" to "Ember",
    "#6B5B95" to "Plum",
    "#4A7C59" to "Pine",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitEditorSheet(
    existingHabit: Habit? = null,
    existingRule: ScheduleRule? = null,
    onDismiss: () -> Unit,
    onSave: (HabitEditorInput) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        HabitEditorContent(
            existingHabit = existingHabit,
            existingRule = existingRule,
            onDismiss = onDismiss,
            onSave = onSave,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HabitEditorContent(
    existingHabit: Habit?,
    existingRule: ScheduleRule?,
    onDismiss: () -> Unit,
    onSave: (HabitEditorInput) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isEditing = existingHabit != null
    var title by remember(existingHabit?.id) { mutableStateOf(existingHabit?.title.orEmpty()) }
    var description by remember(existingHabit?.id) { mutableStateOf(existingHabit?.description.orEmpty()) }
    var colorHex by remember(existingHabit?.id) {
        mutableStateOf(existingHabit?.categoryColorHex ?: ColorSwatches.first().first)
    }
    var scheduleType by remember(existingRule?.id) {
        mutableStateOf(existingRule?.type ?: ScheduleType.DAILY)
    }
    var intervalDays by remember(existingRule?.id) {
        mutableIntStateOf(existingRule?.intervalDays ?: 3)
    }
    var intervalAnchorMode by remember(existingRule?.id) {
        mutableStateOf(existingRule?.intervalAnchorMode ?: IntervalAnchorMode.FLOATING)
    }
    var monthlyAnchorDay by remember(existingRule?.id) {
        mutableIntStateOf(existingRule?.monthlyAnchorDay ?: LocalDate.now().dayOfMonth)
    }
    var weeklyTarget by remember(existingRule?.id) {
        mutableIntStateOf(
            if (existingRule?.type == ScheduleType.WEEKLY_QUOTA) existingRule.quotaTarget ?: 3 else 3,
        )
    }
    var monthlyTarget by remember(existingRule?.id) {
        mutableIntStateOf(
            if (existingRule?.type == ScheduleType.MONTHLY_QUOTA) existingRule.quotaTarget ?: 4 else 4,
        )
    }
    var quotaWindowMode by remember(existingRule?.id) {
        mutableStateOf(existingRule?.quotaWindowMode ?: QuotaWindowMode.CALENDAR)
    }
    var reminderEnabled by remember(existingHabit?.id) {
        mutableStateOf(existingHabit?.reminderHour != null)
    }
    var reminderHour by remember(existingHabit?.id) {
        mutableIntStateOf(existingHabit?.reminderHour ?: 20)
    }
    var reminderMinute by remember(existingHabit?.id) {
        mutableIntStateOf(existingHabit?.reminderMinute ?: 0)
    }

    val canSave = title.trim().isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
    ) {
        Text(
            text = if (isEditing) "Edit habit" else "New habit",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (isEditing) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(
                    text = "Schedule edits start today. Past dates keep their old schedule.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Habit name") },
                placeholder = { Text("e.g. Morning walk") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Note (optional)") },
                placeholder = { Text("Short cue or target") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            // Color swatch selector
            Column {
                Text(
                    text = "Color",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ColorSwatches.forEach { (hex, name) ->
                        val parsed = parseHexColor(hex, MaterialTheme.colorScheme.primary)
                        val selected = colorHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(parsed)
                                .then(
                                    if (selected) {
                                        Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable { colorHex = hex }
                                .semantics { contentDescription = "Color $name" },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Schedule type selector
            Column {
                Text(
                    text = "Schedule",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ScheduleOptionChip(
                        label = "Daily",
                        selected = scheduleType == ScheduleType.DAILY,
                        onClick = { scheduleType = ScheduleType.DAILY },
                    )
                    ScheduleOptionChip(
                        label = "Every N days",
                        selected = scheduleType == ScheduleType.EVERY_N_DAYS,
                        onClick = { scheduleType = ScheduleType.EVERY_N_DAYS },
                    )
                    ScheduleOptionChip(
                        label = "Monthly day",
                        selected = scheduleType == ScheduleType.MONTHLY_DAY,
                        onClick = { scheduleType = ScheduleType.MONTHLY_DAY },
                    )
                    ScheduleOptionChip(
                        label = "Times per week",
                        selected = scheduleType == ScheduleType.WEEKLY_QUOTA,
                        onClick = { scheduleType = ScheduleType.WEEKLY_QUOTA },
                    )
                    ScheduleOptionChip(
                        label = "Times per month",
                        selected = scheduleType == ScheduleType.MONTHLY_QUOTA,
                        onClick = { scheduleType = ScheduleType.MONTHLY_QUOTA },
                    )
                }
            }

            // Schedule details card
            when (scheduleType) {
                ScheduleType.DAILY -> {
                    Text(
                        text = "Due once every day.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                ScheduleType.EVERY_N_DAYS -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            StepperRow(
                                label = "Repeat every",
                                valueText = "$intervalDays days",
                                onDecrement = { if (intervalDays > 2) intervalDays-- },
                                onIncrement = { if (intervalDays < 90) intervalDays++ },
                            )
                            Text(
                                text = "Interval mode",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = intervalAnchorMode == IntervalAnchorMode.FLOATING,
                                    onClick = { intervalAnchorMode = IntervalAnchorMode.FLOATING },
                                    label = { Text("Floating") },
                                )
                                FilterChip(
                                    selected = intervalAnchorMode == IntervalAnchorMode.FIXED,
                                    onClick = { intervalAnchorMode = IntervalAnchorMode.FIXED },
                                    label = { Text("Fixed") },
                                )
                            }
                            Text(
                                text = if (intervalAnchorMode == IntervalAnchorMode.FLOATING) {
                                    "Next due date counts from your last check-in."
                                } else {
                                    "Due dates stay locked to the original start date."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                ScheduleType.MONTHLY_DAY -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            StepperRow(
                                label = "Day of month",
                                valueText = "Day $monthlyAnchorDay",
                                onDecrement = { if (monthlyAnchorDay > 1) monthlyAnchorDay-- },
                                onIncrement = { if (monthlyAnchorDay < 31) monthlyAnchorDay++ },
                            )
                            Text(
                                text = "Short months use their last day. Your anchor day stays saved.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                ScheduleType.WEEKLY_QUOTA -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            StepperRow(
                                label = "Target per week",
                                valueText = "$weeklyTarget times",
                                onDecrement = { if (weeklyTarget > 1) weeklyTarget-- },
                                onIncrement = { if (weeklyTarget < 7) weeklyTarget++ },
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = quotaWindowMode == QuotaWindowMode.CALENDAR,
                                    onClick = { quotaWindowMode = QuotaWindowMode.CALENDAR },
                                    label = { Text("Calendar Mon-Sun") },
                                )
                                FilterChip(
                                    selected = quotaWindowMode == QuotaWindowMode.ROLLING,
                                    onClick = { quotaWindowMode = QuotaWindowMode.ROLLING },
                                    label = { Text("Rolling 7d") },
                                )
                            }
                            Text(
                                text = if (quotaWindowMode == QuotaWindowMode.CALENDAR) {
                                    "Resets every Monday."
                                } else {
                                    "Counts completions across the last 7 days."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                ScheduleType.MONTHLY_QUOTA -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            StepperRow(
                                label = "Target per month",
                                valueText = "$monthlyTarget times",
                                onDecrement = { if (monthlyTarget > 1) monthlyTarget-- },
                                onIncrement = { if (monthlyTarget < 28) monthlyTarget++ },
                            )
                            Text(
                                text = "Counts completions inside the calendar month.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Optional reminder
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Preferred reminder time",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Optional hint for local reminders.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = reminderEnabled,
                            onCheckedChange = { reminderEnabled = it },
                        )
                    }
                    if (reminderEnabled) {
                        StepperRow(
                            label = "Hour",
                            valueText = String.format(Locale.US, "%02d:%02d", reminderHour, reminderMinute),
                            onDecrement = { reminderHour = (reminderHour + 23) % 24 },
                            onIncrement = { reminderHour = (reminderHour + 1) % 24 },
                        )
                        StepperRow(
                            label = "Minute",
                            valueText = String.format(Locale.US, ":%02d", reminderMinute),
                            onDecrement = { reminderMinute = (reminderMinute + 45) % 60 },
                            onIncrement = { reminderMinute = (reminderMinute + 15) % 60 },
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                enabled = canSave,
                onClick = {
                    onSave(
                        HabitEditorInput(
                            title = title.trim(),
                            description = description.trim(),
                            categoryColorHex = colorHex,
                            scheduleType = scheduleType,
                            intervalDays = if (scheduleType == ScheduleType.EVERY_N_DAYS) intervalDays else null,
                            intervalAnchorMode = intervalAnchorMode,
                            monthlyAnchorDay = if (scheduleType == ScheduleType.MONTHLY_DAY) monthlyAnchorDay else null,
                            quotaTarget = when (scheduleType) {
                                ScheduleType.WEEKLY_QUOTA -> weeklyTarget
                                ScheduleType.MONTHLY_QUOTA -> monthlyTarget
                                else -> null
                            },
                            quotaWindowMode = quotaWindowMode,
                            reminderHour = if (reminderEnabled) reminderHour else null,
                            reminderMinute = if (reminderEnabled) reminderMinute else null,
                        ),
                    )
                },
            ) {
                Text(if (isEditing) "Save changes" else "Create habit")
            }
        }
    }
}

@Composable
private fun ScheduleOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
    )
}

@Composable
private fun StepperRow(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onDecrement,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease $label")
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            IconButton(
                onClick = onIncrement,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(Icons.Default.Add, contentDescription = "Increase $label")
            }
        }
    }
}

internal fun parseHexColor(hex: String, fallback: Color): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(fallback)
}

@Preview(showBackground = true, name = "Habit Editor Light")
@Composable
private fun HabitEditorLightPreview() {
    HabitalTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            HabitEditorContent(
                existingHabit = null,
                existingRule = null,
                onDismiss = {},
                onSave = {},
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

@Preview(showBackground = true, name = "Habit Editor Dark")
@Composable
private fun HabitEditorDarkPreview() {
    HabitalTheme(themeMode = ThemeMode.DARK) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            HabitEditorContent(
                existingHabit = Habit(
                    id = "h1",
                    title = "Deep focus block",
                    description = "90 minutes with phone away",
                    categoryColorHex = "#1A7F64",
                    iconKey = "timer",
                    isArchived = false,
                    createdAtDate = LocalDate.of(2026, 12, 1),
                    reminderHour = 9,
                    reminderMinute = 0,
                    sortOrder = 0,
                ),
                existingRule = ScheduleRule(
                    id = "r1",
                    habitId = "h1",
                    version = 1,
                    effectiveFromDate = LocalDate.of(2026, 12, 1),
                    type = ScheduleType.EVERY_N_DAYS,
                    intervalDays = 3,
                    intervalAnchorMode = IntervalAnchorMode.FLOATING,
                    anchorDate = LocalDate.of(2026, 12, 1),
                    monthlyAnchorDay = null,
                    quotaTarget = null,
                    quotaWindowMode = QuotaWindowMode.CALENDAR,
                ),
                onDismiss = {},
                onSave = {},
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}
