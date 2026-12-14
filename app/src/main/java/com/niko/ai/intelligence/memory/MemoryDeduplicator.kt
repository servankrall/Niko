package com.niko.ai.intelligence.memory

import com.niko.ai.core.normalizeTr
import com.niko.ai.domain.model.Memory

/**
 * Detects near-duplicate memories (4.0 §1, "duplicate memory detection") so Niko updates an
 * existing memory instead of piling up repeats. Pure and unit-tested.
 *
 * Similarity = Jaccard overlap of normalized word sets, with a shortcut for containment
 * (one text fully contained in the other), scoped to the same category.
 */
object MemoryDeduplicator {

    const val DEFAULT_THRESHOLD = 0.6

    /** Returns an existing memory considered a duplicate of [candidate], or null. */
    fun findDuplicate(
        candidate: Memory,
        existing: List<Memory>,
        threshold: Double = DEFAULT_THRESHOLD,
    ): Memory? {
        val candWords = words(candidate.title + " " + candidate.content)
        if (candWords.isEmpty()) return null
        return existing
            .asSequence()
            .filter { it.id != candidate.id && it.category == candidate.category }
            .map { it to similarity(candWords, words(it.title + " " + it.content)) }
            .filter { it.second >= threshold }
            .maxByOrNull { it.second }
            ?.first
    }

    fun similarity(a: Set<String>, b: Set<String>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val intersection = a.count { it in b }
        if (intersection == 0) return 0.0
        // Containment shortcut: a short memory fully inside a longer one is a duplicate.
        val smaller = minOf(a.size, b.size)
        if (intersection == smaller) return 1.0
        val union = a.size + b.size - intersection
        return intersection.toDouble() / union.toDouble()
    }

    private fun words(text: String): Set<String> =
        text.normalizeTr()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 }
            .toSet()
}
