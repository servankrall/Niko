package com.niko.ai.intelligence.document

/**
 * Builds the grounded prompt for summarising or answering questions over a document's extracted
 * text (5.0 §7). Pure and unit-tested. The system instruction forces the model to rely ONLY on the
 * provided text and to say plainly when the answer is not in it — so Niko never fabricates document
 * content. If the text was truncated, the instruction says so, so the model does not pretend to
 * have seen the whole file.
 */
object DocumentSummaryPromptBuilder {

    fun systemInstruction(): String = buildString {
        append("Sana bir belgeden çıkarılmış metin verilecek. Görevin bu metni özetlemek veya ")
        append("metne dayanarak kullanıcının sorusunu yanıtlamak.\n")
        append("Kurallar:\n")
        append("- YALNIZCA aşağıdaki metindeki bilgileri kullan. Metinde olmayan bir şeyi uydurma.\n")
        append("- Cevap metinde yoksa bunu açıkça söyle (\"Bu belgede bu bilgi yok\").\n")
        append("- Türkçe, açık ve düzenli yaz; uzun belgelerde madde işaretleri kullanabilirsin.\n")
        append("- Kaynak belgeyi yorumlarken tahmin yürütüyorsan bunu belirt.\n")
    }

    /**
     * @param extractedText the (possibly truncated) document text to ground on
     * @param userPrompt the user's question; blank means "summarise the document"
     * @param truncated whether [extractedText] is only part of the document
     */
    fun userPrompt(extractedText: String, userPrompt: String, truncated: Boolean): String = buildString {
        val ask = userPrompt.trim()
        if (ask.isBlank()) {
            append("Görev: Belgeyi özetle. Ana noktaları ve önemli ayrıntıları ver.\n\n")
        } else {
            append("Soru: $ask\n\n")
        }
        if (truncated) {
            append("(Not: Belge uzun olduğu için aşağıda yalnızca ilk bölümü var. Yanıtını buna göre ver ")
            append("ve yalnızca bu bölüme dayandığını belirt.)\n\n")
        }
        append("Belge metni:\n\"\"\"\n")
        append(extractedText.trim())
        append("\n\"\"\"")
    }
}
