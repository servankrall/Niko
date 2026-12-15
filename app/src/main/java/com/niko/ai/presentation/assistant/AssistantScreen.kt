package com.niko.ai.presentation.assistant

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niko.ai.domain.model.Message
import com.niko.ai.domain.model.OrbState
import com.niko.ai.domain.model.ResponseSource
import com.niko.ai.domain.model.Sender
import com.niko.ai.presentation.orb.NikoOrb
import com.niko.ai.presentation.theme.NikoAccentPink
import com.niko.ai.presentation.theme.NikoOffline
import com.niko.ai.presentation.theme.NikoSuccess
import com.niko.ai.presentation.theme.NikoViolet

@Composable
fun AssistantScreen(
    vm: AssistantViewModel,
    onOpenHistory: () -> Unit,
    onOpenMemory: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenVision: () -> Unit,
    onOpenDocument: () -> Unit,
    onOpenSuggestions: () -> Unit,
    onOpenDashboard: () -> Unit,
    onOpenAgent: () -> Unit,
    onOpenResearch: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenSettings: () -> Unit,
    onMicClick: () -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    androidx.compose.runtime.LaunchedEffect(state.messages.size, state.draftResponse) {
        val count = state.messages.size
        if (count > 0) listState.animateScrollToItem(count)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp),
    ) {
        TopBar(
            online = state.isOnline,
            offlineOnly = state.offlineOnly,
            onOpenHistory = onOpenHistory,
            onOpenMemory = onOpenMemory,
            onOpenProjects = onOpenProjects,
            onOpenVision = onOpenVision,
            onOpenDocument = onOpenDocument,
            onOpenSuggestions = onOpenSuggestions,
            onOpenDashboard = onOpenDashboard,
            onOpenAgent = onOpenAgent,
            onOpenResearch = onOpenResearch,
            onOpenReminders = onOpenReminders,
            onOpenSettings = onOpenSettings,
        )

        // Orb area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                NikoOrb(
                    state = state.orbState,
                    amplitude = state.amplitude,
                    modifier = Modifier.size(240.dp),
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = state.assistantName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = state.statusLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (state.partialText.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "“${state.partialText}”",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NikoViolet,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 320.dp),
                    )
                }
            }
        }

        // Transcript
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(state.messages) { msg ->
                MessageBubble(msg)
            }
            if (state.draftResponse.isNotBlank()) {
                item {
                    MessageBubble(
                        Message(
                            conversationId = 0,
                            sender = Sender.NIKO,
                            content = state.draftResponse,
                            source = ResponseSource.ONLINE,
                        ),
                    )
                }
            }
        }

        InputBar(
            text = input,
            onTextChange = { input = it },
            onSend = {
                val t = input.trim()
                if (t.isNotEmpty()) {
                    vm.submit(t)
                    input = ""
                }
            },
            orbState = state.orbState,
            onMicClick = onMicClick,
        )
    }
}

