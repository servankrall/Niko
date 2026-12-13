package com.niko.ai.domain.model

/**
 * Visual/behavioural states of the central Niko orb. Drives both the animation
 * in [com.niko.ai.presentation.orb.NikoOrb] and the status label on the main screen.
 */
enum class OrbState {
    IDLE,       // slow breathing
    LISTENING,  // reactive to microphone amplitude
    PROCESSING, // rotating particles while a tool/offline command runs
    THINKING,   // layered pulsing while the AI is generating
    SPEAKING,   // reacts to TTS output
    OFFLINE,    // distinct muted state, no internet
    ERROR,      // clear error indication, never a crash
}
