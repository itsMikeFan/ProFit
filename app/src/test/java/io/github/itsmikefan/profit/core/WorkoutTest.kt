package io.github.itsmikefan.profit.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutTest {
    private val last = listOf(SetValues(80.0, 8), SetValues(80.0, 7), SetValues(80.0, 6))

    @Test
    fun prefillPrefersTheRowAbove() {
        assertEquals(SetValues(82.5, 6), Workout.prefill(1, SetValues(82.5, 6), last, 5))
    }

    @Test
    fun prefillFallsBackToLastTimeThenRepMin() {
        assertEquals(SetValues(80.0, 8), Workout.prefill(0, null, last, 5))
        assertEquals(SetValues(80.0, 7), Workout.prefill(1, null, last, 5))
        assertEquals(SetValues(80.0, 8), Workout.prefill(5, null, last, 5))
        assertEquals(SetValues(0.0, 5), Workout.prefill(0, null, emptyList(), 5))
        assertEquals(SetValues(0.0, 8), Workout.prefill(0, null, emptyList(), null))
    }

    @Test
    fun stepperNeverGoesNegativeAndAvoidsFloatDrift() {
        assertEquals(82.5, Workout.step(80.0, 2.5, 1), 0.0)
        assertEquals(0.0, Workout.step(1.0, 2.5, -1), 0.0)
        var w = 0.0
        repeat(10) { w = Workout.step(w, 0.1, 1) }
        assertEquals(1.0, w, 0.0)
    }

    @Test
    fun volumeSkipsWarmups() {
        val sets = listOf("warmup" to SetValues(40.0, 8), "normal" to SetValues(80.0, 8), "drop" to SetValues(60.0, 10))
        assertEquals(1240.0, Workout.volume(sets), 0.0)
    }

    @Test
    fun e1rmUsesEpley() {
        assertEquals(100.0, Workout.e1rm(75.0, 10), 1e-9)
        assertEquals(0.0, Workout.e1rm(100.0, 0), 0.0)
    }

    @Test
    fun formatsAndParses() {
        assertEquals("80", Workout.formatKg(80.0))
        assertEquals("82.5", Workout.formatKg(82.5))
        assertEquals(90, Workout.parseSeconds("90"))
        assertEquals(90, Workout.parseSeconds("1:30"))
        assertNull(Workout.parseSeconds("1:75"))
        assertNull(Workout.parseSeconds("abc"))
        assertEquals("1:05", Workout.formatSeconds(65))
    }

    @Test
    fun setsPerMuscleCountsSecondaryAsHalf() {
        val rows = listOf(listOf("chest") to listOf("triceps", "shoulders"), listOf("triceps") to emptyList<String>())
        assertEquals(mapOf("chest" to 1.0, "triceps" to 1.5, "shoulders" to 0.5), Workout.setsPerMuscle(rows))
    }

    @Test
    fun bodyweightSetsShowBodyWeight() {
        assertEquals("80 × 5", Workout.formatSet(80.0, 5, bodyweight = false, bodyweightKg = 78.0))
        assertEquals("78.4 (BW) × 3", Workout.formatSet(0.0, 3, bodyweight = true, bodyweightKg = 78.4))
        assertEquals("83.4 (BW+5) × 3", Workout.formatSet(5.0, 3, bodyweight = true, bodyweightKg = 78.4))
        assertEquals("BW × 3", Workout.formatSet(0.0, 3, bodyweight = true, bodyweightKg = null))
        assertEquals(83.45, Workout.load(5.0, 78.45), 0.0)
    }

    @Test fun parseTargetsRejectsNonsense() {
        assertEquals(SlotTargets(3, 8, 12, 90), Workout.parseTargets("3", "8", " 12 ", "90"))
        assertEquals(SlotTargets(3, 10, 10, 0), Workout.parseTargets("3", "10", "10", "0"))
        assertNull(Workout.parseTargets("0", "8", "12", "90"))
        assertNull(Workout.parseTargets("3", "12", "8", "90"))
        assertNull(Workout.parseTargets("3", "8", "", "90"))
        assertNull(Workout.parseTargets("3", "8", "12", "1.5"))
    }
}
