package com.niko.ai.intelligence

import com.niko.ai.domain.model.Personality
import com.niko.ai.domain.model.ResponseLength
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonaProfileTest {

    @Test
    fun acknowledgementIsDistinctPerPersonality() {
        val witty = PersonaProfile.acknowledgement(Personality.WITTY)
        val professional = PersonaProfile.acknowledgement(Personality.PROFESSIONAL)
        val warm = PersonaProfile.acknowledgement(Personality.WARM)
        assertEquals("Tamamdır", witty)
        assertEquals("Tamam", professional)
        assertEquals("Memnuniyetle", warm)
        assertNotEquals(witty, warm)
    }

    @Test
    fun confirmPrefixesBodyWithAcknowledgement() {
        val out = PersonaProfile.confirm(Personality.WARM, "hatırlatıcı kurdum.")
        assertEquals("Memnuniyetle, hatırlatıcı kurdum.", out)
    }

    @Test
    fun confirmIsDeterministic() {
        val a = PersonaProfile.confirm(Personality.WITTY, "oldu.")
        val b = PersonaProfile.confirm(Personality.WITTY, "oldu.")
        assertEquals(a, b)
    }

    @Test
    fun toneLinesAreNonBlankAndDistinct() {
        val lines = Personality.entries.map { PersonaProfile.toneLine(it) }
        assertTrue(lines.all { it.isNotBlank() })
        assertEquals(lines.size, lines.toSet().size) // all distinct
    }

    @Test
    fun lengthGuidanceIsNonBlankForEveryLength() {
        ResponseLength.entries.forEach {
            assertTrue(PersonaProfile.lengthGuidance(it).isNotBlank())
        }
    }
}
