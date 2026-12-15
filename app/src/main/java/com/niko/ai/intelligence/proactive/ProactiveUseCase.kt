package com.niko.ai.intelligence.proactive

import com.niko.ai.domain.model.ProjectStatus
import com.niko.ai.domain.proactive.ProjectSnapshot
import com.niko.ai.domain.proactive.Suggestion
import com.niko.ai.domain.repository.ProjectRepository
import com.niko.ai.domain.repository.ReminderRepository

/**
 * Gathers the stored data the [ProactiveSuggestionEngine] needs (active projects' open tasks and
 * active reminders) and returns the suggestions. Reads only; creates nothing (4.0 §7).
 */
class ProactiveUseCase(
    private val projectRepository: ProjectRepository,
    private val reminderRepository: ReminderRepository,
) {

    suspend fun current(now: Long = System.currentTimeMillis()): List<Suggestion> {
        val snapshots = projectRepository.all()
            .filter { it.status == ProjectStatus.ACTIVE }
            .map { project ->
                val detail = projectRepository.detail(project.id)
                ProjectSnapshot(
                    projectId = project.id,
                    name = project.name,
                    openTasks = detail?.openTasks?.map { it.content } ?: emptyList(),
                    updatedAt = project.updatedAt,
                )
            }
        val reminders = reminderRepository.active()
        return ProactiveSuggestionEngine.suggest(snapshots, reminders, now)
    }
}
