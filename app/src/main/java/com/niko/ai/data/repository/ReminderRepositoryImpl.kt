package com.niko.ai.data.repository

import com.niko.ai.data.db.dao.ReminderDao
import com.niko.ai.domain.model.Reminder
import com.niko.ai.domain.repository.ReminderRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ReminderRepositoryImpl(private val dao: ReminderDao) : ReminderRepository {

    override fun observeAll(): Flow<List<Reminder>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun get(id: Long): Reminder? = dao.byId(id)?.toDomain()

    override suspend fun add(reminder: Reminder): Long = dao.insert(reminder.toEntity())

    override suspend fun update(reminder: Reminder) = dao.update(reminder.toEntity())

    override suspend fun setCompleted(id: Long, completed: Boolean) = dao.setCompleted(id, completed)

    override suspend fun delete(id: Long) = dao.deleteById(id)

    override suspend fun active(): List<Reminder> = dao.activeReminders().map { it.toDomain() }
}
