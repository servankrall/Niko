package com.niko.ai.intelligence.providers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Fetches the list of models an OpenAI-compatible provider actually offers, via `GET {base}/models`
 * with the user's own key. Thin networking only; the JSON is parsed by the pure [ModelListParser].
 * The key is read from the Keystore by the caller and sent only in the request header, never logged.
 */
class ModelCatalogClient(private val client: OkHttpClient) {

    sealed interface Outcome {
        data class Ok(val models: List<String>) : Outcome
        data class HttpError(val code: Int) : Outcome
        data class Error(val message: String?) : Outcome
    }

    suspend fun list(baseUrl: String, apiKey: String): Outcome = withContext(Dispatchers.IO) {
        val url = baseUrl.trim().trimEnd('/') + "/models"
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${apiKey.trim()}")
            .get()
            .build()
        runCatching {
            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    Outcome.Ok(ModelListParser.parse(text))
                } else {
                    Outcome.HttpError(response.code)
                }
            }
        }.getOrElse { Outcome.Error(it.message) }
    }
}
