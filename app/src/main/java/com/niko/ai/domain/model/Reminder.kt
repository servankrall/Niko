package com.niko.ai.domain.model

enum class RepeatMode { ONCE, DAILY, WEEKLY }

data class Reminder(
    val id: Long = 0,
    val title: String,
    val note: String = "",
    val triggerAtMillis: Long,
    val repeat: RepeatMode = RepeatMode.ONCE,
    val enabled: Boolean = true,
    val completed: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)
