package com.niko.ai.intelligence.document

import android.net.Uri
import com.niko.ai.core.ConnectivityObserver
import com.niko.ai.core.NetworkStatus
import com.niko.ai.domain.ai.AIProvider
import com.niko.ai.domain.ai.AiChatRequest
import com.niko.ai.domain.ai.AiStreamEvent
import com.niko.ai.domain.ai.ChatMessage
import com.niko.ai.domain.ai.Role
import com.niko.ai.domain.document.DocumentSummaryResult
import com.niko.ai.domain.document.DocumentSummarySource
import com.niko.ai.domain.document.DocumentSummaryUnavailable
import com.niko.ai.domain.document.ExtractionResult
import com.niko.ai.domain.repository.SettingsRepository
import com.niko.ai.intelligence.providers.ProviderFactory
import com.niko.ai.intelligence.providers.ProviderResolution

/**
 * App-facing entry point for Document Analysis (5.0 §7). Two honest, separable steps:
 *
 *  1. [extract] pulls text out of a PDF/text file entirely on-device (offline, keyless). This is
 *     the real content of the file — never invented. A scanned PDF with no text layer is reported
 *     as such rather than guessed at.
 *  2. [summarize] optionally asks the configured chat provider to summarise or answer over the
 *     EXTRACTED text, grounded strictly on it. It runs only when online, a provider is ready and
 *     offline-only mode is off; otherwise it returns an honest "unavailable" reason. The extracted
 *     text remains fully usable on its own.
 */
class DocumentUseCase(
    private val settingsRepository: SettingsRepository,
    private val connectivity: ConnectivityObserver,
    private val providerFactory: ProviderFactory,
    private val extractor: DocumentExtractor,
) {

    suspend fun extract(uri: Uri): ExtractionResult = extractor.extract(uri)

    /**
     * Summarise/answer over already-extracted text. [truncated] mirrors the extracted document's
     * flag so the model is told when it only sees part of the file.
     */
    suspend fun summarize(extractedText: String, userPrompt: String, truncated: Boolean): DocumentSummaryResult {
        if (extractedText.isBlank()) {
            return DocumentSummaryResult.Unavailable(DocumentSummaryUnavailable.ERROR, "Özetlenecek metin yok.")
        }
        val settings = settingsRepository.current()
        if (settings.offlineOnly || connectivity.currentStatus() != NetworkStatus.AVAILABLE) {
            return DocumentSummaryResult.Unavailable(DocumentSummaryUnavailable.OFFLINE)
        }
        val resolution = providerFactory.resolve(settings)
        if (resolution !is ProviderResolution.Ready) {
            return DocumentSummaryResult.Unavailable(DocumentSummaryUnavailable.PROVIDER_NOT_READY)
        }

        val (promptText, wasCut) = DocumentTextCleaner.forPrompt(extractedText)
        val system = DocumentSummaryPromptBuilder.systemInstruction()
        val user = DocumentSummaryPromptBuilder.userPrompt(promptText, userPrompt, truncated || wasCut)

        val text = runCatching {
            collectFinal(resolution.provider, system, user, settings.openAiModel)
        }.getOrElse {
            return DocumentSummaryResult.Unavailable(DocumentSummaryUnavailable.ERROR, it.message)
        }
        return if (text.isNullOrBlank()) {
            DocumentSummaryResult.Unavailable(DocumentSummaryUnavailable.EMPTY)
        } else {
            DocumentSummaryResult.Success(text.trim(), DocumentSummarySource.ONLINE_AI_GROUNDED)
        }
    }

    /** Collects a streaming chat into its final text, or null on failure. */
    private suspend fun collectFinal(provider: AIProvider, system: String, user: String, model: String): String? {
        val request = AiChatRequest(
            messages = listOf(
                ChatMessage(Role.SYSTEM, system),
                ChatMessage(Role.USER, user),
            ),
            model = model,
            temperature = 0.2f, // factual grounding over the document
            maxTokens = 900,
            stream = true,
        )
        var finalText: String? = null
        provider.streamChat(request).collect { event ->
            when (event) {
                is AiStreamEvent.Completed -> finalText = event.fullText
                is AiStreamEvent.Failed -> finalText = null
                is AiStreamEvent.Token -> Unit
            }
        }
        return finalText
    }
}
