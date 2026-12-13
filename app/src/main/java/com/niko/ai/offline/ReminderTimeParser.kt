package com.niko.ai.offline

import com.niko.ai.core.TURKISH
import com.niko.ai.core.normalizeTr
import com.niko.ai.domain.model.RepeatMode
import java.text.SimpleDateFormat
import java.util.Calendar

data class ParsedTime(val triggerAt: Long, val label: String, val repeat: RepeatMode)

/** Best-effort Turkish date/time extraction for offline reminder creation. */
object ReminderTimeParser {

    private val weekdays = mapOf(
        "pazartesi" to Calendar.MONDAY,
        "sali" to Calendar.TUESDAY,
        "carsamba" to Calendar.WEDNESDAY,
        "persembe" to Calendar.THURSDAY,
        "cuma" to Calendar.FRIDAY,
        "cumartesi" to Calendar.SATURDAY,
        "pazar" to Calendar.SUNDAY,
    )

    fun parse(text: String, now: Long = System.currentTimeMillis()): ParsedTime? {
        val n = text.normalizeTr()
        val cal = Calendar.getInstance().apply { timeInMillis = now }

        val repeat = when {
            n.contains("her gun") -> RepeatMode.DAILY
            n.contains("her hafta") -> RepeatMode.WEEKLY
            else -> RepeatMode.ONCE
        }

        // Relative: "10 dakika sonra", "2 saat sonra"
        Regex("(\\d+)\\s*(dakika|dk)\\s*sonra").find(n)?.let { m ->
            cal.add(Calendar.MINUTE, m.groupValues[1].toInt())
            return ParsedTime(cal.timeInMillis, labelFor(cal), repeat)
        }
        Regex("(\\d+)\\s*saat\\s*sonra").find(n)?.let { m ->
            cal.add(Calendar.HOUR_OF_DAY, m.groupValues[1].toInt())
            return ParsedTime(cal.timeInMillis, labelFor(cal), repeat)
        }

        var dayMatched = false
        when {
            n.contains("yarin") -> { cal.add(Calendar.DAY_OF_YEAR, 1); dayMatched = true }
            n.contains("obur gun") -> { cal.add(Calendar.DAY_OF_YEAR, 2); dayMatched = true }
            n.contains("bugun") -> { dayMatched = true }
            else -> {
                for ((name, dow) in weekdays) {
                    if (n.contains(name)) {
                        advanceToWeekday(cal, dow)
                        dayMatched = true
                        break
                    }
                }
            }
        }

        // Clock: "15:30", "9.00", "saat 14", "9'da"
        var clockMatched = false
        var hour = 9
        var minute = 0
        Regex("(\\d{1,2})[:.](\\d{2})").find(n)?.let { m ->
            hour = m.groupValues[1].toInt().coerceIn(0, 23)
            minute = m.groupValues[2].toInt().coerceIn(0, 59)
            clockMatched = true
        }
        if (!clockMatched) {
            Regex("saat\\s*(\\d{1,2})").find(n)?.let { m ->
                hour = m.groupValues[1].toInt().coerceIn(0, 23); clockMatched = true
            }
        }
        if (!clockMatched) {
            Regex("\\b(\\d{1,2})'?d[ae]\\b").find(n)?.let { m ->
                hour = m.groupValues[1].toInt().coerceIn(0, 23); clockMatched = true
            }
        }

        if (!dayMatched && !clockMatched && repeat == RepeatMode.ONCE) return null

        if (clockMatched) {
            cal.set(Calendar.HOUR_OF_DAY, hour)
            cal.set(Calendar.MINUTE, minute)
        } else {
            cal.set(Calendar.HOUR_OF_DAY, 9)
            cal.set(Calendar.MINUTE, 0)
        }
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)

        // If the computed time is already in the past (e.g. a clock-only match earlier today),
        // push to the next day.
        if (cal.timeInMillis <= now && !dayMatched) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }

        return ParsedTime(cal.timeInMillis, labelFor(cal), repeat)
    }

    private fun advanceToWeekday(cal: Calendar, targetDow: Int) {
        var guard = 0
        while (cal.get(Calendar.DAY_OF_WEEK) != targetDow && guard < 8) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
            guard++
        }
    }

    private fun labelFor(cal: Calendar): String =
        SimpleDateFormat("d MMMM EEEE HH:mm", TURKISH).format(cal.time)
}
