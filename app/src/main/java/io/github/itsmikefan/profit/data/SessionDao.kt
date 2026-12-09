package io.github.itsmikefan.profit.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import io.github.itsmikefan.profit.core.SessionFact
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** One exercise card in a session, with everything the logging UI shows. */
data class SessionCard(
    @Embedded val card: SessionExercise,
    @Relation(parentColumn = "exerciseId", entityColumn = "id") val exercise: Exercise,
    @Relation(parentColumn = "id", entityColumn = "sessionExerciseId") val sets: List<SetEntry>,
    @Relation(parentColumn = "plannedExerciseId", entityColumn = "id") val planned: PlannedExercise?,
)

/** A set with the program week of its session (to skip deload weeks). */
data class SetWithWeek(@Embedded val set: SetEntry, val weekNumber: Int?, val planId: String?)

data class SessionRow(@Embedded val session: WorkoutSession, val setCount: Int, val dayName: String?)

data class MuscleRow(val primaryMuscles: List<String>, val secondaryMuscles: List<String>)

@Dao
interface SessionDao {
    @Query("SELECT COUNT(*) FROM WorkoutSession")
    suspend fun sessionCount(): Int

    @Query("SELECT * FROM WorkoutSession WHERE date = :date ORDER BY sequence DESC LIMIT 1")
    suspend fun latestOn(date: LocalDate): WorkoutSession?

    @Query("SELECT * FROM WorkoutSession WHERE date = :date ORDER BY sequence DESC LIMIT 1")
    fun latestOnFlow(date: LocalDate): Flow<WorkoutSession?>

    @Query("SELECT * FROM WorkoutSession WHERE date >= :from")
    fun sessionsSince(from: LocalDate): Flow<List<WorkoutSession>>

    @Query("SELECT * FROM WorkoutSession WHERE id = :id")
    fun session(id: String): Flow<WorkoutSession?>

    @Query("SELECT * FROM WorkoutSession WHERE id = :id")
    suspend fun sessionNow(id: String): WorkoutSession?

    @Insert
    suspend fun insertSession(session: WorkoutSession)

    @Update
    suspend fun updateSession(session: WorkoutSession)

    /** Its cards and sets go with it (foreign keys cascade), so stats and history forget it. */
    @Query("DELETE FROM WorkoutSession WHERE id = :id")
    suspend fun deleteSession(id: String)

    @Transaction
    @Query("SELECT * FROM SessionExercise WHERE sessionId = :sessionId ORDER BY position")
    fun cards(sessionId: String): Flow<List<SessionCard>>

    @Query("SELECT * FROM SessionExercise WHERE sessionId = :sessionId ORDER BY position")
    suspend fun sessionExercises(sessionId: String): List<SessionExercise>

    @Insert
    suspend fun insertSessionExercises(items: List<SessionExercise>)

    @Update
    suspend fun updateSessionExercise(item: SessionExercise)

    @Query("SELECT COALESCE(MAX(setIndex), 0) FROM SetEntry WHERE sessionExerciseId = :sessionExerciseId")
    suspend fun maxSetIndex(sessionExerciseId: String): Int

    @Insert
    suspend fun insertSet(set: SetEntry)

    @Update
    suspend fun updateSet(set: SetEntry)

    @Delete
    suspend fun deleteSet(set: SetEntry)

    // The history queries take [loading] (pin/plate, null for non-machines): `IS` also matches null to null.

    /** All sets of the most recent earlier day this exercise was trained with this loading. */
    @Query(
        """SELECT * FROM SetEntry WHERE exerciseId = :exerciseId AND loading IS :loading AND type != 'warmup' AND date =
           (SELECT MAX(date) FROM SetEntry WHERE exerciseId = :exerciseId AND loading IS :loading AND date < :before)
           ORDER BY setIndex"""
    )
    suspend fun lastTime(exerciseId: String, loading: String?, before: LocalDate): List<SetEntry>

    @Query("SELECT MAX(weightKg) FROM SetEntry WHERE exerciseId = :exerciseId AND loading IS :loading AND date < :before AND type != 'warmup'")
    suspend fun bestWeightBefore(exerciseId: String, loading: String?, before: LocalDate): Double?

    @Query("SELECT MAX(weightKg * (1 + reps / 30.0)) FROM SetEntry WHERE exerciseId = :exerciseId AND loading IS :loading AND date < :before AND type != 'warmup'")
    suspend fun bestE1rmBefore(exerciseId: String, loading: String?, before: LocalDate): Double?

    @Query("SELECT loading FROM SetEntry WHERE exerciseId = :exerciseId AND loading IS NOT NULL ORDER BY date DESC, loggedAt DESC LIMIT 1")
    suspend fun lastLoading(exerciseId: String): String?

    @Query(
        """SELECT s.*, ws.weekNumber AS weekNumber, ws.planId AS planId FROM SetEntry s
           JOIN SessionExercise se ON se.id = s.sessionExerciseId
           JOIN WorkoutSession ws ON ws.id = se.sessionId
           WHERE s.exerciseId = :exerciseId AND s.loading IS :loading AND s.date < :before AND s.type != 'warmup'
           ORDER BY s.date DESC, s.setIndex"""
    )
    suspend fun setsWithWeek(exerciseId: String, loading: String?, before: LocalDate): List<SetWithWeek>

    @Query("SELECT * FROM SetEntry WHERE exerciseId = :exerciseId ORDER BY date DESC, setIndex")
    fun exerciseHistory(exerciseId: String): Flow<List<SetEntry>>

    @Query(
        """SELECT ws.*,
             (SELECT COUNT(*) FROM SetEntry s JOIN SessionExercise se ON se.id = s.sessionExerciseId
              WHERE se.sessionId = ws.id AND s.type != 'warmup') AS setCount,
             (SELECT name FROM PlanDay WHERE id = ws.dayId) AS dayName
           FROM WorkoutSession ws ORDER BY ws.date DESC, ws.sequence DESC"""
    )
    fun sessionRows(): Flow<List<SessionRow>>

    @Query("SELECT * FROM Exercise WHERE id IN (SELECT DISTINCT exerciseId FROM SetEntry) ORDER BY name")
    fun trainedExercises(): Flow<List<Exercise>>

    @Query(
        """SELECT e.primaryMuscles, e.secondaryMuscles FROM SetEntry s JOIN Exercise e ON e.id = s.exerciseId
           WHERE s.date BETWEEN :from AND :to AND s.type != 'warmup'"""
    )
    fun muscleRows(from: LocalDate, to: LocalDate): Flow<List<MuscleRow>>

    /** Every workout as the game sees it: working sets are non-warmup sets with reps; weight is never read. */
    @Query(
        """SELECT ws.date, ws.sequence, ws.startedAt, ws.finishedAt, ws.planId, ws.weekNumber,
             (SELECT COUNT(*) FROM SetEntry s JOIN SessionExercise se ON se.id = s.sessionExerciseId
              WHERE se.sessionId = ws.id AND s.type != 'warmup' AND s.reps > 0) AS workingSets,
             (ws.notes IS NOT NULL) AS noted
           FROM WorkoutSession ws"""
    )
    fun gameFacts(): Flow<List<SessionFact>>

    @Query("SELECT COUNT(DISTINCT exerciseId) FROM SetEntry WHERE type != 'warmup' AND reps > 0")
    fun distinctExercises(): Flow<Int>
}
