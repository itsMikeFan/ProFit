package io.github.itsmikefan.profit.feature.eat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import io.github.itsmikefan.profit.core.Macros
import io.github.itsmikefan.profit.core.Nutrition
import io.github.itsmikefan.profit.data.Food
import io.github.itsmikefan.profit.data.FoodUnit
import io.github.itsmikefan.profit.data.FoodWithUnits
import kotlinx.coroutines.launch

@Composable
fun FoodsScreen(onEdit: (String?) -> Unit) {
    val dao = (LocalContext.current.applicationContext as ProFitApplication).db.food()
    val foods by remember { dao.foods() }.collectAsStateWithLifecycle(emptyList())
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
        item { Button(onClick = { onEdit(null) }) { Text(stringResource(R.string.new_food)) } }
        items(foods, key = { it.id }) { f ->
            FoodRow(f) { onEdit(f.id) }
            HorizontalDivider()
        }
    }
}

private class UnitRow(label: String, grams: String) {
    var label by mutableStateOf(label)
    var grams by mutableStateOf(grams)
}

/**
 * Create or edit a food (per 100 g), with named portions. [foodId] null = new.
 * [draft] pre-fills a new food (an Open Food Facts result) for the user to confirm or correct.
 */
@Composable
fun FoodEditScreen(
    foodId: String?,
    initialBarcode: String? = null,
    draft: FoodWithUnits? = null,
    onSaved: (String) -> Unit = {},
    onDone: () -> Unit,
) {
    val db = (LocalContext.current.applicationContext as ProFitApplication).db
    val dao = db.food()
    val scope = rememberCoroutineScope()
    var original by remember { mutableStateOf<Food?>(null) }
    var name by remember { mutableStateOf("") }
    var brand by remember { mutableStateOf("") }
    var kcal by remember { mutableStateOf("") }
    var p by remember { mutableStateOf("") }
    var c by remember { mutableStateOf("") }
    var f by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf(initialBarcode.orEmpty()) }
    var favourite by remember { mutableStateOf(false) }
    val units = remember { mutableStateListOf<UnitRow>() }
    var inUse by remember { mutableStateOf(false) }

    LaunchedEffect(foodId) {
        val fw = foodId?.let { dao.foodWithUnits(it) } ?: draft ?: return@LaunchedEffect
        if (foodId != null) original = fw.food
        name = fw.food.name
        brand = fw.food.brand.orEmpty()
        kcal = Nutrition.fmt(fw.food.kcal100)
        p = Nutrition.fmt(fw.food.protein100)
        c = Nutrition.fmt(fw.food.carbs100)
        f = Nutrition.fmt(fw.food.fat100)
        barcode = fw.food.barcode.orEmpty()
        favourite = fw.food.isFavourite
        units.clear()
        units.addAll(fw.units.map { UnitRow(it.label, Nutrition.fmt(it.grams)) })
    }

    val macros = listOf(kcal, p, c, f).map(::parseNumber)
    val per100 = if (macros.all { it != null }) Macros(macros[0]!!, macros[1]!!, macros[2]!!, macros[3]!!) else null
    val check = per100?.let(Nutrition::check)
    val canSave = name.isNotBlank() && check != null && check !is Nutrition.Check.Invalid

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(brand, { brand = it }, label = { Text(stringResource(R.string.brand_optional)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Text(stringResource(R.string.per_100g_heading), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NumberField(stringResource(R.string.kcal), kcal, { kcal = it }, Modifier.weight(1f))
            NumberField(stringResource(R.string.protein_g), p, { p = it }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NumberField(stringResource(R.string.carbs_g), c, { c = it }, Modifier.weight(1f))
            NumberField(stringResource(R.string.fat_g), f, { f = it }, Modifier.weight(1f))
        }
        when (check) {
            is Nutrition.Check.Invalid -> Text(
                stringResource(if (check.reason == Nutrition.Reason.Negative) R.string.food_negative else R.string.food_over_100),
                color = MaterialTheme.colorScheme.error,
            )
            is Nutrition.Check.KcalMismatch -> Text(stringResource(R.string.food_kcal_mismatch, Nutrition.fmt(check.expected)), color = Over)
            else -> Unit
        }
        OutlinedTextField(barcode, { barcode = it }, label = { Text(stringResource(R.string.barcode_optional)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(favourite, { favourite = it })
            Text(stringResource(R.string.favourite))
        }
        Text(stringResource(R.string.portions), style = MaterialTheme.typography.titleSmall)
        units.forEachIndexed { i, u ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(u.label, { u.label = it }, label = { Text(stringResource(R.string.portion_label)) }, singleLine = true, modifier = Modifier.weight(1.4f))
                NumberField(stringResource(R.string.grams), u.grams, { u.grams = it }, Modifier.weight(1f))
                IconButton(onClick = { units.removeAt(i) }) { Icon(Icons.Rounded.Delete, stringResource(R.string.delete)) }
            }
        }
        TextButton(onClick = { units.add(UnitRow("", "")) }) { Text(stringResource(R.string.add_portion)) }
        if (inUse) Text(stringResource(R.string.food_in_use), color = MaterialTheme.colorScheme.error)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = canSave,
                onClick = {
                    val m = per100 ?: return@Button
                    val now = System.currentTimeMillis()
                    val food = (original ?: draft?.food ?: Food(name = "", kcal100 = 0.0, protein100 = 0.0, carbs100 = 0.0, fat100 = 0.0, source = "user")).copy(
                        name = name.trim(), brand = brand.trim().ifBlank { null },
                        kcal100 = m.kcal, protein100 = m.protein, carbs100 = m.carbs, fat100 = m.fat,
                        barcode = barcode.trim().ifBlank { null }, isFavourite = favourite, updatedAt = now,
                    )
                    val portions = units.mapNotNull { u ->
                        val g = parseNumber(u.grams)
                        if (u.label.isBlank() || g == null || g <= 0) null else FoodUnit(foodId = food.id, label = u.label.trim(), grams = g)
                    }
                    scope.launch {
                        db.withTransaction {
                            dao.upsertFood(food)
                            dao.deleteUnits(food.id)
                            dao.insertUnits(portions)
                        }
                        onSaved(food.id)
                        onDone()
                    }
                },
            ) { Text(stringResource(R.string.save)) }
            original?.let { o ->
                // Deleting a food never touches past days: log entries keep their own macro snapshot.
                OutlinedButton(onClick = {
                    scope.launch {
                        try {
                            dao.deleteFood(o)
                            onDone()
                        } catch (e: android.database.sqlite.SQLiteConstraintException) {
                            inUse = true // still part of a recipe or saved meal
                        }
                    }
                }) { Text(stringResource(R.string.delete)) }
            }
        }
    }
}
