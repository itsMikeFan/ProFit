package io.github.itsmikefan.profit.data

import androidx.room.withTransaction
import java.time.LocalDate

class SessionRepository(private val db: ProFitDatabase) {
    private val dao = db.sessions()

    /**
     * Opens today's session for a plan day or a workout ([week] null). A session made by logging a set from elsewhere,
     * or an earlier start of the same day, is continued; a different workout on the same date gets its own session.
     */
    suspend fun startPlanned(day: DayWithExercises, week: Int?, date: LocalDate): String =
        db.withTransaction {
            val latest = dao.latestOn(date)
            val existing = latest?.takeIf { it.dayId == null || it.dayId == day.day.id }
            val session = existing
                ?: WorkoutSession(date = date, sequence = (latest?.sequence ?: 0) + 1, planId = day.day.planId, dayId = day.day.id, weekNumber = week)
                    .also { dao.insertSession(it) }
            if (existing != null && existing.dayId == null) {
                dao.updateSession(existing.copy(planId = day.day.planId, dayId = day.day.id, weekNumber = week, updatedAt = now()))
            }
            val cards = dao.sessionExercises(session.id)
            val have = cards.mapNotNull { it.plannedExerciseId }.toSet() + cards.map { it.exerciseId }
            val toAdd = day.exercises.filter { it.planned.id !in have && it.exercise.id !in have }
            dao.insertSessionExercises(
                toAdd.mapIndexed { i, p ->
                    SessionExercise(sessionId = session.id, exerciseId = p.exercise.id, position = cards.size + i, plannedExerciseId = p.planned.id)
                }
            )
            session.id
        }

    /**
     * Saves a set. Without a card (logging from outside a session) it finds or silently creates today's
     * session and the exercise's card in it: the auto-attach rule from spec 4.2.
     */
    suspend fun logSet(
        exerciseId: String,
        sessionExerciseId: String?,
        date: LocalDate,
        weightKg: Double,
        reps: Int,
        type: String,
        restSeconds: Int?,
        loading: String? = null,
    ): SetEntry = db.withTransaction {
        val cardId = sessionExerciseId ?: run {
            val session = dao.latestOn(date) ?: WorkoutSession(date = date).also { dao.insertSession(it) }
            val cards = dao.sessionExercises(session.id)
            cards.firstOrNull { it.exerciseId == exerciseId }?.id
                ?: SessionExercise(sessionId = session.id, exerciseId = exerciseId, position = cards.size)
                    .also { dao.insertSessionExercises(listOf(it)) }.id
        }
        SetEntry(
            sessionExerciseId = cardId,
            exerciseId = exerciseId,
            date = date,
            setIndex = dao.maxSetIndex(cardId) + 1,
            type = type,
            weightKg = weightKg,
            reps = reps,
            restSeconds = restSeconds,
            loading = loading,
        ).also { dao.insertSet(it) }
    }

    suspend fun updateSet(set: SetEntry) = dao.updateSet(set.copy(updatedAt = now()))
    suspend fun deleteSet(set: SetEntry) = dao.deleteSet(set)
    suspend fun restoreSet(set: SetEntry) = dao.insertSet(set)

    /**
     * Swaps a card to any exercise (only before any set is logged on it, so sets stay under the exercise done).
     * With [planned] the plan day is changed too, keeping the old exercise as an alternative to swap back to.
     */
    suspend fun swapExercise(card: SessionExercise, exerciseId: String, planned: PlannedExercise?) = db.withTransaction {
        dao.updateSessionExercise(card.copy(exerciseId = exerciseId, loading = null, updatedAt = now()))
        if (planned != null && planned.exerciseId != exerciseId) {
            db.training().updatePlannedExercise(
                planned.copy(
                    exerciseId = exerciseId,
                    alternatives = (listOf(planned.exerciseId) + planned.alternatives).distinct() - exerciseId,
                    updatedAt = now(),
                )
            )
        }
    }

    /** Saves a workout of the user's own list; exercises made in the picker are saved with it. Kept slots keep their ids, so past sessions keep their targets. */
    suspend fun saveWorkout(day: PlanDay, slots: List<PlannedExercise>, exercises: List<Exercise>) = db.withTransaction {
        val training = db.training()
        training.insertExercisesIfMissing(exercises)
        training.upsertDay(day)
        training.deletePlannedExcept(day.id, slots.map { it.id })
        training.upsertPlannedExercises(slots)
    }

    suspend fun deleteWorkout(dayId: String) = db.training().hideDay(dayId, now())

    suspend fun setLoading(card: SessionExercise, loading: String) = dao.updateSessionExercise(card.copy(loading = loading, updatedAt = now()))

    suspend fun finish(sessionId: String, notes: String?, rating: Int?) {
        val s = dao.sessionNow(sessionId) ?: return
        dao.updateSession(s.copy(finishedAt = now(), notes = notes?.ifBlank { null }, rating = rating, updatedAt = now()))
    }

    suspend fun deleteSession(sessionId: String) = dao.deleteSession(sessionId)

    private fun now() = System.currentTimeMillis()
}
