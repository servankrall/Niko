package com.niko.ai.intelligence.vision

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Builds the request body for a vision-capable, OpenAI-compatible `/chat/completions` call
 * (4.0 §5). The image is inlined as a base64 `data:` URL in an `image_url` content part.
 * Pure (no I/O, no Android) so it is fully unit-tested.
 */
object VisionRequestBuilder {

    const val DEFAULT_PROMPT =
        "Bu görseli Türkçe olarak kısaca betimle. Görselde metin varsa aynen ve eksiksiz aktar. " +
            "Emin olmadığın şeyleri uydurma."

    fun dataUrl(mimeType: String, base64: String): String = "data:$mimeType;base64,$base64"

    fun build(
        model: String,
        prompt: String,
        mimeType: String,
        base64: String,
        maxTokens: Int = 700,
    ): JsonObject = buildJsonObject {
        put("model", model)
        put("max_tokens", maxTokens)
        put("stream", false)
        putJsonArray("messages") {
            addJsonObject {
                put("role", "user")
                putJsonArray("content") {
                    addJsonObject {
                        put("type", "text")
                        put("text", prompt.ifBlank { DEFAULT_PROMPT })
                    }
                    addJsonObject {
                        put("type", "image_url")
                        putJsonObject("image_url") {
                            put("url", dataUrl(mimeType, base64))
                        }
                    }
                }
            }
        }
    }
}
