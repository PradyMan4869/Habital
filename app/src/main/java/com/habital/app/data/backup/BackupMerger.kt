package com.habital.app.data.backup

import com.habital.app.domain.campaign.DamageCalculator
import com.habital.app.domain.model.IntervalAnchorMode
import com.habital.app.domain.model.PausePeriod
import com.habital.app.domain.model.QuotaWindowMode
import com.habital.app.domain.model.ScheduleRule
import com.habital.app.domain.model.ScheduleType
import com.habital.app.domain.scheduling.ScheduleEvaluator
import java.time.LocalDate
import kotlin.math.max

data class MergeResult(
    val payload: BackupPayload,
    val addedHabitsCount: Int,
    val addedEventsCount: Int,
    val upgradedEventsCount: Int,
)

/**
 * Pure-Kotlin event-sourced merger for offline phone/tablet sync.
 *
 * Guarantees:
 * - Never drops a completion logged on either device.
 * - On same-day conflicts `(habitId, logicalDate)`, keeps the higher `damageDealt`
 *   (tie-break: earlier `completedAtEpochMs`).
 * - Replays chronological `missedCount` after merging and upgrades any false miss penalty
 *   strictly upward (never lowers an existing score).
 * - Recomputes campaign `damageDealtTotal` from the merged event timeline.
 */
object BackupMerger {

