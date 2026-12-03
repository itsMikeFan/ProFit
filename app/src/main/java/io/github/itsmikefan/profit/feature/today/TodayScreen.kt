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
import io.github.itsmikefan.profit.feature.body.WeightCard
import io.github.itsmikefan.profit.feature.train.DayCard
import io.github.itsmikefan.profit.feature.train.Loading
import io.github.itsmikefan.profit.feature.train.PlanViewModel
import io.github.itsmikefan.profit.feature.train.weekdayName

@Composable
fun TodayScreen(vm: PlanViewModel, onOpenSession: (String) -> Unit, onExercise: (String) -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val todaySession by vm.todaySession.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val s = state ?: return Loading()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        WeightCard()
        val next = s.next
        if (next == null) {
            Text(stringResource(R.string.no_workout_scheduled), style = MaterialTheme.typography.titleMedium)
            return@Column
        }
        val (day, date) = next
        val whenText = if (date == s.today) stringResource(R.string.today) else weekdayName(date.dayOfWeek.value)
        Text(
            stringResource(R.string.next_workout, s.week, day.day.name, whenText),
            style = MaterialTheme.typography.headlineSmall,
        )
        s.rule?.message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        s.plan.warmupNote?.let {
            Text(stringResource(R.string.warmup, it), style = MaterialTheme.typography.bodySmall)
        }
        val current = todaySession
        when {
            current == null -> Button(
                onClick = { scope.launch { onOpenSession(vm.start(s, day)) } },
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text(stringResource(R.string.start_workout)) }
            current.finishedAt == null -> Button(
                onClick = { onOpenSession(current.id) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text(stringResource(R.string.resume_workout)) }
            else -> OutlinedButton(onClick = { onOpenSession(current.id) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.workout_done_today))
            }
        }
        DayCard(day, s.rule, s, onExercise)
    }
}
