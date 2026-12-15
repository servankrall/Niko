package com.niko.ai.intelligence.agent

import com.niko.ai.tools.AgentToolCatalog
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentPromptBuilderTest {

    private val system = AgentPromptBuilder.systemPrompt()

    @Test
    fun systemPromptListsEveryAllowlistedTool() {
        AgentToolCatalog.tools.forEach { tool ->
            assertTrue("prompt should list ${tool.id}", system.contains(tool.id))
        }
    }

    @Test
    fun systemPromptDemandsJson() {
        assertTrue(system.contains("JSON"))
        assertTrue(system.contains("\"steps\""))
    }

    @Test
    fun systemPromptStatesStepCap() {
        assertTrue(system.contains(PlanValidator.MAX_STEPS.toString()))
    }

    @Test
    fun systemPromptMarksSensitiveTools() {
        // At least one sensitive tool exists, and the prompt flags it for confirmation.
        assertTrue(AgentToolCatalog.tools.any { it.sensitive })
        assertTrue(system.contains("[hassas"))
    }

    @Test
    fun userPromptCarriesGoalTrimmed() {
        val prompt = AgentPromptBuilder.userPrompt("  pili söyle  ")
        assertTrue(prompt.contains("pili söyle"))
        assertFalse(prompt.contains("  pili söyle  "))
    }
}
