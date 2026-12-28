package com.habital.app.ui.today

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.habital.app.R
import com.habital.app.domain.model.ThemeMode
import com.habital.app.ui.theme.HabitalTheme
import com.habital.app.ui.theme.HabitalThemeTokens
import java.util.Locale

data class TodayCampaignBannerUi(
    val campaignTitle: String,
    val bossName: String,
    val chapterTitle: String,
    val hpRemaining: Int,
    val hpMax: Int,
    val isPrologue: Boolean,
)

data class TodayHabitUi(
    val id: String,
    val title: String,
    val scheduleLabel: String,
    val accentHex: String,
    val estimatedDamage: Int,
    val penaltyMultiplier: Double,
    val missedCount: Int,
    val isCompletedToday: Boolean,
    val quotaText: String? = null,
)

data class TodayUiState(
    val dateLabel: String = "Today",
    val isPausedGlobally: Boolean = false,
    val campaignBanner: TodayCampaignBannerUi? = null,
    val recoveryHabits: List<TodayHabitUi> = emptyList(),
    val dueHabits: List<TodayHabitUi> = emptyList(),
    val completedHabits: List<TodayHabitUi> = emptyList(),
    val isLoading: Boolean = false,
) {
    val isEmpty: Boolean
        get() = recoveryHabits.isEmpty() && dueHabits.isEmpty() && completedHabits.isEmpty()
}

