package com.niko.ai.intelligence.research

import com.niko.ai.domain.research.ResearchSource
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResearchSynthesisPromptBuilderTest {

    private val sources = listOf(
        ResearchSource("TÜİK", "https://tuik.gov.tr/x", "2023 verisi"),
        ResearchSource("Vikipedi", "https://tr.wikipedia.org/x", "nüfus bilgisi"),
    )

    @Test
    fun systemInstructionForbidsInventingSourcesAndGoingBeyond() {
        val sys = ResearchSynthesisPromptBuilder.systemInstruction()
        assertTrue(sys.contains("SADECE"))
        assertTrue(sys.contains("UYDURMA"))
        assertTrue(sys.contains("Kaynaklarda bu bilgi yok"))
    }

    @Test
    fun userPromptIncludesQueryAndNumbersEverySource() {
        val prompt = ResearchSynthesisPromptBuilder.userPrompt("istanbul nüfusu", sources)
        assertTrue(prompt.contains("istanbul nüfusu"))
        assertTrue(prompt.contains("[1]"))
        assertTrue(prompt.contains("[2]"))
        assertTrue(prompt.contains("https://tuik.gov.tr/x"))
        assertTrue(prompt.contains("https://tr.wikipedia.org/x"))
    }

    @Test
    fun emptySourcesAreMarkedNotFabricated() {
        val prompt = ResearchSynthesisPromptBuilder.userPrompt("x", emptyList())
        assertTrue(prompt.contains("Kaynak bulunamadı"))
        assertFalse(prompt.contains("[1]"))
    }

    @Test
    fun longSnippetIsClipped() {
        val long = "a".repeat(900)
        val prompt = ResearchSynthesisPromptBuilder.userPrompt(
            "x",
            listOf(ResearchSource("T", "https://a.example", long)),
        )
        // Snippet is clipped to 500 chars, so the full 900-char run must not appear.
        assertFalse(prompt.contains("a".repeat(501)))
        assertTrue(prompt.contains("a".repeat(500)))
    }
}
