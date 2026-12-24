package com.niko.ai.voice

import android.app.KeyguardManager
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.niko.ai.MainActivity
import com.niko.ai.NikoApplication
import com.niko.ai.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Optional, opt-in "Hey Niko" wake word (Part 3, deferred feature).
 *
 * Dependency-free: runs the Android [SpeechRecognizer] in a continuous restart loop inside a
 * microphone foreground service (with a persistent, honest notification). On hearing the wake
 * phrase it signals [WakeWordBus] and brings the app forward; the assistant then listens for the
 * actual command.
 *
 * Reliability measures:
 *  - Uses the **on-device** recognizer when the platform offers one (API 33+), which is built for
 *    always-on use: lower latency, no network, fewer stalls. Falls back to the default recognizer.
 *  - Checks **every** recognition alternative (not just the top one) through [WakeWordMatcher],
 *    which tolerates common Turkish mishearings of "Niko".
 *  - Restarts promptly after the normal "no match"/"timeout" ends of a listen cycle, and backs off
 *    only on real errors (recognizer busy, client, permission).
 *  - If offline recognition keeps failing (no on-device model installed), it stops forcing offline
 *    so detection still works via the network.
 *  - Debounces repeat detections with a short cooldown.
 *
 * Limitations (see docs/KNOWN_LIMITATIONS.md): continuous recognition costs battery, reliability
 * varies by OEM, and without an on-device model it needs a network connection. Off by default;
 * push-to-talk is always available.
 */
class WakeWordService : Service() {

    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observeJob: Job? = null

    private var recognizer: SpeechRecognizer? = null
    private var listening = false
    private var stopped = false

    /** Best-effort offline preference for the fallback recognizer; flips off after repeated fails. */
    private var preferOffline = true
    private var offlineFailures = 0
    private var usingOnDevice = false

    /** Debounce so one utterance cannot fire the wake action twice. */
    private var lastWakeAtMs = 0L

    override fun onBind(intent: Intent?) = null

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
            scheduleRestart(10_000L)
            return
        }
        val sr = recognizer ?: createRecognizer()
        if (sr == null) {
            scheduleRestart(5_000L)
            return
        }
        recognizer = sr
        listening = true
        runCatching { sr.startListening(buildIntent()) }.onFailure {
            listening = false
            scheduleRestart(2_000L)
        }
    }

    private fun createRecognizer(): SpeechRecognizer? = runCatching {
        val sr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(this)
        ) {
            usingOnDevice = true
            SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
        } else {
            usingOnDevice = false
            SpeechRecognizer.createSpeechRecognizer(this)
        }
        sr.setRecognitionListener(listener)
        sr
    }.getOrNull()

    private fun buildIntent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        // Ask for several hypotheses — the wake word is often not the single top guess.
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
        // Keep each listen cycle short so the loop cycles tightly (less deaf time between cycles).
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 900L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 900L)
        // The on-device recognizer is inherently offline; only hint the fallback recognizer.
        if (!usingOnDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, preferOffline)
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
            if (hasWake(results)) {
                onWakeDetected()
            } else {
                offlineFailures = 0
                scheduleRestart(200L)
            }
        }

        override fun onError(error: Int) {
            listening = false
            val delay = when (error) {
                // Normal in continuous listening — cycle again quickly.
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 150L
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 1_200L
                SpeechRecognizer.ERROR_CLIENT -> 1_000L
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> 30_000L
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> {
                    // No offline model? Stop forcing offline so recognition can use the network.
                    if (preferOffline && !usingOnDevice && ++offlineFailures >= 2) {
                        preferOffline = false
                    }
                    800L
                }
                else -> 500L
            }
            scheduleRestart(delay)
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    private fun hasWake(bundle: Bundle?): Boolean {
        if (System.currentTimeMillis() - lastWakeAtMs < COOLDOWN_MS) return false
        val hits = bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
        return WakeWordMatcher.matchesAny(hits)
    }

    private fun onWakeDetected() {
        if (stopped) return
        lastWakeAtMs = System.currentTimeMillis()
        stopRecognizer()
        WakeWordBus.signalWake()
        wakeScreenAndLaunch()
        // Safety net: if the assistant never takes over, resume listening.
        scheduleRestart(6_000L)
    }

    /**
     * Brings Niko to the front on a wake word.
     *
     * - **Unlocked, screen on (the common case):** open the app directly with [startActivity], and
     *   show NO heads-up banner. Android normally blocks a background app from launching an activity
     *   (so the user would just see a "Seni dinliyorum…" notification at the top); granting the
     *   "display over other apps" permission exempts Niko, so the app opens straight away. When that
     *   permission is missing we still post the full-screen-intent notification as a fallback, so the
     *   wake word always reaches Niko — that is the banner the permission removes.
     * - **Locked or screen off:** wake the screen with a brief wake lock and use the high-priority
     *   full-screen-intent notification (the alarm/call pattern) to show Niko over the lock screen.
     *   A secure keyguard (PIN/biometric) still needs authentication to fully unlock; Niko shows over
     *   the lock screen and is usable by voice without unlocking.
     */
    private fun wakeScreenAndLaunch() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
            putExtra(MainActivity.EXTRA_FROM_WAKE_WORD, true)
        }

        val keyguard = getSystemService(KEYGUARD_SERVICE) as? KeyguardManager
        val power = getSystemService(POWER_SERVICE) as? PowerManager
        val locked = keyguard?.isKeyguardLocked == true
        val screenOn = power?.isInteractive != false
        val canLaunchDirectly = runCatching { Settings.canDrawOverlays(this) }.getOrDefault(false)

        if (locked || !screenOn) {
            // Lock screen / screen off: light the screen and show over the keyguard.
            acquireScreenWake()
            postWakeNotification(intent)
            runCatching { startActivity(intent) }
        } else {
            // Unlocked and awake: open directly; only fall back to the banner if we can't (no overlay).
            runCatching { startActivity(intent) }
            if (!canLaunchDirectly) postWakeNotification(intent)
        }
    }

    /** High-priority full-screen-intent notification — the reliable way to surface an activity from
     *  a service when a direct launch is not permitted (locked, or no "display over other apps"). */
    private fun postWakeNotification(intent: Intent) {
        val pending = PendingIntent.getActivity(
            this,
            1,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(this, NikoApplication.WAKE_TRIGGER_CHANNEL)
            .setContentTitle("Niko")
            .setContentText("Seni dinliyorum…")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setFullScreenIntent(pending, true)
            .setAutoCancel(true)
            .setTimeoutAfter(10_000L)
            .build()
        runCatching {
            if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED ||
                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
            ) {
                androidx.core.app.NotificationManagerCompat.from(this).notify(WAKE_TRIGGER_NOTIF_ID, notification)
            }
        }
    }

    /** Briefly turns the screen on. FULL_WAKE_LOCK is deprecated but still the reliable way to
     *  light the screen from a service; released automatically after a few seconds. */
    private fun acquireScreenWake() {
        runCatching {
            val pm = getSystemService(POWER_SERVICE) as android.os.PowerManager
            @Suppress("DEPRECATION")
            val lock = pm.newWakeLock(
                android.os.PowerManager.FULL_WAKE_LOCK or
                    android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP or
                    android.os.PowerManager.ON_AFTER_RELEASE,
                "niko:wakeword",
            )
            @Suppress("DEPRECATION")
            lock.acquire(5_000L)
        }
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
        const val WAKE_TRIGGER_NOTIF_ID = 4202
        const val COOLDOWN_MS = 3_000L
    }
}
