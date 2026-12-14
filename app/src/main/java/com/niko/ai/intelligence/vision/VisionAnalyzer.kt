package com.niko.ai.intelligence.vision

import com.niko.ai.domain.vision.VisionImage
import com.niko.ai.domain.vision.VisionResult
import com.niko.ai.domain.vision.VisionSource
import com.niko.ai.domain.vision.VisionUnavailable

/**
 * Decides how to analyse an image, honestly and in the right order (4.0 §5). Pure orchestration:
 * the real OCR and online-AI calls are injected, so the whole policy is unit-testable with no
 * Android or network.
 *
 * Policy:
 *  - No image → [VisionUnavailable.NO_IMAGE].
 *  - If online AI is usable (connected, provider configured, not offline-only): try it; on a
 *    non-blank reply return [VisionSource.ONLINE_AI]. If it fails/returns nothing, fall back.
 *  - Local OCR (always available, offline): if it yields text → [VisionSource.LOCAL_OCR].
 *  - If OCR yields nothing, report the most relevant reason so the UI can tell the user what to
 *    do (configure a provider, go online, or that no text was found).
 *
 * It never fabricates: a failed online call degrades to real OCR, and empty OCR is reported as
 * empty rather than invented.
 */
class VisionAnalyzer(
    private val online: suspend (VisionImage, String) -> String,
    private val ocr: suspend (VisionImage) -> String,
) {

    suspend fun analyze(
        image: VisionImage?,
        prompt: String,
        isOnline: Boolean,
        providerConfigured: Boolean,
        offlineOnly: Boolean,
    ): VisionResult {
        if (image == null) return VisionResult.Unavailable(VisionUnavailable.NO_IMAGE)

        val canUseOnline = isOnline && providerConfigured && !offlineOnly
        if (canUseOnline) {
            val aiText = runCatching { online(image, prompt) }.getOrDefault("")
            if (aiText.isNotBlank()) return VisionResult.Success(aiText.trim(), VisionSource.ONLINE_AI)
            // Graceful fallback: an online failure should not deny the user offline OCR.
        }

        val text = runCatching { ocr(image) }.getOrDefault("")
        if (text.isNotBlank()) return VisionResult.Success(text.trim(), VisionSource.LOCAL_OCR)

        val reason = when {
            offlineOnly || !isOnline -> VisionUnavailable.OFFLINE
            !providerConfigured -> VisionUnavailable.ONLINE_NOT_CONFIGURED
            else -> VisionUnavailable.NO_TEXT_FOUND
        }
        return VisionResult.Unavailable(reason)
    }
}
