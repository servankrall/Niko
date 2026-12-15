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
 * The resolved details needed to call a vision-capable `/chat/completions` endpoint (4.0 §5).
 * Built from the same settings + Keystore secret as the chat provider, so no new key is needed.
 */
data class VisionEndpoint(
    val url: String,
    val authHeader: Pair<String, String>?,
    val model: String,
)

/**
 * The resolved details needed to call the Niko backend's `/v1/research` endpoint (4.0 §6). Real
 * web search needs an API key that must stay server-side, so research runs only through the Niko
 * backend — never a key bundled in the app. Null when no backend URL is configured.
 */
data class ResearchEndpoint(
    val url: String,
    val authHeader: Pair<String, String>?,
)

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

    /**
     * Resolves the Niko backend research endpoint from settings, or null when no backend URL is
     * set. Research works only via the Niko backend (that is where the search API key lives), so
     * this is independent of which chat provider is selected — the user may chat through an
     * OpenAI-compatible provider yet still point at a Niko backend for research.
     */
    fun researchEndpoint(settings: NikoSettings): ResearchEndpoint? {
        if (settings.backendBaseUrl.isBlank()) return null
        val url = settings.backendBaseUrl.trimEnd('/') + "/v1/research"
        val token = secureStore.getSecret(SecureStore.BACKEND_TOKEN)
        val auth = token?.takeIf { it.isNotBlank() }?.let { "Authorization" to "Bearer $it" }
        return ResearchEndpoint(url, auth)
    }

    /**
     * Resolves a vision-capable endpoint from the same configuration, or null when no provider /
     * key is configured. Vision uses the OpenAI-compatible multimodal chat format, so the chat
     * endpoint and model are reused (e.g. gpt-4o / gpt-4o-mini are vision-capable).
     */
    fun visionEndpoint(settings: NikoSettings): VisionEndpoint? = when (settings.providerType) {
        ProviderType.NONE -> null

        ProviderType.NIKO_BACKEND -> {
            if (settings.backendBaseUrl.isBlank()) {
                null
            } else {
                val url = settings.backendBaseUrl.trimEnd('/') + "/v1/chat/completions"
                val token = secureStore.getSecret(SecureStore.BACKEND_TOKEN)
                val auth = token?.takeIf { it.isNotBlank() }?.let { "Authorization" to "Bearer $it" }
                VisionEndpoint(url, auth, settings.openAiModel.ifBlank { "gpt-4o-mini" })
            }
        }

        ProviderType.OPENAI_COMPATIBLE -> {
            val key = secureStore.getSecret(SecureStore.API_KEY)
            if (settings.openAiBaseUrl.isBlank() || settings.openAiModel.isBlank() || key.isNullOrBlank()) {
                null
            } else {
                VisionEndpoint(
                    url = settings.openAiBaseUrl.trimEnd('/') + "/chat/completions",
                    authHeader = "Authorization" to "Bearer $key",
                    model = settings.openAiModel,
                )
            }
        }
    }
}
