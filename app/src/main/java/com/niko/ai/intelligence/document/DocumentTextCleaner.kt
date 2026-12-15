package com.niko.ai.intelligence.document

/**
 * Pure helpers for document text (5.0 §7). Extraction libraries (PDFBox) and plain-text reads
 * produce noisy output — stray control characters, Windows line endings, long runs of blank lines
 * and trailing spaces. These functions normalise that text and measure it, with no Android or I/O,
 * so the behaviour is fully unit-testable. They never add words that were not in the input.
 */
object DocumentTextCleaner {

    /** Default budget of characters handed to the model for a grounded summary. */
    const val DEFAULT_PROMPT_BUDGET = 12_000

    /**
     * Normalises extracted text: unifies line endings, drops control characters (keeping tab and
     * newline), trims trailing spaces per line, and collapses 3+ blank lines down to one blank
     * line. Pure; returns "" for blank input.
     */
    fun clean(raw: String): String {
        if (raw.isBlank()) return ""
        val unified = raw.replace("\r\n", "\n").replace('\r', '\n')
        val sb = StringBuilder(unified.length)
        for (ch in unified) {
            when {
                ch == '\n' || ch == '\t' -> sb.append(ch)
                ch.isISOControl() -> sb.append(' ') // replace other control chars with a space
                else -> sb.append(ch)
            }
        }
        // Trim trailing whitespace on each line, collapse runs of spaces/tabs to one space.
        val perLine = sb.toString().split('\n').joinToString("\n") { line ->
            line.replace(Regex("[ \t]+"), " ").trimEnd()
        }
        // Collapse 3+ consecutive newlines into exactly two (one blank line).
        return perLine.replace(Regex("\n{3,}"), "\n\n").trim()
    }

    /** Counts words (runs of non-whitespace). 0 for blank text. */
    fun wordCount(text: String): Int =
        if (text.isBlank()) 0 else text.trim().split(Regex("\\s+")).size

    /**
     * Prepares text for a model prompt within [budget] characters. If the text fits, returns it
     * with truncated=false. Otherwise cuts at [budget], backing up to the last whitespace so a word
     * is not split, and reports truncated=true. The caller is responsible for telling the user the
     * summary is based on only part of the document.
     */
    fun forPrompt(text: String, budget: Int = DEFAULT_PROMPT_BUDGET): Pair<String, Boolean> {
        val t = text.trim()
        if (t.length <= budget) return t to false
        val hardCut = t.substring(0, budget)
        val lastSpace = hardCut.lastIndexOfAny(charArrayOf(' ', '\n', '\t'))
        val safe = if (lastSpace > budget / 2) hardCut.substring(0, lastSpace) else hardCut
        return safe.trim() to true
    }
}
