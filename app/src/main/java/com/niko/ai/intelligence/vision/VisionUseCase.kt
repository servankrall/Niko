package com.niko.ai.intelligence.vision

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.niko.ai.core.ConnectivityObserver
import com.niko.ai.core.NetworkStatus
import com.niko.ai.domain.repository.SettingsRepository
import com.niko.ai.domain.vision.VisionImage
import com.niko.ai.domain.vision.VisionResult
import com.niko.ai.domain.vision.VisionUnavailable
import com.niko.ai.intelligence.providers.ProviderFactory

/**
 * App-facing entry point for Visual Intelligence (4.0 §5). Decodes the image, then delegates the
 * honest online-vs-OCR decision to the pure [VisionAnalyzer]. Uses the configured provider when
 * online (same key as chat); otherwise falls back to on-device OCR. Invents nothing.
 */
class VisionUseCase(
    private val appContext: Context,
    private val settingsRepository: SettingsRepository,
    private val connectivity: ConnectivityObserver,
    private val providerFactory: ProviderFactory,
    private val visionClient: VisionClient,
    private val ocr: MlKitOcr,
) {

    suspend fun analyzeUri(uri: Uri, prompt: String): VisionResult {
        val image = VisionImageLoader.fromUri(appContext, uri)
            ?: return VisionResult.Unavailable(VisionUnavailable.ERROR, "Görsel okunamadı.")
        return analyze(image, prompt)
    }

    suspend fun analyzeBitmap(bitmap: Bitmap, prompt: String): VisionResult =
        analyze(VisionImageLoader.fromBitmap(bitmap), prompt)

    private suspend fun analyze(image: VisionImage, prompt: String): VisionResult {
        val settings = settingsRepository.current()
        val endpoint = providerFactory.visionEndpoint(settings)
        val analyzer = VisionAnalyzer(
            online = { img, p -> if (endpoint == null) "" else visionClient.describe(endpoint, img, p) },
            ocr = { img -> ocr.extract(img) },
        )
        return analyzer.analyze(
            image = image,
            prompt = prompt,
            isOnline = connectivity.currentStatus() == NetworkStatus.AVAILABLE,
            providerConfigured = endpoint != null,
            offlineOnly = settings.offlineOnly,
        )
    }
}
