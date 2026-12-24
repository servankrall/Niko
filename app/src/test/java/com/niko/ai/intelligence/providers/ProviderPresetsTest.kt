package com.niko.ai.intelligence.providers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderPresetsTest {

    @Test
    fun groqBaseUrlProducesCorrectCompletionsPath() {
        // The provider appends "/chat/completions" to the base URL, so Groq's base must be the
        // OpenAI-compatible root for the final URL to be valid.
        val url = ProviderPresets.GROQ.baseUrl.trimEnd('/') + "/chat/completions"
        assertEquals("https://api.groq.com/openai/v1/chat/completions", url)
    }

    @Test
    fun matchingFindsPresetIgnoringTrailingSlash() {
        assertEquals(ProviderPresets.GROQ, ProviderPresets.matching("https://api.groq.com/openai/v1"))
        assertEquals(ProviderPresets.GROQ, ProviderPresets.matching("https://api.groq.com/openai/v1/"))
        assertEquals(ProviderPresets.OPENROUTER, ProviderPresets.matching("https://openrouter.ai/api/v1"))
        assertEquals(ProviderPresets.OPENAI, ProviderPresets.matching("https://api.openai.com/v1"))
    }

    @Test
    fun matchingReturnsNullForUnknownUrl() {
        assertNull(ProviderPresets.matching("https://example.com/v1"))
        assertNull(ProviderPresets.matching(""))
    }

    @Test
    fun everyPresetHasModelHintAndHttpsUrl() {
        assertTrue(ProviderPresets.all.isNotEmpty())
        ProviderPresets.all.forEach { p ->
            assertTrue(p.baseUrl.startsWith("https://"))
            assertTrue(p.defaultModel.isNotBlank())
            assertTrue(p.keyHintTr.isNotBlank())
        }
        assertNotNull(ProviderPresets.matching(ProviderPresets.GROQ.baseUrl))
    }

    @Test
    fun noPresetBundlesAnApiKey() {
        // A preset carries only non-secret config; it must never embed a key.
        ProviderPresets.all.forEach { p ->
            val blob = "${p.baseUrl} ${p.defaultModel} ${p.keyHintTr}"
            assertFalse("preset ${p.id} must not contain a key", blob.contains(Regex("sk-[A-Za-z0-9]{10}")))
            assertFalse("preset ${p.id} must not contain a bearer token", blob.contains("Bearer "))
        }
    }
}
