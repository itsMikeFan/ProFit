package io.github.itsmikefan.profit.feature.eat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import io.github.itsmikefan.profit.ui.theme.ProFitCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.withTransaction
import io.github.itsmikefan.profit.ProFitApplication
import io.github.itsmikefan.profit.R
import io.github.itsmikefan.profit.core.Ingredient
import io.github.itsmikefan.profit.core.RecipeNode
import io.github.itsmikefan.profit.core.RecipeTotals
import io.github.itsmikefan.profit.core.Recipes
import io.github.itsmikefan.profit.core.Nutrition
import io.github.itsmikefan.profit.data.Recipe
import io.github.itsmikefan.profit.data.RecipeIngredient
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun RecipesScreen(vm: EatViewModel, onEdit: (String?) -> Unit) {
    val book by vm.book.collectAsStateWithLifecycle()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Button(onClick = { onEdit(null) }) { Text(stringResource(R.string.new_recipe)) } }
        items(book.recipes, key = { it.id }) { r ->
            ProFitCard(Modifier.fillMaxWidth(), onClick = { onEdit(r.id) }) {
                Column(Modifier.padding(12.dp)) {
                    Text(r.name, style = MaterialTheme.typography.titleMedium)
                    book.totals[r.id]?.let { RecipeLine(it) }
                    r.flavourTips.firstOrNull()?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}

@Composable
fun RecipeLine(t: RecipeTotals) {
    val m = t.perServing
    Text(
        stringResource(R.string.per_serving, Nutrition.fmt(m.kcal), Nutrition.fmt(m.protein), Nutrition.fmt(m.carbs), Nutrition.fmt(m.fat)),
        style = MaterialTheme.typography.bodySmall,
    )
}

private class IngRow(val foodId: String?, val subRecipeId: String?, val name: String, grams: String) {
    var grams by mutableStateOf(grams)
}

/** Recipe editor with live macros (spec 6.3). [recipeId] null = new. */
@Composable
fun RecipeEditScreen(vm: EatViewModel, recipeId: String?, onDone: () -> Unit) {
    val db = (LocalContext.current.applicationContext as ProFitApplication).db
    val dao = db.food()
    val book by vm.book.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val id = remember { recipeId ?: UUID.randomUUID().toString() }
    var original by remember { mutableStateOf<Recipe?>(null) }
    var name by remember { mutableStateOf("") }
    var servings by remember { mutableStateOf("1") }
    var cuisine by remember { mutableStateOf("") }
    var cooked by remember { mutableStateOf("") }
    var prep by remember { mutableStateOf("") }
    var steps by remember { mutableStateOf("") }
    var tips by remember { mutableStateOf("") }
    var picking by remember { mutableStateOf(false) }
    var inUse by remember { mutableStateOf(false) }
    val rows = remember { mutableStateListOf<IngRow>() }

    LaunchedEffect(recipeId) {
        val r = recipeId?.let { dao.recipe(it) } ?: return@LaunchedEffect
        original = r
        name = r.name
        servings = Nutrition.fmt(r.servings)
        cuisine = r.cuisine.orEmpty()
        cooked = r.cookedWeightG?.let(Nutrition::fmt).orEmpty()
        prep = r.prepMinutes?.toString().orEmpty()
        steps = r.steps.joinToString("\n")
        tips = r.flavourTips.joinToString("\n")
        val b = vm.book.first { it.foods.isNotEmpty() }
        rows.clear()
        rows.addAll(dao.ingredients(r.id).map { ing ->
            val label = ing.foodId?.let { b.foods[it]?.name } ?: ing.subRecipeId?.let { s -> b.recipes.firstOrNull { it.id == s }?.name } ?: "?"
            IngRow(ing.foodId, ing.subRecipeId, label, Nutrition.fmt(ing.grams))
        })
    }

    // Live macros: this recipe as edited, on top of every other saved recipe.
    val node = RecipeNode(
        servings = parseNumber(servings)?.takeIf { it > 0 } ?: 1.0,
        cookedWeightG = parseNumber(cooked)?.takeIf { it > 0 },
        ingredients = rows.mapNotNull { r -> parseNumber(r.grams)?.let { Ingredient(r.foodId, r.subRecipeId, it) } },
    )
    val live = Recipes.totals(id, book.nodes + (id to node), book.foods.mapValues { it.value.per100() })

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NumberField(stringResource(R.string.servings), servings, { servings = it }, Modifier.weight(1f))
            NumberField(stringResource(R.string.cooked_weight_g), cooked, { cooked = it }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(cuisine, { cuisine = it }, label = { Text(stringResource(R.string.cuisine)) }, singleLine = true, modifier = Modifier.weight(1f))
            NumberField(stringResource(R.string.prep_minutes), prep, { prep = it }, Modifier.weight(1f))
        }
        ProFitCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                RecipeLine(live)
                Text(
                    stringResource(R.string.recipe_total, Nutrition.fmt(live.total.kcal), Nutrition.fmt(live.dishGrams)),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        Text(stringResource(R.string.ingredients), style = MaterialTheme.typography.titleSmall)
        rows.forEachIndexed { i, r ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(r.name, Modifier.weight(1.4f), style = MaterialTheme.typography.bodyMedium)
                NumberField(stringResource(R.string.grams), r.grams, { r.grams = it }, Modifier.weight(1f))
                IconButton(onClick = { rows.removeAt(i) }) { Icon(Icons.Rounded.Delete, stringResource(R.string.delete)) }
            }
        }
        TextButton(onClick = { picking = true }) { Text(stringResource(R.string.add_ingredient)) }
        OutlinedTextField(steps, { steps = it }, label = { Text(stringResource(R.string.steps_one_per_line)) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(tips, { tips = it }, label = { Text(stringResource(R.string.flavour_tips)) }, modifier = Modifier.fillMaxWidth())
        if (inUse) Text(stringResource(R.string.recipe_in_use), color = MaterialTheme.colorScheme.error)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = name.isNotBlank() && rows.isNotEmpty() && rows.all { parseNumber(it.grams)?.let { g -> g > 0 } == true },
                onClick = {
                    val now = System.currentTimeMillis()
                    val recipe = (original ?: Recipe(id = id, name = "", servings = 1.0)).copy(
                        name = name.trim(), servings = node.servings, cookedWeightG = node.cookedWeightG,
                        cuisine = cuisine.trim().ifBlank { null }, prepMinutes = prep.trim().toIntOrNull(),
                        steps = steps.lines().map { it.trim() }.filter { it.isNotEmpty() },
                        flavourTips = tips.lines().map { it.trim() }.filter { it.isNotEmpty() },
                        updatedAt = now,
                    )
                    val ings = rows.mapIndexed { i, r ->
                        RecipeIngredient(recipeId = id, foodId = r.foodId, subRecipeId = r.subRecipeId, grams = parseNumber(r.grams) ?: 0.0, position = i)
                    }
                    scope.launch {
                        db.withTransaction {
                            dao.upsertRecipe(recipe)
                            dao.deleteIngredients(id)
                            dao.insertIngredients(ings)
                        }
                        onDone()
                    }
                },
            ) { Text(stringResource(R.string.save)) }
            original?.let { o ->
                OutlinedButton(onClick = {
                    scope.launch {
                        try {
                            dao.deleteRecipe(o)
                            onDone()
                        } catch (e: android.database.sqlite.SQLiteConstraintException) {
                            inUse = true // used inside another recipe or a saved meal
                        }
                    }
                }) { Text(stringResource(R.string.delete)) }
            }
        }
    }

    if (picking) {
        IngredientPicker(
            book = book,
            excludeRecipe = { other -> Recipes.wouldCycle(id, other, book.nodes + (id to node)) },
            onDismiss = { picking = false },
            onPick = { foodId, subId, label ->
                rows.add(IngRow(foodId, subId, label, "100"))
                picking = false
            },
        )
    }
}

/** Search foods and recipes to add as an ingredient; recipes that would create a cycle are hidden. */
@Composable
private fun IngredientPicker(
    book: RecipeBook,
    excludeRecipe: (String) -> Boolean,
    onDismiss: () -> Unit,
    onPick: (foodId: String?, subRecipeId: String?, label: String) -> Unit,
) {
    var q by remember { mutableStateOf("") }
    val needle = q.trim().lowercase()
    val recipes = book.recipes.filter { !excludeRecipe(it.id) && it.name.lowercase().contains(needle) }
    val foods = book.foods.values.filter { listOfNotNull(it.name, it.brand).joinToString(" ").lowercase().contains(needle) }.sortedBy { it.name }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_ingredient)) },
        text = {
            Column {
                OutlinedTextField(q, { q = it }, label = { Text(stringResource(R.string.search_foods)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(recipes, key = { "r" + it.id }) { r ->
                        Text(
                            stringResource(R.string.recipe_prefix, r.name),
                            Modifier.fillMaxWidth().clickable { onPick(null, r.id, r.name) }.padding(vertical = 10.dp),
                        )
                        HorizontalDivider()
                    }
                    items(foods, key = { "f" + it.id }) { f ->
                        Text(f.name, Modifier.fillMaxWidth().clickable { onPick(f.id, null, f.name) }.padding(vertical = 10.dp))
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Log a recipe by servings, or by grams when the cooked weight is known. */
@Composable
fun RecipeAmountDialog(recipe: Recipe, totals: RecipeTotals, onDismiss: () -> Unit, onSave: (servings: Double?, grams: Double?) -> Unit) {
    var byGrams by remember { mutableStateOf(false) }
    var amount by remember { mutableStateOf("1") }
    val v = parseNumber(amount)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(recipe.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (recipe.cookedWeightG != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        androidx.compose.material3.FilterChip(!byGrams, onClick = { byGrams = false; amount = "1" }, label = { Text(stringResource(R.string.servings)) })
                        androidx.compose.material3.FilterChip(byGrams, onClick = { byGrams = true; amount = "250" }, label = { Text("g") })
                    }
                }
                NumberField(stringResource(if (byGrams) R.string.grams else R.string.servings), amount, { amount = it })
                v?.let {
                    val m = if (byGrams) Nutrition.forGrams(totals.per100, it) else totals.perServing * it
                    Text(stringResource(R.string.entry_macros, Nutrition.fmt(m.kcal), Nutrition.fmt(m.protein)))
                }
            }
        },
        confirmButton = {
            Button(enabled = v != null && v > 0, onClick = { if (byGrams) onSave(null, v) else onSave(v, null) }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
