package com.niko.ai.offline.tools

/**
 * Offline unit conversion (length, mass, time, data, temperature). Pure and deterministic, so it
 * runs with no network, no key, and is fully unit-tested. [convert] returns null when the two units
 * belong to different dimensions (or are unknown), so the caller can answer honestly.
 */
object UnitConverter {

    private data class U(val dim: String, val factor: Double)

    // Linear units carry a factor to their dimension's base; temperature is handled specially.
    private val units: Map<String, U> = buildMap {
        // length — base metre
        listOf("km", "kilometre").forEach { put(it, U("len", 1000.0)) }
        listOf("m", "metre").forEach { put(it, U("len", 1.0)) }
        listOf("cm", "santimetre").forEach { put(it, U("len", 0.01)) }
        listOf("mm", "milimetre").forEach { put(it, U("len", 0.001)) }
        put("mil", U("len", 1609.344))
        listOf("inc", "inch", "parmak").forEach { put(it, U("len", 0.0254)) }
        listOf("fit", "feet", "foot").forEach { put(it, U("len", 0.3048)) }
        put("yarda", U("len", 0.9144))
        // mass — base gram
        listOf("kg", "kilo", "kilogram").forEach { put(it, U("mas", 1000.0)) }
        listOf("g", "gram").forEach { put(it, U("mas", 1.0)) }
        listOf("mg", "miligram").forEach { put(it, U("mas", 0.001)) }
        put("ton", U("mas", 1_000_000.0))
        listOf("libre", "pound", "lb").forEach { put(it, U("mas", 453.59237)) }
        listOf("ons", "ounce", "oz").forEach { put(it, U("mas", 28.349523)) }
        // time — base second
        listOf("saniye", "sn").forEach { put(it, U("tim", 1.0)) }
        listOf("dakika", "dk").forEach { put(it, U("tim", 60.0)) }
        put("saat", U("tim", 3600.0))
        put("gun", U("tim", 86_400.0))
        put("hafta", U("tim", 604_800.0))
        // digital storage — base byte (binary)
        listOf("bayt", "byte").forEach { put(it, U("dat", 1.0)) }
        listOf("kb", "kilobayt").forEach { put(it, U("dat", 1024.0)) }
        listOf("mb", "megabayt").forEach { put(it, U("dat", 1_048_576.0)) }
        listOf("gb", "gigabayt").forEach { put(it, U("dat", 1_073_741_824.0)) }
        listOf("tb", "terabayt").forEach { put(it, U("dat", 1_099_511_627_776.0)) }
        // temperature — factor encodes the scale (0=C, 1=F, 2=K)
        listOf("santigrat", "celsius", "selsius").forEach { put(it, U("tmp", 0.0)) }
        put("fahrenheit", U("tmp", 1.0))
        put("kelvin", U("tmp", 2.0))
    }

    fun knows(token: String): Boolean = units.containsKey(token)

    fun convert(value: Double, from: String, to: String): Double? {
        val f = units[from] ?: return null
        val t = units[to] ?: return null
        if (f.dim != t.dim) return null
        if (f.dim == "tmp") return convertTemperature(value, f.factor, t.factor)
        return value * f.factor / t.factor
    }

    private fun convertTemperature(value: Double, from: Double, to: Double): Double {
        val celsius = when (from) {
            1.0 -> (value - 32.0) * 5.0 / 9.0
            2.0 -> value - 273.15
            else -> value
        }
        return when (to) {
            1.0 -> celsius * 9.0 / 5.0 + 32.0
            2.0 -> celsius + 273.15
            else -> celsius
        }
    }
}
