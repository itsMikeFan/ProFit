package io.github.itsmikefan.profit.data

import android.content.Context
import androidx.room.withTransaction
import io.github.itsmikefan.profit.core.Program
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Loads assets/seed/program.json (built by tools/make_seed.py) into an empty database. */
object SeedLoader {
    /**
     * Brings built-in exercise text and photos up to date with the bundled seed on existing installs.
     * Only content fields change, so ids, history and user settings like the increment stay as they are.
     * Exercises added to the seed since the last version are inserted.
     */
    suspend fun refreshBuiltinExercises(context: Context, db: ProFitDatabase) {
        val dao = db.training()
        val seed = exercises(JSONObject(context.assets.open("seed/program.json").bufferedReader().use { it.readText() })).associateBy { it.id }
        val changed = dao.builtinExercises().mapNotNull { old ->
            val new = seed[old.id] ?: return@mapNotNull null
            old.copy(
                primaryMuscles = new.primaryMuscles, secondaryMuscles = new.secondaryMuscles, equipment = new.equipment,
                instructions = new.instructions, images = new.images, updatedAt = System.currentTimeMillis(),
            ).takeIf { it.instructions != old.instructions || it.images != old.images || it.primaryMuscles != old.primaryMuscles }
        }
        if (changed.isNotEmpty()) dao.updateExercises(changed)
        dao.insertExercisesIfMissing(seed.values.toList())
    }

    private fun exercises(root: JSONObject): List<Exercise> = root.getJSONArray("exercises").objects().map { e ->
        Exercise(
            id = builtinId(e.getString("key")),
            name = e.getString("name"),
            primaryMuscles = e.getJSONArray("primaryMuscles").strings(),
            secondaryMuscles = e.getJSONArray("secondaryMuscles").strings(),
            equipment = e.getString("equipment"),
            category = e.getString("category"),
            instructions = e.getJSONArray("instructions").strings(),
            images = e.getJSONArray("images").strings(),
            incrementKg = e.getDouble("incrementKg"),
            isUnilateral = e.getBoolean("isUnilateral"),
            isBodyweight = e.getBoolean("isBodyweight"),
            source = "builtin",
            datasetId = e.optStringOrNull("datasetId"),
        )
    }

    suspend fun seedIfEmpty(context: Context, db: ProFitDatabase, today: LocalDate) {
        val dao = db.training()
        if (dao.planCount() > 0) return
        val root = JSONObject(context.assets.open("seed/program.json").bufferedReader().use { it.readText() })

        val exercises = exercises(root)

        val p = root.getJSONObject("plan")
        val plan = Plan(
            id = builtinId(p.getString("key")),
            name = p.getString("name"),
            weeks = p.getInt("weeks"),
            startDate = Program.weekStart(today),
            isActive = true,
            isBuiltin = true,
            sourcePlanId = null,
            warmupNote = p.optStringOrNull("warmup"),
        )
        val days = mutableListOf<PlanDay>()
        val planned = mutableListOf<PlannedExercise>()
        p.getJSONArray("days").objects().forEachIndexed { i, d ->
            val day = PlanDay(id = "${plan.id}:day$i", planId = plan.id, name = d.getString("name"), position = i, weekday = d.getInt("weekday"))
            days += day
            d.getJSONArray("exercises").objects().forEachIndexed { j, x ->
                planned += PlannedExercise(
                    id = "${day.id}:$j",
                    dayId = day.id,
                    exerciseId = builtinId(x.getString("exercise")),
                    position = j,
                    sets = x.getInt("sets"),
                    repMin = x.getInt("repMin"),
                    repMax = x.getInt("repMax"),
                    rirMin = x.getInt("rirMin"),
                    rirMax = x.getInt("rirMax"),
                    restMinSec = x.getInt("restMinSec"),
                    restMaxSec = x.getInt("restMaxSec"),
                    supersetGroup = x.optStringOrNull("superset"),
                    alternatives = x.getJSONArray("alternatives").strings().map(::builtinId),
                    note = x.optStringOrNull("note"),
                )
            }
        }
        val rules = p.getJSONArray("weekRules").objects().mapIndexed { i, r ->
            WeekRule(
                id = "${plan.id}:rule$i",
                planId = plan.id,
                weekFrom = r.getInt("weekFrom"),
                weekTo = r.getInt("weekTo"),
                type = r.getString("type"),
                setFactor = r.getDouble("setFactor"),
                rirOverride = r.optStringOrNull("rirOverride"),
                message = r.optStringOrNull("message"),
            )
        }

        db.withTransaction {
            dao.insertExercises(exercises)
            dao.insertPlan(plan)
            dao.insertDays(days)
            dao.insertPlannedExercises(planned)
            dao.insertWeekRules(rules)
        }
    }

