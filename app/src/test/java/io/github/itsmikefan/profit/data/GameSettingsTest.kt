package io.github.itsmikefan.profit.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GameSettingsTest {
    private val monday = LocalDate.of(2027, 1, 4)

    @Test
    fun roundTripsThroughJson() {
        val s = GameSettings(
            enabled = false, pauses = setOf(monday), highestLevel = 12, celebratedLevel = 11, bestStreakWeeks = 9,
            shownXp = 5000, seenBadges = setOf("first_step"), flame = "blue", appIcon = "ember", introShown = true,
        )
        assertEquals(s, GameSettings.fromJson(JSONObject(s.toJson().toString())))
    }

    @Test
    fun missingOrBrokenFieldsFallBackToDefaults() {
        assertEquals(GameSettings(), GameSettings.fromJson(null))
        val odd = GameSettings.fromJson(JSONObject("""{"pauses":["not a date","2027-01-04"],"future":1}"""))
        assertEquals(setOf(monday), odd.pauses)
        assertTrue(odd.enabled)
    }

    @Test
    fun mergeKeepsTheHigherCountersAndAllPauses() {
        val local = GameSettings(pauses = setOf(monday), highestLevel = 5, bestStreakWeeks = 10, seenBadges = setOf("a"))
        val backup = GameSettings(pauses = setOf(monday.plusWeeks(1)), highestLevel = 8, bestStreakWeeks = 3, seenBadges = setOf("b"), introShown = true)
        val merged = local.merge(backup)
        assertEquals(setOf(monday, monday.plusWeeks(1)), merged.pauses)
        assertEquals(8, merged.highestLevel)
        assertEquals(10, merged.bestStreakWeeks)
        assertEquals(setOf("a", "b"), merged.seenBadges)
        assertTrue(merged.introShown)
    }
}
