package com.habital.app.ui.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.habital.app.data.repository.HabitRepository
import com.habital.app.domain.analytics.AnalyticsEngine
import com.habital.app.domain.scheduling.ScheduleEvaluator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class AnalyticsViewModel(
    private val repository: HabitRepository,
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() },
) : ViewModel() {

    private val selectedHabitId = MutableStateFlow<String?>(null)

    val uiState: StateFlow<AnalyticsUiState> = combine(
        repository.habits,
        repository.scheduleRules,
        repository.completionEvents,
        repository.pausePeriods,
        selectedHabitId,
    ) { allHabits, allRules, allEvents, pauses, filterHabitId ->
        val today = ScheduleEvaluator.logicalDate(Instant.now(), zoneIdProvider())
        val activeHabits = allHabits.filter { !it.isArchived }
        val effectiveFilter = filterHabitId?.takeIf { id -> allHabits.any { it.id == id } }
        val scopedHabits = if (effectiveFilter == null) {
            allHabits
        } else {
            allHabits.filter { it.id == effectiveFilter }
        }
        val scopedIds = scopedHabits.map { it.id }.toSet()
        val scopedEvents = allEvents.filter { it.habitId in scopedIds }

        val rulesByHabit = allRules
            .filter { it.habitId in scopedIds }
            .groupBy { it.habitId }
        val completionsByHabit: Map<String, Set<LocalDate>> = scopedEvents
            .groupBy { it.habitId }
            .mapValues { (_, events) -> events.map { it.logicalDate }.toSet() }

        val heatmap = AnalyticsEngine.buildHeatmap(
            endDate = today,
            weeks = AnalyticsEngine.DEFAULT_HEATMAP_WEEKS,
            habits = scopedHabits,
            rulesByHabit = rulesByHabit,
            completionsByHabit = completionsByHabit,
            pauses = pauses,
        )

        val earliestStart = scopedHabits.minOfOrNull { it.createdAtDate } ?: today
        val dayBreakdown = AnalyticsEngine.buildDayOfWeekBreakdown(
            startDate = maxOf(earliestStart, today.minusDays(364)),
            endDate = today,
            habits = scopedHabits,
            rulesByHabit = rulesByHabit,
            completionsByHabit = completionsByHabit,
            pauses = pauses,
        )

        val timeCurve = AnalyticsEngine.buildTimeOfDayCurve(scopedEvents)
        val damageByHabit = AnalyticsEngine.buildHabitDamageTotals(scopedHabits, scopedEvents)

        AnalyticsUiState(
            habits = activeHabits,
            selectedHabitId = effectiveFilter,
            heatmapCells = heatmap,
            timeOfDayCurve = timeCurve,
            dayOfWeekBreakdown = dayBreakdown,
            totalCompletions = scopedEvents.size,
            damageByHabit = damageByHabit,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AnalyticsUiState(),
        )

    fun selectHabit(habitId: String?) {
        selectedHabitId.value = habitId
    }

    class Factory(
        private val repository: HabitRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AnalyticsViewModel(repository) as T
        }
    }
}
