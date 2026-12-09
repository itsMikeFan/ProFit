package io.github.itsmikefan.profit.feature.session

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.itsmikefan.profit.ProFitApplication
import io.github.itsmikefan.profit.R
import io.github.itsmikefan.profit.core.Body
import io.github.itsmikefan.profit.core.PastSession
import io.github.itsmikefan.profit.core.Program
import io.github.itsmikefan.profit.core.Progression
import io.github.itsmikefan.profit.core.SetValues
import io.github.itsmikefan.profit.core.Suggestion
import io.github.itsmikefan.profit.core.Workout
import io.github.itsmikefan.profit.data.Exercise
import io.github.itsmikefan.profit.data.MachineLoading
import io.github.itsmikefan.profit.data.SessionCard
import io.github.itsmikefan.profit.data.SetEntry
import io.github.itsmikefan.profit.data.WeekRule
import io.github.itsmikefan.profit.data.forWeek
import io.github.itsmikefan.profit.data.targetsFor
import io.github.itsmikefan.profit.data.WorkoutSession
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [loading] is pin/plate for machines (what new sets are saved as), null for everything else. */
data class CardUi(
    val card: SessionCard,
    val lastTime: List<SetEntry>,
    val plannedSets: Int,
    val suggestion: Suggestion?,
    val loading: String? = null,
    /** Body weight on last time's date, for bodyweight exercises only. */
    val lastBodyweightKg: Double? = null,
)

/** Values for the card's next unlogged set, as the session screen pre-fills its next row. */
fun CardUi.nextPrefill(): SetValues {
    val done = card.sets.lastOrNull()?.let { SetValues(it.weightKg, it.reps) }
    val v = Workout.prefill(card.sets.size, done, lastTime.map { SetValues(it.weightKg, it.reps) }, card.planned?.repMin)
    val suggested = suggestion?.weightKg
    // Set 1 takes the suggested weight; after an increase, aim for the bottom of the range.
    return if (done == null && suggested != null) {
        v.copy(weightKg = suggested, reps = if (suggestion?.kind == Suggestion.Kind.Increase) card.planned?.repMin ?: v.reps else v.reps)
    } else v
}

data class SessionUi(val session: WorkoutSession, val rule: WeekRule?, val cards: List<CardUi>)

