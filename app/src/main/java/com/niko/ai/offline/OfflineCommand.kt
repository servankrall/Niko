package com.niko.ai.offline

import com.niko.ai.domain.model.Personality
import com.niko.ai.domain.model.RepeatMode
import com.niko.ai.domain.model.ResponseLength
import com.niko.ai.domain.model.ResponseSource

/** External app targets Niko can open via official Android intents / app categories. */
enum class AppTarget {
    CALCULATOR, CALENDAR, BROWSER, MAPS, MUSIC, MESSAGING, CONTACTS, EMAIL,
    GALLERY, CAMERA, SETTINGS, PHONE, CLOCK, PLAYSTORE,
    WHATSAPP, YOUTUBE, INSTAGRAM, SPOTIFY,
}

/**
 * Commands Niko can fully handle on-device, with no LLM and no internet (Part 5 & 6).
 * The parser maps Turkish utterances to these; the executor performs the real action.
 */
sealed interface OfflineCommand {
    data object TimeQuery : OfflineCommand
    data object DateQuery : OfflineCommand
    data object OpenNotes : OfflineCommand
    data class Calculate(val expression: String) : OfflineCommand
    data class CreateReminder(
        val title: String,
        val triggerAt: Long,
        val whenLabel: String,
        val repeat: RepeatMode,
    ) : OfflineCommand
    data object ShowReminders : OfflineCommand
    data object ShowProjects : OfflineCommand
    /** "fotoğrafı oku" / "görseli analiz et" — open the Visual Intelligence screen (4.0 §5). */
    data object OpenVision : OfflineCommand
    /** "pdf oku" / "belgeyi özetle" — open Document Analysis (5.0 §7): on-device text extraction. */
    data object OpenDocument : OfflineCommand
    /** "önerilerin ne" / "bugün ne var" — open proactive suggestions from stored data (4.0 §7). */
    data object OpenSuggestions : OfflineCommand
    /** "panelim" / "günlük özet" / "genel bakış" — open the Smart Daily Dashboard (5.0 §8 & §11). */
    data object OpenDashboard : OfflineCommand
    /**
     * "hafızamda X ara" / "X hakkında ne biliyorsun" — search the on-device knowledge base (5.0 §5).
     * [query] is the topic; null means "show what you have" (top by importance). Returns only
     * stored data, never invented.
     */
    data class SearchKnowledge(val query: String? = null) : OfflineCommand
    /**
     * "görev yap: ..." / "adım adım ..." — open the autonomous Agent (5.0 §1 & §4). [goal] is the
     * task to plan. The agent only ever PROPOSES an allowlisted plan the user must approve.
     */
    data class OpenAgent(val goal: String? = null) : OfflineCommand
    /** "araştır" / "internette ara" — open Smart Research Mode; [query] is what the user asked (4.0 §6). */
    data class OpenResearch(val query: String? = null) : OfflineCommand
    /** "oyunuma devam edelim" / "X projesine devam et" — recall a project and its progress. */
    data class ContinueProject(val query: String?) : OfflineCommand
    /** "yeni proje: X" / "X projesi oluştur" — create a project. */
    data class CreateProject(val name: String) : OfflineCommand
    data class RememberNote(val content: String) : OfflineCommand

    // --- Offline utilities (5.0): all computed on-device, no network or key needed ---
    /** "5 km kaç mil", "100 santigrat kaç fahrenheit" — unit conversion. */
    data class ConvertUnit(val value: Double, val from: String, val to: String) : OfflineCommand
    /** "zar at", "2 zar at", "20 yüzlü zar at" — roll dice. */
    data class RollDice(val count: Int, val sides: Int) : OfflineCommand
    /** "yazı tura at" — flip a coin. */
    data object FlipCoin : OfflineCommand
    /** "1 ile 100 arası sayı tut", "rastgele sayı" — pick a random number in a range. */
    data class PickNumber(val min: Int, val max: Int) : OfflineCommand
    /** "şunlardan seç: a, b, c" — pick one of the given options at random. */
    data class ChooseFrom(val options: List<String>) : OfflineCommand
    /** "yılbaşına kaç gün", "3 Mart'a kaç gün" — days until a date. */
    data class DaysUntilDate(val month: Int, val day: Int, val label: String) : OfflineCommand
    /** "15 gün sonra hangi gün" — the date N days from today. */
    data class DateAfterDays(val days: Long) : OfflineCommand
    /** "güçlü şifre üret", "16 haneli parola oluştur" — generate a strong password. */
    data class GeneratePassword(val length: Int, val symbols: Boolean) : OfflineCommand
    data class OpenExternalApp(val target: AppTarget, val label: String) : OfflineCommand
    /** "Trendyol'u aç", "X uygulamasını aç" — open any installed app by name, resolved on-device. */
    data class OpenNamedApp(val name: String) : OfflineCommand
    data object GoOffline : OfflineCommand
    data object GoOnline : OfflineCommand
    data class Flashlight(val on: Boolean) : OfflineCommand
    data object BatteryQuery : OfflineCommand
    data object StorageQuery : OfflineCommand
    data object NetworkQuery : OfflineCommand
    data object Capabilities : OfflineCommand
    /** "kısa konuş", "profesyonel ol" — learn & persist a communication-style preference. */
    data class SetPreference(
        val length: ResponseLength? = null,
        val personality: Personality? = null,
        val label: String,
    ) : OfflineCommand
}

/**
 * Result of executing an offline command; shown in the UI and spoken by TTS.
 * [navTarget] optionally asks the UI to navigate to an in-app screen ("memory", "reminders").
 */
data class CommandResult(
    val text: String,
    val source: ResponseSource = ResponseSource.OFFLINE,
    val success: Boolean = true,
    val navTarget: String? = null,
)
