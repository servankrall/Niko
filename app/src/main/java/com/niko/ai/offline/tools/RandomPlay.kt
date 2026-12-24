package com.niko.ai.offline.tools

import kotlin.random.Random

/**
 * Small offline "fun" helpers: dice, coin flip, random number, pick-from-list. Pure, with an
 * injectable [Random] so the behavior is deterministic in tests (the executor passes a real
 * source). Inputs are clamped to sane ranges so a spoken "1000 zar" can't hang anything.
 */
object RandomPlay {

    fun rollDice(count: Int, sides: Int, rng: Random = Random.Default): List<Int> {
        val c = count.coerceIn(1, 20)
        val s = sides.coerceIn(2, 1000)
        return (1..c).map { rng.nextInt(1, s + 1) }
    }

    /** true = "yazı", false = "tura". */
    fun flipCoin(rng: Random = Random.Default): Boolean = rng.nextBoolean()

    fun pickNumber(min: Int, max: Int, rng: Random = Random.Default): Int {
        val lo = minOf(min, max)
        val hi = maxOf(min, max)
        return if (lo == hi) lo else rng.nextInt(lo, hi + 1)
    }

    fun chooseFrom(options: List<String>, rng: Random = Random.Default): String? {
        val clean = options.map { it.trim() }.filter { it.isNotBlank() }
        return if (clean.isEmpty()) null else clean[rng.nextInt(clean.size)]
    }
}
