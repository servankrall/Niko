package com.niko.ai.domain.dashboard

import com.niko.ai.domain.proactive.Suggestion

/**
 * Smart Daily Assistant + Smart Offline Mode (5.0 §8 & §11).
 *
 * Everything here is composed ONLY from data Niko actually has — stored reminders, projects and
 * notes, plus the real runtime state (provider configured? online? offline-only?). Nothing is
 * invented, and the availability indicator is deliberately honest: a capability is reported as
 * ready only when it truly works right now.
 */

/** How ready a single capability is, right now. */
enum class CapabilityAvailability {
    /** Works right now. */
    AVAILABLE,

    /** Would work, but the user must configure an AI provider first. */
    NEEDS_SETUP,

    /** Configured, but needs an internet connection that is currently missing. */
    NEEDS_INTERNET,

    /** Temporarily disabled because the user turned on offline-only mode. */
    OFF,
}

/**
 * One capability and its current availability.
 *
 * [onDevice] marks the features that run fully on the device with **no API key and no internet** —
 * the set that answers the user's "API key olmasın, otomatik çalışsın" directly.
 */
data class CapabilityStatus(
    val id: String,
    val title: String,
    val availability: CapabilityAvailability,
    val onDevice: Boolean,
    val note: String = "",
)

/** A reminder reduced to exactly what the dashboard shows (stored data only). */
data class DashboardReminder(
    val id: Long,
    val title: String,
    val triggerAtMillis: Long,
    /** True when the trigger time is already in the past but the reminder is still active. */
    val overdue: Boolean,
)

/** An active project reduced to its name and open-task count (stored data only). */
data class DashboardProject(
    val projectId: Long,
    val name: String,
    val openTaskCount: Int,
)

/**
 * The full daily snapshot shown on the dashboard. Built by [com.niko.ai.intelligence.dashboard.DashboardBuilder]
 * from stored data; the screen only renders it.
 */
data class DailySnapshot(
    val greeting: String,
    val summaryLine: String,
    val dueToday: List<DashboardReminder>,
    val upcoming: List<DashboardReminder>,
    val activeProjects: List<DashboardProject>,
    val suggestions: List<Suggestion>,
    val capabilities: List<CapabilityStatus>,
    /** How many on-device capabilities are ready with no key and no internet. */
    val keylessReadyCount: Int,
    /** How many stored notes/memories Niko is holding. */
    val noteCount: Int,
)
