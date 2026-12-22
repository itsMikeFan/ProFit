package io.github.itsmikefan.profit.feature.train

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import io.github.itsmikefan.profit.ProFitApplication
import io.github.itsmikefan.profit.R
import io.github.itsmikefan.profit.core.SlotTargets
import io.github.itsmikefan.profit.core.Workout
import io.github.itsmikefan.profit.data.Exercise
import io.github.itsmikefan.profit.data.PlanDay
import io.github.itsmikefan.profit.data.PlannedExercise
import io.github.itsmikefan.profit.data.WORKOUTS_PLAN_ID
import io.github.itsmikefan.profit.feature.eat.NumberField
import io.github.itsmikefan.profit.feature.session.ExercisePicker
import io.github.itsmikefan.profit.ui.theme.ProFitCard
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID

/** Opens [WorkoutsScreen]; on the Today and Train tabs. */
@Composable
fun WorkoutsButton(onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth().height(48.dp)) {
        Icon(Icons.Rounded.Home, null, modifier = Modifier.size(20.dp))
        Text(stringResource(R.string.workouts_button), Modifier.padding(start = 8.dp))
    }
}

/** Workouts for any day, outside the weekly plan: ready-made ones and the user's own (JOHNNY asked 2026-12-22). */
@Composable
fun WorkoutsScreen(vm: PlanViewModel, onEdit: (String?) -> Unit, onStarted: (String) -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state ?: return Loading()
    val scope = rememberCoroutineScope()
    var starting by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text(stringResource(R.string.workouts_hint), style = MaterialTheme.typography.bodyMedium) }
        item { Button(onClick = { onEdit(null) }) { Text(stringResource(R.string.new_workout)) } }
        items(s.workouts, key = { it.day.id }) { w ->
            ProFitCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(w.day.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                stringResource(R.string.workout_size, w.exercises.size, w.exercises.sumOf { it.planned.sets }),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onEdit(w.day.id) }) { Icon(Icons.Rounded.Edit, stringResource(R.string.edit_workout)) }
                    }
                    Text(w.exercises.joinToString(", ") { it.exercise.name }, style = MaterialTheme.typography.bodyMedium)
                    Button(
                        enabled = !starting,
                        onClick = { starting = true; scope.launch { onStarted(vm.startWorkout(s, w)) } },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) { Text(stringResource(R.string.start)) }
                }
            }
        }
    }
}

/** One exercise being edited. [planned] is its saved slot, null when just added. */
private class SlotRow(val exercise: Exercise, val planned: PlannedExercise?) {
    val key: String = planned?.id ?: UUID.randomUUID().toString()
    var sets by mutableStateOf((planned?.sets ?: 3).toString())
    var repMin by mutableStateOf((planned?.repMin ?: 8).toString())
    var repMax by mutableStateOf((planned?.repMax ?: 12).toString())
    var rest by mutableStateOf((planned?.restMinSec ?: 90).toString())
    val targets: SlotTargets? get() = Workout.parseTargets(sets, repMin, repMax, rest)

    fun toPlanned(dayId: String, position: Int, t: SlotTargets): PlannedExercise {
        val base = planned ?: PlannedExercise(
            id = key, dayId = dayId, exerciseId = exercise.id, position = position, sets = t.sets, repMin = t.repMin, repMax = t.repMax,
            rirMin = 1, rirMax = 2, restMinSec = t.restSec, restMaxSec = t.restSec, supersetGroup = null, alternatives = emptyList(), note = null,
        )
        return base.copy(
            position = position, sets = t.sets, repMin = t.repMin, repMax = t.repMax, restMinSec = t.restSec,
            // A ready-made range like 60–90 s stays unless the rest was changed.
            restMaxSec = if (t.restSec == base.restMinSec) base.restMaxSec else t.restSec,
            updatedAt = System.currentTimeMillis(),
        )
    }
}

