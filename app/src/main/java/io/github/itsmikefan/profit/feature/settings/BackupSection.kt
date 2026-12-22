package io.github.itsmikefan.profit.feature.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.itsmikefan.profit.ProFitApplication
import io.github.itsmikefan.profit.R
import io.github.itsmikefan.profit.data.Backup
import io.github.itsmikefan.profit.data.Onboarding
import io.github.itsmikefan.profit.data.GameSettings
import io.github.itsmikefan.profit.data.GameStore
import io.github.itsmikefan.profit.data.SeedLoader
import io.github.itsmikefan.profit.feature.game.AppIcon
import android.content.Context
import io.github.itsmikefan.profit.reminders.Reminders
import io.github.itsmikefan.profit.ui.theme.ThemeStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDate

private class Pending(val json: JSONObject, val counts: Map<String, Int>)

/** Settings block: export everything to one JSON file anywhere (incl. Drive), and import it back. */
@Composable
fun BackupSection() {
    val context = LocalContext.current
    val db = (context.applicationContext as ProFitApplication).db
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<Pending?>(null) }

    fun attempt(block: suspend () -> String) = scope.launch {
        status = try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            context.getString(R.string.backup_failed, e.message ?: e.javaClass.simpleName)
        }
    }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        attempt {
            val settings = JSONObject().put("theme", ThemeStore.state(context).value)
            Onboarding.answers(context)?.let { settings.put("onboardingAnswers", Onboarding.toJson(it)) }
            settings.put("game", GameStore.state(context).value.toJson())
            context.contentResolver.openOutputStream(uri)?.use { Backup.export(db, it, settings) } ?: error("Can't write there")
            context.getString(R.string.backup_exported)
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        attempt {
            val json = withContext(Dispatchers.IO) {
                val text = context.contentResolver.openInputStream(uri)?.use { it.bufferedReader().readText() } ?: error("Can't read the file")
                JSONObject(text)
            }
            pending = Pending(json, Backup.summary(json, db.openHelper.readableDatabase.version))
            ""
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.backup), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.backup_hint), style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { export.launch("profit-backup-${LocalDate.now()}.json") }) { Text(stringResource(R.string.export_data)) }
            OutlinedButton(onClick = { import.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) {
                Text(stringResource(R.string.import_data))
            }
        }
        status?.takeIf { it.isNotEmpty() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }

    pending?.let { p ->
        fun apply(replace: Boolean) {
            pending = null
            attempt {
                applyBackup(context, p.json, replace)
                context.getString(R.string.backup_imported)
            }
        }
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(stringResource(R.string.import_data)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.import_contains))
                    p.counts.filterValues { it > 0 }.forEach { (table, n) -> Text("$table: $n", style = MaterialTheme.typography.bodySmall) }
                    Text(stringResource(R.string.import_modes), style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { apply(replace = false) }) { Text(stringResource(R.string.import_merge)) } },
            dismissButton = {
                Row {
                    TextButton(onClick = { pending = null }) { Text(stringResource(R.string.cancel)) }
                    TextButton(onClick = { apply(replace = true) }) { Text(stringResource(R.string.import_replace)) }
                }
            },
        )
    }
}

/** Imports a backup that passed [Backup.summary], with its settings (theme, quiz answers, levels and streaks), and reschedules reminders. */
suspend fun applyBackup(context: Context, json: JSONObject, replace: Boolean) {
    Backup.summary(json, (context.applicationContext as ProFitApplication).db.openHelper.readableDatabase.version)
    Backup.import((context.applicationContext as ProFitApplication).db, json, replace)
    // Replacing with a backup from before workouts existed also removes their list and newer exercises.
    val db = (context.applicationContext as ProFitApplication).db
    SeedLoader.refreshBuiltinExercises(context, db)
    SeedLoader.seedWorkouts(context, db)
    val settings = json.optJSONObject("settings")
    withContext(Dispatchers.Main) {
        settings?.optString("theme")?.takeIf(ThemeStore::isKnown)?.let { ThemeStore.set(context, it) }
        settings?.optJSONObject("game")?.let { GameSettings.fromJson(it) }?.let { imported ->
            GameStore.update(context) { if (replace) imported else it.merge(imported) }
            AppIcon.set(context, GameStore.state(context).value.appIcon)
        }
    }
    settings?.optJSONObject("onboardingAnswers")?.let { a -> runCatching { Onboarding.answersFrom(a) }.getOrNull()?.let { Onboarding.saveAnswers(context, it) } }
    Reminders.scheduleAll(context)
}
