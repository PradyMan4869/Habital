package com.habital.app.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.habital.app.data.repository.HabitRepository
import com.habital.app.domain.campaign.DamageCalculator
import com.habital.app.domain.campaign.RpgProgression
import com.habital.app.domain.model.BossSealStatus
import com.habital.app.domain.model.CampaignState
import com.habital.app.domain.model.CompletionEvent
import com.habital.app.domain.model.Habit
import com.habital.app.domain.model.HabitCategory
import com.habital.app.domain.model.HabitKind
import com.habital.app.domain.model.IntervalAnchorMode
import com.habital.app.domain.model.PausePeriod
import com.habital.app.domain.model.QuotaWindowMode
import com.habital.app.domain.model.ScheduleRule
import com.habital.app.domain.model.ScheduleType
import com.habital.app.domain.model.SubTaskItem
import com.habital.app.domain.model.TaskItem
import com.habital.app.domain.scheduling.ScheduleEvaluator
import com.habital.app.domain.tasks.TaskEngine
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

data class TodayFeedbackMessage(
    val text: String,
    val undoHabitId: String? = null,
)

class TodayViewModel(
    private val repository: HabitRepository,
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() },
) : ViewModel() {

    private val _feedback = MutableSharedFlow<TodayFeedbackMessage>(extraBufferCapacity = 4)
    val feedback: SharedFlow<TodayFeedbackMessage> = _feedback.asSharedFlow()

    val uiState: StateFlow<TodayUiState> = combine(
        repository.habits,
        repository.scheduleRules,
        repository.completionEvents,
        repository.pausePeriods,
        repository.activeCampaignState,
    ) { habits, rules, events, pauses, campaignState ->
        Triple(habits to rules, events to pauses, campaignState)
    }.combine(
        combine(repository.tasks, repository.subTasks) { t, s -> t to s },
    ) { (habitRules, eventPauses, campaignState), (tasks, subTasks) ->
        buildState(
            habits = habitRules.first,
            rules = habitRules.second,
            events = eventPauses.first,
            pauses = eventPauses.second,
            campaignState = campaignState,
            tasks = tasks,
            subTasks = subTasks,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TodayUiState(isLoading = true),
    )

    fun toggleHabit(habit: TodayHabitUi) {
        val today = ScheduleEvaluator.logicalDate(Instant.now(), zoneIdProvider())
        viewModelScope.launch {
            if (habit.isCompletedToday) {
                val undone = repository.undoCompletionToday(habit.id, today)
                if (undone) {
                    _feedback.tryEmit(TodayFeedbackMessage(text = "Undid ${habit.title}."))
                }
            } else {
                val result = repository.completeHabitToday(
                    habitId = habit.id,
                    targetDate = today,
                    recordedValue = if (habit.habitKind == HabitKind.NUMERIC) habit.targetValue else 1.0,
                    isRelapse = false,
                )
                if (result != null) {
                    val msg = if (habit.bossSeal.isSealed) {
                        "${habit.title} done, but sealed (0 dmg). Finish ${habit.bossSeal.blockingTaskTitle ?: "linked task"} first."
                    } else {
                        "${habit.title} done. Dealt ${result.damageDealt} damage."
                    }
                    _feedback.tryEmit(
                        TodayFeedbackMessage(
                            text = msg,
                            undoHabitId = habit.id,
                        ),
                    )
                }
            }
        }
    }

    fun completeEarly(habit: TodayHabitUi) {
        val today = ScheduleEvaluator.logicalDate(Instant.now(), zoneIdProvider())
        viewModelScope.launch {
            val result = repository.completeHabitToday(
                habitId = habit.id,
                targetDate = today,
                recordedValue = if (habit.habitKind == HabitKind.NUMERIC) habit.targetValue else 1.0,
                isRelapse = false,
            )
            if (result != null) {
                _feedback.tryEmit(
                    TodayFeedbackMessage(
                        text = "${habit.title} done early (0.85x). Dealt ${result.damageDealt} damage.",
                        undoHabitId = habit.id,
                    ),
                )
            }
        }
    }

    fun completeNumericHabit(habit: TodayHabitUi, recordedValue: Double) {
        val today = ScheduleEvaluator.logicalDate(Instant.now(), zoneIdProvider())
        viewModelScope.launch {
            val result = repository.completeHabitToday(
                habitId = habit.id,
                targetDate = today,
                recordedValue = recordedValue.coerceAtLeast(0.0),
                isRelapse = false,
            )
            if (result != null) {
                val unitPart = if (habit.unitLabel.isNotBlank()) " ${habit.unitLabel}" else ""
                val valueStr = if (recordedValue % 1.0 == 0.0) {
                    recordedValue.toLong().toString()
                } else {
                    String.format(Locale.US, "%.1f", recordedValue)
                }
                _feedback.tryEmit(
                    TodayFeedbackMessage(
                        text = "${habit.title}: $valueStr$unitPart logged. Dealt ${result.damageDealt} damage.",
                        undoHabitId = habit.id,
                    ),
                )
            }
        }
    }

    fun logBadHabit(habit: TodayHabitUi, isRelapse: Boolean) {
        val today = ScheduleEvaluator.logicalDate(Instant.now(), zoneIdProvider())
        viewModelScope.launch {
            val result = repository.completeHabitToday(
                habitId = habit.id,
                targetDate = today,
                recordedValue = if (isRelapse) 0.0 else 1.0,
                isRelapse = isRelapse,
            )
            if (result != null) {
                val msg = if (isRelapse) {
                    "${habit.title}: slipped logged. Streak reset to 0."
                } else {
                    "${habit.title}: stayed clean. Dealt ${result.damageDealt} damage."
                }
                _feedback.tryEmit(
                    TodayFeedbackMessage(
                        text = msg,
                        undoHabitId = habit.id,
                    ),
                )
            }
        }
    }

    fun undoHabit(habitId: String) {
        val today = ScheduleEvaluator.logicalDate(Instant.now(), zoneIdProvider())
        viewModelScope.launch {
            val undone = repository.undoCompletionToday(habitId, today)
            if (undone) {
                _feedback.tryEmit(TodayFeedbackMessage(text = "Check-in undone."))
            }
        }
    }

    fun createStandaloneTask(title: String, dueDate: LocalDate?) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.createTask(
                title = clean,
                notes = "",
                linkedHabitId = null,
                dueDate = dueDate,
            )
            _feedback.tryEmit(TodayFeedbackMessage(text = "Added task: $clean."))
        }
    }

    fun toggleTask(taskId: String) {
        viewModelScope.launch {
            val delta = repository.toggleTaskCompleted(taskId)
            if (delta > 0) {
                _feedback.tryEmit(TodayFeedbackMessage(text = "Task done. Dealt $delta bonus damage."))
            } else if (delta < 0) {
                _feedback.tryEmit(TodayFeedbackMessage(text = "Task reopened."))
            }
        }
    }

    fun addSubTask(taskId: String, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.addSubTask(taskId = taskId, title = clean)
        }
    }

    fun toggleSubTask(subTaskId: String) {
        viewModelScope.launch {
            repository.toggleSubTaskCompleted(subTaskId)
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            repository.deleteTask(taskId)
        }
    }

    private fun buildState(
        habits: List<Habit>,
        rules: List<ScheduleRule>,
        events: List<CompletionEvent>,
        pauses: List<PausePeriod>,
        campaignState: CampaignState?,
        tasks: List<TaskItem>,
        subTasks: List<SubTaskItem>,
    ): TodayUiState {
        val today = ScheduleEvaluator.logicalDate(Instant.now(), zoneIdProvider())
        val dateLabel = today.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
        val isPausedGlobally = pauses.any { pause ->
            pause.habitId == null &&
                !today.isBefore(pause.startDate) &&
                (pause.endDate == null || !today.isAfter(pause.endDate))
        }

        val distinctActiveDays = events
            .filter { !it.isRelapse }
            .map { it.logicalDate }
            .distinct()
            .size
        val equipmentMultiplier = RpgProgression.totalEquipmentMultiplier(distinctActiveDays)

        val rulesByHabit = rules.groupBy { it.habitId }
        val completionsByHabit = events
            .filter { !it.isRelapse }
            .groupBy { it.habitId }
            .mapValues { (_, list) -> list.map { it.logicalDate }.toSet() }
        val todayEventByHabit = events
            .filter { it.logicalDate == today }
            .associateBy { it.habitId }

        val heroHealth = RpgProgression.evaluateHeroHealth(
            today = today,
            habits = habits,
            rulesByHabit = rulesByHabit,
            events = events,
            pauses = pauses,
        )

        val recovery = mutableListOf<TodayHabitUi>()
        val due = mutableListOf<TodayHabitUi>()
        val done = mutableListOf<TodayHabitUi>()
        val upcoming = mutableListOf<Pair<LocalDate?, TodayHabitUi>>()

        habits.filter { !it.isArchived }
            .sortedBy { it.sortOrder }
            .forEach { habit ->
                val habitRules = rulesByHabit[habit.id].orEmpty()
                val completionDates = completionsByHabit[habit.id].orEmpty()
                val status = ScheduleEvaluator.evaluate(
                    today = today,
                    habitId = habit.id,
                    rules = habitRules,
                    completionDates = completionDates,
                    pauses = pauses,
                )
                val activeRule = status.activeRule ?: return@forEach
                val todayEvent = todayEventByHabit[habit.id]
                val isCompletedOrLoggedToday = todayEvent != null || status.isCompletedToday
                val sealStatus = TaskEngine.evaluateBossSeal(habit.id, today, tasks)

                val currentCleanStreak = if (habit.habitKind == HabitKind.BAD_HABIT) {
                    repository.cleanStreakDays(habit.id, today.minusDays(1), events)
                } else {
                    0
                }
                val nextCleanStreakDay = if (habit.habitKind == HabitKind.BAD_HABIT) {
                    currentCleanStreak + 1
                } else {
                    0
                }

                val damagePreview = DamageCalculator.calculate(
                    rule = activeRule,
                    missedCount = status.missedCount,
                    category = habit.category,
                    equipmentMultiplier = equipmentMultiplier,
                    habitKind = habit.habitKind,
                    targetValue = habit.targetValue,
                    recordedValue = if (habit.habitKind == HabitKind.NUMERIC) habit.targetValue else 1.0,
                    cleanStreakDay = nextCleanStreakDay,
                    badHabitMaxDamage = habit.badHabitMaxDamage,
                    isRelapse = false,
                    isEarlyCompletion = status.isEarlyEligible,
                    isBossSealed = sealStatus.isSealed,
                )

                val damage = todayEvent?.damageDealt ?: damagePreview.damageDealt
                val multiplier = todayEvent?.penaltyMultiplier ?: damagePreview.penaltyMultiplier
                val quotaText = if (status.quotaTarget != null && status.quotaProgress != null) {
                    "${status.quotaProgress}/${status.quotaTarget}"
                } else {
                    null
                }

                val item = TodayHabitUi(
                    id = habit.id,
                    title = habit.title,
                    scheduleLabel = formatScheduleLabel(activeRule),
                    accentHex = habit.categoryColorHex,
                    iconKey = habit.iconKey,
                    category = habit.category,
                    habitKind = habit.habitKind,
                    targetValue = habit.targetValue,
                    unitLabel = habit.unitLabel,
                    badHabitMaxDamage = habit.badHabitMaxDamage,
                    cleanStreakDay = todayEvent?.cleanStreakDay ?: nextCleanStreakDay,
                    estimatedDamage = damage,
                    penaltyMultiplier = multiplier,
                    equipmentMultiplier = equipmentMultiplier,
                    missedCount = status.missedCount,
                    isCompletedToday = isCompletedOrLoggedToday,
                    isRelapseToday = todayEvent?.isRelapse == true,
                    recordedValueToday = todayEvent?.recordedValue,
                    quotaText = quotaText,
                    activeRule = activeRule,
                    isEarlyEligible = status.isEarlyEligible,
                    upcomingCountdownLabel = status.nextDueDate?.let { formatCountdown(today, it) },
                    bossSeal = sealStatus,
                )

                when {
                    isCompletedOrLoggedToday -> done.add(item)
                    status.isDue && status.missedCount > 0 -> recovery.add(item)
                    status.isDue -> due.add(item)
                    !status.isPaused -> upcoming.add(status.nextDueDate to item)
                }
            }

        val sortedUpcoming = upcoming
            .sortedWith(compareBy(nullsLast()) { it.first })
            .map { it.second }

        val subTasksByTask = subTasks.groupBy { it.taskId }
        val standaloneTasks = tasks
            .filter { it.linkedHabitId == null }
            .sortedWith(compareBy<TaskItem> { it.isCompleted }.thenBy { it.dueDate ?: LocalDate.MAX })
            .map { task ->
                val children = subTasksByTask[task.id].orEmpty().sortedBy { it.sortOrder }
                val completedSubs = children.count { it.isCompleted }
                TodayTaskUi(
                    id = task.id,
                    title = task.title,
                    dueDateLabel = task.dueDate?.let { formatCountdown(today, it) },
                    isCompleted = task.isCompleted,
                    minionDamage = if (task.isCompleted && task.damageDealt > 0) {
                        task.damageDealt
                    } else {
                        TaskEngine.minionDamage(completedSubs)
                    },
                    subTasks = children,
                )
            }

        val banner = campaignState?.let { state ->
            val def = repository.campaignDefinitions.firstOrNull { it.campaignId == state.campaignId }
            val hpRemaining = (state.bossMaxHp - state.damageDealtTotal).coerceAtLeast(0)
            val progressRatio = if (state.bossMaxHp > 0) {
                (state.damageDealtTotal.toDouble() / state.bossMaxHp.toDouble()).coerceIn(0.0, 1.0)
            } else {
                0.0
            }
            val currentChapter = def?.chapters
                ?.sortedBy { it.order }
                ?.lastOrNull { progressRatio >= it.hpThresholdRatio }
                ?: def?.chapters?.firstOrNull()

            TodayCampaignBannerUi(
                campaignTitle = def?.title ?: "Active Expedition",
                bossName = def?.boss?.name ?: "Boss",
                chapterTitle = currentChapter?.title ?: def?.title ?: "Active Expedition",
                hpRemaining = hpRemaining,
                hpMax = state.bossMaxHp,
                isPrologue = state.isPrologue,
            )
        }

        return TodayUiState(
            dateLabel = dateLabel,
            isPausedGlobally = isPausedGlobally,
            campaignBanner = banner,
            heroHp = heroHealth.currentHp,
            heroMaxHp = heroHealth.maxHp,
            recoveryHabits = recovery,
            dueHabits = due,
            completedHabits = done,
            upcomingHabits = sortedUpcoming,
            minionTasks = standaloneTasks,
            isLoading = false,
        )
    }

    companion object {
        fun factory(repository: HabitRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return TodayViewModel(repository) as T
                }
            }

        fun formatCountdown(today: LocalDate, target: LocalDate): String {
            val days = ChronoUnit.DAYS.between(today, target)
            return when {
                days < 0L -> "Overdue"
                days == 0L -> "Today"
                days == 1L -> "Tomorrow"
                days in 2L..6L -> "In $days days"
                else -> "Due ${target.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))}"
            }
        }

        fun formatScheduleLabel(rule: ScheduleRule): String = when (rule.type) {
            ScheduleType.DAILY -> "Daily"
            ScheduleType.EVERY_N_DAYS -> {
                val n = rule.intervalDays ?: 1
                val mode = if (rule.intervalAnchorMode == IntervalAnchorMode.FIXED) "fixed" else "floating"
                if (n == 1) "Daily" else "Every $n days ($mode)"
            }
            ScheduleType.MONTHLY_DAY -> {
                val day = rule.monthlyAnchorDay ?: rule.anchorDate.dayOfMonth
                "Day $day each month"
            }
            ScheduleType.WEEKLY_QUOTA -> {
                val target = rule.quotaTarget ?: 1
                val mode = if (rule.quotaWindowMode == QuotaWindowMode.ROLLING) "rolling 7d" else "per week"
                "${target}x $mode"
            }
            ScheduleType.MONTHLY_QUOTA -> {
                val target = rule.quotaTarget ?: 1
                "${target}x per month"
            }
        }
    }
}
