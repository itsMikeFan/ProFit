package io.github.itsmikefan.profit.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ProgramTest {
    private val monday = LocalDate.of(2026, 11, 30)

    @Test
    fun gymDateRollsBackBeforeFourAm() {
        assertEquals(LocalDate.of(2026, 12, 2), Program.gymDate(LocalDateTime.of(2026, 12, 3, 0, 30)))
        assertEquals(LocalDate.of(2026, 12, 3), Program.gymDate(LocalDateTime.of(2026, 12, 3, 4, 0)))
        assertEquals(LocalDate.of(2026, 12, 2), Program.gymDate(LocalDateTime.of(2026, 12, 2, 23, 50)))
    }

    @Test
    fun weekNumberKeepsCountingPastThePlan() {
        assertEquals(1, Program.weekNumber(monday, monday))
        assertEquals(1, Program.weekNumber(monday, monday.plusDays(6)))
        assertEquals(2, Program.weekNumber(monday, monday.plusDays(7)))
        assertEquals(31, Program.weekNumber(monday, monday.plusWeeks(30)))
        assertEquals(1, Program.weekNumber(monday, monday.minusDays(3)))
    }

    @Test
    fun blockWeekAndRoundRepeatTheBlock() {
        assertEquals(1, Program.blockWeek(1, 12))
        assertEquals(12, Program.blockWeek(12, 12))
        assertEquals(1, Program.blockWeek(13, 12))
        assertEquals(7, Program.blockWeek(19, 12))
        assertEquals(1, Program.round(12, 12))
        assertEquals(2, Program.round(13, 12))
        assertEquals(3, Program.round(25, 12))
    }

    @Test
    fun weekStartIsMonday() {
        assertEquals(monday, Program.weekStart(LocalDate.of(2026, 12, 3)))
        assertEquals(monday, Program.weekStart(LocalDate.of(2026, 12, 6)))
    }

    @Test
    fun nextScheduledFindsTodayOrTheNextDay() {
        val days = listOf("Upper A" to 1, "Lower A" to 2, "Upper B" to 4, "Lower B" to 5)
        val wed = monday.plusDays(2)
        assertEquals("Upper B" to monday.plusDays(3), Program.nextScheduled(days, wed) { it.second }?.let { it.first.first to it.second })
        assertEquals("Upper A", Program.nextScheduled(days, monday) { it.second }?.first?.first)
        assertEquals("Upper A" to monday.plusDays(7), Program.nextScheduled(days, monday.plusDays(5)) { it.second }?.let { it.first.first to it.second })
        assertNull(Program.nextScheduled(emptyList<Int>(), monday) { it })
    }

    @Test
    fun missedListsPastUndoneDaysOfThisProgramWeekOnly() {
        val days = listOf("Upper A" to 1, "Lower A" to 2, "Upper B" to 4, "Lower B" to 5)
        val sat = monday.plusDays(5)
        fun missed(today: java.time.LocalDate, start: java.time.LocalDate = monday, done: Set<String> = emptySet()) =
            Program.missed(days, start, today, { it.second }) { it.first in done }.map { it.first.first to it.second }
        assertEquals(listOf("Lower B" to monday.plusDays(4)), missed(sat, done = setOf("Upper A", "Lower A", "Upper B")))
        assertEquals(listOf("Upper A", "Lower A", "Upper B", "Lower B"), missed(sat).map { it.first })
        // Today's own day is not missed yet, and last week's days are never offered.
        assertEquals(emptyList<Pair<String, java.time.LocalDate>>(), missed(monday.plusDays(7)))
        assertEquals(listOf("Upper A"), missed(monday.plusDays(8)).map { it.first })
        // A plan that starts mid-week counts its weeks from the start date, and nothing is missed before it.
        assertEquals(listOf("Upper B", "Lower B"), missed(sat, start = monday.plusDays(3)).map { it.first })
        assertEquals(emptyList<Pair<String, java.time.LocalDate>>(), missed(monday, start = monday.plusDays(3)))
    }

    @Test
    fun deloadHalvesSetsRoundingUp() {
        assertEquals(2, Program.setsForWeek(4, 0.5))
        assertEquals(2, Program.setsForWeek(3, 0.5))
        assertEquals(1, Program.setsForWeek(2, 0.5))
        assertEquals(3, Program.setsForWeek(3, 1.0))
    }
}
