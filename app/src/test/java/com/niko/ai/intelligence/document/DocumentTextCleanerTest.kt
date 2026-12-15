package com.niko.ai.intelligence.document

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentTextCleanerTest {

    @Test
    fun cleanUnifiesLineEndingsAndTrims() {
        val out = DocumentTextCleaner.clean("  satır bir \r\n satır iki \r\n")
        assertEquals("satır bir\n satır iki", out)
    }

    @Test
    fun cleanCollapsesManyBlankLines() {
        val out = DocumentTextCleaner.clean("a\n\n\n\n\nb")
        assertEquals("a\n\nb", out)
    }

    @Test
    fun cleanCollapsesRunsOfSpaces() {
        val out = DocumentTextCleaner.clean("çok     boşluk\tvar")
        assertEquals("çok boşluk var", out)
    }

    @Test
    fun cleanReplacesControlCharsWithSpace() {
        val out = DocumentTextCleaner.clean("a\u0000b\u0007c")
        assertEquals("a b c", out)
    }

    @Test
    fun blankInputYieldsEmpty() {
        assertEquals("", DocumentTextCleaner.clean("   \n\t  "))
        assertEquals(0, DocumentTextCleaner.wordCount("   "))
    }

    @Test
    fun wordCountCountsRuns() {
        assertEquals(3, DocumentTextCleaner.wordCount("bir  iki\tüç"))
        assertEquals(1, DocumentTextCleaner.wordCount("tek"))
    }

    @Test
    fun forPromptKeepsShortTextUntouched() {
        val (text, truncated) = DocumentTextCleaner.forPrompt("kısa metin", budget = 100)
        assertEquals("kısa metin", text)
        assertFalse(truncated)
    }

    @Test
    fun forPromptTruncatesAtWordBoundary() {
        val input = "bir iki üç dört beş altı yedi sekiz dokuz on"
        val (text, truncated) = DocumentTextCleaner.forPrompt(input, budget = 12)
        assertTrue(truncated)
        assertTrue(text.length <= 12)
        // Must not cut in the middle of a word: the kept text is a prefix ending on a word.
        assertTrue(input.startsWith(text))
        assertFalse(text.endsWith(" "))
    }
}
