package io.github.itsmikefan.profit.data

import androidx.room.Entity
import androidx.room.ForeignKey
import io.github.itsmikefan.profit.core.Program
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.util.UUID

// Ids are strings (UUIDs, or "builtin:<key>" for seed rows) so export/merge works across devices.
// Weights are kg; dates are LocalDate; timestamps are epoch millis.

@Entity
data class Exercise(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val primaryMuscles: List<String>,
    val secondaryMuscles: List<String>,
    val equipment: String,
    val category: String,
    val instructions: List<String>,
    /** Paths inside free-exercise-db (e.g. "Hack_Squat/0.jpg") or absolute file URIs for user photos. */
    val images: List<String>,
    val incrementKg: Double,
    val isUnilateral: Boolean,
    val isBodyweight: Boolean,
    val source: String,
    val datasetId: String?,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
)

/**
 * The plan row whose days are the "any day" workouts (home, full body, the user's own). It is never active and is
 * left out of plan lists, so workouts reuse the plan tables, history and backup without a schema change.
 */
const val WORKOUTS_PLAN_ID = "builtin:workouts"

@Entity
data class Plan(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val weeks: Int,
    val startDate: LocalDate,
    val isActive: Boolean,
    val isBuiltin: Boolean,
    val sourcePlanId: String?,
    val warmupNote: String?,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
)

