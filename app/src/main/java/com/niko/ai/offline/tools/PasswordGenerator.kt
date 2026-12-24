package com.niko.ai.offline.tools

import kotlin.random.Random

/**
 * Offline strong-password generator. Pure, with an injectable [Random] (the executor passes a
 * cryptographically strong source; tests pass a seeded one for determinism). Avoids look-alike
 * characters (0/O, 1/l/I) and guarantees at least one lower-case, upper-case and digit.
 */
object PasswordGenerator {

    private const val LOWER = "abcdefghijkmnpqrstuvwxyz"
    private const val UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val DIGITS = "23456789"
    private const val SYMBOLS = "!@#\$%&*?-_+"

    fun generate(length: Int, useSymbols: Boolean = true, rng: Random = Random.Default): String {
        val len = length.coerceIn(6, 64)
        val pool = LOWER + UPPER + DIGITS + if (useSymbols) SYMBOLS else ""

        // Guarantee variety: start with one of each required class, then fill and shuffle.
        val required = mutableListOf(
            LOWER[rng.nextInt(LOWER.length)],
            UPPER[rng.nextInt(UPPER.length)],
            DIGITS[rng.nextInt(DIGITS.length)],
        )
        if (useSymbols) required.add(SYMBOLS[rng.nextInt(SYMBOLS.length)])

        val rest = (required.size until len).map { pool[rng.nextInt(pool.length)] }
        return (required + rest).shuffled(rng).joinToString("")
    }
}
