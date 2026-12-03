package io.github.itsmikefan.profit.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        Exercise::class, Plan::class, PlanDay::class, PlannedExercise::class, WeekRule::class,
        WorkoutSession::class, SessionExercise::class, SetEntry::class, ExercisePhoto::class,
        Food::class, FoodFts::class, FoodUnit::class, Recipe::class, RecipeIngredient::class, Meal::class, MealItem::class,
        FoodLogEntry::class, DailyTarget::class, BodyWeight::class, BodyMeasure::class, Reminder::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class ProFitDatabase : RoomDatabase() {
    abstract fun training(): TrainingDao
    abstract fun sessions(): SessionDao
    abstract fun food(): FoodDao
    abstract fun body(): BodyDao

    companion object {
        // Never use destructive migration: every schema change ships a tested migration.
        fun create(context: Context): ProFitDatabase =
            Room.databaseBuilder(context, ProFitDatabase::class.java, "profit.db").build()
    }
}
