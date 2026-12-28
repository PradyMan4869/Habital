package com.habital.app

import com.habital.app.domain.model.SrhiInstrument
import com.habital.app.domain.srhi.SrhiScorer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SrhiScorerTest {

    @Test
    fun promptsFor_returnsExpectedItemCounts() {
        assertEquals(4, SrhiScorer.promptsFor(SrhiInstrument.SRBAI_4).size)
        assertEquals(12, SrhiScorer.promptsFor(SrhiInstrument.SRHI_12).size)
    }

    @Test
    fun score_normalizesLikertMeanToPercent() {
        assertEquals(0.0, SrhiScorer.score(listOf(1, 1, 1, 1), SrhiInstrument.SRBAI_4), 1e-6)
        assertEquals(50.0, SrhiScorer.score(listOf(3, 3, 3, 3), SrhiInstrument.SRBAI_4), 1e-6)
        assertEquals(100.0, SrhiScorer.score(listOf(5, 5, 5, 5), SrhiInstrument.SRBAI_4), 1e-6)

        assertEquals(0.0, SrhiScorer.score(List(12) { 1 }, SrhiInstrument.SRHI_12), 1e-6)
        assertEquals(50.0, SrhiScorer.score(List(12) { 3 }, SrhiInstrument.SRHI_12), 1e-6)
        assertEquals(100.0, SrhiScorer.score(List(12) { 5 }, SrhiInstrument.SRHI_12), 1e-6)

        // Mixed scores: [2, 4, 4, 2] -> mean 3.0 -> 50%
        assertEquals(50.0, SrhiScorer.score(listOf(2, 4, 4, 2), SrhiInstrument.SRBAI_4), 1e-6)
        // [4, 4, 4, 4] -> mean 4.0 -> 75%
        assertEquals(75.0, SrhiScorer.score(listOf(4, 4, 4, 4), SrhiInstrument.SRBAI_4), 1e-6)
    }

    @Test(expected = IllegalArgumentException::class)
    fun score_rejectsWrongCount() {
        SrhiScorer.score(listOf(3, 3, 3), SrhiInstrument.SRBAI_4)
    }

    @Test(expected = IllegalArgumentException::class)
    fun score_rejectsOutOfRangeScore() {
        SrhiScorer.score(listOf(1, 3, 5, 6), SrhiInstrument.SRBAI_4)
    }

    @Test
    fun isCheckInDue_follows14DayEarlyAnd30DaySteadyCadence() {
        val created = LocalDate.of(2026, 12, 1)

        // First 60 days: 14-day cadence
        assertFalse(SrhiScorer.isCheckInDue(created, null, created.plusDays(13)))
        assertTrue(SrhiScorer.isCheckInDue(created, null, created.plusDays(14)))

        val firstCheckIn = created.plusDays(14)
        assertFalse(SrhiScorer.isCheckInDue(created, firstCheckIn, firstCheckIn.plusDays(13)))
        assertTrue(SrhiScorer.isCheckInDue(created, firstCheckIn, firstCheckIn.plusDays(14)))

        // After 60 days active: 30-day cadence
        val day60 = created.plusDays(60)
        val lastAtDay55 = created.plusDays(55)
        assertFalse(SrhiScorer.isCheckInDue(created, lastAtDay55, day60))
        assertFalse(SrhiScorer.isCheckInDue(created, lastAtDay55, lastAtDay55.plusDays(29)))
        assertTrue(SrhiScorer.isCheckInDue(created, lastAtDay55, lastAtDay55.plusDays(30)))

        // Chapter milestone unlocks check-in immediately
        assertTrue(
            SrhiScorer.isCheckInDue(
                habitCreatedDate = created,
                lastResponseDate = created.plusDays(10),
                today = created.plusDays(11),
                chapterMilestoneUnlocked = true
            )
        )
    }
}
