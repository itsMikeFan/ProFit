package io.github.itsmikefan.profit.feature.exercise

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import io.github.itsmikefan.profit.ProFitApplication
import io.github.itsmikefan.profit.R
import io.github.itsmikefan.profit.core.Body
import io.github.itsmikefan.profit.core.Workout
import io.github.itsmikefan.profit.data.SetEntry
import io.github.itsmikefan.profit.feature.train.Loading
import io.github.itsmikefan.profit.feature.session.LoadingChips
import io.github.itsmikefan.profit.data.MachineLoading
import io.github.itsmikefan.profit.feature.train.imageUrl
import io.github.itsmikefan.profit.ui.chart.LineChart
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private enum class Metric(val label: Int) { E1rm(R.string.metric_e1rm), Heaviest(R.string.metric_heaviest), Volume(R.string.metric_volume) }
private enum class Range(val label: Int, val weeks: Long?) { W4(R.string.range_4w, 4), W12(R.string.range_12w, 12), All(R.string.range_all, null) }

private val DAY = DateTimeFormatter.ofPattern("EEE d MMM")

@Composable
fun ExerciseScreen(exerciseId: String) {
    val db = (LocalContext.current.applicationContext as ProFitApplication).db
    val exercise by remember(exerciseId) { db.training().exercise(exerciseId) }.collectAsStateWithLifecycle(null)
    val history by remember(exerciseId) { db.sessions().exerciseHistory(exerciseId) }.collectAsStateWithLifecycle(emptyList())
    val weighIns by remember { db.body().weights() }.collectAsStateWithLifecycle(emptyList())
    var photo by remember { mutableIntStateOf(0) }
    var metric by remember { mutableStateOf(Metric.E1rm) }
    var range by remember { mutableStateOf(Range.W12) }
    var loading by remember { mutableStateOf<String?>(null) }
    val ex = exercise ?: return Loading()

    // Machines: pin and plate kg don't compare, so the chart and history show one loading (the last one used first).
    val shownLoading = if (MachineLoading.applies(ex)) loading ?: history.firstNotNullOfOrNull { it.loading } ?: MachineLoading.default(ex) else null
    val bodyweights = if (ex.isBodyweight) weighIns.map { it.date to it.kg } else null
    fun bw(date: LocalDate) = bodyweights?.let { Body.weightOn(it, date) }
    fun load(s: SetEntry) = Workout.load(s.weightKg, bw(s.date))
    val working = history.filter { it.type != "warmup" && (shownLoading == null || it.loading == shownLoading) }
    val byDate: List<Pair<LocalDate, List<SetEntry>>> = working.groupBy { it.date }.toList() // newest first
    val cutoff = range.weeks?.let { LocalDate.now().minusWeeks(it) }
    val points = byDate.filter { cutoff == null || !it.first.isBefore(cutoff) }.reversed().map { (date, sets) ->
        date to when (metric) {
            Metric.E1rm -> sets.maxOf { Workout.e1rm(load(it), it.reps) }
            Metric.Heaviest -> sets.maxOf { load(it) }
            Metric.Volume -> Workout.volume(sets.map { it.type to io.github.itsmikefan.profit.core.SetValues(load(it), it.reps) })
        }
    }
    val rests = working.mapNotNull { it.restSeconds }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text(ex.name, style = MaterialTheme.typography.headlineSmall) }
        // Phones (under 480dp wide) keep the full-width photo; tablets and big screens get it capped and centred.
        if (ex.images.isNotEmpty()) item {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                AsyncImage(
                    model = imageUrl(ex.images[photo % ex.images.size]),
                    contentDescription = stringResource(R.string.exercise_photo_hint, ex.name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(12.dp)).clickable { photo++ },
                )
            }
        }
        item {
            Text(
                stringResource(R.string.muscles_line, ex.primaryMuscles.joinToString(), ex.secondaryMuscles.joinToString().ifEmpty { "—" }, ex.equipment),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        shownLoading?.let { item { LoadingChips(it) { picked -> loading = picked } } }
        if (byDate.isNotEmpty()) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Metric.entries.forEach { m -> FilterChip(metric == m, onClick = { metric = m }, label = { Text(stringResource(m.label)) }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Range.entries.forEach { r -> FilterChip(range == r, onClick = { range = r }, label = { Text(stringResource(r.label)) }) }
                }
            }
            item { LineChart(points, format = { "${Workout.formatKg(Math.round(it * 10) / 10.0)} kg" }) }
            if (rests.isNotEmpty()) item {
                Text(stringResource(R.string.typical_rest, Workout.formatSeconds(rests.sorted()[rests.size / 2].toLong())))
            }
            item { Text(stringResource(R.string.history), style = MaterialTheme.typography.titleMedium) }
            items(byDate, key = { it.first.toString() }) { (date, sets) ->
                Text(
                    "${date.format(DAY)}: " + sets.joinToString(", ") { Workout.formatSet(it.weightKg, it.reps, ex.isBodyweight, bw(date)) },
                    style = MaterialTheme.typography.bodyMedium,
                )
                HorizontalDivider()
            }
        }
        if (ex.instructions.isNotEmpty()) {
            item { Text(stringResource(R.string.how_to), style = MaterialTheme.typography.titleMedium) }
            items(ex.instructions) { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}
