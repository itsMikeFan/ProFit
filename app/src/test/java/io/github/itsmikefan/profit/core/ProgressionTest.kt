package io.github.itsmikefan.profit.core

import io.github.itsmikefan.profit.core.Suggestion.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressionTest {
    private fun s(vararg sets: Pair<Double, Int>) = PastSession(sets.map { SetValues(it.first, it.second) })

    @Test
    fun noHistoryAsksToFindAWeight() {
        val r = Progression.suggest(emptyList(), 8, 2.5, "normal")
        assertEquals(Kind.NoHistory, r.kind)
        assertNull(r.weightKg)
    }

    @Test
    fun allSetsAtTopOfRangeAddsIncrement() {
        val r = Progression.suggest(listOf(s(80.0 to 8, 80.0 to 8, 80.0 to 9)), 8, 2.5, "normal")
        assertEquals(Kind.Increase, r.kind)
        assertEquals(82.5, r.weightKg!!, 0.0)
    }

    @Test
    fun otherwiseSameWeightAndBeatLastTime() {
        val r = Progression.suggest(listOf(s(80.0 to 8, 80.0 to 7, 80.0 to 6)), 8, 2.5, "normal")
        assertEquals(Kind.Beat, r.kind)
        assertEquals(80.0, r.weightKg!!, 0.0)
        assertEquals(listOf(8, 7, 6), r.repsToBeat)
    }

    @Test
    fun learnWeeksNeverIncrease() {
        val r = Progression.suggest(listOf(s(80.0 to 8, 80.0 to 8)), 8, 2.5, "learn")
        assertEquals(Kind.Learn, r.kind)
        assertEquals(80.0, r.weightKg!!, 0.0)
    }

    @Test
    fun deloadKeepsTheWeight() {
        val r = Progression.suggest(listOf(s(80.0 to 8, 80.0 to 8)), 8, 2.5, "deload")
        assertEquals(Kind.Deload, r.kind)
        assertEquals(80.0, r.weightKg!!, 0.0)
    }

    @Test
    fun stalledAfterThreeSessionsWithoutImprovement() {
        val flat = listOf(s(80.0 to 6), s(80.0 to 6), s(80.0 to 5), s(80.0 to 6))
        assertTrue(Progression.stalled(flat))
        val improving = listOf(s(80.0 to 7), s(80.0 to 6), s(80.0 to 6), s(80.0 to 6))
        assertFalse(Progression.stalled(improving))
        assertFalse(Progression.stalled(flat.take(3)))
    }

    @Test
    fun bodyweightRepsCountAsImprovement() {
        fun bw(vararg reps: Int) = PastSession(reps.map { SetValues(0.0, it) })
        assertFalse(Progression.stalled(listOf(bw(6, 5), bw(5, 5), bw(5, 4), bw(4, 4))))
        assertTrue(Progression.stalled(listOf(bw(4, 3), bw(4, 4), bw(4, 4), bw(4, 4))))
    }

    @Test fun homeBodyweightAsksForRepsUntilWeightIsAdded() {
        val r = Progression.suggest(listOf(s(0.0 to 20, 0.0 to 20)), 20, 2.5, null, canAddWeight = false)
        assertEquals(Suggestion.Kind.Beat, r.kind)
        assertEquals(listOf(20, 20), r.repsToBeat)
        assertEquals(12.5, Progression.suggest(listOf(s(10.0 to 20)), 20, 2.5, null, canAddWeight = false).weightKg!!, 0.0)
    }
}
