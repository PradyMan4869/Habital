package com.habital.app.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.habital.app.data.repository.HabitRepository
import com.habital.app.domain.campaign.DamageCalculator
import com.habital.app.domain.model.CampaignState
import com.habital.app.domain.model.CompletionEvent
import com.habital.app.domain.model.Habit
import com.habital.app.domain.model.IntervalAnchorMode
import com.habital.app.domain.model.PausePeriod
import com.habital.app.domain.model.QuotaWindowMode
import com.habital.app.domain.model.ScheduleRule
import com.habital.app.domain.model.ScheduleType
import com.habital.app.domain.scheduling.ScheduleEvaluator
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
        buildState(
            habits = habits,
            rules = rules,
            events = events,
            pauses = pauses,
            campaignState = campaignState,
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
                val result = repository.completeHabitToday(habit.id, today)
                if (result != null) {
                    _feedback.tryEmit(
                        TodayFeedbackMessage(
                            text = "${habit.title} done. Dealt ${result.damageDealt} damage.",
                            undoHabitId = habit.id,
                        ),
                    )
                }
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

    private fun buildState(
        habits: List<Habit>,
        rules: List<ScheduleRule>,
        events: List<CompletionEvent>,
        pauses: List<PausePeriod>,
        campaignState: CampaignState?,
    ): TodayUiState {
        val today = ScheduleEvaluator.logicalDate(Instant.now(), zoneIdProvider())
        val dateLabel = today.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
        val isPausedGlobally = pauses.any { pause ->
            pause.habitId == null &&
                !today.isBefore(pause.startDate) &&
                (pause.endDate == null || !today.isAfter(pause.endDate))
        }

        val rulesByHabit = rules.groupBy { it.habitId }
        val completionsByHabit = events
            .groupBy { it.habitId }
            .mapValues { (_, list) -> list.map { it.logicalDate }.toSet() }
        val todayEventByHabit = events
            .filter { it.logicalDate == today }
            .associateBy { it.habitId }

        val recovery = mutableListOf<TodayHabitUi>()
        val due = mutableListOf<TodayHabitUi>()
        val done = mutableListOf<TodayHabitUi>()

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
                val damage = if (todayEvent != null) {
                    todayEvent.damageDealt
                } else {
                    DamageCalculator.calculate(activeRule, status.missedCount).damageDealt
                }
                val multiplier = if (todayEvent != null) {
                    todayEvent.penaltyMultiplier
                } else {
                    DamageCalculator.penaltyMultiplier(status.missedCount)
                }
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
                    estimatedDamage = damage,
                    penaltyMultiplier = multiplier,
                    missedCount = status.missedCount,
                    isCompletedToday = status.isCompletedToday,
                    quotaText = quotaText,
                )

                when {
                    status.isCompletedToday -> done.add(item)
                    status.isDue && status.missedCount > 0 -> recovery.add(item)
                    status.isDue -> due.add(item)
                }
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
            recoveryHabits = recovery,
            dueHabits = due,
            completedHabits = done,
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
