package com.niko.ai.tools

import com.niko.ai.offline.AppTarget

/**
 * Security allowlist for actions Niko may take (Part 15). No action runs unless its id is
 * registered here, and parameters are validated against the registry. This is the single
 * gate the executor and (future) AI tool-calling must pass through — nothing arbitrary runs.
 */
object ToolRegistry {

    enum class ToolId {
        OPEN_APP, SET_REMINDER, SHOW_REMINDERS, SHOW_PROJECTS, REMEMBER_NOTE,
        READ_TIME, READ_DATE, CALCULATE, READ_BATTERY, READ_STORAGE, READ_NETWORK,
        TOGGLE_FLASHLIGHT, OPEN_NOTES, TOGGLE_CONNECTIVITY, CAPABILITIES,
        // Real device actions (5.0)
        SET_TIMER, MAKE_CALL, SEND_SMS, SEND_WHATSAPP, COMPOSE_EMAIL, SHARE_TEXT,
        OPEN_URL, WEB_SEARCH, NAVIGATE, SET_VOLUME, OPEN_SETTING, COPY_TEXT, ADD_CALENDAR_EVENT,
        // Whole-phone control via the accessibility global-action API (bounded; opt-in).
        GLOBAL_ACTION,
        // Media & sound & quick capture.
        MEDIA_CONTROL, RINGER_MODE, DO_NOT_DISTURB, TAKE_PHOTO, READ_CONTACT_NUMBER,
        // Screen control.
        SET_BRIGHTNESS, SET_AUTO_ROTATE,
        // Contacts, call log, alarms, status, app management.
        ADD_CONTACT, SHOW_CALL_LOG, SHOW_ALARMS, DEVICE_STATUS, MANAGE_APP,
    }

    private val allowed: Set<ToolId> = ToolId.entries.toSet()

    /** Only these external apps may be launched automatically. */
    private val allowedAppTargets: Set<AppTarget> = AppTarget.entries.toSet()

    fun isAllowed(id: ToolId): Boolean = id in allowed

    fun isAppTargetAllowed(target: AppTarget): Boolean = target in allowedAppTargets
}
