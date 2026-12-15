package com.niko.ai.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niko.ai.di.AppContainer
import com.niko.ai.domain.model.NikoSettings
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
