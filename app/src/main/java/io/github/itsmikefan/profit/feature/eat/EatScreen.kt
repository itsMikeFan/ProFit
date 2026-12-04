package io.github.itsmikefan.profit.feature.eat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import io.github.itsmikefan.profit.ui.theme.ProFitCard
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.itsmikefan.profit.R
import io.github.itsmikefan.profit.ui.theme.LocalPalette
import io.github.itsmikefan.profit.ui.theme.carbs
import io.github.itsmikefan.profit.ui.theme.fat
import io.github.itsmikefan.profit.ui.theme.protein
import io.github.itsmikefan.profit.core.Macros
import io.github.itsmikefan.profit.core.Nutrition
import io.github.itsmikefan.profit.data.FoodLogEntry
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter

/** Over target shows amber, not red: a bulk often runs over. */
val Over: Color @Composable get() = LocalPalette.current.caution
private val DAY = DateTimeFormatter.ofPattern("EEE d MMM")

@Composable
fun slotName(slot: String): String = stringResource(
    when (slot) {
        "breakfast" -> R.string.slot_breakfast
        "lunch" -> R.string.slot_lunch
        "preworkout" -> R.string.slot_preworkout
        "dinner" -> R.string.slot_dinner
        else -> R.string.slot_snack
    }
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EatScreen(vm: EatViewModel, onAdd: (slot: String) -> Unit, onFoods: () -> Unit, onRecipes: () -> Unit) {
    val date by vm.date.collectAsStateWithLifecycle()
    val log by vm.log.collectAsStateWithLifecycle()
    val target by vm.target.collectAsStateWithLifecycle()
    val week by vm.weekAverage.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<FoodLogEntry?>(null) }
    var quickSlot by remember { mutableStateOf<String?>(null) }
    var saveMealSlot by remember { mutableStateOf<String?>(null) }
    val deleted = stringResource(R.string.entry_deleted)
    val undo = stringResource(R.string.undo)
    val total = log.fold(Macros.ZERO) { a, e -> a + e.macros() }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { vm.shiftDay(-1) }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.previous_day)) }
                    Text(
                        if (date == vm.today) stringResource(R.string.today) else date.format(DAY),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { vm.shiftDay(1) }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(R.string.next_day)) }
                }
            }
            item { target?.let { TotalsCard(total, it.macros(), week) } }
            SLOTS.forEach { slot ->
                val entries = log.filter { it.slot == slot }
                item(key = "h-$slot") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(slotName(slot), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        if (entries.isNotEmpty()) {
                            Text(
                                stringResource(R.string.kcal_value, Nutrition.fmt(entries.sumOf { it.kcal })),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        IconButton(onClick = { onAdd(slot) }) { Icon(Icons.Rounded.Add, stringResource(R.string.add_food_to, slotName(slot))) }
                    }
                }
                items(entries, key = { it.id }) { e ->
                    Row(
                        Modifier.fillMaxWidth().combinedClickable(
                            onClick = { if (e.grams != null) editing = e },
                            onLongClick = {
                                vm.delete(e)
                                scope.launch { if (snackbar.showSnackbar(deleted, undo) == SnackbarResult.ActionPerformed) vm.restore(e) }
                            },
                        ).padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(e.label, style = MaterialTheme.typography.bodyLarge)
                            val amount = e.grams?.let { "${Nutrition.fmt(it)} g" } ?: e.servings?.let { stringResource(R.string.servings_value, Nutrition.fmt(it)) }
                            amount?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        }
                        Text(
                            stringResource(R.string.entry_macros, Nutrition.fmt(e.kcal), Nutrition.fmt(e.protein)),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                if (entries.any { it.foodId != null || it.recipeId != null }) item(key = "s-$slot") {
                    TextButton(onClick = { saveMealSlot = slot }) { Text(stringResource(R.string.save_as_meal)) }
                }
                item(key = "d-$slot") { HorizontalDivider() }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { vm.copyPreviousDay() }) { Text(stringResource(R.string.copy_yesterday)) }
                    OutlinedButton(onClick = { quickSlot = "snack" }) { Text(stringResource(R.string.quick_add)) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onFoods) { Text(stringResource(R.string.my_foods)) }
                    TextButton(onClick = onRecipes) { Text(stringResource(R.string.recipes)) }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    editing?.let { e ->
        GramsDialog(
            title = e.label,
            initial = e.grams ?: 100.0,
            onDismiss = { editing = null },
            onSave = { vm.changeGrams(e, it); editing = null },
        )
    }
    saveMealSlot?.let { slot ->
        var name by remember(slot) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { saveMealSlot = null },
            title = { Text(stringResource(R.string.save_as_meal)) },
            text = { androidx.compose.material3.OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.name)) }, singleLine = true) },
            confirmButton = {
                androidx.compose.material3.Button(enabled = name.isNotBlank(), onClick = { vm.saveSlotAsMeal(slot, name.trim()); saveMealSlot = null }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = { TextButton(onClick = { saveMealSlot = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    quickSlot?.let { slot ->
        QuickAddDialog(slot, onDismiss = { quickSlot = null }) { label, m, s -> vm.quickAdd(label, m, s); quickSlot = null }
    }
}

@Composable
private fun TotalsCard(total: Macros, target: Macros, week: Macros?) {
    ProFitCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center) {
                val over = total.kcal > target.kcal
                CircularProgressIndicator(
                    progress = { (total.kcal / target.kcal).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.size(96.dp),
                    strokeWidth = 8.dp,
                    color = if (over) Over else MaterialTheme.colorScheme.primary,
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(Nutrition.fmt(total.kcal), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text("/ ${Nutrition.fmt(target.kcal)} kcal", style = MaterialTheme.typography.labelSmall)
                    if (over) Text(stringResource(R.string.over), style = MaterialTheme.typography.labelSmall, color = Over)
                }
            }
            Column(Modifier.padding(start = 16.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val palette = LocalPalette.current
                MacroBar(stringResource(R.string.protein), total.protein, target.protein, palette.protein)
                MacroBar(stringResource(R.string.carbs), total.carbs, target.carbs, palette.carbs)
                MacroBar(stringResource(R.string.fat), total.fat, target.fat, palette.fat)
                week?.let {
                    Text(
                        stringResource(R.string.week_average, Nutrition.fmt(it.kcal), Nutrition.fmt(it.protein)),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun MacroBar(label: String, value: Double, target: Double, color: Color) {
    Column {
        Row {
            Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(60.dp))
            Text("${Nutrition.fmt(value)} / ${Nutrition.fmt(target)} g", style = MaterialTheme.typography.labelMedium)
            // Colour alone isn't enough to signal "over" (and High Contrast's accent is the same yellow).
            if (value > target) Text(" · " + stringResource(R.string.over), style = MaterialTheme.typography.labelMedium, color = Over)
        }
        LinearProgressIndicator(
            progress = { if (target > 0) (value / target).toFloat().coerceIn(0f, 1f) else 0f },
            color = if (value > target) Over else color,
            trackColor = color.copy(alpha = 0.2f),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
