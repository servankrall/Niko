package com.niko.ai.offline

import com.niko.ai.core.normalizeTr

/**
 * Rule-based Turkish command parser. Returns an [OfflineCommand] when the utterance clearly
 * maps to a local capability, or null to let the online AI handle it. Matching is
 * accent/case tolerant via [normalizeTr]. Order matters — more specific rules come first.
 */
class OfflineCommandParser {

    private data class AppAlias(val keywords: List<String>, val target: AppTarget, val label: String)

    private val appAliases = listOf(
        AppAlias(listOf("hesap makinesi", "hesap makinasi", "hesaplayici"), AppTarget.CALCULATOR, "Hesap makinesi"),
        AppAlias(listOf("whatsapp", "vatsap"), AppTarget.WHATSAPP, "WhatsApp"),
        AppAlias(listOf("youtube", "yutup"), AppTarget.YOUTUBE, "YouTube"),
        AppAlias(listOf("instagram", "insta"), AppTarget.INSTAGRAM, "Instagram"),
        AppAlias(listOf("spotify"), AppTarget.SPOTIFY, "Spotify"),
        AppAlias(listOf("kamera", "fotograf makinesi"), AppTarget.CAMERA, "Kamera"),
        AppAlias(listOf("ayarlar", "ayarlari"), AppTarget.SETTINGS, "Ayarlar"),
        AppAlias(listOf("takvim"), AppTarget.CALENDAR, "Takvim"),
        AppAlias(listOf("harita", "haritalar", "maps", "navigasyon"), AppTarget.MAPS, "Haritalar"),
        AppAlias(listOf("muzik", "muzik calar"), AppTarget.MUSIC, "Müzik"),
        AppAlias(listOf("mesajlar", "mesaj", "sms"), AppTarget.MESSAGING, "Mesajlar"),
        AppAlias(listOf("rehber", "kisiler", "kişiler"), AppTarget.CONTACTS, "Rehber"),
        AppAlias(listOf("eposta", "e-posta", "mail", "gmail"), AppTarget.EMAIL, "E-posta"),
        AppAlias(listOf("galeri", "fotograflar"), AppTarget.GALLERY, "Galeri"),
        AppAlias(listOf("telefon", "arama", "cevir"), AppTarget.PHONE, "Telefon"),
        AppAlias(listOf("saat", "alarm", "kronometre"), AppTarget.CLOCK, "Saat"),
        AppAlias(listOf("tarayici", "internet tarayici", "chrome", "browser"), AppTarget.BROWSER, "Tarayıcı"),
        AppAlias(listOf("play store", "market", "uygulama magazasi"), AppTarget.PLAYSTORE, "Play Store"),
    )

