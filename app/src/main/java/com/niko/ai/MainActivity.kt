package com.niko.ai

import android.Manifest
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.niko.ai.domain.model.NikoSettings
import com.niko.ai.presentation.NikoNavHost
import com.niko.ai.presentation.theme.NikoTheme
import com.niko.ai.overlay.OverlayController
import com.niko.ai.voice.WakeWordController
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        applyWakeWindowFlags(intent)
        val container = (application as NikoApplication).container

        // Resume the "Hey Niko" service when enabled (we start it from the foreground, as a
        // microphone foreground service may not be started from the background on modern Android).
        lifecycleScope.launch {
            val current = container.settingsRepository.current()
            if (current.wakeWordEnabled) WakeWordController.start(this@MainActivity)
            // Same for the floating bubble: start it from the foreground when enabled.
            if (current.overlayEnabled) OverlayController.start(this@MainActivity)
        }

        setContent {
            val settings by container.settingsRepository.settings
                .collectAsStateWithLifecycle(initialValue = NikoSettings())

            NikoTheme(forceDark = settings.forceDark) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    NotificationPermissionGate()
                    WakeWordAutostartGate(enabled = settings.wakeWordEnabled)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .systemBarsPadding()
                            .imePadding(),
                    ) {
                        NikoNavHost(container)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyWakeWindowFlags(intent)
    }

    /**
     * When launched by the "Hey Niko" service (5.0), show Niko over the lock screen and turn the
     * screen on, then ask to dismiss the keyguard. On a secure lock the user still authenticates
     * to fully unlock; Niko remains usable by voice over the lock screen. On a normal launch the
     * flags are cleared so the app never shows over the lock screen unexpectedly.
     */
    private fun applyWakeWindowFlags(intent: Intent?) {
        val fromWake = intent?.getBooleanExtra(EXTRA_FROM_WAKE_WORD, false) == true
        if (fromWake) {
            runCatching { NotificationManagerCompat.from(this).cancel(WAKE_TRIGGER_NOTIF_ID) }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(fromWake)
            setTurnScreenOn(fromWake)
        } else {
            @Suppress("DEPRECATION")
            val flags = WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            if (fromWake) window.addFlags(flags) else window.clearFlags(flags)
        }
        if (fromWake) {
            runCatching {
                val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                if (km?.isKeyguardLocked == true) km.requestDismissKeyguard(this, null)
            }
        }
    }

    companion object {
        /** Set by [com.niko.ai.voice.WakeWordService] when it launches the app on a wake word. */
        const val EXTRA_FROM_WAKE_WORD = "niko.extra.from_wake_word"

        /** Must match WakeWordService's full-screen trigger notification id. */
        private const val WAKE_TRIGGER_NOTIF_ID = 4202
    }
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
private fun NotificationPermissionGate() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val permission = rememberPermissionState(Manifest.permission.POST_NOTIFICATIONS)
        LaunchedEffect(Unit) {
            if (!permission.status.isGranted) permission.launchPermissionRequest()
        }
    }
}

/**
 * Makes "Hey Niko" work automatically: when the wake word is enabled (the default), request the
 * microphone permission on first launch and start the listening service as soon as it is granted.
 * Android requires the user to grant the mic permission — that cannot be bypassed — but after a
 * one-time grant the wake word runs with no further setup.
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
private fun WakeWordAutostartGate(enabled: Boolean) {
    if (!enabled) return
    val context = LocalContext.current
    val mic = rememberPermissionState(Manifest.permission.RECORD_AUDIO) { granted ->
        if (granted) WakeWordController.start(context)
    }
    LaunchedEffect(enabled, mic.status.isGranted) {
        if (mic.status.isGranted) {
            WakeWordController.start(context)
        } else {
            mic.launchPermissionRequest()
        }
    }
}
