package io.github.itsmikefan.profit.feature.game

import android.app.Application
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.itsmikefan.profit.ProFitApplication
import io.github.itsmikefan.profit.core.Game
import io.github.itsmikefan.profit.core.GameInput
import io.github.itsmikefan.profit.core.GameState
import io.github.itsmikefan.profit.core.Levels
import io.github.itsmikefan.profit.core.Program
import io.github.itsmikefan.profit.data.GameSettings
import io.github.itsmikefan.profit.data.GameStore
import io.github.itsmikefan.profit.data.Plan
import io.github.itsmikefan.profit.data.forWeek
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDateTime

/** What the sheet after a workout (or the first open after the update) shows. */
data class Celebration(
    val intro: Boolean,
    val gained: Int,
    val events: List<io.github.itsmikefan.profit.core.XpEvent>,
    val newLevel: Int?,
    val rewards: List<String>,
    val badges: List<String>,
)

private data class PlanFacts(val plan: Plan?, val weekdays: Set<Int>, val deloads: (Int) -> Boolean)

/** Levels and streaks, computed from every workout in the database, past ones included. */
class GameViewModel(app: Application) : AndroidViewModel(app) {
    private val profit = app as ProFitApplication
    private val sessions = profit.db.sessions()
    private val training = profit.db.training()
    val settings = GameStore.state(app)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val planFacts = training.activePlan().flatMapLatest { plan ->
        if (plan == null) return@flatMapLatest flowOf(PlanFacts(null, emptySet()) { false })
        combine(training.days(plan.id), training.weekRules(plan.id)) { days, rules ->
            PlanFacts(plan, days.map { it.day.weekday }.toSet()) { w -> rules.forWeek(w)?.type == "deload" }
        }
    }

    val state: StateFlow<GameState?> = combine(
        sessions.gameFacts(), sessions.distinctExercises(), planFacts, snapshotFlow { settings.value.pauses },
    ) { facts, exercises, p, pauses ->
        val weeks = facts.filter { it.planId == p.plan?.id }.mapNotNull { it.weekNumber }.toSet()
        Game.compute(
            GameInput(
                sessions = facts,
                today = Program.gymDate(LocalDateTime.now()),
                pausedWeeks = pauses,
                planId = p.plan?.id,
                planWeekdays = p.weekdays,
                planWeeks = p.plan?.weeks ?: 0,
                deloadWeeks = weeks.filter(p.deloads).toSet(),
                distinctExercises = exercises,
            ),
        )
    }.flowOn(Dispatchers.Default)
        .onEach { s -> GameStore.update(app) { it.copy(highestLevel = maxOf(it.highestLevel, s.level), bestStreakWeeks = maxOf(it.bestStreakWeeks, s.bestStreakWeeks)) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Something new to show: the intro on the first open, or XP, a level or a badge earned since the last sheet. */
    val celebration: StateFlow<Celebration?> = combine(state, snapshotFlow { settings.value }) { s, g -> s?.let { celebrationFor(it, g) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private fun celebrationFor(s: GameState, g: GameSettings): Celebration? {
        // Switched off: keep up to date silently, so switching back on doesn't replay everything.
        if (!g.enabled) { dismiss(s); return null }
        val earned = s.badges.filter { it.earned }.map { it.id }
        if (!g.introShown) {
            // A fresh install has nothing to show yet: mark the intro as seen at the start.
            if (s.workouts == 0) { dismiss(s); return null }
            return Celebration(true, s.xp, s.events, s.level, Levels.rewards.filter { it.first <= s.level }.map { it.second }, earned)
        }
        if (s.xp < g.shownXp) { dismiss(s); return null } // a workout was deleted: nothing to celebrate
        val newBadges = earned - g.seenBadges
        if (s.xp == g.shownXp && s.level <= g.celebratedLevel && newBadges.isEmpty()) return null
        // The newest events that make up the XP gained since the last sheet.
        var left = s.xp - g.shownXp
        val recent = s.events.asReversed().takeWhile { e -> (left > 0).also { left -= e.xp } }.reversed()
        val level = s.level.takeIf { it > g.celebratedLevel }
        val rewards = Levels.rewards.filter { it.first > g.celebratedLevel && it.first <= s.level }.map { it.second }
        return Celebration(false, s.xp - g.shownXp, recent, level, rewards, newBadges)
    }

    fun dismiss(s: GameState? = state.value) {
        s ?: return
        GameStore.update(getApplication()) {
            it.copy(
                introShown = true,
                shownXp = s.xp,
                celebratedLevel = maxOf(it.celebratedLevel, s.level),
                seenBadges = it.seenBadges + s.badges.filter { b -> b.earned }.map { b -> b.id },
            )
        }
    }

    fun update(change: (GameSettings) -> GameSettings) = GameStore.update(getApplication(), change)
}
