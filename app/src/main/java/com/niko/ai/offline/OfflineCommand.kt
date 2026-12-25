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

/** System settings screens Niko can open (pure enum; mapped to intents in the Android layer). */
enum class DeviceSetting {
    WIFI, BLUETOOTH, MOBILE_DATA, LOCATION, DISPLAY, SOUND, BATTERY, AIRPLANE, APPS, DATE,
    NFC, DATA_USAGE, VPN, DEFAULT_APPS, SECURITY,
}

/** Media-player transport actions (mapped to media key codes in the Android layer). */
enum class MediaAction { PLAY_PAUSE, NEXT, PREVIOUS, STOP }

/** Ringer modes (mapped to AudioManager modes in the Android layer). */
enum class RingerModeKind { NORMAL, VIBRATE, SILENT }

/** App-management operations (resolved to a package + intent in the Android layer). */
enum class AppOp { INFO, UNINSTALL, STORE }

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

    // --- Everyday math & money ---
    /** "100'ün yüzde 20'si" — a percentage of a number. */
    data class PercentOf(val whole: Double, val percent: Double) : OfflineCommand
    /** "30, 150'nin yüzde kaçı" — what percent part is of whole. */
    data class WhatPercent(val part: Double, val whole: Double) : OfflineCommand
    /** "100'den 150'ye yüzde değişim" — percentage change. */
    data class PercentChange(val from: Double, val to: Double) : OfflineCommand
    /** "karekök 144" — square root. */
    data class SquareRoot(val value: Double) : OfflineCommand
    /** "5 üzeri 3" — exponent. */
    data class Power(val base: Double, val exponent: Double) : OfflineCommand
    /** "10 faktöriyel" — factorial. */
    data class Factorial(val n: Int) : OfflineCommand
    /** "ortalama 10 20 30" — arithmetic mean. */
    data class Average(val values: List<Double>) : OfflineCommand
    /** "150 lira 3 kişi böl" (optional "yüzde 10 bahşiş") — split a bill. */
    data class SplitBill(val total: Double, val people: Int, val tipPercent: Double) : OfflineCommand
    /** "500 liralık üründe yüzde 30 indirim" — discounted price. */
    data class Discount(val price: Double, val percent: Double) : OfflineCommand

    // --- Health ---
    /** "boyum 180 kilom 75" — body-mass index. */
    data class BmiQuery(val weightKg: Double, val heightCm: Double) : OfflineCommand
    /** "15 Mart 2000 kaç yaşında" — age from a full birth date. */
    data class AgeFromDate(val year: Int, val month: Int, val day: Int) : OfflineCommand
    /** "1998 doğumluyum kaç yaşındayım" — approximate age from birth year. */
    data class AgeFromYear(val year: Int) : OfflineCommand

    // --- Number fun ---
    /** "2024 roma rakamı" — integer to Roman numerals. */
    data class ToRoman(val value: Int) : OfflineCommand
    /** "MCMXCIV kaç" — Roman numerals to integer. */
    data class FromRoman(val roman: String) : OfflineCommand
    /** "1234 yazıyla" — write a number out in Turkish words. */
    data class NumberToWords(val value: Long) : OfflineCommand

    // --- Encouragement & discovery ---
    /** "beni motive et", "moralim bozuk" — an encouraging line. */
    data object Motivate : OfflineCommand
    /** "örnek ver", "neler diyebilirim" — show example phrases. */
    data object Examples : OfflineCommand

    // --- Real device actions (5.0): everything below fires an official Android intent/service ---
    /** "sabah 7'de alarm kur" — set an alarm in the clock app. */
    data class SetAlarmClock(val hour: Int, val minute: Int, val label: String) : OfflineCommand
    /** "10 dakika sayaç kur" — start a countdown timer. */
    data class SetTimer(val seconds: Int, val label: String) : OfflineCommand
    /** "annemi ara", "0555... ara" — open the dialer prefilled (user taps call). */
    data class MakeCall(val target: String, val isNumber: Boolean) : OfflineCommand
    /** "Ali'ye mesaj at: ..." — open the SMS composer prefilled. */
    data class SendSms(val target: String, val isNumber: Boolean, val body: String) : OfflineCommand
    /** "WhatsApp'tan 0555...'e yaz: ..." — open a WhatsApp chat prefilled. */
    data class WhatsAppMessage(val target: String, val isNumber: Boolean, val body: String) : OfflineCommand
    /** "mail at ...: ..." — open the email composer prefilled. */
    data class ComposeEmail(val to: String?, val body: String) : OfflineCommand
    /** "şunu paylaş: ..." — share text through the system chooser. */
    data class ShareText(val text: String) : OfflineCommand
    /** "example.com'u aç" — open a URL in the browser. */
    data class OpenUrl(val url: String) : OfflineCommand
    /** "internette ... ara" handled elsewhere; this is "Google'da ... arat" → device web search. */
    data class WebSearch(val query: String) : OfflineCommand
    /** "eve git", "Taksim'e yol tarifi" — start navigation. */
    data class Navigate(val place: String) : OfflineCommand
    /** "sesi yüzde 30 yap", "sesi aç/kıs" — set media volume. */
    data class SetVolume(val percent: Int) : OfflineCommand
    /** "sustur", "sesi aç" — mute/unmute media. */
    data class MuteSound(val muted: Boolean) : OfflineCommand
    /** "wifi ayarları", "bluetooth'u aç" — open a system settings screen. */
    data class OpenDeviceSetting(val screen: DeviceSetting) : OfflineCommand
    /** "şunu kopyala: ..." — copy text to the clipboard. */
    data class CopyText(val text: String) : OfflineCommand
    /** "yarın 15:00'te toplantı ekle" — open the calendar editor prefilled. */
    data class AddCalendarEvent(val title: String, val beginMillis: Long, val endMillis: Long) : OfflineCommand
    /** "ana ekrana dön", "geri git", "ekranı kilitle" — a bounded system action via accessibility. */
    data class GlobalAction(val kind: com.niko.ai.accessibility.GlobalActionKind) : OfflineCommand
    /** "müziği duraklat", "sonraki şarkı" — control the active media player via media keys. */
    data class MediaControl(val action: MediaAction) : OfflineCommand
    /** "titreşime al", "zili kapat", "normale al" — set the ringer mode. */
    data class SetRinger(val mode: RingerModeKind) : OfflineCommand
    /** "rahatsız etme modunu aç/kapat" — toggle Do-Not-Disturb (needs policy access). */
    data class DoNotDisturb(val on: Boolean) : OfflineCommand
    /** "fotoğraf çek" — open the camera ready to shoot (the user taps the shutter). */
    data object TakePhoto : OfflineCommand
    /** "Ahmet'in numarası ne" — look up and read out a contact's phone number. */
    data class ContactNumberQuery(val name: String) : OfflineCommand
    /** "parlaklığı yüzde 40 yap" — set screen brightness (needs WRITE_SETTINGS). */
    data class SetBrightness(val percent: Int) : OfflineCommand
    /** "otomatik döndürmeyi aç/kapat" — toggle auto-rotate (needs WRITE_SETTINGS). */
    data class SetAutoRotate(val on: Boolean) : OfflineCommand
    /** "kişi ekle: Ahmet 0555..." — open the contact editor prefilled. */
    data class AddContact(val name: String, val number: String?) : OfflineCommand
    /** "arama geçmişi", "son aramalar" — open the call log. */
    data object ShowCallLog : OfflineCommand
    /** "alarmları göster" — open the clock app's alarm list. */
    data object ShowAlarms : OfflineCommand
    /** "telefon durumu" — a spoken summary of battery, storage, network and ringer. */
    data object DeviceStatus : OfflineCommand
    /** "X uygulamasını kaldır/bilgisi/mağazada aç" — manage an installed app. */
    data class ManageApp(val name: String, val op: AppOp) : OfflineCommand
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
