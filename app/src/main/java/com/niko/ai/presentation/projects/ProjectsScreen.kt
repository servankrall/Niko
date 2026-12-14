package com.niko.ai.presentation.projects

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niko.ai.domain.model.ProjectStatus
import com.niko.ai.presentation.common.NikoScaffold
import com.niko.ai.presentation.theme.NikoOffline
import com.niko.ai.presentation.theme.NikoSuccess
import com.niko.ai.presentation.theme.NikoViolet

fun ProjectStatus.labelTr(): String = when (this) {
    ProjectStatus.ACTIVE -> "Aktif"
    ProjectStatus.PAUSED -> "Duraklatıldı"
    ProjectStatus.DONE -> "Tamamlandı"
}

fun ProjectStatus.color() = when (this) {
    ProjectStatus.ACTIVE -> NikoViolet
    ProjectStatus.PAUSED -> NikoOffline
    ProjectStatus.DONE -> NikoSuccess
}

@Composable
fun ProjectsScreen(
    vm: ProjectsViewModel,
    onBack: () -> Unit,
    onOpenProject: (Long) -> Unit,
) {
    val projects by vm.projects.collectAsStateWithLifecycle()
    var showDialog by remember { mutableStateOf(false) }

    NikoScaffold(
        title = "Projeler",
        onBack = onBack,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showDialog = true },
                containerColor = NikoViolet,
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Proje ekle")
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (projects.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "Henüz bir proje yok. Buradan ekleyebilir ya da Niko'ya \"yeni proje: ...\" " +
                            "diyebilirsin. Üzerinde çalıştıkça aşamaları, kararları ve görevleri kaydedebilirsin.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(projects, key = { it.id }) { project ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { onOpenProject(project.id) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        project.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    AssistChip(
                                        onClick = {},
                                        label = {
                                            Text(
                                                project.status.labelTr(),
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        },
                                        colors = AssistChipDefaults.assistChipColors(
                                            labelColor = project.status.color(),
                                        ),
                                    )
                                }
                                if (project.description.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        project.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        NewProjectDialog(
            onDismiss = { showDialog = false },
            onCreate = { name, desc ->
                vm.create(name, desc)
                showDialog = false
            },
        )
    }
}

@Composable
private fun NewProjectDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onCreate(name, description) },
            ) { Text("Oluştur") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
        title = { Text("Yeni proje") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Proje adı") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Açıklama (isteğe bağlı)") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4,
                )
            }
        },
    )
}
