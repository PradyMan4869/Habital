package com.habital.app.ui.analytics

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.habital.app.domain.analytics.DayOfWeekBreakdown
import com.habital.app.domain.analytics.DayOfWeekStat
import com.habital.app.domain.analytics.HeatmapCell
import com.habital.app.domain.analytics.TimeOfDayCurve
import com.habital.app.domain.analytics.TimeWindow
import com.habital.app.domain.model.Habit
import com.habital.app.domain.model.HabitCategory
import com.habital.app.domain.model.HabitDamageStat
import com.habital.app.domain.model.ThemeMode
import com.habital.app.ui.theme.HabitalTheme
import com.habital.app.ui.theme.HabitalThemeTokens
import com.habital.app.ui.theme.parseHabitColor
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

data class AnalyticsUiState(
    val habits: List<Habit> = emptyList(),
    val selectedHabitId: String? = null,
    val heatmapCells: List<HeatmapCell> = emptyList(),
    val timeOfDayCurve: TimeOfDayCurve = TimeOfDayCurve(
        rawCounts = List(24) { 0 },
        smoothedValues = List(24) { 0.0 },
        strongestWindow = null,
        weakestActiveWindow = null,
    ),
    val dayOfWeekBreakdown: DayOfWeekBreakdown = DayOfWeekBreakdown(
        stats = DayOfWeek.entries.map { DayOfWeekStat(it, 0, 0, 0.0) },
        strongestDay = null,
        weakestDay = null,
    ),
    val totalCompletions: Int = 0,
    val damageByHabit: List<HabitDamageStat> = emptyList(),
)

