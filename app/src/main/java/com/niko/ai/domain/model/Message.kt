package com.niko.ai.domain.model

enum class Sender { USER, NIKO, SYSTEM }

/**
 * Origin of a Niko response, surfaced in the UI so the user always knows whether
 * an answer came from the on-device engine or an online AI provider.
 */
enum class ResponseSource { OFFLINE, ONLINE, TOOL, SYSTEM }

data class Message(
    val id: Long = 0,
    val conversationId: Long,
    val sender: Sender,
    val content: String,
    val source: ResponseSource = ResponseSource.SYSTEM,
    val timestamp: Long = System.currentTimeMillis(),
)
