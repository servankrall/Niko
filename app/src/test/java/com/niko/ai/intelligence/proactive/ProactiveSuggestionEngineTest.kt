package com.niko.ai.intelligence.proactive

import com.niko.ai.domain.model.Reminder
import com.niko.ai.domain.model.RepeatMode
import com.niko.ai.domain.proactive.ProjectSnapshot
import com.niko.ai.domain.proactive.SuggestionAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProactiveSuggestionEngineTest {

    private val now = 1_000_000L

    private fun reminder(
        id: Long,
        title: String,
        triggerAt: Long,
        enabled: Boolean = true,
        completed: Boolean = false,
    ) = Reminder(
        id = id,
        title = title,
        triggerAtMillis = triggerAt,
        repeat = RepeatMode.ONCE,
        enabled = enabled,
        completed = completed,
    )

    @Test
    fun noDataYieldsNoSuggestions() {
        val out = ProactiveSuggestionEngine.suggest(emptyList(), emptyList(), now)
        assertTrue(out.isEmpty())
    }

    @Test
    fun upcomingReminderBecomesOpenRemindersSuggestion() {
        val out = ProactiveSuggestionEngine.suggest(
            projects = emptyList(),
            reminders = listOf(reminder(7, "İlaç saati", now + 60 * 60 * 1000L)),
            now = now,
        )
        assertEquals(1, out.size)
        assertEquals("reminder-7", out[0].id)
        assertEquals(SuggestionAction.OpenReminders, out[0].action)
        assertTrue(out[0].title.contains("İlaç saati"))
    }

    @Test
    fun remindersOutsideWindowOrInactiveAreExcluded() {
        val out = ProactiveSuggestionEngine.suggest(
            projects = emptyList(),
            reminders = listOf(
                reminder(1, "geçmiş", now - 1),                                   // already passed
                reminder(2, "çok ileride", now + ProactiveSuggestionEngine.SOON_WINDOW_MS + 1),
                reminder(3, "kapalı", now + 1000, enabled = false),
                reminder(4, "tamamlandı", now + 1000, completed = true),
            ),
            now = now,
        )
        assertTrue(out.isEmpty())
    }

    @Test
    fun windowBoundariesAreInclusive() {
        val out = ProactiveSuggestionEngine.suggest(
            projects = emptyList(),
            reminders = listOf(
                reminder(1, "tam şimdi", now),
                reminder(2, "pencere sonu", now + ProactiveSuggestionEngine.SOON_WINDOW_MS),
            ),
            now = now,
        )
        assertEquals(2, out.size)
    }

    @Test
    fun remindersAreSortedSoonestFirst() {
        val out = ProactiveSuggestionEngine.suggest(
            projects = emptyList(),
            reminders = listOf(
                reminder(1, "geç", now + 5 * 60 * 60 * 1000L),
                reminder(2, "erken", now + 1 * 60 * 60 * 1000L),
            ),
            now = now,
        )
        assertEquals("reminder-2", out[0].id)
        assertEquals("reminder-1", out[1].id)
    }

    @Test
    fun projectWithOpenTasksBecomesOpenProjectSuggestion() {
        val out = ProactiveSuggestionEngine.suggest(
            projects = listOf(
                ProjectSnapshot(
                    projectId = 42,
                    name = "Ev taşıma",
                    openTasks = listOf("kutu al", "nakliyeci ara", "adres güncelle", "fatura taşı"),
                    updatedAt = now,
                ),
            ),
            reminders = emptyList(),
            now = now,
        )
        val projectSuggestion = out.first { it.action is SuggestionAction.OpenProject }
        assertEquals("project-42", projectSuggestion.id)
        assertEquals(42L, (projectSuggestion.action as SuggestionAction.OpenProject).projectId)
        assertTrue(projectSuggestion.title.contains("4 açık görev"))
        // detail shows only the first three tasks.
        assertEquals("kutu al; nakliyeci ara; adres güncelle", projectSuggestion.detail)
    }

    @Test
    fun projectsWithoutOpenTasksAreExcluded() {
        val out = ProactiveSuggestionEngine.suggest(
            projects = listOf(ProjectSnapshot(1, "Bitti", emptyList(), now)),
            reminders = emptyList(),
            now = now,
        )
        assertTrue(out.isEmpty())
    }

    @Test
    fun projectsSortedByMostRecentlyUpdated() {
        val out = ProactiveSuggestionEngine.suggest(
            projects = listOf(
                ProjectSnapshot(1, "eski", listOf("a"), updatedAt = now - 1000),
                ProjectSnapshot(2, "yeni", listOf("b"), updatedAt = now),
            ),
            reminders = emptyList(),
            now = now,
        )
        val projectIds = out.filter { it.action is SuggestionAction.OpenProject }
            .map { (it.action as SuggestionAction.OpenProject).projectId }
        assertEquals(listOf(2L, 1L), projectIds)
    }

    @Test
    fun proposesReminderForTopOpenTaskWhenNotAlreadyCovered() {
        val out = ProactiveSuggestionEngine.suggest(
            projects = listOf(ProjectSnapshot(1, "Ev", listOf("ampul al"), now)),
            reminders = emptyList(),
            now = now,
        )
        val propose = out.single { it.action is SuggestionAction.ProposeReminder }
        assertEquals("ampul al", (propose.action as SuggestionAction.ProposeReminder).title)
        assertTrue(propose.detail.contains("Onayın olmadan"))
    }

    @Test
    fun doesNotProposeReminderAlreadyCoveredByUpcomingReminder() {
        val out = ProactiveSuggestionEngine.suggest(
            projects = listOf(ProjectSnapshot(1, "Ev", listOf("ampul al"), now)),
            reminders = listOf(reminder(9, "Ampul AL bugün", now + 1000)),
            now = now,
        )
        assertTrue(out.none { it.action is SuggestionAction.ProposeReminder })
    }

    @Test
    fun resultIsCappedByLimit() {
        val projects = (1..10).map { ProjectSnapshot(it.toLong(), "P$it", listOf("task$it"), now + it) }
        val out = ProactiveSuggestionEngine.suggest(projects, emptyList(), now, limit = 3)
        assertEquals(3, out.size)
    }
}
