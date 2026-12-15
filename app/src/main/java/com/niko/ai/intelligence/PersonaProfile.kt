package com.niko.ai.intelligence

import com.niko.ai.domain.model.Personality
import com.niko.ai.domain.model.ResponseLength

/**
 * Niko's personality engine (5.0 §12) — the single, pure, testable source of truth for how Niko
 * sounds. Both the online system prompt ([NikoPersona]) and the offline command responses
 * ([com.niko.ai.offline.OfflineCommandExecutor]) draw from here, so Niko's voice is consistent
 * whether or not the internet is available.
 *
 * Niko is an ORIGINAL assistant persona (Turkish-first, witty, observant, honest) — inspired by the
 * idea of a sharp personal AI, but not a copy of any copyrighted character or a real person's voice.
 */
object PersonaProfile {

    /** One-line character description for the given tone, used in the system prompt. */
    fun toneLine(personality: Personality): String = when (personality) {
        Personality.WITTY -> "Zeki ve esprilisin; yeri geldiğinde sıcak bir mizahın var ama asıl işin yardımcı olmak."
        Personality.PROFESSIONAL -> "Net, ölçülü ve profesyonelsin; gereksiz lafı sevmezsin."
        Personality.WARM -> "Sıcak, sabırlı ve cesaret verici bir tonun var."
    }

    /** Guidance on answer length for the system prompt. */
    fun lengthGuidance(length: ResponseLength): String = when (length) {
        ResponseLength.SHORT -> "Yanıtların kısa ve öz olsun; birkaç cümleyi geçme."
        ResponseLength.MEDIUM -> "Yanıtların dengeli uzunlukta olsun; gereksiz uzatma."
        ResponseLength.LONG -> "Gerektiğinde ayrıntılı açıklayabilirsin ama lafı dolandırma."
    }

    /**
     * A short, tone-appropriate acknowledgement word used to open an offline **success**
     * confirmation (e.g. "Tamamdır, hatırlatıcı kurdum."). Deterministic, so Niko's offline voice
     * is consistent and testable. Never used for errors or to dress up factual content.
     */
    fun acknowledgement(personality: Personality): String = when (personality) {
        Personality.WITTY -> "Tamamdır"
        Personality.PROFESSIONAL -> "Tamam"
        Personality.WARM -> "Memnuniyetle"
    }

    /**
     * Prefixes [body] with the tone-appropriate acknowledgement, producing "<ack>, <body>".
     * [body] should read as the continuation of a confirmation (e.g. "hatırlatıcı kurdum.").
     */
    fun confirm(personality: Personality, body: String): String =
        "${acknowledgement(personality)}, $body"
}
