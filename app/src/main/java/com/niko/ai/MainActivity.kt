package com.niko.ai

import android.Manifest
import android.os.Build
import android.os.Bundle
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.niko.ai.domain.model.NikoSettings
import com.niko.ai.presentation.NikoNavHost
import com.niko.ai.presentation.theme.NikoTheme
import com.niko.ai.voice.WakeWordController
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as NikoApplication).container

        // Resume the "Hey Niko" service when enabled (we start it from the foreground, as a
        // microphone foreground service may not be started from the background on modern Android).
        lifecycleScope.launch {
            val current = container.settingsRepository.current()
            if (current.wakeWordEnabled) WakeWordController.start(this@MainActivity)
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

    companion object {
        /** Set by [com.niko.ai.voice.WakeWordService] when it launches the app on a wake word. */
        const val EXTRA_FROM_WAKE_WORD = "niko.extra.from_wake_word"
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
