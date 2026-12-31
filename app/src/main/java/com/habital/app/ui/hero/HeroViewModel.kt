package com.habital.app.ui.hero

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.habital.app.data.preferences.UserPreferencesData
import com.habital.app.data.repository.HabitRepository
import com.habital.app.domain.campaign.RpgProgression
import com.habital.app.domain.model.AvatarClass
import com.habital.app.domain.model.BossTrophy
import com.habital.app.domain.model.CampaignState
import com.habital.app.domain.model.CompletionEvent
import com.habital.app.domain.model.CosmeticGear
import com.habital.app.domain.model.EquipmentSet
import com.habital.app.domain.model.EquipmentSlot
import com.habital.app.domain.model.Habit
import com.habital.app.domain.model.HeroHealthState
import com.habital.app.domain.model.PausePeriod
import com.habital.app.domain.model.ScheduleRule
import com.habital.app.domain.scheduling.ScheduleEvaluator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

data class HeroGearItemUi(
    val gear: CosmeticGear,
    val isUnlocked: Boolean,
    val isEquipped: Boolean,
)

data class HeroUiState(
    val avatarName: String = "Traveler",
    val avatarClass: AvatarClass = AvatarClass.SCOUT,
    val heroHealth: HeroHealthState = HeroHealthState(100, 100, com.habital.app.domain.model.BattleEventType.NONE, 0),
    val bestStreakDays: Int = 0,
    val distinctActiveDays: Int = 0,
    val trophies: List<BossTrophy> = emptyList(),
    val equippedWeapon: CosmeticGear? = null,
    val equippedArmor: CosmeticGear? = null,
    val equippedRelic: CosmeticGear? = null,
    val selectedSetFilter: EquipmentSet? = null,
    val wardrobeItems: List<HeroGearItemUi> = emptyList(),
    val isLoading: Boolean = false,
)

class HeroViewModel(
    private val repository: HabitRepository,
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() },
) : ViewModel() {

    private val selectedSetFilter = MutableStateFlow<EquipmentSet?>(null)

    val uiState: StateFlow<HeroUiState> = combine(
        repository.preferences,
        repository.habits,
        repository.scheduleRules,
        repository.completionEvents,
        repository.pausePeriods,
    ) { prefs, habits, rules, events, pauses ->
        Triple(prefs, habits to rules, events to pauses)
    }.combine(
        combine(selectedSetFilter, repository.campaignStates) { f, c -> f to c },
    ) { (prefs, habitRules, eventPauses), (setFilter, campaignStates) ->
        buildState(
            prefs = prefs,
            habits = habitRules.first,
            rules = habitRules.second,
            events = eventPauses.first,
            pauses = eventPauses.second,
            setFilter = setFilter,
            campaignStates = campaignStates,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HeroUiState(isLoading = true),
    )

    fun selectSetFilter(set: EquipmentSet?) {
        selectedSetFilter.value = set
    }

    fun equipGear(gear: CosmeticGear) {
        viewModelScope.launch {
            repository.setEquippedGear(gear.slot, gear.id)
        }
    }

    private fun buildState(
        prefs: UserPreferencesData,
        habits: List<Habit>,
        rules: List<ScheduleRule>,
        events: List<CompletionEvent>,
        pauses: List<PausePeriod>,
        setFilter: EquipmentSet?,
        campaignStates: List<CampaignState>,
    ): HeroUiState {
        val today = ScheduleEvaluator.logicalDate(Instant.now(), zoneIdProvider())
        val trophies = RpgProgression.evaluateTrophies(
            campaigns = campaignStates,
            definitions = repository.campaignDefinitions,
        )
        val rulesByHabit = rules.groupBy { it.habitId }
        val heroHealth = RpgProgression.evaluateHeroHealth(
            today = today,
            habits = habits,
            rulesByHabit = rulesByHabit,
            events = events,
            pauses = pauses,
        )
        val bestStreak = RpgProgression.bestStreakDays(events)
        val activeDays = events
            .filter { !it.isRelapse }
            .map { it.logicalDate }
            .distinct()
            .size

        val catalog = RpgProgression.cosmeticGearCatalog
        val byId = catalog.associateBy { it.id }

        val equippedWeapon = byId[prefs.equippedWeaponId]
            ?.takeIf { it.slot == EquipmentSlot.WEAPON && bestStreak >= it.requiredStreakDays }
            ?: catalog.firstOrNull { it.slot == EquipmentSlot.WEAPON && it.requiredStreakDays == 0 }

        val equippedArmor = byId[prefs.equippedArmorId]
            ?.takeIf { it.slot == EquipmentSlot.ARMOR && bestStreak >= it.requiredStreakDays }
            ?: catalog.firstOrNull { it.slot == EquipmentSlot.ARMOR && it.requiredStreakDays == 0 }

        val equippedRelic = byId[prefs.equippedRelicId]
            ?.takeIf { it.slot == EquipmentSlot.RELIC && bestStreak >= it.requiredStreakDays }
            ?: catalog.firstOrNull { it.slot == EquipmentSlot.RELIC && it.requiredStreakDays == 0 }

        val equippedIds = setOfNotNull(equippedWeapon?.id, equippedArmor?.id, equippedRelic?.id)

        val wardrobe = catalog
            .filter { setFilter == null || it.set == setFilter }
            .map { gear ->
                HeroGearItemUi(
                    gear = gear,
                    isUnlocked = bestStreak >= gear.requiredStreakDays,
                    isEquipped = gear.id in equippedIds,
                )
            }

        return HeroUiState(
            avatarName = prefs.avatarName,
            avatarClass = prefs.avatarClass,
            heroHealth = heroHealth,
            bestStreakDays = bestStreak,
            distinctActiveDays = activeDays,
            trophies = trophies,
            equippedWeapon = equippedWeapon,
            equippedArmor = equippedArmor,
            equippedRelic = equippedRelic,
            selectedSetFilter = setFilter,
            wardrobeItems = wardrobe,
            isLoading = false,
        )
    }

    companion object {
        fun factory(repository: HabitRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return HeroViewModel(repository) as T
                }
            }
    }
}
