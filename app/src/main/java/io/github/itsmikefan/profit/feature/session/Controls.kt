package io.github.itsmikefan.profit.feature.session

import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.itsmikefan.profit.R

/** Big − value + control; tapping the value opens the keypad (never the system keyboard). */
@Composable
fun Stepper(
    text: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onTapValue: () -> Unit,
    minusLabel: String,
    plusLabel: String,
    modifier: Modifier = Modifier,
) {
    // 40 dp buttons without the 48 dp touch padding, so two steppers fit a phone-width set row;
    // the number shrinks to fit instead of being cut off ("12" showed as "1", "BW+5" as "BW").
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(onClick = onMinus, modifier = Modifier.size(40.dp)) { Icon(Icons.Rounded.Remove, minusLabel) }
            Box(
                Modifier.weight(1f).height(48.dp).clickable(onClick = onTapValue).padding(horizontal = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                val style = MaterialTheme.typography.titleLarge
                BasicText(
                    text,
                    style = style.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        color = LocalContentColor.current,
                    ),
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = style.fontSize),
                )
            }
            FilledTonalIconButton(onClick = onPlus, modifier = Modifier.size(40.dp)) { Icon(Icons.Rounded.Add, plusLabel) }
        }
    }
}

/**
 * Compact numeric keypad in a bottom sheet. With [failure] non-null (reps) it also shows a
 * "reached failure" switch; [onDone] gets its value, or null when it isn't shown.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KeypadSheet(
    title: String,
    initial: String,
    allowDecimal: Boolean,
    sameAsLast: String?,
    failure: Boolean? = null,
    onDismiss: () -> Unit,
    onDone: (String, Boolean?) -> Unit,
) {
    var value by remember { mutableStateOf(initial) }
    var toFailure by remember { mutableStateOf(failure) }
    var fresh by remember { mutableStateOf(true) }
    fun type(c: String) {
        val base = if (fresh) "" else value
        fresh = false
        if (c == "." && (!allowDecimal || base.contains('.'))) return
        if (base.length < 6) value = base + c
    }
    // Fully expanded: half-open, the Done row sat under the screen edge and had to be dragged up.
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                value.ifEmpty { "0" },
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.End,
            )
            toFailure?.let { on ->
                Row(
                    Modifier.fillMaxWidth().clickable { toFailure = !on },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.reached_failure), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(R.string.reached_failure_hint), style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = on, onCheckedChange = { toFailure = it })
                }
            }
            val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf(".", "0", "<"))
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { key ->
                        FilledTonalButton(
                            onClick = {
                                if (key == "<") { fresh = false; value = value.dropLast(1) } else type(key)
                            },
                            enabled = key != "." || allowDecimal,
                            modifier = Modifier.weight(1f).height(56.dp),
                        ) {
                            if (key == "<") Icon(Icons.AutoMirrored.Rounded.Backspace, stringResource(R.string.delete))
                            else Text(key, style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
            if (sameAsLast != null) {
                OutlinedButton(onClick = { value = sameAsLast; fresh = false }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text(stringResource(R.string.same_as_last))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(56.dp)) {
                    Text(stringResource(R.string.cancel))
                }
                Button(onClick = { onDone(value, toFailure) }, modifier = Modifier.weight(1f).height(56.dp)) {
                    Text(stringResource(R.string.done))
                }
            }
        }
    }
}
