package com.niko.ai.offline

import android.net.Uri
import android.view.KeyEvent
import com.niko.ai.accessibility.AccessibilityController
import com.niko.ai.accessibility.GlobalActionKind
import com.niko.ai.accessibility.NikoAccessibilityService
import com.niko.ai.core.TURKISH
import com.niko.ai.core.normalizeTr
import com.niko.ai.domain.model.Memory
import com.niko.ai.domain.model.MemoryCategory
import com.niko.ai.domain.model.NikoSettings
import com.niko.ai.domain.model.ProjectDetail
import com.niko.ai.domain.model.Reminder
import com.niko.ai.domain.model.ResponseSource
import com.niko.ai.domain.repository.MemoryRepository
import com.niko.ai.domain.repository.ProjectRepository
import com.niko.ai.domain.repository.ReminderRepository
import com.niko.ai.domain.repository.SettingsRepository
import com.niko.ai.intelligence.PersonaProfile
import com.niko.ai.offline.tools.DateCalc
import com.niko.ai.offline.tools.FinanceCalc
import com.niko.ai.offline.tools.HealthCalc
import com.niko.ai.offline.tools.MathExtras
import com.niko.ai.offline.tools.Motivation
import com.niko.ai.offline.tools.NumberFun
import com.niko.ai.offline.tools.PasswordGenerator
import com.niko.ai.offline.tools.RandomPlay
import com.niko.ai.offline.tools.UnitConverter
import com.niko.ai.tools.AndroidTools
import com.niko.ai.tools.ToolRegistry
import com.niko.ai.background.ReminderScheduler
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import kotlin.random.asKotlinRandom

