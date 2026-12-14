package com.niko.ai.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

/**
 * Starts/stops the [WakeWordService]. Must be called from a foreground context (an Activity or a
 * user-driven UI action): starting a microphone foreground service from the background is not
 * allowed on modern Android. The service itself refuses to run without the microphone permission.
 */
object WakeWordController {

    fun hasMicPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    /** Starts the service only when the mic permission is granted; otherwise does nothing. */
    fun start(context: Context) {
        if (!hasMicPermission(context)) return
        val intent = Intent(context, WakeWordService::class.java)
        runCatching { ContextCompat.startForegroundService(context, intent) }
    }

    fun stop(context: Context) {
        runCatching { context.stopService(Intent(context, WakeWordService::class.java)) }
    }

    /** Reconciles the running state with the user's setting. */
    fun sync(context: Context, enabled: Boolean) {
        if (enabled) start(context) else stop(context)
    }
}
