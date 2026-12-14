package com.niko.ai.intelligence.memory

import com.niko.ai.core.keywords
import com.niko.ai.core.normalizeTr
import com.niko.ai.domain.model.Memory
import com.niko.ai.domain.model.MemoryCategory

/**
 * Pure relevance ranking for the memory engine (4.0 §1, "semantic retrieval" — keyword/token
 * based, no network, no embeddings). Combines query-term overlap with the memory's importance,
 * recency and category so the right things surface first. Unit-tested.
 */
object MemoryRanker {

    fun rank(
        query: String,
        candidates: List<Memory>,
        limit: Int = 5,
        now: Long = System.currentTimeMillis(),
    ): List<Memory> {
        val terms = query.keywords()
        if (terms.isEmpty()) {
            return candidates
                .sortedWith(compareByDescending<Memory> { it.effectiveImportance }.thenByDescending { it.updatedAt })
                .take(limit)
        }
        return candidates
            .map { it to score(terms, it, now) }
            .filter { it.second > 0.0 }
            .sortedWith(compareByDescending<Pair<Memory, Double>> { it.second }.thenByDescending { it.first.updatedAt })
            .take(limit)
            .map { it.first }
    }

    /** Visible for testing: the composite score of one memory against the query [terms]. */
    fun score(terms: List<String>, memory: Memory, now: Long): Double {
        val title = memory.title.normalizeTr()
        val content = memory.content.normalizeTr()
        var overlap = 0.0
        for (t in terms) {
            when {
                title.contains(t) -> overlap += 2.0 // a hit in the title is a stronger signal
                content.contains(t) -> overlap += 1.0
            }
        }
        if (overlap <= 0.0) return 0.0
        return overlap + importanceBonus(memory) + recencyBonus(now - memory.updatedAt) + categoryBonus(memory.category)
    }

    private fun importanceBonus(memory: Memory): Double = memory.effectiveImportance * 0.5

    private fun recencyBonus(ageMs: Long): Double {
        val days = ageMs / 86_400_000.0
        return when {
            days <= 1 -> 1.0
            days <= 7 -> 0.6
            days <= 30 -> 0.3
            else -> 0.0
        }
    }

    private fun categoryBonus(category: MemoryCategory): Double = when (category) {
        MemoryCategory.PROFILE, MemoryCategory.PREFERENCE, MemoryCategory.PROJECT, MemoryCategory.GOAL -> 0.5
        else -> 0.0
    }
}
