package com.niko.ai.domain.research

/**
 * Smart Research Mode (4.0 §6). All types here are free of Android imports so the research
 * request/response logic stays pure and unit-testable.
 *
 * The honesty rule for this whole feature: **never fabricate sources or search results.** A
 * [ResearchSource] always comes from a real search API (held server-side in the Niko backend),
 * and any [ResearchResult.Success.summary] is either the search provider's own answer or an AI
 * summary grounded strictly on these sources — never invented.
 */
data class ResearchSource(
    val title: String,
    val url: String,
    val snippet: String,
)

/** Why research could not produce real sources — each maps to an honest, actionable message. */
enum class ResearchUnavailable {
    /** Device is offline, or Niko is in offline-only mode. */
    OFFLINE,

    /** No Niko backend URL is configured, so there is no server to run the real search. */
    BACKEND_NOT_SET,

    /** The backend is reachable but research/search is not configured there (HTTP 503). */
    NOT_CONFIGURED,

    /** The search ran but returned no results. */
    NO_RESULTS,

    /** Transport, HTTP or parse failure. */
    ERROR,
}

sealed interface ResearchResult {
    /**
     * Real search results. [summary] is optional and, when present, is either the search
     * provider's own answer ([summaryFromProvider] = true) or Niko's AI summary grounded only on
     * [sources] ([summaryFromProvider] = false). [sources] is the primary, always-real output.
     */
    data class Success(
        val query: String,
        val sources: List<ResearchSource>,
        val summary: String? = null,
        val summaryFromProvider: Boolean = false,
    ) : ResearchResult

    data class Unavailable(
        val reason: ResearchUnavailable,
        val detail: String? = null,
    ) : ResearchResult
}
