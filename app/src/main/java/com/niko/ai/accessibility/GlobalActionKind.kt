package com.niko.ai.accessibility

/**
 * The fixed, allow-listed set of system actions Niko may perform through the accessibility service.
 * Pure Kotlin (no Android imports) so parser logic that references it stays unit-testable.
 */
enum class GlobalActionKind {
    HOME,
    BACK,
    RECENTS,
    NOTIFICATIONS,
    QUICK_SETTINGS,
    POWER_DIALOG,
    LOCK_SCREEN,
    SCREENSHOT,
}
