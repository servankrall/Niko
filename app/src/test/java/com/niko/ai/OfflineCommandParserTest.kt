package com.niko.ai

import com.niko.ai.accessibility.GlobalActionKind
import com.niko.ai.offline.MediaAction
import com.niko.ai.offline.RingerModeKind
import com.niko.ai.domain.model.Personality
import com.niko.ai.domain.model.ResponseLength
import com.niko.ai.offline.AppOp
import com.niko.ai.offline.AppTarget
import com.niko.ai.offline.DeviceSetting
import com.niko.ai.offline.OfflineCommand
import com.niko.ai.offline.OfflineCommandParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineCommandParserTest {

    private val parser = OfflineCommandParser()

    @Test
    fun timeQuery() {
        assertTrue(parser.parse("Niko, saat kaç?") is OfflineCommand.TimeQuery)
    }

    @Test
    fun dateQuery() {
        assertTrue(parser.parse("Bugün günlerden ne?") is OfflineCommand.DateQuery)
    }

    @Test
    fun openCalculator() {
        val cmd = parser.parse("hesap makinesini aç")
        assertTrue(cmd is OfflineCommand.OpenExternalApp)
        assertEquals(AppTarget.CALCULATOR, (cmd as OfflineCommand.OpenExternalApp).target)
    }

    @Test
    fun opensNamedAppByVoice() {
        val cmd = parser.parse("Trendyol'u aç")
        assertTrue(cmd is OfflineCommand.OpenNamedApp)
        assertTrue((cmd as OfflineCommand.OpenNamedApp).name.contains("Trendyol"))
    }

    @Test
    fun knownAppAliasBeatsGenericLaunch() {
        // "spotify" is a known alias, so it resolves to the typed target, not a generic name.
        val cmd = parser.parse("spotify uygulamasını aç")
        assertTrue(cmd is OfflineCommand.OpenExternalApp)
        assertEquals(AppTarget.SPOTIFY, (cmd as OfflineCommand.OpenExternalApp).target)
    }

    @Test
    fun ordinarySentenceWithAcSubstringIsNotAppLaunch() {
        // "acıktım" contains "ac" but is not an app-open request -> must stay null for the AI.
        assertNull(parser.parse("çok acıktım"))
    }

    // --- Offline utilities ---

    @Test
    fun convertsUnits() {
        val cmd = parser.parse("5 km kaç mil")
        assertTrue(cmd is OfflineCommand.ConvertUnit)
        cmd as OfflineCommand.ConvertUnit
        assertEquals("km", cmd.from)
        assertEquals("mil", cmd.to)
        assertEquals(5.0, cmd.value, 0.0)
    }

    @Test
    fun rollsDice() {
        assertTrue(parser.parse("zar at") is OfflineCommand.RollDice)
        assertTrue(parser.parse("2 zar at") is OfflineCommand.RollDice)
    }

    @Test
    fun pazarGunuDoesNotRollDice() {
        // Token-based guard: "pazar"/"hatırlat" must not be read as "zar"/"at".
        assertFalse(parser.parse("pazar günü beni hatırlat") is OfflineCommand.RollDice)
    }

    @Test
    fun flipsCoin() {
        assertTrue(parser.parse("yazı tura at") is OfflineCommand.FlipCoin)
    }

    @Test
    fun picksRandomNumber() {
        val cmd = parser.parse("1 ile 100 arası bir sayı tut")
        assertTrue(cmd is OfflineCommand.PickNumber)
        cmd as OfflineCommand.PickNumber
        assertEquals(1, cmd.min)
        assertEquals(100, cmd.max)
    }

    @Test
    fun choosesFromList() {
        val cmd = parser.parse("şunlardan seç: pizza, lahmacun, döner")
        assertTrue(cmd is OfflineCommand.ChooseFrom)
        assertEquals(3, (cmd as OfflineCommand.ChooseFrom).options.size)
    }

    @Test
    fun daysUntilNewYear() {
        assertTrue(parser.parse("yılbaşına kaç gün kaldı") is OfflineCommand.DaysUntilDate)
    }

    @Test
    fun dateAfterDays() {
        val cmd = parser.parse("15 gün sonra hangi gün")
        assertTrue(cmd is OfflineCommand.DateAfterDays)
        assertEquals(15L, (cmd as OfflineCommand.DateAfterDays).days)
    }

    @Test
    fun generatesPassword() {
        assertTrue(parser.parse("güçlü şifre üret") is OfflineCommand.GeneratePassword)
    }

    // --- Math, money, health, number fun ---

    @Test
    fun percentOf() {
        assertTrue(parser.parse("100'ün yüzde 20'si") is OfflineCommand.PercentOf)
    }

    @Test
    fun whatPercent() {
        assertTrue(parser.parse("30, 150'nin yüzde kaçı") is OfflineCommand.WhatPercent)
    }

    @Test
    fun squareRoot() {
        assertTrue(parser.parse("karekök 144") is OfflineCommand.SquareRoot)
    }

    @Test
    fun powerParse() {
        assertTrue(parser.parse("5 üzeri 3") is OfflineCommand.Power)
    }

    @Test
    fun factorialParse() {
        assertTrue(parser.parse("10 faktöriyel") is OfflineCommand.Factorial)
    }

    @Test
    fun averageParse() {
        assertTrue(parser.parse("ortalama 10 20 30") is OfflineCommand.Average)
    }

    @Test
    fun splitBillParse() {
        val cmd = parser.parse("150 lira 3 kişi böl")
        assertTrue(cmd is OfflineCommand.SplitBill)
        assertEquals(3, (cmd as OfflineCommand.SplitBill).people)
    }

    @Test
    fun discountParse() {
        assertTrue(parser.parse("500 liralık üründe yüzde 30 indirim") is OfflineCommand.Discount)
    }

    @Test
    fun bmiParse() {
        assertTrue(parser.parse("boyum 180 kilom 75") is OfflineCommand.BmiQuery)
    }

    @Test
    fun ageFromYearParse() {
        assertTrue(parser.parse("1998 doğumluyum kaç yaşındayım") is OfflineCommand.AgeFromYear)
    }

    @Test
    fun ageFromDateParse() {
        assertTrue(parser.parse("15 mart 2000 kaç yaşında") is OfflineCommand.AgeFromDate)
    }

    @Test
    fun toRomanParse() {
        assertTrue(parser.parse("2024 roma rakamı") is OfflineCommand.ToRoman)
    }

    @Test
    fun numberToWordsParse() {
        assertTrue(parser.parse("1234 yazıyla") is OfflineCommand.NumberToWords)
    }

    @Test
    fun motivateParse() {
        assertTrue(parser.parse("beni motive et") is OfflineCommand.Motivate)
    }

    @Test
    fun studyPhraseIsNotMotivate() {
        // The wake/standing phrase "ders çalışıyorum" must NOT be hijacked as a motivation request.
        assertFalse(parser.parse("ders çalışıyorum") is OfflineCommand.Motivate)
    }

    @Test
    fun examplesParse() {
        assertTrue(parser.parse("bana örnek ver") is OfflineCommand.Examples)
    }

    // --- Real device actions ---

    @Test
    fun timerParse() {
        val cmd = parser.parse("10 dakika sayaç kur")
        assertTrue(cmd is OfflineCommand.SetTimer)
        assertEquals(600, (cmd as OfflineCommand.SetTimer).seconds)
    }

    @Test
    fun alarmParse() {
        val cmd = parser.parse("sabah 7'de alarm kur")
        assertTrue(cmd is OfflineCommand.SetAlarmClock)
        assertEquals(7, (cmd as OfflineCommand.SetAlarmClock).hour)
    }

    @Test
    fun callByNumber() {
        val cmd = parser.parse("0555 123 45 67 ara")
        assertTrue(cmd is OfflineCommand.MakeCall)
        assertTrue((cmd as OfflineCommand.MakeCall).isNumber)
    }

    @Test
    fun callByName() {
        val cmd = parser.parse("annemi ara")
        assertTrue(cmd is OfflineCommand.MakeCall)
        assertFalse((cmd as OfflineCommand.MakeCall).isNumber)
    }

    @Test
    fun smsParse() {
        val cmd = parser.parse("Ahmet'e mesaj at: geliyorum")
        assertTrue(cmd is OfflineCommand.SendSms)
        assertEquals("geliyorum", (cmd as OfflineCommand.SendSms).body)
    }

    @Test
    fun volumeUp() {
        assertTrue(parser.parse("sesi aç") is OfflineCommand.SetVolume)
    }

    @Test
    fun volumePercent() {
        val cmd = parser.parse("sesi yüzde 30 yap")
        assertTrue(cmd is OfflineCommand.SetVolume)
        assertEquals(30, (cmd as OfflineCommand.SetVolume).percent)
    }

    @Test
    fun muteParse() {
        assertTrue(parser.parse("sesi sustur") is OfflineCommand.MuteSound)
    }

    @Test
    fun wifiSettingsParse() {
        val cmd = parser.parse("wifi ayarlarını aç")
        assertTrue(cmd is OfflineCommand.OpenDeviceSetting)
        assertEquals(com.niko.ai.offline.DeviceSetting.WIFI, (cmd as OfflineCommand.OpenDeviceSetting).screen)
    }

    @Test
    fun navigateParse() {
        assertTrue(parser.parse("Taksim'e yol tarifi") is OfflineCommand.Navigate)
    }

    @Test
    fun openUrlParse() {
        assertTrue(parser.parse("example.com'u aç") is OfflineCommand.OpenUrl)
    }

    @Test
    fun shareTextParse() {
        assertTrue(parser.parse("şunu paylaş: merhaba dünya") is OfflineCommand.ShareText)
    }

    @Test
    fun copyTextParse() {
        assertTrue(parser.parse("şunu kopyala: abc123") is OfflineCommand.CopyText)
    }

    @Test
    fun calendarEventParse() {
        assertTrue(parser.parse("yarın 15:00'te toplantı ekle") is OfflineCommand.AddCalendarEvent)
    }

    @Test
    fun createReminder() {
        assertTrue(parser.parse("bana yarın saat 9'da toplantıyı hatırlat") is OfflineCommand.CreateReminder)
    }

    @Test
    fun showProjectsEvenWithRememberWord() {
        // "kaydettiğim" contains "kaydet" but the project rule must win.
        assertTrue(parser.parse("kaydettiğim projeleri göster") is OfflineCommand.ShowProjects)
    }

    @Test
    fun recallPreviousProjectContinuesProject() {
        // "Recall my previous project" should recall a project + its stored progress, not just list.
        assertTrue(parser.parse("Önceki projemi hatırla") is OfflineCommand.ContinueProject)
    }

    @Test
    fun continueGameProject() {
        assertTrue(parser.parse("oyunuma devam edelim") is OfflineCommand.ContinueProject)
    }

    @Test
    fun createProjectWithColonName() {
        val cmd = parser.parse("yeni proje: Niko mobil uygulaması")
        assertTrue(cmd is OfflineCommand.CreateProject)
        assertEquals("Niko mobil uygulaması", (cmd as OfflineCommand.CreateProject).name)
    }

    @Test
    fun createProjectWithoutColonStripsBoilerplate() {
        val cmd = parser.parse("bisiklet turu projesi oluştur")
        assertTrue(cmd is OfflineCommand.CreateProject)
        assertEquals("bisiklet turu", (cmd as OfflineCommand.CreateProject).name)
    }

    @Test
    fun listProjects() {
        assertTrue(parser.parse("projelerim neler?") is OfflineCommand.ShowProjects)
    }

    @Test
    fun shortPreference() {
        val cmd = parser.parse("bundan sonra daha kısa konuş")
        assertTrue(cmd is OfflineCommand.SetPreference)
        assertEquals(ResponseLength.SHORT, (cmd as OfflineCommand.SetPreference).length)
    }

    @Test
    fun wittyPreference() {
        val cmd = parser.parse("biraz esprili ol")
        assertTrue(cmd is OfflineCommand.SetPreference)
        assertEquals(Personality.WITTY, (cmd as OfflineCommand.SetPreference).personality)
    }

    @Test
    fun readPhotoOpensVision() {
        assertTrue(parser.parse("fotoğrafı oku") is OfflineCommand.OpenVision)
    }

    @Test
    fun analyzeImageOpensVision() {
        assertTrue(parser.parse("bu resmi analiz et") is OfflineCommand.OpenVision)
    }

    @Test
    fun professionalPreferenceIsNotVision() {
        // "resmi ol" contains "resmi" but has no read/analyse verb → must stay a preference.
        val cmd = parser.parse("resmi ol")
        assertTrue(cmd is OfflineCommand.SetPreference)
        assertEquals(Personality.PROFESSIONAL, (cmd as OfflineCommand.SetPreference).personality)
    }

    @Test
    fun adviceQueryOpensSuggestions() {
        assertTrue(parser.parse("bugün bana ne önerirsin?") is OfflineCommand.OpenSuggestions)
    }

    @Test
    fun whatShouldIDoOpensSuggestions() {
        assertTrue(parser.parse("bugün ne yapmalıyım?") is OfflineCommand.OpenSuggestions)
    }

    @Test
    fun helpMeOpensSuggestions() {
        assertTrue(parser.parse("Niko, bana yardımcı ol") is OfflineCommand.OpenSuggestions)
    }

    @Test
    fun smallTalkIsNotASuggestion() {
        // "nasılsın" must not be swallowed by the suggestions rule.
        assertNull(parser.parse("merhaba, bugün nasılsın?"))
    }

    @Test
    fun panelOpensDashboard() {
        assertTrue(parser.parse("Niko, panelimi aç") is OfflineCommand.OpenDashboard)
    }

    @Test
    fun overviewPhrasesOpenDashboard() {
        assertTrue(parser.parse("genel bakış göster") is OfflineCommand.OpenDashboard)
        assertTrue(parser.parse("günlük özet") is OfflineCommand.OpenDashboard)
        assertTrue(parser.parse("gösterge paneli") is OfflineCommand.OpenDashboard)
        assertTrue(parser.parse("durum panosu") is OfflineCommand.OpenDashboard)
    }

    @Test
    fun dashboardDoesNotStealSuggestionsOrDateQueries() {
        // The dashboard triggers must not swallow the existing suggestion / date / smalltalk phrases.
        assertTrue(parser.parse("bugün bana ne önerirsin?") is OfflineCommand.OpenSuggestions)
        assertTrue(parser.parse("bugün günlerden ne?") is OfflineCommand.DateQuery)
        assertNull(parser.parse("merhaba, bugün nasılsın?"))
    }

    @Test
    fun memoryWordOpensKnowledgeSearchWithTopic() {
        val cmd = parser.parse("hafızamda matematik formüllerini ara")
        assertTrue(cmd is OfflineCommand.SearchKnowledge)
        val q = (cmd as OfflineCommand.SearchKnowledge).query
        assertTrue(q != null && q.contains("matematik"))
    }

    @Test
    fun whatDoYouKnowAboutOpensKnowledgeSearch() {
        val cmd = parser.parse("kuantum fiziği hakkında ne biliyorsun?")
        assertTrue(cmd is OfflineCommand.SearchKnowledge)
        val q = (cmd as OfflineCommand.SearchKnowledge).query
        assertTrue(q != null && q.contains("kuantum"))
    }

    @Test
    fun bareWhatDoYouKnowHasNullQuery() {
        val cmd = parser.parse("Niko, ne biliyorsun?")
        assertTrue(cmd is OfflineCommand.SearchKnowledge)
        assertNull((cmd as OfflineCommand.SearchKnowledge).query)
    }

    @Test
    fun notesSearchOpensKnowledgeSearch() {
        val cmd = parser.parse("notlarımda tatil planını ara")
        assertTrue(cmd is OfflineCommand.SearchKnowledge)
        val q = (cmd as OfflineCommand.SearchKnowledge).query
        assertTrue(q != null && q.contains("tatil"))
    }

    @Test
    fun internetSearchStaysResearchNotKnowledge() {
        // "internette … araştır" must remain web research, not a memory search.
        assertTrue(parser.parse("internette kuantum fiziğini araştır") is OfflineCommand.OpenResearch)
    }

    @Test
    fun researchVerbOpensResearchAndStripsCommandWords() {
        val cmd = parser.parse("İstanbul'un nüfusunu araştır")
        assertTrue(cmd is OfflineCommand.OpenResearch)
        assertEquals("İstanbul'un nüfusunu", (cmd as OfflineCommand.OpenResearch).query)
    }

    @Test
    fun internetSearchOpensResearch() {
        val cmd = parser.parse("internette iklim değişikliğini ara")
        assertTrue(cmd is OfflineCommand.OpenResearch)
        assertEquals("iklim değişikliğini", (cmd as OfflineCommand.OpenResearch).query)
    }

    @Test
    fun currentNewsKeepsContentWords() {
        val cmd = parser.parse("güncel haberleri araştır")
        assertTrue(cmd is OfflineCommand.OpenResearch)
        // "güncel" and "haberleri" are content, only the verb "araştır" is stripped.
        assertEquals("güncel haberleri", (cmd as OfflineCommand.OpenResearch).query)
    }

    @Test
    fun bareResearchVerbHasNullQuery() {
        val cmd = parser.parse("araştır")
        assertTrue(cmd is OfflineCommand.OpenResearch)
        assertNull((cmd as OfflineCommand.OpenResearch).query)
    }

    @Test
    fun callingSomeoneIsNotResearch() {
        // "birini ara" (call someone) must not misfire as a web research command.
        assertTrue(parser.parse("birini ara") !is OfflineCommand.OpenResearch)
    }

    @Test
    fun taskPhraseOpensAgentWithGoal() {
        val cmd = parser.parse("görev yap: pili söyle ve feneri aç")
        assertTrue(cmd is OfflineCommand.OpenAgent)
        val goal = (cmd as OfflineCommand.OpenAgent).goal
        assertTrue(goal != null && goal.contains("pili"))
    }

    @Test
    fun agentPhraseWithoutColonStripsCommandWords() {
        val cmd = parser.parse("sırayla yap pili söyle")
        assertTrue(cmd is OfflineCommand.OpenAgent)
        val goal = (cmd as OfflineCommand.OpenAgent).goal
        // "sırayla" and "yap" are command words; only the real task survives.
        assertEquals("pili söyle", goal)
    }

    @Test
    fun calendarIsNotAgent() {
        // "ajandamı aç" (open my calendar) must not be swallowed by the agent rule.
        assertTrue(parser.parse("ajandamı aç") !is OfflineCommand.OpenAgent)
    }

    @Test
    fun pdfOpensDocument() {
        assertTrue(parser.parse("pdf oku") is OfflineCommand.OpenDocument)
    }

    @Test
    fun summarizeDocumentOpensDocument() {
        assertTrue(parser.parse("belgeyi özetle") is OfflineCommand.OpenDocument)
        assertTrue(parser.parse("dosyayı oku") is OfflineCommand.OpenDocument)
    }

    @Test
    fun documentaryIsNotDocumentAnalysis() {
        // "belgesel aç" (open a documentary) contains "belge" but must NOT open document analysis.
        assertTrue(parser.parse("belgesel aç") !is OfflineCommand.OpenDocument)
    }

    @Test
    fun openCameraStillOpensApp() {
        val cmd = parser.parse("kamerayı aç")
        assertTrue(cmd is OfflineCommand.OpenExternalApp)
        assertEquals(AppTarget.CAMERA, (cmd as OfflineCommand.OpenExternalApp).target)
    }

    @Test
    fun goOffline() {
        assertTrue(parser.parse("interneti kapat") is OfflineCommand.GoOffline)
    }

    @Test
    fun flashlightOn() {
        val cmd = parser.parse("feneri aç")
        assertTrue(cmd is OfflineCommand.Flashlight)
        assertTrue((cmd as OfflineCommand.Flashlight).on)
    }

    @Test
    fun arithmeticIsCalculate() {
        assertTrue(parser.parse("12 * 7") is OfflineCommand.Calculate)
    }

    @Test
    fun smallTalkGoesToAi() {
        assertNull(parser.parse("merhaba, bugün nasılsın?"))
    }

    // --- Whole-phone control (accessibility global actions) ---

    private fun globalKind(input: String): GlobalActionKind? =
        (parser.parse(input) as? OfflineCommand.GlobalAction)?.kind

    @Test
    fun homeAction() {
        assertEquals(GlobalActionKind.HOME, globalKind("ana ekrana dön"))
        assertEquals(GlobalActionKind.HOME, globalKind("ana sayfaya git"))
    }

    @Test
    fun backAction() {
        assertEquals(GlobalActionKind.BACK, globalKind("geri git"))
        assertEquals(GlobalActionKind.BACK, globalKind("geri dön"))
    }

    @Test
    fun recentsAction() {
        assertEquals(GlobalActionKind.RECENTS, globalKind("son uygulamaları aç"))
    }

    @Test
    fun notificationsAction() {
        assertEquals(GlobalActionKind.NOTIFICATIONS, globalKind("bildirimleri aç"))
    }

    @Test
    fun quickSettingsAction() {
        assertEquals(GlobalActionKind.QUICK_SETTINGS, globalKind("hızlı ayarları aç"))
    }

    @Test
    fun lockScreenAction() {
        assertEquals(GlobalActionKind.LOCK_SCREEN, globalKind("ekranı kilitle"))
        assertEquals(GlobalActionKind.LOCK_SCREEN, globalKind("telefonu kilitle"))
    }

    @Test
    fun screenshotAction() {
        assertEquals(GlobalActionKind.SCREENSHOT, globalKind("ekran görüntüsü al"))
    }

    @Test
    fun goHomeDoesNotBecomeNavigation() {
        // "ana ekrana git" must be HOME, not a Navigate to a place.
        assertEquals(GlobalActionKind.HOME, globalKind("ana ekrana git"))
    }

    @Test
    fun goingToAPlaceIsStillNavigation() {
        // A real destination must NOT be swallowed by the global-action rules.
        assertTrue(parser.parse("eve git") is OfflineCommand.Navigate)
    }

    // --- Media / ringer / DND / photo / contact-number ---

    @Test
    fun mediaPlayPause() {
        val c = parser.parse("müziği duraklat")
        assertTrue(c is OfflineCommand.MediaControl)
        assertEquals(MediaAction.PLAY_PAUSE, (c as OfflineCommand.MediaControl).action)
    }

    @Test
    fun mediaPlay() {
        assertEquals(MediaAction.PLAY_PAUSE, (parser.parse("müzik çal") as? OfflineCommand.MediaControl)?.action)
    }

    @Test
    fun mediaNext() {
        assertEquals(MediaAction.NEXT, (parser.parse("sonraki şarkı") as? OfflineCommand.MediaControl)?.action)
    }

    @Test
    fun mediaPrevious() {
        assertEquals(MediaAction.PREVIOUS, (parser.parse("önceki şarkıya dön") as? OfflineCommand.MediaControl)?.action)
    }

    @Test
    fun studyPhraseIsNotMedia() {
        // "ders çalışıyorum" (the standing/wake phrase) must NOT become a media command.
        assertNull(parser.parse("ders çalışıyorum"))
    }

    @Test
    fun alarmClockWordIsNotMedia() {
        // "çalar saat" contains "çal" but must not be mistaken for media control.
        assertFalse(parser.parse("çalar saat kur") is OfflineCommand.MediaControl)
    }

    @Test
    fun ringerVibrate() {
        assertEquals(RingerModeKind.VIBRATE, (parser.parse("telefonu titreşime al") as? OfflineCommand.SetRinger)?.mode)
    }

    @Test
    fun ringerSilent() {
        assertEquals(RingerModeKind.SILENT, (parser.parse("zili kapat") as? OfflineCommand.SetRinger)?.mode)
    }

    @Test
    fun doNotDisturbOn() {
        val c = parser.parse("rahatsız etme modunu aç")
        assertTrue(c is OfflineCommand.DoNotDisturb)
        assertTrue((c as OfflineCommand.DoNotDisturb).on)
    }

    @Test
    fun doNotDisturbOff() {
        val c = parser.parse("rahatsız etme modunu kapat")
        assertTrue(c is OfflineCommand.DoNotDisturb)
        assertFalse((c as OfflineCommand.DoNotDisturb).on)
    }

    @Test
    fun takePhoto() {
        assertTrue(parser.parse("fotoğraf çek") is OfflineCommand.TakePhoto)
    }

    @Test
    fun contactNumberQuery() {
        val c = parser.parse("Ahmet'in numarası ne")
        assertTrue(c is OfflineCommand.ContactNumberQuery)
        assertEquals("Ahmet", (c as OfflineCommand.ContactNumberQuery).name)
    }

    // --- Screen control (brightness / auto-rotate / extra settings screens) ---

    @Test
    fun brightnessPercent() {
        val c = parser.parse("parlaklığı yüzde 40 yap")
        assertTrue(c is OfflineCommand.SetBrightness)
        assertEquals(40, (c as OfflineCommand.SetBrightness).percent)
    }

    @Test
    fun brightnessUp() {
        assertEquals(90, (parser.parse("parlaklığı artır") as? OfflineCommand.SetBrightness)?.percent)
    }

    @Test
    fun brightnessSettingsScreenStillOpens() {
        // "parlaklık ayarları" (with "ayar") opens the Display settings screen, not a direct set.
        val c = parser.parse("parlaklık ayarlarını aç")
        assertTrue(c is OfflineCommand.OpenDeviceSetting)
        assertEquals(DeviceSetting.DISPLAY, (c as OfflineCommand.OpenDeviceSetting).screen)
    }

    @Test
    fun autoRotateOff() {
        val c = parser.parse("otomatik döndürmeyi kapat")
        assertTrue(c is OfflineCommand.SetAutoRotate)
        assertFalse((c as OfflineCommand.SetAutoRotate).on)
    }

    @Test
    fun nfcSettings() {
        assertEquals(
            DeviceSetting.NFC,
            (parser.parse("nfc ayarlarını aç") as? OfflineCommand.OpenDeviceSetting)?.screen,
        )
    }

    @Test
    fun vpnSettings() {
        assertEquals(
            DeviceSetting.VPN,
            (parser.parse("vpn ayarlarını aç") as? OfflineCommand.OpenDeviceSetting)?.screen,
        )
    }

    // --- Contacts / call log / alarms / status / app management ---

    @Test
    fun addContact() {
        val c = parser.parse("kişi ekle: Ahmet 0555 123 45 67")
        assertTrue(c is OfflineCommand.AddContact)
        c as OfflineCommand.AddContact
        assertEquals("Ahmet", c.name)
        assertEquals("05551234567", c.number)
    }

    @Test
    fun showCallLog() {
        assertTrue(parser.parse("arama geçmişini aç") is OfflineCommand.ShowCallLog)
    }

    @Test
    fun showAlarms() {
        assertTrue(parser.parse("alarmları göster") is OfflineCommand.ShowAlarms)
    }

    @Test
    fun deviceStatus() {
        assertTrue(parser.parse("telefon durumu") is OfflineCommand.DeviceStatus)
    }

    @Test
    fun manageAppUninstall() {
        val c = parser.parse("Trendyol uygulamasını kaldır")
        assertTrue(c is OfflineCommand.ManageApp)
        c as OfflineCommand.ManageApp
        assertEquals(AppOp.UNINSTALL, c.op)
        assertEquals("Trendyol", c.name)
    }

    @Test
    fun openNamedAppIsNotManageApp() {
        // "X uygulamasını aç" must still open the app, not trigger app management.
        assertFalse(parser.parse("Trendyol uygulamasını aç") is OfflineCommand.ManageApp)
    }
}
