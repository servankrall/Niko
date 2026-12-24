package com.niko.ai.intelligence.providers

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Parses an OpenAI-compatible `GET /models` response into a clean list of model ids. Groq, OpenAI
 * and OpenRouter all return `{"data":[{"id":"..."}, ...]}`. Pure and unit-tested (uses
 * kotlinx.serialization, never org.json, so it runs in plain JVM tests).
 *
 * This is how the app stays correct when a provider renames or retires models (e.g. Groq dropping
 * `llama-3.3-70b-versatile`): instead of trusting a hardcoded id, the user can pull the real,
 * currently-available list and pick one. Returns an empty list for anything it cannot read, so the
 * caller shows an honest "no models" state rather than a crash or an invented id.
 */
object ModelListParser {

    fun parse(body: String): List<String> {
        if (body.isBlank()) return emptyList()
        val root = runCatching { Json.parseToJsonElement(body) }.getOrNull() ?: return emptyList()
        val data = (root as? JsonObject)?.get("data") as? JsonArray ?: return emptyList()
        return data.mapNotNull { element ->
            val id = (element as? JsonObject)?.get("id") as? JsonPrimitive
            id?.takeIf { it.isString }?.content?.trim()?.takeIf { it.isNotBlank() }
        }.distinct().sorted()
    }
}