@Composable
fun TodayScreen(
    uiState: TodayUiState,
    onToggleHabit: (TodayHabitUi) -> Unit,
    onOpenHabitDetail: (String) -> Unit,
    onOpenCampaign: () -> Unit,
    onAddHabit: () -> Unit,
    modifier: Modifier = Modifier,
    rightPane: (@Composable () -> Unit)? = null,
) {
    val dueTotal = uiState.recoveryHabits.size + uiState.dueHabits.size + uiState.completedHabits.size
    val doneCount = uiState.completedHabits.size

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val isExpanded = maxWidth >= 840.dp
        val isMedium = maxWidth >= 600.dp && !isExpanded

        val habitListContent: @Composable (Modifier) -> Unit = { listModifier ->
            LazyColumn(
                modifier = listModifier.fillMaxHeight(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (uiState.campaignBanner != null && !(isExpanded && rightPane != null)) {
                    item(key = "campaign_banner") {
                        CompactCampaignBanner(
                            banner = uiState.campaignBanner,
                            onClick = onOpenCampaign,
                        )
                    }
                }

                if (uiState.isPausedGlobally) {
                    item(key = "pause_notice") {
                        PauseNoticeCard()
                    }
                }

                item(key = "date_summary") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = uiState.dateLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        if (dueTotal > 0) {
                            Text(
                                text = "$doneCount of $dueTotal done",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                if (uiState.isEmpty && !uiState.isLoading) {
                    item(key = "empty_state") {
                        TodayEmptyState(onAddHabit = onAddHabit)
                    }
                } else {
                    if (uiState.recoveryHabits.isNotEmpty()) {
                        item(key = "header_recovery") {
                            SectionHeader(
                                title = "Recovery / Overdue",
                                count = uiState.recoveryHabits.size,
                                accent = HabitalThemeTokens.colors.boss,
                            )
                        }
                        items(uiState.recoveryHabits, key = { "rec_${it.id}" }) { habit ->
                            TodayHabitRow(
                                habit = habit,
                                onToggle = { onToggleHabit(habit) },
                                onOpenDetail = { onOpenHabitDetail(habit.id) },
                            )
                        }
                    }

                    if (uiState.dueHabits.isNotEmpty()) {
                        item(key = "header_due") {
                            SectionHeader(
                                title = "Due Today",
                                count = uiState.dueHabits.size,
                                accent = MaterialTheme.colorScheme.primary,
                            )
                        }
                        items(uiState.dueHabits, key = { "due_${it.id}" }) { habit ->
                            TodayHabitRow(
                                habit = habit,
                                onToggle = { onToggleHabit(habit) },
                                onOpenDetail = { onOpenHabitDetail(habit.id) },
                            )
                        }
                    }

                    if (uiState.completedHabits.isNotEmpty()) {
                        item(key = "header_done") {
                            SectionHeader(
                                title = "Done Today",
                                count = uiState.completedHabits.size,
                                accent = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        items(uiState.completedHabits, key = { "done_${it.id}" }) { habit ->
                            TodayHabitRow(
                                habit = habit,
                                onToggle = { onToggleHabit(habit) },
                                onOpenDetail = { onOpenHabitDetail(habit.id) },
                            )
                        }
                    }
                }
            }
        }

        if (isExpanded) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                habitListContent(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(top = 12.dp, end = 12.dp, bottom = 16.dp),
                ) {
                    if (rightPane != null) {
                        rightPane()
                    } else if (uiState.campaignBanner != null) {
                        CompactCampaignBanner(
                            banner = uiState.campaignBanner,
                            onClick = onOpenCampaign,
                        )
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                habitListContent(
                    Modifier
                        .then(if (isMedium) Modifier.widthIn(max = 760.dp) else Modifier)
                        .fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun CompactCampaignBanner(
    banner: TodayCampaignBannerUi,
    onClick: () -> Unit,
) {
    val extended = HabitalThemeTokens.colors
    val progress = if (banner.hpMax > 0) {
        (banner.hpRemaining.toFloat() / banner.hpMax.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, extended.border),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.habital_emblem),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                    Text(
                        text = banner.chapterTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "${banner.hpRemaining} / ${banner.hpMax} HP",
                    style = MaterialTheme.typography.labelMedium,
                    color = extended.boss,
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = extended.boss,
                trackColor = extended.bossContainer,
                strokeCap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun PauseNoticeCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.PauseCircleOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = "Pause mode is on. Missed days do not count right now.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    count: Int,
    accent: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(accent),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TodayHabitRow(
    habit: TodayHabitUi,
    onToggle: () -> Unit,
    onOpenDetail: () -> Unit,
) {
    val extended = HabitalThemeTokens.colors
    val dotColor = parseHexColor(habit.accentHex, MaterialTheme.colorScheme.primary)
    val checkBg by animateColorAsState(
        targetValue = if (habit.isCompletedToday) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "checkBg",
    )
    val borderColor = if (habit.isCompletedToday) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    } else {
        extended.border
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetail),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (habit.isCompletedToday) {
                MaterialTheme.colorScheme.surfaceContainerLow
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Generous 48dp touch target for one-tap check-in
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(
                        role = Role.Checkbox,
                        onClick = onToggle,
                    )
                    .semantics {
                        contentDescription = if (habit.isCompletedToday) {
                            "Undo ${habit.title}"
                        } else {
                            "Complete ${habit.title}"
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier.size(28.dp),
                    shape = CircleShape,
                    color = checkBg,
                    border = BorderStroke(
                        width = 2.dp,
                        color = if (habit.isCompletedToday) MaterialTheme.colorScheme.primary else dotColor,
                    ),
                ) {
                    if (habit.isCompletedToday) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = habit.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (habit.isCompletedToday) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                    color = if (habit.isCompletedToday) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = habit.scheduleLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (habit.quotaText != null) {
                        Text(
                            text = habit.quotaText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                DamageBadge(
                    damage = habit.estimatedDamage,
                    completed = habit.isCompletedToday,
                )
                if (!habit.isCompletedToday && habit.missedCount > 0 && habit.penaltyMultiplier < 0.99) {
                    PenaltyBadge(multiplier = habit.penaltyMultiplier)
                }
            }
        }
    }
}

@Composable
private fun DamageBadge(
    damage: Int,
    completed: Boolean,
) {
    val bg = if (completed) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val fg = if (completed) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = if (completed) "-$damage" else "$damage dmg",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = fg,
            )
        }
    }
}

@Composable
private fun PenaltyBadge(multiplier: Double) {
    val extended = HabitalThemeTokens.colors
    val label = String.format(Locale.US, "%.2fx", multiplier)
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = extended.bossContainer,
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = extended.onBossContainer,
        )
    }
}

@Composable
private fun TodayEmptyState(onAddHabit: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "No habits due today",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Add your first habit to start the expedition. Daily checks deal damage to the active boss.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onAddHabit,
                modifier = Modifier.height(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "Add habit")
            }
        }
    }
}

internal fun parseHexColor(hex: String, fallback: Color): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: IllegalArgumentException) {
        fallback
    }
}

private val previewTodayState = TodayUiState(
    dateLabel = "Sunday, Dec 27",
    campaignBanner = TodayCampaignBannerUi(
        campaignTitle = "The Frostgate Watch",
        bossName = "Rime Warden",
        chapterTitle = "Ch. 1 · The Frozen Gate",
        hpRemaining = 260,
        hpMax = 340,
        isPrologue = true,
    ),
    recoveryHabits = listOf(
        TodayHabitUi(
            id = "h1",
            title = "Morning walk",
            scheduleLabel = "Daily",
            accentHex = "#1A7F64",
            estimatedDamage = 9,
            penaltyMultiplier = 0.85,
            missedCount = 1,
            isCompletedToday = false,
        ),
    ),
    dueHabits = listOf(
        TodayHabitUi(
            id = "h2",
            title = "Clean desk",
            scheduleLabel = "Every 5 days",
            accentHex = "#C87D1A",
            estimatedDamage = 33,
            penaltyMultiplier = 1.0,
            missedCount = 0,
            isCompletedToday = false,
        ),
        TodayHabitUi(
            id = "h3",
            title = "Strength training",
            scheduleLabel = "3 times a week",
            accentHex = "#4C6EF5",
            estimatedDamage = 19,
            penaltyMultiplier = 1.0,
            missedCount = 0,
            isCompletedToday = false,
            quotaText = "1/3 this week",
        ),
    ),
    completedHabits = listOf(
        TodayHabitUi(
            id = "h4",
            title = "Read 20 pages",
            scheduleLabel = "Daily",
            accentHex = "#1A7F64",
            estimatedDamage = 10,
            penaltyMultiplier = 1.0,
            missedCount = 0,
            isCompletedToday = true,
        ),
    ),
)

@Preview(showBackground = true, name = "Today Light")
@Composable
private fun TodayScreenLightPreview() {
    HabitalTheme(themeMode = ThemeMode.LIGHT) {
        TodayScreen(
            uiState = previewTodayState,
            onToggleHabit = {},
            onOpenHabitDetail = {},
            onOpenCampaign = {},
            onAddHabit = {},
        )
    }
}

@Preview(showBackground = true, name = "Today Dark")
@Composable
private fun TodayScreenDarkPreview() {
    HabitalTheme(themeMode = ThemeMode.DARK) {
        TodayScreen(
            uiState = previewTodayState,
            onToggleHabit = {},
            onOpenHabitDetail = {},
            onOpenCampaign = {},
            onAddHabit = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 960, heightDp = 640, name = "Today Tablet")
@Composable
private fun TodayScreenTabletPreview() {
    HabitalTheme(themeMode = ThemeMode.LIGHT) {
        TodayScreen(
            uiState = previewTodayState,
            onToggleHabit = {},
            onOpenHabitDetail = {},
            onOpenCampaign = {},
            onAddHabit = {},
        )
    }
}
