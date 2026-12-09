package io.github.itsmikefan.profit.core

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * XP, levels, the weekly streak and badges, computed from the workouts in the database every time.
 * Nothing here reads a weight or a rep count beyond "the set has reps": the game rewards showing up.
 * Pure Kotlin, unit-tested (GameTest).
 */
object GameRules {
    const val MIN_WORKING_SETS = 3
    const val XP_WORKOUT = 100
    const val XP_WEEK_KEPT = 100
    const val XP_COMEBACK = 100
    const val COMEBACK_DAYS = 21
    /** XP workouts per Monday–Sunday week; more still log, they just earn nothing. */
    const val MAX_XP_WORKOUTS_PER_WEEK = 6
    const val WEEKS_PER_TOKEN = 4
    const val MAX_TOKENS = 2
    const val HISTORY_WEEKS = 26
}

/** One workout, as the game needs it. [workingSets] counts non-warmup sets with at least one rep. */
data class SessionFact(
    val date: LocalDate,
    val sequence: Int,
    val startedAt: Long,
    val finishedAt: Long?,
    val planId: String?,
    val weekNumber: Int?,
    val workingSets: Int,
    val noted: Boolean,
)

data class GameInput(
    val sessions: List<SessionFact>,
    val today: LocalDate,
    /** Mondays of paused weeks. */
    val pausedWeeks: Set<LocalDate> = emptySet(),
    val planId: String? = null,
    /** ISO weekdays the active plan trains on. */
    val planWeekdays: Set<Int> = emptySet(),
    /** Length of the active plan's block in weeks. */
    val planWeeks: Int = 0,
    /** Program weeks of the active plan that are deload weeks. */
    val deloadWeeks: Set<Int> = emptySet(),
    val distinctExercises: Int = 0,
    val zone: ZoneId = ZoneId.systemDefault(),
)

enum class WeekState { KEPT, FROZEN, PAUSED, MISSED, CURRENT }
enum class DayDot { TRAINED, PLANNED, REST }
enum class Flame { UNLIT, LIT, BLAZING, FROZEN }

data class XpEvent(val date: LocalDate, val kind: String, val xp: Int)

data class BadgeProgress(val id: String, val progress: Int, val target: Int) {
    val earned: Boolean get() = progress >= target
}

data class GameState(
    val xp: Int,
    val level: Int,
    val xpInLevel: Int,
    val xpForNext: Int,
    val title: String,
    val workouts: Int,
    /** Training days in the current streak: the flame's number. */
    val flameDays: Int,
    val streakWeeks: Int,
    val bestStreakWeeks: Int,
    val tokens: Int,
    val flame: Flame,
    val trainedThisWeek: Int,
    val weekDots: List<DayDot>,
    /** Oldest first, the last one is the current week. */
    val history: List<Pair<LocalDate, WeekState>>,
    val badges: List<BadgeProgress>,
    val events: List<XpEvent>,
)

