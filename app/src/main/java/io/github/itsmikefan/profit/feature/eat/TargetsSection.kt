package io.github.itsmikefan.profit.feature.eat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.itsmikefan.profit.R
import io.github.itsmikefan.profit.core.Macros
import io.github.itsmikefan.profit.core.Nutrition

/** Settings block for the daily kcal and macro targets. Saving starts a new target from today. */
@Composable
fun TargetsSection(vm: EatViewModel) {
    val target by vm.target.collectAsStateWithLifecycle()
    var kcal by remember { mutableStateOf("") }
    var p by remember { mutableStateOf("") }
    var c by remember { mutableStateOf("") }
    var f by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(false) }
    LaunchedEffect(target?.id) {
        target?.let {
            kcal = Nutrition.fmt(it.kcal); p = Nutrition.fmt(it.protein); c = Nutrition.fmt(it.carbs); f = Nutrition.fmt(it.fat)
        }
    }
    val values = listOf(kcal, p, c, f).map(::parseNumber)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.daily_targets), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NumberField(stringResource(R.string.kcal), kcal, { kcal = it; saved = false }, Modifier.weight(1f))
            NumberField(stringResource(R.string.protein_g), p, { p = it; saved = false }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NumberField(stringResource(R.string.carbs_g), c, { c = it; saved = false }, Modifier.weight(1f))
            NumberField(stringResource(R.string.fat_g), f, { f = it; saved = false }, Modifier.weight(1f))
        }
        Button(
            enabled = values.all { it != null && it >= 0 },
            onClick = {
                vm.saveTarget(Macros(values[0]!!, values[1]!!, values[2]!!, values[3]!!))
                saved = true
            },
        ) { Text(stringResource(R.string.save)) }
        if (saved) Text(stringResource(R.string.targets_saved), style = MaterialTheme.typography.bodySmall)
    }
}
