package com.niko.ai.intelligence

import com.niko.ai.core.normalizeTr
import com.niko.ai.domain.model.NikoSettings
import com.niko.ai.offline.OfflineCommand
import com.niko.ai.offline.OfflineCommandParser

/** High-level task categories (Part 4). Used to tune generation and to label activity. */
enum class TaskCategory {
    CONVERSATION, RESEARCH, EDUCATION, MATH, PROGRAMMING, FILE_ANALYSIS,
    PHONE_CONTROL, REMINDER, CALENDAR, IMAGE_ANALYSIS, PLANNING, PROJECT,
}

enum class UnavailableReason { OFFLINE_NO_LLM, PROVIDER_NOT_READY }

/** The router's decision for a single utterance. */
sealed interface Routing {
    data class Local(val command: OfflineCommand) : Routing
    data class Ai(val category: TaskCategory) : Routing
    data class Unavailable(val reason: UnavailableReason) : Routing
}

/**
 * Central router (Part 4): first tries the on-device command engine; otherwise routes to the
 * AI when online and a provider is ready, or reports an honest unavailable state.
 */
class TaskRouter(private val parser: OfflineCommandParser) {

    fun route(input: String, settings: NikoSettings, isOnline: Boolean, providerReady: Boolean): Routing {
        parser.parse(input)?.let { return Routing.Local(it) }

        if (settings.offlineOnly || !isOnline) {
            return Routing.Unavailable(UnavailableReason.OFFLINE_NO_LLM)
        }
        if (!providerReady) {
            return Routing.Unavailable(UnavailableReason.PROVIDER_NOT_READY)
        }
        return Routing.Ai(categorize(input))
    }

    fun categorize(input: String): TaskCategory {
        val n = input.normalizeTr()
        return when {
            n.containsAny("arastir", "ara ", "haber", "guncel", "kac nufus", "nerede", "ne zaman oldu") -> TaskCategory.RESEARCH
            n.containsAny("kod", "program", "python", "kotlin", "java", "fonksiyon", "hata") -> TaskCategory.PROGRAMMING
            n.containsAny("ogret", "anlat", "nedir", "nasil calisir", "ders") -> TaskCategory.EDUCATION
            n.containsAny("plan", "planla", "program yap", "takvim olustur") -> TaskCategory.PLANNING
            n.containsAny("proje") -> TaskCategory.PROJECT
            else -> TaskCategory.CONVERSATION
        }
    }

    private fun String.containsAny(vararg terms: String): Boolean = terms.any { this.contains(it) }
}
