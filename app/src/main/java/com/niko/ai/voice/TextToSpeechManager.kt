package com.niko.ai.voice

import android.content.Context
import android.media.AudioAttributes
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
 *
 * Robustness notes (fixes a real hang):
 * - [speak] may be called before the engine has finished initializing (cold-start race) or
 *   after it has failed to initialize. In both cases we must still let callers recover, so
 *   the [completed] signal is *always* emitted eventually: a request made before the engine
 *   is ready is queued and spoken on init; a request that cannot be spoken at all emits
 *   completion immediately. This prevents the UI from being stuck in the SPEAKING state.
 */
class TextToSpeechManager(context: Context) {

    private val appContext = context.applicationContext
    private val audioFocus = AudioFocusHelper(appContext)

    private var tts: TextToSpeech? = null

    private var pendingRate = 1.0f
    private var pendingPitch = 1.0f
    private var pendingVoice: String = ""

    /** A single queued utterance requested before the engine was ready. */
    private var pendingText: String? = null
    private var pendingUtteranceId: String = ""

    /** True once init returned a terminal failure; the engine will never speak. */
    @Volatile private var failed = false

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    /** Emits the utteranceId when speech finishes, errors, or is skipped. Never silently absent. */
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
                // Route playback explicitly so it matches the assistant audio-focus request.
                runCatching {
                    tts?.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build(),
                    )
                }
                applyRate(pendingRate)
                applyPitch(pendingPitch)
                if (pendingVoice.isNotBlank()) applyVoice(pendingVoice)
                failed = false
                _isReady.value = true
                // Flush any utterance requested before we were ready.
                pendingText?.let { text ->
                    pendingText = null
                    doSpeak(text, pendingUtteranceId)
                }
            } else {
                // Engine could not initialize: let any waiting caller recover.
                failed = true
                _isReady.value = false
                pendingText?.let { id ->
                    pendingText = null
                    _completed.tryEmit(pendingUtteranceId)
                }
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

    /**
     * Speaks [text]. Always results in a [completed] emission for [utteranceId], even when the
     * engine is not ready or cannot speak, so callers never hang waiting for completion.
     */
    fun speak(text: String, utteranceId: String = "niko-${System.currentTimeMillis()}") {
        if (text.isBlank()) {
            _completed.tryEmit(utteranceId)
            return
        }
        val engine = tts
        when {
            engine == null || failed -> {
                // No usable engine — recover immediately (text is already shown on screen).
                _completed.tryEmit(utteranceId)
            }
            !_isReady.value -> {
                // Still initializing: queue the latest request; it is spoken on init.
                pendingText = text
                pendingUtteranceId = utteranceId
            }
            else -> doSpeak(text, utteranceId)
        }
    }

    private fun doSpeak(text: String, utteranceId: String) {
        val engine = tts ?: run {
            _completed.tryEmit(utteranceId)
            return
        }
        val code = runCatching {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        }.getOrDefault(TextToSpeech.ERROR)
        if (code == TextToSpeech.ERROR) {
            // The utterance listener will not fire — emit completion so the UI recovers.
            _isSpeaking.value = false
            _completed.tryEmit(utteranceId)
        }
    }

    /** Interrupts current speech immediately (Part 3: conversation interruption). */
    fun stop() {
        pendingText = null
        runCatching { tts?.stop() }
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

    /** Turkish voices as pure [VoiceInfo] for the labeler/UI (4.0 §9). */
    fun turkishVoiceInfos(): List<VoiceInfo> =
        runCatching {
            turkishVoices().map { v ->
                VoiceInfo(
                    name = v.name,
                    localeTag = v.locale.toLanguageTag(),
                    needsNetwork = v.isNetworkConnectionRequired,
                    quality = v.quality,
                )
            }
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
