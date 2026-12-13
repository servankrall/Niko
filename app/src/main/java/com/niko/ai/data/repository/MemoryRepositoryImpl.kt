package com.niko.ai.data.repository

import com.niko.ai.core.keywords
import com.niko.ai.core.normalizeTr
import com.niko.ai.data.db.dao.MemoryDao
import com.niko.ai.domain.model.Memory
import com.niko.ai.domain.model.MemoryCategory
import com.niko.ai.domain.repository.MemoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MemoryRepositoryImpl(private val dao: MemoryDao) : MemoryRepository {

    override fun observeAll(): Flow<List<Memory>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun save(memory: Memory): Long {
        val now = System.currentTimeMillis()
        return dao.insert(memory.copy(createdAt = if (memory.id == 0L) now else memory.createdAt, updatedAt = now).toEntity())
    }

    override suspend fun update(memory: Memory) =
        dao.update(memory.copy(updatedAt = System.currentTimeMillis()).toEntity())

    override suspend fun delete(id: Long) = dao.deleteById(id)

    override suspend fun byCategory(category: MemoryCategory): List<Memory> =
        dao.byCategory(category.name).map { it.toDomain() }

    override suspend fun search(query: String, limit: Int): List<Memory> =
        dao.search(query.trim(), limit).map { it.toDomain() }

    override suspend fun recent(limit: Int): List<Memory> =
        dao.recent(limit).map { it.toDomain() }

    /**
     * Keyword-overlap relevance ranking. This is the local fallback the architecture uses
     * until a semantic/embedding retriever is added (Part 6); it needs no network.
     */
    override suspend fun findRelevant(text: String, limit: Int): List<Memory> {
        val terms = text.keywords()
        if (terms.isEmpty()) return emptyList()
        val candidates = dao.recent(200).map { it.toDomain() }
        return candidates
            .map { mem ->
                val haystack = (mem.title + " " + mem.content).normalizeTr()
                val score = terms.count { haystack.contains(it) } + if (mem.pinned) 1 else 0
                mem to score
            }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }
}
