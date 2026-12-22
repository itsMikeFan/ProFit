package io.github.itsmikefan.profit.feature.train

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import io.github.itsmikefan.profit.ui.theme.ProFitCard
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.itsmikefan.profit.R
import io.github.itsmikefan.profit.ui.theme.LocalPalette
import io.github.itsmikefan.profit.ui.theme.muscle
import io.github.itsmikefan.profit.core.Program
import io.github.itsmikefan.profit.data.DayWithExercises
import io.github.itsmikefan.profit.data.PlannedExerciseWithExercise
import io.github.itsmikefan.profit.data.WeekRule
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun TrainScreen(vm: PlanViewModel, onWorkouts: () -> Unit, onExercise: (String) -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state ?: return Loading()
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(s.plan.name, style = MaterialTheme.typography.titleLarge)
            Text(
                if (s.round > 1) stringResource(R.string.week_of_round, s.week, s.round, s.blockWeek, s.plan.weeks)
                else stringResource(R.string.week_of, s.week, s.plan.weeks),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        item { WeekStrip(s) }
        item { WorkoutsButton(onWorkouts) }
        s.rule?.message?.let { msg -> item { Text(msg, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) } }
        items(s.days, key = { it.day.id }) { day -> DayCard(day, s.rule, s, onExercise) }
    }
}

@Composable
fun Loading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

@Composable
private fun WeekStrip(s: PlanState) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        (1..s.plan.weeks).forEach { w ->
            // The strip shows the current round of the block.
            val deload = s.ruleFor(w)?.type == "deload"
            val colors = MaterialTheme.colorScheme
            val bg = when {
                w == s.blockWeek -> colors.primary
                w < s.blockWeek -> colors.primaryContainer
                else -> colors.surfaceVariant
            }
            Box(
                Modifier.weight(1f).height(28.dp).clip(CircleShape).background(bg),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (deload) "D" else "$w",
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        w == s.blockWeek -> colors.onPrimary
                        deload -> LocalPalette.current.caution
                        else -> colors.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
fun DayCard(day: DayWithExercises, rule: WeekRule?, s: PlanState, onExercise: (String) -> Unit) {
    ProFitCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                if (day.day.weekday == 0) day.day.name else "${day.day.name} · ${weekdayName(day.day.weekday)}",
                style = MaterialTheme.typography.titleMedium,
            )
            day.exercises.forEach { PlannedRow(it, rule, s, onExercise) }
        }
    }
}

@Composable
private fun PlannedRow(item: PlannedExerciseWithExercise, rule: WeekRule?, s: PlanState, onExercise: (String) -> Unit) {
    val p = item.planned
    Row(Modifier.fillMaxWidth().clickable { onExercise(item.exercise.id) }, verticalAlignment = Alignment.CenterVertically) {
        if (p.supersetGroup != null) {
            Box(Modifier.size(width = 4.dp, height = 56.dp).background(MaterialTheme.colorScheme.primary))
            Box(Modifier.width(6.dp))
        }
        ExerciseThumbnail(item.exercise)
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            val alts = p.alternatives.mapNotNull { s.exercises[it]?.name }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(LocalPalette.current.muscle(item.exercise.primaryMuscles.firstOrNull())))
                Text(
                    (listOf(item.exercise.name) + alts).joinToString(stringResource(R.string.or_separator)),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Text(targetText(p.sets, p.repMin, p.repMax, p.rirMin, p.rirMax, rule), style = MaterialTheme.typography.bodySmall)
            p.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}


/** "4 × 5–8 @ 2 RIR", with deload weeks halving sets and overriding RIR. */
fun targetText(sets: Int, repMin: Int, repMax: Int, rirMin: Int, rirMax: Int, rule: WeekRule?): String {
    val n = rule?.let { Program.setsForWeek(sets, it.setFactor) } ?: sets
    val rir = rule?.rirOverride ?: if (rirMin == rirMax) "$rirMin" else "$rirMin–$rirMax"
    return "$n × $repMin–$repMax @ $rir RIR"
}

fun weekdayName(isoDay: Int): String = DayOfWeek.of(isoDay).getDisplayName(TextStyle.FULL, Locale.getDefault())
