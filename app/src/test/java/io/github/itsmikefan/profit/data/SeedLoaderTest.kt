package io.github.itsmikefan.profit.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SeedLoaderTest {
    private val seed = JSONObject(File("src/main/assets/seed/program.json").readText())

    private fun row(id: String, exerciseId: String, created: Long = 1, updated: Long = created) = PlannedExercise(
        id = id, dayId = id.substringBeforeLast(':'), exerciseId = exerciseId, position = 0, sets = 3, repMin = 10, repMax = 15,
        rirMin = 0, rirMax = 1, restMinSec = 90, restMaxSec = 120, supersetGroup = null, alternatives = emptyList(), note = null,
        createdAt = created, updatedAt = updated,
    )

    @Test fun seedUpgradesPointAtRealExercises() {
        val keys = seed.getJSONArray("exercises").let { a -> List(a.length()) { "builtin:" + a.getJSONObject(it).getString("key") } }.toSet()
        val ups = SeedLoader.planUpgrades(seed)
        assertEquals(4, ups.size)
        ups.forEach { assertTrue(it.toString(), it.from in keys && it.to in keys && it.alternatives.all { a -> a in keys }) }
    }

    @Test fun swapsOnlyUntouchedSlotsOnce() {
        val ups = SeedLoader.planUpgrades(seed)
        val leg = ups.first { it.from == "builtin:lying_leg_curl" }
        val untouched = row(leg.plannedId, leg.from)
        val out = SeedLoader.upgradePlanned(listOf(untouched), ups, now = 99)
        assertEquals("builtin:seated_leg_curl", out.single().exerciseId)
        assertTrue("builtin:lying_leg_curl" in out.single().alternatives)
        // Already upgraded, or swapped by the user: left alone.
        assertEquals(emptyList<PlannedExercise>(), SeedLoader.upgradePlanned(out, ups, now = 100))
        assertEquals(emptyList<PlannedExercise>(), SeedLoader.upgradePlanned(listOf(row(leg.plannedId, leg.from, updated = 5)), ups, now = 100))
    }

    @Test fun readyMadeWorkoutsUseRealExercisesAndHomeOnesNeedNoEquipment() {
        val exercises = seed.getJSONArray("exercises").let { a -> List(a.length()) { a.getJSONObject(it) } }.associateBy { "builtin:" + it.getString("key") }
        val (days, slots) = SeedLoader.workouts(seed)
        assertEquals(4, days.size)
        days.forEach { d ->
            assertEquals(WORKOUTS_PLAN_ID, d.planId)
            val mine = slots.filter { it.dayId == d.id }
            assertTrue(d.name, mine.size >= 6)
            mine.forEach { p ->
                val e = exercises.getValue(p.exerciseId)
                if (d.name.startsWith("Home")) assertTrue("${p.exerciseId} in ${d.name}", e.getBoolean("isBodyweight") && e.getString("equipment") == "body only")
            }
        }
        assertEquals(slots.size, slots.map { it.id }.toSet().size)
    }
}
