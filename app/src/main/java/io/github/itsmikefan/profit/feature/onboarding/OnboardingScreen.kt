package io.github.itsmikefan.profit.feature.onboarding

import android.app.Application
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.itsmikefan.profit.ProFitApplication
import io.github.itsmikefan.profit.R
import io.github.itsmikefan.profit.core.About
import io.github.itsmikefan.profit.core.Answers
import io.github.itsmikefan.profit.core.Goal
import io.github.itsmikefan.profit.core.Nutrition
import io.github.itsmikefan.profit.core.PlanBuilder
import io.github.itsmikefan.profit.core.PlanDraft
import io.github.itsmikefan.profit.core.Program
import io.github.itsmikefan.profit.core.Quiz
import io.github.itsmikefan.profit.core.Targets
import io.github.itsmikefan.profit.data.Onboarding
import io.github.itsmikefan.profit.data.SeedLoader
import io.github.itsmikefan.profit.feature.eat.NumberField
import io.github.itsmikefan.profit.feature.eat.parseNumber
import io.github.itsmikefan.profit.feature.settings.applyBackup
import io.github.itsmikefan.profit.feature.train.weekdayName
import io.github.itsmikefan.profit.ui.theme.ProFitCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDateTime

private const val WELCOME = 0
private const val GOAL = 1
private const val EXPERIENCE = 2
private const val DAYS = 3
private const val WEEKDAYS = 4
private const val EQUIPMENT = 5
private const val INJURIES = 6
private const val ABOUT = 7
private const val PREVIEW = 8

class OnboardingViewModel(app: Application) : AndroidViewModel(app) {
    private val profit = app as ProFitApplication
    private val lib by lazy { Onboarding.library(app) }

    var answers by mutableStateOf(Onboarding.answers(app) ?: Answers())
    var step by mutableIntStateOf(-1)
    var replaceTargets by mutableStateOf(false)
    var busy by mutableStateOf(false)
    var problem by mutableStateOf<String?>(null)

    // "About you" as typed; turned into [About] on Next.
    var male by mutableStateOf(answers.about?.male)
    var age by mutableStateOf(answers.about?.age?.toString().orEmpty())
    var height by mutableStateOf(answers.about?.heightCm?.let(Nutrition::fmt).orEmpty())
    var weight by mutableStateOf(answers.about?.weightKg?.let(Nutrition::fmt).orEmpty())
    var activity by mutableIntStateOf(answers.about?.activity ?: 0)

    val names = profit.db.training().exercises().map { list -> list.associate { it.id to it.name } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val trainingDays get() = Quiz.trainingDays(answers.days, answers.experience)

    /** Keeps the weekday choice in step with the number of training days. */
    fun update(a: Answers) {
        val days = Quiz.trainingDays(a.days, a.experience)
        answers = if (a.weekdays.size == days) a else a.copy(weekdays = Quiz.defaultWeekdays(days))
    }

    fun aboutOrNull(): About? {
        val m = male ?: return null
        val a = age.trim().toIntOrNull()?.takeIf { it in 14..100 } ?: return null
        val h = parseNumber(height)?.takeIf { it in 120.0..230.0 } ?: return null
        val w = parseNumber(weight)?.takeIf { it in 35.0..250.0 } ?: return null
        return About(m, a, h, w, activity)
    }

    fun draft(): PlanDraft = PlanBuilder.build(lib, answers)

    private fun today() = Program.gymDate(LocalDateTime.now())

    private fun launchSafely(block: suspend () -> Unit) = viewModelScope.launch {
        busy = true
        problem = null
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            problem = e.message ?: e.javaClass.simpleName
        } finally {
            busy = false
        }
    }

    fun save(firstRun: Boolean, onDone: () -> Unit) = launchSafely {
        val today = today()
        val plan = draft()
        Onboarding.savePlan(profit, profit.db, plan, today)
        Onboarding.saveAnswers(profit, answers)
        val about = answers.about
        if (about != null && (firstRun || replaceTargets)) {
            Onboarding.saveTargets(profit.db, Targets.calc(about, answers.goal, plan.days.size), about.weightKg, today)
        }
        if (firstRun) Onboarding.set(profit, Onboarding.DONE)
        withContext(Dispatchers.Main) { onDone() }
    }

