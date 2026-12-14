package com.niko.ai.intelligence.memory

import com.niko.ai.domain.model.Message
import com.niko.ai.domain.model.Sender
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationSummarizerTest {

    private fun msg(sender: Sender, content: String) =
        Message(conversationId = 1, sender = sender, content = content)

    @Test
    fun emptyConversationReturnsEmpty() {
        assertEquals("", ConversationSummarizer.summarize(emptyList()))
    }

    @Test
    fun onlySystemMessagesReturnsEmpty() {
        val messages = listOf(msg(Sender.SYSTEM, "başlatıldı"), msg(Sender.SYSTEM, "bağlandı"))
        assertEquals("", ConversationSummarizer.summarize(messages))
    }

    @Test
    fun includesCountsFirstAndLast() {
        val messages = listOf(
            msg(Sender.USER, "Kahve makinesi öner"),
            msg(Sender.NIKO, "Tabii, bütçen ne kadar?"),
            msg(Sender.USER, "Bütçem düşük"),
        )
        val summary = ConversationSummarizer.summarize(messages)
        assertTrue(summary.contains("İlk istek"))
        assertTrue(summary.contains("Kahve makinesi öner"))
        assertTrue(summary.contains("Son konu"))
        assertTrue(summary.contains("2 kullanıcı mesajı, 1 Niko yanıtı"))
    }

    @Test
    fun surfacesFrequentTopicWords() {
        val messages = listOf(
            msg(Sender.USER, "Tatil planı yapalım"),
            msg(Sender.USER, "Tatil için otel"),
            msg(Sender.USER, "Tatil bütçesi ne olmalı"),
        )
        val summary = ConversationSummarizer.summarize(messages)
        assertTrue(summary.contains("Konular"))
        assertTrue(summary.contains("tatil"))
    }

    @Test
    fun clipsToMaxChars() {
        val long = "a".repeat(400)
        val summary = ConversationSummarizer.summarize(listOf(msg(Sender.USER, long)), maxChars = 60)
        assertTrue(summary.length <= 60)
        assertTrue(summary.endsWith("…"))
    }

    @Test
    fun singleUserMessageHasNoSeparateLastTopic() {
        val summary = ConversationSummarizer.summarize(listOf(msg(Sender.USER, "Merhaba Niko")))
        assertTrue(summary.contains("İlk istek"))
        // With one user message, first and last are identical so no "Son konu" line is added.
        assertTrue(!summary.contains("Son konu"))
    }
}
