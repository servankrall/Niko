package com.niko.ai.offline.tools

import kotlin.math.sqrt

/**
 * Everyday math beyond the basic calculator: percentages, square root, powers, factorial and
 * averages. Pure and fully unit-tested; returns null for undefined cases (e.g. percent of zero,
 * square root of a negative) so the caller can answer honestly instead of showing NaN.
 */
object MathExtras {

    fun percentOf(whole: Double, percent: Double): Double = whole * percent / 100.0

    fun whatPercent(part: Double, whole: Double): Double? =
        if (whole == 0.0) null else part / whole * 100.0

    fun percentChange(from: Double, to: Double): Double? =
        if (from == 0.0) null else (to - from) / from * 100.0

    fun squareRoot(x: Double): Double? = if (x < 0) null else sqrt(x)

    fun power(base: Double, exponent: Double): Double = Math.pow(base, exponent)

    fun factorial(n: Int): Long? {
        if (n < 0 || n > 20) return null // 20! is the largest that fits in a Long
        var result = 1L
        for (i in 2..n) result *= i
        return result
    }

    fun average(values: List<Double>): Double? =
        if (values.isEmpty()) null else values.sum() / values.size
}
