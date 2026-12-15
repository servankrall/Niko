package com.niko.ai.intelligence.research

import com.niko.ai.core.ConnectivityObserver
import com.niko.ai.core.NetworkStatus
import com.niko.ai.domain.ai.AiChatRequest
import com.niko.ai.domain.ai.AiStreamEvent
import com.niko.ai.domain.ai.ChatMessage
import com.niko.ai.domain.ai.Role
import com.niko.ai.domain.research.ResearchResult
import com.niko.ai.domain.research.ResearchUnavailable
import com.niko.ai.domain.repository.SettingsRepository
import com.niko.ai.intelligence.providers.ProviderFactory
import com.niko.ai.intelligence.providers.ProviderResolution

/**
 * App-facing entry point for Smart Research Mode (4.0 §6). It performs a **real** web search via
 * the Niko backend and returns real sources; it never fabricates results. An optional AI summary
 * is grounded strictly on those sources (via the configured chat provider), or falls back to the
 * search provider's own answer, or is omitted entirely — the sources remain the primary output.
 */
class ResearchUseCase(
    private val settingsRepository: SettingsRepository,
    private val connectivity: ConnectivityObserver,
    private val providerFactory: ProviderFactory,
    private val researchClient: ResearchClient,
) {

    suspend fun research(query: String): ResearchResult {
        val q = query.trim()
        if (q.isBlank()) return ResearchResult.Unavailable(ResearchUnavailable.ERROR, "Boş sorgu.")

        val settings = settingsRepository.current()
        if (settings.offlineOnly || connectivity.currentStatus() != NetworkStatus.AVAILABLE) {
            return ResearchResult.Unavailable(ResearchUnavailable.OFFLINE)
        }

        val endpoint = providerFactory.researchEndpoint(settings)
            ?: return ResearchResult.Unavailable(ResearchUnavailable.BACKEND_NOT_SET)

        val outcome = runCatching {
            researchClient.search(endpoint, q, ResearchRequestBuilder.DEFAULT_MAX_RESULTS)
        }.getOrElse { return ResearchResult.Unavailable(ResearchUnavailable.ERROR, it.message) }

        return when (outcome) {
            ResearchClient.Outcome.NotConfigured ->
                ResearchResult.Unavailable(ResearchUnavailable.NOT_CONFIGURED)

            is ResearchClient.Outcome.HttpError ->
                ResearchResult.Unavailable(ResearchUnavailable.ERROR, "HTTP ${outcome.code}")

            is ResearchClient.Outcome.Ok -> {
                val parsed = runCatching { ResearchResponseParser.parse(outcome.body) }
                    .getOrElse { return ResearchResult.Unavailable(ResearchUnavailable.ERROR) }
                if (parsed.sources.isEmpty()) {
                    return ResearchResult.Unavailable(ResearchUnavailable.NO_RESULTS)
                }
                val (summary, fromProvider) = buildSummary(settings, q, parsed)
                ResearchResult.Success(
                    query = q,
                    sources = parsed.sources,
                    summary = summary,
                    summaryFromProvider = fromProvider,
                )
            }
        }
    }

    /**
     * Prefers Niko's own grounded synthesis (via the chat provider) so a citation-style summary
     * works with any search provider; otherwise uses the search provider's own answer; otherwise
     * returns null (sources only). Never invents a summary.
     */
    private suspend fun buildSummary(
        settings: com.niko.ai.domain.model.NikoSettings,
        query: String,
        parsed: ResearchResponseParser.Parsed,
    ): Pair<String?, Boolean> {
        val resolution = providerFactory.resolve(settings)
        if (resolution is ProviderResolution.Ready) {
            val synthesized = runCatching {
                collectFinal(
                    provider = resolution.provider,
                    system = ResearchSynthesisPromptBuilder.systemInstruction(),
                    user = ResearchSynthesisPromptBuilder.userPrompt(query, parsed.sources),
                    model = settings.openAiModel,
                )
            }.getOrNull()
            if (!synthesized.isNullOrBlank()) return synthesized.trim() to false
        }
        // Fall back to the search provider's own answer (e.g. Tavily), if any.
        parsed.providerAnswer?.let { return it to true }
        return null to false
    }

    /** Collects a streaming chat into its final text, or null on failure. */
    private suspend fun collectFinal(
        provider: com.niko.ai.domain.ai.AIProvider,
        system: String,
        user: String,
        model: String,
    ): String? {
        val request = AiChatRequest(
            messages = listOf(
                ChatMessage(Role.SYSTEM, system),
                ChatMessage(Role.USER, user),
            ),
            model = model,
            temperature = 0.2f, // factual grounding
            maxTokens = 700,
            stream = true,
        )
        var finalText: String? = null
        provider.streamChat(request).collect { event ->
            when (event) {
                is AiStreamEvent.Completed -> finalText = event.fullText
                is AiStreamEvent.Failed -> finalText = null
                is AiStreamEvent.Token -> Unit
            }
        }
        return finalText
    }
}
