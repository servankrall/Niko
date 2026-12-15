package com.niko.ai.intelligence.context

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContextPromptBuilderTest {

    @Test
    fun timeOfDayBuckets() {
        assertEquals(TimeOfDay.MORNING, TimeOfDay.fromHour(5))
        assertEquals(TimeOfDay.MORNING, TimeOfDay.fromHour(11))
        assertEquals(TimeOfDay.NOON, TimeOfDay.fromHour(12))
        assertEquals(TimeOfDay.NOON, TimeOfDay.fromHour(16))
        assertEquals(TimeOfDay.EVENING, TimeOfDay.fromHour(17))
        assertEquals(TimeOfDay.EVENING, TimeOfDay.fromHour(21))
        assertEquals(TimeOfDay.NIGHT, TimeOfDay.fromHour(22))
        assertEquals(TimeOfDay.NIGHT, TimeOfDay.fromHour(4))
        assertEquals(TimeOfDay.NIGHT, TimeOfDay.fromHour(0))
    }

    @Test
    fun outOfRangeHoursAreFolded() {
        assertEquals(TimeOfDay.fromHour(9), TimeOfDay.fromHour(33))
        assertEquals(TimeOfDay.fromHour(23), TimeOfDay.fromHour(-1))
    }

    @Test
    fun alwaysIncludesTimeAndConnection() {
        val block = ContextPromptBuilder.build(
            SituationalContext(TimeOfDay.EVENING, isOnline = true, offlineOnly = false),
        )
        assertTrue(block.contains("Vakit: akşam"))
        assertTrue(block.contains("Bağlantı:"))
        assertTrue(block.contains("çevrimiçi"))
    }

    @Test
    fun offlineNeverClaimsOnline() {
        val block = ContextPromptBuilder.build(
            SituationalContext(TimeOfDay.NIGHT, isOnline = false, offlineOnly = false),
        )
        assertTrue(block.contains("çevrimdışı"))
        // Must not state the connection as online when it is not.
        assertFalse(block.contains("Bağlantı: çevrimiçi"))
    }

    @Test
    fun offlineOnlyModeIsStatedPlainly() {
        val block = ContextPromptBuilder.build(
            SituationalContext(TimeOfDay.MORNING, isOnline = true, offlineOnly = true),
        )
        assertTrue(block.contains("çevrimdışı mod açık"))
        assertFalse(block.contains("Bağlantı: çevrimiçi"))
    }

    @Test
    fun activeProjectIncludedOnlyWhenPresent() {
        val withProject = ContextPromptBuilder.build(
            SituationalContext(TimeOfDay.NOON, isOnline = true, offlineOnly = false, activeProjectName = "Bisiklet turu"),
        )
        assertTrue(withProject.contains("Üzerinde çalışılan proje: Bisiklet turu"))

        val withoutProject = ContextPromptBuilder.build(
            SituationalContext(TimeOfDay.NOON, isOnline = true, offlineOnly = false, activeProjectName = null),
        )
        assertFalse(withoutProject.contains("Üzerinde çalışılan proje"))

        val blankProject = ContextPromptBuilder.build(
            SituationalContext(TimeOfDay.NOON, isOnline = true, offlineOnly = false, activeProjectName = "   "),
        )
        assertFalse(blankProject.contains("Üzerinde çalışılan proje"))
    }
}
