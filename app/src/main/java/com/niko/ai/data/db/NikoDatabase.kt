package com.niko.ai.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.niko.ai.data.db.dao.ConversationDao
import com.niko.ai.data.db.dao.MemoryDao
import com.niko.ai.data.db.dao.MessageDao
import com.niko.ai.data.db.dao.ReminderDao
import com.niko.ai.data.db.entity.ConversationEntity
import com.niko.ai.data.db.entity.MemoryEntity
import com.niko.ai.data.db.entity.MessageEntity
import com.niko.ai.data.db.entity.ReminderEntity

@Database(
    entities = [
        MemoryEntity::class,
        ConversationEntity::class,
        MessageEntity::class,
        ReminderEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class NikoDatabase : RoomDatabase() {
    abstract fun memoryDao(): MemoryDao
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun reminderDao(): ReminderDao

    companion object {
        const val NAME = "niko.db"
    }
}
