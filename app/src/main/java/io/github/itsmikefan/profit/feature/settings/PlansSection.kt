package io.github.itsmikefan.profit.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.itsmikefan.profit.ProFitApplication
import io.github.itsmikefan.profit.R
import kotlinx.coroutines.launch

/** Settings block: which plan is active, and a new one from the quiz. Nothing changes unless tapped. */
@Composable
fun PlansSection(onNewPlan: () -> Unit) {
    val dao = (LocalContext.current.applicationContext as ProFitApplication).db.training()
    val plans by dao.plans().collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.training_plan), style = MaterialTheme.typography.titleMedium)
        plans.forEach { p ->
            Row(
                Modifier.fillMaxWidth().selectable(p.isActive, role = Role.RadioButton) { scope.launch { dao.setActivePlan(p.id) } }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = p.isActive, onClick = null)
                Column(Modifier.padding(start = 12.dp)) {
                    Text(p.name)
                    Text(stringResource(R.string.plan_started, p.startDate.toString()), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (plans.size > 1) Text(stringResource(R.string.plans_hint), style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = onNewPlan) { Text(stringResource(R.string.new_plan_from_quiz)) }
    }
}
