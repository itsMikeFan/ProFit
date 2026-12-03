package io.github.itsmikefan.profit.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

data class FoodWithUnits(
    @Embedded val food: Food,
    @Relation(parentColumn = "id", entityColumn = "foodId") val units: List<FoodUnit>,
)

@Dao
interface FoodDao {
    @Query("SELECT COUNT(*) FROM Food")
    suspend fun foodCount(): Int

    @Query("SELECT COUNT(*) FROM DailyTarget")
    suspend fun targetCount(): Int

    @Query("SELECT * FROM Food ORDER BY name")
    fun foods(): Flow<List<Food>>

    @Query("SELECT * FROM Food WHERE isFavourite = 1 ORDER BY name")
    fun favourites(): Flow<List<Food>>

    /** Last 30 distinct foods logged, newest first. */
    @Query(
        """SELECT f.* FROM Food f JOIN
           (SELECT foodId, MAX(loggedAt) AS t FROM FoodLogEntry WHERE foodId IS NOT NULL GROUP BY foodId) r
           ON r.foodId = f.id ORDER BY r.t DESC LIMIT 30"""
    )
    fun recent(): Flow<List<Food>>

    @Query("SELECT Food.* FROM Food JOIN FoodFts ON Food.rowid = FoodFts.rowid WHERE FoodFts MATCH :query ORDER BY Food.name LIMIT 50")
    fun search(query: String): Flow<List<Food>>

    @androidx.room.Transaction
    @Query("SELECT * FROM Food WHERE id = :id")
    suspend fun foodWithUnits(id: String): FoodWithUnits?

    @Upsert
    suspend fun upsertFood(food: Food)

    @Delete
    suspend fun deleteFood(food: Food)

    @Insert
    suspend fun insertFoods(items: List<Food>)

    @Insert
    suspend fun insertUnits(items: List<FoodUnit>)

    @Query("DELETE FROM FoodUnit WHERE foodId = :foodId")
    suspend fun deleteUnits(foodId: String)

    @Query("SELECT * FROM FoodLogEntry WHERE date = :date ORDER BY loggedAt")
    fun log(date: LocalDate): Flow<List<FoodLogEntry>>

    @Query("SELECT * FROM FoodLogEntry WHERE date = :date ORDER BY loggedAt")
    suspend fun logNow(date: LocalDate): List<FoodLogEntry>

    @Query("SELECT * FROM FoodLogEntry WHERE date BETWEEN :from AND :to")
    fun logBetween(from: LocalDate, to: LocalDate): Flow<List<FoodLogEntry>>

    @Insert
    suspend fun insertEntries(items: List<FoodLogEntry>)

    @Update
    suspend fun updateEntry(entry: FoodLogEntry)

    @Delete
    suspend fun deleteEntry(entry: FoodLogEntry)

    /** The target in force on [date]. */
    @Query("SELECT * FROM DailyTarget WHERE effectiveFrom <= :date AND dayType = 'all' ORDER BY effectiveFrom DESC, createdAt DESC LIMIT 1")
    fun targetOn(date: LocalDate): Flow<DailyTarget?>

    @Insert
    suspend fun insertTarget(target: DailyTarget)
}
