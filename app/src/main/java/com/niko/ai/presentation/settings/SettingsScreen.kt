package com.niko.ai.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.niko.ai.BuildConfig
import com.niko.ai.domain.model.NikoSettings
import com.niko.ai.domain.model.Personality
import com.niko.ai.domain.model.ProviderType
import com.niko.ai.domain.model.ResponseLength
import com.niko.ai.accessibility.AccessibilityController
import com.niko.ai.intelligence.providers.ProviderPresets
import com.niko.ai.overlay.OverlayController
import com.niko.ai.presentation.common.NikoScaffold
import com.niko.ai.presentation.theme.NikoViolet
import com.niko.ai.voice.VoiceLabeler
import com.niko.ai.voice.WakeWordController

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun SettingsScreen(vm: SettingsViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val hasApiKey by vm.hasApiKey.collectAsStateWithLifecycle()
    val hasBackendToken by vm.hasBackendToken.collectAsStateWithLifecycle()
    val modelsUi by vm.models.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val micPermission = rememberPermissionState(android.Manifest.permission.RECORD_AUDIO)

    NikoScaffold(title = "Ayarlar", onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // --- Profile ---
            SectionTitle("Profil")
            EditableSetting("Asistanın adı", settings.assistantName) { v -> vm.update { it.copy(assistantName = v) } }
            EditableSetting("Senin adın", settings.userName) { v -> vm.update { it.copy(userName = v) } }

            // --- Personality & responses ---
            SectionTitle("Kişilik ve yanıtlar")
            Text("Kişilik", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Personality.entries.forEach { p ->
                RadioRow(label = personalityLabel(p), selected = settings.personality == p) {
                    vm.update { it.copy(personality = p) }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("Yanıt uzunluğu", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ResponseLength.entries.forEach { r ->
                RadioRow(label = lengthLabel(r), selected = settings.responseLength == r) {
                    vm.update { it.copy(responseLength = r) }
                }
            }

            // --- Voice ---
            SectionTitle("Ses")
            SliderRow("Konuşma hızı", settings.speechRate, 0.5f, 2.0f) { v -> vm.update { it.copy(speechRate = v) } }
            SliderRow("Ses tonu", settings.speechPitch, 0.5f, 2.0f) { v -> vm.update { it.copy(speechPitch = v) } }
            VoicePicker(current = settings.ttsVoice, loadVoices = { vm.turkishVoiceOptions() }) { v ->
                vm.update { it.copy(ttsVoice = v) }
            }
            Button(
                onClick = { vm.previewVoice(settings) },
                colors = ButtonDefaults.buttonColors(containerColor = NikoViolet),
            ) { Text("Sesi dene") }

            // --- AI provider ---
            SectionTitle("Yapay Zekâ Sağlayıcısı")
            Text(
                "Niko çevrimdışı temel komutları anahtar olmadan çalıştırır. Sohbet için bir sağlayıcı " +
                    "seç. En kolayı: \"OpenAI-uyumlu\" seç, Groq hazır ayarına dokun ve ücretsiz anahtarını " +
                    "yapıştır — sunucu kurmana gerek yok. Ücretli bir servisi yalnızca sen yapılandırırsan kullanır.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ProviderType.entries.forEach { pt ->
                RadioRow(label = providerLabel(pt), selected = settings.providerType == pt) {
                    vm.update { it.copy(providerType = pt) }
                }
            }

            when (settings.providerType) {
                ProviderType.NIKO_BACKEND -> {
                    EditableSetting("Backend adresi (https://...)", settings.backendBaseUrl) { v ->
                        vm.update { it.copy(backendBaseUrl = v) }
                    }
                    SecretField(
                        label = "Backend token (opsiyonel)",
                        saved = hasBackendToken,
                        onSave = { vm.saveBackendToken(it) },
                        onClear = { vm.clearBackendToken() },
                    )
                }
                ProviderType.OPENAI_COMPATIBLE -> {
                    Text(
                        "Hazır ayar seç, sonra yalnızca anahtarını yapıştır:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val activePreset = ProviderPresets.matching(settings.openAiBaseUrl)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProviderPresets.all.forEach { preset ->
                            val selected = activePreset?.id == preset.id
                            if (selected) {
                                Button(onClick = {
                                    vm.update { it.copy(openAiBaseUrl = preset.baseUrl, openAiModel = preset.defaultModel) }
                                }) { Text(preset.label) }
                            } else {
                                TextButton(onClick = {
                                    vm.update { it.copy(openAiBaseUrl = preset.baseUrl, openAiModel = preset.defaultModel) }
                                }) { Text(preset.label) }
                            }
                        }
                    }
                    activePreset?.let { preset ->
                        Text(
                            preset.keyHintTr,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    SecretField(
                        label = "API anahtarı",
                        saved = hasApiKey,
                        onSave = { vm.saveApiKey(it) },
                        onClear = { vm.clearApiKey() },
                    )

                    // Live model picker — fixes "model doesn't exist" when a provider renames/retires
                    // ids (e.g. Groq dropping llama-3.3). Pulls the real list with the saved key.
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { vm.fetchModels() }, enabled = !modelsUi.loading) {
                            Text(if (modelsUi.loading) "Getiriliyor…" else "Modelleri getir")
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Seçili: ${settings.openAiModel.ifBlank { "—" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    modelsUi.message?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    modelsUi.models.forEach { modelId ->
                        val selected = settings.openAiModel == modelId
                        TextButton(
                            onClick = { vm.selectModel(modelId) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                (if (selected) "✓ " else "") + modelId,
                                color = if (selected) NikoViolet else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    // Advanced: the preset fills these, but power users can still edit them.
                    EditableSetting("API adresi", settings.openAiBaseUrl) { v -> vm.update { it.copy(openAiBaseUrl = v) } }
                    EditableSetting("Model", settings.openAiModel) { v -> vm.update { it.copy(openAiModel = v) } }
                }
                ProviderType.NONE -> Unit
            }

            // --- Mode & theme ---
            SectionTitle("Mod ve görünüm")
            SwitchRow("Yalnızca çevrimdışı mod", settings.offlineOnly) { v -> vm.update { it.copy(offlineOnly = v) } }
            SwitchRow("Koyu tema", settings.forceDark) { v -> vm.update { it.copy(forceDark = v) } }
            SwitchRow("Uyandırma sözcüğü (\"Hey Niko\")", settings.wakeWordEnabled) { wanted ->
                vm.update { it.copy(wakeWordEnabled = wanted) }
                if (wanted) {
                    if (micPermission.status.isGranted) {
                        WakeWordController.start(context)
                    } else {
                        micPermission.launchPermissionRequest()
                    }
                } else {
                    WakeWordController.stop(context)
                }
            }
            // Start the service once the mic permission is granted after the user opts in.
            LaunchedEffect(micPermission.status.isGranted, settings.wakeWordEnabled) {
                if (settings.wakeWordEnabled && micPermission.status.isGranted) {
                    WakeWordController.start(context)
                }
            }
            if (settings.wakeWordEnabled && !micPermission.status.isGranted) {
                Text(
                    "Mikrofon izni gerekiyor. İzin verilince dinleme başlar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Text(
                "Varsayılan olarak AÇIK. \"Hey Niko\" dediğinde ekran kapalı/kilitliyse bile ekranı açıp " +
                    "Niko'yu öne getirir (güvenli kilitte tam açılış için yine PIN/parmak izi gerekir; Niko " +
                    "kilit ekranı üstünde sesle çalışır). Açıkken Niko arka planda mikrofonu dinler ve kalıcı " +
                    "bir bildirim gösterir; pili daha hızlı tüketir ve bazı cihazlarda internet gerektirir. " +
                    "Kapatabilirsin — bas-konuş her zaman çalışır.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (settings.wakeWordEnabled) {
                val canOverlay = runCatching {
                    android.provider.Settings.canDrawOverlays(context)
                }.getOrDefault(false)
                TextButton(onClick = {
                    runCatching {
                        context.startActivity(
                            android.content.Intent(
                                android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                android.net.Uri.parse("package:${context.packageName}"),
                            ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                }) {
                    Text(
                        if (canOverlay) "Doğrudan açılış izni: verildi ✓"
                        else "\"Hey Niko\" deyince uygulama doğrudan açılsın",
                    )
                }
                Text(
                    if (canOverlay) {
                        "\"Hey Niko\" dediğinde (telefon açıkken) Niko doğrudan öne gelir; üstte " +
                            "\"Seni dinliyorum\" bildirimi çıkmaz."
                    } else {
                        "Telefon kilidi açıkken Android, arka plandaki uygulamaların kendini öne " +
                            "getirmesini engeller; bu yüzden şu an üstte \"Seni dinliyorum\" bildirimi " +
                            "çıkıyor ve Niko'yu oradan açman gerekiyor. \"Diğer uygulamaların üzerinde " +
                            "göster\" iznini verirsen Niko doğrudan açılır. Dokun → izni aç."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // --- Hands-free calls & messages ---
            SectionTitle("Otomatik arama ve mesaj")
            val callPermission = rememberPermissionState(android.Manifest.permission.CALL_PHONE)
            val smsPermission = rememberPermissionState(android.Manifest.permission.SEND_SMS)
            val contactsPermission = rememberPermissionState(android.Manifest.permission.READ_CONTACTS)
            TextButton(onClick = { if (!callPermission.status.isGranted) callPermission.launchPermissionRequest() }) {
                Text(if (callPermission.status.isGranted) "Doğrudan arama izni: verildi ✓" else "Doğrudan arama iznini ver")
            }
            TextButton(onClick = { if (!smsPermission.status.isGranted) smsPermission.launchPermissionRequest() }) {
                Text(if (smsPermission.status.isGranted) "Doğrudan SMS izni: verildi ✓" else "Doğrudan SMS iznini ver")
            }
            TextButton(onClick = { if (!contactsPermission.status.isGranted) contactsPermission.launchPermissionRequest() }) {
                Text(if (contactsPermission.status.isGranted) "Rehber izni: verildi ✓" else "Rehber iznini ver (isimle arama/mesaj için)")
            }
            Text(
                "Bu izinleri verirsen Niko aramayı doğrudan başlatır ve SMS'i dokunmadan gönderir. " +
                    "Vermezsen güvenli şekilde arama ekranını ve mesaj taslağını açar (tek dokunuş). " +
                    "İsimle arama/mesaj için rehber izni gerekir; numara söylersen izinsiz de çalışır.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // --- Floating bubble ---
            SectionTitle("Yüzen Niko (ekranda balon)")
            val canOverlayNow = runCatching { android.provider.Settings.canDrawOverlays(context) }.getOrDefault(false)
            SwitchRow("Ekranda yüzen Niko balonu", settings.overlayEnabled) { wanted ->
                vm.update { it.copy(overlayEnabled = wanted) }
                if (wanted) {
                    if (canOverlayNow) {
                        OverlayController.start(context)
                    } else {
                        runCatching {
                            context.startActivity(
                                android.content.Intent(
                                    android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    android.net.Uri.parse("package:${context.packageName}"),
                                ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    }
                } else {
                    OverlayController.stop(context)
                }
            }
            LaunchedEffect(settings.overlayEnabled, canOverlayNow) {
                OverlayController.reconcile(context, settings.overlayEnabled)
            }
            if (settings.overlayEnabled && !canOverlayNow) {
                Text(
                    "\"Diğer uygulamaların üzerinde göster\" izni gerekiyor. İzni verince balon görünür.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Text(
                "Her zaman sağ altta küçük bir Niko balonu durur; sürükleyip istediğin yere taşıyabilirsin. " +
                    "Balona dokununca Niko açılır ve seni dinlemeye başlar; Niko dinlerken/konuşurken balon " +
                    "renk değiştirip vurgulanır. Kapatmak için bu anahtarı kapat.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // --- Whole-phone control ---
            SectionTitle("Telefonu yönet (Erişilebilirlik)")
            val a11yOn = AccessibilityController.isEnabled(context)
            TextButton(onClick = { AccessibilityController.openSettings(context) }) {
                Text(if (a11yOn) "Telefon yönetimi: açık ✓" else "Erişilebilirlik iznini aç")
            }
            Text(
                "Açınca Niko telefonu yönetebilir: \"ana ekrana dön\", \"geri git\", \"son uygulamalar\", " +
                    "\"bildirimleri aç\", \"hızlı ayarlar\", \"ekranı kilitle\", \"ekran görüntüsü al\". " +
                    "Niko ekrandaki içeriği OKUMAZ; yalnızca bu sistem düğmelerine senin yerine basar. " +
                    "Dokun → sistem Erişilebilirlik ekranında Niko'yu aç.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // --- Privacy & about ---
            SectionTitle("Gizlilik")
            Text(
                "Hafıza ve sohbet geçmişi yalnızca cihazında saklanır. API anahtarın Android Keystore ile " +
                    "şifrelenir ve kayıtlara yazılmaz. Hafızayı ve geçmişi ilgili ekranlardan silebilirsin.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            SectionTitle("Hakkında")
            Text(
                "Niko v${BuildConfig.VERSION_NAME}\nTürkçe, sesli, kişisel yapay zekâ asistanı.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Spacer(Modifier.height(10.dp))
    Text(text, style = MaterialTheme.typography.titleMedium, color = NikoViolet)
    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun EditableSetting(label: String, persisted: String, onChange: (String) -> Unit) {
    var local by remember { mutableStateOf(persisted) }
    var edited by remember { mutableStateOf(false) }
    LaunchedEffect(persisted) { if (!edited) local = persisted }
    OutlinedTextField(
        value = local,
        onValueChange = { local = it; edited = true; onChange(it) },
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SecretField(label: String, saved: Boolean, onSave: (String) -> Unit, onClear: () -> Unit) {
    var local by remember { mutableStateOf("") }
    Column {
        OutlinedTextField(
            value = local,
            onValueChange = { local = it },
            label = { Text(if (saved) "$label (kayıtlı ✓)" else label) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { if (local.isNotBlank()) { onSave(local); local = "" } }) { Text("Kaydet") }
            if (saved) TextButton(onClick = { onClear() }) { Text("Sil") }
        }
    }
}

@Composable
private fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
private fun SliderRow(label: String, value: Float, min: Float, max: Float, onCommit: (Float) -> Unit) {
    var local by remember { mutableStateOf(value) }
    LaunchedEffect(value) { local = value }
    Column {
        Row {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            Text(String.format("%.1fx", local), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(
            value = local,
            onValueChange = { local = it },
            onValueChangeFinished = { onCommit(local) },
            valueRange = min..max,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VoicePicker(
    current: String,
    loadVoices: () -> List<VoiceLabeler.LabeledVoice>,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var voices by remember { mutableStateOf<List<VoiceLabeler.LabeledVoice>>(emptyList()) }
    // Load once so the collapsed field can show a friendly label for the saved voice.
    LaunchedEffect(Unit) { voices = loadVoices() }

    val displayed = when {
        current.isBlank() -> "Sistem varsayılanı"
        else -> voices.firstOrNull { it.name == current }?.label ?: "Seçili ses"
    }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = {
            expanded = it
            if (it) voices = loadVoices()
        },
    ) {
        OutlinedTextField(
            value = displayed,
            onValueChange = {},
            readOnly = true,
            label = { Text("Ses") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Sistem varsayılanı") }, onClick = { onSelect(""); expanded = false })
            voices.forEach { v ->
                DropdownMenuItem(text = { Text(v.label) }, onClick = { onSelect(v.name); expanded = false })
            }
            if (voices.isEmpty()) {
                DropdownMenuItem(
                    text = { Text("Türkçe ses bulunamadı", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    onClick = { expanded = false },
                )
            }
        }
    }
}

private fun personalityLabel(p: Personality): String = when (p) {
    Personality.WITTY -> "Esprili"
    Personality.PROFESSIONAL -> "Profesyonel"
    Personality.WARM -> "Sıcak"
}

private fun lengthLabel(r: ResponseLength): String = when (r) {
    ResponseLength.SHORT -> "Kısa"
    ResponseLength.MEDIUM -> "Orta"
    ResponseLength.LONG -> "Uzun"
}

private fun providerLabel(pt: ProviderType): String = when (pt) {
    ProviderType.NONE -> "Yok (yalnızca çevrimdışı)"
    ProviderType.OPENAI_COMPATIBLE -> "OpenAI-uyumlu (kendi anahtarın · kolay)"
    ProviderType.NIKO_BACKEND -> "Niko Backend (kendi sunucun · ileri düzey)"
}
