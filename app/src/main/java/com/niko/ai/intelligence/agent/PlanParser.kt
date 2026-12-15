package com.niko.ai.intelligence.agent

import com.niko.ai.domain.agent.PlanStep
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/**
 * Parses the model's plan JSON into [PlanStep]s (5.0 §1). Pure and unit-tested — uses
 * kotlinx.serialization (JVM), never android.util.Json, so it works under unit tests.
 *
 * Expected shape (extra keys ignored):
 * {"steps":[{"tool":"read_time","args":{"k":"v"},"rationale":"..."}]}
 *
 * The parser is tolerant of a model that wraps the JSON in prose or ``` fences: it extracts the
 * outermost {...} block first. It never throws — malformed input yields [Result.Error].
 */
object PlanParser {

    sealed interface Result {
        data class Parsed(val steps: List<PlanStep>) : Result
        data class Error(val message: String) : Result
    }

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(raw: String): Result {
        val block = extractJsonObject(raw) ?: return Result.Error("Yanıt JSON içermiyor.")
        return runCatching {
            val root = json.parseToJsonElement(block).jsonObject
            val stepsEl = root["steps"]
                ?: return Result.Error("Plan 'steps' alanı içermiyor.")
            val arr = (stepsEl as? JsonArray) ?: return Result.Error("'steps' bir liste değil.")
            val steps = arr.mapNotNull { element ->
                val obj = element as? JsonObject ?: return@mapNotNull null
                val tool = (obj["tool"] as? JsonPrimitive)?.content?.trim().orEmpty()
                if (tool.isEmpty()) return@mapNotNull null
                val args = (obj["args"] as? JsonObject).orEmptyArgs()
                val rationale = (obj["rationale"] as? JsonPrimitive)?.content?.trim().orEmpty()
                PlanStep(tool = tool, args = args, rationale = rationale)
            }
            Result.Parsed(steps)
        }.getOrElse { Result.Error("Plan JSON ayrıştırılamadı.") }
    }

    /** Coerces every arg value to a trimmed string (numbers/booleans become their text form). */
    private fun JsonObject?.orEmptyArgs(): Map<String, String> {
        if (this == null) return emptyMap()
        return entries.mapNotNull { (k, v) ->
            val prim = v as? JsonPrimitive ?: return@mapNotNull null
            k to prim.content.trim()
        }.toMap()
    }

    /** Returns the outermost {...} substring, so leading/trailing prose or fences are ignored. */
    private fun extractJsonObject(raw: String): String? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return raw.substring(start, end + 1)
    }
}
