package com.habital.app.domain.srhi

import com.habital.app.domain.model.SrhiInstrument
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class SrhiPrompt(
    val index: Int,
    val text: String
)

object SrhiScorer {
    const val MIN_SCORE: Int = 1
    const val MAX_SCORE: Int = 5
    const val EARLY_WINDOW_DAYS: Long = 60L
    const val EARLY_CADENCE_DAYS: Long = 14L
    const val STEADY_CADENCE_DAYS: Long = 30L

    val srbaiPrompts: List<SrhiPrompt> = listOf(
        SrhiPrompt(1, "I do this habit automatically."),
        SrhiPrompt(2, "I do this habit without thinking."),
        SrhiPrompt(3, "I start this habit before I notice."),
        SrhiPrompt(4, "I do this habit without deciding to.")
    )

    val srhiPrompts: List<SrhiPrompt> = listOf(
        SrhiPrompt(1, "I do this habit often."),
        SrhiPrompt(2, "I do this habit automatically."),
        SrhiPrompt(3, "I do this habit without deciding to."),
        SrhiPrompt(4, "I feel off when I skip this habit."),
        SrhiPrompt(5, "I do this habit without thinking."),
        SrhiPrompt(6, "Stopping this habit takes real effort."),
        SrhiPrompt(7, "This habit is part of my daily routine."),
        SrhiPrompt(8, "I start this habit before I notice."),
        SrhiPrompt(9, "Skipping this habit feels hard for me."),
        SrhiPrompt(10, "I do not need to think to do this habit."),
        SrhiPrompt(11, "This habit feels like part of who I am."),
        SrhiPrompt(12, "I have done this habit for a long time.")
    )

    fun promptsFor(instrument: SrhiInstrument): List<SrhiPrompt> = when (instrument) {
        SrhiInstrument.SRBAI_4 -> srbaiPrompts
        SrhiInstrument.SRHI_12 -> srhiPrompts
    }

    fun score(scores: List<Int>, instrument: SrhiInstrument): Double {
        val expectedCount = promptsFor(instrument).size
        require(scores.size == expectedCount) {
            "Expected $expectedCount scores for $instrument, got ${scores.size}"
        }
        require(scores.all { it in MIN_SCORE..MAX_SCORE }) {
            "All scores must be between $MIN_SCORE and $MAX_SCORE"
        }
        val mean = scores.average()
        return ((mean - 1.0) / 4.0) * 100.0
    }

    fun isCheckInDue(
        habitCreatedDate: LocalDate,
        lastResponseDate: LocalDate?,
        today: LocalDate,
        chapterMilestoneUnlocked: Boolean = false
    ): Boolean {
        if (chapterMilestoneUnlocked) return true
        val daysActive = ChronoUnit.DAYS.between(habitCreatedDate, today)
        if (daysActive < 0L) return false
        val cadenceDays = if (daysActive < EARLY_WINDOW_DAYS) {
            EARLY_CADENCE_DAYS
        } else {
            STEADY_CADENCE_DAYS
        }
        val referenceDate = lastResponseDate ?: habitCreatedDate
        return ChronoUnit.DAYS.between(referenceDate, today) >= cadenceDays
    }
}
