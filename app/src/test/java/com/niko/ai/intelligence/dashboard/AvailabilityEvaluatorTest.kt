package com.niko.ai.intelligence.dashboard

import com.niko.ai.domain.dashboard.CapabilityAvailability
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AvailabilityEvaluatorTest {

    private fun eval(aiConfigured: Boolean, online: Boolean, offlineOnly: Boolean) =
        AvailabilityEvaluator.evaluate(
            AvailabilityEvaluator.Inputs(aiConfigured = aiConfigured, online = online, offlineOnly = offlineOnly),
        )

    private fun byId(aiConfigured: Boolean, online: Boolean, offlineOnly: Boolean, id: String) =
        eval(aiConfigured, online, offlineOnly).first { it.id == id }

    @Test
    fun producesTenOnDeviceAndThreeAiCapabilities() {
        val all = eval(aiConfigured = true, online = true, offlineOnly = false)
        assertEquals(13, all.size)
        assertEquals(10, all.count { it.onDevice })
        assertEquals(3, all.count { !it.onDevice })
    }

    @Test
    fun onDeviceCapabilitiesAreAlwaysAvailableRegardlessOfInputs() {
        // Worst case: nothing configured, offline, and offline-only mode on.
        val all = eval(aiConfigured = false, online = false, offlineOnly = true)
        val onDevice = all.filter { it.onDevice }
        assertEquals(10, onDevice.size)
        assertTrue(onDevice.all { it.availability == CapabilityAvailability.AVAILABLE })
    }

    @Test
    fun ocrIsOnDeviceWithOfflineNote() {
        val ocr = byId(aiConfigured = false, online = false, offlineOnly = false, id = AvailabilityEvaluator.Ids.OCR)
        assertTrue(ocr.onDevice)
        assertEquals(CapabilityAvailability.AVAILABLE, ocr.availability)
        assertTrue(ocr.note.isNotBlank())
    }

    @Test
    fun aiNeedsSetupWhenNotConfigured() {
        val chat = byId(aiConfigured = false, online = true, offlineOnly = false, id = AvailabilityEvaluator.Ids.CHAT)
        assertEquals(CapabilityAvailability.NEEDS_SETUP, chat.availability)
        assertTrue(chat.note.isNotBlank())
    }

    @Test
    fun aiOffWhenOfflineOnlyEvenIfConfiguredAndOnline() {
        val research = byId(aiConfigured = true, online = true, offlineOnly = true, id = AvailabilityEvaluator.Ids.RESEARCH)
        assertEquals(CapabilityAvailability.OFF, research.availability)
    }

    @Test
    fun aiNeedsInternetWhenConfiguredButOffline() {
        val vision = byId(aiConfigured = true, online = false, offlineOnly = false, id = AvailabilityEvaluator.Ids.VISION)
        assertEquals(CapabilityAvailability.NEEDS_INTERNET, vision.availability)
    }

    @Test
    fun aiAvailableWhenConfiguredOnlineAndNotOfflineOnly() {
        val all = eval(aiConfigured = true, online = true, offlineOnly = false)
        val ai = all.filter { !it.onDevice }
        assertTrue(ai.all { it.availability == CapabilityAvailability.AVAILABLE })
        assertTrue(ai.all { it.note.isBlank() })
    }

    @Test
    fun offlineOnlyTakesPrecedenceOverMissingInternet() {
        // When both offlineOnly and offline hold, we report OFF (the user's choice), not NEEDS_INTERNET.
        val chat = byId(aiConfigured = true, online = false, offlineOnly = true, id = AvailabilityEvaluator.Ids.CHAT)
        assertEquals(CapabilityAvailability.OFF, chat.availability)
    }

    @Test
    fun missingConfigTakesPrecedenceOverOfflineOnly() {
        // Not configured at all is the most fundamental blocker, reported before OFF/NEEDS_INTERNET.
        val chat = byId(aiConfigured = false, online = false, offlineOnly = true, id = AvailabilityEvaluator.Ids.CHAT)
        assertEquals(CapabilityAvailability.NEEDS_SETUP, chat.availability)
    }
}
