package com.niko.ai.data.repository

import com.niko.ai.data.db.dao.ConversationDao
import com.niko.ai.data.db.dao.MessageDao
import com.niko.ai.domain.model.Conversation
import com.niko.ai.domain.model.Message
import com.niko.ai.domain.repository.ConversationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ConversationRepositoryImpl(
    private val conversationDao: ConversationDao,
    private val messageDao: MessageDao,
) : ConversationRepository {

    override fun observeConversations(): Flow<List<Conversation>> =
        conversationDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeMessages(conversationId: Long): Flow<List<Message>> =
        messageDao.observeForConversation(conversationId).map { list -> list.map { it.toDomain() } }

    override suspend fun getConversation(id: Long): Conversation? =
        conversationDao.byId(id)?.toDomain(conversationDao.messageCount(id))

    override suspend fun createConversation(title: String): Long {
        val now = System.currentTimeMillis()
        return conversationDao.insert(
            com.niko.ai.data.db.entity.ConversationEntity(
                title = title.ifBlank { "Sohbet" },
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    override suspend fun renameConversation(id: Long, title: String) {
        val existing = conversationDao.byId(id) ?: return
        conversationDao.update(existing.copy(title = title, updatedAt = System.currentTimeMillis()))
    }

    override suspend fun deleteConversation(id: Long) {
        messageDao.deleteForConversation(id)
        conversationDao.deleteById(id)
    }

    override suspend fun addMessage(message: Message): Long {
        val id = messageDao.insert(message.toEntity())
        conversationDao.touch(message.conversationId, System.currentTimeMillis())
        return id
    }

    override suspend fun getMessages(conversationId: Long): List<Message> =
        messageDao.forConversation(conversationId).map { it.toDomain() }

    override suspend fun getRecentMessages(conversationId: Long, limit: Int): List<Message> =
        messageDao.recentForConversation(conversationId, limit).map { it.toDomain() }.sortedBy { it.timestamp }

    override suspend fun searchMessages(query: String): List<Message> =
        messageDao.search(query.trim()).map { it.toDomain() }
}
