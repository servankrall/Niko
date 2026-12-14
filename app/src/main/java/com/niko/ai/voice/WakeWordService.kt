package com.niko.ai.voice

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.niko.ai.MainActivity
import com.niko.ai.NikoApplication
import com.niko.ai.R
import com.niko.ai.core.normalizeTr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Optional, opt-in "Hey Niko" wake word (Part 3, deferred feature).
 *
 * Implementation is deliberately dependency-free: it runs the Android [SpeechRecognizer] in a
 * restart loop inside a foreground service (with a persistent, honest notification so the user
 * always knows the mic may be listening). On hearing the wake phrase it signals [WakeWordBus]
 * and brings the app forward; the assistant then listens for the actual command.
 *
 * Limitations (documented in docs/KNOWN_LIMITATIONS.md): continuous recognition is battery-heavy,
 * on many devices it needs a network connection, and reliability varies by OEM. It is off by
 * default and the app is fully usable without it (push-to-talk is primary).
 */
class WakeWordService : Service() {

    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observeJob: Job? = null

    private var recognizer: SpeechRecognizer? = null
    private var listening = false
    private var stopped = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!hasMicPermission() || !startForegroundSafely()) {
            stopSelf()
            return
        }
        observeJob = scope.launch {
            WakeWordBus.assistantActive.collect { active ->
                if (active) stopRecognizer() else scheduleRestart(300L)
            }
        }
        scheduleRestart(0L)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        stopped = true
        observeJob?.cancel()
        main.removeCallbacksAndMessages(null)
        stopRecognizer()
        super.onDestroy()
    }

    // --- Recognizer loop (main thread only) ---

    private fun scheduleRestart(delayMs: Long) {
        if (stopped) return
        main.removeCallbacksAndMessages(null)
        main.postDelayed({
            if (stopped || listening || WakeWordBus.assistantActive.value) return@postDelayed
            startRecognizer()
        }, delayMs)
    }

    private fun startRecognizer() {
        if (stopped || listening) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            // Nothing to listen with; keep the service alive but idle and retry occasionally.
            scheduleRestart(10_000L)
            return
        }
        val sr = recognizer ?: runCatching {
            SpeechRecognizer.createSpeechRecognizer(this).also { it.setRecognitionListener(listener) }
        }.getOrNull()
        if (sr == null) {
            scheduleRestart(5_000L)
            return
        }
        recognizer = sr
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
            // Prefer on-device recognition for the always-on loop to reduce data/battery use.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
        }
        listening = true
        runCatching { sr.startListening(intent) }.onFailure {
            listening = false
            scheduleRestart(2_000L)
        }
    }

    private fun stopRecognizer() {
        listening = false
        main.removeCallbacksAndMessages(null)
        val sr = recognizer
        recognizer = null
        runCatching { sr?.cancel() }
        runCatching { sr?.destroy() }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}

        override fun onPartialResults(partialResults: Bundle?) {
            if (hasWake(partialResults)) onWakeDetected()
        }

        override fun onResults(results: Bundle?) {
            listening = false
            if (hasWake(results)) onWakeDetected() else scheduleRestart(350L)
        }

        override fun onError(error: Int) {
            listening = false
            val delay = when (error) {
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 1_800L
                SpeechRecognizer.ERROR_CLIENT -> 1_500L
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> 30_000L
                else -> 500L
            }
            scheduleRestart(delay)
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    private fun hasWake(bundle: Bundle?): Boolean {
        val hits = bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
        return hits.any { matchesWakePhrase(it) }
    }

    private fun onWakeDetected() {
        if (stopped) return
        stopRecognizer()
        WakeWordBus.signalWake()
        // Bring the assistant to the front. Background activity starts are restricted on modern
        // Android; when blocked, the foreground app still reacts via WakeWordBus.
        runCatching {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP,
                    )
                    putExtra(MainActivity.EXTRA_FROM_WAKE_WORD, true)
                },
            )
        }
        // Safety net: if the assistant never takes over, resume listening.
        scheduleRestart(6_000L)
    }

    // --- helpers ---

    private fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun startForegroundSafely(): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIF_ID, buildNotification())
        }
        true
    }.getOrDefault(false)

    private fun buildNotification(): Notification {
        val tap = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, NikoApplication.WAKE_WORD_CHANNEL)
            .setContentTitle("Niko dinlemede")
            .setContentText("\"Hey Niko\" demeni bekliyorum.")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setOngoing(true)
            .setContentIntent(tap)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private companion object {
        const val NOTIF_ID = 4201

        /** Accepts the wake phrase and common Turkish mishearings of "Niko". */
        fun matchesWakePhrase(text: String): Boolean {
            val n = text.normalizeTr()
            if (n.contains("hey niko") || n.contains("hey niku") || n.contains("hey nico") ||
                n.contains("hey neko")
            ) {
                return true
            }
            return Regex("\\bni[kc][oue]\\b").containsMatchIn(n)
        }
    }
}
