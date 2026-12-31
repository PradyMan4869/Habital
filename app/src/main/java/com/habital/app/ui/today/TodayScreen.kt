package com.habital.app.ui.today

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.habital.app.domain.campaign.DamageCalculator
import com.habital.app.domain.model.AvatarClass
import com.habital.app.domain.model.BossSealStatus
import com.habital.app.domain.model.HabitCategory
import com.habital.app.domain.model.HabitKind
import com.habital.app.domain.model.ScheduleRule
import com.habital.app.domain.model.SubTaskItem
import com.habital.app.domain.model.ThemeMode
import com.habital.app.ui.hero.heroDrawableForClass
import com.habital.app.ui.theme.HabitIconCatalog
import com.habital.app.ui.theme.HabitalTheme
import com.habital.app.ui.theme.HabitalThemeTokens
import com.habital.app.ui.theme.parseHabitColor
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
    val iconKey: String = "leaf",
    val category: HabitCategory = HabitCategory.GENERAL,
    val habitKind: HabitKind = HabitKind.BOOLEAN,
    val targetValue: Double = 1.0,
    val unitLabel: String = "",
    val badHabitMaxDamage: Int = 10,
    val cleanStreakDay: Int = 0,
    val estimatedDamage: Int,
    val penaltyMultiplier: Double,
    val equipmentMultiplier: Double = 1.0,
    val missedCount: Int,
    val isCompletedToday: Boolean,
    val isRelapseToday: Boolean = false,
    val recordedValueToday: Double? = null,
    val quotaText: String? = null,
    val activeRule: ScheduleRule? = null,
    val isEarlyEligible: Boolean = false,
    val upcomingCountdownLabel: String? = null,
    val bossSeal: BossSealStatus = BossSealStatus(isSealed = false),
)

data class TodayTaskUi(
    val id: String,
    val title: String,
    val dueDateLabel: String? = null,
    val isCompleted: Boolean = false,
    val minionDamage: Int = 5,
    val subTasks: List<SubTaskItem> = emptyList(),
)

data class TodayUiState(
    val dateLabel: String = "Today",
    val isPausedGlobally: Boolean = false,
    val campaignBanner: TodayCampaignBannerUi? = null,
    val heroHp: Int = 100,
    val heroMaxHp: Int = 100,
    val avatarName: String = "Traveler",
    val avatarClass: AvatarClass = AvatarClass.SCOUT,
    val recoveryHabits: List<TodayHabitUi> = emptyList(),
    val dueHabits: List<TodayHabitUi> = emptyList(),
    val completedHabits: List<TodayHabitUi> = emptyList(),
    val upcomingHabits: List<TodayHabitUi> = emptyList(),
    val minionTasks: List<TodayTaskUi> = emptyList(),
    val isLoading: Boolean = false,
) {
    val isEmpty: Boolean
        get() = recoveryHabits.isEmpty() && dueHabits.isEmpty() && completedHabits.isEmpty() && upcomingHabits.isEmpty() && minionTasks.isEmpty()
}

