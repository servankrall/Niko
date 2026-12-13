package com.niko.ai.domain.model

/** Categories for the persistent personal memory engine (Part 6). */
enum class MemoryCategory {
    PROFILE,       // user profile facts
    PREFERENCE,    // preferences & settings the user stated
    PROJECT,       // saved projects
    GOAL,          // goals
    NOTE,          // important notes
    CONVERSATION,  // conversation summaries
    FACT,          // saved information / facts
    REMINDER_REF,  // link to a reminder
}

data class Memory(
    val id: Long = 0,
    val category: MemoryCategory,
    val title: String,
    val content: String,
    val pinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)
