package com.niko.ai.offline.tools

/**
 * Number playthings: Roman numerals (both ways) and writing a number out in Turkish words. Pure and
 * unit-tested. [fromRoman] validates by round-tripping, so malformed input like "IIII" returns null.
 */
object NumberFun {

    private val ROMAN = listOf(
        1000 to "M", 900 to "CM", 500 to "D", 400 to "CD",
        100 to "C", 90 to "XC", 50 to "L", 40 to "XL",
        10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I",
    )

    fun toRoman(n: Int): String? {
        if (n < 1 || n > 3999) return null
        var x = n
        val sb = StringBuilder()
        for ((value, symbol) in ROMAN) {
            while (x >= value) {
                sb.append(symbol)
                x -= value
            }
        }
        return sb.toString()
    }

    fun fromRoman(s: String): Int? {
        val map = mapOf('I' to 1, 'V' to 5, 'X' to 10, 'L' to 50, 'C' to 100, 'D' to 500, 'M' to 1000)
        val up = s.uppercase()
        if (up.isEmpty() || up.any { it !in map }) return null
        var total = 0
        var prev = 0
        for (c in up.reversed()) {
            val v = map.getValue(c)
            if (v < prev) total -= v else { total += v; prev = v }
        }
        // Reject malformed numerals (e.g. "IIII", "VX") by requiring a clean round-trip.
        return if (toRoman(total) == up) total else null
    }

    private val ONES = arrayOf("", "bir", "iki", "üç", "dört", "beş", "altı", "yedi", "sekiz", "dokuz")
    private val TENS = arrayOf("", "on", "yirmi", "otuz", "kırk", "elli", "altmış", "yetmiş", "seksen", "doksan")

    /** Writes 0..999,999,999,999 in Turkish words ("bin iki yüz otuz dört"). */
    fun toTurkishWords(n: Long): String? {
        if (n < 0 || n > 999_999_999_999L) return null
        if (n == 0L) return "sıfır"

        fun threeDigits(x: Int): String {
            val h = x / 100
            val t = (x % 100) / 10
            val o = x % 10
            val parts = mutableListOf<String>()
            if (h > 0) {
                if (h > 1) parts.add(ONES[h]) // "yüz", not "bir yüz"
                parts.add("yüz")
            }
            if (t > 0) parts.add(TENS[t])
            if (o > 0) parts.add(ONES[o])
            return parts.joinToString(" ")
        }

        val scales = listOf(1_000_000_000L to "milyar", 1_000_000L to "milyon", 1_000L to "bin")
        var rem = n
        val out = mutableListOf<String>()
        for ((scale, word) in scales) {
            val count = (rem / scale).toInt()
            if (count > 0) {
                if (scale == 1_000L && count == 1) {
                    out.add(word) // "bin", not "bir bin"
                } else {
                    out.add(threeDigits(count))
                    out.add(word)
                }
                rem %= scale
            }
        }
        if (rem > 0) out.add(threeDigits(rem.toInt()))
        return out.joinToString(" ").trim()
    }
}