@Composable
fun TodayScreen(
    uiState: TodayUiState,
    onToggleHabit: (TodayHabitUi) -> Unit,
    onOpenHabitDetail: (String) -> Unit,
    onOpenCampaign: () -> Unit,
    onAddHabit: () -> Unit,
    modifier: Modifier = Modifier,
    onCompleteNumericHabit: ((TodayHabitUi, Double) -> Unit)? = null,
    onLogBadHabit: ((TodayHabitUi, Boolean) -> Unit)? = null,
    onCompleteEarly: ((TodayHabitUi) -> Unit)? = null,
    onEditHabit: ((String) -> Unit)? = null,
    onDeleteHabit: ((String) -> Unit)? = null,
    onCreateTask: ((String) -> Unit)? = null,
    onToggleTask: ((String) -> Unit)? = null,
    onAddSubTask: ((String, String) -> Unit)? = null,
    onToggleSubTask: ((String) -> Unit)? = null,
    onDeleteTask: ((String) -> Unit)? = null,
    rightPane: (@Composable () -> Unit)? = null,
) {
    val dueTotal = uiState.recoveryHabits.size + uiState.dueHabits.size + uiState.completedHabits.size
    val doneCount = uiState.completedHabits.size
    var numericDialogHabit by remember { mutableStateOf<TodayHabitUi?>(null) }
    var actionMenuHabit by remember { mutableStateOf<TodayHabitUi?>(null) }
    var deleteConfirmHabit by remember { mutableStateOf<TodayHabitUi?>(null) }
    var upcomingExpanded by remember { mutableStateOf(false) }
    var showAddTaskDialog by remember { mutableStateOf(false) }

    val handleToggle: (TodayHabitUi) -> Unit = { habit ->
        if (!habit.isCompletedToday && habit.habitKind == HabitKind.NUMERIC && onCompleteNumericHabit != null) {
            numericDialogHabit = habit
        } else {
            onToggleHabit(habit)
        }
    }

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
                            avatarName = uiState.avatarName,
                            avatarClass = uiState.avatarClass,
                            heroHp = uiState.heroHp,
                            heroMaxHp = uiState.heroMaxHp,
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
                                onToggle = { handleToggle(habit) },
                                onLogBadHabit = onLogBadHabit?.let { cb -> { relapse -> cb(habit, relapse) } },
                                onOpenDetail = { onOpenHabitDetail(habit.id) },
                                onLongPress = if (onEditHabit != null || onDeleteHabit != null) {
                                    { actionMenuHabit = habit }
                                } else null,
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
                                onToggle = { handleToggle(habit) },
                                onLogBadHabit = onLogBadHabit?.let { cb -> { relapse -> cb(habit, relapse) } },
                                onOpenDetail = { onOpenHabitDetail(habit.id) },
                                onLongPress = if (onEditHabit != null || onDeleteHabit != null) {
                                    { actionMenuHabit = habit }
                                } else null,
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
                                onToggle = { handleToggle(habit) },
                                onLogBadHabit = onLogBadHabit?.let { cb -> { relapse -> cb(habit, relapse) } },
                                onOpenDetail = { onOpenHabitDetail(habit.id) },
                                onLongPress = if (onEditHabit != null || onDeleteHabit != null) {
                                    { actionMenuHabit = habit }
                                } else null,
                            )
                        }
                    }

                    if (uiState.upcomingHabits.isNotEmpty()) {
                        item(key = "header_upcoming") {
                            Surface(
                                onClick = { upcomingExpanded = !upcomingExpanded },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Upcoming (${uiState.upcomingHabits.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Icon(
                                        imageVector = if (upcomingExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = if (upcomingExpanded) "Collapse upcoming" else "Expand upcoming",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        if (upcomingExpanded) {
                            items(uiState.upcomingHabits, key = { "up_${it.id}" }) { habit ->
                                UpcomingHabitRow(
                                    habit = habit,
                                    onCompleteEarly = onCompleteEarly?.let { cb -> { cb(habit) } },
                                    onOpenDetail = { onOpenHabitDetail(habit.id) },
                                )
                            }
                        }
                    }
                }

                if (onCreateTask != null || uiState.minionTasks.isNotEmpty()) {
                    item(key = "header_tasks") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TaskAlt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Tasks & Minions",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                            if (onCreateTask != null) {
                                TextButton(onClick = { showAddTaskDialog = true }) {
                                    Text("+ Task")
                                }
                            }
                        }
                    }
                    items(uiState.minionTasks, key = { "task_${it.id}" }) { task ->
                        MinionTaskCard(
                            task = task,
                            onToggle = { onToggleTask?.invoke(task.id) },
                            onAddSubTask = { title -> onAddSubTask?.invoke(task.id, title) },
                            onToggleSubTask = { subId -> onToggleSubTask?.invoke(subId) },
                            onDelete = { onDeleteTask?.invoke(task.id) },
                        )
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
                            avatarName = uiState.avatarName,
                            avatarClass = uiState.avatarClass,
                            heroHp = uiState.heroHp,
                            heroMaxHp = uiState.heroMaxHp,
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

    val dialogHabit = numericDialogHabit
    if (dialogHabit != null && onCompleteNumericHabit != null) {
        NumericEntryDialog(
            habit = dialogHabit,
            onDismiss = { numericDialogHabit = null },
            onSave = { value ->
                numericDialogHabit = null
                onCompleteNumericHabit(dialogHabit, value)
            },
        )
    }

    val menuHabit = actionMenuHabit
    if (menuHabit != null) {
        AlertDialog(
            onDismissRequest = { actionMenuHabit = null },
            title = { Text(menuHabit.title) },
            text = {
                Text(
                    text = "Choose an action for this habit.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                if (onEditHabit != null) {
                    Button(
                        onClick = {
                            actionMenuHabit = null
                            onEditHabit(menuHabit.id)
                        },
                    ) {
                        Text("Edit")
                    }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onDeleteHabit != null) {
                        TextButton(
                            onClick = {
                                actionMenuHabit = null
                                deleteConfirmHabit = menuHabit
                            },
                        ) {
                            Text("Delete", color = HabitalThemeTokens.colors.boss)
                        }
                    }
                    TextButton(onClick = { actionMenuHabit = null }) {
                        Text("Cancel")
                    }
                }
            },
        )
    }

    val confirmDelete = deleteConfirmHabit
    if (confirmDelete != null && onDeleteHabit != null) {
        AlertDialog(
            onDismissRequest = { deleteConfirmHabit = null },
            title = { Text("Delete ${confirmDelete.title}?") },
            text = {
                Text(
                    text = "This removes the habit and all its history. Boss HP and damage dealt will rescale from your remaining habits.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        deleteConfirmHabit = null
                        onDeleteHabit(confirmDelete.id)
                    },
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmHabit = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showAddTaskDialog && onCreateTask != null) {
        var newTaskTitle by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddTaskDialog = false },
            title = { Text("Add minion task") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Standalone tasks deal bonus damage to the active boss when completed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = newTaskTitle,
                        onValueChange = { newTaskTitle = it },
                        label = { Text("Task title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newTaskTitle.trim()
                        if (trimmed.isNotEmpty()) {
                            onCreateTask(trimmed)
                            showAddTaskDialog = false
                        }
                    },
                    enabled = newTaskTitle.isNotBlank(),
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddTaskDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun UpcomingHabitRow(
    habit: TodayHabitUi,
    onCompleteEarly: (() -> Unit)?,
    onOpenDetail: () -> Unit,
) {
    val extended = HabitalThemeTokens.colors
    val dotColor = parseHabitColor(habit.accentHex, MaterialTheme.colorScheme.primary)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetail),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, extended.border),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                modifier = Modifier.size(32.dp),
                shape = CircleShape,
                color = dotColor.copy(alpha = 0.14f),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = HabitIconCatalog.iconFor(habit.iconKey),
                        contentDescription = null,
                        tint = dotColor,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = habit.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = habit.upcomingCountdownLabel ?: habit.scheduleLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (habit.isEarlyEligible && onCompleteEarly != null) {
                OutlinedButton(
                    onClick = onCompleteEarly,
                    modifier = Modifier.height(34.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                ) {
                    Text(
                        text = "Early · 0.85x",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}

@Composable
private fun MinionTaskCard(
    task: TodayTaskUi,
    onToggle: () -> Unit,
    onAddSubTask: (String) -> Unit,
    onToggleSubTask: (String) -> Unit,
    onDelete: () -> Unit,
) {
    val extended = HabitalThemeTokens.colors
    var expanded by remember { mutableStateOf(false) }
    var newSubText by remember { mutableStateOf("") }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, extended.border),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onToggle),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        modifier = Modifier.size(24.dp),
                        shape = CircleShape,
                        color = if (task.isCompleted) MaterialTheme.colorScheme.primary else Color.Transparent,
                        border = BorderStroke(2.dp, if (task.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary),
                    ) {
                        if (task.isCompleted) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                        ),
                        color = if (task.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (task.dueDateLabel != null || task.subTasks.isNotEmpty()) {
                        val subSummary = if (task.subTasks.isNotEmpty()) {
                            "${task.subTasks.count { it.isCompleted }}/${task.subTasks.size} sub-tasks"
                        } else {
                            null
                        }
                        Text(
                            text = listOfNotNull(task.dueDateLabel, subSummary).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = "+${task.minionDamage} dmg",
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                TextButton(
                    onClick = { expanded = !expanded },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Hide sub-tasks" else "Show sub-tasks",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            if (expanded) {
                Column(
                    modifier = Modifier.padding(start = 42.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    task.subTasks.forEach { sub ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleSubTask(sub.id) },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (sub.isCompleted) Icons.Rounded.Check else Icons.Rounded.Add,
                                contentDescription = null,
                                tint = if (sub.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = sub.title,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    textDecoration = if (sub.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                ),
                                color = if (sub.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedTextField(
                            value = newSubText,
                            onValueChange = { newSubText = it },
                            placeholder = { Text("Add sub-task") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = {
                                val clean = newSubText.trim()
                                if (clean.isNotEmpty()) {
                                    onAddSubTask(clean)
                                    newSubText = ""
                                }
                            },
                            enabled = newSubText.isNotBlank(),
                        ) {
                            Text("Add")
                        }
                    }
                    TextButton(
                        onClick = onDelete,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = null,
                            tint = extended.boss,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Delete task", style = MaterialTheme.typography.labelSmall, color = extended.boss)
                    }
                }
            }
        }
    }
}

@Composable
private fun NumericEntryDialog(
    habit: TodayHabitUi,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit,
) {
    val defaultText = if (habit.targetValue % 1.0 == 0.0) {
        habit.targetValue.toLong().toString()
    } else {
        habit.targetValue.toString()
    }
    var rawValue by remember(habit.id) { mutableStateOf(defaultText) }
    val parsedValue = rawValue.toDoubleOrNull()?.coerceAtLeast(0.0)
    val previewDamage = if (parsedValue != null && habit.activeRule != null) {
        DamageCalculator.calculate(
            rule = habit.activeRule,
            missedCount = habit.missedCount,
            category = habit.category,
            equipmentMultiplier = habit.equipmentMultiplier,
            habitKind = HabitKind.NUMERIC,
            targetValue = habit.targetValue,
            recordedValue = parsedValue,
        ).damageDealt
    } else if (parsedValue != null && habit.targetValue > 0.0) {
        val ratio = (parsedValue / habit.targetValue).coerceIn(0.0, 1.25)
        (habit.estimatedDamage * ratio).toInt()
    } else {
        null
    }

    val unitHint = if (habit.unitLabel.isNotBlank()) " (${habit.unitLabel})" else ""

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log ${habit.title}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Target: $defaultText$unitHint",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = rawValue,
                    onValueChange = { input ->
                        if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d*$"))) {
                            rawValue = input
                        }
                    },
                    label = { Text("Logged value$unitHint") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (previewDamage != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = "Damage preview: $previewDamage dmg",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { parsedValue?.let(onSave) },
                enabled = parsedValue != null,
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun CompactCampaignBanner(
    banner: TodayCampaignBannerUi,
    avatarName: String,
    avatarClass: AvatarClass,
    heroHp: Int,
    heroMaxHp: Int,
    onClick: () -> Unit,
) {
    val extended = HabitalThemeTokens.colors
    val targetProgress = if (banner.hpMax > 0) {
        (banner.hpRemaining.toFloat() / banner.hpMax.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val progress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(420),
        label = "bannerBossHp",
    )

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
                    Surface(
                        modifier = Modifier.size(26.dp),
                        shape = CircleShape,
                        color = Color(0xFFF7F6F1),
                        border = BorderStroke(1.dp, extended.border),
                    ) {
                        Image(
                            painter = painterResource(id = heroDrawableForClass(avatarClass)),
                            contentDescription = avatarName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(2.dp),
                        )
                    }
                    Text(
                        text = banner.chapterTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "HP $heroHp/$heroMaxHp",
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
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

            Text(
                text = "${banner.bossName}: ${banner.hpRemaining} / ${banner.hpMax} HP left",
                style = MaterialTheme.typography.labelSmall,
                color = extended.boss,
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TodayHabitRow(
    habit: TodayHabitUi,
    onToggle: () -> Unit,
    onLogBadHabit: ((isRelapse: Boolean) -> Unit)?,
    onOpenDetail: () -> Unit,
    onLongPress: (() -> Unit)? = null,
) {
    val extended = HabitalThemeTokens.colors
    val dotColor = parseHabitColor(habit.accentHex, MaterialTheme.colorScheme.primary)
    val checkScale by animateFloatAsState(
        targetValue = if (habit.isCompletedToday) 1.08f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "checkScale",
    )
    val checkBg by animateColorAsState(
        targetValue = when {
            habit.isCompletedToday && habit.isRelapseToday -> extended.boss
            habit.isCompletedToday -> MaterialTheme.colorScheme.primary
            else -> Color.Transparent
        },
        label = "checkBg",
    )
    val borderColor = when {
        habit.isCompletedToday && habit.isRelapseToday -> extended.boss.copy(alpha = 0.45f)
        habit.isCompletedToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        else -> extended.border
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onOpenDetail,
                onLongClick = onLongPress,
            ),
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Generous 48dp touch target for one-tap check-in / icon badge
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
                        modifier = Modifier
                            .size(34.dp)
                            .scale(checkScale),
                        shape = CircleShape,
                        color = if (habit.isCompletedToday) checkBg else dotColor.copy(alpha = 0.14f),
                        border = BorderStroke(
                            width = 1.5.dp,
                            color = when {
                                habit.isCompletedToday && habit.isRelapseToday -> extended.boss
                                habit.isCompletedToday -> MaterialTheme.colorScheme.primary
                                else -> dotColor
                            },
                        ),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = when {
                                    habit.isCompletedToday && habit.isRelapseToday -> Icons.Rounded.Close
                                    habit.isCompletedToday -> Icons.Rounded.Check
                                    else -> HabitIconCatalog.iconFor(habit.iconKey)
                                },
                                contentDescription = null,
                                tint = when {
                                    habit.isCompletedToday -> Color.White
                                    else -> dotColor
                                },
                                modifier = Modifier.size(18.dp),
                            )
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
                            text = habitSubtitle(habit),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (habit.category != HabitCategory.GENERAL) {
                            CategoryBadge(category = habit.category)
                        }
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
                        isRelapse = habit.isRelapseToday,
                    )
                    if (!habit.isCompletedToday &&
                        habit.habitKind != HabitKind.BAD_HABIT &&
                        habit.missedCount > 0 &&
                        habit.penaltyMultiplier < 0.99
                    ) {
                        PenaltyBadge(multiplier = habit.penaltyMultiplier)
                    }
                }
            }

            if (habit.bossSeal.isSealed) {
                Surface(
                    modifier = Modifier.padding(start = 54.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = extended.bossContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = extended.onBossContainer,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "Sealed by task: ${habit.bossSeal.blockingTaskTitle ?: "Linked task"} (0 dmg)",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = extended.onBossContainer,
                        )
                    }
                }
            }

            if (!habit.isCompletedToday && habit.habitKind == HabitKind.BAD_HABIT && onLogBadHabit != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 54.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { onLogBadHabit(false) },
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    ) {
                        Text("Clean (+${habit.estimatedDamage})", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { onLogBadHabit(true) },
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp),
                        border = BorderStroke(1.dp, extended.boss),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    ) {
                        Text(
                            text = "Slipped (0)",
                            style = MaterialTheme.typography.labelMedium,
                            color = extended.boss,
                        )
                    }
                }
            }
        }
    }
}

private fun habitSubtitle(habit: TodayHabitUi): String {
    return when {
        habit.isCompletedToday && habit.isRelapseToday -> "Slipped today · streak reset"
        habit.isCompletedToday && habit.habitKind == HabitKind.NUMERIC && habit.recordedValueToday != null -> {
            val v = habit.recordedValueToday
            val vStr = if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.US, "%.1f", v)
            val unit = if (habit.unitLabel.isNotBlank()) " ${habit.unitLabel}" else ""
            "Logged $vStr$unit"
        }
        habit.habitKind == HabitKind.BAD_HABIT -> "Clean day ${habit.cleanStreakDay.coerceAtLeast(1)} · cap ${habit.badHabitMaxDamage}"
        habit.habitKind == HabitKind.NUMERIC -> {
            val t = habit.targetValue
            val tStr = if (t % 1.0 == 0.0) t.toLong().toString() else String.format(Locale.US, "%.1f", t)
            val unit = if (habit.unitLabel.isNotBlank()) " ${habit.unitLabel}" else ""
            "Goal $tStr$unit · ${habit.scheduleLabel}"
        }
        else -> habit.scheduleLabel
    }
}

@Composable
private fun CategoryBadge(category: HabitCategory) {
    val multText = String.format(Locale.US, "%.2fx", category.damageMultiplier)
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Text(
            text = "${category.label} · $multText",
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DamageBadge(
    damage: Int,
    completed: Boolean,
    isRelapse: Boolean = false,
) {
    val extended = HabitalThemeTokens.colors
    val bg = when {
        completed && isRelapse -> extended.bossContainer
        completed -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val fg = when {
        completed && isRelapse -> extended.onBossContainer
        completed -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSecondaryContainer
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
                text = when {
                    completed && isRelapse -> "0 dmg"
                    completed -> "-$damage"
                    else -> "$damage dmg"
                },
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
            iconKey = "walk",
            category = HabitCategory.HEALTH,
            estimatedDamage = 9,
            penaltyMultiplier = 0.85,
            missedCount = 1,
            isCompletedToday = false,
        ),
    ),
    dueHabits = listOf(
        TodayHabitUi(
            id = "h2",
            title = "Daily steps",
            scheduleLabel = "Daily",
            accentHex = "#3B82A6",
            iconKey = "fitness",
            category = HabitCategory.EXERCISE,
            habitKind = HabitKind.NUMERIC,
            targetValue = 8000.0,
            unitLabel = "steps",
            estimatedDamage = 13,
            penaltyMultiplier = 1.0,
            missedCount = 0,
            isCompletedToday = false,
        ),
        TodayHabitUi(
            id = "h3",
            title = "No late sugar",
            scheduleLabel = "Daily",
            accentHex = "#C94B43",
            iconKey = "shield",
            category = HabitCategory.HEALTH,
            habitKind = HabitKind.BAD_HABIT,
            cleanStreakDay = 4,
            badHabitMaxDamage = 10,
            estimatedDamage = 4,
            penaltyMultiplier = 1.0,
            missedCount = 0,
            isCompletedToday = false,
        ),
    ),
    completedHabits = listOf(
        TodayHabitUi(
            id = "h4",
            title = "Read 20 pages",
            scheduleLabel = "Daily",
            accentHex = "#7B5EA7",
            iconKey = "book",
            category = HabitCategory.STUDY,
            estimatedDamage = 13,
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
            onCompleteNumericHabit = { _, _ -> },
            onLogBadHabit = { _, _ -> },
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
            onCompleteNumericHabit = { _, _ -> },
            onLogBadHabit = { _, _ -> },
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
            onCompleteNumericHabit = { _, _ -> },
            onLogBadHabit = { _, _ -> },
        )
    }
}