    fun parse(input: String): OfflineCommand? {
        val raw = input.trim()
        if (raw.isEmpty()) return null
        val n = raw.normalizeTr()

        // --- Internet on/off ---
        if (n.contains("internet")) {
            if (n.contains("kapat") || n.contains("kapal")) return OfflineCommand.GoOffline
            if (n.contains("ac") || n.contains("geri geldi") || n.contains("baglan")) return OfflineCommand.GoOnline
        }
        if (n.contains("cevrimdisi") && (n.contains("ge") || n.contains("mod"))) return OfflineCommand.GoOffline
        if (n.contains("cevrimici") && (n.contains("ge") || n.contains("mod"))) return OfflineCommand.GoOnline

        // --- Reminders: list vs create ---
        val mentionsReminder = n.contains("hatirlatici") || n.contains("hatirlat")
        if (mentionsReminder && (n.contains("goster") || n.contains("listele") || n.contains("neler var"))) {
            return OfflineCommand.ShowReminders
        }

        // --- Projects ---
        if (n.contains("proje")) {
            return OfflineCommand.ShowProjects
        }

        if (mentionsReminder) {
            val parsed = ReminderTimeParser.parse(raw)
            val title = titleFromReminder(raw)
            val triggerAt = parsed?.triggerAt ?: (System.currentTimeMillis() + 60 * 60 * 1000L)
            val label = parsed?.label ?: "1 saat sonra"
            val repeat = parsed?.repeat ?: com.niko.ai.domain.model.RepeatMode.ONCE
            return OfflineCommand.CreateReminder(title, triggerAt, label, repeat)
        }

        // --- Remember a note ---
        if (n.contains("not al") || n.contains("aklinda tut") || n.contains("kaydet") ||
            (n.contains("hatirla") && raw.contains(":"))
        ) {
            val content = extractNoteContent(raw)
            if (content.isNotBlank()) return OfflineCommand.RememberNote(content)
        }

        // --- In-app notes ---
        if (n.contains("not") && (n.contains("ac") || n.contains("goster")) &&
            (n.contains("notlar") || n.contains("notum") || n.contains("notlarimi"))
        ) {
            return OfflineCommand.OpenNotes
        }

        // --- Date & time ---
        // Note: "gün" is a substring of "bugün", so we match a standalone "gun" word only,
        // otherwise "bugün nasılsın?" would be misread as a date query.
        if (n.contains("gunlerden") || n.contains("hangi gun") || n.contains("tarih") ||
            Regex("\\bgun\\b").containsMatchIn(n)
        ) {
            return OfflineCommand.DateQuery
        }
        if (n.contains("saat kac") || (n.contains("saat") && n.contains("kac"))) {
            return OfflineCommand.TimeQuery
        }

        // --- Flashlight ---
        if (n.contains("fener") || n.contains("el feneri")) {
            val on = !(n.contains("kapat") || n.contains("sondur"))
            return OfflineCommand.Flashlight(on)
        }

        // --- Device info ---
        if (n.contains("sarj") || n.contains("pil ") || n == "pil" || n.contains("batarya")) {
            return OfflineCommand.BatteryQuery
        }
        if (n.contains("depolama") || n.contains("bos alan") || n.contains("bosluk") || n.contains("disk")) {
            return OfflineCommand.StorageQuery
        }
        if (n.contains("internet") && (n.contains("var mi") || n.contains("durum") || n.contains("bagli"))) {
            return OfflineCommand.NetworkQuery
        }
        if (n.contains("baglanti") && n.contains("durum")) return OfflineCommand.NetworkQuery

        // --- Open external app ---
        if (n.contains("ac") || n.contains("baslat") || n.contains("goster")) {
            for (alias in appAliases) {
                if (alias.keywords.any { n.contains(it.normalizeTr()) }) {
                    return OfflineCommand.OpenExternalApp(alias.target, alias.label)
                }
            }
        }

        // --- Capabilities / help ---
        if (n.contains("neler yapabilirsin") || n.contains("ne yapabilirsin") ||
            n.contains("neler yapabiliyorsun") || n == "yardim" || n.contains("komutlar")
        ) {
            return OfflineCommand.Capabilities
        }

        // --- Pure arithmetic ("12 * 7", "hesapla 5+3") ---
        if (n.contains("hesapla") || looksLikeMath(n)) {
            val expr = raw.replace(Regex("(?i)hesapla|kac|eder|eşittir|esittir|niko"), " ")
            if (Calculator.tryEvaluate(expr) != null) {
                return OfflineCommand.Calculate(expr)
            }
        }

        return null
    }

    private fun looksLikeMath(n: String): Boolean {
        // At least one digit and one arithmetic operator, and mostly math characters.
        if (!Regex("\\d").containsMatchIn(n)) return false
        if (!Regex("[+\\-*/x×÷]").containsMatchIn(n)) return false
        return true
    }

    private fun extractNoteContent(raw: String): String {
        raw.substringAfter(':', "").trim().let { if (it.isNotBlank()) return it }
        val markers = listOf("not al", "aklında tut", "aklinda tut", "kaydet", "hatırla", "hatirla", "şunu", "sunu")
        var text = raw
        for (m in markers) {
            val idx = text.lowercase(com.niko.ai.core.TURKISH).indexOf(m)
            if (idx >= 0) {
                text = text.substring(idx + m.length)
            }
        }
        return text.trim(' ', ':', ',', '.', '-')
    }

    private fun titleFromReminder(raw: String): String {
        val stop = setOf(
            "bana", "niko", "hatirlat", "hatirlatici", "olustur", "olustur", "kur", "ekle",
            "lutfen", "yarin", "bugun", "obur", "gun", "saat", "her", "hafta", "sonra",
            "dakika", "dk", "icin", "de", "da", "ki", "bir",
        )
        val kept = raw.split(Regex("\\s+")).filter { word ->
            val norm = word.normalizeTr()
            when {
                norm.isBlank() -> false
                norm in stop -> false
                Regex("\\d").containsMatchIn(norm) -> false
                norm.endsWith("da") && norm.length <= 4 -> false
                else -> true
            }
        }
        val title = kept.joinToString(" ").trim(' ', ',', '.', ':', '-')
        return title.ifBlank { "Hatırlatıcı" }
    }
}
