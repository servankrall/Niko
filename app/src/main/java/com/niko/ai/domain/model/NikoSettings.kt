package com.niko.ai.domain.model

enum class ProviderType { NONE, NIKO_BACKEND, OPENAI_COMPATIBLE }

enum class ResponseLength { SHORT, MEDIUM, LONG }

enum class Personality { WITTY, PROFESSIONAL, WARM }

/**
 * All user-configurable settings except secrets. The API key never lives here — it is
 * stored encrypted via [com.niko.ai.security.SecureStore] (Android Keystore).
 */
data class NikoSettings(
    val assistantName: String = "Niko",
    val userName: String = "",
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 1.0f,
    val ttsVoice: String = "",
    val responseLength: ResponseLength = ResponseLength.MEDIUM,
    val personality: Personality = Personality.WITTY,
    val forceDark: Boolean = true,
    val wakeWordEnabled: Boolean = true,
    val overlayEnabled: Boolean = false,
    val offlineOnly: Boolean = false,
    val providerType: ProviderType = ProviderType.NONE,
    val backendBaseUrl: String = "",
    val openAiBaseUrl: String = "https://api.openai.com/v1",
    val openAiModel: String = "gpt-4o-mini",
    val onboardingDone: Boolean = false,
) {
    /** True when a provider is selected and its non-secret config looks usable. */
    val providerSelected: Boolean
        get() = when (providerType) {
            ProviderType.NONE -> false
            ProviderType.NIKO_BACKEND -> backendBaseUrl.isNotBlank()
            ProviderType.OPENAI_COMPATIBLE -> openAiBaseUrl.isNotBlank() && openAiModel.isNotBlank()
        }
}
