package com.niko.ai.presentation.research

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niko.ai.domain.research.ResearchResult
import com.niko.ai.domain.research.ResearchSource
import com.niko.ai.domain.research.ResearchUnavailable
import com.niko.ai.presentation.common.NikoScaffold
import com.niko.ai.presentation.theme.NikoOffline
import com.niko.ai.presentation.theme.NikoViolet

/**
 * Smart Research Mode (4.0 §6). Shows REAL web-search sources as the primary output; any AI
 * summary is clearly labelled and grounded strictly on those sources. Honest, actionable states
 * when research is unavailable, plus an always-available "open in browser" fallback.
 */
@Composable
fun ResearchScreen(vm: ResearchViewModel, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current

    NikoScaffold(title = "Araştırma", onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = vm::onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Ne araştırayım?") },
                maxLines = 3,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = vm::research,
                    enabled = state.query.isNotBlank() && !state.loading,
                ) { Text("Araştır") }
                if (state.query.isNotBlank()) {
                    OutlinedButton(onClick = {
                        uriHandler.openUri("https://duckduckgo.com/?q=" + Uri.encode(state.query.trim()))
                    }) { Text("Tarayıcıda ara") }
                }
            }
            Spacer(Modifier.height(12.dp))

            Box(Modifier.fillMaxSize()) {
                val result = state.result
                when {
                    state.loading -> CircularProgressIndicator(
                        color = NikoViolet,
                        modifier = Modifier.align(Alignment.Center),
                    )

                    result == null -> Text(
                        "İnternette gerçek kaynaklar arar, bulduğum sayfaları listelerim. Sağlayıcı " +
                            "hazırsa kaynaklara dayalı kısa bir özet de çıkarırım. Kaynak ya da sonuç " +
                            "uydurmam; bulamazsam bulamadığımı söylerim.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center).padding(16.dp),
                        textAlign = TextAlign.Center,
                    )

                    result is ResearchResult.Success -> SuccessContent(result) { url ->
                        uriHandler.openUri(url)
                    }

                    result is ResearchResult.Unavailable -> Text(
                        unavailableMessage(result.reason, result.detail),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center).padding(16.dp),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun SuccessContent(result: ResearchResult.Success, onOpen: (String) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp),
    ) {
        result.summary?.let { summary ->
            item { SummaryCard(summary, result.summaryFromProvider) }
        }
        item {
            Text(
                "Kaynaklar (${result.sources.size})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        items(result.sources) { source ->
            SourceCard(source, onOpen)
        }
    }
}

@Composable
private fun SummaryCard(summary: String, fromProvider: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = NikoViolet.copy(alpha = 0.12f)),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                if (fromProvider) "Arama sağlayıcısının özeti" else "Yapay zekâ özeti",
                style = MaterialTheme.typography.labelMedium,
                color = NikoViolet,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "Yalnızca aşağıdaki kaynaklara dayanır — lütfen kaynakları da kontrol et.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun SourceCard(source: ResearchSource, onOpen: (String) -> Unit) {
    val host = runCatching { Uri.parse(source.url).host }.getOrNull()?.removePrefix("www.").orEmpty()
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        onClick = { onOpen(source.url) },
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                source.title.ifBlank { host.ifBlank { source.url } },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (host.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(host, style = MaterialTheme.typography.labelSmall, color = NikoViolet)
            }
            if (source.snippet.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    source.snippet,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Kaynağı aç →",
                style = MaterialTheme.typography.labelMedium,
                color = NikoOffline,
            )
        }
    }
}

private fun unavailableMessage(reason: ResearchUnavailable, detail: String?): String = when (reason) {
    ResearchUnavailable.OFFLINE ->
        "Araştırma için internet gerekiyor; şu an çevrimdışısın ya da çevrimdışı moddasın. " +
            "Bağlanınca tekrar dene."

    ResearchUnavailable.BACKEND_NOT_SET ->
        "Gerçek web araması için Niko Backend adresi gerekiyor (arama anahtarı güvenlik için " +
            "yalnızca sunucuda tutulur, uygulamaya gömülmez). Ayarlar > Yapay Zekâ bölümünden " +
            "backend adresini ekleyebilirsin. O zamana kadar üstteki \"Tarayıcıda ara\"yı kullan."

    ResearchUnavailable.NOT_CONFIGURED ->
        "Backend'e ulaştım ama orada bir arama sağlayıcısı ayarlı değil. Sunucuda arama " +
            "sağlayıcısı ve anahtarı tanımlanınca gerçek kaynaklarla araştırırım. Şimdilik üstteki " +
            "\"Tarayıcıda ara\"yı kullanabilirsin."

    ResearchUnavailable.NO_RESULTS ->
        "Bu sorgu için sonuç bulamadım. Farklı kelimelerle dener misin? \"Tarayıcıda ara\" ile de " +
            "bakabilirsin."

    ResearchUnavailable.ERROR ->
        "Araştırma sırasında bir sorun oldu" + (detail?.let { " ($it)" } ?: "") +
            ". Birazdan tekrar dene; dilersen \"Tarayıcıda ara\"yı kullan."
}
