package com.niko.ai.data.repository

import com.niko.ai.data.db.dao.ProjectDao
import com.niko.ai.data.db.dao.ProjectEntryDao
import com.niko.ai.domain.model.Project
import com.niko.ai.domain.model.ProjectDetail
import com.niko.ai.domain.model.ProjectEntry
import com.niko.ai.domain.model.ProjectEntryType
import com.niko.ai.domain.repository.ProjectRepository
import com.niko.ai.intelligence.memory.ProjectMatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ProjectRepositoryImpl(
    private val projectDao: ProjectDao,
    private val entryDao: ProjectEntryDao,
) : ProjectRepository {

    override fun observeProjects(): Flow<List<Project>> =
        projectDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeEntries(projectId: Long): Flow<List<ProjectEntry>> =
        entryDao.observeForProject(projectId).map { list -> list.map { it.toDomain() } }

    override suspend fun all(): List<Project> = projectDao.all().map { it.toDomain() }

    override suspend fun get(id: Long): Project? = projectDao.byId(id)?.toDomain()

    override suspend fun detail(id: Long): ProjectDetail? {
        val project = projectDao.byId(id)?.toDomain() ?: return null
        val entries = entryDao.forProject(id).map { it.toDomain() }
        return ProjectDetail(project, entries)
    }

    override suspend fun mostRecentActive(): Project? = projectDao.mostRecentActive()?.toDomain()

    override suspend fun findByName(query: String): Project? = ProjectMatcher.bestMatch(query, all())

    override suspend fun create(name: String, description: String): Long {
        val now = System.currentTimeMillis()
        return projectDao.insert(
            Project(name = name.trim(), description = description.trim(), createdAt = now, updatedAt = now).toEntity(),
        )
    }

    override suspend fun update(project: Project) =
        projectDao.update(project.copy(updatedAt = System.currentTimeMillis()).toEntity())

    override suspend fun delete(id: Long) {
        entryDao.deleteForProject(id)
        projectDao.deleteById(id)
    }

    override suspend fun addEntry(projectId: Long, type: ProjectEntryType, content: String): Long {
        val now = System.currentTimeMillis()
        val id = entryDao.insert(
            ProjectEntry(projectId = projectId, type = type, content = content.trim(), createdAt = now).toEntity(),
        )
        projectDao.touch(projectId, now)
        return id
    }

    override suspend fun setTaskDone(entryId: Long, done: Boolean) = entryDao.setDone(entryId, done)

    override suspend fun deleteEntry(entryId: Long) = entryDao.deleteById(entryId)
}
