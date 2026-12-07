package io.github.itsmikefan.profit.core

import kotlin.math.max
import kotlin.math.roundToInt

enum class Goal { Muscle, FatLoss, Strength, Fitness }

/** Body stats for calorie targets. [activity]: 0 mostly sitting, 1 on my feet a lot, 2 physical job. */
data class About(val male: Boolean, val age: Int, val heightCm: Double, val weightKg: Double, val activity: Int)

/** The onboarding quiz. [experience]: 0 under 6 months, 1 six months to 2 years, 2 over 2 years. */
data class Answers(
    val goal: Goal = Goal.Muscle,
    val days: Int = 3,
    /** ISO weekdays, 1 = Monday. */
    val weekdays: List<Int> = Quiz.defaultWeekdays(3),
    val experience: Int = 0,
    val equipment: Set<String> = Quiz.FULL_GYM,
    val injuries: Set<String> = emptySet(),
    val about: About? = null,
)

object Quiz {
    val FULL_GYM = setOf("barbell", "rack", "bench", "dumbbells", "ez_bar", "cable", "machines", "smith", "pullup_bar", "dip_station", "kettlebell")
    val HOME_GYM = setOf("barbell", "rack", "bench", "dumbbells", "ez_bar", "pullup_bar")
    val DUMBBELLS = setOf("dumbbells", "bench")
    val INJURIES = listOf("shoulder", "elbow", "wrist", "lower_back", "knee", "hip")

    fun defaultWeekdays(days: Int): List<Int> = when (days) {
        2 -> listOf(1, 4)
        3 -> listOf(1, 3, 5)
        4 -> listOf(1, 2, 4, 5)
        5 -> listOf(1, 2, 3, 5, 6)
        else -> (1..days.coerceIn(1, 7)).toList()
    }

    fun level(experience: Int) = if (experience == 0) "beginner" else "intermediate"

    /** Beginners train at most 4 days; extra days can be cardio or rest. */
    fun trainingDays(days: Int, experience: Int) = if (experience == 0) days.coerceIn(2, 4) else days.coerceIn(2, 6)

    fun templateKey(days: Int, experience: Int): String = when (trainingDays(days, experience)) {
        2 -> "fb2"
        3 -> if (experience == 0) "fb3_b" else "fb3_i"
        4 -> if (experience == 0) "ul4_b" else "ul4_i"
        5 -> "ulppl5"
        else -> "ppl6"
    }
}

data class DraftSlot(
    /** Exercise key, without "builtin:". */
    val exercise: String,
    val pattern: String,
    val sets: Int,
    val repMin: Int,
    val repMax: Int,
    val rirMin: Int,
    val rirMax: Int,
    val restMinSec: Int,
    val restMaxSec: Int,
    val superset: String?,
    val note: String?,
    val alternatives: List<String>,
)

data class DraftDay(val name: String, val weekday: Int, val slots: List<DraftSlot>)
data class LeftOut(val day: String, val pattern: String)

data class PlanDraft(
    val template: Template,
    val days: List<DraftDay>,
    val rules: List<RuleDraft>,
    val leftOut: List<LeftOut>,
    /** Hard sets per muscle per week (secondary muscles count half). */
    val weeklySets: Map<String, Double>,
)

/** Turns a template and the quiz answers into a plan. Pure, so every rule is unit-tested. */
object PlanBuilder {
    fun build(lib: Library, a: Answers): PlanDraft {
        val template = lib.template(Quiz.templateKey(a.days, a.experience))
        require(a.weekdays.size == template.days.size) { "${template.key} needs ${template.days.size} weekdays, got ${a.weekdays.size}" }
        val level = Quiz.level(a.experience)
        val leftOut = mutableListOf<LeftOut>()
        val weekdays = a.weekdays.sorted()

        val days = template.days.mapIndexed { i, day ->
            val used = mutableSetOf<String>()
            val slots = day.slots.mapNotNull { slot ->
                fun allowed(key: String): Boolean {
                    val tag = lib.tags[key] ?: return false
                    return a.equipment.containsAll(tag.needs) && tag.avoidIf.none { it in a.injuries } && !(level == "beginner" && tag.technical)
                }
                fun ok(key: String) = key !in used && allowed(key)
                fun eligible(pattern: String, prefer: String?) =
                    (listOfNotNull(prefer) + lib.patterns.getValue(pattern).candidates).distinct().filter(::ok)

                var pattern = slot.pattern
                var picks = eligible(pattern, slot.prefer)
                if (picks.isEmpty()) lib.patterns.getValue(pattern).fallback?.let { fb -> pattern = fb; picks = eligible(fb, null) }
                if (picks.isEmpty()) { leftOut += LeftOut(day.name, slot.pattern); return@mapNotNull null }
                val pick = picks.first()
                used += pick
                val alternatives = if (pick == slot.prefer && slot.alts != null) slot.alts.filter { it != pick && allowed(it) } else picks.drop(1).take(2)
                draftSlot(lib, slot, pattern, pick, alternatives, level, a.goal)
            }
            DraftDay(day.name, weekdays[i], slots)
        }

        val rules = lib.blocks.getValue(template.weeks).map {
            // Add-volume prompts are for people with 2+ years of training; others keep training normally.
            if (it.type == "addVolume" && a.experience < 2) it.copy(type = "normal", message = null) else it
        }
        return PlanDraft(template, days, rules, leftOut, weeklySets(lib, days.flatMap { it.slots }.map { it.pattern to it.sets }))
    }

