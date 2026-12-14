package com.niko.ai.intelligence.memory

import com.niko.ai.core.normalizeTr
import com.niko.ai.domain.model.Message
import com.niko.ai.domain.model.Sender

/**
 * Deterministic, offline conversation summarizer (4.0 §1/§8). It only restates what was actually
 * said — real message snippets and counts plus the most frequent topic words — so it can never
 * invent content. No LLM, fully unit-tested.
 */
object ConversationSummarizer {

    fun summarize(messages: List<Message>, maxChars: Int = 300): String {
        val users = messages.filter { it.sender == Sender.USER && it.content.isNotBlank() }
        val nikos = messages.filter { it.sender == Sender.NIKO && it.content.isNotBlank() }
        if (users.isEmpty() && nikos.isEmpty()) return ""

        val firstUser = users.firstOrNull()?.content?.let(::oneLine)
        val lastUser = users.lastOrNull()?.content?.let(::oneLine)
        val topics = topKeywords(users.joinToString(" ") { it.content }, 4)

        val out = buildString {
            if (firstUser != null) append("İlk istek: \"${clip(firstUser, 90)}\". ")
            if (lastUser != null && lastUser != firstUser) append("Son konu: \"${clip(lastUser, 90)}\". ")
            if (topics.isNotEmpty()) append("Konular: ${topics.joinToString(", ")}. ")
            append("${users.size} kullanıcı mesajı, ${nikos.size} Niko yanıtı.")
        }.trim()
        return clip(out, maxChars)
    }

    private fun topKeywords(text: String, limit: Int): List<String> {
        val freq = LinkedHashMap<String, Int>()
        for (token in text.normalizeTr().split(Regex("[^a-z0-9]+"))) {
            if (token.length >= 4 && token !in STOPWORDS) freq[token] = (freq[token] ?: 0) + 1
        }
        return freq.entries.sortedByDescending { it.value }.take(limit).map { it.key }
    }

    private fun oneLine(s: String): String = s.replace(Regex("\\s+"), " ").trim()

    private fun clip(s: String, max: Int): String = if (s.length <= max) s else s.take(max - 1).trimEnd() + "…"

    private val STOPWORDS = setOf(
        "bir", "bana", "beni", "benim", "sen", "sana", "senin", "niko", "lutfen", "icin",
        "cok", "daha", "gibi", "ama", "yani", "falan", "sunu", "bunu", "nasil", "neden",
    )
}
