package com.niko.ai.intelligence.proactive

import com.niko.ai.domain.model.Reminder
import com.niko.ai.domain.proactive.ProjectSnapshot
import com.niko.ai.domain.proactive.Suggestion
import com.niko.ai.domain.proactive.SuggestionAction

/**
 * Builds proactive suggestions purely from explicitly stored data (4.0 §7): upcoming reminders
 * and open project tasks. It never invents tasks, and it only ever *proposes* a reminder — it
 * does not create anything. Pure and unit-tested.
 */
object ProactiveSuggestionEngine {

    const val SOON_WINDOW_MS = 24L * 60 * 60 * 1000

    fun suggest(
        projects: List<ProjectSnapshot>,
        reminders: List<Reminder>,
        now: Long,
        limit: Int = 6,
    ): List<Suggestion> {
        val out = mutableListOf<Suggestion>()

        // 1) Reminders coming up within the next 24h (enabled, not completed), soonest first.
        val upcoming = reminders
            .filter { it.enabled && !it.completed && it.triggerAtMillis in now..(now + SOON_WINDOW_MS) }
            .sortedBy { it.triggerAtMillis }
        for (r in upcoming) {
            out += Suggestion(
                id = "reminder-${r.id}",
                title = "Yaklaşan hatırlatıcı: ${r.title}",
                detail = "Önümüzdeki 24 saat içinde.",
                action = SuggestionAction.OpenReminders,
            )
        }

        // 2) Active projects that have open tasks, most recently updated first.
        val projectsWithTasks = projects
            .filter { it.openTasks.isNotEmpty() }
            .sortedByDescending { it.updatedAt }
        for (p in projectsWithTasks) {
            out += Suggestion(
                id = "project-${p.projectId}",
                title = "«${p.name}» projende ${p.openTasks.size} açık görev var",
                detail = p.openTasks.take(3).joinToString("; "),
                action = SuggestionAction.OpenProject(p.projectId),
            )
        }

        // 3) Propose (never create) a reminder for the top open task, unless an upcoming reminder
        //    already covers it.
        val topTask = projectsWithTasks.firstOrNull()?.openTasks?.firstOrNull()
        if (topTask != null && upcoming.none { it.title.contains(topTask, ignoreCase = true) }) {
            out += Suggestion(
                id = "propose-reminder",
                title = "«$topTask» için hatırlatıcı kurmak ister misin?",
                detail = "Onayın olmadan bir şey oluşturmam.",
                action = SuggestionAction.ProposeReminder(topTask),
            )
        }

        return out.distinctBy { it.id }.take(limit)
    }
}
