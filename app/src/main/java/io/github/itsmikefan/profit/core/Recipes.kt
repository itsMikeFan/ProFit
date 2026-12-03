package io.github.itsmikefan.profit.core

/** Exactly one of [foodId] / [subRecipeId]. */
data class Ingredient(val foodId: String?, val subRecipeId: String?, val grams: Double)

data class RecipeNode(val servings: Double, val cookedWeightG: Double?, val ingredients: List<Ingredient>)

data class RecipeTotals(val total: Macros, val rawGrams: Double, val servings: Double, val cookedWeightG: Double?) {
    val perServing: Macros get() = total * (1.0 / servings.coerceAtLeast(0.01))
    /** Grams the finished dish weighs: the weighed pot, else the sum of ingredients. */
    val dishGrams: Double get() = cookedWeightG ?: rawGrams
    val per100: Macros get() = if (dishGrams > 0) total * (100.0 / dishGrams) else Macros.ZERO
}

/** Recipe maths (spec 6.3): totals from ingredients, nested recipes, cycle checks. Pure and unit-tested. */
object Recipes {
    fun totals(
        id: String,
        recipes: Map<String, RecipeNode>,
        foods: Map<String, Macros>,
        visiting: Set<String> = emptySet(),
    ): RecipeTotals {
        val r = recipes[id] ?: return RecipeTotals(Macros.ZERO, 0.0, 1.0, null)
        if (id in visiting) return RecipeTotals(Macros.ZERO, 0.0, r.servings, r.cookedWeightG) // defensive: cycles are blocked on save
        var total = Macros.ZERO
        var grams = 0.0
        r.ingredients.forEach { ing ->
            grams += ing.grams
            total += when {
                ing.foodId != null -> foods[ing.foodId]?.let { Nutrition.forGrams(it, ing.grams) } ?: Macros.ZERO
                ing.subRecipeId != null -> Nutrition.forGrams(totals(ing.subRecipeId, recipes, foods, visiting + id).per100, ing.grams)
                else -> Macros.ZERO
            }
        }
        return RecipeTotals(total, grams, r.servings, r.cookedWeightG)
    }

    /** True if adding [child] as an ingredient of [parent] would make a recipe contain itself. */
    fun wouldCycle(parent: String, child: String, recipes: Map<String, RecipeNode>): Boolean {
        if (parent == child) return true
        val seen = mutableSetOf<String>()
        val stack = ArrayDeque(listOf(child))
        while (stack.isNotEmpty()) {
            val cur = stack.removeLast()
            if (!seen.add(cur)) continue
            recipes[cur]?.ingredients?.forEach { ing ->
                ing.subRecipeId?.let { if (it == parent) return true else stack.addLast(it) }
            }
        }
        return false
    }
}
