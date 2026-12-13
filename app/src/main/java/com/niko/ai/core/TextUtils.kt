package com.niko.ai.core

import java.text.Normalizer
import java.util.Locale

val TURKISH: Locale = Locale("tr", "TR")

/** Lower-cases using Turkish rules (handles İ/ı) then strips accents for robust matching. */
fun String.normalizeTr(): String {
    val lower = this.lowercase(TURKISH)
    val decomposed = Normalizer.normalize(lower, Normalizer.Form.NFD)
    return decomposed.replace(Regex("\\p{Mn}+"), "")
        .replace('ı', 'i')
        .replace('ş', 's')
        .replace('ğ', 'g')
        .replace('ç', 'c')
        .replace('ö', 'o')
        .replace('ü', 'u')
        .trim()
}

/** Simple keyword tokenizer for the keyword-retrieval memory fallback. */
fun String.keywords(): List<String> =
    normalizeTr()
        .split(Regex("[^a-z0-9]+"))
        .filter { it.length >= 3 }
        .distinct()
