package com.niko.ai.offline

import com.niko.ai.core.normalizeTr
import com.niko.ai.offline.tools.DateCalc
import com.niko.ai.offline.tools.NumberFun
import com.niko.ai.offline.tools.UnitConverter
import com.niko.ai.domain.model.Personality
import com.niko.ai.domain.model.ResponseLength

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

        // --- Projects (create / continue / list) ---
        if (n.contains("proje") || n.contains("oyun") || n.contains("kaldig")) {
            // Create a project. Handle inflected Turkish forms ("projesi oluştur", "projeyi kur")
            // by requiring a project-word immediately before a create verb, so phrases like
            // "projeye görev ekle" (a non-adjacent verb) do not misfire as a new project.
            if (n.contains("yeni proje") ||
                Regex("proje\\w*\\s+(olustur|kur|baslat|ekle)").containsMatchIn(n)
            ) {
                val name = projectNameForCreate(raw)
                if (name.isNotBlank()) return OfflineCommand.CreateProject(name)
            }
            // Continue / recall a project ("oyunuma devam edelim", "önceki projemi hatırla").
            if (n.contains("devam") || n.contains("kaldig") || n.contains("nerede kal") ||
                n.contains("onceki proje") || n.contains("son proje") ||
                (n.contains("proje") && n.contains("hatirla"))
            ) {
                return OfflineCommand.ContinueProject(raw.trim())
            }
            // List projects.
            if (n.contains("projelerim") || n.contains("projeler") ||
                (n.contains("proje") && (n.contains("goster") || n.contains("listele")))
            ) {
                return OfflineCommand.ShowProjects
            }
            // Bare mention of "proje" with no other intent → list.
            if (n.contains("proje")) return OfflineCommand.ShowProjects
        }

        // --- Visual intelligence: open the vision screen (4.0 §5) ---
        // Needs an image word AND a read/analyse verb, so "resmi ol" (a style preference) and
        // "kamerayı aç" (open the camera app) do not misfire here.
        run {
            val mentionsImage = n.contains("gorsel") || n.contains("foto") ||
                n.contains("resim") || n.contains("resmi")
            val readVerb = n.contains("oku") || n.contains("analiz") || n.contains("incele") ||
                n.contains("betimle") || n.contains("tara") || n.contains("ne yaziyor")
            if ((mentionsImage && readVerb) || n.contains("gorsel zeka")) {
                return OfflineCommand.OpenVision
            }
        }

        // --- Smart Daily Dashboard (5.0 §8 & §11) ---
        // Distinct trigger words so this never collides with suggestions, date queries ("gün" is
        // only matched as a standalone word elsewhere) or the network-status query.
        if (n.contains("panel") || n.contains("gosterge") || n.contains("genel bakis") ||
            n.contains("gunluk ozet") || n.contains("durum panosu") ||
            (n.contains("gunum") && (n.contains("bak") || n.contains("goster") ||
                n.contains("nasil") || n.contains("ozet")))
        ) {
            return OfflineCommand.OpenDashboard
        }

        // --- Autonomous Agent (5.0 §1 & §4) ---
        // Specific multi-word intents only, so ordinary "yap" and "ajanda" (calendar) don't misfire.
        if (n.contains("gorev yap") || n.contains("gorevi yap") || n.contains("gorev planla") ||
            n.contains("adim adim yap") || n.contains("benim icin yap") || n.contains("benim yerime yap") ||
            n.contains("sirayla yap") || n.contains("otomatik yap") || n.contains("planla ve yap")
        ) {
            return OfflineCommand.OpenAgent(agentGoal(raw))
        }

        // --- Document Analysis (5.0 §7): open the document screen for PDF / text extraction. ---
        // Needs a document noun; the vision rule already owns image words, so "belgeyi oku" is
        // unambiguous. "pdf" is a strong signal on its own; "belge"/"dosya" require a read verb so
        // ordinary "aç"/"oku" don't misfire, and "belgesel" (documentary) is excluded explicitly.
        run {
            val readVerb = n.contains("oku") || n.contains("analiz") || n.contains("ozetle") ||
                n.contains("incele") || n.contains("ac") || n.contains("goster") || n.contains("yukle")
            val docNoun = n.contains("pdf") ||
                ((n.contains("belge") || n.contains("dosya")) && readVerb && !n.contains("belgesel"))
            if (docNoun) return OfflineCommand.OpenDocument
        }

        // --- Smart Personal Knowledge search (5.0 §5) ---
        // Search the on-device memory. Trigger on memory words ("hafızamda …"), "ne biliyorsun"
        // style questions, or "X hakkında bilgi". Placed before research so "hafızamda X ara" is a
        // memory search, not a web search (research needs "internette/internetten" anyway).
        val knowledgePhrase = n.contains("hafiza") ||
            n.contains("ne biliyor") || n.contains("neler biliyor") ||
            n.contains("bildiklerin") || n.contains("bildigin ne") ||
            n.contains("hakkinda ne") || n.contains("hakkinda bilgi") ||
            n.contains("konusunda ne biliyor")
        val notesSearch = (n.contains("notlarimda") || n.contains("notlarinda")) &&
            (n.contains("ara") || n.contains("bul"))
        if (knowledgePhrase || notesSearch) {
            return OfflineCommand.SearchKnowledge(knowledgeQuery(raw))
        }

        // --- Proactive suggestions (4.0 §7) ---
        if (n.contains("oneri") || n.contains("ne onerir") || n.contains("bugun ne var") ||
            n.contains("ne yapmali") || n.contains("bana yardimci ol")
        ) {
            return OfflineCommand.OpenSuggestions
        }

        // --- Smart Research Mode (4.0 §6): open the research screen with the user's query. ---
        // Needs an explicit research intent so ordinary "birini ara" (call someone) or app-open
        // phrases do not misfire. "internette/internetten … ara/bul" counts even when the words
        // are not adjacent ("internette iklim değişikliğini ara").
        val researchPhrase = n.contains("arastir") || n.contains("kaynak bul") ||
            n.contains("kaynak goster") || n.contains("guncel haber") ||
            n.contains("haberleri arastir") || n.contains("son dakika") ||
            n.contains("webde ara") || n.contains("web de ara")
        val internetSearch = (n.contains("internette") || n.contains("internetten")) &&
            (n.contains("ara") || n.contains("bul"))
        if (researchPhrase || internetSearch) {
            return OfflineCommand.OpenResearch(researchQuery(raw))
        }

        if (mentionsReminder) {
            val parsed = ReminderTimeParser.parse(raw)
            val title = titleFromReminder(raw)
            val triggerAt = parsed?.triggerAt ?: (System.currentTimeMillis() + 60 * 60 * 1000L)
            val label = parsed?.label ?: "1 saat sonra"
            val repeat = parsed?.repeat ?: com.niko.ai.domain.model.RepeatMode.ONCE
            return OfflineCommand.CreateReminder(title, triggerAt, label, repeat)
        }

        // --- Communication style preference (personality adaptation, 4.0 §2) ---
        val prefLength = when {
            n.contains("kisa konus") || n.contains("kisa cevap") || n.contains("kisa tut") ||
                n.contains("daha kisa") || n.contains("oz konus") || n.contains("kisaca") -> ResponseLength.SHORT
            n.contains("uzun konus") || n.contains("detayli") || n.contains("ayrintili") ||
                n.contains("daha uzun") || n.contains("uzun anlat") -> ResponseLength.LONG
            n.contains("orta uzunluk") || n.contains("normal uzunluk") -> ResponseLength.MEDIUM
            else -> null
        }
        val prefPersonality = when {
            n.contains("esprili ol") || n.contains("sakaci ol") || n.contains("komik ol") ||
                n.contains("esprili konus") -> Personality.WITTY
            n.contains("profesyonel ol") || n.contains("resmi ol") || n.contains("ciddi ol") ||
                n.contains("resmi konus") -> Personality.PROFESSIONAL
            n.contains("samimi ol") || n.contains("sicak ol") || n.contains("sicak konus") -> Personality.WARM
            else -> null
        }
        if (prefLength != null || prefPersonality != null) {
            return OfflineCommand.SetPreference(prefLength, prefPersonality, preferenceLabel(prefLength, prefPersonality))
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

        // --- Offline utilities: unit convert, dice, coin, random, date math, password ---
        // Placed before the generic date/time rules so "15 gün sonra" / "yılbaşına kaç gün" win.
        parseUtility(raw, n)?.let { return it }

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

        // --- Offline utilities: unit convert, dice, coin, random, date math, password ---
        parseUtility(raw, n)?.let { return it }

        // --- Open external app ---
        if (n.contains("ac") || n.contains("baslat") || n.contains("goster")) {
            for (alias in appAliases) {
                if (alias.keywords.any { n.contains(it.normalizeTr()) }) {
                    return OfflineCommand.OpenExternalApp(alias.target, alias.label)
                }
            }
            // Fall back to launching any installed app the user named ("Trendyol'u aç"). Kept
            // conservative so ordinary sentences are not hijacked from the AI; the executor only
            // reports success if Android actually launches an app, otherwise it says so honestly.
            namedAppToOpen(raw, n)?.let { return OfflineCommand.OpenNamedApp(it) }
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

    /**
     * Tries the offline-utility commands (unit convert, dice, coin, random number, date math,
     * password). Conservative and token-based so everyday sentences are not hijacked; returns null
     * when nothing matches, letting the rest of the parser (and finally the AI) handle the input.
     */
    private fun parseUtility(raw: String, n: String): OfflineCommand? {
        val toks = n.split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }

        // Password generator
        if ((n.contains("sifre") || n.contains("parola")) &&
            (n.contains("uret") || n.contains("olustur") || n.contains("yap") ||
                n.contains("ver") || n.contains("getir"))
        ) {
            val len = firstNumber(n)?.toInt() ?: 16
            val symbols = !(n.contains("sembolsuz") || n.contains("simgesiz") || n.contains("sade"))
            return OfflineCommand.GeneratePassword(len, symbols)
        }

        // Coin flip
        if (n.contains("yazi tura") || (toks.contains("tura") && toks.contains("at")) ||
            (toks.contains("para") && toks.contains("at"))
        ) {
            return OfflineCommand.FlipCoin
        }

        // Dice (token-based so "pazar"/"nazar"/"hatırlat" never trigger it)
        if (toks.contains("zar") && (toks.contains("at") || toks.contains("atar") || toks.contains("atsana"))) {
            val numbers = allNumbers(n).map { it.toInt() }
            return if (n.contains("yuzlu")) {
                OfflineCommand.RollDice(1, numbers.firstOrNull() ?: 6)
            } else {
                OfflineCommand.RollDice(numbers.firstOrNull() ?: 1, 6)
            }
        }

        // Choose one of several options (requires an explicit "seç")
        if (toks.contains("sec") || toks.contains("secer")) {
            val options = extractChoices(raw)
            if (options.size >= 2) return OfflineCommand.ChooseFrom(options)
        }

        // Random number in a range
        if (toks.contains("sayi") &&
            (n.contains("tut") || n.contains("soyle") || n.contains("rastgele") || n.contains("rasgele"))
        ) {
            val nums = allNumbers(n).map { it.toInt() }
            return when {
                nums.size >= 2 -> OfflineCommand.PickNumber(nums[0], nums[1])
                nums.size == 1 -> OfflineCommand.PickNumber(1, nums[0])
                else -> OfflineCommand.PickNumber(1, 100)
            }
        }

        // Encouragement
        if (n.contains("motive") || n.contains("motivasyon") || n.contains("ilham ver") ||
            n.contains("moralim bozuk") || n.contains("pes etmek") || n.contains("yorgunum") ||
            (n.contains("ders") && (n.contains("calisam") || n.contains("sikil") || n.contains("isteksiz")))
        ) {
            return OfflineCommand.Motivate
        }

        // Example phrases / discovery
        if ((n.contains("ornek") && (n.contains("ver") || n.contains("goster") || n.contains("soyle"))) ||
            n.contains("ne diyebilirim") || n.contains("neler diyebilirim") || n.contains("neler soyleyebilirim")
        ) {
            return OfflineCommand.Examples
        }

        // Body-mass index: "boyum 180 kilom 75"
        if ((n.contains("boy") && (n.contains("kilo") || n.contains("kg"))) ||
            n.contains("vucut kitle") || n.contains("kitle indeksi") || n.contains("vki")
        ) {
            val height = numberNearKeyword(n, listOf("boy[a-z]*"))
            val weight = numberNearKeyword(n, listOf("kilo[a-z]*", "kg", "agirlig[a-z]*", "agirlik"))
            if (height != null && weight != null) {
                val cm = if (height in 1.2..2.5) height * 100 else height
                return OfflineCommand.BmiQuery(weight, cm)
            }
        }

        // Age: "15 mart 2000 kaç yaşında" / "1998 doğumluyum"
        if (n.contains("yasinda") || n.contains("yasimda") || n.contains("dogumlu") || n.contains("kac yas")) {
            Regex("(\\d{1,2})[./](\\d{1,2})[./](\\d{4})").find(n)?.let {
                return OfflineCommand.AgeFromDate(
                    year = it.groupValues[3].toInt(),
                    month = it.groupValues[2].toInt(),
                    day = it.groupValues[1].toInt(),
                )
            }
            Regex("(\\d{1,2})\\s+([a-z]+)\\s+(\\d{4})").find(n)?.let { m ->
                val mon = DateCalc.monthFromTr(m.groupValues[2])
                if (mon != null) {
                    return OfflineCommand.AgeFromDate(m.groupValues[3].toInt(), mon, m.groupValues[1].toInt())
                }
            }
            Regex("\\b(19\\d{2}|20\\d{2})\\b").find(n)?.let {
                return OfflineCommand.AgeFromYear(it.groupValues[1].toInt())
            }
        }

        // Split a bill: "150 lira 3 kişi böl" (+ optional "yüzde 10 bahşiş")
        if (n.contains("kisi") && (n.contains("bol") || n.contains("hesab") || n.contains("hesap") || n.contains("paylas"))) {
            val tip = if (n.contains("bahsis") || n.contains("tip")) {
                Regex("yuzde (\\d+)").find(n)?.groupValues?.get(1)?.toDouble() ?: 0.0
            } else {
                0.0
            }
            val nums = allNumbers(n).toMutableList()
            if (tip > 0) nums.remove(tip)
            if (nums.size >= 2) return OfflineCommand.SplitBill(nums[0], nums[1].toInt(), tip)
        }

        // Discount: "500 liralık üründe yüzde 30 indirim"
        if (n.contains("indirim")) {
            val pct = Regex("yuzde (\\d+(?:[.,]\\d+)?)").find(n)?.groupValues?.get(1)?.replace(',', '.')?.toDouble()
            val price = allNumbers(n).firstOrNull { it != pct }
            if (price != null && pct != null) return OfflineCommand.Discount(price, pct)
        }

        // Percentages: "100'ün yüzde 20'si", "30 150'nin yüzde kaçı", "100'den 150'ye yüzde değişim"
        if (n.contains("yuzde")) {
            val nums = allNumbers(n)
            if (nums.size >= 2) {
                return when {
                    n.contains("degisim") || n.contains("artis") || n.contains("azal") ->
                        OfflineCommand.PercentChange(nums[0], nums[1])
                    n.contains("yuzde kac") || n.contains("yuzde kaci") ->
                        OfflineCommand.WhatPercent(nums[0], nums[1])
                    else -> OfflineCommand.PercentOf(nums[0], nums[1])
                }
            }
        }

        // Roman numerals: "2024 roma rakamı" / "MCMXCIV roma rakamı kaç"
        if (n.contains("roma")) {
            firstNumber(n)?.let { return OfflineCommand.ToRoman(it.toInt()) }
            val romanToken = toks.firstOrNull { it.length >= 2 && NumberFun.fromRoman(it) != null }
            if (romanToken != null) return OfflineCommand.FromRoman(romanToken)
        }

        // Number to Turkish words: "1234 yazıyla"
        if (n.contains("yaziyla") || n.contains("yazi ile") || n.contains("yaziya dok") || n.contains("harfle")) {
            firstNumber(n)?.let {
                val v = it.toLong()
                if (v in 0..999_999_999_999L) return OfflineCommand.NumberToWords(v)
            }
        }

        // Square root / power / factorial / average
        if (n.contains("karekok")) firstNumber(n)?.let { return OfflineCommand.SquareRoot(it) }
        if (n.contains("faktoriyel")) firstNumber(n)?.let { return OfflineCommand.Factorial(it.toInt()) }
        if (n.contains("uzeri") || n.contains("ussu")) {
            val nums = allNumbers(n)
            if (nums.size >= 2) return OfflineCommand.Power(nums[0], nums[1])
        }
        if (n.contains("ortalama")) {
            val nums = allNumbers(n)
            if (nums.size >= 2) return OfflineCommand.Average(nums)
        }

        // Date math — not when it's actually a reminder ("... hatırlat")
        if (!n.contains("hatirlat")) {
            Regex("(\\d+)\\s*gun sonra").find(n)?.let {
                return OfflineCommand.DateAfterDays(it.groupValues[1].toLong())
            }
            if (n.contains("yarin") && (n.contains("hangi gun") || n.contains("ne gun") || n.contains("gunlerden"))) {
                return OfflineCommand.DateAfterDays(1)
            }
            if (n.contains("kac gun")) {
                if (n.contains("yilbasi") || n.contains("yeni yil")) {
                    return OfflineCommand.DaysUntilDate(1, 1, "yılbaşı")
                }
                val day = firstNumber(n)?.toInt()
                val month = monthTokenIn(toks)?.let { DateCalc.monthFromTr(it) }
                if (day != null && month != null && day in 1..31) {
                    return OfflineCommand.DaysUntilDate(month, day, "$day ${DateCalc.MONTHS_TR[month - 1]}")
                }
            }
        }

        // Unit conversion: "<sayı> <birim> kaç <birim>"
        if (toks.contains("kac")) parseUnitConversion(toks)?.let { return it }

        return null
    }

    private fun firstNumber(n: String): Double? =
        Regex("-?\\d+([.,]\\d+)?").find(n)?.value?.replace(',', '.')?.toDoubleOrNull()

    private fun allNumbers(n: String): List<Double> =
        Regex("\\d+([.,]\\d+)?").findAll(n).map { it.value.replace(',', '.').toDouble() }.toList()

    /** Finds a number written just before or just after any of the given keyword patterns. */
    private fun numberNearKeyword(n: String, keywords: List<String>): Double? {
        for (kw in keywords) {
            Regex("$kw\\s*(\\d+(?:[.,]\\d+)?)").find(n)?.let { return it.groupValues[1].replace(',', '.').toDouble() }
            Regex("(\\d+(?:[.,]\\d+)?)\\s*$kw").find(n)?.let { return it.groupValues[1].replace(',', '.').toDouble() }
        }
        return null
    }

    private fun monthTokenIn(toks: List<String>): String? {
        val names = setOf(
            "ocak", "subat", "mart", "nisan", "mayis", "haziran",
            "temmuz", "agustos", "eylul", "ekim", "kasim", "aralik",
        )
        return toks.firstOrNull { it in names }
    }

    private fun parseUnitConversion(toks: List<String>): OfflineCommand.ConvertUnit? {
        val kacIdx = toks.indexOf("kac")
        if (kacIdx <= 0) return null
        val before = toks.take(kacIdx)
        val after = toks.drop(kacIdx + 1)
        val value = before.mapNotNull { it.replace(',', '.').toDoubleOrNull() }.firstOrNull() ?: return null
        val from = before.lastOrNull { UnitConverter.knows(it) } ?: return null
        val to = after.firstOrNull { UnitConverter.knows(it) } ?: return null
        return OfflineCommand.ConvertUnit(value, from, to)
    }

    private fun extractChoices(raw: String): List<String> {
        val body = if (raw.contains(':')) raw.substringAfter(':') else raw
        val cleaned = body
            .replace(Regex("(?i)seçer misin|seçer|seç|sec|niko|şunlardan|sunlardan|bunlardan|hangisi|birini"), " ")
            .replace(Regex("(?i)\\bveya\\b|\\bya da\\b|\\byoksa\\b"), ",")
            .replace(Regex("(?i)\\s+m[ıiuü](?=\\s|$)"), ",")
        return cleaned.split(',')
            .map { it.trim().trim('?', '.', '!', ';') }
            .filter { it.isNotBlank() }
    }

    private fun looksLikeMath(n: String): Boolean {
        // At least one digit and one arithmetic operator, and mostly math characters.
        if (!Regex("\\d").containsMatchIn(n)) return false
        if (!Regex("[+\\-*/x×÷]").containsMatchIn(n)) return false
        return true
    }

    /** Words stripped when extracting an app name from an "open ..." utterance (normalized form). */
    private val appOpenFillers = setOf(
        "ac", "baslat", "goster", "niko", "hey", "lutfen", "bana", "su", "sunu", "suna",
        "uygulama", "uygulamayi", "uygulamasi", "uygulamasini", "uygulamalari", "program", "programi",
    )

    /**
     * Extracts an app name from an "open ..." utterance, or null when it is not confidently an
     * app-open request (so ordinary sentences keep going to the AI). Confident when the user says
     * "uygulama/program" explicitly, or in the short "<ad> aç" form (≤2 words). The returned name is
     * resolved against the device's installed apps by the executor — a miss is reported honestly.
     */
    private fun namedAppToOpen(raw: String, n: String): String? {
        val tokens = n.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return null
        val hasAppWord = n.contains("uygulama") || n.contains("program")
        val shortForm = tokens.size <= 2 && tokens.any { it == "ac" }
        if (!hasAppWord && !shortForm) return null

        val nameParts = raw.trim().split(Regex("\\s+")).filter { tok ->
            val nn = tok.normalizeTr().trim('.', ',', '!', '?', '\'', '\u2019', '"')
            nn.isNotEmpty() && nn !in appOpenFillers
        }
        val name = nameParts.joinToString(" ").trim().trim('.', ',', '!', '?')
        if (name.length !in 2..40) return null
        if (name.none { it.isLetterOrDigit() }) return null
        return name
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

    private fun preferenceLabel(length: ResponseLength?, personality: Personality?): String {
        val parts = mutableListOf<String>()
        when (length) {
            ResponseLength.SHORT -> parts.add("daha kısa ve öz konuşacağım")
            ResponseLength.LONG -> parts.add("daha ayrıntılı anlatacağım")
            ResponseLength.MEDIUM -> parts.add("yanıtlarımı orta uzunlukta tutacağım")
            null -> {}
        }
        when (personality) {
            Personality.WITTY -> parts.add("daha esprili bir ton kullanacağım")
            Personality.PROFESSIONAL -> parts.add("daha profesyonel ve ölçülü olacağım")
            Personality.WARM -> parts.add("daha sıcak bir tonla konuşacağım")
            null -> {}
        }
        return if (parts.isEmpty()) "tercihini not aldım" else "bundan sonra " + parts.joinToString(" ve ")
    }

    private fun projectNameForCreate(raw: String): String {
        // Prefer an explicit "...: Name" form.
        raw.substringAfter(':', "").trim().let { if (it.isNotBlank()) return it.take(60) }
        val drop = setOf(
            "yeni", "proje", "projesi", "projemi", "projem", "olustur", "oluştur", "ekle",
            "baslat", "başlat", "kur", "niko", "bir", "adinda", "adında", "isimli",
        )
        val kept = raw.split(Regex("\\s+")).filter { word ->
            val norm = word.normalizeTr()
            norm.isNotBlank() && norm !in drop
        }
        return kept.joinToString(" ").trim(' ', ',', '.', ':', '-').take(60)
    }

    /**
     * Extracts a clean search query from a research utterance by dropping only the imperative
     * command tokens ("araştır", "internette", "ara", …) while keeping content words (including
     * "güncel", "haber", "son dakika"). Returns null when nothing but command words remain, so the
     * research screen simply opens empty rather than searching for a verb.
     */
    private fun researchQuery(raw: String): String? {
        val drop = setOf(
            "niko", "lutfen", "bana", "arastir", "arastirma", "arastirabilir", "arastirir",
            "internette", "internetten", "internet", "webde", "web", "de", "da",
            "ara", "arar", "bul", "bulur", "kaynak", "kaynaklar", "goster",
        )
        val kept = raw.split(Regex("\\s+")).filter { word ->
            val norm = word.normalizeTr().trim('?', '!', '.', ',', ':', ';')
            norm.isNotBlank() && norm !in drop
        }
        val query = kept.joinToString(" ").trim(' ', ',', '.', ':', '-', '?', '!')
        return query.ifBlank { null }
    }

    /**
     * Extracts the topic from a knowledge-search utterance by dropping the command words
     * ("hafızamda", "ara", "ne biliyorsun", "hakkında", …) while keeping the subject. Returns null
     * when only command words remain, so the screen opens unfiltered (showing everything stored).
     */
    private fun knowledgeQuery(raw: String): String? {
        val drop = setOf(
            "niko", "lutfen", "bana", "sen",
            "hafiza", "hafizam", "hafizan", "hafizada", "hafizamda", "hafizanda", "hafizanda",
            "notlarim", "notlarin", "notlarimda", "notlarinda", "notlar", "notum",
            "ara", "arar", "bul", "bulur", "goster",
            "ne", "neler", "biliyor", "biliyorsun", "biliyorsan", "bildiklerin", "bildigin",
            "hakkinda", "konusunda", "ile", "ilgili", "bilgi", "bilgin", "bilgim",
            "var", "mi", "mu", "musun", "misin", "soyle", "soyler", "hatirliyor",
        )
        val kept = raw.split(Regex("\\s+")).filter { word ->
            val norm = word.normalizeTr().trim('?', '!', '.', ',', ':', ';')
            norm.isNotBlank() && norm !in drop
        }
        val query = kept.joinToString(" ").trim(' ', ',', '.', ':', '-', '?', '!')
        return query.ifBlank { null }
    }

    /**
     * Extracts the task/goal from an agent utterance. Prefers an explicit "...: goal" form; else
     * drops the command words ("görev yap", "adım adım", …) and keeps the rest. Null when nothing
     * substantial remains, so the agent screen opens empty for the user to type the goal.
     */
    private fun agentGoal(raw: String): String? {
        raw.substringAfter(':', "").trim().let { if (it.isNotBlank()) return it.take(200) }
        val drop = setOf(
            "niko", "lutfen", "bana", "benim", "icin", "yerime", "gorev", "gorevi", "gorevimi",
            "yap", "planla", "ve", "adim", "sirayla", "otomatik",
        )
        val kept = raw.split(Regex("\\s+")).filter { word ->
            val norm = word.normalizeTr().trim('?', '!', '.', ',', ':', ';')
            norm.isNotBlank() && norm !in drop
        }
        val goal = kept.joinToString(" ").trim(' ', ',', '.', ':', '-', '?', '!')
        return goal.ifBlank { null }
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
