package com.niko.ai.intelligence.dashboard

import com.niko.ai.domain.dashboard.CapabilityAvailability
import com.niko.ai.domain.dashboard.CapabilityStatus
import com.niko.ai.domain.dashboard.DailySnapshot
import com.niko.ai.domain.dashboard.DashboardProject
import com.niko.ai.domain.dashboard.DashboardReminder
import com.niko.ai.domain.proactive.Suggestion

/**
 * Smart Daily Assistant (5.0 §8). Composes the greeting and the honest one-line summary from
 * data that was gathered elsewhere — this class invents nothing and performs no I/O, so it is
 * fully unit-testable. The hour of day is passed in (not read from the clock) to keep it pure.
 */
object DashboardBuilder {

    data class Inputs(
        val hourOfDay: Int,
        val userName: String,
        val dueToday: List<DashboardReminder>,
        val upcoming: List<DashboardReminder>,
        val activeProjects: List<DashboardProject>,
        val suggestions: List<Suggestion>,
        val capabilities: List<CapabilityStatus>,
        val noteCount: Int,
    )

    fun build(inputs: Inputs): DailySnapshot {
        val keyless = inputs.capabilities.count {
            it.onDevice && it.availability == CapabilityAvailability.AVAILABLE
        }
        return DailySnapshot(
            greeting = greeting(inputs.hourOfDay, inputs.userName),
            summaryLine = summaryLine(inputs, keyless),
            dueToday = inputs.dueToday,
            upcoming = inputs.upcoming,
            activeProjects = inputs.activeProjects,
            suggestions = inputs.suggestions,
            capabilities = inputs.capabilities,
            keylessReadyCount = keyless,
            noteCount = inputs.noteCount,
        )
    }

    /** Turkish time-of-day greeting, optionally addressed to the user by name. */
    fun greeting(hourOfDay: Int, userName: String): String {
        val base = when (hourOfDay) {
            in 5..11 -> "Günaydın"
            in 12..16 -> "İyi günler"
            in 17..20 -> "İyi akşamlar"
            else -> "İyi geceler"
        }
        val name = userName.trim()
        return if (name.isEmpty()) "$base." else "$base, $name."
    }

    private fun summaryLine(inputs: Inputs, keylessCount: Int): String {
        val sb = StringBuilder()

        // Reminders — report exactly what is stored.
        when {
            inputs.dueToday.isNotEmpty() ->
                sb.append("Bugün ${inputs.dueToday.size} hatırlatıcın var.")
            inputs.upcoming.isNotEmpty() ->
                sb.append("Bugün için planın boş; önümüzdeki günlerde ${inputs.upcoming.size} hatırlatıcın var.")
            else ->
                sb.append("Bugün planlanmış hatırlatıcın yok.")
        }

        // Active projects + open-task total.
        if (inputs.activeProjects.isNotEmpty()) {
            val totalOpen = inputs.activeProjects.sumOf { it.openTaskCount }
            if (totalOpen > 0) {
                sb.append(" ${inputs.activeProjects.size} aktif projende toplam $totalOpen açık görev var.")
            } else {
                sb.append(" ${inputs.activeProjects.size} aktif projen var.")
            }
        }

        // Keyless reassurance — speaks directly to "API anahtarı olmasın".
        sb.append(" İnternet ya da API anahtarı gerekmeden $keylessCount özelliğim hazır.")

        return sb.toString()
    }
}
