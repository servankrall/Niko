package com.niko.ai.intelligence.context

/**
 * Context Awareness (5.0 §2). A small, HONEST snapshot of the user's current situation that is
 * handed to the online AI so its answers fit the moment — the time of day, whether there is a
 * connection, whether offline-only mode is on, and what project (if any) the user is actively
 * working on.
 *
 * Every field is built from real, already-stored state (the clock, the connectivity observer, the
 * saved settings, the project store). Nothing here is invented, and [ContextPromptBuilder] never
 * claims a capability the state does not support — e.g. it will not say "online" when offline.
 *
 * Source tracking — the other half of §2 — is already surfaced per message in the UI via the
 * response-source tag (ÇEVRİMDIŞI / YAPAY ZEKÂ / CİHAZ / BİLGİ), so this file is only the
 * situational-awareness piece.
 */

enum class TimeOfDay(val labelTr: String) {
    MORNING("sabah"),
    NOON("öğleden sonra"),
    EVENING("akşam"),
    NIGHT("gece"),
    ;

    companion object {
        /** Maps a 0–23 hour to a part of the day. Out-of-range hours are folded into 0–23. */
        fun fromHour(hour: Int): TimeOfDay {
            val h = ((hour % 24) + 24) % 24
            return when (h) {
                in 5..11 -> MORNING
                in 12..16 -> NOON
                in 17..21 -> EVENING
                else -> NIGHT
            }
        }
    }
}

/**
 * A point-in-time snapshot. [activeProjectName] is null when the user has no active project (or it
 * could not be read); it is included only when genuinely known.
 */
data class SituationalContext(
    val timeOfDay: TimeOfDay,
    val isOnline: Boolean,
    val offlineOnly: Boolean,
    val activeProjectName: String? = null,
)

/**
 * Renders a [SituationalContext] into a short Turkish block for the system prompt. Pure and
 * unit-tested. The connection line is deliberately conservative: offline-only mode and a dropped
 * connection are each stated plainly so the model does not promise to "look something up" when it
 * cannot.
 */
object ContextPromptBuilder {

    fun build(ctx: SituationalContext): String = buildString {
        append("\n\nMevcut durum (yalnızca bu gerçek bilgileri kullan, uydurma):\n")
        append("- Vakit: ${ctx.timeOfDay.labelTr}\n")
        append("- Bağlantı: ${connectionLine(ctx)}\n")
        val project = ctx.activeProjectName?.trim()
        if (!project.isNullOrBlank()) {
            append("- Üzerinde çalışılan proje: ${project.take(80)}\n")
        }
    }

    private fun connectionLine(ctx: SituationalContext): String = when {
        ctx.offlineOnly ->
            "çevrimdışı mod açık (internet kullanılmıyor; yalnızca cihaz üzerindeki yeteneklerden söz et)"
        !ctx.isOnline ->
            "şu an çevrimdışı (internet gerektiren bir şeyi yapacakmış gibi konuşma)"
        else -> "çevrimiçi"
    }
}
