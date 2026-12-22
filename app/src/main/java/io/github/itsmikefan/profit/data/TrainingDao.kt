package io.github.itsmikefan.profit.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

data class PlannedExerciseWithExercise(
    @Embedded val planned: PlannedExercise,
    @Relation(parentColumn = "exerciseId", entityColumn = "id") val exercise: Exercise,
)

data class DayWithExercises(
    @Embedded val day: PlanDay,
    @Relation(entity = PlannedExercise::class, parentColumn = "id", entityColumn = "dayId")
    val exercises: List<PlannedExerciseWithExercise>,
)

@Dao
interface TrainingDao {
    /** Training plans only; [WORKOUTS_PLAN_ID] is not one. */
    @Query("SELECT COUNT(*) FROM `Plan` WHERE id != '$WORKOUTS_PLAN_ID'")
    suspend fun planCount(): Int

    @Query("SELECT * FROM `Plan` WHERE id != '$WORKOUTS_PLAN_ID' ORDER BY createdAt DESC")
    fun plans(): Flow<List<Plan>>

    @Query("SELECT COUNT(*) FROM `Plan` WHERE id = '$WORKOUTS_PLAN_ID'")
    suspend fun workoutsSeeded(): Int

    @Upsert
    suspend fun upsertDay(day: PlanDay)

    @Upsert
    suspend fun upsertPlannedExercises(items: List<PlannedExercise>)

    @Query("DELETE FROM PlannedExercise WHERE dayId = :dayId AND id NOT IN (:keep)")
    suspend fun deletePlannedExcept(dayId: String, keep: List<String>)

    @Query("UPDATE PlanDay SET position = ${PlanDay.HIDDEN}, updatedAt = :now WHERE id = :id")
    suspend fun hideDay(id: String, now: Long)

    /** Makes [id] the only active plan. */
    @Query("UPDATE `Plan` SET isActive = (id = :id)")
    suspend fun setActivePlan(id: String)

    @Query("SELECT * FROM `Plan` WHERE isActive = 1 LIMIT 1")
    fun activePlan(): Flow<Plan?>

    @Transaction
    @Query("SELECT * FROM PlanDay WHERE planId = :planId ORDER BY position")
    fun days(planId: String): Flow<List<DayWithExercises>>

    @Query("SELECT * FROM WeekRule WHERE planId = :planId ORDER BY weekFrom")
    fun weekRules(planId: String): Flow<List<WeekRule>>

    @Query("SELECT * FROM Exercise ORDER BY name")
    fun exercises(): Flow<List<Exercise>>

    @Update
    suspend fun updatePlannedExercise(item: PlannedExercise)

    @Query("SELECT * FROM PlannedExercise WHERE id IN (:ids)")
    suspend fun plannedExercises(ids: List<String>): List<PlannedExercise>

    @Query("SELECT * FROM Exercise WHERE id = :id")
    fun exercise(id: String): Flow<Exercise?>

    /** New built-ins from an updated seed, or a user-made exercise; existing rows are left alone. */
    @Insert(onConflict = androidx.room.OnConflictStrategy.IGNORE)
    suspend fun insertExercisesIfMissing(items: List<Exercise>)

    @Query("SELECT * FROM Exercise WHERE source = 'builtin'")
    suspend fun builtinExercises(): List<Exercise>

    @Update
    suspend fun updateExercises(items: List<Exercise>)

    @Insert
    suspend fun insertPlan(plan: Plan)

    @Insert
    suspend fun insertDays(items: List<PlanDay>)

    @Insert
    suspend fun insertPlannedExercises(items: List<PlannedExercise>)

    @Insert
    suspend fun insertWeekRules(items: List<WeekRule>)
}
