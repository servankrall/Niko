package com.niko.ai.presentation.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niko.ai.core.NetworkStatus
import com.niko.ai.di.AppContainer
import com.niko.ai.domain.ai.ChatMessage
import com.niko.ai.domain.ai.Role
import com.niko.ai.domain.model.Message
import com.niko.ai.domain.model.NikoSettings
import com.niko.ai.domain.model.OrbState
import com.niko.ai.domain.model.ResponseSource
import com.niko.ai.domain.model.Sender
import com.niko.ai.intelligence.EngineEvent
import com.niko.ai.voice.VoiceEvent
import com.niko.ai.voice.WakeWordBus
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AssistantUiState(
    val orbState: OrbState = OrbState.IDLE,
    val statusLabel: String = "Hazır",
    val partialText: String = "",
    val draftResponse: String = "",
    val messages: List<Message> = emptyList(),
    val isOnline: Boolean = true,
    val offlineOnly: Boolean = false,
    val micGranted: Boolean = false,
    val speechAvailable: Boolean = true,
    val amplitude: Float = 0f,
    val assistantName: String = "Niko",
    val busy: Boolean = false,
)

/**
 * Drives the voice-first pipeline (Part 3) and the central turn loop:
 * listen → recognize → route → respond (local or AI) → speak → return to idle.
 */
class AssistantViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(AssistantUiState())
    val state: StateFlow<AssistantUiState> = _state.asStateFlow()

    private val _navEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val navEvents: SharedFlow<String> = _navEvents.asSharedFlow()

    private var settings: NikoSettings = NikoSettings()
    private var conversationId: Long? = null
    private var turnJob: Job? = null
    private var speakWatchdog: Job? = null
    private var consumedWake = 0L

    private val speech = container.speech
    private val tts = container.tts

    init {
        _state.update { it.copy(speechAvailable = speech.isAvailable()) }
        observeSettings()
        observeConnectivity()
        observeVoice()
        observeTts()
        observeRms()
        observeWakeWord()
    }

    /**
     * Keeps [WakeWordBus] in step with the assistant: the always-on service pauses while a turn
     * is active, and a fresh wake-word detection starts listening for a command when we are idle.
     */
    private fun observeWakeWord() {
        viewModelScope.launch {
            state.collect { s ->
                WakeWordBus.assistantActive.value = s.orbState == OrbState.LISTENING ||
                    s.orbState == OrbState.PROCESSING ||
                    s.orbState == OrbState.THINKING ||
                    s.orbState == OrbState.SPEAKING
            }
        }
        viewModelScope.launch {
            WakeWordBus.lastWakeAt.collect { ts ->
                if (ts > consumedWake) {
                    consumedWake = ts
                    val fresh = System.currentTimeMillis() - ts < 10_000L
                    if (ts > 0L && fresh && !_state.value.busy && speech.isAvailable()) {
                        startListening()
                    }
                }
            }
        }
    }

    private fun observeSettings() {
        viewModelScope.launch {
            container.settingsRepository.settings.collect { s ->
                settings = s
                tts.setRate(s.speechRate)
                tts.setPitch(s.speechPitch)
                if (s.ttsVoice.isNotBlank()) tts.setVoice(s.ttsVoice)
                _state.update {
                    it.copy(
                        assistantName = s.assistantName,
                        offlineOnly = s.offlineOnly,
                        orbState = if (!it.busy) idleOrb(it.isOnline, s.offlineOnly) else it.orbState,
                        statusLabel = if (!it.busy) idleLabel(it.isOnline, s.offlineOnly) else it.statusLabel,
                    )
                }
            }
        }
    }

    private fun observeConnectivity() {
        viewModelScope.launch {
            container.connectivityObserver.status.collect { status ->
                val online = status == NetworkStatus.AVAILABLE
                _state.update {
                    it.copy(
                        isOnline = online,
                        orbState = if (!it.busy) idleOrb(online, it.offlineOnly) else it.orbState,
                        statusLabel = if (!it.busy) idleLabel(online, it.offlineOnly) else it.statusLabel,
                    )
                }
            }
        }
    }

    private fun observeVoice() {
        viewModelScope.launch {
            speech.events.collect { event ->
                when (event) {
                    is VoiceEvent.Ready -> _state.update {
                        it.copy(orbState = OrbState.LISTENING, statusLabel = "Dinliyorum…", busy = true, partialText = "")
                    }
                    is VoiceEvent.BeginningOfSpeech -> Unit
                    is VoiceEvent.Partial -> _state.update { it.copy(partialText = event.text) }
                    is VoiceEvent.EndOfSpeech -> _state.update {
                        it.copy(orbState = OrbState.PROCESSING, statusLabel = "Anlıyorum…")
                    }
                    is VoiceEvent.Result -> {
                        _state.update { it.copy(partialText = "") }
                        submit(event.text)
                    }
                    is VoiceEvent.Error -> onVoiceError(event)
                }
            }
        }
    }

    private fun observeTts() {
        viewModelScope.launch {
            tts.completed.collect {
                speakWatchdog?.cancel()
                // Speech finished → return to idle unless a new turn already started.
                _state.update {
                    if (it.orbState == OrbState.SPEAKING || it.orbState == OrbState.ERROR) {
                        it.copy(
                            orbState = idleOrb(it.isOnline, it.offlineOnly),
                            statusLabel = idleLabel(it.isOnline, it.offlineOnly),
                            busy = false,
                            amplitude = 0f,
                        )
                    } else {
                        it
                    }
                }
            }
        }
    }

    private fun observeRms() {
        viewModelScope.launch {
            speech.rms.collect { rms ->
                _state.update { if (it.orbState == OrbState.LISTENING) it.copy(amplitude = rms) else it }
            }
        }
    }

    // --- User actions ---

    fun onMicPressed() {
        val s = _state.value
        when {
            s.orbState == OrbState.SPEAKING -> stopSpeaking()
            s.orbState == OrbState.LISTENING -> cancelListening()
            s.busy -> cancelTurn()
            else -> startListening()
        }
    }

    fun startListening() {
        if (!speech.isAvailable()) {
            pushSystem("Bu cihazda ses tanıma servisi bulunamadı. Yazarak da konuşabiliriz.")
            return
        }
        speakWatchdog?.cancel()
        tts.stop()
        val preferOffline = settings.offlineOnly || !_state.value.isOnline
        _state.update { it.copy(orbState = OrbState.LISTENING, statusLabel = "Dinliyorum…", busy = true, partialText = "", draftResponse = "") }
        speech.start(preferOffline)
    }

    fun cancelListening() {
        speech.cancel()
        _state.update {
            it.copy(
                orbState = idleOrb(it.isOnline, it.offlineOnly),
                statusLabel = idleLabel(it.isOnline, it.offlineOnly),
                busy = false,
                partialText = "",
                amplitude = 0f,
            )
        }
    }

    fun stopSpeaking() {
        speakWatchdog?.cancel()
        tts.stop()
        _state.update {
            it.copy(
                orbState = idleOrb(it.isOnline, it.offlineOnly),
                statusLabel = idleLabel(it.isOnline, it.offlineOnly),
                busy = false,
                amplitude = 0f,
            )
        }
    }

    /**
     * Safety net for OEM TTS engines that occasionally never deliver onDone/onError: if we are
     * still SPEAKING after an estimate based on the text length, force a return to idle so the
     * UI (and the wake-word service, via [WakeWordBus]) is never stuck. Generous so it never cuts
     * off legitimate speech; real completion cancels it first.
     */
    private fun armSpeakingWatchdog(text: String) {
        speakWatchdog?.cancel()
        val estimateMs = (2500L + text.length * 75L).coerceAtMost(60_000L)
        speakWatchdog = viewModelScope.launch {
            kotlinx.coroutines.delay(estimateMs)
            _state.update {
                if (it.orbState == OrbState.SPEAKING || it.orbState == OrbState.ERROR) {
                    it.copy(
                        orbState = idleOrb(it.isOnline, it.offlineOnly),
                        statusLabel = idleLabel(it.isOnline, it.offlineOnly),
                        busy = false,
                        amplitude = 0f,
                    )
                } else {
                    it
                }
            }
        }
    }

    private fun cancelTurn() {
        turnJob?.cancel()
        speakWatchdog?.cancel()
        _state.update {
            it.copy(
                orbState = idleOrb(it.isOnline, it.offlineOnly),
                statusLabel = idleLabel(it.isOnline, it.offlineOnly),
                busy = false,
                draftResponse = "",
            )
        }
    }

    fun submit(userText: String) {
        val text = userText.trim()
        if (text.isEmpty()) return
        turnJob?.cancel()
        turnJob = viewModelScope.launch {
            val convId = ensureConversation(text)
            val userMsg = Message(conversationId = convId, sender = Sender.USER, content = text, source = ResponseSource.SYSTEM)
            appendMessage(userMsg)
            container.conversationRepository.addMessage(userMsg)

            _state.update { it.copy(orbState = OrbState.THINKING, statusLabel = "Düşünüyor…", busy = true, draftResponse = "") }

            val history = _state.value.messages
                .filter { it.sender == Sender.USER || it.sender == Sender.NIKO }
                .map { ChatMessage(if (it.sender == Sender.USER) Role.USER else Role.ASSISTANT, it.content) }
                .dropLast(1) // exclude the just-added user message (added explicitly in engine)

            container.conversationEngine
                .respond(text, settings, _state.value.isOnline, history)
                .collect { event -> handleEngineEvent(event, convId) }
        }
    }

    private suspend fun handleEngineEvent(event: EngineEvent, convId: Long) {
        when (event) {
            is EngineEvent.Token -> _state.update {
                it.copy(
                    draftResponse = it.draftResponse + event.delta,
                    orbState = OrbState.THINKING,
                    statusLabel = "Yazıyor…",
                )
            }

            is EngineEvent.Final -> {
                val source = event.source
                val nikoMsg = Message(conversationId = convId, sender = Sender.NIKO, content = event.text, source = source)
                appendMessage(nikoMsg)
                container.conversationRepository.addMessage(nikoMsg)
                _state.update { it.copy(draftResponse = "", orbState = OrbState.SPEAKING, statusLabel = "Konuşuyor…", amplitude = 0.4f) }
                tts.speak(event.text)
                armSpeakingWatchdog(event.text)
                event.navTarget?.let { _navEvents.tryEmit(it) }
                maybeSummarize(convId)
            }

            is EngineEvent.Failure -> {
                val msg = event.message
                val sysMsg = Message(conversationId = convId, sender = Sender.NIKO, content = msg, source = ResponseSource.SYSTEM)
                appendMessage(sysMsg)
                container.conversationRepository.addMessage(sysMsg)
                _state.update { it.copy(draftResponse = "", orbState = OrbState.ERROR, statusLabel = "Bir sorun oldu", busy = false) }
                tts.speak(msg)
                armSpeakingWatchdog(msg)
            }
        }
    }

    private fun onVoiceError(event: VoiceEvent.Error) {
        _state.update {
            it.copy(
                orbState = OrbState.ERROR,
                statusLabel = event.message,
                busy = false,
                partialText = "",
                amplitude = 0f,
            )
        }
        // Gently fall back to idle after showing the error.
        viewModelScope.launch {
            kotlinx.coroutines.delay(1800)
            _state.update {
                if (it.orbState == OrbState.ERROR) {
                    it.copy(orbState = idleOrb(it.isOnline, it.offlineOnly), statusLabel = idleLabel(it.isOnline, it.offlineOnly))
                } else {
                    it
                }
            }
        }
    }

    fun setMicGranted(granted: Boolean) {
        _state.update { it.copy(micGranted = granted) }
    }

    // --- helpers ---

    private suspend fun ensureConversation(firstText: String): Long {
        conversationId?.let { return it }
        val title = firstText.take(40)
        val id = container.conversationRepository.createConversation(title)
        conversationId = id
        return id
    }

    private fun appendMessage(message: Message) {
        _state.update { it.copy(messages = it.messages + message) }
    }

    /**
     * Periodically refreshes an automatic summary memory for the conversation (4.0 §1/§8).
     * Fire-and-forget and independent of the turn job so a new turn doesn't cancel it.
     */
    private fun maybeSummarize(convId: Long) {
        val count = _state.value.messages.count { it.sender == Sender.USER || it.sender == Sender.NIKO }
        if (count < 4 || count % 4 != 0) return
        val title = _state.value.messages.firstOrNull { it.sender == Sender.USER }?.content?.take(40).orEmpty()
        viewModelScope.launch {
            runCatching { container.conversationSummaryUseCase.summarizeAndStore(convId, title) }
        }
    }

    private fun pushSystem(text: String) {
        _state.update { it.copy(statusLabel = text) }
    }

    private fun idleOrb(online: Boolean, offlineOnly: Boolean): OrbState =
        if (!online || offlineOnly) OrbState.OFFLINE else OrbState.IDLE

    private fun idleLabel(online: Boolean, offlineOnly: Boolean): String = when {
        offlineOnly -> "Çevrimdışı mod"
        !online -> "Çevrimdışı"
        else -> "Hazır"
    }

    override fun onCleared() {
        super.onCleared()
        speakWatchdog?.cancel()
        speech.cancel()
        WakeWordBus.assistantActive.value = false
    }
}
