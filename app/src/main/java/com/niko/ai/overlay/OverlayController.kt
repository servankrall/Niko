package com.niko.ai.overlay

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Starts/stops the [OverlayService]. Must be called from a foreground context (a user action in
 * the app): starting a foreground service from the background is restricted on modern Android.
 * The service refuses to run without the "display over other apps" permission.
 */
object OverlayController {

    fun canDrawOverlays(context: Context): Boolean =
        runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)

    /** Starts the bubble only when the overlay permission is granted; otherwise does nothing. */
    fun start(context: Context) {
        if (!canDrawOverlays(context)) return
        val intent = Intent(context, OverlayService::class.java)
        runCatching { ContextCompat.startForegroundService(context, intent) }
    }

    fun stop(context: Context) {
        runCatching { context.stopService(Intent(context, OverlayService::class.java)) }
    }

    /** Reconciles the running state with the user's setting. */
    fun reconcile(context: Context, enabled: Boolean) {
        if (enabled && canDrawOverlays(context)) start(context) else stop(context)
    }
}
