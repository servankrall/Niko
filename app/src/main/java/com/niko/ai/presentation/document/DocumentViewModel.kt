package com.niko.ai.presentation.document

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niko.ai.di.AppContainer
import com.niko.ai.domain.document.DocumentKind
import com.niko.ai.domain.document.DocumentSummaryResult
import com.niko.ai.domain.document.DocumentSummaryUnavailable
import com.niko.ai.domain.document.DocumentUnavailable
import com.niko.ai.domain.document.ExtractedDocument
import com.niko.ai.domain.document.ExtractionResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Drives the Document Analysis screen (5.0 §7). Two honest steps: extract text on-device, then
 * (optionally) ask the online AI to summarise/answer over that extracted text. It never presents
 * invented content: extraction failures and the "needs online AI" state are reported plainly.
 */
class DocumentViewModel(private val container: AppContainer) : ViewModel() {

    data class UiState(
        val extracting: Boolean = false,
        val summarizing: Boolean = false,
        val document: ExtractedDocument? = null,
        val summaryText: String = "",
        val message: String? = null,       // honest status / error for extraction
        val summaryMessage: String? = null, // honest status for the summary step
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    fun openUri(uri: Uri) {
        _state.update {
            it.copy(extracting = true, document = null, summaryText = "", message = null, summaryMessage = null)
        }
        viewModelScope.launch {
            when (val result = container.documentUseCase.extract(uri)) {
                is ExtractionResult.Success ->
                    _state.update { it.copy(extracting = false, document = result.document, message = null) }
                is ExtractionResult.Unavailable ->
                    _state.update {
                        it.copy(extracting = false, document = null, message = extractionMessage(result.reason, result.detail))
                    }
            }
        }
    }

    fun summarize(userPrompt: String) {
        val doc = _state.value.document ?: return
        _state.update { it.copy(summarizing = true, summaryText = "", summaryMessage = null) }
        viewModelScope.launch {
            val result = container.documentUseCase.summarize(doc.text, userPrompt, doc.truncated)
            _state.update {
                when (result) {
                    is DocumentSummaryResult.Success ->
                        it.copy(summarizing = false, summaryText = result.text, summaryMessage = null)
                    is DocumentSummaryResult.Unavailable ->
                        it.copy(summarizing = false, summaryText = "", summaryMessage = summaryMessage(result.reason, result.detail))
                }
            }
        }
    }

    private fun extractionMessage(reason: DocumentUnavailable, detail: String?): String = when (reason) {
        DocumentUnavailable.NO_FILE -> "Önce bir PDF ya da metin dosyası seç."
        DocumentUnavailable.UNSUPPORTED -> detail ?: "Bu dosya türünü okuyamıyorum. PDF veya metin dosyası dene."
        DocumentUnavailable.NO_TEXT_FOUND -> detail ?: "Bu belgede okunabilir metin bulamadım."
        DocumentUnavailable.READ_ERROR -> detail ?: "Dosyayı okurken bir sorun oluştu."
    }

    private fun summaryMessage(reason: DocumentSummaryUnavailable, detail: String?): String = when (reason) {
        DocumentSummaryUnavailable.OFFLINE ->
            "Metni cihazda çıkardım ama özet için çevrimiçi yapay zekâ gerekiyor; şu an çevrimdışısın " +
                "(ya da çevrimdışı mod açık). Metni aşağıda okuyabilirsin."
        DocumentSummaryUnavailable.PROVIDER_NOT_READY ->
            "Metni çıkardım ama özet için Ayarlar'dan bir yapay zekâ sağlayıcısı bağlaman gerekiyor. " +
                "Metni aşağıda okuyabilirsin."
        DocumentSummaryUnavailable.EMPTY -> "Yapay zekâdan boş bir yanıt geldi. Tekrar dener misin?"
        DocumentSummaryUnavailable.ERROR -> detail ?: "Özet oluşturulurken bir sorun oluştu."
    }

    /** Honest one-line description of the extracted document for the UI. */
    fun describe(doc: ExtractedDocument): String {
        val kind = when (doc.kind) {
            DocumentKind.PDF -> "PDF"
            DocumentKind.TEXT -> "Metin"
            DocumentKind.UNKNOWN -> "Belge"
        }
        val pages = if (doc.pageCount > 0) "${doc.pageCount} sayfa · " else ""
        val cut = if (doc.truncated) " · (yalnızca ilk bölüm alındı)" else ""
        return "$kind · $pages${doc.wordCount} kelime$cut"
    }
}