object Game {
    fun compute(input: GameInput): GameState {
        val today = input.today
        val zone = input.zone
        // One workout per gym date: the first that qualifies. A session from today counts once finished.
        val qualifying = input.sessions
            .filter { it.workingSets >= GameRules.MIN_WORKING_SETS && !it.date.isAfter(today) && (it.finishedAt != null || it.date.isBefore(today)) }
            .groupBy { it.date }
            .map { (_, s) -> s.minBy { it.sequence } }
            .sortedBy { it.date }

        // ---- XP
        val events = mutableListOf<XpEvent>()
        val perWeek = qualifying.groupBy { Program.weekStart(it.date) }
        var previous: LocalDate? = null
        qualifying.forEach { s ->
            val week = perWeek.getValue(Program.weekStart(s.date))
            val index = week.indexOf(s)
            if (index == 0) events += XpEvent(s.date, "week_kept", GameRules.XP_WEEK_KEPT)
            if (index < GameRules.MAX_XP_WORKOUTS_PER_WEEK) events += XpEvent(s.date, "workout", GameRules.XP_WORKOUT)
            val prev = previous
            if (prev != null && ChronoUnit.DAYS.between(prev, s.date) >= GameRules.COMEBACK_DAYS) {
                events += XpEvent(s.date, "comeback", GameRules.XP_COMEBACK)
            }
            previous = s.date
        }
        val xp = events.sumOf { it.xp }
        val level = Levels.levelFor(xp)

        // ---- Streak, judged one finished week at a time
        val currentWeek = Program.weekStart(today)
        var flameDays = 0
        var streakWeeks = 0
        var bestStreak = 0
        var run = 0
        var tokens = 0
        val history = mutableListOf<Pair<LocalDate, WeekState>>()
        val first = qualifying.firstOrNull()?.let { Program.weekStart(it.date) }
        if (first != null) {
            var week: LocalDate = first
            while (week.isBefore(currentWeek)) {
                val days = perWeek[week]?.size ?: 0
                val state = when {
                    week in input.pausedWeeks -> WeekState.PAUSED
                    days > 0 -> WeekState.KEPT
                    tokens > 0 -> WeekState.FROZEN
                    else -> WeekState.MISSED
                }
                when (state) {
                    WeekState.KEPT -> {
                        streakWeeks++; run++
                        if (run % GameRules.WEEKS_PER_TOKEN == 0) tokens = minOf(tokens + 1, GameRules.MAX_TOKENS)
                    }
                    WeekState.FROZEN -> tokens--
                    WeekState.MISSED -> { streakWeeks = 0; flameDays = 0; run = 0 }
                    else -> {}
                }
                flameDays += days
                bestStreak = maxOf(bestStreak, streakWeeks)
                history += week to state
                week = week.plusWeeks(1)
            }
        }
        // The current week is never judged; a workout in it already keeps it.
        val thisWeek = perWeek[currentWeek].orEmpty()
        flameDays += thisWeek.size
        if (thisWeek.isNotEmpty() && currentWeek !in input.pausedWeeks) {
            streakWeeks++
            bestStreak = maxOf(bestStreak, streakWeeks)
        }
        history += currentWeek to WeekState.CURRENT

        val trainedDays = thisWeek.map { it.date.dayOfWeek.value }.toSet()
        val dots = DayOfWeek.entries.map { d ->
            when {
                d.value in trainedDays -> DayDot.TRAINED
                d.value in input.planWeekdays && !currentWeek.plusDays(d.value - 1L).isBefore(today) -> DayDot.PLANNED
                else -> DayDot.REST
            }
        }
        val lastState = history.getOrNull(history.size - 2)?.second
        val flame = when {
            currentWeek in input.pausedWeeks -> Flame.FROZEN
            thisWeek.isEmpty() -> if (lastState == WeekState.FROZEN || lastState == WeekState.PAUSED) Flame.FROZEN else Flame.UNLIT
            input.planWeekdays.isNotEmpty() && thisWeek.size >= input.planWeekdays.size -> Flame.BLAZING
            else -> Flame.LIT
        }

        return GameState(
            xp = xp,
            level = level,
            xpInLevel = xp - Levels.totalFor(level),
            xpForNext = Levels.costOf(level),
            title = Levels.titleFor(level),
            workouts = qualifying.size,
            flameDays = flameDays,
            streakWeeks = streakWeeks,
            bestStreakWeeks = bestStreak,
            tokens = tokens,
            flame = flame,
            trainedThisWeek = thisWeek.size,
            weekDots = dots,
            history = history.takeLast(GameRules.HISTORY_WEEKS),
            badges = badges(input, qualifying, perWeek, events, bestStreak, zone),
            events = events,
        )
    }

    private fun badges(
        input: GameInput,
        qualifying: List<SessionFact>,
        perWeek: Map<LocalDate, List<SessionFact>>,
        events: List<XpEvent>,
        bestStreak: Int,
        zone: ZoneId,
    ): List<BadgeProgress> {
        val n = qualifying.size
        val hour = { s: SessionFact -> Instant.ofEpochMilli(s.startedAt).atZone(zone).hour }
        val planDays = input.planWeekdays.size
        val inPlan = qualifying.filter { it.planId != null && it.planId == input.planId && it.weekNumber != null }
        val blockWeeks = inPlan.mapNotNull { it.weekNumber }.filter { it in 1..input.planWeeks }.toSet().size
        val paused = input.pausedWeeks
        val listened = paused.any { p -> qualifying.any { !it.date.isBefore(p.plusWeeks(1)) && it.date.isBefore(p.plusWeeks(5)) } }
        val bestWeek = perWeek.values.maxOfOrNull { it.size } ?: 0
        fun b(id: String, progress: Int, target: Int) = BadgeProgress(id, minOf(progress, target), target)
        fun flag(id: String, done: Boolean) = b(id, if (done) 1 else 0, 1)
        return listOf(
            b("first_step", n, 1),
            b("ten_down", n, 10),
            b("fifty", n, 50),
            b("century", n, 100),
            b("club_250", n, 250),
            b("club_500", n, 500),
            if (planDays > 0) b("full_week", bestWeek, planDays) else flag("full_week", false),
            b("month_strong", bestStreak, 4),
            b("quarter", bestStreak, 12),
            b("half_year", bestStreak, 26),
            b("year_of_iron", bestStreak, 52),
            if (input.planWeeks > 0) b("block_done", blockWeeks, input.planWeeks) else flag("block_done", false),
            flag("second_round", input.planWeeks > 0 && inPlan.any { it.weekNumber!! > input.planWeeks }),
            flag("smart_recovery", inPlan.any { it.weekNumber in input.deloadWeeks }),
            flag("listened", listened),
            flag("welcome_back", events.any { it.kind == "comeback" }),
            b("reflective", qualifying.count { it.noted }, 10),
            b("early_bird", qualifying.count { hour(it) < 8 }, 10),
            b("night_owl", qualifying.count { hour(it) >= 21 }, 10),
            b("explorer", input.distinctExercises, 25),
        )
    }
}
