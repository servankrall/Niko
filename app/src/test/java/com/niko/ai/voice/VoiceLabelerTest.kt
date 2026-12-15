package com.niko.ai.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceLabelerTest {

    @Test
    fun indexIsOneBasedInLabel() {
        val label = VoiceLabeler.label(
            VoiceInfo(name = "tr-tr-x-ria-local", localeTag = "tr-TR", needsNetwork = false, quality = 300),
            index = 0,
        )
        assertTrue(label.label.startsWith("Türkçe ses 1"))
        assertEquals("tr-tr-x-ria-local", label.name)
    }

    @Test
    fun highQualityOfflineVoiceIsLabelledHonestly() {
        val label = VoiceLabeler.label(
            VoiceInfo(name = "tr-tr-x-high", localeTag = "tr-TR", needsNetwork = false, quality = 500),
            index = 1,
        )
        assertEquals("Türkçe ses 2 · yüksek kalite · çevrimdışı", label.label)
        assertFalse(label.needsNetwork)
    }

    @Test
    fun lowQualityOnlineVoiceIsLabelledHonestly() {
        val label = VoiceLabeler.label(
            VoiceInfo(name = "tr-tr-x-net", localeTag = "tr-TR", needsNetwork = true, quality = 100),
            index = 2,
        )
        assertEquals("Türkçe ses 3 · düşük kalite · çevrimiçi", label.label)
        assertTrue(label.needsNetwork)
    }

    @Test
    fun normalQualityOmitsQualitySuffix() {
        // NORMAL quality (300) sits between the low/high thresholds → no quality word, but the
        // network status is still shown.
        val label = VoiceLabeler.label(
            VoiceInfo(name = "tr-tr-x-normal", localeTag = "tr-TR", needsNetwork = false, quality = 300),
            index = 0,
        )
        assertEquals("Türkçe ses 1 · çevrimdışı", label.label)
    }

    @Test
    fun unknownQualityOmitsQualitySuffix() {
        // Some engines report 0/-1 for an unknown quality; we must not invent a quality word.
        val label = VoiceLabeler.label(
            VoiceInfo(name = "tr-tr-x-unknown", localeTag = "tr-TR", needsNetwork = true, quality = 0),
            index = 0,
        )
        assertEquals("Türkçe ses 1 · çevrimiçi", label.label)
    }

    @Test
    fun labelAllPreservesOrderAndNumbering() {
        val labels = VoiceLabeler.labelAll(
            listOf(
                VoiceInfo("a", "tr-TR", needsNetwork = false, quality = 500),
                VoiceInfo("b", "tr-TR", needsNetwork = true, quality = 100),
            ),
        )
        assertEquals(2, labels.size)
        assertEquals("a", labels[0].name)
        assertEquals("b", labels[1].name)
        assertTrue(labels[0].label.startsWith("Türkçe ses 1"))
        assertTrue(labels[1].label.startsWith("Türkçe ses 2"))
    }
}