    fun merge(local: BackupPayload, incoming: BackupPayload): MergeResult {
        val preferIncomingMetadata = incoming.exportedAtEpochMs >= local.exportedAtEpochMs

        // 1. Habits union by ID.
        val localHabitMap = local.habits.associateBy { it.id }
        val habitMap = LinkedHashMap<String, BackupHabitDto>()
        local.habits.forEach { habitMap[it.id] = it }
        incoming.habits.forEach { inc ->
            val existing = habitMap[inc.id]
            if (existing == null || preferIncomingMetadata) {
                habitMap[inc.id] = inc
            }
        }
        val addedHabitsCount = habitMap.keys.count { it !in localHabitMap }

        // 2. Schedule rules union by (habitId, version), tracking ID remaps for completion events.
        val ruleIdRemap = HashMap<String, String>()
        val ruleByHabitVersion = LinkedHashMap<Pair<String, Int>, BackupScheduleRuleDto>()
        local.scheduleRules.forEach { rule ->
            ruleByHabitVersion[rule.habitId to rule.version] = rule
        }
        incoming.scheduleRules.forEach { inc ->
            val key = inc.habitId to inc.version
            val existing = ruleByHabitVersion[key]
            if (existing == null) {
                ruleByHabitVersion[key] = inc
            } else if (inc.id != existing.id) {
                ruleIdRemap[inc.id] = existing.id
            }
        }
        val mergedRules = ruleByHabitVersion.values.toList()
        val domainRulesByHabit: Map<String, List<ScheduleRule>> = mergedRules
            .groupBy { it.habitId }
            .mapValues { (_, list) -> list.map { it.toDomain() } }
        val domainRuleById: Map<String, ScheduleRule> = domainRulesByHabit.values
            .flatten()
            .associateBy { it.id }

        // 3. Pause periods union by ID.
        val pauseMap = LinkedHashMap<String, BackupPausePeriodDto>()
        local.pausePeriods.forEach { pauseMap[it.id] = it }
        incoming.pausePeriods.forEach { inc -> pauseMap.putIfAbsent(inc.id, inc) }
        val mergedPauses = pauseMap.values.toList()
        val domainPauses = mergedPauses.map {
            PausePeriod(
                id = it.id,
                habitId = it.habitId,
                startDate = LocalDate.parse(it.startDate),
                endDate = it.endDate?.let(LocalDate::parse),
            )
        }

        // 4. SRHI responses union by ID.
        val srhiMap = LinkedHashMap<String, BackupSrhiResponseDto>()
        local.srhiResponses.forEach { srhiMap[it.id] = it }
        incoming.srhiResponses.forEach { inc -> srhiMap.putIfAbsent(inc.id, inc) }
        val mergedSrhi = srhiMap.values.toList()

        // 5. Completion events union by (habitId, logicalDate), keeping higher damageDealt.
        val localEventKeys = local.completionEvents.map { it.habitId to it.logicalDate }.toSet()
        val eventMap = LinkedHashMap<Pair<String, String>, BackupCompletionEventDto>()
        local.completionEvents.forEach { evt ->
            eventMap[evt.habitId to evt.logicalDate] = evt
        }
        incoming.completionEvents.forEach { rawInc ->
            val remappedRuleId = ruleIdRemap[rawInc.scheduleRuleId] ?: rawInc.scheduleRuleId
            val inc = if (remappedRuleId == rawInc.scheduleRuleId) {
                rawInc
            } else {
                rawInc.copy(scheduleRuleId = remappedRuleId)
            }
            val key = inc.habitId to inc.logicalDate
            val existing = eventMap[key]
            if (existing == null || shouldPreferIncomingEvent(existing, inc)) {
                eventMap[key] = inc
            }
        }
        val addedEventsCount = eventMap.keys.count { it !in localEventKeys }

        // 6. Chronological false-miss replay (strictly upward: never lowers existing damage).
        var upgradedEventsCount = 0
        val replayedEvents = ArrayList<BackupCompletionEventDto>(eventMap.size)
        val eventsByHabit = eventMap.values.groupBy { it.habitId }
        for ((habitId, habitEvents) in eventsByHabit) {
            val habitRules = domainRulesByHabit[habitId].orEmpty()
            val sortedEvents = habitEvents.sortedBy { it.logicalDate }
            val priorDates = HashSet<LocalDate>()

            for (evt in sortedEvents) {
                val eventDate = LocalDate.parse(evt.logicalDate)
                val rule = domainRuleById[evt.scheduleRuleId]
                    ?: ScheduleEvaluator.activeRuleOn(eventDate, habitRules)

                val finalEvent = if (rule != null && evt.penaltyMultiplier < 1.0) {
                    val status = ScheduleEvaluator.evaluate(
                        today = eventDate,
                        habitId = habitId,
                        rules = habitRules,
                        completionDates = priorDates,
                        pauses = domainPauses,
                    )
                    val replayed = DamageCalculator.calculate(rule, status.missedCount)
                    if (replayed.damageDealt > evt.damageDealt) {
                        upgradedEventsCount += 1
                        evt.copy(
                            baseDamage = replayed.baseDamage,
                            penaltyMultiplier = replayed.penaltyMultiplier,
                            damageDealt = replayed.damageDealt,
                            missedCountBeforeTap = status.missedCount,
                        )
                    } else {
                        evt
                    }
                } else {
                    evt
                }

                replayedEvents.add(finalEvent)
                priorDates.add(eventDate)
            }
        }

        // 7. Recompute campaign states from merged event log.
        val campaignMap = LinkedHashMap<String, BackupCampaignStateDto>()
        local.campaignStates.forEach { campaignMap[it.campaignId] = it }
        incoming.campaignStates.forEach { inc ->
            val existing = campaignMap[inc.campaignId]
            if (existing == null) {
                campaignMap[inc.campaignId] = inc
            } else {
                val newerCalibration = if (inc.lastCalibratedDate >= existing.lastCalibratedDate) {
                    inc.lastCalibratedDate
                } else {
                    existing.lastCalibratedDate
                }
                campaignMap[inc.campaignId] = existing.copy(
                    bossMaxHp = max(existing.bossMaxHp, inc.bossMaxHp),
                    lastCalibratedDate = newerCalibration,
                )
            }
        }
        val mergedCampaigns = campaignMap.values.map { state ->
            val start = LocalDate.parse(state.startDate)
            val end = LocalDate.parse(state.endDate)
            val totalDamage = replayedEvents.sumOf { evt ->
                val date = LocalDate.parse(evt.logicalDate)
                if (!date.isBefore(start) && !date.isAfter(end)) evt.damageDealt else 0
            }
            val safeMaxHp = max(state.bossMaxHp, max(50, totalDamage))
            state.copy(
                bossMaxHp = safeMaxHp,
                damageDealtTotal = totalDamage,
                isCompleted = totalDamage >= safeMaxHp,
            )
        }

        val mergedPayload = BackupPayload(
            schemaVersion = max(local.schemaVersion, incoming.schemaVersion),
            exportedAtEpochMs = max(local.exportedAtEpochMs, incoming.exportedAtEpochMs),
            appVersion = if (preferIncomingMetadata) incoming.appVersion else local.appVersion,
            habits = habitMap.values.toList(),
            scheduleRules = mergedRules,
            completionEvents = replayedEvents,
            pausePeriods = mergedPauses,
            srhiResponses = mergedSrhi,
            campaignStates = mergedCampaigns,
            preferences = local.preferences ?: incoming.preferences,
        )

        return MergeResult(
            payload = mergedPayload,
            addedHabitsCount = addedHabitsCount,
            addedEventsCount = addedEventsCount,
            upgradedEventsCount = upgradedEventsCount,
        )
    }

    private fun shouldPreferIncomingEvent(
        existing: BackupCompletionEventDto,
        incoming: BackupCompletionEventDto,
    ): Boolean {
        if (incoming.damageDealt != existing.damageDealt) {
            return incoming.damageDealt > existing.damageDealt
        }
        if (incoming.penaltyMultiplier != existing.penaltyMultiplier) {
            return incoming.penaltyMultiplier > existing.penaltyMultiplier
        }
        return incoming.completedAtEpochMs < existing.completedAtEpochMs
    }

    private fun BackupScheduleRuleDto.toDomain(): ScheduleRule = ScheduleRule(
        id = id,
        habitId = habitId,
        version = version,
        effectiveFromDate = LocalDate.parse(effectiveFromDate),
        type = ScheduleType.valueOf(type),
        intervalDays = intervalDays,
        intervalAnchorMode = intervalAnchorMode?.let(IntervalAnchorMode::valueOf)
            ?: IntervalAnchorMode.FLOATING,
        anchorDate = LocalDate.parse(anchorDate),
        monthlyAnchorDay = monthlyAnchorDay,
        quotaTarget = quotaTarget,
        quotaWindowMode = quotaWindowMode?.let(QuotaWindowMode::valueOf)
            ?: QuotaWindowMode.CALENDAR,
    )
}
