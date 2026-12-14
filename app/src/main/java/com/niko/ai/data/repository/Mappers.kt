package com.niko.ai.data.repository

import com.niko.ai.data.db.entity.ConversationEntity
import com.niko.ai.data.db.entity.MemoryEntity
import com.niko.ai.data.db.entity.MessageEntity
import com.niko.ai.data.db.entity.ProjectEntity
import com.niko.ai.data.db.entity.ProjectEntryEntity
import com.niko.ai.data.db.entity.ReminderEntity
import com.niko.ai.domain.model.Conversation
import com.niko.ai.domain.model.Memory
import com.niko.ai.domain.model.MemoryCategory
import com.niko.ai.domain.model.Message
import com.niko.ai.domain.model.Project
import com.niko.ai.domain.model.ProjectEntry
import com.niko.ai.domain.model.ProjectEntryType
import com.niko.ai.domain.model.ProjectStatus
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
    importance = importance,
    projectId = projectId,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun Memory.toEntity(): MemoryEntity = MemoryEntity(
    id = id,
    category = category.name,
    title = title,
    content = content,
    pinned = pinned,
    importance = importance,
    projectId = projectId,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun ProjectEntity.toDomain(): Project = Project(
    id = id,
    name = name,
    description = description,
    status = runCatching { ProjectStatus.valueOf(status) }.getOrDefault(ProjectStatus.ACTIVE),
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun Project.toEntity(): ProjectEntity = ProjectEntity(
    id = id,
    name = name,
    description = description,
    status = status.name,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun ProjectEntryEntity.toDomain(): ProjectEntry = ProjectEntry(
    id = id,
    projectId = projectId,
    type = runCatching { ProjectEntryType.valueOf(type) }.getOrDefault(ProjectEntryType.NOTE),
    content = content,
    done = done,
    createdAt = createdAt,
)

fun ProjectEntry.toEntity(): ProjectEntryEntity = ProjectEntryEntity(
    id = id,
    projectId = projectId,
    type = type.name,
    content = content,
    done = done,
    createdAt = createdAt,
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
