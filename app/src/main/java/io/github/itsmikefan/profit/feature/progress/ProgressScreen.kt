package io.github.itsmikefan.profit.feature.progress

import io.github.itsmikefan.profit.feature.game.GameViewModel
import io.github.itsmikefan.profit.feature.game.ProfileCard
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.itsmikefan.profit.ProFitApplication
import io.github.itsmikefan.profit.R
import io.github.itsmikefan.profit.ui.theme.LocalPalette
import io.github.itsmikefan.profit.ui.theme.muscle
import io.github.itsmikefan.profit.core.Program
import io.github.itsmikefan.profit.core.Workout
import io.github.itsmikefan.profit.feature.body.WeightProgress
import io.github.itsmikefan.profit.feature.eat.EatViewModel
import io.github.itsmikefan.profit.feature.train.PlanViewModel
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val DAY = DateTimeFormatter.ofPattern("EEE d MMM")

/** Research-doc target: 12–16 hard sets per muscle per week. */
private const val SET_TARGET_MIN = 12
private const val SET_TARGET_MAX = 16

@Composable
fun ProgressScreen(plan: PlanViewModel, eat: EatViewModel, game: GameViewModel, onSession: (String) -> Unit, onExercise: (String) -> Unit, onProfile: () -> Unit) {
    val db = (LocalContext.current.applicationContext as ProFitApplication).db
    val monday = remember { Program.weekStart(Program.gymDate(LocalDateTime.now())) }
    val muscles by remember { db.sessions().muscleRows(monday, monday.plusDays(6)) }.collectAsStateWithLifecycle(emptyList())
    val sessions by remember { db.sessions().sessionRows() }.collectAsStateWithLifecycle(emptyList())
    val trained by remember { db.sessions().trainedExercises() }.collectAsStateWithLifecycle(emptyList())
    val planState by plan.state.collectAsStateWithLifecycle()
    val perMuscle = Workout.setsPerMuscle(muscles.map { it.primaryMuscles to it.secondaryMuscles })
        .toList().sortedByDescending { it.second }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { ProfileCard(game, onProfile) }
        item { WeightProgress(planState?.plan?.startDate, eat) }
        item { Text(stringResource(R.string.sets_per_muscle), style = MaterialTheme.typography.titleMedium) }
        if (perMuscle.isEmpty()) item { Text(stringResource(R.string.no_sets_this_week), style = MaterialTheme.typography.bodyMedium) }
        items(perMuscle, key = { it.first }) { (muscle, sets) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(muscle, Modifier.width(110.dp), style = MaterialTheme.typography.bodyMedium)
                val color = LocalPalette.current.muscle(muscle)
                LinearProgressIndicator(
                    progress = { (sets / SET_TARGET_MAX).toFloat().coerceIn(0f, 1f) },
                    color = color,
                    trackColor = color.copy(alpha = 0.2f),
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                )
                Text(
                    stringResource(R.string.sets_of_target, Workout.formatKg(sets), SET_TARGET_MIN, SET_TARGET_MAX),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (trained.isNotEmpty()) {
            item { Text(stringResource(R.string.strength_by_exercise), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp)) }
            items(trained, key = { "ex-" + it.id }) { ex ->
                Text(
                    ex.name,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.fillMaxWidth().clickable { onExercise(ex.id) }.padding(vertical = 10.dp),
                )
                HorizontalDivider()
            }
        }
        item { Text(stringResource(R.string.past_workouts), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp)) }
        if (sessions.isEmpty()) item { Text(stringResource(R.string.no_workouts_yet), style = MaterialTheme.typography.bodyMedium) }
        items(sessions, key = { "s-" + it.session.id }) { row ->
            Column(Modifier.fillMaxWidth().clickable { onSession(row.session.id) }.padding(vertical = 10.dp)) {
                Text(
                    listOfNotNull(row.session.date.format(DAY), row.dayName, row.session.weekNumber?.let { "W$it" }).joinToString(" · "),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(stringResource(R.string.sets_count, row.setCount), style = MaterialTheme.typography.bodySmall)
            }
            HorizontalDivider()
        }
    }
}
