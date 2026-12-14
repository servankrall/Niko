package com.niko.ai.data.repository

import com.niko.ai.data.db.dao.MemoryDao
import com.niko.ai.domain.model.Memory
import com.niko.ai.domain.model.MemoryCategory
import com.niko.ai.domain.repository.MemoryRepository
import com.niko.ai.intelligence.memory.MemoryDeduplicator
import com.niko.ai.intelligence.memory.MemoryRanker
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MemoryRepositoryImpl(private val dao: MemoryDao) : MemoryRepository {

    override fun observeAll(): Flow<List<Memory>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun save(memory: Memory): Long {
        val now = System.currentTimeMillis()
        return dao.insert(
            memory.copy(
                createdAt = if (memory.id == 0L) now else memory.createdAt,
                updatedAt = now,
            ).toEntity(),
        )
    }

    override suspend fun saveSmart(memory: Memory): Long {
        val existing = dao.byCategory(memory.category.name).map { it.toDomain() }
        val duplicate = MemoryDeduplicator.findDuplicate(memory, existing)
        if (duplicate == null) return save(memory)
        // Merge into the existing memory instead of creating a repeat.
        val richerContent = if (memory.content.length > duplicate.content.length) memory.content else duplicate.content
        val merged = duplicate.copy(
            title = duplicate.title.ifBlank { memory.title },
            content = richerContent,
            importance = maxOf(duplicate.importance, memory.importance),
            pinned = duplicate.pinned || memory.pinned,
            projectId = memory.projectId ?: duplicate.projectId,
            updatedAt = System.currentTimeMillis(),
        )
        dao.update(merged.toEntity())
        return duplicate.id
    }

    override suspend fun update(memory: Memory) =
        dao.update(memory.copy(updatedAt = System.currentTimeMillis()).toEntity())

    override suspend fun delete(id: Long) = dao.deleteById(id)

    override suspend fun byCategory(category: MemoryCategory): List<Memory> =
        dao.byCategory(category.name).map { it.toDomain() }

    override suspend fun byProject(projectId: Long): List<Memory> =
        dao.byProject(projectId).map { it.toDomain() }

    override suspend fun search(query: String, limit: Int): List<Memory> =
        dao.search(query.trim(), limit).map { it.toDomain() }

    override suspend fun recent(limit: Int): List<Memory> =
        dao.recent(limit).map { it.toDomain() }

    /**
     * Relevance ranking via [MemoryRanker] (keyword overlap + importance + recency + category).
     * Local and network-free; the semantic-ready fallback the architecture uses (4.0 §1).
     */
    override suspend fun findRelevant(text: String, limit: Int): List<Memory> {
        val candidates = dao.recent(200).map { it.toDomain() }
        return MemoryRanker.rank(text, candidates, limit)
    }
}
