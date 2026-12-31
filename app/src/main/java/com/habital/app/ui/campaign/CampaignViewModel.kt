package com.habital.app.ui.campaign

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.habital.app.data.preferences.UserPreferencesData
import com.habital.app.data.repository.HabitRepository
import com.habital.app.domain.campaign.RpgProgression
import com.habital.app.domain.model.AvatarClass
import com.habital.app.domain.model.BattleEventType
import com.habital.app.domain.model.CampaignState
import com.habital.app.domain.model.CompletionEvent
import com.habital.app.domain.model.Habit
import com.habital.app.domain.model.PausePeriod
import com.habital.app.domain.model.ScheduleRule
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
        repository.campaignStates,
        repository.habits,
        repository.scheduleRules,
        repository.completionEvents,
    ) { active, allCampaigns, habits, rules, events ->
        Pair(active to allCampaigns, Triple(habits, rules, events))
    }.combine(
        combine(
            repository.pausePeriods,
            repository.srhiResponses,
            repository.preferences,
        ) { p, r, prefs -> Triple(p, r, prefs) },
    ) { (campaignsPair, hre), (pauses, responses, prefs) ->
        buildState(
            campaignState = campaignsPair.first,
            allCampaignStates = campaignsPair.second,
            habits = hre.first,
            rules = hre.second,
            events = hre.third,
            pauses = pauses,
            responses = responses,
            prefs = prefs,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CampaignUiState(isLoading = true),
    )

    private fun buildState(
        campaignState: CampaignState?,
        allCampaignStates: List<CampaignState>,
        habits: List<Habit>,
        rules: List<ScheduleRule>,
        events: List<CompletionEvent>,
        pauses: List<PausePeriod>,
        responses: List<SrhiResponse>,
        prefs: UserPreferencesData,
    ): CampaignUiState {
        val today = ScheduleEvaluator.logicalDate(Instant.now(), zoneIdProvider())
        val state = campaignState ?: return CampaignUiState(isLoading = false)
        val definition = repository.campaignDefinitions.firstOrNull { it.campaignId == state.campaignId }

        val heroHealth = RpgProgression.evaluateHeroHealth(
            today = today,
            habits = habits,
            rulesByHabit = rules.groupBy { it.habitId },
            events = events,
            pauses = pauses,
        )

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
        val chaptersUnlocked = chapterItems.count { it.isUnlocked }

        val distinctActiveDays = events
            .filter { !it.isRelapse }
            .map { it.logicalDate }
            .distinct()
            .size
        val equipmentMultiplier = RpgProgression.totalEquipmentMultiplier(distinctActiveDays)
        val equipmentItems = RpgProgression.equipmentCatalog.map { gear ->
            EquipmentProgressUi(
                id = gear.id,
                name = gear.name,
                slot = gear.slot,
                description = gear.description,
                requiredDays = gear.requiredDays,
                damageBonusPercent = (gear.damageBonus * 100.0).roundToInt(),
                isUnlocked = distinctActiveDays >= gear.requiredDays,
            )
        }
        val trophies = RpgProgression.evaluateTrophies(
            campaigns = allCampaignStates,
            definitions = repository.campaignDefinitions,
        )
        val achievements = RpgProgression.evaluateAchievements(
            habits = habits,
            events = events,
            srhiResponses = responses,
            activeDays = distinctActiveDays,
            chaptersUnlocked = chaptersUnlocked,
            defeatedBossCount = trophies.size,
        )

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
            worldIntro = definition?.worldIntro.orEmpty(),
            whyWeJourney = definition?.whyWeJourney.orEmpty(),
            enemyProfile = definition?.boss?.enemyProfile.orEmpty(),
            hpRemaining = hpRemaining,
            hpMax = state.bossMaxHp,
            damageDealt = state.damageDealtTotal,
            isCompleted = state.isCompleted,
            daysRemaining = daysRemaining,
            endDateLabel = endDateLabel,
            avatarName = prefs.avatarName,
            avatarClass = prefs.avatarClass,
            avatarClassLabel = prefs.avatarClass.label,
            heroHp = heroHealth.currentHp,
            heroMaxHp = heroHealth.maxHp,
            battleEventType = heroHealth.lastEventType,
            distinctActiveDays = distinctActiveDays,
            equipmentBonusPercent = ((equipmentMultiplier - 1.0) * 100.0).roundToInt(),
            equipment = equipmentItems,
            trophies = trophies,
            achievements = achievements,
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
