package com.niko.ai.offline.tools

import java.time.LocalDate
import java.time.Period

/**
 * Body-mass index and age from a birth date. Pure and unit-tested; the "today" date is a parameter
 * (the executor passes the device clock) so results are deterministic. BMI categories use the
 * standard WHO thresholds, labelled in Turkish.
 */
object HealthCalc {

    data class Bmi(val value: Double, val category: String)

    fun bmi(weightKg: Double, heightCm: Double): Bmi? {
        if (weightKg <= 0 || heightCm <= 0) return null
        val m = heightCm / 100.0
        val value = weightKg / (m * m)
        val category = when {
            value < 18.5 -> "zayıf"
            value < 25.0 -> "normal"
            value < 30.0 -> "fazla kilolu"
            else -> "obez"
        }
        return Bmi(value, category)
    }

    fun ageInYears(birth: LocalDate, today: LocalDate): Int? {
        if (birth.isAfter(today)) return null
        return Period.between(birth, today).years
    }
}
