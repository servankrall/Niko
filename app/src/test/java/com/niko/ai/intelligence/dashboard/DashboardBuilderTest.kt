package com.niko.ai.intelligence.dashboard

import com.niko.ai.domain.dashboard.CapabilityAvailability
import com.niko.ai.domain.dashboard.CapabilityStatus
import com.niko.ai.domain.dashboard.DashboardProject
import com.niko.ai.domain.dashboard.DashboardReminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardBuilderTest {

    private fun cap(id: String, onDevice: Boolean, availability: CapabilityAvailability) =
        CapabilityStatus(id = id, title = id, availability = availability, onDevice = onDevice)

    private fun inputs(
        hourOfDay: Int = 10,
        userName: String = "",
        dueToday: List<DashboardReminder> = emptyList(),
        upcoming: List<DashboardReminder> = emptyList(),
        activeProjects: List<DashboardProject> = emptyList(),
        capabilities: List<CapabilityStatus> = emptyList(),
        noteCount: Int = 0,
    ) = DashboardBuilder.Inputs(
        hourOfDay = hourOfDay,
        userName = userName,
        dueToday = dueToday,
        upcoming = upcoming,
        activeProjects = activeProjects,
        suggestions = emptyList(),
        capabilities = capabilities,
        noteCount = noteCount,
    )

    private fun reminder(id: Long) = DashboardReminder(id, "r$id", 1000L + id, overdue = false)

    // --- Greeting ---

    @Test
    fun greetingMorning() {
        assertEquals("Günaydın.", DashboardBuilder.greeting(7, ""))
        assertEquals("Günaydın, Ada.", DashboardBuilder.greeting(5, "Ada"))
    }

    @Test
    fun greetingDayEveningNight() {
        assertTrue(DashboardBuilder.greeting(13, "").startsWith("İyi günler"))
        assertTrue(DashboardBuilder.greeting(18, "").startsWith("İyi akşamlar"))
        assertTrue(DashboardBuilder.greeting(23, "").startsWith("İyi geceler"))
        assertTrue(DashboardBuilder.greeting(3, "").startsWith("İyi geceler"))
    }

    @Test
    fun greetingTrimsBlankName() {
        assertEquals("Günaydın.", DashboardBuilder.greeting(8, "   "))
    }

    @Test
    fun greetingBoundaryHours() {
        assertTrue(DashboardBuilder.greeting(11, "").startsWith("Günaydın"))
        assertTrue(DashboardBuilder.greeting(12, "").startsWith("İyi günler"))
        assertTrue(DashboardBuilder.greeting(16, "").startsWith("İyi günler"))
        assertTrue(DashboardBuilder.greeting(17, "").startsWith("İyi akşamlar"))
        assertTrue(DashboardBuilder.greeting(20, "").startsWith("İyi akşamlar"))
        assertTrue(DashboardBuilder.greeting(21, "").startsWith("İyi geceler"))
    }

    // --- Summary line ---

    @Test
    fun summaryReportsDueTodayCount() {
        val snap = DashboardBuilder.build(inputs(dueToday = listOf(reminder(1), reminder(2))))
        assertTrue(snap.summaryLine.contains("Bugün 2 hatırlatıcın var."))
    }

    @Test
    fun summaryFallsBackToUpcomingWhenNoneDueToday() {
        val snap = DashboardBuilder.build(inputs(upcoming = listOf(reminder(1))))
        assertTrue(snap.summaryLine.contains("önümüzdeki günlerde 1 hatırlatıcın var"))
    }

    @Test
    fun summarySaysNothingPlannedWhenNoReminders() {
        val snap = DashboardBuilder.build(inputs())
        assertTrue(snap.summaryLine.contains("Bugün planlanmış hatırlatıcın yok."))
    }

    @Test
    fun summaryAddsProjectOpenTaskTotal() {
        val snap = DashboardBuilder.build(
            inputs(
                activeProjects = listOf(
                    DashboardProject(1, "A", openTaskCount = 2),
                    DashboardProject(2, "B", openTaskCount = 3),
                ),
            ),
        )
        assertTrue(snap.summaryLine.contains("2 aktif projende toplam 5 açık görev var."))
    }

    @Test
    fun summaryHandlesProjectsWithNoOpenTasks() {
        val snap = DashboardBuilder.build(
            inputs(activeProjects = listOf(DashboardProject(1, "A", openTaskCount = 0))),
        )
        assertTrue(snap.summaryLine.contains("1 aktif projen var."))
        assertFalse(snap.summaryLine.contains("açık görev"))
    }

    @Test
    fun summaryAlwaysMentionsKeylessReadiness() {
        val caps = listOf(
            cap("a", onDevice = true, CapabilityAvailability.AVAILABLE),
            cap("b", onDevice = true, CapabilityAvailability.AVAILABLE),
            cap("chat", onDevice = false, CapabilityAvailability.NEEDS_SETUP),
        )
        val snap = DashboardBuilder.build(inputs(capabilities = caps))
        assertEquals(2, snap.keylessReadyCount)
        assertTrue(snap.summaryLine.contains("API anahtarı gerekmeden 2 özelliğim hazır"))
    }

    // --- Keyless count ---

    @Test
    fun keylessCountIgnoresAiBackedAndNonAvailableOnDevice() {
        val caps = listOf(
            cap("a", onDevice = true, CapabilityAvailability.AVAILABLE),
            cap("b", onDevice = true, CapabilityAvailability.OFF),           // on-device but not available (shouldn't happen, but guard it)
            cap("chat", onDevice = false, CapabilityAvailability.AVAILABLE), // ai-backed, not keyless
        )
        val snap = DashboardBuilder.build(inputs(capabilities = caps))
        assertEquals(1, snap.keylessReadyCount)
    }

    @Test
    fun realEvaluatorYieldsTenKeylessFeatures() {
        val caps = AvailabilityEvaluator.evaluate(
            AvailabilityEvaluator.Inputs(aiConfigured = false, online = false, offlineOnly = true),
        )
        val snap = DashboardBuilder.build(inputs(capabilities = caps))
        assertEquals(10, snap.keylessReadyCount)
    }

    // --- Passthrough ---

    @Test
    fun buildPassesListsThrough() {
        val due = listOf(reminder(1))
        val up = listOf(reminder(2))
        val projects = listOf(DashboardProject(9, "P", 1))
        val snap = DashboardBuilder.build(inputs(dueToday = due, upcoming = up, activeProjects = projects, noteCount = 42))
        assertEquals(due, snap.dueToday)
        assertEquals(up, snap.upcoming)
        assertEquals(projects, snap.activeProjects)
        assertEquals(42, snap.noteCount)
    }
}
