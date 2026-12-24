package com.niko.ai.intelligence.providers

/**
 * One-tap presets for the OpenAI-compatible provider (5.0). They let the user pick a well-known
 * provider instead of hand-typing its base URL and a model string — the hard part of setup.
 *
 * Pure data, and deliberately NO secrets: a preset only fills the non-secret base URL and a
 * starting model. The user still pastes their OWN API key, which is stored encrypted in the
 * Android Keystore — never bundled here or in the APK. Model ids change over time at each
 * provider, so [defaultModel] is only a sensible starting point the user can edit.
 */
data class ProviderPreset(
    val id: String,
    val label: String,
    val baseUrl: String,
    val defaultModel: String,
    val keyHintTr: String,
)

object ProviderPresets {

    val GROQ = ProviderPreset(
        id = "groq",
        label = "Groq",
        baseUrl = "https://api.groq.com/openai/v1",
        defaultModel = "openai/gpt-oss-20b",
        keyHintTr = "Ücretsiz başlangıç için iyi. Anahtarı console.groq.com/keys adresinden al. " +
            "Model hatası alırsan \"Modelleri getir\"e dokun ve listeden seç.",
    )

    val OPENROUTER = ProviderPreset(
        id = "openrouter",
        label = "OpenRouter",
        baseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "openai/gpt-4o-mini",
        keyHintTr = "Birçok modeli tek anahtarla toplar. Anahtarı openrouter.ai/keys adresinden al.",
    )

    val OPENAI = ProviderPreset(
        id = "openai",
        label = "OpenAI",
        baseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        keyHintTr = "Anahtarı platform.openai.com/api-keys adresinden al.",
    )

    /** Shown in the settings UI, in order. */
    val all = listOf(GROQ, OPENROUTER, OPENAI)

    /** The preset whose base URL matches [baseUrl] (ignoring a trailing slash), or null. */
    fun matching(baseUrl: String): ProviderPreset? {
        val norm = baseUrl.trim().trimEnd('/')
        return all.firstOrNull { it.baseUrl.trimEnd('/') == norm }
    }
}
