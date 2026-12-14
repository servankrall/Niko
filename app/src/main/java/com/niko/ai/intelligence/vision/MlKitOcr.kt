package com.niko.ai.intelligence.vision

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.niko.ai.domain.vision.VisionImage
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * On-device, offline text recognition (4.0 §5 "local OCR") via ML Kit's bundled Latin model.
 * No network and no Google Play Services needed — the model ships inside the APK. Returns the
 * extracted text exactly as recognised (it never invents text).
 */
class MlKitOcr {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    suspend fun extract(image: VisionImage): String {
        val bitmap = BitmapFactory.decodeByteArray(image.jpegBytes, 0, image.jpegBytes.size)
            ?: return ""
        return extract(bitmap)
    }

    suspend fun extract(bitmap: Bitmap): String = suspendCancellableCoroutine { cont ->
        val input = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(input)
            .addOnSuccessListener { result -> cont.resume(result.text) }
            .addOnFailureListener { e -> cont.resumeWithException(e) }
    }
}
