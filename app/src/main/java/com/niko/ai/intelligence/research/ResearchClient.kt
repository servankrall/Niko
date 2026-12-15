package com.niko.ai.intelligence.research

import com.niko.ai.intelligence.providers.ResearchEndpoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * One-shot (non-streaming) call to the Niko backend's `/v1/research` endpoint (4.0 §6). Returns
 * the raw JSON body for [ResearchResponseParser], or a typed non-success outcome so the use case
 * can give an honest message. The optional app token lives only in the request header (from the
 * Keystore) and is never logged.
 */
class ResearchClient(
    private val client: OkHttpClient,
    private val json: Json,
) {

    sealed interface Outcome {
        data class Ok(val body: String) : Outcome

        /** HTTP 503 — the backend is up but real search is not configured there. */
        data object NotConfigured : Outcome

        data class HttpError(val code: Int) : Outcome
    }

    suspend fun search(endpoint: ResearchEndpoint, query: String, maxResults: Int): Outcome =
        withContext(Dispatchers.IO) {
            val bodyJson = ResearchRequestBuilder.build(query, maxResults)
            val request = Request.Builder()
                .url(endpoint.url)
                .apply { endpoint.authHeader?.let { header(it.first, it.second) } }
                .post(json.encodeToString(JsonObject.serializer(), bodyJson).toRequestBody(JSON_MEDIA))
                .build()

            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                when {
                    response.isSuccessful -> Outcome.Ok(text)
                    response.code == 503 -> Outcome.NotConfigured
                    else -> Outcome.HttpError(response.code)
                }
            }
        }

    companion object {
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }
}
