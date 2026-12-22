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
                name = new.name, primaryMuscles = new.primaryMuscles, secondaryMuscles = new.secondaryMuscles, equipment = new.equipment,
                instructions = new.instructions, images = new.images, updatedAt = System.currentTimeMillis(),
            ).takeIf { it.name != old.name || it.instructions != old.instructions || it.images != old.images || it.primaryMuscles != old.primaryMuscles }
        }
        if (changed.isNotEmpty()) dao.updateExercises(changed)
        dao.insertExercisesIfMissing(seed.values.toList())
    }

    /**
     * Runs on every start, changes nothing once done, deletes no sets. Moves everything logged on the old separate
     * plate-loaded copies onto their machine as plate-loaded, then gives older machine sets with no loading the
     * machine's default (pin unless [MachineLoading.PLATE_FIRST]). Also fixes copies a pre-v2 backup import brings back.
     */
    fun mergeLoadingVariants(db: ProFitDatabase) = db.runInTransaction {
        val sql = db.openHelper.writableDatabase
        MachineLoading.MERGED.forEach { (from, to) ->
            if (sql.query("SELECT 1 FROM Exercise WHERE id = ?", arrayOf(to)).use { !it.moveToFirst() }) return@forEach
            val args = arrayOf(to, from)
            sql.execSQL("UPDATE SetEntry SET exerciseId = ?, loading = 'plate' WHERE exerciseId = ?", args)
            sql.execSQL("UPDATE SessionExercise SET exerciseId = ?, loading = 'plate' WHERE exerciseId = ?", args)
            sql.execSQL("UPDATE PlannedExercise SET exerciseId = ? WHERE exerciseId = ?", args)
            sql.execSQL("UPDATE ExercisePhoto SET exerciseId = ? WHERE exerciseId = ?", args)
            sql.execSQL("DELETE FROM Exercise WHERE id = ?", arrayOf(from))
        }
        val conv = Converters()
        val fixes = mutableListOf<Array<Any>>()
        sql.query("SELECT id, exerciseId, alternatives FROM PlannedExercise").use { c ->
            while (c.moveToNext()) {
                val alts = conv.toList(c.getString(2))
                val fixed = mergedAlternatives(alts, c.getString(1))
                if (fixed != alts) fixes += arrayOf(conv.fromList(fixed), c.getString(0))
            }
        }
        fixes.forEach { sql.execSQL("UPDATE PlannedExercise SET alternatives = ? WHERE id = ?", it) }
        val plate = MachineLoading.PLATE_FIRST.joinToString { "'$it'" }
        sql.execSQL(
            """UPDATE SetEntry SET loading = CASE WHEN exerciseId IN ($plate) THEN 'plate' ELSE 'pin' END
               WHERE loading IS NULL AND exerciseId IN
                 (SELECT id FROM Exercise WHERE equipment = 'machine' AND isBodyweight = 0 AND id NOT LIKE 'builtin:smith_%')"""
        )
    }

    internal fun mergedAlternatives(alts: List<String>, exerciseId: String) = alts.map { MachineLoading.MERGED[it] ?: it }.distinct() - exerciseId

    /**
     * Puts exercises a newer seed picked for the built-in plan ("replaces" in program.json) into existing installs.
     * Only slots still as seeded change; a slot the user swapped has a newer updatedAt and stays theirs.
     * The old exercise becomes an alternative, so the swap button brings it back.
     */
    suspend fun upgradeBuiltinPlan(context: Context, db: ProFitDatabase) {
        val root = JSONObject(context.assets.open("seed/program.json").bufferedReader().use { it.readText() })
        val dao = db.training()
        val upgrades = planUpgrades(root)
        val changed = upgradePlanned(dao.plannedExercises(upgrades.map { it.plannedId }), upgrades, System.currentTimeMillis())
        changed.forEach { dao.updatePlannedExercise(it) }
    }

    data class SlotUpgrade(val plannedId: String, val from: String, val to: String, val alternatives: List<String>, val note: String?)

    internal fun planUpgrades(root: JSONObject): List<SlotUpgrade> {
        val p = root.getJSONObject("plan")
        val planId = builtinId(p.getString("key"))
        return p.getJSONArray("days").objects().flatMapIndexed { i, d ->
            d.getJSONArray("exercises").objects().mapIndexedNotNull { j, x ->
                if (!x.has("replaces")) return@mapIndexedNotNull null
                SlotUpgrade(
                    plannedId = "$planId:day$i:$j",
                    from = builtinId(x.getString("replaces")),
                    to = builtinId(x.getString("exercise")),
                    alternatives = x.getJSONArray("alternatives").strings().map(::builtinId),
                    note = x.optStringOrNull("note"),
                )
            }
        }
    }

    internal fun upgradePlanned(rows: List<PlannedExercise>, upgrades: List<SlotUpgrade>, now: Long): List<PlannedExercise> {
        val byId = upgrades.associateBy { it.plannedId }
        return rows.mapNotNull { row ->
            val u = byId[row.id] ?: return@mapNotNull null
            if (row.exerciseId != u.from || row.updatedAt != row.createdAt) return@mapNotNull null
            row.copy(
                exerciseId = u.to,
                alternatives = (u.alternatives + row.alternatives + u.from).distinct() - u.to,
                note = u.note,
                updatedAt = now,
            )
        }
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

    /**
     * The built-in Upper/Lower plan, for a fresh install whose owner picks it on the welcome screen.
     * Existing installs already have it; startup never calls this (see Onboarding).
     */
    suspend fun seedBuiltinPlan(context: Context, db: ProFitDatabase, today: LocalDate) {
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
            planned += plannedExercises(day.id, d)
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
            dao.insertExercisesIfMissing(exercises)
            dao.insertPlan(plan)
            dao.insertDays(days)
            dao.insertPlannedExercises(planned)
            dao.insertWeekRules(rules)
        }
    }

    /** The ready-made home and full body workouts, once. After that they are the user's to edit or delete. */
    suspend fun seedWorkouts(context: Context, db: ProFitDatabase) {
        val dao = db.training()
        if (dao.workoutsSeeded() > 0) return
        val (days, slots) = workouts(JSONObject(context.assets.open("seed/program.json").bufferedReader().use { it.readText() }))
        db.withTransaction {
            dao.insertPlan(
                Plan(
                    id = WORKOUTS_PLAN_ID, name = "Workouts", weeks = 0, startDate = LocalDate.of(2000, 1, 1),
                    isActive = false, isBuiltin = true, sourcePlanId = null, warmupNote = null,
                )
            )
            dao.insertDays(days)
            dao.insertPlannedExercises(slots)
        }
    }

    internal fun workouts(root: JSONObject): Pair<List<PlanDay>, List<PlannedExercise>> {
        val seed = root.getJSONArray("workouts").objects()
        val days = seed.mapIndexed { i, w ->
            PlanDay(id = "$WORKOUTS_PLAN_ID:${w.getString("key")}", planId = WORKOUTS_PLAN_ID, name = w.getString("name"), position = i, weekday = 0)
        }
        return days to seed.zip(days).flatMap { (w, day) -> plannedExercises(day.id, w) }
    }

    private fun plannedExercises(dayId: String, day: JSONObject): List<PlannedExercise> =
        day.getJSONArray("exercises").objects().mapIndexed { j, x ->
            PlannedExercise(
                id = "$dayId:$j",
                dayId = dayId,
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
