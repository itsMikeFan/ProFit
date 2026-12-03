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

data class MealWithItems(
    @Embedded val meal: Meal,
    @Relation(parentColumn = "id", entityColumn = "mealId") val items: List<MealItem>,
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

    @Query("SELECT * FROM Food WHERE barcode = :code LIMIT 1")
    suspend fun byBarcode(code: String): Food?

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

    // ---- Recipes and meals

    @Query("SELECT COUNT(*) FROM Recipe")
    suspend fun recipeCount(): Int

    @Query("SELECT * FROM Recipe ORDER BY name")
    fun recipes(): Flow<List<Recipe>>

    @Query("SELECT * FROM RecipeIngredient ORDER BY recipeId, position")
    fun allIngredients(): Flow<List<RecipeIngredient>>

    @Query("SELECT * FROM Recipe WHERE id = :id")
    suspend fun recipe(id: String): Recipe?

    @Query("SELECT * FROM RecipeIngredient WHERE recipeId = :recipeId ORDER BY position")
    suspend fun ingredients(recipeId: String): List<RecipeIngredient>

    @Upsert
    suspend fun upsertRecipe(recipe: Recipe)

    @Delete
    suspend fun deleteRecipe(recipe: Recipe)

    @Query("DELETE FROM RecipeIngredient WHERE recipeId = :recipeId")
    suspend fun deleteIngredients(recipeId: String)

    @Insert
    suspend fun insertIngredients(items: List<RecipeIngredient>)

    @Insert(onConflict = androidx.room.OnConflictStrategy.IGNORE)
    suspend fun insertFoodsIfMissing(items: List<Food>)

    @Insert(onConflict = androidx.room.OnConflictStrategy.IGNORE)
    suspend fun insertUnitsIfMissing(items: List<FoodUnit>)

    @Insert
    suspend fun insertRecipes(items: List<Recipe>)

    @androidx.room.Transaction
    @Query("SELECT * FROM Meal ORDER BY name")
    fun meals(): Flow<List<MealWithItems>>

    @Insert
    suspend fun insertMeal(meal: Meal)

    @Insert
    suspend fun insertMealItems(items: List<MealItem>)

    @Delete
    suspend fun deleteMeal(meal: Meal)

    @Query("SELECT * FROM Food WHERE id IN (:ids)")
    suspend fun foodsByIds(ids: List<String>): List<Food>
}
