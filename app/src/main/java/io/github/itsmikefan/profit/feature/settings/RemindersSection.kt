package io.github.itsmikefan.profit.feature.settings

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import io.github.itsmikefan.profit.data.Reminder
import io.github.itsmikefan.profit.feature.train.weekdayName
import io.github.itsmikefan.profit.reminders.Reminders
import kotlinx.coroutines.launch

private fun time(minute: Int) = "%02d:%02d".format(minute / 60, minute % 60)

/** Settings block: every reminder with its own switch; tap one to edit time, days and text. */
@Composable
fun RemindersSection() {
    val context = LocalContext.current
    val dao = (context.applicationContext as ProFitApplication).db.body()
    val scope = rememberCoroutineScope()
    val reminders by remember { dao.reminders() }.collectAsStateWithLifecycle(emptyList())
    var editing by remember { mutableStateOf<Reminder?>(null) }
    var canPost by remember { mutableStateOf(Reminders.canPost(context)) }
    val askPost = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { canPost = it }

    fun save(r: Reminder) = scope.launch {
        // Android 13+: ask for notifications the first time a reminder is switched on, not at install.
        if (r.enabled && !canPost && Build.VERSION.SDK_INT >= 33) askPost.launch(Manifest.permission.POST_NOTIFICATIONS)
        val updated = r.copy(updatedAt = System.currentTimeMillis())
        dao.upsertReminder(updated)
        Reminders.schedule(context, updated)
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.reminders), style = MaterialTheme.typography.titleMedium)
        if (!canPost && reminders.any { it.enabled }) {
            Text(stringResource(R.string.notifications_off), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            if (Build.VERSION.SDK_INT >= 33) {
                OutlinedButton(onClick = { askPost.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text(stringResource(R.string.allow_notifications)) }
            }
        }
        if (Build.VERSION.SDK_INT >= 31 && !Reminders.canExact(context)) {
            TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)) }) {
                Text(stringResource(R.string.allow_exact_alarms))
            }
        }
        reminders.forEach { r ->
            Row(Modifier.fillMaxWidth().clickable { editing = r }, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(r.title, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "${time(r.minuteOfDay)} · ${if (r.daysOfWeek.size == 7) stringResource(R.string.every_day) else r.daysOfWeek.sorted().joinToString { weekdayName(it).take(3) }}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Switch(checked = r.enabled, onCheckedChange = { save(r.copy(enabled = it)) })
            }
        }
        TextButton(onClick = {
            editing = Reminder(type = "custom", title = "", text = "", minuteOfDay = 9 * 60, daysOfWeek = (1..7).toList(), enabled = true)
        }) { Text(stringResource(R.string.add_reminder)) }
    }

    editing?.let { r ->
        ReminderDialog(
            r,
            onDismiss = { editing = null },
            onDelete = if (r.type == "custom") {
                {
                    editing = null
                    scope.launch { Reminders.cancel(context, r); dao.deleteReminder(r) }
                }
            } else null,
        ) { save(it); editing = null }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderDialog(r: Reminder, onDismiss: () -> Unit, onDelete: (() -> Unit)?, onSave: (Reminder) -> Unit) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(r.title) }
    var text by remember { mutableStateOf(r.text) }
    var minute by remember { mutableIntStateOf(r.minuteOfDay) }
    var days by remember { mutableStateOf(r.daysOfWeek.toSet()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (r.type == "custom" && r.title.isEmpty()) R.string.add_reminder else R.string.edit_reminder)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text(stringResource(R.string.name)) }, singleLine = true)
                OutlinedTextField(
                    text, { text = it },
                    label = { Text(stringResource(R.string.reminder_text)) },
                    supportingText = { if (r.type == "workout") Text(stringResource(R.string.workout_text_hint)) },
                )
                OutlinedButton(onClick = {
                    TimePickerDialog(context, { _, h, m -> minute = h * 60 + m }, minute / 60, minute % 60, true).show()
                }) { Text(time(minute)) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..7).forEach { d ->
                        FilterChip(
                            selected = d in days,
                            onClick = { days = if (d in days) days - d else days + d },
                            label = { Text(weekdayName(d).take(3)) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank() && days.isNotEmpty(), onClick = {
                onSave(r.copy(title = title.trim(), text = text.trim(), minuteOfDay = minute, daysOfWeek = days.sorted()))
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            Row {
                onDelete?.let { TextButton(onClick = it) { Text(stringResource(R.string.delete)) } }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )
}
