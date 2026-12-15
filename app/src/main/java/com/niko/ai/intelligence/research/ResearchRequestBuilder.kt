package com.niko.ai.intelligence.research

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Builds the JSON body for the Niko backend's `POST /v1/research` endpoint (4.0 §6). Pure and
 * unit-tested; no secrets or Android types here.
 */
object ResearchRequestBuilder {

    const val DEFAULT_MAX_RESULTS = 5

    fun build(query: String, maxResults: Int = DEFAULT_MAX_RESULTS): JsonObject = buildJsonObject {
        put("query", query.trim())
        put("max_results", maxResults.coerceIn(1, 10))
    }
}
