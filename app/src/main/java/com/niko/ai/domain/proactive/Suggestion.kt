package com.niko.ai.domain.proactive

/**
 * A lightweight snapshot of a project for the proactive engine — only explicitly stored data
 * (4.0 §7). No Android imports, so the engine stays unit-testable.
 */
data class ProjectSnapshot(
    val projectId: Long,
    val name: String,
    val openTasks: List<String>,
    val updatedAt: Long,
)

/**
 * What tapping a suggestion does. Every action is user-initiated; in particular a reminder is
 * only ever *proposed* here — the UI must get explicit confirmation before creating one, so Niko
 * never creates reminders on its own (4.0 §7).
 */
sealed interface SuggestionAction {
    data class OpenProject(val projectId: Long) : SuggestionAction
    data object OpenReminders : SuggestionAction
    data class ProposeReminder(val title: String) : SuggestionAction
}

data class Suggestion(
    val id: String,
    val title: String,
    val detail: String = "",
    val action: SuggestionAction,
)
