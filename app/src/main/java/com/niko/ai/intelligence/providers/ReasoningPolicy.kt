package com.niko.ai.intelligence.providers

/**
 * Decides how to handle "reasoning" models — ones that spend tokens on hidden chain-of-thought
 * before answering (e.g. Groq's `gpt-oss-20b` / `gpt-oss-120b`). With a normal token budget they
 * can burn it all on reasoning and return an empty or truncated answer, which looks like Niko
 * "can't form a sentence". Pure and unit-tested.
 *
 * Two levers, applied only to models that actually support them (so ordinary models are unaffected
 * and strict providers like OpenAI never see an unknown field):
 *  - [effortFor]: the `reasoning_effort` request value ("low") that tells the model to think less.
 *  - [tokenHeadroom]: extra max_tokens to add so the real answer still fits after some reasoning.
 */
object ReasoningPolicy {

    /** Extra tokens granted to reasoning models on top of the answer-length budget. */
    const val TOKEN_HEADROOM = 1024

    fun isReasoningModel(model: String): Boolean {
        val m = model.lowercase()
        return m.contains("gpt-oss")
    }

    /** `reasoning_effort` for this model, or null if it does not take one. */
    fun effortFor(model: String): String? = if (isReasoningModel(model)) "low" else null

    /** Max-token budget adjusted for reasoning overhead. */
    fun adjustedMaxTokens(model: String, baseMaxTokens: Int): Int =
        if (isReasoningModel(model)) baseMaxTokens + TOKEN_HEADROOM else baseMaxTokens
}
