package com.niko.ai.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.niko.ai.core.TURKISH
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Native Android TextToSpeech wrapper (Part 3) — the free, offline-capable speech engine.
 * Speaks Turkish, reports speaking state, and manages audio focus during playback.
 */
class TextToSpeechManager(context: Context) {

    private val appContext = context.applicationContext
    private val audioFocus = AudioFocusHelper(appContext)

    private var tts: TextToSpeech? = null
    private var pendingRate = 1.0f
    private var pendingPitch = 1.0f
    private var pendingVoice: String = ""

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _completed = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val completed: SharedFlow<String> = _completed.asSharedFlow()

    private val _turkishAvailable = MutableStateFlow(true)
    val turkishAvailable: StateFlow<Boolean> = _turkishAvailable.asStateFlow()

    fun init() {
        if (tts != null) return
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val result = runCatching { tts?.setLanguage(TURKISH) }.getOrNull()
                _turkishAvailable.value = result != TextToSpeech.LANG_MISSING_DATA &&
                    result != TextToSpeech.LANG_NOT_SUPPORTED
                applyRate(pendingRate)
                applyPitch(pendingPitch)
                if (pendingVoice.isNotBlank()) applyVoice(pendingVoice)
                _isReady.value = true
            } else {
                _isReady.value = false
            }
        }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _isSpeaking.value = true
                audioFocus.requestTransient()
            }

            override fun onDone(utteranceId: String?) {
                _isSpeaking.value = false
                audioFocus.abandon()
                _completed.tryEmit(utteranceId ?: "")
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _isSpeaking.value = false
                audioFocus.abandon()
                _completed.tryEmit(utteranceId ?: "")
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                _isSpeaking.value = false
                audioFocus.abandon()
                _completed.tryEmit(utteranceId ?: "")
            }
        })
    }

    fun speak(text: String, utteranceId: String = "niko-${System.currentTimeMillis()}") {
        val engine = tts ?: return
        if (text.isBlank()) return
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    /** Interrupts current speech immediately (Part 3: conversation interruption). */
    fun stop() {
        tts?.stop()
        _isSpeaking.value = false
        audioFocus.abandon()
    }

    fun setRate(rate: Float) {
        pendingRate = rate
        applyRate(rate)
    }

    fun setPitch(pitch: Float) {
        pendingPitch = pitch
        applyPitch(pitch)
    }

    fun setVoice(voiceName: String) {
        pendingVoice = voiceName
        if (voiceName.isNotBlank()) applyVoice(voiceName)
    }

    fun turkishVoices(): List<Voice> =
        runCatching {
            tts?.voices?.filter { it.locale.language == "tr" }?.sortedBy { it.name } ?: emptyList()
        }.getOrDefault(emptyList())

    private fun applyRate(rate: Float) {
        tts?.setSpeechRate(rate.coerceIn(0.5f, 2.0f))
    }

    private fun applyPitch(pitch: Float) {
        tts?.setPitch(pitch.coerceIn(0.5f, 2.0f))
    }

    private fun applyVoice(name: String) {
        val match = tts?.voices?.firstOrNull { it.name == name } ?: return
        runCatching { tts?.voice = match }
    }

    fun shutdown() {
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
        _isReady.value = false
        _isSpeaking.value = false
    }
}
