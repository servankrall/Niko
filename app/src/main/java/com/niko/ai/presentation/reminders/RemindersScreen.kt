package com.niko.ai.presentation.reminders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niko.ai.domain.model.Reminder
import com.niko.ai.domain.model.RepeatMode
import com.niko.ai.presentation.common.NikoScaffold
import com.niko.ai.presentation.theme.NikoViolet
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun RepeatMode.labelTr(): String = when (this) {
    RepeatMode.ONCE -> "Bir kez"
    RepeatMode.DAILY -> "Her gün"
    RepeatMode.WEEKLY -> "Her hafta"
}

@Composable
fun RemindersScreen(vm: RemindersViewModel, onBack: () -> Unit) {
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    var showDialog by remember { mutableStateOf(false) }
    val fmt = remember { SimpleDateFormat("d MMM EEEE, HH:mm", Locale("tr", "TR")) }

    NikoScaffold(
        title = "Hatırlatıcılar",
        onBack = onBack,
        floatingActionButton = {
            FloatingActionButton(onClick = { showDialog = true }, containerColor = NikoViolet) {
                Icon(Icons.Rounded.Add, contentDescription = "Ekle")
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (reminders.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "Hatırlatıcın yok. Buradan ekleyebilir ya da Niko'ya \"bana ... hatırlat\" diyebilirsin.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(reminders, key = { it.id }) { r ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = r.completed,
                                    onCheckedChange = { vm.setCompleted(r, it) },
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        r.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textDecoration = if (r.completed) TextDecoration.LineThrough else TextDecoration.None,
                                    )
                                    Text(
                                        "${fmt.format(Date(r.triggerAtMillis))} · ${r.repeat.labelTr()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(checked = r.enabled, onCheckedChange = { vm.toggleEnabled(r) })
                                IconButton(onClick = { vm.delete(r) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Sil", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        AddReminderDialog(
            onDismiss = { showDialog = false },
            onAdd = { title, triggerAt, repeat ->
                vm.add(title, triggerAt, repeat)
                showDialog = false
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddReminderDialog(
    onDismiss: () -> Unit,
    onAdd: (String, Long, RepeatMode) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var presetIndex by remember { mutableStateOf(2) }
    var repeat by remember { mutableStateOf(RepeatMode.ONCE) }

    val presets = remember { reminderPresets() }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onAdd(title, presets[presetIndex].second, repeat) }) { Text("Kur") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
        title = { Text("Yeni hatırlatıcı") },
        text = {
            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Ne hatırlatayım?") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Spacer(Modifier.height(10.dp))
                Text("Ne zaman?", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.forEachIndexed { i, (label, _) ->
                        FilterChip(
                            selected = presetIndex == i,
                            onClick = { presetIndex = i },
                            label = { Text(label) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Tekrar", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                RepeatMode.entries.forEach { mode ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = repeat == mode, onClick = { repeat = mode })
                        Text(mode.labelTr(), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
    )
}

private fun reminderPresets(): List<Pair<String, Long>> {
    val now = System.currentTimeMillis()
    fun todayAt(hour: Int): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= now) cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }
    fun tomorrowAt(hour: Int): Long {
        val cal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }
    return listOf(
        "1 dk sonra" to now + 60_000L,
        "1 saat sonra" to now + 3_600_000L,
        "Bu akşam 20:00" to todayAt(20),
        "Yarın 09:00" to tomorrowAt(9),
    )
}
