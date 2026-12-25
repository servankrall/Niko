package com.niko.ai.accessibility

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.view.accessibility.AccessibilityEvent

/**
 * Lets Niko operate the whole phone through the official [AccessibilityService.performGlobalAction]
 * API: go home, back, open recents, pull down notifications/quick settings, lock the screen, take a
 * screenshot, show the power dialog.
 *
 * Deliberately bounded and privacy-respecting:
 *  - It performs only a **fixed set** of system global actions (see [GlobalActionKind]); it never
 *    taps arbitrary coordinates or runs AI-generated gestures.
 *  - It does **not** read screen content: the config sets `canRetrieveWindowContent="false"`,
 *    [onAccessibilityEvent] is empty, and no event types are requested. So enabling it does not let
 *    Niko see what is on your screen — it only lets Niko press these system buttons for you.
 *
 * Opt-in: Android requires the user to turn the service on in system Accessibility settings; it does
 * nothing until then. [AccessibilityController] talks to the running instance.
 */
class NikoAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally empty: we do not observe or read the screen.
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        if (instance === this) instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    /** Runs one of the allowed global actions. Returns false if this Android version lacks it. */
    fun run(kind: GlobalActionKind): Boolean {
        val action = when (kind) {
            GlobalActionKind.HOME -> GLOBAL_ACTION_HOME
            GlobalActionKind.BACK -> GLOBAL_ACTION_BACK
            GlobalActionKind.RECENTS -> GLOBAL_ACTION_RECENTS
            GlobalActionKind.NOTIFICATIONS -> GLOBAL_ACTION_NOTIFICATIONS
            GlobalActionKind.QUICK_SETTINGS -> GLOBAL_ACTION_QUICK_SETTINGS
            GlobalActionKind.POWER_DIALOG -> GLOBAL_ACTION_POWER_DIALOG
            GlobalActionKind.LOCK_SCREEN ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) GLOBAL_ACTION_LOCK_SCREEN else return false
            GlobalActionKind.SCREENSHOT ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) GLOBAL_ACTION_TAKE_SCREENSHOT else return false
        }
        return runCatching { performGlobalAction(action) }.getOrDefault(false)
    }

    companion object {
        @Volatile
        private var instance: NikoAccessibilityService? = null

        /** True when the user has enabled the service in system settings and it is connected. */
        fun isRunning(): Boolean = instance != null

        /** Performs [kind] if the service is running; false if not enabled or unsupported. */
        fun perform(kind: GlobalActionKind): Boolean = instance?.run(kind) ?: false
    }
}
