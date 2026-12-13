package com.niko.ai.offline

/**
 * A tiny, safe arithmetic evaluator (recursive descent). Supports + - * / and parentheses
 * with decimals. No reflection, no code execution — only numbers and operators are read.
 */
object Calculator {

    fun tryEvaluate(raw: String): Double? {
        val cleaned = raw
            .replace(',', '.')
            .replace('x', '*')
            .replace('×', '*')
            .replace('÷', '/')
            .filter { it.isDigit() || it in "+-*/(). " }
            .trim()
        if (cleaned.isBlank()) return null
        if (!cleaned.any { it.isDigit() }) return null
        return runCatching { Parser(cleaned).parse() }.getOrNull()?.takeIf { it.isFinite() }
    }

    private class Parser(private val s: String) {
        private var pos = 0

        fun parse(): Double {
            val v = expr()
            skipWs()
            if (pos < s.length) throw IllegalArgumentException("trailing input")
            return v
        }

        private fun expr(): Double {
            var value = term()
            while (true) {
                skipWs()
                when (peek()) {
                    '+' -> { pos++; value += term() }
                    '-' -> { pos++; value -= term() }
                    else -> return value
                }
            }
        }

        private fun term(): Double {
            var value = factor()
            while (true) {
                skipWs()
                when (peek()) {
                    '*' -> { pos++; value *= factor() }
                    '/' -> { pos++; value /= factor() }
                    else -> return value
                }
            }
        }

        private fun factor(): Double {
            skipWs()
            when (peek()) {
                '(' -> {
                    pos++
                    val v = expr()
                    skipWs()
                    if (peek() == ')') pos++ else throw IllegalArgumentException("missing )")
                    return v
                }
                '-' -> { pos++; return -factor() }
                '+' -> { pos++; return factor() }
            }
            return number()
        }

        private fun number(): Double {
            skipWs()
            val start = pos
            while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
            if (pos == start) throw IllegalArgumentException("number expected")
            return s.substring(start, pos).toDouble()
        }

        private fun peek(): Char = if (pos < s.length) s[pos] else '\u0000'
        private fun skipWs() { while (pos < s.length && s[pos] == ' ') pos++ }
    }
}
