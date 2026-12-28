package com.habital.app.ui.campaign

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.habital.app.data.repository.HabitRepository
import com.habital.app.domain.model.CampaignState
import com.habital.app.domain.model.Habit
import com.habital.app.domain.model.SrhiResponse
import com.habital.app.domain.scheduling.ScheduleEvaluator
import com.habital.app.domain.srhi.SrhiScorer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

class CampaignViewModel(
    private val repository: HabitRepository,
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() },
) : ViewModel() {

    val uiState: StateFlow<CampaignUiState> = combine(
        repository.activeCampaignState,
        repository.habits,
        repository.srhiResponses,
    ) { campaignState, habits, responses ->
        buildState(
            campaignState = campaignState,
            habits = habits,
            responses = responses,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CampaignUiState(isLoading = true),
    )

    private fun buildState(
        campaignState: CampaignState?,
        habits: List<Habit>,
        responses: List<SrhiResponse>,
    ): CampaignUiState {
        val today = ScheduleEvaluator.logicalDate(Instant.now(), zoneIdProvider())
        val state = campaignState ?: return CampaignUiState(isLoading = false)
        val definition = repository.campaignDefinitions.firstOrNull { it.campaignId == state.campaignId }

        val hpRemaining = (state.bossMaxHp - state.damageDealtTotal).coerceAtLeast(0)
        val progressRatio = if (state.bossMaxHp > 0) {
            (state.damageDealtTotal.toDouble() / state.bossMaxHp.toDouble()).coerceIn(0.0, 1.0)
        } else {
            0.0
        }

        val sortedChapters = definition?.chapters?.sortedBy { it.order }.orEmpty()
        val currentOrder = sortedChapters
            .lastOrNull { progressRatio >= it.hpThresholdRatio }
            ?.order

        val chapterItems = sortedChapters.map { ch ->
            ChapterTimelineItemUi(
                index = ch.order,
                title = ch.title,
                thresholdPercent = (ch.hpThresholdRatio * 100.0).roundToInt(),
                loreText = ch.loreText,
                isUnlocked = progressRatio >= ch.hpThresholdRatio || state.isCompleted,
                isCurrent = ch.order == currentOrder && !state.isCompleted,
            )
        }

        val responsesByHabit = responses.groupBy { it.habitId }
        val masteryQueue = habits
            .filter { !it.isArchived }
            .mapNotNull { habit ->
                val lastDate = responsesByHabit[habit.id]?.maxOfOrNull { it.logicalDate }
                val isDue = SrhiScorer.isCheckInDue(
                    habitCreatedDate = habit.createdAtDate,
                    lastResponseDate = lastDate,
                    today = today,
                )
                if (isDue) {
                    MasteryQueueItemUi(
                        habitId = habit.id,
                        habitTitle = habit.title,
                        reasonText = if (lastDate == null) {
                            "4 quick items. Takes under a minute."
                        } else {
                            "Time for a quick automaticity check."
                        },
                    )
                } else {
                    null
                }
            }

        val daysRemaining = ChronoUnit.DAYS.between(today, state.endDate).coerceAtLeast(0L)
        val endDateLabel = state.endDate.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))

        val bossLore = if (state.isCompleted) {
            definition?.boss?.defeatLore.orEmpty()
        } else {
            definition?.boss?.introLore.orEmpty()
        }

        return CampaignUiState(
            campaignId = state.campaignId,
            title = definition?.title ?: "Active Expedition",
            isPrologue = state.isPrologue,
            bossName = definition?.boss?.name ?: "Expedition Boss",
            bossArchetype = definition?.boss?.archetype.orEmpty(),
            bossLore = bossLore,
            hpRemaining = hpRemaining,
            hpMax = state.bossMaxHp,
            damageDealt = state.damageDealtTotal,
            isCompleted = state.isCompleted,
            daysRemaining = daysRemaining,
            endDateLabel = endDateLabel,
            chapters = chapterItems,
            masteryQueue = masteryQueue,
            isLoading = false,
        )
    }

    companion object {
        fun factory(repository: HabitRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return CampaignViewModel(repository) as T
                }
            }
    }
}
