package com.habital.app.ui.habitdetail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.habital.app.domain.analytics.HeatmapCell
import com.habital.app.domain.model.Habit
import com.habital.app.domain.model.HabitKind
import com.habital.app.domain.model.IntervalAnchorMode
import com.habital.app.domain.model.QuotaWindowMode
import com.habital.app.domain.model.ScheduleRule
import com.habital.app.domain.model.ScheduleType
import com.habital.app.domain.model.SrhiInstrument
import com.habital.app.domain.model.SrhiResponse
import com.habital.app.domain.model.ThemeMode
import com.habital.app.ui.theme.HabitIconCatalog
import com.habital.app.ui.theme.HabitalTheme
import com.habital.app.ui.theme.HabitalThemeTokens
import com.habital.app.ui.theme.parseHabitColor
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

data class HabitDetailUiState(
    val habit: Habit,
    val activeRule: ScheduleRule?,
    val miniHeatmapCells: List<HeatmapCell>,
    val srhiHistory: List<SrhiResponse>,
    val completedCount: Int,
    val totalDamage: Int = 0,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitDetailScreen(
    state: HabitDetailUiState,
    onBack: () -> Unit,
    onEditSchedule: () -> Unit,
    onLaunchFullSrhi: () -> Unit,
    onArchive: () -> Unit,
) {
    var showArchiveConfirm by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(state.habit.title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onEditSchedule) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit habit")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
            // Identity & metadata summary
            val habitColor = parseHabitColor(state.habit.categoryColorHex, MaterialTheme.colorScheme.primary)
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        color = habitColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = HabitIconCatalog.iconFor(state.habit.iconKey),
                                contentDescription = null,
                                tint = habitColor,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Surface(
                            color = habitColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = "${state.habit.category.label} · ${formatMultiplier(state.habit.category.damageMultiplier)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = habitColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                        Text(
                            text = formatHabitKindSummary(state.habit),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${state.totalDamage}",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "total dmg",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (state.habit.description.isNotBlank()) {
                Text(
                    text = state.habit.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Schedule summary card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Schedule",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatScheduleSummary(state.activeRule),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    state.habit.reminderHour?.let { hour ->
                        val min = state.habit.reminderMinute ?: 0
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = String.format(Locale.US, "Reminder window: %02d:%02d", hour, min),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(onClick = onEditSchedule) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit schedule")
                    }
                }
            }

            // Automaticity card + sparkline
            val latestResponse = state.srhiHistory.maxByOrNull { it.logicalDate }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "Automaticity",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = if (latestResponse != null) {
                                    "${latestResponse.normalizedPercent.roundToInt()}%"
                                } else {
                                    "Not measured"
                                },
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = "${state.completedCount} check-ins",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    val orderedHistory = remember(state.srhiHistory) {
                        state.srhiHistory.sortedBy { it.logicalDate }
                    }
                    if (orderedHistory.size >= 2) {
                        AutomaticitySparkline(
                            values = orderedHistory.map { it.normalizedPercent.toFloat() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp),
                        )
                    } else {
                        Text(
                            text = "Take two check-ins to see your automaticity trend.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onLaunchFullSrhi,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.Psychology, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Start full 12-item SRHI check")
                    }
                }
            }

            // Read-only past history mini-heatmap
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Past history (read-only)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Past dates cannot be edited. Only today can be logged.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    MiniHeatmapCanvas(
                        cells = state.miniHeatmapCells,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp),
                    )
                }
            }

            // Archive action
            OutlinedButton(
                onClick = { showArchiveConfirm = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Default.Archive,
                    contentDescription = null,
                    tint = HabitalThemeTokens.colors.boss,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Archive habit",
                    color = HabitalThemeTokens.colors.boss,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showArchiveConfirm) {
        AlertDialog(
            onDismissRequest = { showArchiveConfirm = false },
            title = { Text("Archive ${state.habit.title}?") },
            text = {
                Text("This stops future scheduling. Past check-ins stay in your history.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showArchiveConfirm = false
                        onArchive()
                    },
                ) {
                    Text("Archive", color = HabitalThemeTokens.colors.boss)
                }
            },
            dismissButton = {
                TextButton(onClick = { showArchiveConfirm = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun AutomaticitySparkline(
    values: List<Float>,
    modifier: Modifier = Modifier,
) {
    val lineColor = MaterialTheme.colorScheme.secondary
    val gridColor = HabitalThemeTokens.colors.border
    Canvas(modifier = modifier) {
        val pad = 8.dp.toPx()
        val chartW = size.width - pad * 2
        val chartH = size.height - pad * 2
        if (chartW <= 0f || chartH <= 0f || values.size < 2) return@Canvas

        // Baseline guides
        drawLine(
            color = gridColor,
            start = Offset(pad, pad),
            end = Offset(size.width - pad, pad),
            strokeWidth = 1.dp.toPx(),
        )
        drawLine(
            color = gridColor,
            start = Offset(pad, size.height - pad),
            end = Offset(size.width - pad, size.height - pad),
            strokeWidth = 1.dp.toPx(),
        )

        val stepX = chartW / (values.size - 1).toFloat()
        val points = values.mapIndexed { i, v ->
            val x = pad + i * stepX
            val normalized = (v / 100f).coerceIn(0f, 1f)
            val y = pad + chartH * (1f - normalized)
            Offset(x, y)
        }

        val path = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                lineTo(points[i].x, points[i].y)
            }
        }
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
        )
        points.forEach { pt ->
            drawCircle(
                color = lineColor,
                radius = 3.5.dp.toPx(),
                center = pt,
            )
        }
    }
}

@Composable
private fun MiniHeatmapCanvas(
    cells: List<HeatmapCell>,
    modifier: Modifier = Modifier,
) {
    val ramp = HabitalThemeTokens.colors.heatmapRamp
    val neutral = HabitalThemeTokens.colors.neutralCell

    Canvas(modifier = modifier) {
        if (cells.isEmpty()) return@Canvas
        val maxWeek = cells.maxOf { it.weekIndex }.coerceAtLeast(0)
        val weekCount = maxWeek + 1
        val gap = 3.dp.toPx()
        val cellSize = minOf(
            (size.width - gap * (weekCount - 1)) / weekCount.toFloat(),
            (size.height - gap * 6) / 7f,
        ).coerceAtLeast(2f)

        val totalWidth = weekCount * cellSize + (weekCount - 1) * gap
        val startX = ((size.width - totalWidth) / 2f).coerceAtLeast(0f)

        cells.forEach { cell ->
            val x = startX + cell.weekIndex * (cellSize + gap)
            val y = cell.dayOfWeekIndex * (cellSize + gap)
            val color = if (cell.scheduled <= 0) {
                neutral
            } else {
                ramp[cell.intensity.coerceIn(0, ramp.lastIndex)]
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(cellSize, cellSize),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            )
        }
    }
}

internal fun formatHabitKindSummary(habit: Habit): String {
    return when (habit.habitKind) {
        HabitKind.BOOLEAN -> "Type: Yes / No"
        HabitKind.NUMERIC -> {
            val targetStr = if (habit.targetValue % 1.0 == 0.0) {
                habit.targetValue.toInt().toString()
            } else {
                habit.targetValue.toString()
            }
            val unitSuffix = if (habit.unitLabel.isNotBlank()) " ${habit.unitLabel}" else ""
            "Target: $targetStr$unitSuffix"
        }
        HabitKind.BAD_HABIT -> "Clean streak cap: ${habit.badHabitMaxDamage} dmg"
    }
}

private fun formatMultiplier(multiplier: Double): String {
    val formatted = String.format(Locale.US, "%.2f", multiplier)
        .trimEnd('0')
        .trimEnd('.')
    return "${formatted}x"
}

internal fun formatScheduleSummary(rule: ScheduleRule?): String {
    if (rule == null) return "No schedule set"
    return when (rule.type) {
        ScheduleType.DAILY -> "Daily"
        ScheduleType.EVERY_N_DAYS -> {
            val days = rule.intervalDays ?: 1
            val mode = if (rule.intervalAnchorMode == IntervalAnchorMode.FLOATING) "floating" else "fixed"
            "Every $days days ($mode)"
        }
        ScheduleType.MONTHLY_DAY -> "Monthly on day ${rule.monthlyAnchorDay ?: 1}"
        ScheduleType.WEEKLY_QUOTA -> {
            val target = rule.quotaTarget ?: 1
            val mode = if (rule.quotaWindowMode == QuotaWindowMode.CALENDAR) "Mon-Sun" else "rolling 7d"
            "$target times per week ($mode)"
        }
        ScheduleType.MONTHLY_QUOTA -> "${rule.quotaTarget ?: 1} times per month"
    }
}

@Preview(showBackground = true, name = "Habit Detail Light")
@Composable
private fun HabitDetailLightPreview() {
    HabitalTheme(themeMode = ThemeMode.LIGHT) {
        HabitDetailScreen(
            state = sampleHabitDetailState(),
            onBack = {},
            onEditSchedule = {},
            onLaunchFullSrhi = {},
            onArchive = {},
        )
    }
}

@Preview(showBackground = true, name = "Habit Detail Dark")
@Composable
private fun HabitDetailDarkPreview() {
    HabitalTheme(themeMode = ThemeMode.DARK) {
        HabitDetailScreen(
            state = sampleHabitDetailState(),
            onBack = {},
            onEditSchedule = {},
            onLaunchFullSrhi = {},
            onArchive = {},
        )
    }
}

private fun sampleHabitDetailState(): HabitDetailUiState {
    val today = LocalDate.of(2026, 12, 27)
    val cells = (0 until 12).flatMap { w ->
        (0 until 7).map { d ->
            val scheduled = if ((w + d) % 5 == 0) 0 else 1
            val completed = if (scheduled == 1 && (w * 3 + d) % 3 != 0) 1 else 0
            HeatmapCell(
                date = today.minusDays(((11 - w) * 7 + (6 - d)).toLong()),
                weekIndex = w,
                dayOfWeekIndex = d,
                completed = completed,
                scheduled = scheduled,
                intensity = if (completed > 0) 4 else 0,
            )
        }
    }
    return HabitDetailUiState(
        habit = Habit(
            id = "h1",
            title = "Morning walk",
            description = "Twenty minutes outside before checking email.",
            categoryColorHex = "#1A7F64",
            iconKey = "walk",
            isArchived = false,
            createdAtDate = today.minusDays(80),
            reminderHour = 7,
            reminderMinute = 30,
            sortOrder = 0,
        ),
        activeRule = ScheduleRule(
            id = "r1",
            habitId = "h1",
            version = 1,
            effectiveFromDate = today.minusDays(80),
            type = ScheduleType.DAILY,
            intervalDays = null,
            intervalAnchorMode = IntervalAnchorMode.FLOATING,
            anchorDate = today.minusDays(80),
            monthlyAnchorDay = null,
            quotaTarget = null,
            quotaWindowMode = QuotaWindowMode.CALENDAR,
        ),
        miniHeatmapCells = cells,
        srhiHistory = listOf(
            SrhiResponse("s1", "h1", SrhiInstrument.SRBAI_4, today.minusDays(45), listOf(2, 2, 3, 2), 31.25),
            SrhiResponse("s2", "h1", SrhiInstrument.SRBAI_4, today.minusDays(30), listOf(3, 3, 3, 4), 56.25),
            SrhiResponse("s3", "h1", SrhiInstrument.SRHI_12, today.minusDays(14), List(12) { 4 }, 75.0),
        ),
        completedCount = 54,
    )
}
