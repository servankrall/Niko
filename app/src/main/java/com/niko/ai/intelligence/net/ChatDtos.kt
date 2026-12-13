package com.niko.ai.intelligence.net

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ChatRequestDto(
    val model: String,
    val messages: List<ChatMsgDto>,
    val temperature: Double = 0.7,
    @SerialName("max_tokens") val maxTokens: Int = 700,
    val stream: Boolean = true,
)

@Serializable
data class ChatMsgDto(val role: String, val content: String)

// --- Streaming chunk shape (OpenAI-compatible) ---
@Serializable
data class ChatChunkDto(
    val choices: List<ChunkChoiceDto> = emptyList(),
)

@Serializable
data class ChunkChoiceDto(
    val delta: DeltaDto = DeltaDto(),
    @SerialName("finish_reason") val finishReason: String? = null,
)

@Serializable
data class DeltaDto(val content: String? = null)
