package com.niko.ai.intelligence.providers

import com.niko.ai.domain.ai.AIProvider
import com.niko.ai.domain.model.NikoSettings
import com.niko.ai.domain.model.ProviderType
import com.niko.ai.intelligence.net.SseChatClient
import com.niko.ai.security.SecureStore

/** Why a provider could not be built — used to give the user an honest, actionable message. */
enum class ProviderUnavailable { NONE_SELECTED, BACKEND_URL_MISSING, API_KEY_MISSING }

sealed interface ProviderResolution {
    data class Ready(val provider: AIProvider) : ProviderResolution
    data class Unavailable(val reason: ProviderUnavailable) : ProviderResolution
}

/**
 * Builds the configured [AIProvider] from settings + the securely stored key. Secrets are read
 * from the Keystore-backed store and never logged or embedded in the APK (Part 13 & 15).
 */
class ProviderFactory(
    private val secureStore: SecureStore,
    private val sse: SseChatClient,
) {

    fun resolve(settings: NikoSettings): ProviderResolution = when (settings.providerType) {
        ProviderType.NONE -> ProviderResolution.Unavailable(ProviderUnavailable.NONE_SELECTED)

        ProviderType.NIKO_BACKEND -> {
            if (settings.backendBaseUrl.isBlank()) {
                ProviderResolution.Unavailable(ProviderUnavailable.BACKEND_URL_MISSING)
            } else {
                val url = settings.backendBaseUrl.trimEnd('/') + "/v1/chat/completions"
                val token = secureStore.getSecret(SecureStore.BACKEND_TOKEN)
                val auth = token?.takeIf { it.isNotBlank() }?.let { "Authorization" to "Bearer $it" }
                ProviderResolution.Ready(
                    OpenAiStyleProvider(
                        id = "niko_backend",
                        displayName = "Niko Backend",
                        endpointUrl = url,
                        authHeader = auth,
                        model = settings.openAiModel.ifBlank { "gpt-4o-mini" },
                        sse = sse,
                    ),
                )
            }
        }

        ProviderType.OPENAI_COMPATIBLE -> {
            val key = secureStore.getSecret(SecureStore.API_KEY)
            when {
                settings.openAiBaseUrl.isBlank() || settings.openAiModel.isBlank() ->
                    ProviderResolution.Unavailable(ProviderUnavailable.NONE_SELECTED)
                key.isNullOrBlank() ->
                    ProviderResolution.Unavailable(ProviderUnavailable.API_KEY_MISSING)
                else -> {
                    val url = settings.openAiBaseUrl.trimEnd('/') + "/chat/completions"
                    ProviderResolution.Ready(
                        OpenAiStyleProvider(
                            id = "openai_compatible",
                            displayName = "OpenAI-uyumlu sağlayıcı",
                            endpointUrl = url,
                            authHeader = "Authorization" to "Bearer $key",
                            model = settings.openAiModel,
                            sse = sse,
                        ),
                    )
                }
            }
        }
    }
}