    fun useBuiltin() = launchSafely {
        SeedLoader.seedBuiltinPlan(profit, profit.db, today())
        Onboarding.set(profit, Onboarding.DONE)
    }

    fun restore(uri: Uri) = launchSafely {
        val json = withContext(Dispatchers.IO) {
            JSONObject(profit.contentResolver.openInputStream(uri)?.use { it.bufferedReader().readText() } ?: error("Can't read the file"))
        }
        applyBackup(profit, json, replace = false)
        if (profit.db.training().planCount() > 0) Onboarding.set(profit, Onboarding.EXISTING)
        else error(profit.getString(R.string.restore_no_plan))
    }
}

/**
 * The quiz. [firstRun]: the fresh-install flow, starting at the welcome screen.
 * Otherwise it is "New plan from quiz" in Settings and [onDone] goes back.
 */
@Composable
fun OnboardingScreen(firstRun: Boolean, onDone: () -> Unit = {}) {
    val vm: OnboardingViewModel = viewModel()
    LaunchedEffect(Unit) { if (vm.step < 0) vm.step = if (firstRun) WELCOME else GOAL }
    val first = if (firstRun) WELCOME else GOAL
    BackHandler(enabled = vm.step > first) { vm.step-- }

    val content = @Composable {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (vm.step > WELCOME) LinearProgressIndicator(progress = { vm.step / PREVIEW.toFloat() }, modifier = Modifier.fillMaxWidth())
            when (vm.step) {
                WELCOME -> Welcome(vm)
                GOAL -> Question(R.string.q_goal) {
                    Goal.entries.forEach { g ->
                        Choice(stringResource(goalLabel(g)), vm.answers.goal == g) { vm.update(vm.answers.copy(goal = g)) }
                    }
                }
                EXPERIENCE -> Question(R.string.q_experience) {
                    listOf(R.string.exp_new, R.string.exp_some, R.string.exp_long).forEachIndexed { i, label ->
                        Choice(stringResource(label), vm.answers.experience == i) { vm.update(vm.answers.copy(experience = i)) }
                    }
                }
                DAYS -> Question(R.string.q_days) {
                    (2..6).forEach { d ->
                        Choice(stringResource(R.string.days_per_week, d), vm.answers.days == d) { vm.update(vm.answers.copy(days = d)) }
                    }
                    if (vm.answers.days > vm.trainingDays) Hint(stringResource(R.string.beginner_cap))
                }
                WEEKDAYS -> Question(R.string.q_weekdays) {
                    Hint(stringResource(R.string.pick_n_days, vm.trainingDays))
                    WeekdayChips(vm)
                }
                EQUIPMENT -> Question(R.string.q_equipment) { Equipment(vm) }
                INJURIES -> Question(R.string.q_injuries) { Injuries(vm) }
                ABOUT -> Question(R.string.q_about) { AboutYou(vm) }
                PREVIEW -> Preview(vm, firstRun)
            }
            vm.problem?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            if (vm.step > WELCOME) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (vm.step > first) OutlinedButton(onClick = { vm.step-- }) { Text(stringResource(R.string.back)) }
                when (vm.step) {
                    ABOUT -> {
                        Button(enabled = vm.aboutOrNull() != null, onClick = { vm.update(vm.answers.copy(about = vm.aboutOrNull())); vm.step++ }) {
                            Text(stringResource(R.string.next))
                        }
                        TextButton(onClick = { vm.update(vm.answers.copy(about = null)); vm.step++ }) { Text(stringResource(R.string.skip)) }
                    }
                    PREVIEW -> Button(enabled = !vm.busy, onClick = { vm.save(firstRun, onDone) }) { Text(stringResource(R.string.save_plan)) }
                    else -> Button(
                        enabled = vm.step != WEEKDAYS || vm.answers.weekdays.size == vm.trainingDays,
                        onClick = { vm.step++ },
                    ) { Text(stringResource(R.string.next)) }
                }
            }
        }
    }
    if (firstRun) Surface(Modifier.fillMaxSize()) { Column(Modifier.safeDrawingPadding()) { content() } } else content()
}

