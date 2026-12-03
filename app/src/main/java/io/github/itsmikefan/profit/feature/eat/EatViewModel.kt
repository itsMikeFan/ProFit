package io.github.itsmikefan.profit.feature.eat

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.itsmikefan.profit.ProFitApplication
import io.github.itsmikefan.profit.core.Ingredient
import io.github.itsmikefan.profit.core.Macros
import io.github.itsmikefan.profit.core.Nutrition
import io.github.itsmikefan.profit.core.Program
import io.github.itsmikefan.profit.core.RecipeNode
import io.github.itsmikefan.profit.core.RecipeTotals
import io.github.itsmikefan.profit.core.Recipes
import io.github.itsmikefan.profit.data.DailyTarget
import io.github.itsmikefan.profit.data.Food
import io.github.itsmikefan.profit.data.FoodLogEntry
import io.github.itsmikefan.profit.data.FoodWithUnits
import io.github.itsmikefan.profit.data.Meal
import io.github.itsmikefan.profit.data.MealItem
import io.github.itsmikefan.profit.data.MealWithItems
import io.github.itsmikefan.profit.data.Recipe
import io.github.itsmikefan.profit.data.RecipeIngredient
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

/** Meal slots in day order (default for the spec's open question on slot names). */
val SLOTS = listOf("breakfast", "lunch", "preworkout", "dinner", "snack")

fun FoodLogEntry.macros() = Macros(kcal, protein, carbs, fat)
fun Food.per100() = Macros(kcal100, protein100, carbs100, fat100)
fun DailyTarget.macros() = Macros(kcal, protein, carbs, fat)

/** Every recipe with its computed totals; nodes are kept for cycle checks while editing. */
data class RecipeBook(
    val recipes: List<Recipe> = emptyList(),
    val nodes: Map<String, RecipeNode> = emptyMap(),
    val totals: Map<String, RecipeTotals> = emptyMap(),
    val foods: Map<String, Food> = emptyMap(),
)

fun RecipeIngredient.toCore() = Ingredient(foodId, subRecipeId, grams)