    private fun draftSlot(lib: Library, slot: Slot, pattern: String, pick: String, alternatives: List<String>, level: String, goal: Goal): DraftSlot {
        val role = lib.roles.getValue(slot.role)
        val dose = if (level == "beginner") role.beginner else role.intermediate
        var s = DraftSlot(
            exercise = pick, pattern = pattern, sets = slot.sets,
            repMin = slot.reps?.first ?: dose.repMin, repMax = slot.reps?.last ?: dose.repMax,
            rirMin = slot.rir?.first ?: dose.rirMin, rirMax = slot.rir?.last ?: dose.rirMax,
            restMinSec = slot.rest?.first ?: role.restMin, restMaxSec = slot.rest?.last ?: role.restMax,
            superset = slot.superset, note = slot.note, alternatives = alternatives,
        )
        when (goal) {
            Goal.Strength -> if (slot.role == "main") {
                s = if (level == "beginner") s.copy(repMin = 6, repMax = 8) else s.copy(repMin = 4, repMax = 6)
                s = s.copy(rirMin = 2, rirMax = 2, restMinSec = 180, restMaxSec = 240)
            }
            Goal.Fitness -> if (slot.role == "isolation" || slot.role == "small") {
                s = s.copy(sets = max(2, s.sets - 1), restMinSec = 60, restMaxSec = 90)
            }
            Goal.Muscle, Goal.FatLoss -> Unit
        }
        return s
    }

    /** Weekly hard sets per muscle from (pattern, sets) pairs, using each pattern's muscle map. */
    fun weeklySets(lib: Library, slots: List<Pair<String, Int>>): Map<String, Double> {
        val out = mutableMapOf<String, Double>()
        slots.forEach { (pattern, sets) ->
            lib.patterns.getValue(pattern).muscles.forEach { (m, credit) -> out[m] = (out[m] ?: 0.0) + sets * credit }
        }
        return out
    }

    fun weeklySets(lib: Library, t: Template): Map<String, Double> =
        weeklySets(lib, t.days.flatMap { d -> d.slots.map { it.pattern to it.sets } })
}

/** Calorie and macro targets from body stats and goal (spec: Mifflin-St Jeor, standard activity factors). */
object Targets {
    fun maintenance(a: About, trainingDays: Int): Double {
        val resting = 10 * a.weightKg + 6.25 * a.heightCm - 5 * a.age + if (a.male) 5 else -161
        val factor = when (a.activity) {
            0 -> if (trainingDays <= 3) 1.375 else 1.55
            1 -> if (trainingDays >= 5) 1.725 else 1.55
            else -> 1.725
        }
        return resting * factor
    }

    fun calc(a: About, goal: Goal, trainingDays: Int): Macros {
        val change = when (goal) {
            Goal.Muscle -> 1.10
            Goal.FatLoss -> 0.80
            Goal.Strength -> 1.05
            Goal.Fitness -> 1.0
        }
        val kcal = (maintenance(a, trainingDays) * change / 50).roundToInt() * 50.0
        val protein = (a.weightKg * if (goal == Goal.FatLoss) 2.2 else 1.8).roundToInt().toDouble()
        val fat = max(kcal * 0.25 / 9, a.weightKg * 0.6).roundToInt().toDouble()
        val carbs = ((kcal - protein * 4 - fat * 9) / 4).coerceAtLeast(0.0).roundToInt().toDouble()
        return Macros(kcal, protein, carbs, fat)
    }
}
