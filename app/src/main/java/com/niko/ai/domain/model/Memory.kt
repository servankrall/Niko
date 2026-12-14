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
    /**
     * Importance 1–5 (default 3). Higher = more likely to be surfaced in retrieval and kept
     * when space is tight. Pinned memories are effectively treated as maximally important.
     */
    val importance: Int = DEFAULT_IMPORTANCE,
    /** Optional link to a [Project] so memories can live in a project-specific space. */
    val projectId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val effectiveImportance: Int get() = if (pinned) MAX_IMPORTANCE else importance.coerceIn(MIN_IMPORTANCE, MAX_IMPORTANCE)

    companion object {
        const val MIN_IMPORTANCE = 1
        const val MAX_IMPORTANCE = 5
        const val DEFAULT_IMPORTANCE = 3
    }
}