/** Executes parsed [OfflineCommand]s against real device tools and local storage. */
class OfflineCommandExecutor(
    private val tools: AndroidTools,
    private val reminderRepository: ReminderRepository,
    private val reminderScheduler: ReminderScheduler,
    private val memoryRepository: MemoryRepository,
    private val projectRepository: ProjectRepository,
    private val settingsRepository: SettingsRepository,
) {

    suspend fun execute(command: OfflineCommand, settings: NikoSettings): CommandResult = when (command) {
        OfflineCommand.TimeQuery -> {
            val time = SimpleDateFormat("HH:mm", TURKISH).format(Date())
            CommandResult("Saat şu an $time.")
        }

        OfflineCommand.DateQuery -> {
            val date = SimpleDateFormat("d MMMM yyyy, EEEE", TURKISH).format(Date())
            CommandResult("Bugün $date.")
        }

        OfflineCommand.OpenNotes ->
            CommandResult("Notlarını açıyorum.", navTarget = "memory")

        is OfflineCommand.Calculate -> {
            val result = Calculator.tryEvaluate(command.expression)
            if (result == null) {
                CommandResult("Bu işlemi çözemedim, biraz daha net yazar mısın?", success = false)
            } else {
                CommandResult("Sonuç: ${formatNumber(result)}")
            }
        }

        is OfflineCommand.CreateReminder -> {
            if (!ToolRegistry.isAllowed(ToolRegistry.ToolId.SET_REMINDER)) {
                CommandResult("Bu işlem şu an kapalı.", success = false)
            } else {
                val reminder = Reminder(
                    title = command.title,
                    triggerAtMillis = command.triggerAt,
                    repeat = command.repeat,
                )
                val id = reminderRepository.add(reminder)
                reminderScheduler.schedule(reminder.copy(id = id))
                CommandResult(
                    PersonaProfile.confirm(
                        settings.personality,
                        "\"${command.title}\" için ${command.whenLabel} hatırlatıcı kurdum.",
                    ),
                    navTarget = "reminders",
                )
            }
        }

        OfflineCommand.ShowReminders -> {
            val active = reminderRepository.active().sortedBy { it.triggerAtMillis }
            val text = if (active.isEmpty()) {
                "Şu an aktif hatırlatıcın yok."
            } else {
                val fmt = SimpleDateFormat("d MMM HH:mm", TURKISH)
                val lines = active.take(5).joinToString("\n") { "• ${it.title} — ${fmt.format(Date(it.triggerAtMillis))}" }
                "Aktif hatırlatıcıların:\n$lines"
            }
            CommandResult(text, navTarget = "reminders")
        }

        OfflineCommand.ShowProjects -> {
            val projects = projectRepository.all()
            val text = if (projects.isEmpty()) {
                "Kayıtlı projen yok. \"Yeni proje: ...\" diyerek oluşturabilirsin."
            } else {
                val lines = projects.take(8).joinToString("\n") { "• ${it.name}" }
                "Kayıtlı projelerin:\n$lines"
            }
            CommandResult(text, navTarget = "projects")
        }

        OfflineCommand.OpenVision ->
            CommandResult(
                "Görsel zekâyı açıyorum. Bir görsel seç ya da fotoğraf çek; çevrimiçiysem yorumlar, " +
                    "değilsem metni okurum.",
                navTarget = "vision",
            )

        OfflineCommand.OpenDocument ->
            CommandResult(
                "Belge analizini açıyorum. Bir PDF ya da metin dosyası seç; metni cihazda çıkarırım, " +
                    "çevrimiçiysem özetleyebilir ya da sorularını yalnızca belgeye dayanarak yanıtlayabilirim.",
                navTarget = "document",
            )

        OfflineCommand.OpenSuggestions ->
            CommandResult(
                "Kayıtlı projelerine ve hatırlatıcılarına bakıp önerilerimi getiriyorum.",
                navTarget = "suggestions",
            )

        OfflineCommand.OpenDashboard ->
            CommandResult(
                "Panelini açıyorum: bugünkü hatırlatıcıların, aktif projelerin ve internetsiz " +
                    "çalışan özelliklerim burada.",
                navTarget = "dashboard",
            )

        is OfflineCommand.OpenAgent -> {
            val goal = command.goal?.trim().orEmpty()
            val target = if (goal.isBlank()) "agent" else "agent?goal=${Uri.encode(goal)}"
            val text = if (goal.isBlank()) {
                "Ajan modunu açıyorum. Ne yapmamı istediğini yaz; önce bir plan önereceğim, sen " +
                    "onaylayınca adımları çalıştırırım."
            } else {
                "\"$goal\" için bir plan hazırlayıp onayına sunacağım."
            }
            CommandResult(text, navTarget = target)
        }

        is OfflineCommand.SearchKnowledge -> {
            val q = command.query?.trim().orEmpty()
            val results = if (q.isBlank()) {
                memoryRepository.recent(limit = 8)
            } else {
                memoryRepository.findRelevant(q, limit = 8)
            }
            val navTarget = if (q.isBlank()) "memory" else "memory?q=${Uri.encode(q)}"
            val text = if (results.isEmpty()) {
                if (q.isBlank()) {
                    "Hafızamda henüz kayıtlı bir bilgi yok. \"Not al: ...\" diyerek ekleyebilirsin."
                } else {
                    "\"$q\" hakkında hafızamda kayıtlı bir bilgi bulamadım. İstersen \"Not al: ...\" " +
                        "diyerek ekleyebilirim."
                }
            } else {
                val header = if (q.isBlank()) {
                    "Hafızamdaki önemli kayıtlar:"
                } else {
                    "\"$q\" hakkında hafızamda bunları buldum:"
                }
                val lines = results.take(5).joinToString("\n") { mem ->
                    "• ${mem.title.ifBlank { mem.content.take(60) }}"
                }
                "$header\n$lines"
            }
            CommandResult(text, navTarget = navTarget)
        }

        is OfflineCommand.OpenResearch -> {
            val q = command.query?.trim().orEmpty()
            val target = if (q.isBlank()) "research" else "research?q=${Uri.encode(q)}"
            val text = if (q.isBlank()) {
                "Araştırma modunu açıyorum. Ne araştırmamı istersin?"
            } else {
                "\"$q\" için internette gerçek kaynaklar arıyorum."
            }
            CommandResult(text, navTarget = target)
        }

        is OfflineCommand.CreateProject -> {
            val id = projectRepository.create(command.name)
            CommandResult(
                "\"${command.name}\" projesini oluşturdum. Aşama, karar ve görevleri ekleyebilirsin.",
                navTarget = "project/$id",
            )
        }

        is OfflineCommand.ContinueProject -> {
            val project = command.query?.let { projectRepository.findByName(it) }
                ?: projectRepository.mostRecentActive()
            if (project == null) {
                CommandResult(
                    "Devam edebileceğim kayıtlı bir proje bulamadım. \"Yeni proje: ...\" diyerek oluşturabiliriz.",
                    success = false,
                    navTarget = "projects",
                )
            } else {
                val detail = projectRepository.detail(project.id)
                CommandResult(buildProjectRecall(detail), navTarget = "project/${project.id}")
            }
        }

        is OfflineCommand.RememberNote -> {
            val isProject = command.content.normalizeTr().contains("proje")
            val title = command.content.lineSequence().first().take(48)
            memoryRepository.save(
                Memory(
                    category = if (isProject) MemoryCategory.PROJECT else MemoryCategory.NOTE,
                    title = title,
                    content = command.content,
                ),
            )
            CommandResult("Aklımda tuttum: \"$title\".")
        }

        is OfflineCommand.OpenNamedApp -> {
            if (tools.openAppByName(command.name)) {
                CommandResult("“${command.name}” açılıyor.")
            } else {
                CommandResult(
                    "“${command.name}” adlı bir uygulama bulamadım. Tam adını söyleyip tekrar dener misin?",
                    success = false,
                )
            }
        }

        is OfflineCommand.OpenExternalApp -> {
            if (!ToolRegistry.isAppTargetAllowed(command.target)) {
                CommandResult("${command.label} için iznim yok.", success = false)
            } else if (tools.openApp(command.target)) {
                CommandResult("${command.label} açılıyor.")
            } else {
                CommandResult("${command.label} bu cihazda bulunamadı ya da açılamadı.", success = false)
            }
        }

        OfflineCommand.GoOffline -> {
            settingsRepository.update { it.copy(offlineOnly = true) }
            CommandResult("Çevrimdışı moda geçtim. Artık yalnızca cihazdaki özellikleri kullanacağım.")
        }

        OfflineCommand.GoOnline -> {
            settingsRepository.update { it.copy(offlineOnly = false) }
            CommandResult("Çevrimiçi moda döndüm. İnternet varsa yapay zekâyı yeniden kullanabilirim.")
        }

        is OfflineCommand.Flashlight -> {
            val ok = tools.setFlashlight(command.on)
            when {
                ok && command.on -> CommandResult("Feneri açtım.")
                ok && !command.on -> CommandResult("Feneri kapattım.")
                else -> CommandResult("Bu cihazda feneri kontrol edemedim.", success = false)
            }
        }

        OfflineCommand.BatteryQuery -> {
            val info = tools.batteryInfo()
            if (info.percent < 0) {
                CommandResult("Pil durumunu okuyamadım.", success = false)
            } else {
                val state = if (info.charging) "şarj oluyor" else "şarj olmuyor"
                CommandResult("Pil %${info.percent} ve şu an $state.")
            }
        }

        OfflineCommand.StorageQuery -> {
            val info = tools.storageInfo()
            CommandResult(
                "Boş alan: ${tools.formatBytes(info.freeBytes)} / ${tools.formatBytes(info.totalBytes)}.",
            )
        }

        OfflineCommand.NetworkQuery -> {
            val kind = tools.networkKind()
            val text = when (kind) {
                AndroidTools.NetKind.WIFI -> "Wi-Fi'ye bağlısın."
                AndroidTools.NetKind.CELLULAR -> "Mobil veriye bağlısın."
                AndroidTools.NetKind.ETHERNET -> "Kablolu ağa bağlısın."
                AndroidTools.NetKind.OTHER -> "Bir ağa bağlısın."
                AndroidTools.NetKind.NONE -> "Şu an internet bağlantın yok."
            }
            CommandResult(text)
        }

        is OfflineCommand.ConvertUnit -> {
            val result = UnitConverter.convert(command.value, command.from, command.to)
            if (result == null) {
                CommandResult("Bu iki birimi birbirine çeviremiyorum.", success = false)
            } else {
                CommandResult("${formatNumber(command.value)} ${command.from} = ${formatNumber(result)} ${command.to}")
            }
        }

        is OfflineCommand.RollDice -> {
            val rolls = RandomPlay.rollDice(command.count, command.sides, secureRandom())
            val text = if (rolls.size == 1) {
                "🎲 ${rolls.first()}"
            } else {
                "🎲 ${rolls.joinToString(", ")} — toplam ${rolls.sum()}"
            }
            CommandResult(text)
        }

        OfflineCommand.FlipCoin ->
            CommandResult(if (RandomPlay.flipCoin(secureRandom())) "Yazı geldi. 🪙" else "Tura geldi. 🪙")

        is OfflineCommand.PickNumber -> {
            val x = RandomPlay.pickNumber(command.min, command.max, secureRandom())
            CommandResult("${minOf(command.min, command.max)} ile ${maxOf(command.min, command.max)} arası: $x")
        }

        is OfflineCommand.ChooseFrom -> {
            val pick = RandomPlay.chooseFrom(command.options, secureRandom())
            if (pick == null) {
                CommandResult("Seçecek bir şey bulamadım.", success = false)
            } else {
                CommandResult("Seçtim: $pick")
            }
        }

        is OfflineCommand.DaysUntilDate -> {
            when (val days = DateCalc.daysUntilNext(LocalDate.now(), command.month, command.day)) {
                null -> CommandResult("Bu tarihi anlayamadım.", success = false)
                0L -> CommandResult("${command.label} bugün! 🎉")
                else -> CommandResult("${command.label} için $days gün kaldı.")
            }
        }

        is OfflineCommand.DateAfterDays -> {
            val date = DateCalc.dateAfter(LocalDate.now(), command.days)
            CommandResult("${command.days} gün sonra: ${DateCalc.formatTr(date)}")
        }

        is OfflineCommand.GeneratePassword -> {
            val pw = PasswordGenerator.generate(command.length, command.symbols, secureRandom())
            CommandResult("İşte güçlü bir şifre:\n$pw\n\nBunu güvenli bir yere kaydet; ekranda bırakma.")
        }

        is OfflineCommand.PercentOf ->
            CommandResult(
                "${formatNumber(command.whole)} sayısının yüzde ${formatNumber(command.percent)}'i = " +
                    formatNumber(MathExtras.percentOf(command.whole, command.percent)),
            )

        is OfflineCommand.WhatPercent -> {
            val r = MathExtras.whatPercent(command.part, command.whole)
            if (r == null) {
                CommandResult("Sıfıra bölemem.", success = false)
            } else {
                CommandResult(
                    "${formatNumber(command.part)}, ${formatNumber(command.whole)} sayısının yüzde " +
                        "${formatNumber(r)}'idir.",
                )
            }
        }

        is OfflineCommand.PercentChange -> {
            val r = MathExtras.percentChange(command.from, command.to)
            if (r == null) {
                CommandResult("Sıfırdan değişim oranı hesaplanamaz.", success = false)
            } else {
                val yon = if (r >= 0) "artış" else "azalış"
                CommandResult(
                    "${formatNumber(command.from)} → ${formatNumber(command.to)}: yüzde " +
                        "${formatNumber(kotlin.math.abs(r))} $yon.",
                )
            }
        }

        is OfflineCommand.SquareRoot -> {
            val r = MathExtras.squareRoot(command.value)
            if (r == null) {
                CommandResult("Negatif sayının karekökü yok (gerçek sayılarda).", success = false)
            } else {
                CommandResult("√${formatNumber(command.value)} = ${formatNumber(r)}")
            }
        }

        is OfflineCommand.Power ->
            CommandResult(
                "${formatNumber(command.base)}^${formatNumber(command.exponent)} = " +
                    formatNumber(MathExtras.power(command.base, command.exponent)),
            )

        is OfflineCommand.Factorial -> {
            val r = MathExtras.factorial(command.n)
            if (r == null) {
                CommandResult("Faktöriyeli 0 ile 20 arasında hesaplayabilirim.", success = false)
            } else {
                CommandResult("${command.n}! = $r")
            }
        }

        is OfflineCommand.Average -> {
            val r = MathExtras.average(command.values)
            if (r == null) {
                CommandResult("Ortalaması alınacak sayı bulamadım.", success = false)
            } else {
                CommandResult("Ortalama = ${formatNumber(r)}")
            }
        }

        is OfflineCommand.SplitBill -> {
            val s = FinanceCalc.splitBill(command.total, command.people, command.tipPercent)
            if (s == null) {
                CommandResult("Bunu bölemedim; kişi sayısını kontrol et.", success = false)
            } else {
                val tipNote = if (command.tipPercent > 0) {
                    " (yüzde ${formatNumber(command.tipPercent)} bahşiş dâhil, toplam ${formatNumber(s.totalWithTip)})"
                } else {
                    ""
                }
                CommandResult("Kişi başı ${formatNumber(s.perPerson)}$tipNote.")
            }
        }

        is OfflineCommand.Discount -> {
            val d = FinanceCalc.applyDiscount(command.price, command.percent)
            if (d == null) {
                CommandResult("İndirimi hesaplayamadım.", success = false)
            } else {
                CommandResult(
                    "Yüzde ${formatNumber(command.percent)} indirimle fiyat ${formatNumber(d.finalPrice)} " +
                        "(${formatNumber(d.saved)} tasarruf).",
                )
            }
        }

        is OfflineCommand.BmiQuery -> {
            val b = HealthCalc.bmi(command.weightKg, command.heightCm)
            if (b == null) {
                CommandResult("Boy ve kiloyu anlayamadım.", success = false)
            } else {
                CommandResult(
                    "Vücut kitle indeksin ${formatNumber(b.value)} — ${b.category}. (Bu tıbbi tavsiye değildir.)",
                )
            }
        }

        is OfflineCommand.AgeFromDate -> {
            val birth = runCatching { LocalDate.of(command.year, command.month, command.day) }.getOrNull()
            val age = birth?.let { HealthCalc.ageInYears(it, LocalDate.now()) }
            if (age == null) {
                CommandResult("Bu doğum tarihini anlayamadım.", success = false)
            } else {
                CommandResult("$age yaşındasın.")
            }
        }

        is OfflineCommand.AgeFromYear -> {
            val age = LocalDate.now().year - command.year
            if (age < 0 || age > 150) {
                CommandResult("Bu yılı anlayamadım.", success = false)
            } else {
                CommandResult("Bu yıl $age yaşına bastın ya da basacaksın (doğum gününe göre değişir).")
            }
        }

        is OfflineCommand.ToRoman -> {
            val r = NumberFun.toRoman(command.value)
            if (r == null) {
                CommandResult("Roma rakamlarını 1 ile 3999 arasında yazabilirim.", success = false)
            } else {
                CommandResult("${command.value} = $r")
            }
        }

        is OfflineCommand.FromRoman -> {
            val r = NumberFun.fromRoman(command.roman)
            if (r == null) {
                CommandResult("Bu geçerli bir Roma rakamı değil.", success = false)
            } else {
                CommandResult("${command.roman.uppercase()} = $r")
            }
        }

        is OfflineCommand.NumberToWords -> {
            val r = NumberFun.toTurkishWords(command.value)
            if (r == null) {
                CommandResult("Bu sayıyı yazıya çeviremedim.", success = false)
            } else {
                CommandResult("${command.value} = $r")
            }
        }

        is OfflineCommand.SetAlarmClock -> {
            if (tools.openSetAlarm(command.hour, command.minute, command.label)) {
                CommandResult(String.format(TURKISH, "%02d:%02d için alarm kuruyorum.", command.hour, command.minute))
            } else {
                CommandResult("Alarmı kuramadım; saat uygulaması bulunamadı.", success = false)
            }
        }

        is OfflineCommand.SetTimer -> {
            if (tools.setTimer(command.seconds, command.label)) {
                CommandResult("${humanDuration(command.seconds)} sayaç başlattım.")
            } else {
                CommandResult("Sayacı başlatamadım; saat uygulaması bulunamadı.", success = false)
            }
        }

        is OfflineCommand.MakeCall -> {
            val who = if (command.isNumber) command.target else "“${command.target}”"
            val number = if (command.isNumber) command.target else tools.lookupContactNumber(command.target)
            when {
                number == null && !tools.hasContactsPermission() ->
                    CommandResult(
                        "Kişiyi bulmak için rehber iznine ihtiyacım var. Ayarlar'dan izin verebilir " +
                            "ya da numarayı söyleyebilirsin.",
                        success = false,
                    )
                number == null ->
                    CommandResult("“${command.target}” adını rehberde bulamadım. Numarayı söyler misin?", success = false)
                // Hands-free: place the call directly when the user granted CALL_PHONE.
                tools.canPlaceCall() && tools.placeCall(number) ->
                    CommandResult("$who aranıyor…")
                // Otherwise open the dialer prefilled (one tap).
                tools.dial(number) ->
                    CommandResult(
                        "$who için arama ekranını açtım — aramak için dokun. (Otomatik arama için " +
                            "Ayarlar'dan arama iznini verebilirsin.)",
                    )
                else -> CommandResult("Aramayı başlatamadım.", success = false)
            }
        }

        is OfflineCommand.SendSms -> {
            if (!ToolRegistry.isAllowed(ToolRegistry.ToolId.SEND_SMS)) {
                CommandResult("Mesaj göndermeye iznim yok.", success = false)
            } else {
                val number = if (command.isNumber) command.target else tools.lookupContactNumber(command.target)
                when {
                    number == null && !tools.hasContactsPermission() ->
                        CommandResult("Kişiyi bulmak için rehber izni gerekiyor; ya da numarayı söyle.", success = false)
                    number == null ->
                        CommandResult("“${command.target}” rehberde yok. Numarayı söyler misin?", success = false)
                    // Hands-free: send directly when the user granted SEND_SMS and there is a body.
                    command.body.isNotBlank() && tools.canSendSms() && tools.sendSmsDirect(number, command.body) ->
                        CommandResult("Mesajı gönderdim.")
                    // Otherwise open the composer prefilled (one tap to send).
                    tools.composeSms(number, command.body) ->
                        CommandResult("Mesajı hazırladım; göndermek için onayla. (Otomatik gönderim için SMS iznini ver.)")
                    else -> CommandResult("Mesaj uygulamasını açamadım.", success = false)
                }
            }
        }

        is OfflineCommand.WhatsAppMessage -> {
            if (!ToolRegistry.isAllowed(ToolRegistry.ToolId.SEND_WHATSAPP)) {
                CommandResult("WhatsApp mesajına iznim yok.", success = false)
            } else {
                val number = if (command.isNumber) command.target else tools.lookupContactNumber(command.target)
                when {
                    number != null && tools.whatsAppTo(number, command.body) ->
                        CommandResult("WhatsApp sohbetini açıyorum; göndermek için onayla.")
                    number == null ->
                        CommandResult("WhatsApp için numarayı bulamadım; numarayı söyler misin?", success = false)
                    else -> CommandResult("WhatsApp açılamadı. Kurulu mu?", success = false)
                }
            }
        }

        is OfflineCommand.ComposeEmail -> {
            if (!ToolRegistry.isAllowed(ToolRegistry.ToolId.COMPOSE_EMAIL)) {
                CommandResult("E-posta göndermeye iznim yok.", success = false)
            } else if (tools.composeEmail(command.to, "", command.body)) {
                CommandResult("E-postayı hazırladım; göndermek için onayla.")
            } else {
                CommandResult("E-posta uygulaması bulunamadı.", success = false)
            }
        }

        is OfflineCommand.ShareText -> {
            if (tools.shareText(command.text)) {
                CommandResult("Paylaşım penceresini açtım.")
            } else {
                CommandResult("Paylaşamadım.", success = false)
            }
        }

        is OfflineCommand.OpenUrl -> {
            if (tools.openUrl(command.url)) {
                CommandResult("${command.url} açılıyor.")
            } else {
                CommandResult("Bu bağlantıyı açamadım.", success = false)
            }
        }

        is OfflineCommand.WebSearch -> {
            if (tools.webSearch(command.query)) {
                CommandResult("“${command.query}” için internette arama açıyorum.")
            } else {
                CommandResult("Aramayı açamadım.", success = false)
            }
        }

        is OfflineCommand.Navigate -> {
            if (tools.navigateTo(command.place)) {
                CommandResult("“${command.place}” için yol tarifi açıyorum.")
            } else {
                CommandResult("Harita uygulaması bulunamadı.", success = false)
            }
        }

        is OfflineCommand.SetVolume -> {
            if (tools.setMediaVolumePercent(command.percent)) {
                CommandResult("Ses %${command.percent.coerceIn(0, 100)} yapıldı.")
            } else {
                CommandResult("Ses seviyesini değiştiremedim.", success = false)
            }
        }

        is OfflineCommand.MuteSound -> {
            if (tools.setMediaMuted(command.muted)) {
                CommandResult(if (command.muted) "Sesi kapattım." else "Sesi açtım.")
            } else {
                CommandResult("Sesi değiştiremedim.", success = false)
            }
        }

        is OfflineCommand.OpenDeviceSetting -> {
            val screen = when (command.screen) {
                DeviceSetting.WIFI -> AndroidTools.SettingScreen.WIFI
                DeviceSetting.BLUETOOTH -> AndroidTools.SettingScreen.BLUETOOTH
                DeviceSetting.MOBILE_DATA -> AndroidTools.SettingScreen.MOBILE_DATA
                DeviceSetting.LOCATION -> AndroidTools.SettingScreen.LOCATION
                DeviceSetting.DISPLAY -> AndroidTools.SettingScreen.DISPLAY
                DeviceSetting.SOUND -> AndroidTools.SettingScreen.SOUND
                DeviceSetting.BATTERY -> AndroidTools.SettingScreen.BATTERY
                DeviceSetting.AIRPLANE -> AndroidTools.SettingScreen.AIRPLANE
                DeviceSetting.APPS -> AndroidTools.SettingScreen.APPS
                DeviceSetting.DATE -> AndroidTools.SettingScreen.DATE
                DeviceSetting.NFC -> AndroidTools.SettingScreen.NFC
                DeviceSetting.DATA_USAGE -> AndroidTools.SettingScreen.DATA_USAGE
                DeviceSetting.VPN -> AndroidTools.SettingScreen.VPN
                DeviceSetting.DEFAULT_APPS -> AndroidTools.SettingScreen.DEFAULT_APPS
                DeviceSetting.SECURITY -> AndroidTools.SettingScreen.SECURITY
            }
            if (tools.openSettingScreen(screen)) {
                CommandResult("İlgili ayar ekranını açıyorum.")
            } else {
                CommandResult("Bu ayar ekranını açamadım.", success = false)
            }
        }

        is OfflineCommand.SetBrightness -> {
            if (!tools.canWriteSystemSettings()) {
                tools.openWriteSettings()
                CommandResult(
                    "Parlaklığı değiştirebilmem için \"sistem ayarlarını değiştirme\" izni gerekiyor. " +
                        "Ayarları açtım; Niko'ya izni verince tekrar söyle.",
                    success = false,
                )
            } else if (tools.setBrightnessPercent(command.percent)) {
                CommandResult("Parlaklığı %${command.percent.coerceIn(0, 100)} yaptım.")
            } else {
                CommandResult("Parlaklığı değiştiremedim.", success = false)
            }
        }

        is OfflineCommand.SetAutoRotate -> {
            if (!tools.canWriteSystemSettings()) {
                tools.openWriteSettings()
                CommandResult(
                    "Otomatik döndürmeyi değiştirebilmem için \"sistem ayarlarını değiştirme\" izni " +
                        "gerekiyor. Ayarları açtım; Niko'ya izni verince tekrar söyle.",
                    success = false,
                )
            } else if (tools.setAutoRotate(command.on)) {
                CommandResult(if (command.on) "Otomatik döndürmeyi açtım." else "Otomatik döndürmeyi kapattım.")
            } else {
                CommandResult("Otomatik döndürmeyi değiştiremedim.", success = false)
            }
        }

        is OfflineCommand.AddContact -> {
            if (!ToolRegistry.isAllowed(ToolRegistry.ToolId.ADD_CONTACT)) {
                CommandResult("Kişi eklemeye iznim yok.", success = false)
            } else if (tools.addContact(command.name, command.number)) {
                val who = if (command.name.isNotBlank()) " (${command.name})" else ""
                CommandResult("Kişi ekleme ekranını açtım$who; kaydetmek için onayla.")
            } else {
                CommandResult("Kişiler uygulamasını açamadım.", success = false)
            }
        }

        OfflineCommand.ShowCallLog -> {
            if (tools.showCallLog()) CommandResult("Arama geçmişini açtım.")
            else CommandResult("Arama geçmişini açamadım.", success = false)
        }

        OfflineCommand.ShowAlarms -> {
            if (tools.showAlarms()) CommandResult("Alarmları açtım.")
            else CommandResult("Saat uygulamasını açamadım.", success = false)
        }

        OfflineCommand.DeviceStatus -> {
            val b = tools.batteryInfo()
            val s = tools.storageInfo()
            val net = when (tools.networkKind()) {
                AndroidTools.NetKind.WIFI -> "Wi-Fi"
                AndroidTools.NetKind.CELLULAR -> "mobil veri"
                AndroidTools.NetKind.ETHERNET -> "kablolu ağ"
                AndroidTools.NetKind.OTHER -> "bir ağ"
                AndroidTools.NetKind.NONE -> "bağlantı yok"
            }
            val ringer = when (tools.currentRinger()) {
                AndroidTools.RingerMode.NORMAL -> "normal"
                AndroidTools.RingerMode.VIBRATE -> "titreşim"
                AndroidTools.RingerMode.SILENT -> "sessiz"
            }
            val batt = if (b.percent < 0) "pil bilinmiyor" else "pil %${b.percent}${if (b.charging) " (şarjda)" else ""}"
            CommandResult(
                "Telefon durumu: $batt; boş alan ${tools.formatBytes(s.freeBytes)} / " +
                    "${tools.formatBytes(s.totalBytes)}; ağ: $net; zil: $ringer.",
            )
        }

        is OfflineCommand.ManageApp -> {
            if (!ToolRegistry.isAllowed(ToolRegistry.ToolId.MANAGE_APP)) {
                CommandResult("Uygulama yönetimine iznim yok.", success = false)
            } else {
                val ok = when (command.op) {
                    AppOp.INFO -> tools.openAppDetails(command.name)
                    AppOp.UNINSTALL -> tools.uninstallApp(command.name)
                    AppOp.STORE -> tools.openInStore(command.name)
                }
                if (ok) {
                    CommandResult(
                        when (command.op) {
                            AppOp.INFO -> "“${command.name}” uygulama bilgisini açtım."
                            AppOp.UNINSTALL -> "“${command.name}” için kaldırma ekranını açtım; onayla."
                            AppOp.STORE -> "“${command.name}” mağaza sayfasını açtım."
                        },
                    )
                } else {
                    CommandResult("“${command.name}” adlı uygulamayı bulamadım.", success = false)
                }
            }
        }

        is OfflineCommand.CopyText -> {
            if (tools.copyToClipboard("Niko", command.text)) {
                CommandResult("Panoya kopyaladım.")
            } else {
                CommandResult("Kopyalayamadım.", success = false)
            }
        }

        is OfflineCommand.AddCalendarEvent -> {
            if (tools.addCalendarEvent(command.title, command.beginMillis, command.endMillis)) {
                CommandResult("“${command.title}” için takvim etkinliği açıyorum; kaydetmek için onayla.")
            } else {
                CommandResult("Takvim uygulaması bulunamadı.", success = false)
            }
        }

        is OfflineCommand.GlobalAction -> {
            if (!ToolRegistry.isAllowed(ToolRegistry.ToolId.GLOBAL_ACTION)) {
                CommandResult("Bu işlem için iznim yok.", success = false)
            } else if (!NikoAccessibilityService.isRunning()) {
                CommandResult(
                    "Telefonu yönetebilmem için Erişilebilirlik servisini açman gerekiyor: " +
                        "Ayarlar → Erişilebilirlik → Niko. (Niko ekranı okumaz; yalnızca bu sistem " +
                        "düğmelerine senin yerine basar.)",
                    success = false,
                )
            } else if (AccessibilityController.perform(command.kind)) {
                CommandResult(globalActionDone(command.kind))
            } else {
                CommandResult("Bu işlem bu Android sürümünde desteklenmiyor.", success = false)
            }
        }

        is OfflineCommand.MediaControl -> {
            val key = when (command.action) {
                MediaAction.PLAY_PAUSE -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                MediaAction.NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT
                MediaAction.PREVIOUS -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
                MediaAction.STOP -> KeyEvent.KEYCODE_MEDIA_STOP
            }
            if (tools.mediaControl(key)) {
                CommandResult(
                    when (command.action) {
                        MediaAction.PLAY_PAUSE -> "Oynat/duraklat komutunu gönderdim."
                        MediaAction.NEXT -> "Sonraki parçaya geçtim."
                        MediaAction.PREVIOUS -> "Önceki parçaya döndüm."
                        MediaAction.STOP -> "Medyayı durdurdum."
                    },
                )
            } else {
                CommandResult("Medya kontrolünü gönderemedim.", success = false)
            }
        }

        is OfflineCommand.SetRinger -> {
            val mode = when (command.mode) {
                RingerModeKind.NORMAL -> AndroidTools.RingerMode.NORMAL
                RingerModeKind.VIBRATE -> AndroidTools.RingerMode.VIBRATE
                RingerModeKind.SILENT -> AndroidTools.RingerMode.SILENT
            }
            if (tools.setRinger(mode)) {
                CommandResult(
                    when (command.mode) {
                        RingerModeKind.NORMAL -> "Zili normale aldım."
                        RingerModeKind.VIBRATE -> "Telefonu titreşime aldım."
                        RingerModeKind.SILENT -> "Telefonu sessize aldım."
                    },
                )
            } else if (command.mode == RingerModeKind.SILENT) {
                CommandResult(
                    "Sessize almak için \"Rahatsız Etme\" erişim izni gerekiyor; Ayarlar'dan verebilirsin.",
                    success = false,
                )
            } else {
                CommandResult("Zil modunu değiştiremedim.", success = false)
            }
        }

        is OfflineCommand.DoNotDisturb -> {
            if (!tools.hasDndAccess()) {
                tools.openDndAccessSettings()
                CommandResult(
                    "Rahatsız Etme modu için erişim izni gerekiyor. Ayarları açtım; Niko'ya izni verince " +
                        "tekrar söyle.",
                    success = false,
                )
            } else if (tools.setDoNotDisturb(command.on)) {
                CommandResult(if (command.on) "Rahatsız Etme modunu açtım." else "Rahatsız Etme modunu kapattım.")
            } else {
                CommandResult("Rahatsız Etme modunu değiştiremedim.", success = false)
            }
        }

        OfflineCommand.TakePhoto -> {
            if (tools.takePhoto()) {
                CommandResult("Kamerayı çekime hazır açtım; deklanşöre dokun.")
            } else {
                CommandResult("Kamera uygulaması bulunamadı.", success = false)
            }
        }

        is OfflineCommand.ContactNumberQuery -> {
            if (!ToolRegistry.isAllowed(ToolRegistry.ToolId.READ_CONTACT_NUMBER)) {
                CommandResult("Rehbere bakmaya iznim yok.", success = false)
            } else {
                val number = tools.lookupContactNumber(command.name)
                when {
                    number != null -> CommandResult("${command.name} için numara: $number")
                    !tools.hasContactsPermission() ->
                        CommandResult("Rehbere bakabilmem için izin gerekiyor; Ayarlar'dan verebilirsin.", success = false)
                    else -> CommandResult("“${command.name}” rehberde bulunamadı.", success = false)
                }
            }
        }

        OfflineCommand.Motivate -> CommandResult(Motivation.random(secureRandom()), source = ResponseSource.OFFLINE)

        OfflineCommand.Examples -> CommandResult(EXAMPLES_TR, source = ResponseSource.OFFLINE)

        OfflineCommand.Capabilities -> CommandResult(CAPABILITIES_TR, source = ResponseSource.OFFLINE)

        is OfflineCommand.SetPreference -> {
            settingsRepository.update { s ->
                s.copy(
                    responseLength = command.length ?: s.responseLength,
                    personality = command.personality ?: s.personality,
                )
            }
            val memo = buildString {
                command.length?.let { append("Kullanıcı yanıt uzunluğu tercihi: ${it.name}. ") }
                command.personality?.let { append("Kullanıcı ton/kişilik tercihi: ${it.name}.") }
            }.trim()
            if (memo.isNotBlank()) {
                memoryRepository.saveSmart(
                    Memory(
                        category = MemoryCategory.PREFERENCE,
                        title = "İletişim tercihi",
                        content = memo,
                        importance = 4,
                    ),
                )
            }
            // Acknowledge in the personality the user just selected (if any), so the tone of the
            // confirmation already reflects the change.
            val ackPersonality = command.personality ?: settings.personality
            CommandResult(PersonaProfile.confirm(ackPersonality, "${command.label}."))
        }
    }

    /** Honest project recall — reports ONLY what is stored; invents nothing. */
    private fun buildProjectRecall(detail: ProjectDetail?): String {
        if (detail == null) return "Projeyi bulamadım."
        val p = detail.project
        val sb = StringBuilder()
        sb.append("\"${p.name}\" projesine devam ediyoruz.")
        if (p.description.isNotBlank()) sb.append(" ${p.description.take(160)}")
        val summary = detail.lastSessionSummary
        if (summary != null) {
            sb.append("\nSon durum: ${summary.content.take(200)}")
        } else {
            detail.stages.lastOrNull()?.let { sb.append("\nSon aşama: ${it.content.take(160)}") }
        }
        val open = detail.openTasks
        if (open.isNotEmpty()) {
            sb.append("\nAçık görevler:")
            open.take(5).forEach { sb.append("\n• ${it.content.take(120)}") }
        }
        if (detail.entries.isEmpty()) {
            sb.append("\nHenüz bu projeye aşama, karar ya da görev eklenmemiş. İstersen birlikte ekleyelim.")
        }
        return sb.toString()
    }

    private fun formatNumber(value: Double): String {
        if (value == value.toLong().toDouble()) return value.toLong().toString()
        return String.format(TURKISH, "%.4f", value).trimEnd('0').trimEnd(',')
    }

    /** Cryptographically strong randomness for dice/coin/number/password. */
    private fun secureRandom() = SecureRandom().asKotlinRandom()

    private fun globalActionDone(kind: GlobalActionKind): String = when (kind) {
        GlobalActionKind.HOME -> "Ana ekrana döndüm."
        GlobalActionKind.BACK -> "Geri gittim."
        GlobalActionKind.RECENTS -> "Son uygulamaları açtım."
        GlobalActionKind.NOTIFICATIONS -> "Bildirim panelini açtım."
        GlobalActionKind.QUICK_SETTINGS -> "Hızlı ayarları açtım."
        GlobalActionKind.POWER_DIALOG -> "Güç menüsünü açtım."
        GlobalActionKind.LOCK_SCREEN -> "Ekranı kilitledim."
        GlobalActionKind.SCREENSHOT -> "Ekran görüntüsü aldım."
    }

    private fun humanDuration(seconds: Int): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        val parts = buildList {
            if (h > 0) add("$h saat")
            if (m > 0) add("$m dakika")
            if (s > 0) add("$s saniye")
        }
        return parts.joinToString(" ").ifBlank { "$seconds saniye" }
    }

    companion object {
        private const val CAPABILITIES_TR =
            "İnternet olmadan da şunları yapabilirim: saati ve tarihi söylerim, hesap yaparım, " +
                "birim çeviririm (5 km kaç mil, 100 santigrat kaç fahrenheit), zar atar / yazı tura " +
                "atarım, rastgele sayı tutarım, aralarından seçerim, yüzde/karekök/üs/faktöriyel ve " +
                "ortalama hesaplarım, hesabı kişilere bölerim, indirim hesaplarım, vücut kitle " +
                "indeksi ve yaş hesaplarım, Roma rakamına ve sayıları yazıya çeviririm, bir tarihe " +
                "kaç gün kaldığını hesaplarım, güçlü şifre üretirim, seni motive ederim, " +
                "hatırlatıcı kurarım, notlarını ve projelerini " +
                "saklarım, pil/depolama/bağlantı durumunu söylerim, feneri açıp kapatırım ve " +
                "uygulamaları açarım. İnternet varken yapay zekâ ile sohbet eder, araştırma yapar " +
                "ve daha fazlasını yaparım."

        private const val EXAMPLES_TR =
            "Bana şöyle şeyler diyebilirsin:\n" +
                "• \"Saat kaç\", \"bugün ayın kaçı\"\n" +
                "• \"125 çarpı 8\", \"karekök 144\", \"5 üzeri 3\", \"10 faktöriyel\"\n" +
                "• \"100'ün yüzde 20'si\", \"ortalama 10 20 30\"\n" +
                "• \"5 km kaç mil\", \"100 santigrat kaç fahrenheit\"\n" +
                "• \"150 lira 3 kişi böl\", \"500 liralık üründe yüzde 30 indirim\"\n" +
                "• \"boyum 180 kilom 75\", \"1998 doğumluyum kaç yaşındayım\"\n" +
                "• \"2024 roma rakamı\", \"1234 yazıyla\"\n" +
                "• \"zar at\", \"yazı tura at\", \"1 ile 100 arası sayı tut\"\n" +
                "• \"yılbaşına kaç gün\", \"15 gün sonra hangi gün\"\n" +
                "• \"güçlü şifre üret\", \"beni motive et\"\n" +
                "• \"feneri aç\", \"pil durumu\", \"Trendyol'u aç\"\n" +
                "• \"bana not al...\", \"yarın 9'da toplantıyı hatırlat\""
    }
}
