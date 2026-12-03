package io.github.itsmikefan.profit.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipesTest {
    private val foods = mapOf(
        "oats" to Macros(379.0, 13.0, 68.0, 6.5),
        "milk" to Macros(61.0, 3.2, 4.8, 3.3),
        "yog" to Macros(59.0, 10.0, 3.6, 0.4),
    )

    @Test
    fun totalsAndPerServing() {
        val recipes = mapOf("porridge" to RecipeNode(2.0, null, listOf(Ingredient("oats", null, 100.0), Ingredient("milk", null, 300.0))))
        val t = Recipes.totals("porridge", recipes, foods)
        assertEquals(379.0 + 183.0, t.total.kcal, 1e-9)
        assertEquals(281.0, t.perServing.kcal, 1e-9)
        assertEquals(400.0, t.dishGrams, 0.0)
    }

    @Test
    fun cookedWeightDrivesPer100() {
        val recipes = mapOf("r" to RecipeNode(1.0, 200.0, listOf(Ingredient("oats", null, 100.0))))
        assertEquals(189.5, Recipes.totals("r", recipes, foods).per100.kcal, 1e-9)
    }

    @Test
    fun nestedRecipeUsesItsPer100() {
        val recipes = mapOf(
            "sauce" to RecipeNode(1.0, null, listOf(Ingredient("yog", null, 100.0))),
            "bowl" to RecipeNode(1.0, null, listOf(Ingredient("oats", null, 100.0), Ingredient(null, "sauce", 50.0))),
        )
        assertEquals(379.0 + 29.5, Recipes.totals("bowl", recipes, foods).total.kcal, 1e-9)
    }

    @Test
    fun cyclesAreDetected() {
        val recipes = mapOf(
            "a" to RecipeNode(1.0, null, listOf(Ingredient(null, "b", 10.0))),
            "b" to RecipeNode(1.0, null, listOf(Ingredient(null, "c", 10.0))),
            "c" to RecipeNode(1.0, null, emptyList()),
        )
        assertTrue(Recipes.wouldCycle("c", "a", recipes))
        assertTrue(Recipes.wouldCycle("a", "a", recipes))
        assertFalse(Recipes.wouldCycle("a", "c", recipes))
    }
}
