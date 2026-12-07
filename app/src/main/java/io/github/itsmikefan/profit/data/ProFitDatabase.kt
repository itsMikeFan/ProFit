package io.github.itsmikefan.profit.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        Exercise::class, Plan::class, PlanDay::class, PlannedExercise::class, WeekRule::class,
        WorkoutSession::class, SessionExercise::class, SetEntry::class, ExercisePhoto::class,
        Food::class, FoodFts::class, FoodUnit::class, Recipe::class, RecipeIngredient::class, Meal::class, MealItem::class,
        FoodLogEntry::class, DailyTarget::class, BodyWeight::class, BodyMeasure::class, Reminder::class,
    ],
    version = 2,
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
            Room.databaseBuilder(context, ProFitDatabase::class.java, "profit.db").addMigrations(MIGRATION_1_2).build()

        /** Pin/plate loading per set and per card. Old sets get theirs from SeedLoader.mergeLoadingVariants. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE SetEntry ADD COLUMN loading TEXT")
                db.execSQL("ALTER TABLE SessionExercise ADD COLUMN loading TEXT")
            }
        }
    }
}
