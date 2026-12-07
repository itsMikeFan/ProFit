package io.github.itsmikefan.profit.data

import android.content.Context
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.room.withTransaction
import io.github.itsmikefan.profit.core.About
import io.github.itsmikefan.profit.core.Answers
import io.github.itsmikefan.profit.core.Goal
import io.github.itsmikefan.profit.core.Library
import io.github.itsmikefan.profit.core.Macros
import io.github.itsmikefan.profit.core.PlanDraft
import io.github.itsmikefan.profit.core.Program
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Whether this install still needs the first-run quiz. Decided once, before any seeding:
 * an install that already has a plan or a workout is "existing" and never sees the quiz.
 */
object Onboarding {
    const val PENDING = "pending"
    const val EXISTING = "existing"
    const val DONE = "done"
    private const val FILE = "settings"
    private const val KEY = "onboarding"
    private const val ANSWERS = "onboardingAnswers"
    private var state: MutableState<String?>? = null

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** null until [resolve] has run on the first launch of this version. */
    fun state(context: Context): MutableState<String?> = state ?: mutableStateOf(prefs(context).getString(KEY, null)).also { state = it }

    suspend fun set(context: Context, value: String) = withContext(Dispatchers.Main) {
        prefs(context).edit().putString(KEY, value).apply()
        state(context).value = value
    }

    suspend fun resolve(context: Context, db: ProFitDatabase) {
        if (state(context).value != null) return
        val existing = db.training().planCount() > 0 || db.sessions().sessionCount() > 0
        set(context, if (existing) EXISTING else PENDING)
    }

    fun library(context: Context): Library = Library.parse(context.assets.open("seed/templates.json").bufferedReader().use { it.readText() })

    /** Saves [draft] as the active plan; every other plan stays, inactive, with its history. Returns the plan id. */
    suspend fun savePlan(context: Context, db: ProFitDatabase, draft: PlanDraft, today: LocalDate): String {
        // New installs may tap Save before startup has inserted the built-in exercises.
        SeedLoader.refreshBuiltinExercises(context, db)
        val t = draft.template
        val plan = Plan(
            name = t.name, weeks = t.weeks, startDate = Program.weekStart(today), isActive = true, isBuiltin = false,
            sourcePlanId = "template:${t.key}@${t.version}", warmupNote = t.warmup,
        )
        val days = draft.days.mapIndexed { i, d -> PlanDay(planId = plan.id, name = d.name, position = i, weekday = d.weekday) }
        val planned = draft.days.zip(days).flatMap { (d, day) ->
            d.slots.mapIndexed { j, s ->
                PlannedExercise(
                    dayId = day.id, exerciseId = "builtin:${s.exercise}", position = j, sets = s.sets, repMin = s.repMin, repMax = s.repMax,
                    rirMin = s.rirMin, rirMax = s.rirMax, restMinSec = s.restMinSec, restMaxSec = s.restMaxSec,
                    supersetGroup = s.superset, alternatives = s.alternatives.map { "builtin:$it" }, note = s.note,
                )
            }
        }
        val rules = draft.rules.map { WeekRule(planId = plan.id, weekFrom = it.weekFrom, weekTo = it.weekTo, type = it.type, setFactor = it.setFactor, rirOverride = it.rirOverride, message = it.message) }
        val dao = db.training()
        db.withTransaction {
            dao.insertPlan(plan.copy(isActive = false))
            dao.insertDays(days)
            dao.insertPlannedExercises(planned)
            dao.insertWeekRules(rules)
            dao.setActivePlan(plan.id)
        }
        return plan.id
    }

    /** A new calorie target from today (the old ones stay as history), and today's body weight. */
    suspend fun saveTargets(db: ProFitDatabase, macros: Macros, weightKg: Double?, today: LocalDate) {
        db.food().insertTarget(DailyTarget(effectiveFrom = today, kcal = macros.kcal, protein = macros.protein, carbs = macros.carbs, fat = macros.fat))
        if (weightKg != null) db.body().logWeight(db.body().weightOn(today)?.copy(kg = weightKg, updatedAt = System.currentTimeMillis()) ?: BodyWeight(date = today, kg = weightKg))
    }

    fun answers(context: Context): Answers? = prefs(context).getString(ANSWERS, null)?.let { runCatching { answersFrom(JSONObject(it)) }.getOrNull() }

    fun saveAnswers(context: Context, a: Answers) = prefs(context).edit().putString(ANSWERS, toJson(a).toString()).apply()

    fun toJson(a: Answers): JSONObject = JSONObject()
        .put("goal", a.goal.name).put("days", a.days).put("weekdays", JSONArray(a.weekdays)).put("experience", a.experience)
        .put("equipment", JSONArray(a.equipment.toList())).put("injuries", JSONArray(a.injuries.toList()))
        .put("about", a.about?.let { JSONObject().put("male", it.male).put("age", it.age).put("heightCm", it.heightCm).put("weightKg", it.weightKg).put("activity", it.activity) })

    fun answersFrom(j: JSONObject): Answers {
        fun JSONArray.ints() = List(length()) { getInt(it) }
        fun JSONArray.strings() = List(length()) { getString(it) }
        val about = j.optJSONObject("about")
        return Answers(
            goal = Goal.valueOf(j.getString("goal")), days = j.getInt("days"), weekdays = j.getJSONArray("weekdays").ints(),
            experience = j.getInt("experience"), equipment = j.getJSONArray("equipment").strings().toSet(),
            injuries = j.getJSONArray("injuries").strings().toSet(),
            about = about?.let { About(it.getBoolean("male"), it.getInt("age"), it.getDouble("heightCm"), it.getDouble("weightKg"), it.getInt("activity")) },
        )
    }
}
