package com.niko.ai.voice

import com.niko.ai.core.normalizeTr

/**
 * Pure, side-effect-free detector for the "Hey Niko" wake phrase. Kept separate from the service
 * so its reliability can be unit-tested (see WakeWordMatcherTest).
 *
 * Goal: catch the phrase and common Turkish mishearings of "Niko" while avoiding obvious
 * false positives (e.g. "Nikon"). We err slightly toward catching, because a missed wake is
 * worse for the user than a rare false trigger (which the service rate-limits with a cooldown).
 */
object WakeWordMatcher {

    /** Full-phrase forms (robust to surrounding words), already accent/space normalized. */
    private val phrases = listOf(
        "hey niko", "hey niku", "hey nico", "hey neko", "hey nigo", "hey niyo",
        "hey nicko", "heyniko", "ey niko", "hay niko",
    )

    /** Exact single-token forms accepted as the name. */
    private val exactTokens = setOf(
        "niko", "niku", "nico", "neko", "nigo", "niyo", "nikoo", "niiko", "nikko", "nicko",
    )

    /** Returns true if any recognizer alternative contains the wake phrase. */
    fun matchesAny(alternatives: List<String>): Boolean = alternatives.any { matches(it) }

    fun matches(raw: String): Boolean {
        val n = raw.normalizeTr()
        if (n.isBlank()) return false
        if (phrases.any { n.contains(it) }) return true

        val tokens = n.split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }
        for (t in tokens) {
            if (t in exactTokens) return true
            // Fuzzy only for short tokens that start with 'n', so 5+ letter words like
            // "nikon" are not swept in. Edit distance 1 covers niku/nico/neko/niyo/nik…
            if (t.length in 3..4 && t[0] == 'n' && levenshtein(t, "niko") <= 1) return true
        }
        return false
    }

    private fun levenshtein(a: String, b: String): Int {
        val m = a.length
        val n = b.length
        if (m == 0) return n
        if (n == 0) return m
        var prev = IntArray(n + 1) { it }
        var curr = IntArray(n + 1)
        for (i in 1..m) {
            curr[0] = i
            for (j in 1..n) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(
                    curr[j - 1] + 1,
                    prev[j] + 1,
                    prev[j - 1] + cost,
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[n]
    }
}
