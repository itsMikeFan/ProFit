package io.github.itsmikefan.profit.core

import io.github.itsmikefan.profit.core.Body.Advice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class BodyTest {
    private val monday = LocalDate.of(2026, 11, 30) // a Monday

    /** One weigh-in on the Wednesday of each of the 3 weeks before [monday], oldest first. */
    private fun weeks(vararg kg: Double) = kg.mapIndexed { i, w -> monday.minusWeeks((kg.size - i).toLong()).plusDays(2) to w }

    @Test fun movingAverageUsesTrailingWeek() {
        val pts = listOf(monday to 70.0, monday.plusDays(3) to 71.0, monday.plusDays(8) to 72.0)
        val ma = Body.movingAverage(pts)
        assertEquals(70.5, ma[1].second, 1e-9)
        assertEquals(71.5, ma[2].second, 1e-9) // day 8 window is days 2..8
    }

    @Test fun bandGrowsPerWeek() {
        val (lo, hi) = Body.band(monday, 69.0, monday.plusWeeks(2))
        assertEquals(69.7, lo, 1e-9)
        assertEquals(70.0, hi, 1e-9)
    }

    @Test fun slowGainTwiceAddsKcal() {
        assertTrue(Body.checkIn(weeks(69.0, 69.1, 69.2), monday, monday.minusWeeks(10)) is Advice.AddKcal)
    }

    @Test fun fastGainTwiceRemovesKcalAfterWeekTwo() {
        assertTrue(Body.checkIn(weeks(69.0, 69.7, 70.4), monday, monday.minusWeeks(10)) is Advice.RemoveKcal)
        // Bulk started 3 weeks ago: the first compared week is week 1, so the early jump is ignored.
        assertTrue(Body.checkIn(weeks(69.0, 69.7, 70.4), monday, monday.minusWeeks(3)) is Advice.OnTrack)
    }

    @Test fun onTrackAndMissingWeeks() {
        assertTrue(Body.checkIn(weeks(69.0, 69.4, 69.8), monday, monday.minusWeeks(10)) is Advice.OnTrack)
        assertEquals(Advice.NotEnoughData, Body.checkIn(weeks(69.0, 69.4), monday, monday))
    }

    @Test fun nextReminderTime() {
        val now = LocalDateTime.of(2026, 12, 1, 18, 0) // Tuesday 18:00
        assertEquals(LocalDateTime.of(2026, 12, 3, 17, 0), ReminderTime.next(17 * 60, listOf(1, 2, 4, 5), now))
        assertEquals(LocalDateTime.of(2026, 12, 2, 8, 0), ReminderTime.next(8 * 60, (1..7).toList(), now))
        assertEquals(LocalDateTime.of(2026, 12, 8, 18, 0), ReminderTime.next(18 * 60, listOf(2), now)) // same minute → next week
        assertNull(ReminderTime.next(60, emptyList(), now))
    }

    @Test
    fun weightOnUsesLatestWeighInElseFirst() {
        val w = listOf(monday to 78.0, monday.plusDays(7) to 79.0)
        assertEquals(78.0, Body.weightOn(w, monday.minusDays(3))!!, 0.0)
        assertEquals(78.0, Body.weightOn(w, monday.plusDays(6))!!, 0.0)
        assertEquals(79.0, Body.weightOn(w, monday.plusDays(30))!!, 0.0)
        assertNull(Body.weightOn(emptyList(), monday))
    }
}
