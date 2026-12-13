package com.niko.ai.offline

import com.niko.ai.core.TURKISH
import com.niko.ai.core.normalizeTr
import com.niko.ai.domain.model.Memory
import com.niko.ai.domain.model.MemoryCategory
import com.niko.ai.domain.model.NikoSettings
import com.niko.ai.domain.model.Reminder
import com.niko.ai.domain.model.ResponseSource
import com.niko.ai.domain.repository.MemoryRepository
import com.niko.ai.domain.repository.ReminderRepository
import com.niko.ai.domain.repository.SettingsRepository
import com.niko.ai.tools.AndroidTools
import com.niko.ai.tools.ToolRegistry
import com.niko.ai.background.ReminderScheduler
import java.text.SimpleDateFormat
import java.util.Date

/** Executes parsed [OfflineCommand]s against real device tools and local storage. */
class OfflineCommandExecutor(
    private val tools: AndroidTools,
    private val reminderRepository: ReminderRepository,
    private val reminderScheduler: ReminderScheduler,
    private val memoryRepository: MemoryRepository,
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
                    "Tamam, \"${command.title}\" için ${command.whenLabel} hatırlatıcı kurdum.",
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
            val projects = memoryRepository.byCategory(MemoryCategory.PROJECT)
            val text = if (projects.isEmpty()) {
                "Kayıtlı projen yok. \"Not al: ... projesi\" diyerek ekleyebilirsin."
            } else {
                val lines = projects.take(8).joinToString("\n") { "• ${it.title}" }
                "Kayıtlı projelerin:\n$lines"
            }
            CommandResult(text, navTarget = "memory")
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

        OfflineCommand.Capabilities -> CommandResult(CAPABILITIES_TR, source = ResponseSource.OFFLINE)
    }

    private fun formatNumber(value: Double): String {
        if (value == value.toLong().toDouble()) return value.toLong().toString()
        return String.format(TURKISH, "%.4f", value).trimEnd('0').trimEnd(',')
    }

    companion object {
        private const val CAPABILITIES_TR =
            "İnternet olmadan da şunları yapabilirim: saati ve tarihi söylerim, hesap yaparım, " +
                "hatırlatıcı kurarım, notlarını ve projelerini saklarım, pil/depolama/bağlantı " +
                "durumunu söylerim, feneri açıp kapatırım ve uygulamaları açarım. İnternet varken " +
                "yapay zekâ ile sohbet eder, araştırma yapar ve daha fazlasını yaparım."
    }
}
