package com.niko.ai.domain.repository

import com.niko.ai.domain.model.Conversation
import com.niko.ai.domain.model.Memory
import com.niko.ai.domain.model.MemoryCategory
import com.niko.ai.domain.model.Message
import com.niko.ai.domain.model.NikoSettings
import com.niko.ai.domain.model.Reminder
import kotlinx.coroutines.flow.Flow

interface MemoryRepository {
    fun observeAll(): Flow<List<Memory>>
    suspend fun save(memory: Memory): Long
    suspend fun update(memory: Memory)
    suspend fun delete(id: Long)
    suspend fun byCategory(category: MemoryCategory): List<Memory>
    suspend fun search(query: String, limit: Int = 20): List<Memory>
    suspend fun recent(limit: Int = 50): List<Memory>
    /** Keyword-based relevance retrieval used to ground the AI; semantic-ready fallback. */
    suspend fun findRelevant(text: String, limit: Int = 5): List<Memory>
}

interface ConversationRepository {
    fun observeConversations(): Flow<List<Conversation>>
    fun observeMessages(conversationId: Long): Flow<List<Message>>
    suspend fun getConversation(id: Long): Conversation?
    suspend fun createConversation(title: String): Long
    suspend fun renameConversation(id: Long, title: String)
    suspend fun deleteConversation(id: Long)
    suspend fun addMessage(message: Message): Long
    suspend fun getMessages(conversationId: Long): List<Message>
    suspend fun getRecentMessages(conversationId: Long, limit: Int): List<Message>
    suspend fun searchMessages(query: String): List<Message>
}

interface ReminderRepository {
    fun observeAll(): Flow<List<Reminder>>
    suspend fun get(id: Long): Reminder?
    suspend fun add(reminder: Reminder): Long
    suspend fun update(reminder: Reminder)
    suspend fun setCompleted(id: Long, completed: Boolean)
    suspend fun delete(id: Long)
    suspend fun active(): List<Reminder>
}

interface SettingsRepository {
    val settings: Flow<NikoSettings>
    suspend fun current(): NikoSettings
    suspend fun update(transform: (NikoSettings) -> NikoSettings)
}