    /** Starter foods and the default daily target (assets/seed/foods.json). */
    suspend fun seedFoodIfEmpty(context: Context, db: ProFitDatabase) {
        val dao = db.food()
        if (dao.foodCount() > 0 || dao.targetCount() > 0) return
        val root = JSONObject(context.assets.open("seed/foods.json").bufferedReader().use { it.readText() })
        val foods = mutableListOf<Food>()
        val units = mutableListOf<FoodUnit>()
        root.getJSONArray("foods").objects().forEach { f ->
            val id = builtinId(f.getString("key"))
            foods += Food(
                id = id,
                name = f.getString("name"),
                kcal100 = f.getDouble("kcal"),
                protein100 = f.getDouble("protein"),
                carbs100 = f.getDouble("carbs"),
                fat100 = f.getDouble("fat"),
                source = "builtin",
            )
            f.getJSONArray("units").objects().forEachIndexed { i, u ->
                units += FoodUnit(id = "$id:unit$i", foodId = id, label = u.getString("label"), grams = u.getDouble("grams"))
            }
        }
        val t = root.getJSONObject("target")
        db.withTransaction {
            dao.insertFoods(foods)
            dao.insertUnits(units)
            dao.insertTarget(
                DailyTarget(
                    effectiveFrom = LocalDate.of(2000, 1, 1),
                    kcal = t.getDouble("kcal"),
                    protein = t.getDouble("protein"),
                    carbs = t.getDouble("carbs"),
                    fat = t.getDouble("fat"),
                )
            )
        }
    }

    /** Seeded recipes from the research doc, plus any foods they need that an older seed lacks. */
    suspend fun seedRecipesIfEmpty(context: Context, db: ProFitDatabase) {
        val dao = db.food()
        if (dao.recipeCount() > 0) return
        val root = JSONObject(context.assets.open("seed/foods.json").bufferedReader().use { it.readText() })
        val foods = root.getJSONArray("foods").objects()
        val recipes = mutableListOf<Recipe>()
        val ingredients = mutableListOf<RecipeIngredient>()
        root.getJSONArray("recipes").objects().forEach { r ->
            val id = builtinId(r.getString("key"))
            recipes += Recipe(
                id = id,
                name = r.getString("name"),
                servings = r.getDouble("servings"),
                cuisine = r.optStringOrNull("cuisine"),
                steps = r.getJSONArray("steps").strings(),
                flavourTips = r.getJSONArray("tips").strings(),
                source = "builtin",
            )
            r.getJSONArray("ingredients").objects().forEachIndexed { i, ing ->
                ingredients += RecipeIngredient(id = "$id:$i", recipeId = id, foodId = builtinId(ing.getString("food")), grams = ing.getDouble("grams"), position = i)
            }
        }
        db.withTransaction {
            dao.insertFoodsIfMissing(foods.map { f ->
                Food(
                    id = builtinId(f.getString("key")), name = f.getString("name"),
                    kcal100 = f.getDouble("kcal"), protein100 = f.getDouble("protein"),
                    carbs100 = f.getDouble("carbs"), fat100 = f.getDouble("fat"), source = "builtin",
                )
            })
            dao.insertUnitsIfMissing(foods.flatMap { f ->
                val fid = builtinId(f.getString("key"))
                f.getJSONArray("units").objects().mapIndexed { i, u -> FoodUnit(id = "$fid:unit$i", foodId = fid, label = u.getString("label"), grams = u.getDouble("grams")) }
            })
            dao.insertRecipes(recipes)
            dao.insertIngredients(ingredients)
        }
    }

    private fun builtinId(key: String) = "builtin:$key"
    private fun JSONArray.objects() = List(length()) { getJSONObject(it) }
    private fun JSONArray.strings() = List(length()) { getString(it) }
    private fun JSONObject.optStringOrNull(name: String): String? = if (isNull(name)) null else getString(name)
}
