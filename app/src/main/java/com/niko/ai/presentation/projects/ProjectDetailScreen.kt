package com.niko.ai.presentation.projects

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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niko.ai.domain.model.Project
import com.niko.ai.domain.model.ProjectEntry
import com.niko.ai.domain.model.ProjectEntryType
import com.niko.ai.domain.model.ProjectStatus
import com.niko.ai.presentation.common.NikoScaffold
import com.niko.ai.presentation.theme.NikoAccentPink
import com.niko.ai.presentation.theme.NikoViolet

fun ProjectEntryType.labelTr(): String = when (this) {
    ProjectEntryType.STAGE -> "Aşama"
    ProjectEntryType.DECISION -> "Karar"
    ProjectEntryType.TASK -> "Görev"
    ProjectEntryType.NOTE -> "Not"
    ProjectEntryType.SESSION_SUMMARY -> "Oturum özeti"
}

@Composable
fun ProjectDetailScreen(
    vm: ProjectsViewModel,
    projectId: Long,
    onBack: () -> Unit,
) {
    val project by remember(projectId) { vm.projectFlow(projectId) }
        .collectAsStateWithLifecycle(null)
    val entries by remember(projectId) { vm.entriesFlow(projectId) }
        .collectAsStateWithLifecycle(emptyList())

    // Once the project has loaded and is later removed (deleted), leave the screen.
    val wasLoaded = remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(project) {
        if (project != null) wasLoaded.value = true
        else if (wasLoaded.value) onBack()
    }

    var showAddEntry by remember { mutableStateOf(false) }
    var showEdit by remember { mutableStateOf(false) }
    var showDeleteProject by remember { mutableStateOf(false) }

    val p = project
    NikoScaffold(
        title = p?.name ?: "Proje",
        onBack = onBack,
        floatingActionButton = {
            if (p != null) {
                FloatingActionButton(
                    onClick = { showAddEntry = true },
                    containerColor = NikoViolet,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Kayıt ekle")
                }
            }
        },
    ) { padding ->
        if (p == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(
                    "Yükleniyor…",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@NikoScaffold
        }

        val openTasks = entries.filter { it.type == ProjectEntryType.TASK && !it.done }
        val doneTasks = entries.filter { it.type == ProjectEntryType.TASK && it.done }
        val stages = entries.filter { it.type == ProjectEntryType.STAGE }
        val decisions = entries.filter { it.type == ProjectEntryType.DECISION }
        val notes = entries.filter { it.type == ProjectEntryType.NOTE }
        val summaries = entries.filter { it.type == ProjectEntryType.SESSION_SUMMARY }
            .sortedByDescending { it.createdAt }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                HeaderCard(
                    project = p,
                    onCycleStatus = { vm.updateProject(p.copy(status = it.next(), updatedAt = System.currentTimeMillis())) },
                    onEdit = { showEdit = true },
                )
            }

            if (entries.isEmpty()) {
                item {
                    Text(
                        "Bu projeye henüz bir şey eklenmemiş. Aşağıdaki + ile aşama, karar, görev " +
                            "veya not ekleyebilirsin.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }

            section("Görevler", openTasks + doneTasks) { e ->
                TaskRow(
                    entry = e,
                    onToggle = { vm.setTaskDone(e.id, it) },
                    onDelete = { vm.deleteEntry(e.id) },
                )
            }
            section("Aşamalar", stages) { e ->
                EntryRow(e) { vm.deleteEntry(e.id) }
            }
            section("Kararlar", decisions) { e ->
                EntryRow(e) { vm.deleteEntry(e.id) }
            }
            section("Oturum özetleri", summaries) { e ->
                EntryRow(e) { vm.deleteEntry(e.id) }
            }
            section("Notlar", notes) { e ->
                EntryRow(e) { vm.deleteEntry(e.id) }
            }

            item {
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { showDeleteProject = true }) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = NikoAccentPink, modifier = Modifier.height(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Projeyi sil", color = NikoAccentPink)
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showAddEntry && p != null) {
        AddEntryDialog(
            onDismiss = { showAddEntry = false },
            onAdd = { type, content ->
                vm.addEntry(p.id, type, content)
                showAddEntry = false
            },
        )
    }

    if (showEdit && p != null) {
        EditProjectDialog(
            project = p,
            onDismiss = { showEdit = false },
            onSave = { name, desc ->
                vm.updateProject(p.copy(name = name.trim(), description = desc.trim(), updatedAt = System.currentTimeMillis()))
                showEdit = false
            },
        )
    }

    if (showDeleteProject && p != null) {
        AlertDialog(
            onDismissRequest = { showDeleteProject = false },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteProject = false
                    vm.deleteProject(p.id)
                }) { Text("Sil", color = NikoAccentPink) }
            },
            dismissButton = { TextButton(onClick = { showDeleteProject = false }) { Text("Vazgeç") } },
            title = { Text("Projeyi sil") },
            text = { Text("\"${p.name}\" ve içindeki tüm kayıtlar silinecek. Bu geri alınamaz.") },
        )
    }
}

private fun ProjectStatus.next(): ProjectStatus = when (this) {
    ProjectStatus.ACTIVE -> ProjectStatus.PAUSED
    ProjectStatus.PAUSED -> ProjectStatus.DONE
    ProjectStatus.DONE -> ProjectStatus.ACTIVE
}

@Composable
private fun HeaderCard(
    project: Project,
    onCycleStatus: (ProjectStatus) -> Unit,
    onEdit: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AssistChip(
                    onClick = { onCycleStatus(project.status) },
                    label = { Text(project.status.labelTr(), style = MaterialTheme.typography.labelSmall) },
                    colors = AssistChipDefaults.assistChipColors(labelColor = project.status.color()),
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Projeyi düzenle", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (project.description.isNotBlank()) {
                Text(
                    project.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            } else {
                Text(
                    "Açıklama yok. Düzenle simgesiyle ekleyebilirsin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TaskRow(entry: ProjectEntry, onToggle: (Boolean) -> Unit, onDelete: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = entry.done, onCheckedChange = onToggle)
            Text(
                entry.content,
                style = MaterialTheme.typography.bodyMedium,
                color = if (entry.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (entry.done) TextDecoration.LineThrough else null,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.Delete, contentDescription = "Sil", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun EntryRow(entry: ProjectEntry, onDelete: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                entry.content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.Delete, contentDescription = "Sil", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddEntryDialog(
    onDismiss: () -> Unit,
    onAdd: (ProjectEntryType, String) -> Unit,
) {
    var type by remember { mutableStateOf(ProjectEntryType.TASK) }
    var content by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }

    // Session summaries are produced automatically from conversations, so they are not offered here.
    val choices = listOf(
        ProjectEntryType.TASK,
        ProjectEntryType.STAGE,
        ProjectEntryType.DECISION,
        ProjectEntryType.NOTE,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { if (content.isNotBlank()) onAdd(type, content) }) { Text("Ekle") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
        title = { Text("Kayıt ekle") },
        text = {
            Column {
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = type.labelTr(),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Tür") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        choices.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c.labelTr()) },
                                onClick = { type = c; expanded = false },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("İçerik") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 5,
                )
            }
        },
    )
}

@Composable
private fun EditProjectDialog(
    project: Project,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var name by remember { mutableStateOf(project.name) }
    var description by remember { mutableStateOf(project.description) }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { if (name.isNotBlank()) onSave(name, description) }) { Text("Kaydet") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
        title = { Text("Projeyi düzenle") },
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
                    label = { Text("Açıklama") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4,
                )
            }
        },
    )
}

/** Adds a titled section with its rows to the list, skipping empty sections. */
private fun androidx.compose.foundation.lazy.LazyListScope.section(
    title: String,
    items: List<ProjectEntry>,
    row: @Composable (ProjectEntry) -> Unit,
) {
    if (items.isEmpty()) return
    item(key = "header_$title") {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = NikoViolet,
            modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
        )
    }
    items(items, key = { it.id }) { row(it) }
}
