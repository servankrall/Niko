package com.niko.ai.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.niko.ai.domain.model.NikoSettings
import com.niko.ai.domain.model.Personality
import com.niko.ai.domain.model.ProviderType
import com.niko.ai.domain.model.ResponseLength
import com.niko.ai.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "niko_settings")

class SettingsRepositoryImpl(context: Context) : SettingsRepository {

    private val store = context.applicationContext.dataStore

    override val settings: Flow<NikoSettings> = store.data.map { it.toSettings() }

    override suspend fun current(): NikoSettings = settings.first()

    override suspend fun update(transform: (NikoSettings) -> NikoSettings) {
        store.edit { prefs ->
            val next = transform(prefs.toSettings())
            prefs[K.assistantName] = next.assistantName
            prefs[K.userName] = next.userName
            prefs[K.speechRate] = next.speechRate
            prefs[K.speechPitch] = next.speechPitch
            prefs[K.ttsVoice] = next.ttsVoice
            prefs[K.responseLength] = next.responseLength.name
            prefs[K.personality] = next.personality.name
            prefs[K.forceDark] = next.forceDark
            prefs[K.wakeWord] = next.wakeWordEnabled
            prefs[K.overlay] = next.overlayEnabled
            prefs[K.offlineOnly] = next.offlineOnly
            prefs[K.providerType] = next.providerType.name
            prefs[K.backendBaseUrl] = next.backendBaseUrl
            prefs[K.openAiBaseUrl] = next.openAiBaseUrl
            prefs[K.openAiModel] = next.openAiModel
            prefs[K.onboardingDone] = next.onboardingDone
        }
    }

    private fun Preferences.toSettings(): NikoSettings {
        val defaults = NikoSettings()
        return NikoSettings(
            assistantName = this[K.assistantName] ?: defaults.assistantName,
            userName = this[K.userName] ?: defaults.userName,
            speechRate = this[K.speechRate] ?: defaults.speechRate,
            speechPitch = this[K.speechPitch] ?: defaults.speechPitch,
            ttsVoice = this[K.ttsVoice] ?: defaults.ttsVoice,
            responseLength = this[K.responseLength]?.let { runCatching { ResponseLength.valueOf(it) }.getOrNull() }
                ?: defaults.responseLength,
            personality = this[K.personality]?.let { runCatching { Personality.valueOf(it) }.getOrNull() }
                ?: defaults.personality,
            forceDark = this[K.forceDark] ?: defaults.forceDark,
            wakeWordEnabled = this[K.wakeWord] ?: defaults.wakeWordEnabled,
            overlayEnabled = this[K.overlay] ?: defaults.overlayEnabled,
            offlineOnly = this[K.offlineOnly] ?: defaults.offlineOnly,
            providerType = this[K.providerType]?.let { runCatching { ProviderType.valueOf(it) }.getOrNull() }
                ?: defaults.providerType,
            backendBaseUrl = this[K.backendBaseUrl] ?: defaults.backendBaseUrl,
            openAiBaseUrl = this[K.openAiBaseUrl] ?: defaults.openAiBaseUrl,
            openAiModel = this[K.openAiModel] ?: defaults.openAiModel,
            onboardingDone = this[K.onboardingDone] ?: defaults.onboardingDone,
        )
    }

    private object K {
        val assistantName = stringPreferencesKey("assistant_name")
        val userName = stringPreferencesKey("user_name")
        val speechRate = floatPreferencesKey("speech_rate")
        val speechPitch = floatPreferencesKey("speech_pitch")
        val ttsVoice = stringPreferencesKey("tts_voice")
        val responseLength = stringPreferencesKey("response_length")
        val personality = stringPreferencesKey("personality")
        val forceDark = booleanPreferencesKey("force_dark")
        val wakeWord = booleanPreferencesKey("wake_word")
        val overlay = booleanPreferencesKey("overlay_enabled")
        val offlineOnly = booleanPreferencesKey("offline_only")
        val providerType = stringPreferencesKey("provider_type")
        val backendBaseUrl = stringPreferencesKey("backend_base_url")
        val openAiBaseUrl = stringPreferencesKey("openai_base_url")
        val openAiModel = stringPreferencesKey("openai_model")
        val onboardingDone = booleanPreferencesKey("onboarding_done")
    }
}
