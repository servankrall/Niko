package com.niko.ai.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niko.ai.di.AppContainer
import com.niko.ai.domain.model.NikoSettings
import com.niko.ai.intelligence.providers.ModelCatalogClient
import com.niko.ai.security.SecureStore
import com.niko.ai.voice.VoiceLabeler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    private val secure = container.secureStore

    val settings: StateFlow<NikoSettings> =
        container.settingsRepository.settings
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), NikoSettings())

    private val _hasApiKey = MutableStateFlow(secure.hasSecret(SecureStore.API_KEY))
    val hasApiKey: StateFlow<Boolean> = _hasApiKey.asStateFlow()

    private val _hasBackendToken = MutableStateFlow(secure.hasSecret(SecureStore.BACKEND_TOKEN))
    val hasBackendToken: StateFlow<Boolean> = _hasBackendToken.asStateFlow()

    /** State of the "fetch the provider's real model list" action. */
    data class ModelsUi(
        val loading: Boolean = false,
        val models: List<String> = emptyList(),
        val message: String? = null,
    )

    private val _models = MutableStateFlow(ModelsUi())
    val models: StateFlow<ModelsUi> = _models.asStateFlow()

    /**
     * Pulls the live model list from the configured OpenAI-compatible provider using the saved key,
     * so the user can pick a model that actually exists (providers rename/retire ids over time).
     * Honest states: needs a key, HTTP error (e.g. 401 bad key), or none returned.
     */
    fun fetchModels() {
        val baseUrl = settings.value.openAiBaseUrl
        val key = secure.getSecret(SecureStore.API_KEY)
        if (baseUrl.isBlank()) {
            _models.value = ModelsUi(message = "Önce bir API adresi seç (örn. Groq hazır ayarı).")
            return
        }
        if (key.isNullOrBlank()) {
            _models.value = ModelsUi(message = "Önce API anahtarını kaydet, sonra modelleri getir.")
            return
        }
        _models.value = ModelsUi(loading = true)
        viewModelScope.launch {
            _models.value = when (val outcome = container.modelCatalogClient.list(baseUrl, key)) {
                is ModelCatalogClient.Outcome.Ok ->
                    if (outcome.models.isEmpty()) {
                        ModelsUi(message = "Sağlayıcı model döndürmedi.")
                    } else {
                        ModelsUi(models = outcome.models)
                    }
                is ModelCatalogClient.Outcome.HttpError ->
                    ModelsUi(
                        message = when (outcome.code) {
                            401, 403 -> "Anahtar reddedildi (${outcome.code}). Anahtarı kontrol et."
                            else -> "Modeller alınamadı (HTTP ${outcome.code})."
                        },
                    )
                is ModelCatalogClient.Outcome.Error ->
                    ModelsUi(message = "Bağlanılamadı: ${outcome.message ?: "bilinmeyen hata"}")
            }
        }
    }

    fun selectModel(model: String) {
        update { it.copy(openAiModel = model) }
    }

    fun update(transform: (NikoSettings) -> NikoSettings) {
        viewModelScope.launch { container.settingsRepository.update(transform) }
    }

    fun saveApiKey(key: String) {
        secure.putSecret(SecureStore.API_KEY, key.trim())
        _hasApiKey.value = secure.hasSecret(SecureStore.API_KEY)
    }

    fun clearApiKey() {
        secure.clear(SecureStore.API_KEY)
        _hasApiKey.value = false
    }

    fun saveBackendToken(token: String) {
        secure.putSecret(SecureStore.BACKEND_TOKEN, token.trim())
        _hasBackendToken.value = secure.hasSecret(SecureStore.BACKEND_TOKEN)
    }

    fun clearBackendToken() {
        secure.clear(SecureStore.BACKEND_TOKEN)
        _hasBackendToken.value = false
    }

    fun turkishVoiceOptions(): List<VoiceLabeler.LabeledVoice> =
        VoiceLabeler.labelAll(container.tts.turkishVoiceInfos())

    /** Applies the current voice/rate/pitch immediately, then speaks a sample (4.0 §9 preview). */
    fun previewVoice(current: NikoSettings) {
        container.tts.setRate(current.speechRate)
        container.tts.setPitch(current.speechPitch)
        if (current.ttsVoice.isNotBlank()) container.tts.setVoice(current.ttsVoice)
        container.tts.speak("Merhaba, ben Niko. Sesimi böyle duyuyorsun.")
    }
}
