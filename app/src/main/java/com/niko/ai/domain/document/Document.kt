package com.niko.ai.domain.document

/** What kind of file was opened. UNKNOWN is handled honestly (we say we can't read it). */
enum class DocumentKind { PDF, TEXT, UNKNOWN }

/** Where a document answer came from — surfaced honestly in the UI. */
enum class DocumentSummarySource { ONLINE_AI_GROUNDED }

/** Why text extraction could not produce a usable document. */
enum class DocumentUnavailable {
    NO_FILE,        // nothing was selected
    UNSUPPORTED,    // not a PDF or text file we can read on-device
    NO_TEXT_FOUND,  // opened fine but held no extractable text (e.g. a scanned PDF)
    READ_ERROR,     // an actual failure (decode, encrypted PDF, I/O)
}

/** Why an AI summary/answer over an extracted document could not be produced. */
enum class DocumentSummaryUnavailable {
    OFFLINE,            // needs the online AI but offline / offline-only
    PROVIDER_NOT_READY, // no provider or key configured
    EMPTY,              // the model returned nothing
    ERROR,              // an actual failure
}

/**
 * The text pulled out of a document, on-device and offline. Pure data (no Android types) so it is
 * safe to build in unit tests. [pageCount] is 0 when not applicable (plain text). [truncated] is
 * true when extraction stopped at a size/page cap, so the UI can say so honestly.
 */
data class ExtractedDocument(
    val text: String,
    val kind: DocumentKind,
    val pageCount: Int,
    val charCount: Int,
    val wordCount: Int,
    val truncated: Boolean,
)

/** Outcome of extracting text from a file. */
sealed interface ExtractionResult {
    data class Success(val document: ExtractedDocument) : ExtractionResult
    data class Unavailable(val reason: DocumentUnavailable, val detail: String? = null) : ExtractionResult
}

/** Outcome of asking the AI to summarise/answer over an already-extracted document. */
sealed interface DocumentSummaryResult {
    data class Success(val text: String, val source: DocumentSummarySource) : DocumentSummaryResult
    data class Unavailable(val reason: DocumentSummaryUnavailable, val detail: String? = null) : DocumentSummaryResult
}
