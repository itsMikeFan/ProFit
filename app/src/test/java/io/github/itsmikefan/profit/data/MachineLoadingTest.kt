package io.github.itsmikefan.profit.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MachineLoadingTest {
    private val seed = JSONObject(File("src/main/assets/seed/program.json").readText()).getJSONArray("exercises")
    private val byId = List(seed.length()) { seed.getJSONObject(it) }.associateBy { "builtin:" + it.getString("key") }

    @Test fun oldPlateCopiesAreGoneAndPointAtRealMachines() {
        MachineLoading.MERGED.forEach { (from, to) ->
            assertTrue(from, from !in byId)
            assertEquals(to, "machine", byId.getValue(to).getString("equipment"))
        }
        MachineLoading.PLATE_FIRST.forEach { assertEquals(it, "machine", byId.getValue(it).getString("equipment")) }
    }

    @Test fun alternativesFollowTheMergeWithoutDuplicatesOrSelf() {
        val alts = listOf("builtin:plate_loaded_row", "builtin:machine_row", "builtin:seated_cable_row", "builtin:plate_loaded_chest_press")
        assertEquals(listOf("builtin:machine_row", "builtin:seated_cable_row"), SeedLoader.mergedAlternatives(alts, "builtin:machine_chest_press"))
    }
}
