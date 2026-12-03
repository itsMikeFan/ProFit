package io.github.itsmikefan.profit.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.itsmikefan.profit.BuildConfig
import io.github.itsmikefan.profit.R

/** Shown once per launch when a newer release exists. */
@Composable
fun UpdateDialog(vm: UpdateViewModel) {
    if (!vm.showPrompt) return
    val release = when (val s = vm.status) {
        is UpdateStatus.Available -> s.release
        is UpdateStatus.Downloading -> s.release
        else -> return
    }
    AlertDialog(
        onDismissRequest = vm::dismissPrompt,
        title = { Text(stringResource(R.string.update_available_title)) },
        text = { UpdateDetails(vm, release) },
        confirmButton = {
            Button(onClick = { vm.update(release) }, enabled = vm.status !is UpdateStatus.Downloading) {
                Text(stringResource(R.string.update_now))
            }
        },
        dismissButton = { TextButton(onClick = vm::dismissPrompt) { Text(stringResource(R.string.update_later)) } },
    )
}

@Composable
private fun UpdateDetails(vm: UpdateViewModel, release: Release) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.update_available_body, release.versionName, BuildConfig.VERSION_NAME))
        if (release.notes.isNotBlank()) {
            Text(
                release.notes,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState()),
            )
        }
        if (!Updates.canInstall(context)) {
            Text(stringResource(R.string.update_install_permission), style = MaterialTheme.typography.bodySmall)
        }
        (vm.status as? UpdateStatus.Downloading)?.let { DownloadProgress(it.progress) }
    }
}

@Composable
private fun DownloadProgress(progress: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        Text(stringResource(R.string.update_downloading, (progress * 100).toInt()))
    }
}

/** The "Check for updates" block in Settings. */
@Composable
fun UpdateSettingsSection(vm: UpdateViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!vm.enabled) {
            Text(stringResource(R.string.update_debug_build), style = MaterialTheme.typography.bodySmall)
            return@Column
        }
        when (val s = vm.status) {
            UpdateStatus.Idle -> Unit
            UpdateStatus.Checking -> Text(stringResource(R.string.update_checking))
            UpdateStatus.UpToDate -> Text(stringResource(R.string.update_up_to_date))
            is UpdateStatus.Failed -> Text(stringResource(R.string.update_failed, s.message))
            is UpdateStatus.Available -> {
                UpdateDetails(vm, s.release)
                Button(onClick = { vm.update(s.release) }) { Text(stringResource(R.string.update_now)) }
            }
            is UpdateStatus.Downloading -> DownloadProgress(s.progress)
        }
        if (vm.status !is UpdateStatus.Available && vm.status !is UpdateStatus.Downloading) {
            OutlinedButton(onClick = { vm.check() }, enabled = vm.status != UpdateStatus.Checking) {
                Text(stringResource(R.string.update_check))
            }
        }
    }
}
