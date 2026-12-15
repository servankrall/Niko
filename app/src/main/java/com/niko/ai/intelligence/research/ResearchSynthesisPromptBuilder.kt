package com.niko.ai.intelligence.research

import com.niko.ai.domain.research.ResearchSource

/**
 * Builds the prompt for an **optional** AI summary that is grounded strictly on the real search
 * results (4.0 §6). Pure and unit-tested.
 *
 * The instruction is deliberately strict: answer only from the supplied sources, cite them by
 * number, and say so plainly when the answer is not in them — so Niko never invents facts, sources
 * or URLs. The real sources are always shown in the UI alongside this summary for verification.
 */
object ResearchSynthesisPromptBuilder {

    /** System instruction (Turkish) that forbids going beyond the supplied sources. */
    fun systemInstruction(): String =
        "Sen bir araştırma yardımcısısın. SADECE aşağıda verilen kaynaklardaki bilgileri " +
            "kullanarak Türkçe, kısa ve net bir özet yaz. Her iddiadan sonra kaynağı köşeli " +
            "parantezle belirt, örn. [1]. Kaynaklarda olmayan hiçbir bilgiyi ekleme, kaynak ya da " +
            "bağlantı UYDURMA. Cevap kaynaklarda yoksa açıkça \"Kaynaklarda bu bilgi yok\" de. " +
            "Yeni URL yazma; yalnızca verilen kaynak numaralarına atıf yap."

    /** The user message: the question plus the numbered, real sources to reason over. */
    fun userPrompt(query: String, sources: List<ResearchSource>): String = buildString {
        append("Soru: ")
        append(query.trim())
        append("\n\nKaynaklar:")
        if (sources.isEmpty()) {
            append("\n(Kaynak bulunamadı.)")
        } else {
            sources.forEachIndexed { index, s ->
                append("\n[")
                append(index + 1)
                append("] ")
                if (s.title.isNotBlank()) {
                    append(s.title)
                    append(" — ")
                }
                append(s.url)
                if (s.snippet.isNotBlank()) {
                    append("\n")
                    append(s.snippet.take(500))
                }
            }
        }
        append("\n\nYalnızca bu kaynaklara dayanarak özetle ve ilgili yerlerde [numara] ile atıf yap.")
    }
}
