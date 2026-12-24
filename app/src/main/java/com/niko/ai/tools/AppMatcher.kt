package com.niko.ai.tools

import com.niko.ai.core.normalizeTr

/** A launchable app discovered on the device: its display label and package name. */
data class InstalledApp(val label: String, val packageName: String)

/**
 * Picks the installed app whose label best matches a name the user spoke ("Trendyol'u aç" ->
 * the Trendyol app). Pure and Turkish-aware (via [normalizeTr]), so it is unit-tested without a
 * device. Conservative: returns null unless a reasonably confident match exists, so the caller can
 * say honestly "I couldn't find that app" instead of opening the wrong one.
 */
object AppMatcher {

    /** Minimum score to accept a match; below this we return null (substring-level similarity). */
    private const val THRESHOLD = 55

    fun bestMatch(spokenName: String, apps: List<InstalledApp>): InstalledApp? {
        val q = spokenName.normalizeTr()
        if (q.length < 2 || apps.isEmpty()) return null

        var best: InstalledApp? = null
        var bestScore = 0
        for (app in apps) {
            val label = app.label.normalizeTr()
            if (label.isEmpty()) continue
            val score = scoreOf(q, label)
            if (score > bestScore) {
                bestScore = score
                best = app
            }
        }
        return if (bestScore >= THRESHOLD) best else null
    }

    private fun scoreOf(q: String, label: String): Int = when {
        label == q -> 100
        label.startsWith(q) -> 85
        q.startsWith(label) && label.length >= 3 -> 78
        label.contains(q) && q.length >= 3 -> 65
        q.contains(label) && label.length >= 3 -> 60
        else -> tokenOverlap(q, label)
    }

    private fun tokenOverlap(a: String, b: String): Int {
        val at = tokens(a)
        val bt = tokens(b)
        if (at.isEmpty() || bt.isEmpty()) return 0
        val shared = at.count { it in bt }
        // Token-only overlap stays below THRESHOLD on its own; it only breaks ties among near matches.
        return if (shared > 0) 35 + shared * 5 else 0
    }

    private fun tokens(s: String): Set<String> =
        s.split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }.toSet()
}
