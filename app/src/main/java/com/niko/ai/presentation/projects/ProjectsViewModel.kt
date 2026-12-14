package com.niko.ai.presentation.projects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niko.ai.di.AppContainer
import com.niko.ai.domain.model.Project
import com.niko.ai.domain.model.ProjectEntry
import com.niko.ai.domain.model.ProjectEntryType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Backs the Smart Project Manager screens (4.0 §4). All data comes from [ProjectRepository];
 * nothing here invents projects, stages, decisions, tasks or summaries — the UI only ever shows
 * what was explicitly stored.
 */
class ProjectsViewModel(private val container: AppContainer) : ViewModel() {

    val projects: StateFlow<List<Project>> =
        container.projectRepository.observeProjects()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Live view of a single project (null if it was deleted). */
    fun projectFlow(id: Long): Flow<Project?> =
        container.projectRepository.observeProjects().map { list -> list.firstOrNull { it.id == id } }

    /** Live entries for a project, newest-first ordering handled by the DAO. */
    fun entriesFlow(id: Long): Flow<List<ProjectEntry>> =
        container.projectRepository.observeEntries(id)

    fun create(name: String, description: String) {
        val n = name.trim()
        if (n.isEmpty()) return
        viewModelScope.launch { container.projectRepository.create(n, description.trim()) }
    }

    fun updateProject(project: Project) {
        viewModelScope.launch { container.projectRepository.update(project) }
    }

    fun deleteProject(id: Long) {
        viewModelScope.launch { container.projectRepository.delete(id) }
    }

    fun addEntry(projectId: Long, type: ProjectEntryType, content: String) {
        val c = content.trim()
        if (c.isEmpty()) return
        viewModelScope.launch { container.projectRepository.addEntry(projectId, type, c) }
    }

    fun setTaskDone(entryId: Long, done: Boolean) {
        viewModelScope.launch { container.projectRepository.setTaskDone(entryId, done) }
    }

    fun deleteEntry(entryId: Long) {
        viewModelScope.launch { container.projectRepository.deleteEntry(entryId) }
    }
}