@Composable
fun AnalyticsScreen(
    state: AnalyticsUiState,
    onSelectHabit: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp
        val contentMaxWidth = if (isExpanded) 1160.dp else 760.dp

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = contentMaxWidth)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Habit filter chips
                if (state.habits.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                    ) {
                        item {
                            FilterChip(
                                selected = state.selectedHabitId == null,
                                onClick = { onSelectHabit(null) },
                                label = { Text("All habits") },
                            )
                        }
                        items(state.habits, key = { it.id }) { habit ->
                            FilterChip(
                                selected = state.selectedHabitId == habit.id,
                                onClick = { onSelectHabit(habit.id) },
                                label = { Text(habit.title) },
                            )
                        }
                    }
                }

                // Year contribution heatmap card
                HeatmapCard(
                    cells = state.heatmapCells,
                    totalCompletions = state.totalCompletions,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )

                // Day-of-week normalized bar chart card
                if (isExpanded) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        TimeOfDayCard(
                            curve = state.timeOfDayCurve,
                            modifier = Modifier.weight(1f),
                        )
                        DayOfWeekCard(
                            breakdown = state.dayOfWeekBreakdown,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    TimeOfDayCard(
                        curve = state.timeOfDayCurve,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    DayOfWeekCard(
                        breakdown = state.dayOfWeekBreakdown,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                // Damage by Habit card
                DamageByHabitCard(
                    stats = state.damageByHabit,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun HeatmapCard(
    cells: List<HeatmapCell>,
    totalCompletions: Int,
    modifier: Modifier = Modifier,
) {
    val ramp = HabitalThemeTokens.colors.heatmapRamp
    val neutral = HabitalThemeTokens.colors.neutralCell
    val scrollState = rememberScrollState()

    // Scroll to the rightmost (most recent) week on load
    LaunchedEffect(cells.size) {
        if (scrollState.maxValue > 0) {
            scrollState.scrollTo(scrollState.maxValue)
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Year activity",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "$totalCompletions done",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Last 53 weeks. Scroll sideways to check earlier days.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (cells.isEmpty()) {
                EmptyChartBox("Add a habit to start your activity map.")
            } else {
                val weekCount = (cells.maxOfOrNull { it.weekIndex } ?: 0) + 1
                val cellDp = 12.dp
                val gapDp = 3.dp
                val canvasWidth = cellDp * weekCount + gapDp * (weekCount - 1)
                val canvasHeight = cellDp * 7 + gapDp * 6

                Row(verticalAlignment = Alignment.Top) {
                    Column(
                        modifier = Modifier.padding(end = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(gapDp),
                    ) {
                        listOf("M", "T", "W", "T", "F", "S", "S").forEach { dayLabel ->
                            Box(
                                modifier = Modifier.height(cellDp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = dayLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.horizontalScroll(scrollState)) {
                        Canvas(
                            modifier = Modifier
                                .width(canvasWidth)
                                .height(canvasHeight),
                        ) {
                            val cellPx = cellDp.toPx()
                            val gapPx = gapDp.toPx()
                            val radius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())
                            cells.forEach { cell ->
                                val x = cell.weekIndex * (cellPx + gapPx)
                                val y = cell.dayOfWeekIndex * (cellPx + gapPx)
                                val color = if (cell.scheduled <= 0) {
                                    neutral
                                } else {
                                    ramp[cell.intensity.coerceIn(0, ramp.lastIndex)]
                                }
                                drawRoundRect(
                                    color = color,
                                    topLeft = Offset(x, y),
                                    size = Size(cellPx, cellPx),
                                    cornerRadius = radius,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Legend
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "None",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    ramp.forEachIndexed { idx, color ->
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .background(color, RoundedCornerShape(2.dp)),
                        )
                        if (idx < ramp.lastIndex) {
                            Spacer(modifier = Modifier.width(3.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "100%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeOfDayCard(
    curve: TimeOfDayCurve,
    modifier: Modifier = Modifier,
) {
    val hasData = curve.rawCounts.any { it > 0 }
    val primary = MaterialTheme.colorScheme.primary
    val boss = HabitalThemeTokens.colors.boss
    val gridColor = HabitalThemeTokens.colors.border

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Time of day",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Smoothed curve from your check-in timestamps.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (!hasData) {
                EmptyChartBox("Complete a few habits to see your strongest hours.")
            } else {
                val reveal = remember(curve) { Animatable(0f) }
                LaunchedEffect(curve) {
                    reveal.snapTo(0f)
                    reveal.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
                    )
                }
                val revealProgress = reveal.value

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                ) {
                    val values = curve.smoothedValues
                    val maxVal = (values.maxOrNull() ?: 1.0).coerceAtLeast(0.5)
                    val topPad = 12.dp.toPx()
                    val bottomPad = 8.dp.toPx()
                    val chartH = size.height - topPad - bottomPad
                    val stepX = size.width / 23f

                    // Subtle horizontal grid lines
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, topPad + chartH),
                        end = Offset(size.width, topPad + chartH),
                        strokeWidth = 1.dp.toPx(),
                    )
                    drawLine(
                        color = gridColor.copy(alpha = 0.6f),
                        start = Offset(0f, topPad + chartH * 0.5f),
                        end = Offset(size.width, topPad + chartH * 0.5f),
                        strokeWidth = 1.dp.toPx(),
                    )

                    val pts = values.mapIndexed { h, v ->
                        val x = h * stepX
                        val y = topPad + chartH * (1f - (v / maxVal).toFloat())
                        Offset(x, y)
                    }

                    val linePath = Path().apply {
                        moveTo(pts.first().x, pts.first().y)
                        for (i in 0 until pts.lastIndex) {
                            val p0 = pts[i]
                            val p1 = pts[i + 1]
                            val cx = (p0.x + p1.x) / 2f
                            cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                        }
                    }

                    val fillPath = Path().apply {
                        addPath(linePath)
                        lineTo(pts.last().x, topPad + chartH)
                        lineTo(pts.first().x, topPad + chartH)
                        close()
                    }

                    clipRect(right = size.width * revealProgress) {
                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    primary.copy(alpha = 0.28f * revealProgress),
                                    primary.copy(alpha = 0.02f * revealProgress),
                                ),
                                startY = topPad,
                                endY = topPad + chartH,
                            ),
                        )
                        drawPath(
                            path = linePath,
                            color = primary.copy(alpha = revealProgress),
                            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                        )

                        // Highlight peak hour dot
                        val peakHour = values.indices.maxByOrNull { values[it] } ?: 0
                        drawCircle(
                            color = primary.copy(alpha = revealProgress),
                            radius = 4.5.dp.toPx(),
                            center = pts[peakHour],
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    listOf("00:00", "06:00", "12:00", "18:00", "23:00").forEach { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    curve.strongestWindow?.let { w ->
                        WindowBadge(
                            label = "Strongest",
                            value = formatHourWindow(w),
                            tint = primary,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    curve.weakestActiveWindow?.let { w ->
                        WindowBadge(
                            label = "Weakest active",
                            value = formatHourWindow(w),
                            tint = boss,
                            containerColor = HabitalThemeTokens.colors.bossContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayOfWeekCard(
    breakdown: DayOfWeekBreakdown,
    modifier: Modifier = Modifier,
) {
    val hasScheduled = breakdown.stats.any { it.scheduledCount > 0 }
    val primary = MaterialTheme.colorScheme.primary
    val boss = HabitalThemeTokens.colors.boss
    val track = MaterialTheme.colorScheme.surfaceVariant

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "By day of week",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Completion rate uses scheduled days only.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(14.dp))

            if (!hasScheduled) {
                EmptyChartBox("No scheduled days in this window yet.")
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    breakdown.stats.forEach { stat ->
                        val isStrongest = stat.dayOfWeek == breakdown.strongestDay && stat.scheduledCount > 0
                        val isWeakest = stat.dayOfWeek == breakdown.weakestDay &&
                            breakdown.strongestDay != breakdown.weakestDay &&
                            stat.scheduledCount > 0
                        val barColor = when {
                            stat.scheduledCount == 0 -> track
                            isStrongest -> primary
                            isWeakest -> boss
                            else -> primary.copy(alpha = 0.55f)
                        }
                        val targetFraction = if (stat.scheduledCount == 0) {
                            0f
                        } else {
                            (stat.completionRatePercent / 100.0).toFloat().coerceIn(0f, 1f)
                        }
                        val animatedFraction by animateFloatAsState(
                            targetValue = targetFraction,
                            animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
                            label = "dayBar_${stat.dayOfWeek.name}",
                        )
                        val label = stat.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US)

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            Text(
                                text = if (stat.scheduledCount == 0) "-" else "${stat.completionRatePercent.roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isStrongest || isWeakest) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = when {
                                    isStrongest -> primary
                                    isWeakest -> boss
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(104.dp)
                                    .background(track, RoundedCornerShape(6.dp)),
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                if (animatedFraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height((104.dp * animatedFraction).coerceAtLeast(4.dp))
                                            .background(barColor, RoundedCornerShape(6.dp)),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    breakdown.strongestDay?.let { day ->
                        WindowBadge(
                            label = "Best day",
                            value = day.getDisplayName(TextStyle.FULL, Locale.US),
                            tint = primary,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    breakdown.weakestDay?.let { day ->
                        if (day != breakdown.strongestDay) {
                            WindowBadge(
                                label = "Weakest day",
                                value = day.getDisplayName(TextStyle.FULL, Locale.US),
                                tint = boss,
                                containerColor = HabitalThemeTokens.colors.bossContainer,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WindowBadge(
    label: String,
    value: String,
    tint: Color,
    containerColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun DamageByHabitCard(
    stats: List<HabitDamageStat>,
    modifier: Modifier = Modifier,
) {
    val maxDamage = (stats.maxOfOrNull { it.totalDamage } ?: 0).coerceAtLeast(1)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val primary = MaterialTheme.colorScheme.primary

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Damage by habit",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Total boss damage each habit has dealt.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (stats.isEmpty()) {
                EmptyChartBox("Complete a habit to see its boss damage.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    stats.forEach { stat ->
                        val barColor = parseHabitColor(stat.colorHex, primary)
                        val targetFraction = (stat.totalDamage.toFloat() / maxDamage.toFloat()).coerceIn(0f, 1f)
                        val animatedFraction by animateFloatAsState(
                            targetValue = targetFraction,
                            animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
                            label = "damageBar_${stat.habitId}",
                        )
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(
                                        text = stat.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Surface(
                                        color = barColor.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(6.dp),
                                    ) {
                                        Text(
                                            text = stat.category.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = barColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = "${stat.totalDamage} dmg · ${stat.eventCount}x",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .background(trackColor, RoundedCornerShape(5.dp)),
                            ) {
                                if (animatedFraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(animatedFraction)
                                            .height(10.dp)
                                            .background(barColor, RoundedCornerShape(5.dp)),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyChartBox(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

private fun formatHourWindow(window: TimeWindow): String {
    return String.format(Locale.US, "%02d:00-%02d:00", window.startHour, window.endHourExclusive)
}

@Preview(showBackground = true, name = "Analytics Light")
@Composable
private fun AnalyticsLightPreview() {
    HabitalTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = MaterialTheme.colorScheme.background) {
            AnalyticsScreen(
                state = sampleAnalyticsState(),
                onSelectHabit = {},
            )
        }
    }
}

@Preview(showBackground = true, name = "Analytics Dark")
@Composable
private fun AnalyticsDarkPreview() {
    HabitalTheme(themeMode = ThemeMode.DARK) {
        Surface(color = MaterialTheme.colorScheme.background) {
            AnalyticsScreen(
                state = sampleAnalyticsState(),
                onSelectHabit = {},
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 960, heightDp = 640, name = "Analytics Tablet")
@Composable
private fun AnalyticsTabletPreview() {
    HabitalTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = MaterialTheme.colorScheme.background) {
            AnalyticsScreen(
                state = sampleAnalyticsState(),
                onSelectHabit = {},
            )
        }
    }
}

private fun sampleAnalyticsState(): AnalyticsUiState {
    val today = LocalDate.of(2026, 12, 27)
    val habits = listOf(
        Habit("h1", "Morning walk", "", "#1A7F64", "walk", false, today.minusDays(90), 7, 30, 0),
        Habit("h2", "Read 20 pages", "", "#C87D1A", "book", false, today.minusDays(60), 21, 0, 1),
    )
    val cells = (0 until 53).flatMap { w ->
        (0 until 7).map { d ->
            val intensity = (w * 2 + d) % 5
            HeatmapCell(
                date = today.minusDays(((52 - w) * 7 + (6 - d)).toLong()),
                weekIndex = w,
                dayOfWeekIndex = d,
                completed = intensity,
                scheduled = if (d == 6 && w % 3 == 0) 0 else 4,
                intensity = intensity,
            )
        }
    }
    val smoothed = listOf(
        0.0, 0.0, 0.0, 0.0, 0.0, 0.5, 2.0, 4.5, 6.0, 4.0, 2.5, 1.5,
        1.0, 1.5, 1.0, 0.5, 1.0, 2.5, 3.5, 4.0, 5.2, 4.5, 2.0, 0.5,
    )
    val stats = listOf(
        DayOfWeekStat(DayOfWeek.MONDAY, 18, 20, 90.0),
        DayOfWeekStat(DayOfWeek.TUESDAY, 16, 20, 80.0),
        DayOfWeekStat(DayOfWeek.WEDNESDAY, 15, 20, 75.0),
        DayOfWeekStat(DayOfWeek.THURSDAY, 14, 20, 70.0),
        DayOfWeekStat(DayOfWeek.FRIDAY, 12, 20, 60.0),
        DayOfWeekStat(DayOfWeek.SATURDAY, 19, 20, 95.0),
        DayOfWeekStat(DayOfWeek.SUNDAY, 17, 20, 85.0),
    )
    return AnalyticsUiState(
        habits = habits,
        selectedHabitId = null,
        heatmapCells = cells,
        timeOfDayCurve = TimeOfDayCurve(
            rawCounts = smoothed.map { it.roundToInt() },
            smoothedValues = smoothed,
            strongestWindow = TimeWindow(7, 10, 4.8),
            weakestActiveWindow = TimeWindow(14, 17, 0.8),
        ),
        dayOfWeekBreakdown = DayOfWeekBreakdown(
            stats = stats,
            strongestDay = DayOfWeek.SATURDAY,
            weakestDay = DayOfWeek.FRIDAY,
        ),
        totalCompletions = 111,
        damageByHabit = listOf(
            HabitDamageStat("h1", "Morning walk", HabitCategory.HEALTH, "#1A7F64", 620, 62),
            HabitDamageStat("h2", "Read 20 pages", HabitCategory.STUDY, "#C87D1A", 480, 49),
        ),
    )
}
