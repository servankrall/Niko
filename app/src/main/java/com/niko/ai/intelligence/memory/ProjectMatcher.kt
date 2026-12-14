package com.niko.ai.intelligence.memory

import com.niko.ai.core.keywords
import com.niko.ai.core.normalizeTr
import com.niko.ai.domain.model.Project

/**
 * Fuzzy matching of a spoken phrase to a project by name (4.0 §4/§8). Turkish inflection means
 * exact token equality is too strict ("oyunuma" vs "oyun"), so we also match on a shared prefix.
 * Pure and unit-tested. Returns null when nothing matches well enough — the caller then falls
 * back to the most recent active project rather than guessing.
 */
object ProjectMatcher {

    fun bestMatch(query: String, projects: List<Project>): Project? {
        if (projects.isEmpty()) return null
        val qNorm = query.normalizeTr()
        if (qNorm.isBlank()) return null

        // Strong signal: a project's (normalized) name appears inside the phrase, or vice versa.
        projects.firstOrNull { p ->
            val n = p.name.normalizeTr()
            n.length >= 3 && (qNorm.contains(n) || n.contains(qNorm))
        }?.let { return it }

        // Otherwise score by fuzzy token overlap (shared 4+ char prefix counts as a match).
        val qTerms = query.keywords()
        if (qTerms.isEmpty()) return null
        val scored = projects
            .map { it to tokenOverlap(qTerms, it.name.keywords()) }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }
        return scored?.first
    }

    private fun tokenOverlap(queryTerms: List<String>, nameTerms: List<String>): Int =
        queryTerms.count { q -> nameTerms.any { tokensMatch(q, it) } }

    private fun tokensMatch(a: String, b: String): Boolean {
        if (a == b) return true
        return commonPrefixLength(a, b) >= 4
    }

    private fun commonPrefixLength(a: String, b: String): Int {
        val max = minOf(a.length, b.length)
        var i = 0
        while (i < max && a[i] == b[i]) i++
        return i
    }
}
