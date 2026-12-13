package com.niko.ai.intelligence.providers

import com.niko.ai.domain.ai.AIProvider
import com.niko.ai.domain.ai.AiChatRequest
import com.niko.ai.domain.ai.AiStreamEvent
import com.niko.ai.intelligence.net.SseChatClient
import kotlinx.coroutines.flow.Flow

/**
 * Adapter for any OpenAI-compatible /chat/completions endpoint — used both for the Niko
 * backend and for a user-supplied OpenAI-compatible provider (Part 4, provider independence).
 */
class OpenAiStyleProvider(
    override val id: String,
    override val displayName: String,
    private val endpointUrl: String,
    private val authHeader: Pair<String, String>?,
    private val model: String,
    private val sse: SseChatClient,
) : AIProvider {

    override fun isConfigured(): Boolean = endpointUrl.isNotBlank() && model.isNotBlank()

    override fun streamChat(request: AiChatRequest): Flow<AiStreamEvent> =
        sse.stream(endpointUrl, authHeader, request.copy(model = model))
}
