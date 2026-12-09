package io.github.itsmikefan.profit.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class GameTest {
    /** A Monday. */
    private val start = LocalDate.of(2026, 8, 3)

    private fun s(date: LocalDate, sets: Int = 4, finished: Boolean = true, seq: Int = 1, hour: Int = 18, noted: Boolean = false) = SessionFact(
        date = date, sequence = seq,
        startedAt = date.atTime(hour, 0).toInstant(ZoneOffset.UTC).toEpochMilli(),
        finishedAt = if (finished) 1L else null,
        planId = null, weekNumber = null, workingSets = sets, noted = noted,
    )

    private fun run(sessions: List<SessionFact>, today: LocalDate, paused: Set<LocalDate> = emptySet(), weekdays: Set<Int> = setOf(1, 2, 4, 5)) =
        Game.compute(GameInput(sessions, today, paused, planWeekdays = weekdays, zone = ZoneOffset.UTC))

    /** Mon, Tue, Thu, Fri of the week starting [monday]. */
    private fun week(monday: LocalDate) = listOf(0L, 1L, 3L, 4L).map { s(monday.plusDays(it)) }

    @Test
    fun aWorkoutNeedsThreeWorkingSets() {
        assertEquals(0, run(listOf(s(start, sets = 2)), start.plusDays(1)).xp)
        assertEquals(200, run(listOf(s(start, sets = 3)), start.plusDays(1)).xp) // workout + week kept
    }

    @Test
    fun todayCountsOnceFinishedAndAnUnfinishedPastSessionCountsAnyway() {
        assertEquals(0, run(listOf(s(start, finished = false)), start).xp)
        assertEquals(200, run(listOf(s(start, finished = true)), start).xp)
        assertEquals(200, run(listOf(s(start, finished = false)), start.plusDays(1)).xp)
    }

    @Test
    fun oneWorkoutPerGymDate() {
        val state = run(listOf(s(start), s(start, seq = 2)), start.plusDays(1))
        assertEquals(200, state.xp)
        assertEquals(1, state.workouts)
    }

    @Test
    fun xpStopsAfterSixWorkoutsAWeek() {
        val seven = (0L..6L).map { s(start.plusDays(it)) }
        assertEquals(700, run(seven, start.plusDays(7)).xp)
    }

    @Test
    fun comebackAfter21DaysNotAfter20() {
        val back21 = run(listOf(s(start), s(start.plusDays(21))), start.plusDays(22))
        assertTrue(back21.events.any { it.kind == "comeback" })
        val back20 = run(listOf(s(start), s(start.plusDays(20))), start.plusDays(22))
        assertFalse(back20.events.any { it.kind == "comeback" })
    }

    @Test
    fun oneWorkoutKeepsTheWeek() {
        val state = run(listOf(s(start), s(start.plusWeeks(1).plusDays(6))), start.plusWeeks(2))
        assertEquals(2, state.streakWeeks)
        assertEquals(2, state.flameDays)
    }

    @Test
    fun aMissedWeekWithoutTokensEndsTheStreak() {
        val state = run(listOf(s(start), s(start.plusWeeks(2))), start.plusWeeks(2).plusDays(1))
        assertEquals(1, state.streakWeeks)
        assertEquals(1, state.flameDays)
        assertEquals(1, state.bestStreakWeeks)
    }

    @Test
    fun aPausedWeekKeepsTheStreakWithoutGrowingIt() {
        val paused = setOf(start.plusWeeks(1))
        val state = run(listOf(s(start), s(start.plusWeeks(2))), start.plusWeeks(2).plusDays(1), paused)
        assertEquals(2, state.streakWeeks)
        assertEquals(WeekState.PAUSED, state.history.first { it.first == start.plusWeeks(1) }.second)
    }

    @Test
    fun fourKeptWeeksEarnATokenThatSavesAMissedWeek() {
        val sessions = (0L..3L).map { s(start.plusWeeks(it)) } + s(start.plusWeeks(5))
        val state = run(sessions, start.plusWeeks(5).plusDays(1))
        assertEquals(5, state.streakWeeks)
        assertEquals(0, state.tokens)
        assertEquals(WeekState.FROZEN, state.history.first { it.first == start.plusWeeks(4) }.second)
    }

    @Test
    fun tokensCapAtTwo() {
        val sessions = (0L..11L).map { s(start.plusWeeks(it)) }
        assertEquals(2, run(sessions, start.plusWeeks(12)).tokens)
    }

    @Test
    fun theCurrentWeekIsNeverJudged() {
        val state = run(listOf(s(start)), start.plusWeeks(1).plusDays(5))
        assertEquals(1, state.streakWeeks)
        assertEquals(Flame.UNLIT, state.flame)
        assertEquals(WeekState.CURRENT, state.history.last().second)
    }

    @Test
    fun flameBlazesOnlyWhenEveryPlanDayIsDone() {
        assertEquals(Flame.LIT, run(week(start).take(3), start.plusDays(4)).flame)
        val all = run(week(start), start.plusDays(4))
        assertEquals(Flame.BLAZING, all.flame)
        assertEquals(1, all.streakWeeks)
        assertEquals(Flame.FROZEN, run(emptyList(), start, setOf(start)).flame)
    }

    @Test
    fun dotsShowTrainedPlannedAndRestDays() {
        val dots = run(listOf(s(start)), start.plusDays(2)).weekDots
        assertEquals(listOf(DayDot.TRAINED, DayDot.REST, DayDot.REST, DayDot.PLANNED, DayDot.PLANNED, DayDot.REST, DayDot.REST), dots)
    }

    @Test
    fun habitBadgesCountTimesAndNotes() {
        val early = (0L..9L).map { s(start.plusDays(it * 2), hour = 7, noted = true) }
        val badges = run(early, start.plusWeeks(4)).badges.associateBy { it.id }
        assertTrue(badges.getValue("early_bird").earned)
        assertTrue(badges.getValue("reflective").earned)
        assertFalse(badges.getValue("night_owl").earned)
    }

    /** Pinned on purpose: if a rule change alters this history's result, existing users' levels move. */
    @Test
    fun goldenHistory() {
        val sessions = buildList {
            (0L..3L).forEach { addAll(week(start.plusWeeks(it))) } // 4 full weeks: a token
            add(s(start.plusWeeks(4))); add(s(start.plusWeeks(4).plusDays(2))) // 2 workouts
            // week 5 paused, week 6 saved by the token
            addAll(week(start.plusWeeks(7)).take(3))
            // weeks 8 to 11 missed: the streak ends
            (12L..15L).forEach { addAll(week(start.plusWeeks(it))) } // comeback on week 12's Monday
        }
        val state = run(sessions, start.plusWeeks(16), paused = setOf(start.plusWeeks(5)))
        assertEquals(4800, state.xp)
        assertEquals(11, state.level)
        assertEquals(50, state.xpInLevel)
        assertEquals(37, state.workouts)
        assertEquals(4, state.streakWeeks)
        assertEquals(16, state.flameDays)
        assertEquals(6, state.bestStreakWeeks)
        assertEquals(1, state.tokens)
        assertEquals(Flame.UNLIT, state.flame)
        val earned = state.badges.filter { it.earned }.map { it.id }.toSet()
        assertEquals(setOf("first_step", "ten_down", "full_week", "month_strong", "welcome_back", "listened"), earned)
    }
}