@Composable
private fun TopBar(
    online: Boolean,
    offlineOnly: Boolean,
    onOpenHistory: () -> Unit,
    onOpenMemory: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenVision: () -> Unit,
    onOpenDocument: () -> Unit,
    onOpenSuggestions: () -> Unit,
    onOpenDashboard: () -> Unit,
    onOpenAgent: () -> Unit,
    onOpenResearch: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ConnectionChip(online = online, offlineOnly = offlineOnly)
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onOpenMemory) {
            Icon(Icons.Rounded.Lightbulb, contentDescription = "Hafıza", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onOpenVision) {
            Icon(Icons.Rounded.Image, contentDescription = "Görsel Zekâ", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Menü", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("Panelim") },
                    leadingIcon = { Icon(Icons.Rounded.Today, contentDescription = null) },
                    onClick = { menuOpen = false; onOpenDashboard() },
                )
                DropdownMenuItem(
                    text = { Text("Ajan") },
                    leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                    onClick = { menuOpen = false; onOpenAgent() },
                )
                DropdownMenuItem(
                    text = { Text("Belge Analizi") },
                    leadingIcon = { Icon(Icons.Rounded.Description, contentDescription = null) },
                    onClick = { menuOpen = false; onOpenDocument() },
                )
                DropdownMenuItem(
                    text = { Text("Öneriler") },
                    leadingIcon = { Icon(Icons.Rounded.TipsAndUpdates, contentDescription = null) },
                    onClick = { menuOpen = false; onOpenSuggestions() },
                )
                DropdownMenuItem(
                    text = { Text("Araştırma") },
                    leadingIcon = { Icon(Icons.Rounded.TravelExplore, contentDescription = null) },
                    onClick = { menuOpen = false; onOpenResearch() },
                )
                DropdownMenuItem(
                    text = { Text("Projeler") },
                    leadingIcon = { Icon(Icons.Rounded.FolderSpecial, contentDescription = null) },
                    onClick = { menuOpen = false; onOpenProjects() },
                )
                DropdownMenuItem(
                    text = { Text("Geçmiş") },
                    leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null) },
                    onClick = { menuOpen = false; onOpenHistory() },
                )
                DropdownMenuItem(
                    text = { Text("Hatırlatıcılar") },
                    leadingIcon = { Icon(Icons.Rounded.Notifications, contentDescription = null) },
                    onClick = { menuOpen = false; onOpenReminders() },
                )
                DropdownMenuItem(
                    text = { Text("Ayarlar") },
                    leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                    onClick = { menuOpen = false; onOpenSettings() },
                )
            }
        }
    }
}

@Composable
private fun ConnectionChip(online: Boolean, offlineOnly: Boolean) {
    val (label, color) = when {
        offlineOnly -> "Çevrimdışı mod" to NikoOffline
        online -> "Çevrimiçi" to NikoSuccess
        else -> "Çevrimdışı" to NikoOffline
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.15f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (offlineOnly || !online) {
                Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
            } else {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
                Spacer(Modifier.size(6.dp))
            }
            Text(label, style = MaterialTheme.typography.labelSmall, color = color)
        }
    }
}

@Composable
private fun MessageBubble(message: Message) {
    val isUser = message.sender == Sender.USER
    val bubbleColor = if (isUser) NikoViolet.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(bubbleColor)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            if (!isUser) SourceTag(message.source)
            Text(
                text = message.content,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun SourceTag(source: ResponseSource) {
    val (label, color) = when (source) {
        ResponseSource.OFFLINE -> "ÇEVRİMDIŞI" to NikoOffline
        ResponseSource.ONLINE -> "YAPAY ZEKÂ" to NikoViolet
        ResponseSource.TOOL -> "CİHAZ" to NikoAccentPink
        ResponseSource.SYSTEM -> "BİLGİ" to NikoOffline
    }
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = color,
    )
    Spacer(Modifier.height(2.dp))
}

@Composable
private fun InputBar(
    text: String,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    orbState: OrbState,
    onMicClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            modifier = Modifier.weight(1f),
            placeholder = { Text("Niko'ya yaz…") },
            maxLines = 4,
            shape = RoundedCornerShape(24.dp),
            trailingIcon = {
                if (text.isNotBlank()) {
                    IconButton(onClick = onSend) {
                        Icon(Icons.Rounded.Send, contentDescription = "Gönder", tint = NikoViolet)
                    }
                }
            },
        )
        MicButton(orbState = orbState, onClick = onMicClick)
    }
}

@Composable
private fun MicButton(orbState: OrbState, onClick: () -> Unit) {
    val listening = orbState == OrbState.LISTENING
    val speaking = orbState == OrbState.SPEAKING
    val bg = when {
        listening -> NikoAccentPink
        speaking -> NikoViolet
        else -> NikoViolet
    }
    Surface(
        shape = CircleShape,
        color = bg,
        modifier = Modifier.size(56.dp),
        onClick = onClick,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (speaking) Icons.Filled.Stop else Icons.Rounded.Mic,
                contentDescription = if (listening) "Dinlemeyi durdur" else "Konuş",
                tint = Color.White,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}
