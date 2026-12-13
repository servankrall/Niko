package com.niko.ai.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.niko.ai.presentation.orb.normalizeRms
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/** Events emitted by the recognizer; collected by the ViewModel to drive the pipeline. */
sealed interface VoiceEvent {
    data object Ready : VoiceEvent
    data object BeginningOfSpeech : VoiceEvent
    data object EndOfSpeech : VoiceEvent
    data class Partial(val text: String) : VoiceEvent
    data class Result(val text: String) : VoiceEvent
    data class Error(val code: Int, val message: String, val recoverable: Boolean) : VoiceEvent
}

/**
 * Native Turkish speech recognition (Part 3). Must be created and driven on the main thread;
 * the ViewModel calls start/stop from a main-dispatched scope. Emits [VoiceEvent]s and a
 * normalized RMS amplitude the orb reacts to.
 */
class SpeechRecognizerManager(context: Context) {

    private val appContext = context.applicationContext
    private var recognizer: SpeechRecognizer? = null

    private val _events = MutableSharedFlow<VoiceEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<VoiceEvent> = _events.asSharedFlow()

    private val _rms = MutableStateFlow(0f)
    val rms: StateFlow<Float> = _rms.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(appContext)

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _isListening.value = true
            _events.tryEmit(VoiceEvent.Ready)
        }

        override fun onBeginningOfSpeech() {
            _events.tryEmit(VoiceEvent.BeginningOfSpeech)
        }

        override fun onRmsChanged(rmsdB: Float) {
            _rms.value = normalizeRms(rmsdB)
        }

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
            _isListening.value = false
            _rms.value = 0f
            _events.tryEmit(VoiceEvent.EndOfSpeech)
        }

        override fun onError(error: Int) {
            _isListening.value = false
            _rms.value = 0f
            val recoverable = error == SpeechRecognizer.ERROR_NO_MATCH ||
                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT
            _events.tryEmit(VoiceEvent.Error(error, errorMessage(error), recoverable))
        }

        override fun onResults(results: Bundle?) {
            _isListening.value = false
            _rms.value = 0f
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (text.isNotEmpty()) {
                _events.tryEmit(VoiceEvent.Result(text))
            } else {
                _events.tryEmit(VoiceEvent.Error(SpeechRecognizer.ERROR_NO_MATCH, errorMessage(SpeechRecognizer.ERROR_NO_MATCH), true))
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val text = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (text.isNotEmpty()) _events.tryEmit(VoiceEvent.Partial(text))
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    /** Starts listening. [preferOffline] asks the engine to use an on-device model if installed. */
    fun start(preferOffline: Boolean = false) {
        if (recognizer == null) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(appContext).also {
                it.setRecognitionListener(listener)
            }
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "tr-TR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, preferOffline)
            }
        }
        _rms.value = 0f
        runCatching { recognizer?.startListening(intent) }
            .onFailure {
                _isListening.value = false
                _events.tryEmit(VoiceEvent.Error(-1, "Ses tanıma başlatılamadı.", false))
            }
    }

    fun stop() {
        runCatching { recognizer?.stopListening() }
        _isListening.value = false
    }

    fun cancel() {
        runCatching { recognizer?.cancel() }
        _isListening.value = false
        _rms.value = 0f
    }

    fun destroy() {
        runCatching { recognizer?.destroy() }
        recognizer = null
        _isListening.value = false
    }

    private fun errorMessage(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_AUDIO -> "Ses kaydında bir sorun oldu."
        SpeechRecognizer.ERROR_CLIENT -> "Ses tanıma istemcisinde bir hata oluştu."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mikrofon izni verilmemiş."
        SpeechRecognizer.ERROR_NETWORK -> "Ses tanıma için internet gerekiyor; şu an bağlanamadım."
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Ağ zaman aşımına uğradı."
        SpeechRecognizer.ERROR_NO_MATCH -> "Seni anlayamadım, tekrar eder misin?"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Ses tanıma meşgul, bir saniye."
        SpeechRecognizer.ERROR_SERVER -> "Ses tanıma sunucusunda bir sorun var."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Bir şey duyamadım."
        else -> "Ses tanımada beklenmedik bir hata oluştu."
    }
}
