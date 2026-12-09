package io.github.itsmikefan.profit.feature.session

import android.app.KeyguardManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.itsmikefan.profit.R
import io.github.itsmikefan.profit.core.SetValues
import io.github.itsmikefan.profit.core.Workout
import io.github.itsmikefan.profit.data.SetEntry
import io.github.itsmikefan.profit.ui.theme.ProFitTheme
import io.github.itsmikefan.profit.ui.theme.ThemeStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Opened from the workout notification. Shows over the lock screen without unlocking: rest timer plus the
 * next set (weight, reps, Log). When the phone is already unlocked it hands over to the full app instead.
 */
class LockSetActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sessionId = RestClock.openSessionId
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (sessionId == null || !keyguard.isKeyguardLocked) {
            openApp()
            return
        }
        setShowWhenLocked(true)
        enableEdgeToEdge()
        val vm = ViewModelProvider(this, viewModelFactory {
            // Not the rest clock's owner: closing this screen must keep the workout notification.
            initializer { SessionViewModel(application, sessionId, ownsRestClock = false) }
        })[SessionViewModel::class.java]
        val theme = ThemeStore.state(this)
        setContent {
            val themeId by theme
            ProFitTheme(themeId) {
                LockSetScreen(vm, onOpenApp = {
                    keyguard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
                        override fun onDismissSucceeded() = openApp()
                    })
                }, onClose = { finish() })
            }
        }
    }

    private fun openApp() {
        packageManager.getLaunchIntentForPackage(packageName)?.let(::startActivity)
        finish()
    }
}

@Composable
private fun LockSetScreen(vm: SessionViewModel, onOpenApp: () -> Unit, onClose: () -> Unit) {
    val ui by vm.ui.collectAsState()
    val scope = rememberCoroutineScope()
    val cards = ui?.cards.orEmpty()
    // Starts on the first card with planned sets left; arrows move between cards (supersets, reordering).
    var index by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(cards.isNotEmpty()) {
        if (index == null && cards.isNotEmpty()) index = cards.indexOfFirst { it.card.sets.size < it.plannedSets }.takeIf { it >= 0 } ?: 0
    }
    var lastLogged by remember { mutableStateOf<SetEntry?>(null) }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RestTimer(vm)
        val c = index?.let { cards.getOrNull(it) }
        if (c != null) {
            val ex = c.card.exercise
            val p = c.card.planned
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { index = (index!! - 1).coerceAtLeast(0) }, enabled = index!! > 0) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.previous_exercise))
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(ex.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        stringResource(R.string.set_n_of_m, c.card.sets.size + 1, maxOf(c.plannedSets, c.card.sets.size + 1)),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                IconButton(onClick = { index = (index!! + 1).coerceAtMost(cards.lastIndex) }, enabled = index!! < cards.lastIndex) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(R.string.next_exercise))
                }
            }
            val prefill = remember(c.card.card.id, c.card.sets.size, c.suggestion) { c.nextPrefill() }
            var values by remember(prefill) { mutableStateOf(prefill) }
            var keypad by remember { mutableStateOf<String?>(null) }
            val kg = Workout.formatKg(values.weightKg)
            Stepper(
                text = if (!ex.isBodyweight) "$kg kg" else if (values.weightKg == 0.0) "BW" else "BW+$kg",
                onMinus = { values = values.copy(weightKg = Workout.step(values.weightKg, ex.incrementKg, -1)) },
                onPlus = { values = values.copy(weightKg = Workout.step(values.weightKg, ex.incrementKg, 1)) },
                onTapValue = { keypad = "weight" },
                minusLabel = stringResource(R.string.less_weight),
                plusLabel = stringResource(R.string.more_weight),
                modifier = Modifier.fillMaxWidth(),
            )
            Stepper(
                text = stringResource(R.string.n_reps, values.reps),
                onMinus = { values = values.copy(reps = (values.reps - 1).coerceAtLeast(0)) },
                onPlus = { values = values.copy(reps = values.reps + 1) },
                onTapValue = { keypad = "reps" },
                minusLabel = stringResource(R.string.fewer_reps),
                plusLabel = stringResource(R.string.more_reps),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    scope.launch {
                        val guide = p?.let { restGuide(it.restMinSec, it.restMaxSec) }
                        lastLogged = vm.log(c, values, "normal", guide, p?.restMinSec)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text(stringResource(R.string.log_set), fontSize = 18.sp) }
            lastLogged?.let { s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.set_saved) + " · " + Workout.formatKg(s.weightKg) + " × " + s.reps)
                    TextButton(onClick = { vm.delete(s); lastLogged = null }) { Text(stringResource(R.string.undo)) }
                }
            }
            keypad?.let { field ->
                val isWeight = field == "weight"
                KeypadSheet(
                    title = stringResource(if (isWeight) R.string.weight_kg else R.string.reps),
                    initial = if (isWeight) kg else values.reps.toString(),
                    allowDecimal = isWeight,
                    sameAsLast = if (isWeight) Workout.formatKg(prefill.weightKg) else prefill.reps.toString(),
                    onDismiss = { keypad = null },
                    onDone = { text, _ ->
                        values = if (isWeight) values.copy(weightKg = text.toDoubleOrNull() ?: values.weightKg)
                        else values.copy(reps = text.toIntOrNull() ?: values.reps)
                        keypad = null
                    },
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(onClick = onOpenApp) { Text(stringResource(R.string.open_full_workout)) }
            TextButton(onClick = onClose) { Text(stringResource(R.string.close)) }
        }
    }
}

@Composable
private fun RestTimer(vm: SessionViewModel) {
    val started = vm.restStartedAt
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(started) {
        while (started != null) {
            now = System.currentTimeMillis()
            delay(250)
        }
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (started != null) stringResource(R.string.resting) else stringResource(R.string.workout_in_progress),
            style = MaterialTheme.typography.titleMedium,
        )
        val shown = started?.let { (now - it).coerceAtLeast(0) / 1000 } ?: vm.pendingRestSeconds?.toLong()
        Text(
            shown?.let { Workout.formatSeconds(it) } ?: "–:––",
            fontSize = 64.sp,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
        )
        vm.restGuide?.let { Text(stringResource(R.string.rest_target, it), style = MaterialTheme.typography.bodyMedium) }
        FilledTonalButton(onClick = { if (started == null) RestClock.start(context, null) else RestClock.stop(context) }) {
            Text(stringResource(if (started == null) R.string.start_rest else R.string.stop))
        }
    }
}
