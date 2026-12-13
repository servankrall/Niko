package com.niko.ai

import com.niko.ai.core.keywords
import com.niko.ai.core.normalizeTr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextUtilsTest {

    @Test
    fun normalizesTurkishChars() {
        assertEquals("sgiocu", "şğİöçü".normalizeTr())
        assertEquals("istanbul", "İSTANBUL".normalizeTr())
    }

    @Test
    fun keywordsDropShortTokens() {
        val k = "Proje toplantısı yarın".keywords()
        assertTrue(k.contains("proje"))
        assertTrue(k.contains("toplantisi"))
        assertTrue(k.contains("yarin"))
    }
}
