package io.github.itsmikefan.profit.feature.body

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import io.github.itsmikefan.profit.ui.theme.ProFitCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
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
import io.github.itsmikefan.profit.ProFitApplication
import io.github.itsmikefan.profit.R
import io.github.itsmikefan.profit.core.Body
import io.github.itsmikefan.profit.core.Macros
import io.github.itsmikefan.profit.core.Program
import io.github.itsmikefan.profit.data.BodyWeight
import io.github.itsmikefan.profit.feature.eat.EatViewModel
import io.github.itsmikefan.profit.feature.eat.NumberField
import io.github.itsmikefan.profit.feature.eat.parseNumber
import io.github.itsmikefan.profit.feature.session.Stepper
import io.github.itsmikefan.profit.ui.chart.WeightChart
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.roundToInt

private fun kg(v: Double) = "%.1f kg".format(v)

/** Today card: last weigh-in and a one-tap Log weight. */
@Composable
fun WeightCard() {
    val db = (LocalContext.current.applicationContext as ProFitApplication).db
    val scope = rememberCoroutineScope()
    val weights by remember { db.body().weights() }.collectAsStateWithLifecycle(emptyList())
    var open by remember { mutableStateOf(false) }
    val today = Program.gymDate(LocalDateTime.now())
    val last = weights.lastOrNull()
    ProFitCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.body_weight), style = MaterialTheme.typography.titleSmall)
                Text(
                    when {
                        last == null -> stringResource(R.string.no_weight_yet)
                        last.date == today -> stringResource(R.string.weight_today, kg(last.kg))
                        else -> stringResource(R.string.weight_last, kg(last.kg))
                    },
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            OutlinedButton(onClick = { open = true }) { Text(stringResource(R.string.log_weight)) }
        }
    }
    if (open) {
        WeightDialog(last?.kg ?: 70.0, onDismiss = { open = false }) { value ->
            open = false
            scope.launch { db.body().logWeight(BodyWeight(date = today, kg = value)) }
        }
    }
}

/** Stepper pre-filled with the last value, 0.1 kg steps; tap the value to type it. */
@Composable
fun WeightDialog(initial: Double, onDismiss: () -> Unit, onSave: (Double) -> Unit) {
    var value by remember { mutableDoubleStateOf((initial * 10).roundToInt() / 10.0) }
    var typing by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    val typed = parseNumber(text)?.takeIf { it in 20.0..400.0 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.log_weight)) },
        text = {
            if (typing) {
                NumberField(stringResource(R.string.weight_kg), text, { text = it }, Modifier.fillMaxWidth())
            } else {
                Stepper(
                    text = kg(value),
                    onMinus = { value = ((value - 0.1) * 10).roundToInt() / 10.0 },
                    onPlus = { value = ((value + 0.1) * 10).roundToInt() / 10.0 },
                    onTapValue = { text = "%.1f".format(value); typing = true },
                    minusLabel = stringResource(R.string.minus_tenth_kg),
                    plusLabel = stringResource(R.string.plus_tenth_kg),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = !typing || typed != null, onClick = { onSave(if (typing) typed!! else value) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Progress tab block: weight chart with the target band and the weekly check-in. */
@Composable
fun WeightProgress(bulkStart: LocalDate?, eat: EatViewModel) {
    val db = (LocalContext.current.applicationContext as ProFitApplication).db
    val weights by remember { db.body().weights() }.collectAsStateWithLifecycle(emptyList())
    val target by eat.target.collectAsStateWithLifecycle()
    var applied by remember { mutableStateOf(false) }
    val points = weights.map { it.date to it.kg }
    val today = Program.gymDate(LocalDateTime.now())
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.body_weight), style = MaterialTheme.typography.titleMedium)
        if (points.isEmpty()) {
            Text(stringResource(R.string.no_weight_yet), style = MaterialTheme.typography.bodyMedium)
            return@Column
        }
        val start = bulkStart ?: points.first().first
        val startWeight = points.firstOrNull { it.first >= start } ?: points.first()
        WeightChart(points.takeLast(120), startWeight, ::kg, Modifier.fillMaxWidth())
        Text(stringResource(R.string.weight_chart_legend), style = MaterialTheme.typography.bodySmall)

        Text(stringResource(R.string.weekly_checkin), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
        val gain = { g: Double -> "%+.2f kg".format(g) }
        when (val advice = Body.checkIn(points, today, start)) {
            Body.Advice.NotEnoughData -> Text(stringResource(R.string.checkin_not_enough))
            is Body.Advice.OnTrack -> Text(stringResource(R.string.checkin_on_track, gain(advice.gainPerWeek)))
            is Body.Advice.AddKcal, is Body.Advice.RemoveKcal -> {
                val up = advice is Body.Advice.AddKcal
                val g = if (advice is Body.Advice.AddKcal) advice.gainPerWeek else (advice as Body.Advice.RemoveKcal).gainPerWeek
                Text(stringResource(if (up) R.string.checkin_add else R.string.checkin_remove, gain(g)))
                val t = target
                when {
                    applied -> Text(stringResource(R.string.targets_saved), style = MaterialTheme.typography.bodySmall)
                    t != null -> Button(onClick = {
                        // Carbs absorb the change: 150 kcal = 37.5 g carbs.
                        val d = if (up) 150.0 else -150.0
                        eat.saveTarget(Macros(t.kcal + d, t.protein, (t.carbs + d / 4).coerceAtLeast(0.0), t.fat))
                        applied = true
                    }) { Text(stringResource(if (up) R.string.checkin_apply_add else R.string.checkin_apply_remove)) }
                }
            }
        }
    }
}
