package com.niko.ai.offline.tools

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Offline date math: how many days until a date, and what date falls N days out. Pure — the caller
 * passes "today" (the executor uses the device clock; tests use a fixed date), so results are
 * deterministic and unit-tested. Turkish month/day names are built in, not locale-dependent.
 */
object DateCalc {

    val MONTHS_TR = listOf(
        "Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
        "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık",
    )

    private val WEEKDAYS_TR = listOf(
        "Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi", "Pazar",
    )

    /** Days from [today] to the next occurrence of [month]/[day] (0 if it is today, else 1..365). */
    fun daysUntilNext(today: LocalDate, month: Int, day: Int): Long? {
        if (month !in 1..12) return null
        val maxDay = runCatching { java.time.YearMonth.of(today.year, month).lengthOfMonth() }.getOrElse { return null }
        if (day !in 1..maxDay) return null
        var target = LocalDate.of(today.year, month, day)
        if (target.isBefore(today)) target = target.plusYears(1)
        return ChronoUnit.DAYS.between(today, target)
    }

    fun dateAfter(today: LocalDate, days: Long): LocalDate = today.plusDays(days)

    /** "25 Aralık 2026, Cuma" — fixed Turkish names, so tests don't depend on JVM locale data. */
    fun formatTr(date: LocalDate): String {
        val weekday = WEEKDAYS_TR[date.dayOfWeek.value - 1]
        return "${date.dayOfMonth} ${MONTHS_TR[date.monthValue - 1]} ${date.year}, $weekday"
    }

    /** Resolves a Turkish month name (already normalized to ascii-lowercase) to 1..12, or null. */
    fun monthFromTr(normalized: String): Int? {
        val names = listOf(
            "ocak", "subat", "mart", "nisan", "mayis", "haziran",
            "temmuz", "agustos", "eylul", "ekim", "kasim", "aralik",
        )
        val idx = names.indexOf(normalized.trim())
        return if (idx >= 0) idx + 1 else null
    }
}
