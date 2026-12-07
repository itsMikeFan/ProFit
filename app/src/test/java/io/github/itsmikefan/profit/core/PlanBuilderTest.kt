package io.github.itsmikefan.profit.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PlanBuilderTest {
    private val lib = Library.parse(File("src/main/assets/seed/templates.json").readText())
    private val program = JSONObject(File("src/main/assets/seed/program.json").readText())

    private fun answers(days: Int, experience: Int, equipment: Set<String> = Quiz.FULL_GYM, injuries: Set<String> = emptySet(), goal: Goal = Goal.Muscle) =
        Answers(goal, days, Quiz.defaultWeekdays(Quiz.trainingDays(days, experience)), experience, equipment, injuries)

    private fun allCombos() = (2..6).flatMap { d -> (0..2).flatMap { e -> listOf(Quiz.FULL_GYM, Quiz.HOME_GYM, Quiz.DUMBBELLS).map { answers(d, e, it) } } }

    @Test fun everyTemplateMeetsTheEvidenceRules() {
        lib.templates.forEach { t ->
            val v = PlanBuilder.weeklySets(lib, t)
            val beginner = t.level == "beginner"
            val big = if (t.key == "fb2") 5.0..8.0 else if (beginner) 8.0..14.0 else 10.0..20.0
            val small = if (t.key == "fb2") 4.0..12.0 else if (beginner) 4.0..12.0 else 6.0..16.0
            listOf("chest", "back", "quads", "hamstrings").forEach { m -> assertTrue("${t.key} $m ${v[m]}", (v[m] ?: 0.0) in big) }
            listOf("glutes", "biceps", "triceps", "side_delts").forEach { m -> assertTrue("${t.key} $m ${v[m]}", (v[m] ?: 0.0) in small) }
            // Every big muscle is trained on at least two days a week.
            listOf("chest", "back", "quads", "hamstrings").forEach { m ->
                val days = t.days.count { d -> d.slots.any { (lib.patterns.getValue(it.pattern).muscles[m] ?: 0.0) >= 1.0 } }
                assertTrue("${t.key} $m on $days days", days >= 2)
            }
        }
    }

    @Test fun everyTagAndCandidateIsKnown() {
        val keys = program.getJSONArray("exercises").let { a -> List(a.length()) { a.getJSONObject(it).getString("key") } }.toSet()
        lib.patterns.values.flatMap { it.candidates }.forEach { assertTrue(it, it in keys && it in lib.tags) }
        lib.templates.flatMap { it.days }.flatMap { it.slots }.forEach { s ->
            assertTrue(s.pattern, s.pattern in lib.patterns)
            s.prefer?.let { assertTrue(it, it in lib.tags) }
        }
    }

    /** JOHNNY's plan as a template: full gym, no injuries, 4 days, over 2 years gives his exact plan. */
    @Test fun upperLowerIntermediateIsTheBuiltInPlan() {
        val draft = PlanBuilder.build(lib, answers(4, 2))
        assertEquals("ul4_i", draft.template.key)
        assertTrue(draft.leftOut.isEmpty())
        val plan = program.getJSONObject("plan")
        val days = plan.getJSONArray("days")
        assertEquals(days.length(), draft.days.size)
        draft.days.forEachIndexed { i, d ->
            val src = days.getJSONObject(i)
            assertEquals(src.getString("name"), d.name)
            assertEquals(src.getInt("weekday"), d.weekday)
            val xs = src.getJSONArray("exercises")
            assertEquals(xs.length(), d.slots.size)
            d.slots.forEachIndexed { j, s ->
                val x = xs.getJSONObject(j)
                val alts = x.getJSONArray("alternatives").let { a -> List(a.length()) { a.getString(it) } }
                assertEquals(
                    listOf(x.getString("exercise"), x.getInt("sets"), x.getInt("repMin"), x.getInt("repMax"), x.getInt("rirMin"), x.getInt("rirMax"),
                        x.getInt("restMinSec"), x.getInt("restMaxSec"), x.opt("superset").takeUnless { it == JSONObject.NULL },
                        x.opt("note").takeUnless { it == JSONObject.NULL }, alts),
                    listOf(s.exercise, s.sets, s.repMin, s.repMax, s.rirMin, s.rirMax, s.restMinSec, s.restMaxSec, s.superset, s.note, s.alternatives),
                )
            }
        }
        val rules = plan.getJSONArray("weekRules")
        assertEquals(rules.length(), draft.rules.size)
        draft.rules.forEachIndexed { i, r ->
            val x = rules.getJSONObject(i)
            assertEquals(listOf(x.getInt("weekFrom"), x.getInt("weekTo"), x.getString("type"), x.getDouble("setFactor")), listOf(r.weekFrom, r.weekTo, r.type, r.setFactor))
        }
    }

    @Test fun picksOnlyWhatTheEquipmentAndInjuriesAllow() {
        allCombos().forEach { a ->
            val d = PlanBuilder.build(lib, a)
            d.days.forEach { day ->
                assertEquals("no repeats on ${day.name}", day.slots.size, day.slots.map { it.exercise }.toSet().size)
                day.slots.forEach { s ->
                    val tag = lib.tags.getValue(s.exercise)
                    assertTrue("${s.exercise} with ${a.equipment}", a.equipment.containsAll(tag.needs))
                    if (a.experience == 0) assertFalse(s.exercise, tag.technical)
                    s.alternatives.forEach { alt -> assertTrue(alt, a.equipment.containsAll(lib.tags.getValue(alt).needs)) }
                }
            }
        }
        val sore = PlanBuilder.build(lib, answers(3, 0, Quiz.DUMBBELLS, setOf("knee")))
        assertEquals("fb3_b", sore.template.key)
        val picked = sore.days.flatMap { it.slots }.map { it.exercise }
        assertTrue(picked.none { "knee" in lib.tags.getValue(it).avoidIf })
        assertTrue("goblet_squat" in picked)
        assertTrue(sore.leftOut.any { it.pattern == "knee_extension" })
    }

    @Test fun dumbbellsOnlyStillFillsMostSlots() {
        listOf(0, 2).forEach { e ->
            (2..6).forEach { d ->
                val draft = PlanBuilder.build(lib, answers(d, e, Quiz.DUMBBELLS))
                assertTrue("${draft.template.key} left out ${draft.leftOut}", draft.leftOut.size <= 2)
            }
        }
    }

    @Test fun beginnersAreCappedAtFourDays() {
        assertEquals("ul4_b", Quiz.templateKey(6, 0))
        assertEquals(4, PlanBuilder.build(lib, answers(6, 0)).days.size)
        assertEquals("ppl6", Quiz.templateKey(6, 1))
    }

    @Test fun goalsChangeTheDose() {
        val strong = PlanBuilder.build(lib, answers(3, 1, goal = Goal.Strength)).days[0].slots[0]
        assertEquals(listOf(4, 6, 2, 180), listOf(strong.repMin, strong.repMax, strong.rirMin, strong.restMinSec))
        val muscle = PlanBuilder.build(lib, answers(3, 1)).days[0]
        val fit = PlanBuilder.build(lib, answers(3, 1, goal = Goal.Fitness)).days[0]
        val i = muscle.slots.indexOfFirst { it.pattern == "lateral_raise" }
        assertEquals(muscle.slots[i].sets - 1, fit.slots[i].sets)
        assertEquals(muscle.slots[0].sets, fit.slots[0].sets)
    }

    @Test fun addVolumeWeeksOnlyForExperiencedLifters() {
        assertTrue(PlanBuilder.build(lib, answers(4, 2)).rules.any { it.type == "addVolume" })
        assertTrue(PlanBuilder.build(lib, answers(4, 1)).rules.none { it.type == "addVolume" })
    }

    @Test fun calorieTargetsFollowTheSpecExample() {
        val man = About(male = true, age = 25, heightCm = 180.0, weightKg = 75.0, activity = 0)
        assertEquals(Macros(3000.0, 135.0, 428.0, 83.0), Targets.calc(man, Goal.Muscle, 4))
        val cut = Targets.calc(man, Goal.FatLoss, 4)
        assertEquals(2200.0, cut.kcal, 0.0)
        assertEquals(165.0, cut.protein, 0.0)
        // Fat never drops under 0.6 g/kg.
        val small = Targets.calc(About(false, 40, 150.0, 90.0, 0), Goal.FatLoss, 2)
        assertEquals(54.0, small.fat, 0.0)
    }
}
