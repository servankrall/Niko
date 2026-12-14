package com.niko.ai.intelligence.vision

import android.util.Base64
import com.niko.ai.domain.vision.VisionImage
import com.niko.ai.intelligence.providers.VisionEndpoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * One-shot (non-streaming) call to a vision-capable OpenAI-compatible endpoint (4.0 §5).
 * Builds the multimodal body with [VisionRequestBuilder] and returns the assistant text.
 * Throws on transport/HTTP/parse failure so [VisionAnalyzer] can fall back to local OCR.
 * The API key lives only in the request header (from the Keystore) and is never logged.
 */
class VisionClient(
    private val client: OkHttpClient,
    private val json: Json,
) {

    suspend fun describe(endpoint: VisionEndpoint, image: VisionImage, prompt: String): String =
        withContext(Dispatchers.IO) {
            val base64 = Base64.encodeToString(image.jpegBytes, Base64.NO_WRAP)
            val bodyJson = VisionRequestBuilder.build(endpoint.model, prompt, image.mimeType, base64)
            val request = Request.Builder()
                .url(endpoint.url)
                .apply { endpoint.authHeader?.let { header(it.first, it.second) } }
                .post(json.encodeToString(JsonObject.serializer(), bodyJson).toRequestBody(JSON_MEDIA))
                .build()

            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("Vision HTTP ${response.code}")
                }
                parseContent(text)
            }
        }

    private fun parseContent(raw: String): String {
        if (raw.isBlank()) return ""
        val root = json.parseToJsonElement(raw).jsonObject
        val choice = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject ?: return ""
        val message = choice["message"]?.jsonObject ?: return ""
        return message["content"]?.jsonPrimitive?.content?.trim().orEmpty()
    }

    companion object {
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }
}
