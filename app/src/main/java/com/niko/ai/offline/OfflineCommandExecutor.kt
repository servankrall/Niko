package com.niko.ai.offline

import android.net.Uri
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

    companion object {
        private const val CAPABILITIES_TR =
            "İnternet olmadan da şunları yapabilirim: saati ve tarihi söylerim, hesap yaparım, " +
                "birim çeviririm (5 km kaç mil, 100 santigrat kaç fahrenheit), zar atar / yazı tura " +
                "atarım, rastgele sayı tutarım, aralarından seçerim, bir tarihe kaç gün kaldığını " +
                "hesaplarım, güçlü şifre üretirim, hatırlatıcı kurarım, notlarını ve projelerini " +
                "saklarım, pil/depolama/bağlantı durumunu söylerim, feneri açıp kapatırım ve " +
                "uygulamaları açarım. İnternet varken yapay zekâ ile sohbet eder, araştırma yapar " +
                "ve daha fazlasını yaparım."
    }
}