@Entity(
    foreignKeys = [ForeignKey(entity = Plan::class, parentColumns = ["id"], childColumns = ["planId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("planId")],
)
data class PlanDay(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val planId: String,
    val name: String,
    /** [HIDDEN] for a deleted workout, which stays so past sessions keep its name and targets. */
    val position: Int,
    /** ISO day of week, 1 = Monday; 0 for a workout of [WORKOUTS_PLAN_ID], which has no fixed day. */
    val weekday: Int,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
) {
    companion object { const val HIDDEN = -1 }
}

@Entity(
    foreignKeys = [
        ForeignKey(entity = PlanDay::class, parentColumns = ["id"], childColumns = ["dayId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Exercise::class, parentColumns = ["id"], childColumns = ["exerciseId"]),
    ],
    indices = [Index("dayId"), Index("exerciseId")],
)
data class PlannedExercise(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val dayId: String,
    val exerciseId: String,
    val position: Int,
    val sets: Int,
    val repMin: Int,
    val repMax: Int,
    val rirMin: Int,
    val rirMax: Int,
    val restMinSec: Int,
    val restMaxSec: Int,
    /** Cards with the same group letter on a day are a superset. */
    val supersetGroup: String?,
    /** Exercise ids the user may pick instead ("hack squat or front squat"). */
    val alternatives: List<String>,
    val note: String?,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
)

/** true for barbells, dumbbells and kettlebells, false for machines and cables, null for bodyweight and the rest. */
fun isFreeWeight(equipment: String): Boolean? = when (equipment) {
    "barbell", "dumbbell", "e-z curl bar", "kettlebells" -> true
    "machine", "cable" -> false
    else -> null
}

/**
 * Targets for this slot when [to] is done instead of [from] (JOHNNY asked 2026-12-07). Only a swap between
 * free weights and machines/cables changes them: free weights stop further from failure (RIR 2–3) with 2 fewer reps,
 * machines and cables can go to RIR 0–1 with 2 more. Sets stay, since the muscle still needs the same volume.
 */
fun PlannedExercise.targetsFor(from: Exercise?, to: Exercise): PlannedExercise {
    val wasFree = from?.let { isFreeWeight(it.equipment) } ?: return this
    val free = isFreeWeight(to.equipment) ?: return this
    if (free == wasFree) return this
    return if (free) {
        val lo = (repMin - 2).coerceAtLeast(3)
        copy(repMin = lo, repMax = (repMax - 2).coerceAtLeast(lo), rirMin = maxOf(rirMin, 2), rirMax = maxOf(rirMax, 3))
    } else {
        copy(repMin = repMin + 2, repMax = repMax + 2, rirMin = minOf(rirMin, 0), rirMax = minOf(rirMax, 1))
    }
}

@Entity(
    foreignKeys = [ForeignKey(entity = Plan::class, parentColumns = ["id"], childColumns = ["planId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("planId")],
)
data class WeekRule(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val planId: String,
    val weekFrom: Int,
    val weekTo: Int,
    /** learn, normal, deload, addVolume */
    val type: String,
    val setFactor: Double,
    val rirOverride: String?,
    val message: String?,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
)

/**
 * The rule for program [week], repeating the block after its last week (with 12 weeks, 13 is week 1 again).
 * From the second round on the "learn" weeks act as normal weeks: working weights are already known.
 */
fun List<WeekRule>.forWeek(week: Int): WeekRule? {
    val length = maxOfOrNull { it.weekTo } ?: return null
    val w = Program.blockWeek(week, length)
    return firstOrNull { w in it.weekFrom..it.weekTo }?.takeUnless { week > length && it.type == "learn" }
}

@Entity(indices = [Index(value = ["date", "sequence"], unique = true)])
data class WorkoutSession(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    /** The gym day the session belongs to (see Program.gymDate). */
    val date: LocalDate,
    /** 1 for the first session of a date; a second only when the user taps "New session". */
    val sequence: Int = 1,
    val startedAt: Long = System.currentTimeMillis(),
    val finishedAt: Long? = null,
    val planId: String? = null,
    val dayId: String? = null,
    val weekNumber: Int? = null,
    val notes: String? = null,
    val rating: Int? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
)

@Entity(
    foreignKeys = [
        ForeignKey(entity = WorkoutSession::class, parentColumns = ["id"], childColumns = ["sessionId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Exercise::class, parentColumns = ["id"], childColumns = ["exerciseId"]),
    ],
    indices = [Index("sessionId"), Index("exerciseId")],
)
data class SessionExercise(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val sessionId: String,
    /** The exercise actually done (an alternative replaces the planned one here). */
    val exerciseId: String,
    val position: Int,
    /** Snapshot link to the plan slot this card came from; null for added exercises. */
    val plannedExerciseId: String? = null,
    /** [MachineLoading.PIN] or [MachineLoading.PLATE] picked on this card; null means the default ([MachineLoading.cardDefault]). Schema v2. */
    val loading: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
)

@Entity(
    foreignKeys = [
        ForeignKey(entity = SessionExercise::class, parentColumns = ["id"], childColumns = ["sessionExerciseId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Exercise::class, parentColumns = ["id"], childColumns = ["exerciseId"]),
    ],
    indices = [Index("sessionExerciseId"), Index(value = ["exerciseId", "date"])],
)
data class SetEntry(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val sessionExerciseId: String,
    val exerciseId: String,
    val date: LocalDate,
    val setIndex: Int,
    /** normal, warmup, drop, failure */
    val type: String = "normal",
    val weightKg: Double,
    val reps: Int,
    val rir: Int? = null,
    val restSeconds: Int? = null,
    /** Pin- or plate-loaded for machines (history, suggestions and PRs are per loading); null otherwise. Schema v2. */
    val loading: String? = null,
    val loggedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = loggedAt,
    val updatedAt: Long = loggedAt,
)

// ---- Photos, food, body and reminders (spec 8). Defined in schema v1 so later milestones need no migration.

@Entity(
    foreignKeys = [ForeignKey(entity = Exercise::class, parentColumns = ["id"], childColumns = ["exerciseId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("exerciseId")],
)
data class ExercisePhoto(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val exerciseId: String,
    val uri: String,
    val isPrimary: Boolean,
    val isUser: Boolean,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
)

/** A food with macros per 100 g. Liquids too (with optional density for ml). */
@Entity(indices = [Index("barcode")])
data class Food(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val brand: String? = null,
    val kcal100: Double,
    val protein100: Double,
    val carbs100: Double,
    val fat100: Double,
    val fibre100: Double? = null,
    val sugar100: Double? = null,
    val satFat100: Double? = null,
    val salt100: Double? = null,
    /** g per ml, for foods logged by volume. */
    val densityGPerMl: Double? = null,
    val barcode: String? = null,
    /** builtin, user, off (Open Food Facts) */
    val source: String,
    val isFavourite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
)

@Fts4(contentEntity = Food::class)
@Entity
data class FoodFts(val name: String, val brand: String?)

@Entity(
    foreignKeys = [ForeignKey(entity = Food::class, parentColumns = ["id"], childColumns = ["foodId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("foodId")],
)
data class FoodUnit(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val foodId: String,
    /** "1 egg", "1 tsp" */
    val label: String,
    val grams: Double,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
)

@Entity
data class Recipe(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val servings: Double,
    /** Weighed finished pot, so portions can be logged by grams. */
    val cookedWeightG: Double? = null,
    val cuisine: String? = null,
    val steps: List<String> = emptyList(),
    val flavourTips: List<String> = emptyList(),
    val prepMinutes: Int? = null,
    val photoUri: String? = null,
    val notes: String? = null,
    val source: String = "user",
    val isFavourite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
)

/** Exactly one of [foodId] / [subRecipeId] is set. */
@Entity(
    foreignKeys = [
        ForeignKey(entity = Recipe::class, parentColumns = ["id"], childColumns = ["recipeId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Food::class, parentColumns = ["id"], childColumns = ["foodId"]),
        ForeignKey(entity = Recipe::class, parentColumns = ["id"], childColumns = ["subRecipeId"]),
    ],
    indices = [Index("recipeId"), Index("foodId"), Index("subRecipeId")],
)
data class RecipeIngredient(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val recipeId: String,
    val foodId: String? = null,
    val subRecipeId: String? = null,
    val grams: Double,
    val position: Int,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
)

@Entity
data class Meal(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val slotHint: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
)

/** Exactly one of [foodId] / [recipeId] is set. [unit] is "g", "serving" or a FoodUnit label. */
@Entity(
    foreignKeys = [
        ForeignKey(entity = Meal::class, parentColumns = ["id"], childColumns = ["mealId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Food::class, parentColumns = ["id"], childColumns = ["foodId"]),
        ForeignKey(entity = Recipe::class, parentColumns = ["id"], childColumns = ["recipeId"]),
    ],
    indices = [Index("mealId"), Index("foodId"), Index("recipeId")],
)
data class MealItem(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val mealId: String,
    val foodId: String? = null,
    val recipeId: String? = null,
    val amount: Double,
    val unit: String,
    val position: Int,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
)

/**
 * What was eaten. Macros are a snapshot at log time, so editing a food later does not change past days.
 * Food/recipe links are kept without foreign keys so deleting a food never deletes history.
 */
@Entity(indices = [Index("date"), Index("foodId"), Index("recipeId")])
data class FoodLogEntry(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val date: LocalDate,
    /** breakfast, lunch, preworkout, dinner, snack */
    val slot: String,
    val foodId: String? = null,
    val recipeId: String? = null,
    val label: String,
    val grams: Double? = null,
    val servings: Double? = null,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val loggedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = loggedAt,
    val updatedAt: Long = loggedAt,
)

/** History of target changes; the row with the latest effectiveFrom on or before a date applies. */
@Entity(indices = [Index("effectiveFrom")])
data class DailyTarget(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val effectiveFrom: LocalDate,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    /** all, training, rest */
    val dayType: String = "all",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
)

@Entity(indices = [Index(value = ["date"], unique = true)])
data class BodyWeight(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val date: LocalDate,
    val kg: Double,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
)

@Entity(indices = [Index("date")])
data class BodyMeasure(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val date: LocalDate,
    val waistCm: Double? = null,
    val photoUri: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
)

@Entity
data class Reminder(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    /** workout, creatine, weight, food, checkin, custom */
    val type: String,
    val title: String,
    val text: String,
    /** Minutes after midnight. */
    val minuteOfDay: Int,
    /** ISO days of week, 1 = Monday. */
    val daysOfWeek: List<Int>,
    val enabled: Boolean,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
)