@Composable
private fun Welcome(vm: OnboardingViewModel) {
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? -> uri?.let(vm::restore) }
    Spacer(Modifier.height(32.dp))
    Text(stringResource(R.string.welcome_title), style = MaterialTheme.typography.headlineMedium)
    Text(stringResource(R.string.welcome_text), style = MaterialTheme.typography.bodyLarge)
    Button(enabled = !vm.busy, onClick = { vm.step = GOAL }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.find_my_plan)) }
    TextButton(enabled = !vm.busy, onClick = vm::useBuiltin) { Text(stringResource(R.string.use_builtin_plan)) }
    TextButton(enabled = !vm.busy, onClick = { restore.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) {
        Text(stringResource(R.string.restore_backup))
    }
}

@Composable
private fun Question(@StringRes title: Int, body: @Composable () -> Unit) {
    Text(stringResource(title), style = MaterialTheme.typography.headlineSmall)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { body() }
}

@Composable
private fun Hint(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected, onClick = onClick, role = Role.RadioButton).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, Modifier.padding(start = 12.dp))
    }
}

@Composable
private fun Check(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, onValueChange = onChange, role = Role.Checkbox).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(label, Modifier.padding(start = 12.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeekdayChips(vm: OnboardingViewModel) {
    val days = vm.answers.weekdays
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        (1..7).forEach { d ->
            FilterChip(
                selected = d in days,
                onClick = { vm.answers = vm.answers.copy(weekdays = if (d in days) days - d else (days + d).sorted()) },
                label = { Text(weekdayName(d).take(3)) },
            )
        }
    }
}

private val ITEMS = listOf(
    "barbell" to R.string.eq_barbell, "rack" to R.string.eq_rack, "bench" to R.string.eq_bench, "dumbbells" to R.string.eq_dumbbells,
    "ez_bar" to R.string.eq_ez_bar, "cable" to R.string.eq_cable, "machines" to R.string.eq_machines, "smith" to R.string.eq_smith,
    "pullup_bar" to R.string.eq_pullup_bar, "dip_station" to R.string.eq_dip_station, "kettlebell" to R.string.eq_kettlebell,
)

@Composable
private fun Equipment(vm: OnboardingViewModel) {
    val eq = vm.answers.equipment
    listOf(Quiz.FULL_GYM to R.string.eq_full_gym, Quiz.HOME_GYM to R.string.eq_home_gym, Quiz.DUMBBELLS to R.string.eq_dumbbells_only).forEach { (set, label) ->
        Choice(stringResource(label), eq == set) { vm.update(vm.answers.copy(equipment = set)) }
    }
    Hint(stringResource(R.string.eq_customize))
    ITEMS.forEach { (item, label) ->
        Check(stringResource(label), item in eq) { on -> vm.update(vm.answers.copy(equipment = if (on) eq + item else eq - item)) }
    }
}

private val JOINTS = listOf(
    "shoulder" to R.string.inj_shoulder, "elbow" to R.string.inj_elbow, "wrist" to R.string.inj_wrist,
    "lower_back" to R.string.inj_lower_back, "knee" to R.string.inj_knee, "hip" to R.string.inj_hip,
)

@Composable
private fun Injuries(vm: OnboardingViewModel) {
    val inj = vm.answers.injuries
    Check(stringResource(R.string.inj_none), inj.isEmpty()) { vm.update(vm.answers.copy(injuries = emptySet())) }
    JOINTS.forEach { (joint, label) ->
        Check(stringResource(label), joint in inj) { on -> vm.update(vm.answers.copy(injuries = if (on) inj + joint else inj - joint)) }
    }
    Hint(stringResource(R.string.injury_safety))
}

@Composable
private fun AboutYou(vm: OnboardingViewModel) {
    Hint(stringResource(R.string.about_hint))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = vm.male == true, onClick = { vm.male = true }, label = { Text(stringResource(R.string.male)) })
        FilterChip(selected = vm.male == false, onClick = { vm.male = false }, label = { Text(stringResource(R.string.female)) })
    }
    NumberField(stringResource(R.string.age_years), vm.age, { vm.age = it }, Modifier.fillMaxWidth())
    NumberField(stringResource(R.string.height_cm), vm.height, { vm.height = it }, Modifier.fillMaxWidth())
    NumberField(stringResource(R.string.weight_kg), vm.weight, { vm.weight = it }, Modifier.fillMaxWidth())
    Text(stringResource(R.string.q_activity), style = MaterialTheme.typography.titleSmall)
    listOf(R.string.act_sitting, R.string.act_feet, R.string.act_physical).forEachIndexed { i, label ->
        Choice(stringResource(label), vm.activity == i) { vm.activity = i }
    }
}

