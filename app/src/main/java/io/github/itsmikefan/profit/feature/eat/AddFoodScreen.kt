package io.github.itsmikefan.profit.feature.eat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.itsmikefan.profit.ProFitApplication
import io.github.itsmikefan.profit.R
import io.github.itsmikefan.profit.core.Nutrition
import io.github.itsmikefan.profit.data.Food
import io.github.itsmikefan.profit.data.FoodWithUnits
import io.github.itsmikefan.profit.data.Recipe
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun AddFoodScreen(vm: EatViewModel, slot: String, onDone: () -> Unit, onNewFood: () -> Unit) {
    val dao = (LocalContext.current.applicationContext as ProFitApplication).db.food()
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf<FoodWithUnits?>(null) }
    var quick by remember { mutableStateOf(false) }
    var pickedRecipe by remember { mutableStateOf<Recipe?>(null) }
    val book by vm.book.collectAsStateWithLifecycle()
    val meals by vm.meals.collectAsStateWithLifecycle()
    val recent by remember { dao.recent() }.collectAsStateWithLifecycle(emptyList())
    val favourites by remember { dao.favourites() }.collectAsStateWithLifecycle(emptyList())
    val all by remember { dao.foods() }.collectAsStateWithLifecycle(emptyList())
    val fts = Nutrition.ftsQuery(query)
    val results by remember(fts) { fts?.let { dao.search(it) } ?: flowOf(emptyList()) }.collectAsStateWithLifecycle(emptyList())
    // Open on Recent, or on All foods when nothing has been logged yet.
    LaunchedEffect(recent.isEmpty()) { if (recent.isEmpty() && tab == 0) tab = 2 }

    Column(Modifier.fillMaxSize()) {
        Text(
            stringResource(R.string.add_to_slot, slotName(slot)),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp),
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(stringResource(R.string.search_foods)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        )
        if (query.isBlank()) {
            PrimaryScrollableTabRow(selectedTabIndex = tab) {
                listOf(R.string.recent, R.string.favourites, R.string.all_foods, R.string.recipes, R.string.meals).forEachIndexed { i, label ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(stringResource(label)) })
                }
            }
        }
        val list = when {
            query.isNotBlank() -> results
            tab == 0 -> recent
            tab == 1 -> favourites
            tab == 2 -> all
            else -> emptyList()
        }
        val needle = query.trim().lowercase()
        val recipes = when {
            query.isNotBlank() -> book.recipes.filter { it.name.lowercase().contains(needle) }
            tab == 3 -> book.recipes
            else -> emptyList()
        }
        val mealList = when {
            query.isNotBlank() -> meals.filter { it.meal.name.lowercase().contains(needle) }
            tab == 4 -> meals
            else -> emptyList()
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp)) {
            items(recipes, key = { "r" + it.id }) { r ->
                Column(Modifier.fillMaxWidth().clickable { pickedRecipe = r }.padding(vertical = 10.dp)) {
                    Text(stringResource(R.string.recipe_prefix, r.name), style = MaterialTheme.typography.bodyLarge)
                    book.totals[r.id]?.let { RecipeLine(it) }
                }
                HorizontalDivider()
            }
            items(mealList, key = { "m" + it.meal.id }) { m ->
                Row(Modifier.fillMaxWidth().clickable { vm.logMeal(m, slot); onDone() }.padding(vertical = 10.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.meal_prefix, m.meal.name), style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(R.string.items_count, m.items.size), style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { vm.deleteMeal(m.meal) }) { Text(stringResource(R.string.delete)) }
                }
                HorizontalDivider()
            }
            items(list, key = { it.id }) { food ->
                FoodRow(food) { scope.launch { picked = dao.foodWithUnits(food.id) } }
                HorizontalDivider()
            }
        }
        Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { quick = true }) { Text(stringResource(R.string.quick_add)) }
            TextButton(onClick = onNewFood) { Text(stringResource(R.string.new_food)) }
        }
    }

    picked?.let { f ->
        AmountDialog(f.food.name, f.food.per100(), f.units, onDismiss = { picked = null }) { grams ->
            vm.add(f.food, grams, slot)
            picked = null
            onDone()
        }
    }
    pickedRecipe?.let { r ->
        book.totals[r.id]?.let { t ->
            RecipeAmountDialog(r, t, onDismiss = { pickedRecipe = null }) { servings, grams ->
                vm.addRecipe(r, servings, grams, slot)
                pickedRecipe = null
                onDone()
            }
        }
    }
    if (quick) {
        QuickAddDialog(slot, onDismiss = { quick = false }) { label, m, s -> vm.quickAdd(label, m, s); quick = false; onDone() }
    }
}

@Composable
fun FoodRow(food: Food, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp)) {
        Text(listOfNotNull(food.name, food.brand).joinToString(" · "), style = MaterialTheme.typography.bodyLarge)
        Text(
            stringResource(
                R.string.per_100g,
                Nutrition.fmt(food.kcal100), Nutrition.fmt(food.protein100), Nutrition.fmt(food.carbs100), Nutrition.fmt(food.fat100),
            ),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
