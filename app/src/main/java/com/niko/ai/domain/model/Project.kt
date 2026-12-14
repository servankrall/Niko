package com.niko.ai.domain.model

/** Lifecycle status of a project in the Smart Project Manager (Part / 4.0 §4). */
enum class ProjectStatus { ACTIVE, PAUSED, DONE }

/** The kind of entry recorded against a project. */
enum class ProjectEntryType {
    STAGE,           // a development stage / milestone
    DECISION,        // an important decision taken
    TASK,            // a task (see [ProjectEntry.done])
    NOTE,            // a free note
    SESSION_SUMMARY, // a summary of a working session
}

/**
 * A user project Niko can track across sessions: description, development stages, decisions,
 * done/open tasks and per-session summaries. Multiple independent projects are supported.
 */
data class Project(
    val id: Long = 0,
    val name: String,
    val description: String = "",
    val status: ProjectStatus = ProjectStatus.ACTIVE,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

data class ProjectEntry(
    val id: Long = 0,
    val projectId: Long,
    val type: ProjectEntryType,
    val content: String,
    val done: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

/** A project together with its entries, used for the detail view and for grounding Niko. */
data class ProjectDetail(
    val project: Project,
    val entries: List<ProjectEntry>,
) {
    val openTasks: List<ProjectEntry> get() = entries.filter { it.type == ProjectEntryType.TASK && !it.done }
    val doneTasks: List<ProjectEntry> get() = entries.filter { it.type == ProjectEntryType.TASK && it.done }
    val stages: List<ProjectEntry> get() = entries.filter { it.type == ProjectEntryType.STAGE }
    val decisions: List<ProjectEntry> get() = entries.filter { it.type == ProjectEntryType.DECISION }
    val lastSessionSummary: ProjectEntry?
        get() = entries.filter { it.type == ProjectEntryType.SESSION_SUMMARY }.maxByOrNull { it.createdAt }
}
