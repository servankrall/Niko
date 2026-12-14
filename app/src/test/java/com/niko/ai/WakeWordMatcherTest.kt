package com.niko.ai

import com.niko.ai.voice.WakeWordMatcher
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeWordMatcherTest {

    @Test
    fun matchesExactPhrase() {
        assertTrue(WakeWordMatcher.matches("hey niko"))
        assertTrue(WakeWordMatcher.matches("Hey Niko"))
        assertTrue(WakeWordMatcher.matches("hey niko naber"))
        assertTrue(WakeWordMatcher.matches("niko"))
    }

    @Test
    fun matchesCommonMishearings() {
        // The recognizer frequently returns these for "Niko" in Turkish.
        assertTrue(WakeWordMatcher.matches("hey niku"))
        assertTrue(WakeWordMatcher.matches("neko"))
        assertTrue(WakeWordMatcher.matches("nico"))
        assertTrue(WakeWordMatcher.matches("hey niyo"))
    }

    @Test
    fun matchesAcrossAlternatives() {
        // Wake word is often not the single top hypothesis.
        val alts = listOf("hey biko", "hey niko", "hey piko")
        assertTrue(WakeWordMatcher.matchesAny(alts))
    }

    @Test
    fun rejectsLookAlikesAndUnrelated() {
        assertFalse(WakeWordMatcher.matches("nikon camera"))
        assertFalse(WakeWordMatcher.matches("merhaba"))
        assertFalse(WakeWordMatcher.matches("bugün nasılsın"))
        assertFalse(WakeWordMatcher.matches(""))
        assertFalse(WakeWordMatcher.matches("teşekkürler"))
    }

    @Test
    fun emptyAlternativesDoNotMatch() {
        assertFalse(WakeWordMatcher.matchesAny(emptyList()))
    }
}
