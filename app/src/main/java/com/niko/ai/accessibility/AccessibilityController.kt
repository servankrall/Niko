package com.niko.ai.accessibility

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.TextUtils

/**
 * Thin façade over [NikoAccessibilityService] for the rest of the app. Also answers whether the
 * service is enabled and opens the system Accessibility settings so the user can turn it on.
 */
object AccessibilityController {

    /** True when Niko's accessibility service is both running and enabled in system settings. */
    fun isEnabled(context: Context): Boolean {
        if (NikoAccessibilityService.isRunning()) return true
        // Fall back to the system setting (covers the brief window before onServiceConnected).
        val expected = "${context.packageName}/${NikoAccessibilityService::class.java.name}"
        val enabled = runCatching {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            )
        }.getOrNull().orEmpty()
        if (enabled.isBlank()) return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabled)
        while (splitter.hasNext()) {
            if (splitter.next().equals(expected, ignoreCase = true)) return true
        }
        return false
    }

    /** Performs a bounded global action; false if the service is not enabled or unsupported. */
    fun perform(kind: GlobalActionKind): Boolean = NikoAccessibilityService.perform(kind)

    /** Opens the system Accessibility settings screen so the user can enable Niko's service. */
    fun openSettings(context: Context): Boolean = runCatching {
        context.startActivity(
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        true
    }.getOrDefault(false)
}
