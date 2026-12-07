package io.github.itsmikefan.profit.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class SwapTargetsTest {
    private fun ex(equipment: String) = Exercise(
        id = equipment, name = equipment, primaryMuscles = emptyList(), secondaryMuscles = emptyList(), equipment = equipment,
        category = "strength", instructions = emptyList(), images = emptyList(), incrementKg = 2.5, isUnilateral = false,
        isBodyweight = false, source = "builtin", datasetId = null,
    )

    private fun slot(reps: IntRange, rir: IntRange) = PlannedExercise(
        dayId = "d", exerciseId = "x", position = 0, sets = 3, repMin = reps.first, repMax = reps.last, rirMin = rir.first,
        rirMax = rir.last, restMinSec = 90, restMaxSec = 120, supersetGroup = null, alternatives = emptyList(), note = null,
    )

    private fun PlannedExercise.shape() = listOf(sets, repMin, repMax, rirMin, rirMax)

    @Test fun machineToFreeWeightBacksOffFromFailure() {
        assertEquals(listOf(3, 6, 10, 2, 3), slot(8..12, 0..1).targetsFor(ex("machine"), ex("dumbbell")).shape())
    }

    @Test fun freeWeightToMachineCanGoCloser() {
        assertEquals(listOf(3, 7, 10, 0, 1), slot(5..8, 2..2).targetsFor(ex("barbell"), ex("cable")).shape())
    }

    @Test fun sameKindOrBodyweightKeepsThePlan() {
        val s = slot(8..12, 0..1)
        assertSame(s, s.targetsFor(ex("machine"), ex("cable")))
        assertSame(s, s.targetsFor(ex("machine"), ex("body only")))
        assertSame(s, s.targetsFor(null, ex("barbell")))
    }
}
