package com.niko.ai.offline

/**
 * Pure, testable extraction helpers for device-action commands (durations, phone numbers, message
 * bodies). Kept separate from the Android intent layer so the tricky parsing is covered by unit
 * tests. All input here is already accent/case-folded by the caller unless stated otherwise.
 */
object ActionParse {

    /** Sums a spoken duration into seconds: "10 dakika", "2 saat", "1 saat 30 dakika", "90 saniye". */
    fun durationToSeconds(normalized: String): Int? {
        var total = 0
        var found = false
        Regex("(\\d+)\\s*saat").find(normalized)?.let { total += it.groupValues[1].toInt() * 3600; found = true }
        Regex("(\\d+)\\s*(?:dakika|dk)").find(normalized)?.let { total += it.groupValues[1].toInt() * 60; found = true }
        Regex("(\\d+)\\s*(?:saniye|sn)").find(normalized)?.let { total += it.groupValues[1].toInt(); found = true }
        return if (found && total > 0) total else null
    }

    /** Pulls a phone-number-like run out of the raw text; returns digits (with a leading +), or null. */
    fun phoneNumberIn(raw: String): String? {
        val m = Regex("\\+?\\d[\\d\\s\\-()]{4,}\\d").find(raw) ?: return null
        val cleaned = buildString {
            for (ch in m.value) if (ch.isDigit() || ch == '+') append(ch)
        }
        return if (cleaned.count { it.isDigit() } >= 5) cleaned else null
    }

    /** The text after the first ":" (the message/body), trimmed; null if there is none. */
    fun bodyAfterColon(raw: String): String? =
        if (raw.contains(':')) raw.substringAfter(':').trim().ifBlank { null } else null

    // Longest / apostrophe-first so "ali'yi" loses "'yi" (not just "yi") before the plain suffixes.
    private val accusativeSuffixes = listOf("'yi", "'yı", "'yu", "'yü", "'i", "'ı", "'u", "'ü", "yi", "yı", "yu", "yü", "i", "ı", "u", "ü")

    /** Light trim of a Turkish accusative suffix so "ali'yi"/"annemi" match contacts better. */
    fun stripAccusative(name: String): String {
        val trimmed = name.trim()
        for (s in accusativeSuffixes) {
            if (trimmed.length > s.length + 1 && trimmed.endsWith(s)) {
                return trimmed.dropLast(s.length).trimEnd('\'')
            }
        }
        return trimmed.trimEnd('\'')
    }

    // Longest / apostrophe-first so "ahmet'in" loses "'in" (not just "in") before the plain suffixes.
    private val genitiveSuffixes = listOf(
        "'nin", "'nın", "'nun", "'nün", "'in", "'ın", "'un", "'ün",
        "nin", "nın", "nun", "nün", "in", "ın", "un", "ün",
    )

    private val contactFillers = Regex(
        "(?i)\\b(kişi|kisi|rehbere|rehber|ekle|kaydet|olarak|numara|numarası|numarasını|numarayı|" +
            "diye|adıyla|adiyla|yeni)\\b",
    )

    /** Extracts a contact name from "kişi ekle: Ahmet 0555..." by stripping phone runs + keywords. */
    fun contactNameFrom(raw: String): String {
        var s = if (raw.contains(':')) raw.substringAfter(':') else raw
        s = s.replace(Regex("\\+?[0-9][0-9 ()\\-]{3,}[0-9]"), " ") // remove phone-like runs
        s = s.replace(contactFillers, " ")
        return s.replace(":", " ").trim().replace(Regex("\\s+"), " ")
    }

    /** Light trim of a Turkish genitive suffix so "Ahmet'in"/"annemin" match contacts better. */
    fun stripGenitive(name: String): String {
        val trimmed = name.trim()
        for (s in genitiveSuffixes) {
            if (trimmed.length > s.length + 1 && trimmed.endsWith(s)) {
                return trimmed.dropLast(s.length).trimEnd('\'')
            }
        }
        return trimmed.trimEnd('\'')
    }
}
