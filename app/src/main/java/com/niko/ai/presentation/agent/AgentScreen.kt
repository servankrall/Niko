package com.niko.ai.presentation.agent

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RemoveCircle
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niko.ai.domain.agent.PlanStep
import com.niko.ai.domain.agent.StepOutcome
import com.niko.ai.domain.agent.StepStatus
import com.niko.ai.presentation.common.NikoScaffold
import com.niko.ai.presentation.theme.NikoError
import com.niko.ai.presentation.theme.NikoOffline
import com.niko.ai.presentation.theme.NikoSuccess
import com.niko.ai.presentation.theme.NikoViolet
import com.niko.ai.tools.AgentToolCatalog

/**
 * Autonomous Agent screen (5.0 §1 & §4). The user types a goal; Niko proposes a plan of
 * allowlisted steps (sensitive ones flagged); the user approves; Niko runs it and shows the real
 * per-step results. Nothing runs before approval.
 */
@Composable
fun AgentScreen(vm: AgentViewModel, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()

    NikoScaffold(title = "Ajan", onBack = onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            OutlinedTextField(
                value = state.goal,
                onValueChange = vm::setGoal,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                label = { Text("Ne yapmamı istersin?") },
                placeholder = { Text("Örn: pili söyle, sonra feneri aç") },
                minLines = 1,
                maxLines = 3,
            )

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { vm.generatePlan() },
                    enabled = state.goal.isNotBlank() && state.phase != AgentViewModel.Phase.PLANNING &&
                        state.phase != AgentViewModel.Phase.RUNNING,
                ) { Text("Plan oluştur") }
                if (state.phase == AgentViewModel.Phase.RESULTS || state.phase == AgentViewModel.Phase.BLOCKED) {
                    OutlinedButton(onClick = { vm.reset() }) { Text("Temizle") }
                }
            }

            Spacer(Modifier.height(8.dp))

            Box(Modifier.fillMaxSize()) {
                when (state.phase) {
                    AgentViewModel.Phase.PLANNING, AgentViewModel.Phase.RUNNING ->
                        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = NikoViolet)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                if (state.phase == AgentViewModel.Phase.PLANNING) "Plan hazırlanıyor…" else "Adımlar çalıştırılıyor…",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                    AgentViewModel.Phase.BLOCKED ->
                        BlockedView(message = state.message, errors = state.errors)

                    AgentViewModel.Phase.PLAN_READY ->
                        PlanView(
                            steps = state.plan?.steps.orEmpty(),
                            sensitiveCount = state.sensitiveCount,
                            onApprove = { vm.approveAndRun() },
                        )

                    AgentViewModel.Phase.RESULTS ->
                        ResultsView(outcomes = state.outcomes, completed = state.completed == true)

                    AgentViewModel.Phase.IDLE ->
                        Text(
                            "Niko önce bir plan önerir, sen onaylamadan hiçbir adımı çalıştırmaz. " +
                                "Yalnızca izin listesindeki güvenli işlemleri yapabilir.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        )
                }
            }
        }
    }
}

@Composable
private fun BlockedView(message: String?, errors: List<String>) {
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text(
                message ?: "Devam edemedim.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        items(errors) { e ->
            Text("• $e", style = MaterialTheme.typography.bodyMedium, color = NikoError)
        }
    }
}

@Composable
private fun PlanView(steps: List<PlanStep>, sensitiveCount: Int, onApprove: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            val note = buildString {
                append("${steps.size} adımlık plan.")
                if (sensitiveCount > 0) append(" Bunlardan $sensitiveCount tanesi hassas (değişiklik yapar).")
                append(" Onaylarsan sırayla çalıştırırım.")
            }
            Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(steps) { step -> PlanStepCard(step) }
        item {
            Spacer(Modifier.height(4.dp))
            Button(onClick = onApprove, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.size(6.dp))
                Text(if (sensitiveCount > 0) "Onayla ve çalıştır (hassas adımlar dâhil)" else "Onayla ve çalıştır")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PlanStepCard(step: PlanStep) {
    val spec = AgentToolCatalog.find(step.tool)
    val title = spec?.titleTr ?: step.tool
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                if (spec?.sensitive == true) {
                    Icon(Icons.Rounded.Warning, contentDescription = "Hassas", tint = NikoViolet, modifier = Modifier.size(18.dp))
                }
            }
            if (step.args.isNotEmpty()) {
                Text(
                    step.args.entries.joinToString(", ") { "${it.key}: ${it.value}" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (step.rationale.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(step.rationale, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ResultsView(outcomes: List<StepOutcome>, completed: Boolean) {
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text(
                if (completed) "Planı tamamladım." else "Planı durdurdum; aşağıda ne olduğunu görebilirsin.",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (completed) NikoSuccess else MaterialTheme.colorScheme.onSurface,
            )
        }
        items(outcomes) { outcome -> OutcomeRow(outcome) }
    }
}

@Composable
private fun OutcomeRow(outcome: StepOutcome) {
    val (icon, tint) = when (outcome.status) {
        StepStatus.SUCCESS -> Icons.Rounded.CheckCircle to NikoSuccess
        StepStatus.FAILED -> Icons.Rounded.Cancel to NikoError
        StepStatus.SKIPPED -> Icons.Rounded.RemoveCircle to NikoOffline
        StepStatus.CANCELLED -> Icons.Rounded.RemoveCircle to NikoOffline
    }
    val title = AgentToolCatalog.find(outcome.step.tool)?.titleTr ?: outcome.step.tool
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                if (outcome.message.isNotBlank()) {
                    Text(outcome.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