data class Summary(
    val minutes: Long,
    val sets: Int,
    val volumeKg: Double,
    /** Exercise name to what was beaten ("Heaviest: 85 kg"). */
    val records: List<String>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class SessionViewModel(
    private val app: Application,
    private val sessionId: String,
    /** False for the lock-screen view, which must not hide the workout notification when it closes. */
    private val ownsRestClock: Boolean = true,
) : AndroidViewModel(app) {
    private val profit = app as ProFitApplication
    private val dao = profit.db.sessions()
    private val training = profit.db.training()
    private val repo = profit.sessions
    private val lastTimeCache = mutableMapOf<String, List<SetEntry>>()
    private val historyCache = mutableMapOf<String, List<PastSession>>()
    private val exerciseCache = mutableMapOf<String, Exercise?>()
    private suspend fun exerciseById(id: String) = exerciseCache.getOrPut(id) { training.exercise(id).first() }

    /** Past working sessions of an exercise, newest first, without deload weeks. */
    private suspend fun history(exerciseId: String, loading: String?, session: WorkoutSession, rules: List<WeekRule>): List<PastSession> =
        historyCache.getOrPut("$exerciseId|$loading") {
            dao.setsWithWeek(exerciseId, loading, session.date)
                .filterNot { row -> row.planId == session.planId && row.weekNumber?.let { rules.forWeek(it)?.type } == "deload" }
                .groupBy { it.set.sessionExerciseId } // keeps newest-first order of first appearance
                .values.map { rows -> PastSession(rows.map { SetValues(it.set.weightKg, it.set.reps) }) }
        }

    private suspend fun bodyweights() = profit.db.body().weights().first().map { it.date to it.kg }

    val ui: StateFlow<SessionUi?> = dao.session(sessionId).flatMapLatest<WorkoutSession?, SessionUi?> { session ->
        if (session == null) return@flatMapLatest flowOf<SessionUi?>(null)
        val rules = session.planId?.let { training.weekRules(it) } ?: flowOf(emptyList())
        combine(dao.cards(sessionId), rules) { cards, r -> cards to r }.mapLatest<Pair<List<SessionCard>, List<WeekRule>>, SessionUi?> { (cards, r) ->
            val rule = session.weekNumber?.let { r.forWeek(it) }
            val weighIns = bodyweights()
            SessionUi(
                session = session,
                rule = rule,
                cards = cards.map { c ->
                    val loading = if (MachineLoading.applies(c.exercise)) c.card.loading ?: MachineLoading.cardDefault(c.exercise, dao.lastLoading(c.exercise.id)) else null
                    val last = lastTimeCache.getOrPut("${c.exercise.id}|$loading") { dao.lastTime(c.exercise.id, loading, session.date) }
                    // A swapped card shows targets for what is done now (free weight vs machine), not what the plan names.
                    val targets = c.planned?.let { it.targetsFor(exerciseById(it.exerciseId), c.exercise) }
                    val planned = targets?.let { p -> rule?.let { Program.setsForWeek(p.sets, it.setFactor) } ?: p.sets } ?: 0
                    val suggestion = targets?.let { p ->
                        Progression.suggest(history(c.exercise.id, loading, session, r), p.repMax, c.exercise.incrementKg, rule?.type)
                    }
                    val lastBw = last.firstOrNull()?.takeIf { c.exercise.isBodyweight }?.let { Body.weightOn(weighIns, it.date) }
                    CardUi(c.copy(sets = c.sets.sortedBy { it.setIndex }, planned = targets), last, planned, suggestion, loading, lastBw)
                },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // Rest stopwatch: starts on its own when a set is logged (JOHNNY asked for this on 2026-12-04, replacing
    // spec 4.5's manual-only timer). State lives in RestClock so the workout notification can stop it too.
    val restStartedAt get() = RestClock.startedAt
    val pendingRestSeconds get() = RestClock.pendingSeconds
    val restGuide get() = RestClock.guide

    fun toggleRest(guide: String?, targetSec: Int? = null) = RestClock.toggle(app, guide, targetSec)

    init {
        viewModelScope.launch {
            dao.session(sessionId).collect { s ->
                if (s != null && s.finishedAt == null) RestClock.open(app, s.id, s.startedAt) else RestClock.close(app, sessionId)
            }
        }
        // Keeps the notification's "Log" button on the next set to do.
        viewModelScope.launch {
            ui.collect { u ->
                if (u == null || u.session.finishedAt != null) return@collect
                val c = u.cards.firstOrNull { it.card.sets.size < it.plannedSets }
                RestClock.updateNext(app, c?.let {
                    val v = it.nextPrefill()
                    val p = it.card.planned
                    val ex = it.card.exercise
                    RestClock.NextSet(
                        cardId = it.card.card.id,
                        exerciseId = ex.id,
                        date = u.session.date,
                        label = app.getString(R.string.next_set_line, ex.name, it.card.sets.size + 1, Workout.formatSet(v.weightKg, v.reps, ex.isBodyweight, it.lastBodyweightKg)),
                        values = v,
                        loading = it.loading,
                        guide = p?.let { pl -> restGuide(pl.restMinSec, pl.restMaxSec) },
                        target = p?.restMinSec,
                    )
                })
            }
        }
    }

    override fun onCleared() {
        if (ownsRestClock) RestClock.close(app, sessionId)
    }

    /** Saves the set, starts the rest timer for the next one, and returns the set (for Undo). */
    suspend fun log(card: CardUi, values: SetValues, type: String, guide: String?, restTargetSec: Int?): SetEntry? {
        val date = ui.value?.session?.date ?: return null
        val rest = RestClock.take(app)
        return repo.logSet(card.card.exercise.id, card.card.card.id, date, values.weightKg, values.reps, type, rest, card.loading)
            .also { RestClock.start(app, guide, restTargetSec) }
    }

    fun update(set: SetEntry, values: SetValues, type: String) = viewModelScope.launch {
        repo.updateSet(set.copy(weightKg = values.weightKg, reps = values.reps, type = type))
    }

    fun setLoading(card: SessionCard, loading: String) = viewModelScope.launch { repo.setLoading(card.card, loading) }

    fun delete(set: SetEntry) = viewModelScope.launch { repo.deleteSet(set) }
    fun restore(set: SetEntry) = viewModelScope.launch { repo.restoreSet(set) }
    /** [exercise] may be one the user just made in the swap dialog; it is saved first. */
    fun swap(card: SessionCard, exercise: Exercise, alsoInPlan: Boolean) = viewModelScope.launch {
        training.insertExercisesIfMissing(listOf(exercise))
        // card.planned holds the shown targets; the plan gets new ones worked out from the saved slot.
        val slot = card.planned?.takeIf { alsoInPlan }?.let { training.plannedExercises(listOf(it.id)).firstOrNull() }
        repo.swapExercise(card.card, exercise.id, slot?.targetsFor(exerciseById(slot.exerciseId), exercise))
    }

    /** Every exercise, for the swap picker. */
    val exercises: StateFlow<List<Exercise>> = training.exercises().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    suspend fun summary(): Summary? {
        val u = ui.value ?: return null
        val records = mutableListOf<String>()
        var sets = 0
        val all = mutableListOf<Pair<String, SetValues>>()
        val weighIns = bodyweights()
        u.cards.forEach { c ->
            val working = c.card.sets.filter { it.type != "warmup" }
            if (working.isEmpty()) return@forEach
            val ex = c.card.exercise
            // Bodyweight exercises save the added weight only; records and volume count body weight too.
            fun load(s: SetEntry) = Workout.load(s.weightKg, if (ex.isBodyweight) Body.weightOn(weighIns, s.date) else null)
            sets += working.size
            all += working.map { it.type to SetValues(load(it), it.reps) }
            val name = ex.name
            val maxW = working.maxOf(::load)
            val maxE = working.maxOf { Workout.e1rm(load(it), it.reps) }
            // shortcut: compares against the card's current loading; a card switched mid-way mixes both, rare.
            val (bestW, bestE) = if (ex.isBodyweight) {
                val past = dao.exerciseHistory(ex.id).first().filter { it.date < u.session.date && it.type != "warmup" && it.loading == c.loading }
                past.maxOfOrNull(::load) to past.maxOfOrNull { Workout.e1rm(load(it), it.reps) }
            } else {
                dao.bestWeightBefore(ex.id, c.loading, u.session.date) to dao.bestE1rmBefore(ex.id, c.loading, u.session.date)
            }
            if (bestW != null && maxW > bestW) records += "$name: heaviest ${Workout.formatKg(maxW)} kg"
            if (bestE != null && maxE > bestE + 1e-9) records += "$name: best est. 1RM ${Workout.formatKg(Math.round(maxE * 10) / 10.0)} kg"
        }
        return Summary(
            minutes = (System.currentTimeMillis() - u.session.startedAt) / 60_000,
            sets = sets,
            volumeKg = Workout.volume(all),
            records = records,
        )
    }

    fun deleteSession(done: () -> Unit) = viewModelScope.launch {
        repo.deleteSession(sessionId)
        done()
    }

    fun finish(notes: String, rating: Int?, done: () -> Unit) = viewModelScope.launch {
        repo.finish(sessionId, notes, rating)
        done()
    }
}
