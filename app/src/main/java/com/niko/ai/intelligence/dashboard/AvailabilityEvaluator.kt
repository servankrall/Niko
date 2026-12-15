package com.niko.ai.intelligence.dashboard

import com.niko.ai.domain.dashboard.CapabilityAvailability
import com.niko.ai.domain.dashboard.CapabilityStatus

/**
 * Smart Offline Mode availability indicator (5.0 §11).
 *
 * Produces an honest list of what Niko can do *right now*. The on-device capabilities are always
 * available — they need no API key and no internet, which is exactly what the user asked for. The
 * AI-backed capabilities (chat, image interpretation, web research) are reported truthfully:
 * NEEDS_SETUP when no provider is configured, OFF in offline-only mode, NEEDS_INTERNET when offline,
 * and AVAILABLE only when they genuinely work.
 *
 * Pure and unit-tested: no Android imports, no I/O.
 */
object AvailabilityEvaluator {

    /**
     * @param aiConfigured whether a provider is selected and its required configuration (including
     *   an API key where the provider needs one) is present. Computed by the caller.
     * @param online whether the device currently has a usable network connection.
     * @param offlineOnly whether the user has forced offline-only mode.
     */
    data class Inputs(
        val aiConfigured: Boolean,
        val online: Boolean,
        val offlineOnly: Boolean,
    )

    /** Stable ids for the on-device capabilities, so the UI and tests can reference them. */
    object Ids {
        const val TIME = "time"
        const val CALC = "calc"
        const val REMINDERS = "reminders"
        const val NOTES = "notes"
        const val PROJECTS = "projects"
        const val DEVICE = "device"
        const val FLASHLIGHT = "flashlight"
        const val APPS = "apps"
        const val OCR = "ocr"
        const val WAKE = "wake"

        const val CHAT = "chat"
        const val VISION = "vision"
        const val RESEARCH = "research"
    }

    fun evaluate(inputs: Inputs): List<CapabilityStatus> {
        val onDevice = listOf(
            device(Ids.TIME, "Saat ve tarih"),
            device(Ids.CALC, "Hesap makinesi"),
            device(Ids.REMINDERS, "Hatırlatıcılar"),
            device(Ids.NOTES, "Notlar ve hafıza"),
            device(Ids.PROJECTS, "Projeler"),
            device(Ids.DEVICE, "Pil, depolama, bağlantı"),
            device(Ids.FLASHLIGHT, "Fener"),
            device(Ids.APPS, "Uygulama açma"),
            device(Ids.OCR, "Görselden yazı okuma", note = "Cihazda, internetsiz"),
            device(Ids.WAKE, "\"Hey Niko\" ile uyandırma"),
        )
        val aiBacked = listOf(
            ai(Ids.CHAT, "Yapay zekâ sohbeti", inputs),
            ai(Ids.VISION, "Görseli yorumlama", inputs),
            ai(Ids.RESEARCH, "İnternette araştırma", inputs),
        )
        return onDevice + aiBacked
    }

    private fun device(id: String, title: String, note: String = "") = CapabilityStatus(
        id = id,
        title = title,
        availability = CapabilityAvailability.AVAILABLE,
        onDevice = true,
        note = note,
    )

    private fun ai(id: String, title: String, inputs: Inputs): CapabilityStatus {
        val (availability, note) = when {
            !inputs.aiConfigured ->
                CapabilityAvailability.NEEDS_SETUP to "Bir yapay zekâ sağlayıcısı ayarla"
            inputs.offlineOnly ->
                CapabilityAvailability.OFF to "Çevrimdışı moddasın"
            !inputs.online ->
                CapabilityAvailability.NEEDS_INTERNET to "İnternet bağlantısı gerekli"
            else ->
                CapabilityAvailability.AVAILABLE to ""
        }
        return CapabilityStatus(
            id = id,
            title = title,
            availability = availability,
            onDevice = false,
            note = note,
        )
    }
}
