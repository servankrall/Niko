package com.niko.ai.voice

/**
 * Pure description of a TTS voice (mapped from Android's `Voice`), free of Android imports so
 * it is unit-testable. [name] is the engine voice id persisted in settings.
 */
data class VoiceInfo(
    val name: String,
    val localeTag: String,
    val needsNetwork: Boolean,
    val quality: Int,
)

/**
 * Turns raw engine voice ids (e.g. "tr-tr-x-ria-local") into friendly Turkish labels for the
 * voice picker (4.0 §9), and surfaces honestly whether a voice needs a network connection.
 * Pure and unit-tested.
 */
object VoiceLabeler {

    data class LabeledVoice(val name: String, val label: String, val needsNetwork: Boolean)

    fun label(info: VoiceInfo, index: Int): LabeledVoice {
        val quality = when {
            info.quality >= QUALITY_HIGH -> " · yüksek kalite"
            info.quality in 1..QUALITY_LOW -> " · düşük kalite"
            else -> ""
        }
        val network = if (info.needsNetwork) " · çevrimiçi" else " · çevrimdışı"
        return LabeledVoice(info.name, "Türkçe ses ${index + 1}$quality$network", info.needsNetwork)
    }

    fun labelAll(infos: List<VoiceInfo>): List<LabeledVoice> =
        infos.mapIndexed { index, info -> label(info, index) }

    // Mirrors android.speech.tts.Voice quality constants without importing Android.
    private const val QUALITY_LOW = 200
    private const val QUALITY_HIGH = 400
}
