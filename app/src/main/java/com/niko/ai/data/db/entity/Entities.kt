package com.niko.ai.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val title: String,
    val content: String,
    val pinned: Boolean = false,
    val importance: Int = 3,
    val projectId: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val status: String = "ACTIVE",
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "project_entries",
    indices = [Index("projectId")],
)
data class ProjectEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val type: String,
    val content: String,
    val done: Boolean = false,
    val createdAt: Long,
)

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "messages",
    indices = [Index("conversationId")],
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationId: Long,
    val sender: String,
    val content: String,
    val source: String,
    val timestamp: Long,
)

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val note: String,
    val triggerAtMillis: Long,
    val repeat: String,
    val enabled: Boolean,
    val completed: Boolean,
    val createdAt: Long,
)
