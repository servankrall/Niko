package com.niko.ai.presentation.proactive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niko.ai.domain.proactive.Suggestion
import com.niko.ai.domain.proactive.SuggestionAction
import com.niko.ai.presentation.common.NikoScaffold
import com.niko.ai.presentation.theme.NikoViolet

@Composable
fun ProactiveScreen(
    vm: ProactiveViewModel,
    onBack: () -> Unit,
    onOpenProject: (Long) -> Unit,
    onOpenReminders: () -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var proposeTitle by remember { mutableStateOf<String?>(null) }

    NikoScaffold(title = "Öneriler", onBack = onBack) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.loading -> {
                    CircularProgressIndicator(
                        color = NikoViolet,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                state.suggestions.isEmpty() -> {
                    Text(
                        "Şu an önerecek bir şeyim yok. Projelerine görev ekledikçe ya da hatırlatıcı " +
                            "kurdukça burada sana yardımcı olacak öneriler çıkar. Senin onayın olmadan " +
                            "hiçbir şey oluşturmam.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center).padding(32.dp),
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp),
                    ) {
                        items(state.suggestions, key = { it.id }) { suggestion ->
                            SuggestionCard(
                                suggestion = suggestion,
                                onAct = {
                                    when (val action = suggestion.action) {
                                        is SuggestionAction.OpenProject -> onOpenProject(action.projectId)
                                        SuggestionAction.OpenReminders -> onOpenReminders()
                                        is SuggestionAction.ProposeReminder -> proposeTitle = action.title
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    proposeTitle?.let { title ->
        AlertDialog(
            onDismissRequest = { proposeTitle = null },
            confirmButton = {
                TextButton(onClick = {
                    vm.createReminder(title)
                    proposeTitle = null
                }) { Text("Kur") }
            },
            dismissButton = { TextButton(onClick = { proposeTitle = null }) { Text("Vazgeç") } },
            title = { Text("Hatırlatıcı kurulsun mu?") },
            text = { Text("«$title» için 1 saat sonra bir hatırlatıcı kurayım mı?") },
        )
    }

    state.justCreated?.let { title ->
        AlertDialog(
            onDismissRequest = { vm.consumeJustCreated() },
            confirmButton = { TextButton(onClick = { vm.consumeJustCreated() }) { Text("Tamam") } },
            title = { Text("Hatırlatıcı kuruldu") },
            text = { Text("«$title» için 1 saat sonra hatırlatacağım.") },
        )
    }
}

@Composable
private fun SuggestionCard(suggestion: Suggestion, onAct: () -> Unit) {
    val actionLabel = when (suggestion.action) {
        is SuggestionAction.OpenProject -> "Projeyi aç"
        SuggestionAction.OpenReminders -> "Hatırlatıcıları aç"
        is SuggestionAction.ProposeReminder -> "Hatırlatıcı kur"
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                suggestion.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (suggestion.detail.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    suggestion.detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onAct) { Text(actionLabel, color = NikoViolet) }
        }
    }
}
