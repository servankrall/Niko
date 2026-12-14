package com.niko.ai.domain.vision

/** Where a visual-intelligence result came from — surfaced honestly in the UI. */
enum class VisionSource { ONLINE_AI, LOCAL_OCR }

/** Why visual analysis could not produce a result. */
enum class VisionUnavailable {
    NO_IMAGE,               // nothing was selected/captured
    NO_TEXT_FOUND,          // OCR ran but found no text, and online AI was not usable/failed
    ONLINE_NOT_CONFIGURED,  // online description needed but no provider/key configured
    OFFLINE,                // online description needed but there is no connectivity / offline-only
    ERROR,                  // an actual failure (decode, network, provider)
}

/**
 * A decoded image ready to analyse. Holds the compressed JPEG bytes only; no Android imports,
 * so it is safe to construct in unit tests. Base64 encoding happens in the networking layer.
 */
class VisionImage(val jpegBytes: ByteArray, val mimeType: String = "image/jpeg")

/** The outcome of analysing one image. */
sealed interface VisionResult {
    data class Success(val text: String, val source: VisionSource) : VisionResult
    data class Unavailable(val reason: VisionUnavailable, val detail: String? = null) : VisionResult
}
