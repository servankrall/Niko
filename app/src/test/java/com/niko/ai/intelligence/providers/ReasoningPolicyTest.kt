package com.niko.ai.intelligence.providers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReasoningPolicyTest {

    @Test
    fun gptOssIsTreatedAsReasoningModel() {
        assertTrue(ReasoningPolicy.isReasoningModel("openai/gpt-oss-20b"))
        assertTrue(ReasoningPolicy.isReasoningModel("GPT-OSS-120B"))
        assertEquals("low", ReasoningPolicy.effortFor("openai/gpt-oss-120b"))
    }

    @Test
    fun ordinaryModelsAreNotReasoning() {
        assertFalse(ReasoningPolicy.isReasoningModel("gpt-4o-mini"))
        assertFalse(ReasoningPolicy.isReasoningModel("llama-3.3-70b-versatile"))
        assertNull(ReasoningPolicy.effortFor("gpt-4o-mini"))
    }

    @Test
    fun reasoningModelsGetExtraTokenHeadroom() {
        assertEquals(
            600 + ReasoningPolicy.TOKEN_HEADROOM,
            ReasoningPolicy.adjustedMaxTokens("openai/gpt-oss-20b", 600),
        )
    }

    @Test
    fun ordinaryModelsKeepTheirBudget() {
        assertEquals(600, ReasoningPolicy.adjustedMaxTokens("gpt-4o-mini", 600))
    }
}
