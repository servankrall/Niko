package com.niko.ai.intelligence.document

import android.content.Context
import android.net.Uri
import com.niko.ai.domain.document.DocumentKind
import com.niko.ai.domain.document.DocumentUnavailable
import com.niko.ai.domain.document.ExtractedDocument
import com.niko.ai.domain.document.ExtractionResult
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Extracts plain text from a PDF or text file on-device, offline and keyless (5.0 §7). PDFs use the
 * bundled PDFBox port; text files are read as UTF-8. This is the only Android/I/O part of document
 * analysis; the normalisation, prompting and policy around it are pure and unit-tested.
 *
 * It is deliberately honest about limits: a scanned (image-only) PDF yields NO_TEXT_FOUND rather
 * than an invented result, a password-protected or corrupt PDF yields READ_ERROR with a reason, and
 * very large files are capped with [ExtractedDocument.truncated] set so the UI can say so.
 */
class DocumentExtractor(private val appContext: Context) {

    private companion object {
        const val MAX_PAGES = 80            // bound memory/time for huge PDFs
        const val MAX_CHARS = 200_000       // overall extracted-text cap
        const val MAX_TEXT_BYTES = 2_000_000 // 2 MB cap for plain-text files
    }

    suspend fun extract(uri: Uri): ExtractionResult = withContext(Dispatchers.IO) {
        when (kindOf(uri)) {
            DocumentKind.PDF -> extractPdf(uri)
            DocumentKind.TEXT -> extractText(uri)
            DocumentKind.UNKNOWN -> ExtractionResult.Unavailable(
                DocumentUnavailable.UNSUPPORTED,
                "Yalnızca PDF ve metin dosyalarını okuyabiliyorum.",
            )
        }
    }

    private fun kindOf(uri: Uri): DocumentKind {
        val mime = runCatching { appContext.contentResolver.getType(uri) }.getOrNull()?.lowercase()
        val name = (uri.lastPathSegment ?: "").lowercase()
        return when {
            mime == "application/pdf" || name.endsWith(".pdf") -> DocumentKind.PDF
            mime != null && mime.startsWith("text/") -> DocumentKind.TEXT
            name.endsWith(".txt") || name.endsWith(".md") || name.endsWith(".csv") ||
                name.endsWith(".log") || name.endsWith(".json") -> DocumentKind.TEXT
            else -> DocumentKind.UNKNOWN
        }
    }

    private fun extractPdf(uri: Uri): ExtractionResult {
        return runCatching {
            appContext.contentResolver.openInputStream(uri).use { input ->
                if (input == null) return ExtractionResult.Unavailable(DocumentUnavailable.READ_ERROR, "Dosya açılamadı.")
                PDDocument.load(input).use { doc ->
                    val total = doc.numberOfPages
                    val endPage = minOf(total, MAX_PAGES)
                    val stripper = PDFTextStripper().apply {
                        startPage = 1
                        this.endPage = endPage
                    }
                    val raw = stripper.getText(doc)
                    val cleaned = DocumentTextCleaner.clean(raw)
                    if (cleaned.isBlank()) {
                        return ExtractionResult.Unavailable(
                            DocumentUnavailable.NO_TEXT_FOUND,
                            "Bu PDF'te okunabilir metin bulamadım; taranmış (resim) bir belge olabilir.",
                        )
                    }
                    val capped = cleaned.length > MAX_CHARS
                    val finalText = if (capped) cleaned.substring(0, MAX_CHARS) else cleaned
                    ExtractionResult.Success(
                        ExtractedDocument(
                            text = finalText,
                            kind = DocumentKind.PDF,
                            pageCount = total,
                            charCount = finalText.length,
                            wordCount = DocumentTextCleaner.wordCount(finalText),
                            truncated = capped || total > endPage,
                        ),
                    )
                }
            }
        }.getOrElse { e ->
            ExtractionResult.Unavailable(DocumentUnavailable.READ_ERROR, readableError(e))
        }
    }

    private fun extractText(uri: Uri): ExtractionResult {
        return runCatching {
            appContext.contentResolver.openInputStream(uri).use { input ->
                if (input == null) return ExtractionResult.Unavailable(DocumentUnavailable.READ_ERROR, "Dosya açılamadı.")
                // Bounded read (minSdk 26: avoid InputStream.readNBytes, which needs API 33).
                val buffer = java.io.ByteArrayOutputStream()
                val chunk = ByteArray(16 * 1024)
                var total = 0
                while (total < MAX_TEXT_BYTES) {
                    val read = input.read(chunk, 0, minOf(chunk.size, MAX_TEXT_BYTES - total))
                    if (read == -1) break
                    buffer.write(chunk, 0, read)
                    total += read
                }
                val truncatedBytes = input.read() != -1 // more remained beyond the cap
                val raw = String(buffer.toByteArray(), Charsets.UTF_8)
                val cleaned = DocumentTextCleaner.clean(raw)
                if (cleaned.isBlank()) {
                    return ExtractionResult.Unavailable(DocumentUnavailable.NO_TEXT_FOUND, "Dosyada metin bulamadım.")
                }
                val capped = cleaned.length > MAX_CHARS
                val finalText = if (capped) cleaned.substring(0, MAX_CHARS) else cleaned
                ExtractionResult.Success(
                    ExtractedDocument(
                        text = finalText,
                        kind = DocumentKind.TEXT,
                        pageCount = 0,
                        charCount = finalText.length,
                        wordCount = DocumentTextCleaner.wordCount(finalText),
                        truncated = capped || truncatedBytes,
                    ),
                )
            }
        }.getOrElse { e ->
            ExtractionResult.Unavailable(DocumentUnavailable.READ_ERROR, readableError(e))
        }
    }

    private fun readableError(e: Throwable): String {
        val msg = e.message.orEmpty().lowercase()
        return when {
            msg.contains("password") || msg.contains("encrypt") -> "Bu PDF şifre korumalı; açamıyorum."
            else -> "Dosyayı okurken bir sorun oluştu."
        }
    }
}
