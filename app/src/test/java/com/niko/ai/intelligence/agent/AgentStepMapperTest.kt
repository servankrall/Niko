package com.niko.ai.intelligence.agent

import com.niko.ai.domain.agent.PlanStep
import com.niko.ai.offline.AppTarget
import com.niko.ai.offline.OfflineCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentStepMapperTest {

    private val now = 1_000_000L

    @Test
    fun mapsReadTimeAndDate() {
        assertTrue(AgentStepMapper.toCommand(PlanStep("read_time"), now) is OfflineCommand.TimeQuery)
        assertTrue(AgentStepMapper.toCommand(PlanStep("read_date"), now) is OfflineCommand.DateQuery)
    }

    @Test
    fun mapsCalculate() {
        val cmd = AgentStepMapper.toCommand(PlanStep("calculate", mapOf("expression" to "2+2")), now)
        assertTrue(cmd is OfflineCommand.Calculate)
        assertEquals("2+2", (cmd as OfflineCommand.Calculate).expression)
    }

    @Test
    fun mapsOpenAppByTurkishName() {
        val cmd = AgentStepMapper.toCommand(PlanStep("open_app", mapOf("app" to "kamera")), now)
        assertTrue(cmd is OfflineCommand.OpenExternalApp)
        assertEquals(AppTarget.CAMERA, (cmd as OfflineCommand.OpenExternalApp).target)
    }

    @Test
    fun unknownAppMapsToNull() {
        assertNull(AgentStepMapper.toCommand(PlanStep("open_app", mapOf("app" to "uberx")), now))
    }

    @Test
    fun setReminderComputesTriggerFromDelay() {
        val cmd = AgentStepMapper.toCommand(
            PlanStep("set_reminder", mapOf("title" to "su", "delay_minutes" to "30")),
            now,
        )
        assertTrue(cmd is OfflineCommand.CreateReminder)
        cmd as OfflineCommand.CreateReminder
        assertEquals("su", cmd.title)
        assertEquals(now + 30L * 60_000L, cmd.triggerAt)
    }

    @Test
    fun togglesAndConnectivityMapByBool() {
        assertEquals(true, (AgentStepMapper.toCommand(PlanStep("toggle_flashlight", mapOf("on" to "true")), now) as OfflineCommand.Flashlight).on)
        assertEquals(false, (AgentStepMapper.toCommand(PlanStep("toggle_flashlight", mapOf("on" to "false")), now) as OfflineCommand.Flashlight).on)
        assertTrue(AgentStepMapper.toCommand(PlanStep("set_connectivity", mapOf("online" to "true")), now) is OfflineCommand.GoOnline)
        assertTrue(AgentStepMapper.toCommand(PlanStep("set_connectivity", mapOf("online" to "false")), now) is OfflineCommand.GoOffline)
    }

    @Test
    fun mapsRememberNote() {
        val cmd = AgentStepMapper.toCommand(PlanStep("remember_note", mapOf("content" to "sınav 12 Ocak")), now)
        assertTrue(cmd is OfflineCommand.RememberNote)
        assertEquals("sınav 12 Ocak", (cmd as OfflineCommand.RememberNote).content)
    }

    @Test
    fun unknownToolMapsToNull() {
        assertNull(AgentStepMapper.toCommand(PlanStep("teleport"), now))
    }
}
