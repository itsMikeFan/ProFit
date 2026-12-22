package io.github.itsmikefan.profit.feature.session

import android.Manifest
import android.app.Application
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import io.github.itsmikefan.profit.ui.theme.ProFitCard
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.itsmikefan.profit.R
import androidx.compose.ui.graphics.compositeOver
import io.github.itsmikefan.profit.ui.theme.LocalPalette
import io.github.itsmikefan.profit.core.SetValues
import io.github.itsmikefan.profit.core.Suggestion
import io.github.itsmikefan.profit.core.Workout
import io.github.itsmikefan.profit.data.Exercise
import io.github.itsmikefan.profit.data.MachineLoading
import io.github.itsmikefan.profit.data.SessionCard
import io.github.itsmikefan.profit.data.SetEntry
import io.github.itsmikefan.profit.data.WeekRule
import io.github.itsmikefan.profit.feature.train.ExerciseThumbnail
import io.github.itsmikefan.profit.feature.train.Loading
import io.github.itsmikefan.profit.feature.train.targetText
import io.github.itsmikefan.profit.reminders.Reminders
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SET_TYPES = listOf("normal", "warmup", "drop", "failure")

@Composable
fun SessionScreen(sessionId: String, onFinished: () -> Unit, onExercise: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as Application
    val vm: SessionViewModel = viewModel(key = sessionId) { SessionViewModel(app, sessionId) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    var summary by remember { mutableStateOf<Summary?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val deletedText = stringResource(R.string.set_deleted)
    val savedText = stringResource(R.string.set_saved)
    val undoText = stringResource(R.string.undo)

    // Asked once per session screen so the workout notification with the rest timer can show (Android 13+).
    val context = LocalContext.current
    val askPost = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) RestClock.refresh(context) }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && !Reminders.canPost(context)) askPost.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    // The screen stays on during a session.
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val u = ui ?: return Loading()
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            u.rule?.message?.let { msg ->
                item { Text(msg, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) }
            }
            itemsIndexed(u.cards, key = { _, c -> c.card.card.id }) { index, c ->
                val guide = c.card.planned?.let { p -> restGuide(p.restMinSec, p.restMaxSec) }
                val restTarget = c.card.planned?.restMinSec
                ExerciseCard(
                    ui = c,
                    rule = u.rule,
                    exercises = exercises,
                    onLog = { values, type ->
                        scope.launch {
                            val set = vm.log(c, values, type, guide, restTarget) ?: return@launch
                            val r = snackbar.showSnackbar(savedText, undoText, duration = SnackbarDuration.Short)
                            if (r == SnackbarResult.ActionPerformed) vm.delete(set)
                        }
                        scope.launch {
                            // Superset: jump to the partner card after logging.
                            val group = c.card.planned?.supersetGroup
                            if (group != null) {
                                val partner = (1 until u.cards.size).map { (index + it) % u.cards.size }
                                    .firstOrNull { u.cards[it].card.planned?.supersetGroup == group }
                                if (partner != null) list.animateScrollToItem(partner + if (u.rule?.message != null) 1 else 0)
                            }
                        }
                    },
                    onUpdate = { set, values, type -> vm.update(set, values, type) },
                    onDelete = { set ->
                        vm.delete(set)
                        scope.launch {
                            val r = snackbar.showSnackbar(deletedText, undoText, duration = SnackbarDuration.Short)
                            if (r == SnackbarResult.ActionPerformed) vm.restore(set)
                        }
                    },
                    onSwap = { e, alsoInPlan -> vm.swap(c.card, e, alsoInPlan) },
                    onLoading = { vm.setLoading(c.card, it) },
                    onTimer = { vm.toggleRest(guide, restTarget) },
                    timerRunning = vm.restStartedAt != null,
                    onExercise = onExercise,
                )
            }
            item { Column {
                Button(
                    onClick = { scope.launch { summary = vm.summary() } },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) { Text(stringResource(R.string.finish_workout)) }
                TextButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.delete_workout)) }
            } }
        }
        Column(Modifier.align(Alignment.BottomCenter)) {
            SnackbarHost(snackbar)
            RestBar(vm)
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_workout_title)) },
            text = { Text(stringResource(R.string.delete_workout_body, u.cards.sumOf { c -> c.card.sets.size })) },
            confirmButton = {
                TextButton(
                    onClick = { confirmDelete = false; vm.deleteSession(onFinished) },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    summary?.let { s -> FinishDialog(s, onDismiss = { summary = null }, onSave = { notes, rating -> vm.finish(notes, rating, onFinished) }) }
}

fun restGuide(minSec: Int, maxSec: Int): String =
    if (minSec == maxSec) "${Workout.formatKg(Math.round(minSec / 0.6) / 100.0)} min"
    else if (minSec % 60 == 0 && maxSec % 60 == 0) "${minSec / 60}–${maxSec / 60} min"
    else "${Workout.formatKg(minSec / 60.0)}–${Workout.formatKg(maxSec / 60.0)} min"

@Composable
private fun RestBar(vm: SessionViewModel) {
    val started = vm.restStartedAt
    val pending = vm.pendingRestSeconds
    if (started == null && pending == null) return
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(started) {
        while (started != null) {
            now = System.currentTimeMillis()
            delay(250)
        }
    }
    val resting = if (started != null) LocalPalette.current.likely.copy(alpha = 0.18f) else Color.Transparent
    Surface(color = resting.compositeOver(MaterialTheme.colorScheme.surfaceContainerHigh), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            val text = if (started != null) {
                val elapsed = Workout.formatSeconds((now - started).coerceAtLeast(0) / 1000)
                vm.restGuide?.let { "$elapsed / $it" } ?: elapsed
            } else {
                stringResource(R.string.rest_saved_next, Workout.formatSeconds(pending!!.toLong()))
            }
            Text(text, style = if (started != null) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (started != null) TextButton(onClick = { vm.toggleRest(null) }) { Text(stringResource(R.string.stop)) }
        }
    }
}

@Composable
private fun ExerciseCard(
    ui: CardUi,
    rule: WeekRule?,
    exercises: List<Exercise>,
    onLog: (SetValues, String) -> Unit,
    onUpdate: (SetEntry, SetValues, String) -> Unit,
    onDelete: (SetEntry) -> Unit,
    onSwap: (Exercise, Boolean) -> Unit,
    onLoading: (String) -> Unit,
    onTimer: () -> Unit,
    timerRunning: Boolean,
    onExercise: (String) -> Unit,
) {
    val c = ui.card
    val ex = c.exercise
    val p = c.planned
    // Rows asked for with "Add set"; no empty row appears on its own after the last planned set.
    var wantedRows by remember(c.card.id) { mutableStateOf(0) }
    val rows = maxOf(ui.plannedSets, c.sets.size, wantedRows, 1)
    val lastValues = ui.lastTime.map { SetValues(it.weightKg, it.reps) }
    var swapping by remember { mutableStateOf(false) }

    ProFitCard(Modifier.fillMaxWidth()) {
        Row {
            if (p?.supersetGroup != null) Box(Modifier.width(6.dp).height(48.dp).background(MaterialTheme.colorScheme.primary))
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.clickable { onExercise(ex.id) }) { ExerciseThumbnail(ex, size = 48.dp) }
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Text(ex.name, style = MaterialTheme.typography.titleMedium)
                        if (p != null) {
                            Text(
                                targetText(p.sets, p.repMin, p.repMax, p.rirMin, p.rirMax, rule) + " · " + restGuide(p.restMinSec, p.restMaxSec),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        p?.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        ui.loading?.let { current -> LoadingChips(current, onLoading) }
                    }
                    // Only before the first set, so logged sets always belong to the exercise actually done.
                    if (c.sets.isEmpty()) {
                        IconButton(onClick = { swapping = true }) {
                            Icon(Icons.Rounded.SwapHoriz, stringResource(R.string.swap_exercise))
                        }
                    }
                    IconButton(onClick = onTimer) {
                        Icon(
                            Icons.Rounded.Timer,
                            stringResource(R.string.rest_timer),
                            tint = if (timerRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (ui.lastTime.isNotEmpty()) {
                    Text(
                        stringResource(
                            R.string.last_time,
                            ui.lastTime.first().date.toString(),
                            ui.lastTime.joinToString(", ") { Workout.formatSet(it.weightKg, it.reps, ex.isBodyweight, ui.lastBodyweightKg) },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                ui.suggestion?.let { sg -> if (p != null) SuggestionText(sg, ex.isBodyweight, p.repMin, p.repMax, p.rirMin, p.rirMax) }
                var previous: SetValues? = null
                for (i in 0 until rows) {
                    val set = c.sets.getOrNull(i)
                    val suggested = ui.suggestion?.weightKg
                    val prefill = set?.let { SetValues(it.weightKg, it.reps) }
                        ?: Workout.prefill(i, previous, lastValues, p?.repMin).let { v ->
                            // Set 1 takes the suggested weight; after an increase, aim for the bottom of the range.
                            if (previous == null && suggested != null) {
                                v.copy(weightKg = suggested, reps = if (ui.suggestion?.kind == Suggestion.Kind.Increase) p?.repMin ?: v.reps else v.reps)
                            } else v
                        }
                    previous = prefill
                    SetRow(
                        number = i + 1,
                        saved = set,
                        prefill = prefill,
                        increment = ex.incrementKg,
                        bodyweight = ex.isBodyweight,
                        isNext = i == c.sets.size,
                        onLog = onLog,
                        onUpdate = onUpdate,
                        onDelete = onDelete,
                    )
                }
                TextButton(onClick = { wantedRows = rows + 1 }) { Text(stringResource(R.string.add_set)) }
            }
        }
    }
    if (swapping) {
        ExercisePicker(
            title = stringResource(R.string.swap_title, ex.name),
            current = ex,
            suggested = p?.let { listOf(it.exerciseId) + it.alternatives }.orEmpty(),
            exercises = exercises,
            canSaveToPlan = p != null,
            onDismiss = { swapping = false },
            onPick = { e, alsoInPlan -> swapping = false; onSwap(e, alsoInPlan) },
        )
    }
}

/**
 * Pick any exercise, or make a new one. With [current] it is a swap: the plan's alternatives come first, then
 * exercises for the same muscles. The workout editor uses it without one.
 */
@Composable
internal fun ExercisePicker(
    title: String,
    current: Exercise?,
    suggested: List<String>,
    exercises: List<Exercise>,
    canSaveToPlan: Boolean,
    onDismiss: () -> Unit,
    onPick: (Exercise, Boolean) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var alsoInPlan by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var bodyweightOnly by remember { mutableStateOf(false) }
    val shown = remember(query, exercises, bodyweightOnly) {
        val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val mainMuscle = current?.primaryMuscles?.firstOrNull()
        exercises.filter { e -> e.id != current?.id && (!bodyweightOnly || e.isBodyweight) && words.all { w -> e.searchText().contains(w) } }
            .sortedBy { e ->
                val i = suggested.indexOf(e.id)
                when {
                    i >= 0 -> i
                    mainMuscle != null && e.primaryMuscles.firstOrNull() == mainMuscle -> suggested.size
                    else -> suggested.size + 1
                }
            } // stable: name order kept within each group
    }
    if (creating) {
        NewExerciseDialog(
            initialName = query.trim().replaceFirstChar { it.uppercase() },
            initialMuscle = current?.primaryMuscles?.firstOrNull(),
            onDismiss = { creating = false },
            onCreate = { onPick(it, alsoInPlan) },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.search_exercises)) },
                    supportingText = { Text(stringResource(R.string.search_exercises_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                FilterChip(bodyweightOnly, onClick = { bodyweightOnly = !bodyweightOnly }, label = { Text(stringResource(R.string.bodyweight_only)) })
                if (canSaveToPlan) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { alsoInPlan = !alsoInPlan }) {
                        Checkbox(checked = alsoInPlan, onCheckedChange = { alsoInPlan = it })
                        Text(stringResource(R.string.swap_keep_in_plan), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                    items(shown, key = { it.id }) { e ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onPick(e, alsoInPlan) }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ExerciseThumbnail(e, size = 40.dp)
                            Column(Modifier.padding(start = 10.dp)) {
                                Text(e.name, style = MaterialTheme.typography.bodyLarge)
                                if (e.id in suggested) {
                                    Text(stringResource(R.string.swap_suggested), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                } else {
                                    Text(
                                        (e.primaryMuscles.take(1) + e.equipment).joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    if (shown.isEmpty()) item {
                        Text(stringResource(R.string.no_exercise_found), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 8.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { creating = true }) { Text(stringResource(R.string.new_exercise)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private fun Exercise.searchText() = (listOf(name, equipment) + primaryMuscles).joinToString(" ").lowercase()

private val MUSCLES = listOf(
    "chest", "lats", "middle back", "lower back", "traps", "shoulders", "biceps", "triceps", "forearms",
    "quadriceps", "hamstrings", "glutes", "calves", "adductors", "abductors", "abdominals",
)
private val EQUIPMENT = listOf("machine", "cable", "barbell", "dumbbell", "body only", "other")

/** A user-made exercise: name, main muscle and equipment. History, swap and progress treat it like a built-in one. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewExerciseDialog(initialName: String, initialMuscle: String?, onDismiss: () -> Unit, onCreate: (Exercise) -> Unit) {
    var name by remember { mutableStateOf(initialName) }
    var muscle by remember { mutableStateOf(initialMuscle?.takeIf { it in MUSCLES } ?: MUSCLES.first()) }
    var equipment by remember { mutableStateOf(EQUIPMENT.first()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.new_exercise)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.exercise_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.main_muscle), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    MUSCLES.forEach { m -> FilterChip(muscle == m, onClick = { muscle = m }, label = { Text(m) }) }
                }
                Text(stringResource(R.string.equipment), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    EQUIPMENT.forEach { q -> FilterChip(equipment == q, onClick = { equipment = q }, label = { Text(q) }) }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    onCreate(
                        Exercise(
                            name = name.trim(), primaryMuscles = listOf(muscle), secondaryMuscles = emptyList(),
                            equipment = equipment, category = "strength", instructions = emptyList(), images = emptyList(),
                            incrementKg = when (equipment) { "machine" -> 5.0; "dumbbell" -> 2.0; else -> 2.5 },
                            isUnilateral = false, isBodyweight = equipment == "body only", source = "user", datasetId = null,
                        )
                    )
                },
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun SuggestionText(s: Suggestion, bodyweight: Boolean, repMin: Int, repMax: Int, rirMin: Int, rirMax: Int) {
    val kg = s.weightKg?.let { Workout.formatKg(it) }
    val rir = if (rirMin == rirMax) "$rirMin" else "$rirMin–$rirMax"
    // Nothing to weigh: a bodyweight exercise with no added weight only gets reps.
    val repsOnly = bodyweight && (s.weightKg ?: 0.0) == 0.0
    val text = if (repsOnly && s.kind == Suggestion.Kind.NoHistory) stringResource(R.string.suggest_reps_first, repMin, repMax, rir)
    else if (repsOnly && s.kind == Suggestion.Kind.Beat) stringResource(R.string.suggest_reps_beat, s.repsToBeat.joinToString(", "))
    else when (s.kind) {
        Suggestion.Kind.NoHistory -> stringResource(R.string.suggest_find_weight, repMin, rir)
        Suggestion.Kind.Increase -> stringResource(R.string.suggest_increase, repMax, kg.orEmpty(), repMin)
        Suggestion.Kind.Beat -> stringResource(R.string.suggest_beat, kg.orEmpty(), s.repsToBeat.joinToString(", "))
        Suggestion.Kind.Learn -> stringResource(R.string.suggest_learn, kg.orEmpty())
        Suggestion.Kind.Deload -> stringResource(R.string.suggest_deload, kg.orEmpty())
    }
    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.small) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(text, style = MaterialTheme.typography.bodyMedium)
            if (s.stalled) Text(stringResource(R.string.suggest_stalled), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SetRow(
    number: Int,
    saved: SetEntry?,
    prefill: SetValues,
    increment: Double,
    bodyweight: Boolean,
    isNext: Boolean,
    onLog: (SetValues, String) -> Unit,
    onUpdate: (SetEntry, SetValues, String) -> Unit,
    onDelete: (SetEntry) -> Unit,
) {
    var values by remember(saved?.id, prefill) { mutableStateOf(prefill) }
    var type by remember(saved?.id) { mutableStateOf(saved?.type ?: "normal") }
    var typeMenu by remember { mutableStateOf(false) }
    var keypad by remember { mutableStateOf<String?>(null) } // "weight" or "reps"
    val haptic = LocalHapticFeedback.current
    val dirty = saved != null && (values != SetValues(saved.weightKg, saved.reps) || type != saved.type)

    Row(
        Modifier.fillMaxWidth().combinedClickable(onClick = {}, onLongClick = { saved?.let(onDelete) }),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box {
            TextButton(onClick = { typeMenu = true }, contentPadding = PaddingValues(0.dp), modifier = Modifier.width(30.dp)) {
                Text(
                    typeLabel(type, number),
                    fontWeight = if (isNext || type == "failure") FontWeight.Bold else FontWeight.Normal,
                    color = if (type == "failure") MaterialTheme.colorScheme.error else Color.Unspecified,
                )
            }
            DropdownMenu(expanded = typeMenu, onDismissRequest = { typeMenu = false }) {
                SET_TYPES.forEach { t ->
                    DropdownMenuItem(text = { Text(setTypeName(t)) }, onClick = { type = t; typeMenu = false })
                }
            }
        }
        val kg = Workout.formatKg(values.weightKg)
        Stepper(
            text = if (!bodyweight) kg else if (values.weightKg == 0.0) "BW" else "BW+$kg",
            onMinus = { values = values.copy(weightKg = Workout.step(values.weightKg, increment, -1)) },
            onPlus = { values = values.copy(weightKg = Workout.step(values.weightKg, increment, 1)) },
            onTapValue = { keypad = "weight" },
            minusLabel = stringResource(R.string.less_weight),
            plusLabel = stringResource(R.string.more_weight),
            modifier = Modifier.weight(1.2f),
        )
        Stepper(
            text = values.reps.toString(),
            onMinus = { values = values.copy(reps = (values.reps - 1).coerceAtLeast(0)) },
            onPlus = { values = values.copy(reps = values.reps + 1) },
            onTapValue = { keypad = "reps" },
            minusLabel = stringResource(R.string.fewer_reps),
            plusLabel = stringResource(R.string.more_reps),
            modifier = Modifier.weight(1f),
        )
        FilledIconButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                if (saved == null) onLog(values, type) else if (dirty) onUpdate(saved, values, type)
            },
            modifier = Modifier.size(48.dp),
            colors = if (saved != null && !dirty) IconButtonDefaults.filledIconButtonColors(containerColor = LocalPalette.current.confirmed, contentColor = LocalPalette.current.bgApp)
            else IconButtonDefaults.filledIconButtonColors(),
        ) { Icon(Icons.Rounded.Check, stringResource(R.string.log_set)) }
    }

    keypad?.let { field ->
        val isWeight = field == "weight"
        KeypadSheet(
            title = stringResource(if (isWeight) R.string.weight_kg else R.string.reps),
            initial = if (isWeight) Workout.formatKg(values.weightKg) else values.reps.toString(),
            allowDecimal = isWeight,
            sameAsLast = if (isWeight) Workout.formatKg(prefill.weightKg) else prefill.reps.toString(),
            failure = if (isWeight) null else type == "failure",
            onDismiss = { keypad = null },
            onDone = { text, failure ->
                values = if (isWeight) values.copy(weightKg = text.toDoubleOrNull() ?: values.weightKg)
                else values.copy(reps = text.toIntOrNull() ?: values.reps)
                if (failure == true) type = "failure" else if (failure == false && type == "failure") type = "normal"
                keypad = null
            },
        )
    }
}

@Composable
private fun typeLabel(type: String, number: Int): String = when (type) {
    "warmup" -> stringResource(R.string.set_type_warmup_short)
    "drop" -> stringResource(R.string.set_type_drop_short)
    "failure" -> stringResource(R.string.set_type_failure_short)
    else -> number.toString()
}

@Composable
private fun setTypeName(type: String): String = stringResource(
    when (type) {
        "warmup" -> R.string.set_type_warmup
        "drop" -> R.string.set_type_drop
        "failure" -> R.string.set_type_failure
        else -> R.string.set_type_normal
    }
)

@Composable
private fun FinishDialog(s: Summary, onDismiss: () -> Unit, onSave: (String, Int?) -> Unit) {
    var notes by remember { mutableStateOf("") }
    var rating by remember { mutableStateOf<Int?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.workout_summary)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.summary_line, s.minutes, s.sets, Workout.formatKg(Math.round(s.volumeKg).toDouble())))
                if (s.records.isNotEmpty()) {
                    Text(stringResource(R.string.new_records), fontWeight = FontWeight.SemiBold)
                    s.records.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
                Text(stringResource(R.string.how_did_it_feel))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..5).forEach { r ->
                        FilterChip(selected = rating == r, onClick = { rating = if (rating == r) null else r }, label = { Text("$r") })
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.notes)) },
                    keyboardOptions = KeyboardOptions.Default,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { Button(onClick = { onSave(notes, rating) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.keep_training)) } },
    )
}

/** Pin- or plate-loaded machine; switching changes last time, the suggestion and PRs to that loading's history. */
@Composable
fun LoadingChips(current: String, onPick: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(MachineLoading.PIN to R.string.loading_pin, MachineLoading.PLATE to R.string.loading_plate).forEach { (value, label) ->
            FilterChip(selected = current == value, onClick = { if (current != value) onPick(value) }, label = { Text(stringResource(label)) })
        }
    }
}