@OptIn(ExperimentalCoroutinesApi::class)
class EatViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = (app as ProFitApplication).db.food()
    val today: LocalDate = Program.gymDate(LocalDateTime.now())
    val date = MutableStateFlow(today)

    /** Barcode just read by the scanner, picked up by the add-food screen. */
    val scanned = MutableStateFlow<String?>(null)
    /** Open Food Facts result waiting for the user to confirm it on the food editor. */
    var draft: FoodWithUnits? = null
    /** Food just saved from the add-food flow, to open its amount picker. */
    val justSaved = MutableStateFlow<String?>(null)

    val log: StateFlow<List<FoodLogEntry>> = date.flatMapLatest { dao.log(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val target: StateFlow<DailyTarget?> = date.flatMapLatest { dao.targetOn(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Average kcal and protein over the 7 days ending on the viewed date (days with entries only). */
    val weekAverage: StateFlow<Macros?> = date.flatMapLatest { d ->
        dao.logBetween(d.minusDays(6), d).map { entries ->
            val days = entries.groupBy { it.date }
            if (days.isEmpty()) null
            else days.values.map { list -> list.fold(Macros.ZERO) { a, e -> a + e.macros() } }
                .reduce { a, b -> a + b } * (1.0 / days.size)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val book: StateFlow<RecipeBook> = combine(dao.recipes(), dao.allIngredients(), dao.foods()) { recipes, ings, foods ->
        val byRecipe = ings.groupBy { it.recipeId }
        val nodes = recipes.associate { r -> r.id to RecipeNode(r.servings, r.cookedWeightG, byRecipe[r.id].orEmpty().map { it.toCore() }) }
        val per100 = foods.associate { it.id to it.per100() }
        RecipeBook(recipes, nodes, recipes.associate { it.id to Recipes.totals(it.id, nodes, per100) }, foods.associateBy { it.id })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecipeBook())

    val meals: StateFlow<List<MealWithItems>> = dao.meals()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Logs a recipe by servings, or by grams of the finished dish. */
    fun addRecipe(recipe: Recipe, servings: Double?, grams: Double?, slot: String) = viewModelScope.launch {
        val t = book.value.totals[recipe.id] ?: return@launch
        val m = if (grams != null) Nutrition.forGrams(t.per100, grams) else t.perServing * (servings ?: 1.0)
        dao.insertEntries(
            listOf(
                FoodLogEntry(
                    date = date.value, slot = slot, recipeId = recipe.id, label = recipe.name, grams = grams, servings = if (grams == null) servings else null,
                    kcal = m.kcal, protein = m.protein, carbs = m.carbs, fat = m.fat,
                )
            )
        )
    }

    /** Logging a meal adds each item as its own entry, so one item can be changed afterwards. */
    fun logMeal(meal: MealWithItems, slot: String) = viewModelScope.launch {
        val b = book.value
        val entries = meal.items.sortedBy { it.position }.mapNotNull { item ->
            when {
                item.foodId != null -> b.foods[item.foodId]?.let { f ->
                    val m = Nutrition.forGrams(f.per100(), item.amount)
                    FoodLogEntry(date = date.value, slot = slot, foodId = f.id, label = f.name, grams = item.amount, kcal = m.kcal, protein = m.protein, carbs = m.carbs, fat = m.fat)
                }
                item.recipeId != null -> {
                    val r = b.recipes.firstOrNull { it.id == item.recipeId } ?: return@mapNotNull null
                    val t = b.totals[r.id] ?: return@mapNotNull null
                    val byGrams = item.unit == "g"
                    val m = if (byGrams) Nutrition.forGrams(t.per100, item.amount) else t.perServing * item.amount
                    FoodLogEntry(
                        date = date.value, slot = slot, recipeId = r.id, label = r.name,
                        grams = if (byGrams) item.amount else null, servings = if (byGrams) null else item.amount,
                        kcal = m.kcal, protein = m.protein, carbs = m.carbs, fat = m.fat,
                    )
                }
                else -> null
            }
        }
        dao.insertEntries(entries)
    }

    /** "Save as meal": today's entries in [slot] become a template (quick adds are skipped). */
    fun saveSlotAsMeal(slot: String, name: String) = viewModelScope.launch {
        val entries = log.value.filter { it.slot == slot && (it.foodId != null || it.recipeId != null) }
        if (entries.isEmpty()) return@launch
        val meal = Meal(name = name, slotHint = slot)
        dao.insertMeal(meal)
        dao.insertMealItems(entries.mapIndexed { i, e ->
            if (e.grams != null) MealItem(mealId = meal.id, foodId = e.foodId, recipeId = e.recipeId, amount = e.grams, unit = "g", position = i)
            else MealItem(mealId = meal.id, recipeId = e.recipeId, amount = e.servings ?: 1.0, unit = "serving", position = i)
        })
    }

    fun deleteMeal(meal: Meal) = viewModelScope.launch { dao.deleteMeal(meal) }

    fun shiftDay(days: Long) {
        date.value = date.value.plusDays(days)
    }

    fun add(food: Food, grams: Double, slot: String, day: LocalDate = date.value) = viewModelScope.launch {
        val m = Nutrition.forGrams(food.per100(), grams)
        dao.insertEntries(
            listOf(
                FoodLogEntry(
                    date = day, slot = slot, foodId = food.id, label = food.name, grams = grams,
                    kcal = m.kcal, protein = m.protein, carbs = m.carbs, fat = m.fat,
                )
            )
        )
    }

    fun quickAdd(label: String, m: Macros, slot: String) = viewModelScope.launch {
        dao.insertEntries(
            listOf(FoodLogEntry(date = date.value, slot = slot, label = label, kcal = m.kcal, protein = m.protein, carbs = m.carbs, fat = m.fat))
        )
    }

    /** New amount for a logged food: the snapshot is scaled, so later food edits never change it. */
    fun changeGrams(entry: FoodLogEntry, grams: Double) = viewModelScope.launch {
        val old = entry.grams ?: return@launch
        if (old <= 0) return@launch
        val m = entry.macros() * (grams / old)
        dao.updateEntry(entry.copy(grams = grams, kcal = m.kcal, protein = m.protein, carbs = m.carbs, fat = m.fat, updatedAt = System.currentTimeMillis()))
    }

    fun delete(entry: FoodLogEntry) = viewModelScope.launch { dao.deleteEntry(entry) }
    fun restore(entry: FoodLogEntry) = viewModelScope.launch { dao.insertEntries(listOf(entry)) }

    /** Copies the previous day's entries (optionally one slot) onto the viewed day. */
    fun copyPreviousDay(slot: String? = null) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        val src = dao.logNow(date.value.minusDays(1)).filter { slot == null || it.slot == slot }
        dao.insertEntries(src.map { it.copy(id = java.util.UUID.randomUUID().toString(), date = date.value, loggedAt = now, createdAt = now, updatedAt = now) })
    }

    fun saveTarget(m: Macros) = viewModelScope.launch {
        dao.insertTarget(DailyTarget(effectiveFrom = today, kcal = m.kcal, protein = m.protein, carbs = m.carbs, fat = m.fat))
    }
}
