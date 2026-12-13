package com.niko.ai.data.repository

import com.niko.ai.data.db.entity.ConversationEntity
import com.niko.ai.data.db.entity.MemoryEntity
import com.niko.ai.data.db.entity.MessageEntity
import com.niko.ai.data.db.entity.ReminderEntity
import com.niko.ai.domain.model.Conversation
import com.niko.ai.domain.model.Memory
import com.niko.ai.domain.model.MemoryCategory
import com.niko.ai.domain.model.Message
import com.niko.ai.domain.model.Reminder
import com.niko.ai.domain.model.RepeatMode
import com.niko.ai.domain.model.ResponseSource
import com.niko.ai.domain.model.Sender

fun MemoryEntity.toDomain(): Memory = Memory(
    id = id,
    category = runCatching { MemoryCategory.valueOf(category) }.getOrDefault(MemoryCategory.FACT),
    title = title,
    content = content,
    pinned = pinned,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun Memory.toEntity(): MemoryEntity = MemoryEntity(
    id = id,
    category = category.name,
    title = title,
    content = content,
    pinned = pinned,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun ConversationEntity.toDomain(messageCount: Int = 0): Conversation = Conversation(
    id = id,
    title = title,
    createdAt = createdAt,
    updatedAt = updatedAt,
    messageCount = messageCount,
)

fun MessageEntity.toDomain(): Message = Message(
    id = id,
    conversationId = conversationId,
    sender = runCatching { Sender.valueOf(sender) }.getOrDefault(Sender.SYSTEM),
    content = content,
    source = runCatching { ResponseSource.valueOf(source) }.getOrDefault(ResponseSource.SYSTEM),
    timestamp = timestamp,
)

fun Message.toEntity(): MessageEntity = MessageEntity(
    id = id,
    conversationId = conversationId,
    sender = sender.name,
    content = content,
    source = source.name,
    timestamp = timestamp,
)

fun ReminderEntity.toDomain(): Reminder = Reminder(
    id = id,
    title = title,
    note = note,
    triggerAtMillis = triggerAtMillis,
    repeat = runCatching { RepeatMode.valueOf(repeat) }.getOrDefault(RepeatMode.ONCE),
    enabled = enabled,
    completed = completed,
    createdAt = createdAt,
)

fun Reminder.toEntity(): ReminderEntity = ReminderEntity(
    id = id,
    title = title,
    note = note,
    triggerAtMillis = triggerAtMillis,
    repeat = repeat.name,
    enabled = enabled,
    completed = completed,
    createdAt = createdAt,
)
