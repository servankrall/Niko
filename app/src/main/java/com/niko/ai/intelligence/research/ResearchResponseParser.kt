package com.niko.ai.intelligence.research

import com.niko.ai.domain.research.ResearchSource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Parses the Niko backend's `/v1/research` JSON into real sources. Pure and unit-tested.
 *
 * Honesty guarantees: an entry is kept **only** if it carries a non-blank URL (a result we
 * cannot link to is not shown), and nothing is invented — missing fields become empty strings.
 * The optional provider [answer] is passed through verbatim (never synthesized here).
 */
object ResearchResponseParser {

    data class Parsed(
        val query: String,
        val provider: String?,
        val sources: List<ResearchSource>,
        val providerAnswer: String?,
    )

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(raw: String): Parsed {
        if (raw.isBlank()) return Parsed("", null, emptyList(), null)
        val root = json.parseToJsonElement(raw).jsonObject

        val query = root["query"]?.jsonPrimitive?.contentOrNullSafe()?.trim().orEmpty()
        val provider = root["provider"]?.jsonPrimitive?.contentOrNullSafe()?.trim()?.ifBlank { null }
        val answer = root["answer"]?.jsonPrimitive?.contentOrNullSafe()?.trim()?.ifBlank { null }

        val results: JsonArray = root["results"]?.jsonArray ?: JsonArray(emptyList())
        val sources = results.mapNotNull { element ->
            val obj = runCatching { element.jsonObject }.getOrNull() ?: return@mapNotNull null
            val url = obj["url"]?.jsonPrimitive?.contentOrNullSafe()?.trim().orEmpty()
            if (url.isBlank()) return@mapNotNull null // no real link → not a source we will show
            ResearchSource(
                title = obj["title"]?.jsonPrimitive?.contentOrNullSafe()?.trim().orEmpty(),
                url = url,
                snippet = obj["snippet"]?.jsonPrimitive?.contentOrNullSafe()?.trim().orEmpty(),
            )
        }
        return Parsed(query, provider, sources, answer)
    }

    /** Returns the primitive's content, or null for a JSON null, without throwing. */
    private fun kotlinx.serialization.json.JsonPrimitive.contentOrNullSafe(): String? =
        if (this is kotlinx.serialization.json.JsonNull) null else content
}
