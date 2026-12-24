package com.niko.ai.intelligence.net

import kotlinx.serialization.json.Json
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatRequestDtoTest {

    // Mirrors the app's request-encoding flags (AppContainer.json).
    private val json = Json {
        encodeDefaults = true
        explicitNulls = false
    }

    @Test
    fun omitsReasoningEffortWhenNull() {
        val body = json.encodeToString(
            ChatRequestDto.serializer(),
            ChatRequestDto(model = "gpt-4o-mini", messages = listOf(ChatMsgDto("user", "selam"))),
        )
        // A strict provider (OpenAI) rejects an unknown null field, so it must not be present.
        assertFalse(body.contains("reasoning_effort"))
        assertTrue(body.contains("\"max_tokens\":1024"))
    }

    @Test
    fun includesReasoningEffortWhenSet() {
        val body = json.encodeToString(
            ChatRequestDto.serializer(),
            ChatRequestDto(
                model = "openai/gpt-oss-20b",
                messages = listOf(ChatMsgDto("user", "selam")),
                reasoningEffort = "low",
            ),
        )
        assertTrue(body.contains("\"reasoning_effort\":\"low\""))
    }
}
