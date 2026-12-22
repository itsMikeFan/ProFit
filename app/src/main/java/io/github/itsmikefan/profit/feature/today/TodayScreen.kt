package io.github.itsmikefan.profit.feature.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.itsmikefan.profit.data.DayWithExercises
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.itsmikefan.profit.R
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import io.github.itsmikefan.profit.ui.theme.LocalPalette
import io.github.itsmikefan.profit.ui.theme.ProFitCard
import io.github.itsmikefan.profit.feature.body.WeightCard
import io.github.itsmikefan.profit.feature.game.GameViewModel
import io.github.itsmikefan.profit.feature.game.StreakStrip
import io.github.itsmikefan.profit.feature.train.DayCard
import io.github.itsmikefan.profit.feature.train.Loading
import io.github.itsmikefan.profit.feature.train.PlanViewModel
import io.github.itsmikefan.profit.feature.train.WorkoutsButton
import io.github.itsmikefan.profit.feature.train.weekdayName

@Composable
fun TodayScreen(vm: PlanViewModel, game: GameViewModel, onOpenSession: (String) -> Unit, onWorkouts: () -> Unit, onExercise: (String) -> Unit, onProfile: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val s = state ?: return Loading()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StreakStrip(game, onProfile)
        WeightCard()
        s.todayWorkout?.let { (session, workout) ->
            WorkoutCard(workout.day.name, session.finishedAt != null) { onOpenSession(session.id) }
            // One workout at a time: the plan comes back once this one is finished or deleted.
            if (session.finishedAt == null) {
                DayCard(workout, null, s, onExercise)
                return@Column
            }
        }
        val next = s.next
        if (next == null) {
            Text(stringResource(R.string.no_workout_scheduled), style = MaterialTheme.typography.titleMedium)
            WorkoutsButton(onWorkouts)
            return@Column
        }
        val (nextDay, nextDate) = next
        val current = s.todayPlanned
        val catchUp: @Composable () -> Unit = {
            if (current == null && s.missed.isNotEmpty()) {
                MissedCard(s.missed.map { (d, date) -> d.day.name to weekdayName(date.dayOfWeek.value) }) { i ->
                    scope.launch { onOpenSession(vm.start(s, s.missed[i].first)) }
                }
            }
        }
        if (nextDate != s.today && current == null) {
            catchUp()
            RestDayCard(nextDay.day.name, weekdayName(nextDate.dayOfWeek.value)) { scope.launch { onOpenSession(vm.start(s, nextDay)) } }
            WorkoutsButton(onWorkouts)
            DayCard(nextDay, s.ruleFor(s.weekOf(nextDate)), s, onExercise)
            return@Column
        }
        // A session already open today (even on a rest day) wins over the next scheduled day.
        val day = current?.dayId?.let { id -> s.days.firstOrNull { it.day.id == id } } ?: nextDay
        val week = current?.weekNumber ?: s.week
        val rule = s.ruleFor(week)
        ProFitCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.next_workout, week, day.day.name, stringResource(R.string.today)),
                    style = MaterialTheme.typography.headlineSmall,
                )
                rule?.message?.let {
                    val deload = rule.type == "deload"
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (deload) Icon(Icons.Rounded.Info, null, tint = LocalPalette.current.caution, modifier = Modifier.size(18.dp))
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = if (deload) LocalPalette.current.caution else Color.Unspecified)
                    }
                }
                s.plan.warmupNote?.let {
                    Text(stringResource(R.string.warmup, it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                when {
                    current == null -> {
                        Button(
                            onClick = { scope.launch { onOpenSession(vm.start(s, day)) } },
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                        ) { Text(stringResource(R.string.start_workout)) }
                        val others = s.days.filter { it.day.id != day.day.id }
                        if (others.isNotEmpty()) {
                            var swapping by remember { mutableStateOf(false) }
                            TextButton(onClick = { swapping = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                Icon(Icons.Rounded.SwapHoriz, null, modifier = Modifier.size(20.dp))
                                Text(stringResource(R.string.swap_workout), Modifier.padding(start = 8.dp))
                            }
                            if (swapping) SwapDialog(others, onDismiss = { swapping = false }) { picked ->
                                swapping = false
                                scope.launch { onOpenSession(vm.start(s, picked)) }
                            }
                        }
                    }
                    current.finishedAt == null -> Button(
                        onClick = { onOpenSession(current.id) },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                    ) { Text(stringResource(R.string.resume_workout)) }
                    else -> DoneButton { onOpenSession(current.id) }
                }
            }
        }
        WorkoutsButton(onWorkouts)
        catchUp()
        DayCard(day, rule, s, onExercise)
    }
}

/** Today's workout from outside the plan (home, full body or the user's own): resume it, or look back at it. */
@Composable
private fun WorkoutCard(name: String, finished: Boolean, onOpen: () -> Unit) {
    ProFitCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(name, style = MaterialTheme.typography.headlineSmall)
            if (finished) DoneButton(onOpen)
            else Button(onClick = onOpen, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text(stringResource(R.string.resume_workout)) }
        }
    }
}

@Composable
private fun DoneButton(onOpen: () -> Unit) {
    OutlinedButton(onClick = onOpen, modifier = Modifier.fillMaxWidth().height(56.dp)) {
        Icon(Icons.Rounded.CheckCircle, null, tint = LocalPalette.current.confirmed, modifier = Modifier.size(20.dp))
        Text(stringResource(R.string.workout_done_today), Modifier.padding(start = 8.dp))
    }
}

/** Plan days missed earlier this week; any of them can be done today instead (same week, same rules). */
@Composable
private fun MissedCard(missed: List<Pair<String, String>>, onDoToday: (Int) -> Unit) {
    ProFitCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.missed_this_week), style = MaterialTheme.typography.titleMedium)
            missed.forEachIndexed { i, (name, weekday) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(name, style = MaterialTheme.typography.bodyLarge)
                        Text(weekday, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedButton(onClick = { onDoToday(i) }, modifier = Modifier.height(48.dp)) {
                        Text(stringResource(R.string.do_it_today))
                    }
                }
            }
        }
    }
}

/**
 * Do another plan day today instead (JOHNNY asked 2026-12-21: "Lower on an Upper day"). The session gets the
 * picked day's id and this week's rules, so the skipped day shows under "Missed this week" from tomorrow.
 */
@Composable
private fun SwapDialog(days: List<DayWithExercises>, onDismiss: () -> Unit, onPick: (DayWithExercises) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.SwapHoriz, null) },
        title = { Text(stringResource(R.string.swap_workout_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                days.forEach { d ->
                    TextButton(onClick = { onPick(d) }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(d.day.name, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                stringResource(R.string.swap_workout_planned, weekdayName(d.day.weekday)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Shown on days with nothing scheduled, so Sunday does not offer Monday's workout as today's. */
@Composable
private fun RestDayCard(nextName: String, nextWhen: String, onTrainAnyway: () -> Unit) {
    ProFitCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Bedtime, null, tint = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.rest_day), style = MaterialTheme.typography.headlineSmall)
            }
            Text(stringResource(R.string.rest_day_body, nextName, nextWhen), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = onTrainAnyway, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Text(stringResource(R.string.train_anyway, nextName))
            }
        }
    }
}
