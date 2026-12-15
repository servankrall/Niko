package com.niko.ai.intelligence.agent

import com.niko.ai.domain.agent.PlanStep
import com.niko.ai.domain.model.RepeatMode
import com.niko.ai.offline.AppTarget
import com.niko.ai.offline.OfflineCommand

/**
 * Maps a validated [PlanStep] to the existing [OfflineCommand] the executor already knows how to
 * run (5.0 §4). This keeps the agent on exactly the same real, tested execution paths as voice
 * commands — no new device code. Pure (OfflineCommand is pure) and unit-tested. Returns null when a
 * step cannot be mapped (e.g. an unrecognised app), which the runner reports as an honest failure.
 */
object AgentStepMapper {

    fun toCommand(step: PlanStep, nowMillis: Long): OfflineCommand? = when (step.tool) {
        "read_time" -> OfflineCommand.TimeQuery
        "read_date" -> OfflineCommand.DateQuery
        "calculate" -> step.args["expression"]?.let { OfflineCommand.Calculate(it) }
        "read_battery" -> OfflineCommand.BatteryQuery
        "read_storage" -> OfflineCommand.StorageQuery
        "read_network" -> OfflineCommand.NetworkQuery
        "open_app" -> resolveApp(step.args["app"])?.let { (target, label) ->
            OfflineCommand.OpenExternalApp(target, label)
        }
        "show_reminders" -> OfflineCommand.ShowReminders
        "show_projects" -> OfflineCommand.ShowProjects
        "open_notes" -> OfflineCommand.OpenNotes
        "set_reminder" -> {
            val title = step.args["title"]
            val delay = step.args["delay_minutes"]?.toIntOrNull()
            if (title.isNullOrBlank() || delay == null) {
                null
            } else {
                val triggerAt = nowMillis + delay.toLong() * 60_000L
                OfflineCommand.CreateReminder(title, triggerAt, "$delay dakika sonra", RepeatMode.ONCE)
            }
        }
        "remember_note" -> step.args["content"]?.let { OfflineCommand.RememberNote(it) }
        "toggle_flashlight" -> OfflineCommand.Flashlight(step.args["on"] == "true")
        "set_connectivity" ->
            if (step.args["online"] == "true") OfflineCommand.GoOnline else OfflineCommand.GoOffline
        else -> null
    }

    /** Resolves an app name (Turkish or English) to an allowlisted [AppTarget] + a display label. */
    fun resolveApp(name: String?): Pair<AppTarget, String>? {
        val key = name?.trim()?.lowercase()?.replace("ı", "i") ?: return null
        return when (key) {
            "calculator", "hesap", "hesap makinesi", "hesap makinasi" -> AppTarget.CALCULATOR to "Hesap makinesi"
            "calendar", "takvim" -> AppTarget.CALENDAR to "Takvim"
            "browser", "tarayici", "chrome", "internet" -> AppTarget.BROWSER to "Tarayıcı"
            "maps", "harita", "haritalar", "navigasyon" -> AppTarget.MAPS to "Haritalar"
            "music", "muzik", "muzik calar" -> AppTarget.MUSIC to "Müzik"
            "messaging", "mesaj", "mesajlar", "sms" -> AppTarget.MESSAGING to "Mesajlar"
            "contacts", "rehber", "kisiler" -> AppTarget.CONTACTS to "Rehber"
            "email", "eposta", "e-posta", "mail", "gmail" -> AppTarget.EMAIL to "E-posta"
            "gallery", "galeri", "fotograflar" -> AppTarget.GALLERY to "Galeri"
            "camera", "kamera" -> AppTarget.CAMERA to "Kamera"
            "settings", "ayarlar" -> AppTarget.SETTINGS to "Ayarlar"
            "phone", "telefon", "arama" -> AppTarget.PHONE to "Telefon"
            "clock", "saat", "alarm" -> AppTarget.CLOCK to "Saat"
            "playstore", "play store", "market" -> AppTarget.PLAYSTORE to "Play Store"
            "whatsapp", "vatsap" -> AppTarget.WHATSAPP to "WhatsApp"
            "youtube", "yutup" -> AppTarget.YOUTUBE to "YouTube"
            "instagram", "insta" -> AppTarget.INSTAGRAM to "Instagram"
            "spotify" -> AppTarget.SPOTIFY to "Spotify"
            else -> null
        }
    }
}
