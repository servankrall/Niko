package com.niko.ai.presentation.vision

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niko.ai.di.AppContainer
import com.niko.ai.domain.vision.VisionResult
import com.niko.ai.domain.vision.VisionSource
import com.niko.ai.domain.vision.VisionUnavailable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Drives the Visual Intelligence screen (4.0 §5). Delegates to [VisionUseCase] and maps the
 * honest [VisionResult] into UI state — including clear messages when online AI is unavailable
 * or no text was found. It never presents invented content as a result.
 */
class VisionViewModel(private val container: AppContainer) : ViewModel() {

    data class UiState(
        val analyzing: Boolean = false,
        val resultText: String = "",
        val source: VisionSource? = null,
        val message: String? = null,
        val preview: Bitmap? = null,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    fun analyzeUri(uri: Uri, prompt: String) {
        startAnalysis(preview = null)
        viewModelScope.launch { handle(container.visionUseCase.analyzeUri(uri, prompt)) }
    }

    fun analyzeBitmap(bitmap: Bitmap, prompt: String) {
        startAnalysis(preview = bitmap)
        viewModelScope.launch { handle(container.visionUseCase.analyzeBitmap(bitmap, prompt)) }
    }

    private fun startAnalysis(preview: Bitmap?) {
        _state.update {
            it.copy(
                analyzing = true,
                resultText = "",
                source = null,
                message = null,
                preview = preview ?: it.preview,
            )
        }
    }

    private fun handle(result: VisionResult) {
        _state.update {
            when (result) {
                is VisionResult.Success ->
                    it.copy(analyzing = false, resultText = result.text, source = result.source, message = null)
                is VisionResult.Unavailable ->
                    it.copy(analyzing = false, resultText = "", source = null, message = messageFor(result.reason, result.detail))
            }
        }
    }

    private fun messageFor(reason: VisionUnavailable, detail: String?): String = when (reason) {
        VisionUnavailable.NO_IMAGE -> "Önce bir görsel seç ya da bir fotoğraf çek."
        VisionUnavailable.NO_TEXT_FOUND -> "Görselde okunabilir bir metin bulamadım."
        VisionUnavailable.ONLINE_NOT_CONFIGURED ->
            "Görseli yapay zekâ ile yorumlamak için Ayarlar'dan bir sağlayıcı bağlaman gerekiyor. " +
                "Çevrimdışı metin okumayı (OCR) denedim ama bir metin bulamadım."
        VisionUnavailable.OFFLINE ->
            "Şu an çevrimdışısın; yalnızca cihazda metin okuyabildim ama bir metin bulamadım. " +
                "Çevrimiçi olduğunda görseli yorumlayabilirim."
        VisionUnavailable.ERROR -> detail ?: "Görseli işleyemedim."
    }
}
