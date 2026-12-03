package io.github.itsmikefan.profit.feature.eat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.itsmikefan.profit.R
import io.github.itsmikefan.profit.core.Macros
import io.github.itsmikefan.profit.core.Nutrition
import io.github.itsmikefan.profit.data.FoodUnit
import io.github.itsmikefan.profit.feature.session.Stepper

/** Parses "12", "12.5" or "12,5"; null when empty or not a number. */
fun parseNumber(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()

@Composable
fun NumberField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        isError = value.isNotBlank() && parseNumber(value) == null,
        modifier = modifier,
    )
}

@Composable
fun GramsDialog(title: String, initial: Double, onDismiss: () -> Unit, onSave: (Double) -> Unit) {
    var text by remember { mutableStateOf(Nutrition.fmt(initial)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { NumberField(stringResource(R.string.grams), text, { text = it }) },
        confirmButton = {
            Button(onClick = { parseNumber(text)?.takeIf { it > 0 }?.let(onSave) }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/**
 * Amount picker: a stepper on the chosen unit (grams or a named portion) with a live macro preview.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AmountDialog(
    name: String,
    per100: Macros,
    units: List<FoodUnit>,
    onDismiss: () -> Unit,
    onSave: (grams: Double) -> Unit,
) {
    // null = grams
    var unit by remember { mutableStateOf(units.firstOrNull()) }
    var amount by remember { mutableStateOf(if (units.isEmpty()) 100.0 else 1.0) }
    val grams = unit?.let { it.grams * amount } ?: amount
    val m = Nutrition.forGrams(per100, grams)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(unit == null, onClick = { if (unit != null) { amount = grams; unit = null } }, label = { Text("g") })
                    units.forEach { u ->
                        FilterChip(unit == u, onClick = { if (unit != u) { amount = 1.0; unit = u } }, label = { Text(u.label) })
                    }
                }
                val step = if (unit == null) 10.0 else 0.5
                Stepper(
                    text = Nutrition.fmt(amount),
                    onMinus = { amount = (amount - step).coerceAtLeast(step) },
                    onPlus = { amount += step },
                    onTapValue = {},
                    minusLabel = stringResource(R.string.less),
                    plusLabel = stringResource(R.string.more),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(R.string.amount_preview, Nutrition.fmt(grams), Nutrition.fmt(m.kcal), Nutrition.fmt(m.protein), Nutrition.fmt(m.carbs), Nutrition.fmt(m.fat)),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        confirmButton = { Button(onClick = { onSave(grams) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickAddDialog(initialSlot: String, onDismiss: () -> Unit, onSave: (String, Macros, String) -> Unit) {
    var label by remember { mutableStateOf("") }
    var kcal by remember { mutableStateOf("") }
    var p by remember { mutableStateOf("") }
    var c by remember { mutableStateOf("") }
    var f by remember { mutableStateOf("") }
    var slot by remember { mutableStateOf(initialSlot) }
    val k = parseNumber(kcal)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.quick_add)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(label, { label = it }, label = { Text(stringResource(R.string.label)) }, singleLine = true)
                NumberField(stringResource(R.string.kcal), kcal, { kcal = it })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NumberField(stringResource(R.string.protein_g), p, { p = it }, Modifier.weight(1f))
                    NumberField(stringResource(R.string.carbs_g), c, { c = it }, Modifier.weight(1f))
                    NumberField(stringResource(R.string.fat_g), f, { f = it }, Modifier.weight(1f))
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    SLOTS.forEach { s -> FilterChip(slot == s, onClick = { slot = s }, label = { Text(slotName(s)) }) }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = k != null && k >= 0,
                onClick = {
                    onSave(
                        label.ifBlank { "Quick add" },
                        Macros(k ?: 0.0, parseNumber(p) ?: 0.0, parseNumber(c) ?: 0.0, parseNumber(f) ?: 0.0),
                        slot,
                    )
                },
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
