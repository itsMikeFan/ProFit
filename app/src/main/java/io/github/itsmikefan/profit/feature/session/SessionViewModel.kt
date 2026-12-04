package io.github.itsmikefan.profit.feature.session

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.itsmikefan.profit.ProFitApplication
import io.github.itsmikefan.profit.core.PastSession
import io.github.itsmikefan.profit.core.Program
import io.github.itsmikefan.profit.core.Progression
import io.github.itsmikefan.profit.core.SetValues
import io.github.itsmikefan.profit.core.Suggestion
import io.github.itsmikefan.profit.core.Workout
import io.github.itsmikefan.profit.data.Exercise
import io.github.itsmikefan.profit.data.SessionCard
import io.github.itsmikefan.profit.data.SetEntry
import io.github.itsmikefan.profit.data.WeekRule
import io.github.itsmikefan.profit.data.WorkoutSession
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CardUi(val card: SessionCard, val lastTime: List<SetEntry>, val plannedSets: Int, val suggestion: Suggestion?)

data class SessionUi(val session: WorkoutSession, val rule: WeekRule?, val cards: List<CardUi>)

data class Summary(
    val minutes: Long,
    val sets: Int,
    val volumeKg: Double,
    /** Exercise name to what was beaten ("Heaviest: 85 kg"). */
    val records: List<String>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class SessionViewModel(app: Application, private val sessionId: String) : AndroidViewModel(app) {
    private val profit = app as ProFitApplication
    private val dao = profit.db.sessions()
    private val training = profit.db.training()
    private val repo = profit.sessions
    private val lastTimeCache = mutableMapOf<String, List<SetEntry>>()
    private val historyCache = mutableMapOf<String, List<PastSession>>()

    /** Past working sessions of an exercise, newest first, without deload weeks. */
    private suspend fun history(exerciseId: String, session: WorkoutSession, rules: List<WeekRule>): List<PastSession> =
        historyCache.getOrPut(exerciseId) {
            dao.setsWithWeek(exerciseId, session.date)
                .filter { row -> rules.none { it.type == "deload" && row.planId == it.planId && row.weekNumber in it.weekFrom..it.weekTo } }
                .groupBy { it.set.sessionExerciseId } // keeps newest-first order of first appearance
                .values.map { rows -> PastSession(rows.map { SetValues(it.set.weightKg, it.set.reps) }) }
        }

    val ui: StateFlow<SessionUi?> = dao.session(sessionId).flatMapLatest<WorkoutSession?, SessionUi?> { session ->
        if (session == null) return@flatMapLatest flowOf<SessionUi?>(null)
        val rules = session.planId?.let { training.weekRules(it) } ?: flowOf(emptyList())
        combine(dao.cards(sessionId), rules) { cards, r -> cards to r }.mapLatest<Pair<List<SessionCard>, List<WeekRule>>, SessionUi?> { (cards, r) ->
            val rule = session.weekNumber?.let { w -> r.firstOrNull { w in it.weekFrom..it.weekTo } }
            SessionUi(
                session = session,
                rule = rule,
                cards = cards.map { c ->
                    val last = lastTimeCache.getOrPut(c.exercise.id) { dao.lastTime(c.exercise.id, session.date) }
                    val planned = c.planned?.let { p -> rule?.let { Program.setsForWeek(p.sets, it.setFactor) } ?: p.sets } ?: 0
                    val suggestion = c.planned?.let { p ->
                        Progression.suggest(history(c.exercise.id, session, r), p.repMax, c.exercise.incrementKg, rule?.type)
                    }
                    CardUi(c.copy(sets = c.sets.sortedBy { it.setIndex }), last, planned, suggestion)
                },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // Rest stopwatch: starts on its own when a set is logged (JOHNNY asked for this on 2026-12-04, replacing
    // spec 4.5's manual-only timer); the timer button still starts or stops it by hand.
    var restStartedAt by mutableStateOf<Long?>(null)
        private set
    /** Rest measured by the last stop, saved on the next set logged. */
    var pendingRestSeconds by mutableStateOf<Int?>(null)
        private set
    /** The rest guide of the card whose timer is running, e.g. "2–3 min". */
    var restGuide by mutableStateOf<String?>(null)
        private set

    private fun startRest(guide: String?) {
        restStartedAt = System.currentTimeMillis()
        restGuide = guide
        pendingRestSeconds = null
    }

    fun toggleRest(guide: String?) {
        val started = restStartedAt
        if (started == null) {
            startRest(guide)
        } else {
            pendingRestSeconds = ((System.currentTimeMillis() - started) / 1000).toInt()
            restStartedAt = null
        }
    }

    /** Rest to store on the set being logged; a running stopwatch is stopped and its time used. */
    private fun takeRest(): Int? {
        restStartedAt?.let { toggleRest(null) }
        return pendingRestSeconds.also { pendingRestSeconds = null }
    }

    /** Saves the set, starts the rest timer for the next one, and returns the set (for Undo). */
    suspend fun log(card: SessionCard, values: SetValues, type: String, guide: String?): SetEntry? {
        val date = ui.value?.session?.date ?: return null
        val rest = takeRest()
        return repo.logSet(card.exercise.id, card.card.id, date, values.weightKg, values.reps, type, rest)
            .also { startRest(guide) }
    }

    fun update(set: SetEntry, values: SetValues, type: String) = viewModelScope.launch {
        repo.updateSet(set.copy(weightKg = values.weightKg, reps = values.reps, type = type))
    }

    fun delete(set: SetEntry) = viewModelScope.launch { repo.deleteSet(set) }
    fun restore(set: SetEntry) = viewModelScope.launch { repo.restoreSet(set) }
    fun swap(card: SessionCard, exerciseId: String, alsoInPlan: Boolean) = viewModelScope.launch {
        repo.swapExercise(card.card, exerciseId, card.planned.takeIf { alsoInPlan })
    }

    /** Every exercise, for the swap picker. */
    val exercises: StateFlow<List<Exercise>> = training.exercises().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    suspend fun summary(): Summary? {
        val u = ui.value ?: return null
        val records = mutableListOf<String>()
        var sets = 0
        val all = mutableListOf<Pair<String, SetValues>>()
        u.cards.forEach { c ->
            val working = c.card.sets.filter { it.type != "warmup" }
            if (working.isEmpty()) return@forEach
            sets += working.size
            all += working.map { it.type to SetValues(it.weightKg, it.reps) }
            val eid = c.card.exercise.id
            val name = c.card.exercise.name
            val maxW = working.maxOf { it.weightKg }
            val bestW = dao.bestWeightBefore(eid, u.session.date)
            if (bestW != null && maxW > bestW) records += "$name: heaviest ${Workout.formatKg(maxW)} kg"
            val maxE = working.maxOf { Workout.e1rm(it.weightKg, it.reps) }
            val bestE = dao.bestE1rmBefore(eid, u.session.date)
            if (bestE != null && maxE > bestE + 1e-9) records += "$name: best est. 1RM ${Workout.formatKg(Math.round(maxE * 10) / 10.0)} kg"
        }
        return Summary(
            minutes = (System.currentTimeMillis() - u.session.startedAt) / 60_000,
            sets = sets,
            volumeKg = Workout.volume(all),
            records = records,
        )
    }

    fun finish(notes: String, rating: Int?, done: () -> Unit) = viewModelScope.launch {
        repo.finish(sessionId, notes, rating)
        done()
    }
}