@Composable
private fun Preview(vm: OnboardingViewModel, firstRun: Boolean) {
    val draft = remember(vm.answers) { vm.draft() }
    val names by vm.names.collectAsStateWithLifecycle()
    Text(draft.template.name, style = MaterialTheme.typography.headlineSmall)
    Hint(stringResource(R.string.preview_weeks, draft.template.weeks))
    if (draft.days.size == 2) Hint(stringResource(R.string.two_day_note))
    draft.days.forEach { day ->
        ProFitCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${weekdayName(day.weekday)} · ${day.name}", style = MaterialTheme.typography.titleMedium)
                day.slots.forEach { s ->
                    Text(
                        stringResource(R.string.preview_line, names["builtin:${s.exercise}"] ?: s.exercise, s.sets, s.repMin, s.repMax),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
    if (draft.leftOut.isNotEmpty()) {
        Text(stringResource(R.string.left_out), style = MaterialTheme.typography.titleMedium)
        draft.leftOut.forEach { Hint("${it.day}: ${stringResource(patternLabel(it.pattern))}") }
    }
    Text(stringResource(R.string.weekly_sets), style = MaterialTheme.typography.titleMedium)
    MUSCLES.forEach { (m, label) ->
        draft.weeklySets[m]?.let { Hint(stringResource(R.string.muscle_sets, stringResource(label), Nutrition.fmt(it))) }
    }
    vm.answers.about?.let { about ->
        val t = Targets.calc(about, vm.answers.goal, draft.days.size)
        ProFitCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.daily_targets), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.targets_line, Nutrition.fmt(t.kcal), Nutrition.fmt(t.protein), Nutrition.fmt(t.carbs), Nutrition.fmt(t.fat)))
                Hint(stringResource(R.string.targets_scale_hint))
            }
        }
        if (!firstRun) Check(stringResource(R.string.replace_targets), vm.replaceTargets) { vm.replaceTargets = it }
    }
}

@StringRes
private fun goalLabel(g: Goal) = when (g) {
    Goal.Muscle -> R.string.goal_muscle
    Goal.FatLoss -> R.string.goal_fat_loss
    Goal.Strength -> R.string.goal_strength
    Goal.Fitness -> R.string.goal_fitness
}

private val MUSCLES = listOf(
    "chest" to R.string.m_chest, "back" to R.string.m_back, "quads" to R.string.m_quads, "hamstrings" to R.string.m_hamstrings,
    "glutes" to R.string.m_glutes, "side_delts" to R.string.m_side_delts, "rear_delts" to R.string.m_rear_delts,
    "biceps" to R.string.m_biceps, "triceps" to R.string.m_triceps, "calves" to R.string.m_calves, "abs" to R.string.m_abs,
)

@StringRes
private fun patternLabel(p: String) = when (p) {
    "squat" -> R.string.p_squat
    "hinge" -> R.string.p_hinge
    "horizontal_press", "incline_press" -> R.string.p_press
    "vertical_press" -> R.string.p_overhead_press
    "horizontal_pull" -> R.string.p_row
    "vertical_pull" -> R.string.p_pulldown
    "single_leg" -> R.string.p_single_leg
    "knee_flexion" -> R.string.p_leg_curl
    "knee_extension" -> R.string.p_leg_extension
    "hip_extension" -> R.string.p_hip_thrust
    "calf" -> R.string.p_calf
    "lateral_raise" -> R.string.p_lateral_raise
    "rear_delt" -> R.string.p_rear_delt
    "fly" -> R.string.p_fly
    "biceps" -> R.string.m_biceps
    "triceps" -> R.string.m_triceps
    else -> R.string.m_abs
}
