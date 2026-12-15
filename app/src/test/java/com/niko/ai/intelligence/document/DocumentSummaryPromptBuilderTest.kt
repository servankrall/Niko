package com.niko.ai.intelligence.document

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentSummaryPromptBuilderTest {

    @Test
    fun systemInstructionDemandsGrounding() {
        val sys = DocumentSummaryPromptBuilder.systemInstruction()
        assertTrue(sys.contains("YALNIZCA"))
        assertTrue(sys.contains("uydurma"))
        // Must instruct to admit when the answer is absent.
        assertTrue(sys.contains("bu bilgi yok") || sys.contains("bilgi yok"))
    }

    @Test
    fun blankPromptAsksForSummary() {
        val user = DocumentSummaryPromptBuilder.userPrompt("belge metni burada", "", truncated = false)
        assertTrue(user.contains("özetle", ignoreCase = true))
        assertTrue(user.contains("belge metni burada"))
        assertFalse(user.contains("Soru:"))
    }

    @Test
    fun questionIsCarriedThrough() {
        val user = DocumentSummaryPromptBuilder.userPrompt("metin", "Yazarın ana argümanı ne?", truncated = false)
        assertTrue(user.contains("Soru: Yazarın ana argümanı ne?"))
        assertTrue(user.contains("metin"))
    }

    @Test
    fun truncationIsDisclosedToTheModel() {
        val notCut = DocumentSummaryPromptBuilder.userPrompt("metin", "", truncated = false)
        assertFalse(notCut.contains("yalnızca ilk bölüm"))

        val cut = DocumentSummaryPromptBuilder.userPrompt("metin", "", truncated = true)
        assertTrue(cut.contains("yalnızca ilk bölüm"))
    }
}
