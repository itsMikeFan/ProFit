package io.github.itsmikefan.profit.core

import io.github.itsmikefan.profit.core.Nutrition.Check
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NutritionTest {
    private val oats = Macros(379.0, 13.0, 68.0, 6.5)

    @Test
    fun macrosScaleByGrams() {
        val m = Nutrition.forGrams(oats, 80.0)
        assertEquals(303.2, m.kcal, 1e-9)
        assertEquals(10.4, m.protein, 1e-9)
    }

    @Test
    fun validation() {
        assertEquals(Check.Ok, Nutrition.check(oats))
        assertEquals(Check.Invalid(Nutrition.Reason.Negative), Nutrition.check(Macros(10.0, -1.0, 0.0, 0.0)))
        assertEquals(Check.Invalid(Nutrition.Reason.OverHundred), Nutrition.check(Macros(500.0, 40.0, 40.0, 30.0)))
        assertTrue(Nutrition.check(Macros(43.0, 0.5, 3.6, 0.0)) is Check.KcalMismatch) // beer: alcohol
    }

    @Test
    fun formatting() {
        assertEquals("12", Nutrition.fmt(12.04))
        assertEquals("12.5", Nutrition.fmt(12.49))
    }

    @Test
    fun ftsQueryIsSanitised() {
        assertEquals("greek* yog*", Nutrition.ftsQuery("Greek  yog"))
        assertEquals("ou* d*", Nutrition.ftsQuery("ou'd\""))
        assertNull(Nutrition.ftsQuery("  \"* "))
    }
}