/** Name, exercises and their targets. [dayId] null = new. */
@Composable
fun WorkoutEditScreen(vm: PlanViewModel, dayId: String?, onDone: () -> Unit) {
    val profit = LocalContext.current.applicationContext as ProFitApplication
    val state by vm.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var original by remember { mutableStateOf<PlanDay?>(null) }
    var name by remember { mutableStateOf("") }
    val rows = remember { mutableStateListOf<SlotRow>() }
    var picking by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(dayId) {
        if (dayId == null) return@LaunchedEffect
        val w = vm.state.filterNotNull().first().workouts.firstOrNull { it.day.id == dayId } ?: return@LaunchedEffect onDone()
        original = w.day
        name = w.day.name
        rows.clear()
        rows.addAll(w.exercises.map { SlotRow(it.exercise, it.planned) })
    }
    val s = state
    if (s == null || (dayId != null && original == null)) return Loading()

    fun save() {
        val id = original?.id ?: UUID.randomUUID().toString()
        val slots = rows.mapIndexed { i, r -> r.toPlanned(id, i, r.targets ?: return) }
        saving = true
        val day = original?.copy(name = name.trim(), updatedAt = System.currentTimeMillis())
            ?: PlanDay(id = id, planId = WORKOUTS_PLAN_ID, name = name.trim(), position = (s.allWorkouts.maxOfOrNull { it.day.position } ?: 0) + 1, weekday = 0)
        scope.launch {
            profit.sessions.saveWorkout(day, slots, rows.map { it.exercise })
            onDone()
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.workout_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        rows.forEachIndexed { i, r ->
            ProFitCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ExerciseThumbnail(r.exercise, size = 40.dp)
                        Text(r.exercise.name, Modifier.weight(1f).padding(start = 10.dp), style = MaterialTheme.typography.titleSmall)
                        IconButton(enabled = i > 0, onClick = { rows.add(i - 1, rows.removeAt(i)) }) {
                            Icon(Icons.Rounded.KeyboardArrowUp, stringResource(R.string.move_up))
                        }
                        IconButton(enabled = i < rows.lastIndex, onClick = { rows.add(i + 1, rows.removeAt(i)) }) {
                            Icon(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.move_down))
                        }
                        IconButton(onClick = { rows.removeAt(i) }) { Icon(Icons.Rounded.Delete, stringResource(R.string.remove_exercise)) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NumberField(stringResource(R.string.target_sets), r.sets, { r.sets = it }, Modifier.weight(1f))
                        NumberField(stringResource(R.string.target_rep_min), r.repMin, { r.repMin = it }, Modifier.weight(1f))
                        NumberField(stringResource(R.string.target_rep_max), r.repMax, { r.repMax = it }, Modifier.weight(1f))
                        NumberField(stringResource(R.string.target_rest), r.rest, { r.rest = it }, Modifier.weight(1f))
                    }
                }
            }
        }
        OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text(stringResource(R.string.add_exercise)) }
        Button(
            enabled = !saving && name.isNotBlank() && rows.isNotEmpty() && rows.all { it.targets != null },
            onClick = ::save,
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text(stringResource(R.string.save)) }
        if (original != null) TextButton(
            onClick = { deleting = true },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) { Text(stringResource(R.string.delete_workout)) }
    }

    if (picking) ExercisePicker(
        title = stringResource(R.string.add_exercise),
        current = null,
        suggested = emptyList(),
        exercises = s.exercises.values.sortedBy { it.name },
        canSaveToPlan = false,
        onDismiss = { picking = false },
        onPick = { e, _ -> picking = false; rows.add(SlotRow(e, null)) },
    )
    original?.takeIf { deleting }?.let { day ->
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(R.string.delete_custom_title, day.name)) },
            text = { Text(stringResource(R.string.delete_custom_body)) },
            confirmButton = {
                TextButton(
                    onClick = { deleting = false; scope.launch { profit.sessions.deleteWorkout(day.id); onDone() } },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
