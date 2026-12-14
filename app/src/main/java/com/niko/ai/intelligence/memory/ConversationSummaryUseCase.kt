package com.niko.ai.intelligence.memory

import com.niko.ai.domain.model.Memory
import com.niko.ai.domain.model.MemoryCategory
import com.niko.ai.domain.repository.ConversationRepository
import com.niko.ai.domain.repository.MemoryRepository

/**
 * Builds and stores an automatic summary of a conversation as a CONVERSATION memory (4.0 §1/§8),
 * so Niko can later recall "the thing we talked about". Uses the deterministic
 * [ConversationSummarizer] (no invention) and [MemoryRepository.saveSmart] so repeated summaries
 * of the same conversation update one memory rather than piling up.
 */
class ConversationSummaryUseCase(
    private val conversationRepository: ConversationRepository,
    private val memoryRepository: MemoryRepository,
) {

    suspend fun summarizeAndStore(conversationId: Long, conversationTitle: String): String? {
        val messages = conversationRepository.getMessages(conversationId)
        if (messages.size < MIN_MESSAGES) return null
        val summary = ConversationSummarizer.summarize(messages)
        if (summary.isBlank()) return null
        val title = "Sohbet: " + conversationTitle.ifBlank { "önceki konuşma" }.take(40)
        memoryRepository.saveSmart(
            Memory(
                category = MemoryCategory.CONVERSATION,
                title = title,
                content = summary,
                importance = 2,
            ),
        )
        return summary
    }

    companion object {
        const val MIN_MESSAGES = 4
    }
}
