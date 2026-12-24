package com.niko.ai.intelligence

import com.niko.ai.domain.model.Memory
import com.niko.ai.domain.model.MemoryCategory
import com.niko.ai.domain.model.NikoSettings
import com.niko.ai.domain.model.Personality
import com.niko.ai.domain.model.ResponseLength
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NikoPersonaTest {

    private fun settings(
        assistantName: String = "Niko",
        userName: String = "",
        personality: Personality = Personality.WITTY,
        responseLength: ResponseLength = ResponseLength.MEDIUM,
    ) = NikoSettings(
        assistantName = assistantName,
        userName = userName,
        personality = personality,
        responseLength = responseLength,
    )

    @Test
    fun includesAssistantNameAndHonestyRules() {
        val prompt = NikoPersona.buildSystemPrompt(settings(assistantName = "Niko"), emptyList())
        assertTrue(prompt.contains("Senin adın Niko"))
        assertTrue(prompt.contains("Dürüstlük"))
        assertTrue(prompt.contains("yapay zekâ asistanısın"))
    }

    @Test
    fun usesChosenToneAndLengthFromPersonaProfile() {
        val prompt = NikoPersona.buildSystemPrompt(
            settings(personality = Personality.PROFESSIONAL, responseLength = ResponseLength.SHORT),
            emptyList(),
        )
        assertTrue(prompt.contains(PersonaProfile.toneLine(Personality.PROFESSIONAL)))
        assertTrue(prompt.contains(PersonaProfile.lengthGuidance(ResponseLength.SHORT)))
    }

    @Test
    fun addressesUserByNameWhenSet() {
        val withName = NikoPersona.buildSystemPrompt(settings(userName = "Ada"), emptyList())
        assertTrue(withName.contains("Ada"))
        val withoutName = NikoPersona.buildSystemPrompt(settings(userName = ""), emptyList())
        assertFalse(withoutName.contains("Kullanıcının adı"))
    }

    @Test
    fun tellsModelToStayOnTheQuestion() {
        val prompt = NikoPersona.buildSystemPrompt(settings(), emptyList())
        // Guards against the old "inject Turkey/Black Sea trivia" behavior and off-topic drift.
        assertTrue(prompt.contains("konuyu değiştirme", ignoreCase = true))
        assertFalse(prompt.contains("Karadeniz"))
    }

    @Test
    fun whenNameUnknownTellsModelNotToInvent() {
        val prompt = NikoPersona.buildSystemPrompt(settings(userName = ""), emptyList())
        assertTrue(prompt.contains("adını söylemedi"))
        assertTrue(prompt.contains("UYDURMA"))
    }

    @Test
    fun includesMemoriesOnlyWhenPresent() {
        val empty = NikoPersona.buildSystemPrompt(settings(), emptyList())
        assertFalse(empty.contains("hatırladıkların"))

        val withMem = NikoPersona.buildSystemPrompt(
            settings(),
            listOf(Memory(category = MemoryCategory.NOTE, title = "Sınav tarihi", content = "12 Ocak")),
        )
        assertTrue(withMem.contains("hatırladıkların"))
        assertTrue(withMem.contains("Sınav tarihi"))
    }

    @Test
    fun includesProjectContextOnlyWhenProvided() {
        val withProject = NikoPersona.buildSystemPrompt(settings(), emptyList(), projectContext = "Oyun motoru projesi")
        assertTrue(withProject.contains("Oyun motoru projesi"))
        assertTrue(withProject.contains("uydurma"))
    }

    @Test
    fun includesSituationalContextOnlyWhenProvided() {
        val without = NikoPersona.buildSystemPrompt(settings(), emptyList())
        assertFalse(without.contains("Mevcut durum"))

        val with = NikoPersona.buildSystemPrompt(
            settings(),
            emptyList(),
            situationalContext = "\n\nMevcut durum (yalnızca bu gerçek bilgileri kullan, uydurma):\n- Vakit: akşam\n",
        )
        assertTrue(with.contains("Mevcut durum"))
        assertTrue(with.contains("Vakit: akşam"))
    }
}
