package com.niko.ai.presentation.document

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niko.ai.presentation.common.NikoScaffold
import com.niko.ai.presentation.theme.NikoOffline
import com.niko.ai.presentation.theme.NikoViolet

@Composable
fun DocumentScreen(vm: DocumentViewModel, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    var prompt by remember { mutableStateOf("") }

    val pickDocument = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.openUri(uri)
    }

    NikoScaffold(title = "Belge Analizi", onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Bir PDF ya da metin dosyası seç. Niko metni cihazda, çevrimdışı ve API anahtarı " +
                    "olmadan çıkarır. Dilersen çevrimiçiyken yapay zekâ bu metni özetler ya da " +
                    "sorularını yalnızca belgeye dayanarak yanıtlar.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Button(
                onClick = { pickDocument.launch(arrayOf("application/pdf", "text/*")) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Dosya seç (PDF veya metin)")
            }

            if (state.extracting) {
                LoadingRow("Metin çıkarılıyor…")
            }

            state.message?.let { message ->
                InfoCard(message)
            }

            state.document?.let { doc ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(14.dp)) {
                        Text("BELGE", style = MaterialTheme.typography.labelSmall, color = NikoOffline)
                        Spacer(Modifier.height(4.dp))
                        Text(vm.describe(doc), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }

                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Soru (boş bırakırsan özetler)") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3,
                )

                Button(
                    onClick = { vm.summarize(prompt) },
                    enabled = !state.summarizing,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Summarize, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (prompt.isBlank()) "Özetle" else "Yanıtla")
                }

                if (state.summarizing) {
                    LoadingRow("Yapay zekâ belgeyi okuyor…")
                }

                state.summaryMessage?.let { InfoCard(it) }

                if (state.summaryText.isNotBlank()) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(14.dp)) {
                            Text("YAPAY ZEKÂ · BELGEYE DAYALI", style = MaterialTheme.typography.labelSmall, color = NikoViolet)
                            Spacer(Modifier.height(6.dp))
                            Text(state.summaryText, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }

                // The real extracted text is always available to read, even with no AI.
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(14.dp)) {
                        Text("ÇIKARILAN METİN", style = MaterialTheme.typography.labelSmall, color = NikoOffline)
                        Spacer(Modifier.height(6.dp))
                        Text(doc.text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingRow(label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = NikoViolet)
        Spacer(Modifier.width(10.dp))
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun InfoCard(message: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(14.dp),
        )
    }
}
