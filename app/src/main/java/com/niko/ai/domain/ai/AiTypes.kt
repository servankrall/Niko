package com.niko.ai.domain.ai

import kotlinx.coroutines.flow.Flow

enum class Role { SYSTEM, USER, ASSISTANT }

data class ChatMessage(val role: Role, val content: String)

data class AiChatRequest(
    val messages: List<ChatMessage>,
    val model: String,
    val temperature: Float = 0.7f,
    val maxTokens: Int = 1024,
    val stream: Boolean = true,
    /**
     * For reasoning models (e.g. Groq's gpt-oss): "low" keeps most of the token budget for the
     * actual answer instead of hidden chain-of-thought. Null for models that don't support it, and
     * then omitted from the request entirely.
     */
    val reasoningEffort: String? = null,
)

data class Usage(
    val promptTokens: Int = 0,
    val completionTokens: Int = 0,
    val totalTokens: Int = 0,
)

/** Streaming events emitted by an [AIProvider]. */
sealed interface AiStreamEvent {
    data class Token(val delta: String) : AiStreamEvent
    data class Completed(val fullText: String, val usage: Usage?) : AiStreamEvent
    data class Failed(val reason: String, val recoverable: Boolean = true) : AiStreamEvent
}

/**
 * Provider-independent AI contract (Part 4). Concrete adapters implement streaming chat
 * against any OpenAI-style endpoint or the Niko backend.
 */
interface AIProvider {
    val id: String
    val displayName: String

    /** Non-secret readiness check (does config look complete?). */
    fun isConfigured(): Boolean

    /** Streams the assistant reply. Collecting with cancellation cancels the request. */
    fun streamChat(request: AiChatRequest): Flow<AiStreamEvent>
}
