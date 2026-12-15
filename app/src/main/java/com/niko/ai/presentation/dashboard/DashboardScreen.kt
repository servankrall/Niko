package com.niko.ai.presentation.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niko.ai.core.TURKISH
import com.niko.ai.domain.dashboard.CapabilityAvailability
import com.niko.ai.domain.dashboard.CapabilityStatus
import com.niko.ai.domain.dashboard.DailySnapshot
import com.niko.ai.domain.dashboard.DashboardProject
import com.niko.ai.domain.dashboard.DashboardReminder
import com.niko.ai.presentation.common.NikoScaffold
import com.niko.ai.presentation.theme.NikoOffline
import com.niko.ai.presentation.theme.NikoSuccess
import com.niko.ai.presentation.theme.NikoViolet
import java.text.SimpleDateFormat
import java.util.Date

/**
 * Smart Daily Dashboard (5.0 §8 & §11). Shows a greeting, today's reminders, active projects,
 * a couple of proactive suggestions, and an honest "what works right now" availability panel —
 * all built from stored data. The keyless on-device features are highlighted first.
 */
@Composable
fun DashboardScreen(
    vm: DashboardViewModel,
    onBack: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenProject: (Long) -> Unit,
    onOpenSuggestions: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()

    NikoScaffold(title = "Panelim", onBack = onBack) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val snapshot = state.snapshot
            when {
                state.loading && snapshot == null ->
                    CircularProgressIndicator(color = NikoViolet, modifier = Modifier.align(Alignment.Center))

                snapshot == null ->
                    Text(
                        "Panel şu an yüklenemedi.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center).padding(32.dp),
                    )

                else -> DashboardContent(
                    snapshot = snapshot,
                    onOpenReminders = onOpenReminders,
                    onOpenProject = onOpenProject,
                    onOpenSuggestions = onOpenSuggestions,
                    onOpenSettings = onOpenSettings,
                )
            }
        }
    }
}

@Composable
private fun DashboardContent(
    snapshot: DailySnapshot,
    onOpenReminders: () -> Unit,
    onOpenProject: (Long) -> Unit,
    onOpenSuggestions: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
    ) {
        item {
            Column {
                Text(
                    snapshot.greeting,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    snapshot.summaryLine,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // --- Today's reminders ---
        if (snapshot.dueToday.isNotEmpty() || snapshot.upcoming.isNotEmpty()) {
            item {
                SectionCard(
                    title = "Bugün",
                    icon = { Icon(Icons.Rounded.Notifications, null, tint = NikoViolet) },
                    onAction = onOpenReminders,
                    actionLabel = "Tümü",
                ) {
                    if (snapshot.dueToday.isEmpty()) {
                        Text(
                            "Bugün için hatırlatıcın yok.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    snapshot.dueToday.forEach { ReminderRow(it) }
                    if (snapshot.upcoming.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Yaklaşanlar",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        snapshot.upcoming.forEach { ReminderRow(it) }
                    }
                }
            }
        }

        // --- Active projects ---
        if (snapshot.activeProjects.isNotEmpty()) {
            item {
                SectionCard(
                    title = "Aktif projeler",
                    icon = { Icon(Icons.Rounded.FolderSpecial, null, tint = NikoViolet) },
                ) {
                    snapshot.activeProjects.forEach { project ->
                        ProjectRow(project, onClick = { onOpenProject(project.projectId) })
                    }
                }
            }
        }

        // --- Proactive suggestions (first few) ---
        if (snapshot.suggestions.isNotEmpty()) {
            item {
                SectionCard(
                    title = "Öneriler",
                    icon = { Icon(Icons.Rounded.TipsAndUpdates, null, tint = NikoViolet) },
                    onAction = onOpenSuggestions,
                    actionLabel = "Tümü",
                ) {
                    snapshot.suggestions.take(3).forEach { suggestion ->
                        Text(
                            "• ${suggestion.title}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(vertical = 2.dp),
                        )
                    }
                }
            }
        }

        // --- Availability indicator (§11) ---
        item {
            SectionCard(
                title = "Şu an neler yapabilirim",
                icon = { Icon(Icons.Rounded.CheckCircle, null, tint = NikoSuccess) },
            ) {
                Text(
                    "İnternet ya da API anahtarı gerekmeden ${snapshot.keylessReadyCount} özelliğim hazır.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                val onDevice = snapshot.capabilities.filter { it.onDevice }
                val aiBacked = snapshot.capabilities.filterNot { it.onDevice }
                onDevice.forEach { CapabilityRow(it, onConfigure = onOpenSettings) }
                if (aiBacked.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Yapay zekâ ile (sağlayıcı + internet gerekir)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    aiBacked.forEach { CapabilityRow(it, onConfigure = onOpenSettings) }
                }
            }
        }

        if (snapshot.noteCount > 0) {
            item {
                Text(
                    "Hafızanda ${snapshot.noteCount} kayıt tutuyorum.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    icon: @Composable () -> Unit,
    onAction: (() -> Unit)? = null,
    actionLabel: String = "",
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                icon()
                Spacer(Modifier.size(8.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (onAction != null && actionLabel.isNotBlank()) {
                    TextButton(onClick = onAction) { Text(actionLabel, color = NikoViolet) }
                }
            }
            Spacer(Modifier.height(6.dp))
            content()
        }
    }
}

private val reminderFmt = SimpleDateFormat("d MMM HH:mm", TURKISH)

@Composable
private fun ReminderRow(reminder: DashboardReminder) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            reminder.title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.size(8.dp))
        Text(
            if (reminder.overdue) "gecikti" else reminderFmt.format(Date(reminder.triggerAtMillis)),
            style = MaterialTheme.typography.labelMedium,
            color = if (reminder.overdue) NikoViolet else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ProjectRow(project: DashboardProject, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            project.name,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        val label = if (project.openTaskCount > 0) "${project.openTaskCount} açık görev" else "görev yok"
        TextButton(onClick = onClick) { Text(label, color = NikoViolet) }
    }
}

@Composable
private fun CapabilityRow(status: CapabilityStatus, onConfigure: () -> Unit) {
    val color = when (status.availability) {
        CapabilityAvailability.AVAILABLE -> NikoSuccess
        CapabilityAvailability.NEEDS_SETUP -> NikoViolet
        CapabilityAvailability.NEEDS_INTERNET -> NikoOffline
        CapabilityAvailability.OFF -> NikoOffline
    }
    val dotIcon = when (status.availability) {
        CapabilityAvailability.AVAILABLE -> Icons.Rounded.CheckCircle
        CapabilityAvailability.NEEDS_SETUP -> Icons.Rounded.Settings
        CapabilityAvailability.NEEDS_INTERNET -> Icons.Rounded.CloudOff
        CapabilityAvailability.OFF -> Icons.Rounded.Block
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(dotIcon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(Modifier.size(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                status.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (status.note.isNotBlank()) {
                Text(
                    status.note,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (status.availability == CapabilityAvailability.NEEDS_SETUP) {
            TextButton(onClick = onConfigure) { Text("Ayarla", color = NikoViolet) }
        } else {
            // A small coloured status dot keeps the row legible without another label.
            Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        }
    }
}
