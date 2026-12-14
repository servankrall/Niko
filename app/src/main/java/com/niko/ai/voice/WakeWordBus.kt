package com.niko.ai.voice

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-process signal bus between the always-on [WakeWordService] and the assistant UI/ViewModel.
 *
 * The service runs in the same process as the app (no separate `:process`), so a plain object
 * is enough. Two signals:
 *  - [lastWakeAt]: timestamp of the most recent wake-word detection. The assistant observes it
 *    and, when it sees a newer value while idle, starts listening for a command. Using a
 *    timestamp (not an event) means a screen composed *after* the wake still sees it.
 *  - [assistantActive]: true while the assistant is listening/thinking/speaking. The service
 *    pauses its own recognizer while this is true, so the two never fight over the microphone.
 */
object WakeWordBus {

    private val _lastWakeAt = MutableStateFlow(0L)
    val lastWakeAt: StateFlow<Long> = _lastWakeAt.asStateFlow()

    val assistantActive = MutableStateFlow(false)

    /** Called by the wake-word service when it hears the wake phrase. */
    fun signalWake() {
        _lastWakeAt.value = System.currentTimeMillis()
    }
}
