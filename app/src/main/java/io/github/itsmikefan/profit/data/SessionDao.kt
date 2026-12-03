package io.github.itsmikefan.profit.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** One exercise card in a session, with everything the logging UI shows. */
data class SessionCard(
    @Embedded val card: SessionExercise,
    @Relation(parentColumn = "exerciseId", entityColumn = "id") val exercise: Exercise,
    @Relation(parentColumn = "id", entityColumn = "sessionExerciseId") val sets: List<SetEntry>,
    @Relation(parentColumn = "plannedExerciseId", entityColumn = "id") val planned: PlannedExercise?,
)

@Dao
interface SessionDao {
    @Query("SELECT * FROM WorkoutSession WHERE date = :date ORDER BY sequence DESC LIMIT 1")
    suspend fun latestOn(date: LocalDate): WorkoutSession?

    @Query("SELECT * FROM WorkoutSession WHERE date = :date ORDER BY sequence DESC LIMIT 1")
    fun latestOnFlow(date: LocalDate): Flow<WorkoutSession?>

    @Query("SELECT * FROM WorkoutSession WHERE id = :id")
    fun session(id: String): Flow<WorkoutSession?>

    @Query("SELECT * FROM WorkoutSession WHERE id = :id")
    suspend fun sessionNow(id: String): WorkoutSession?

    @Insert
    suspend fun insertSession(session: WorkoutSession)

    @Update
    suspend fun updateSession(session: WorkoutSession)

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

    /** All sets of the most recent earlier day this exercise was trained. */
    @Query(
        """SELECT * FROM SetEntry WHERE exerciseId = :exerciseId AND type != 'warmup' AND date =
           (SELECT MAX(date) FROM SetEntry WHERE exerciseId = :exerciseId AND date < :before)
           ORDER BY setIndex"""
    )
    suspend fun lastTime(exerciseId: String, before: LocalDate): List<SetEntry>

    @Query("SELECT MAX(weightKg) FROM SetEntry WHERE exerciseId = :exerciseId AND date < :before AND type != 'warmup'")
    suspend fun bestWeightBefore(exerciseId: String, before: LocalDate): Double?

    @Query("SELECT MAX(weightKg * (1 + reps / 30.0)) FROM SetEntry WHERE exerciseId = :exerciseId AND date < :before AND type != 'warmup'")
    suspend fun bestE1rmBefore(exerciseId: String, before: LocalDate): Double?
}
