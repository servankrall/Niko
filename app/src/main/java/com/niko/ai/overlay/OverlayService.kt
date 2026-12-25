package com.niko.ai.overlay

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.niko.ai.MainActivity
import com.niko.ai.NikoApplication
import com.niko.ai.R
import com.niko.ai.voice.WakeWordBus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * A floating, draggable Niko bubble that stays at the bottom-right corner over other apps.
 *
 * Real implementation (no illusion): a [WindowManager] overlay view of type
 * `TYPE_APPLICATION_OVERLAY`. It needs the "display over other apps" permission
 * ([android.provider.Settings.canDrawOverlays]); the service refuses to run without it. Tapping
 * the bubble opens Niko and starts listening (same signal as the wake word). While Niko is
 * listening/speaking, the bubble is highlighted so you can see it is active.
 *
 * It is a foreground service with a minimal, honest notification (required for a persistent
 * overlay on modern Android). Off by default; opt-in from Settings.
 */
class OverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var bubble: View? = null
    private var label: TextView? = null
    private lateinit var params: WindowManager.LayoutParams

    private val scope = CoroutineScope(Dispatchers.Main.immediate)
    private var observeJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!startForegroundSafely()) {
            stopSelf()
            return
        }
        val canOverlay = runCatching {
            android.provider.Settings.canDrawOverlays(this)
        }.getOrDefault(false)
        if (!canOverlay || !addBubble()) {
            stopSelf()
            return
        }
        observeJob = scope.launch {
            WakeWordBus.assistantActive.collect { active -> setActive(active) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        observeJob?.cancel()
        removeBubble()
        super.onDestroy()
    }

    // --- Bubble ---

    private fun addBubble(): Boolean = runCatching {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        windowManager = wm
        val density = resources.displayMetrics.density
        val sizePx = (56 * density).toInt()
        val marginPx = (12 * density).toInt()

        val text = TextView(this).apply {
            text = "Niko"
            setTextColor(Color.WHITE)
            textSize = 13f
            gravity = Gravity.CENTER
        }
        label = text
        val view = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(IDLE_COLOR)
            }
            elevation = 8 * density
            addView(
                text,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                ),
            )
        }
        bubble = view

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            x = marginPx
            y = marginPx * 8
        }
        view.setOnTouchListener(DragTapListener())
        wm.addView(view, params)
        true
    }.getOrDefault(false)

    private fun removeBubble() {
        val view = bubble ?: return
        runCatching { windowManager?.removeView(view) }
        bubble = null
        label = null
    }

    private fun setActive(active: Boolean) {
        val view = bubble ?: return
        (view.background as? GradientDrawable)?.setColor(if (active) ACTIVE_COLOR else IDLE_COLOR)
        label?.text = if (active) "…" else "Niko"
    }

    /** Opens Niko and signals a listen, exactly like the wake word — tap-to-talk. */
    private fun openNiko() {
        WakeWordBus.signalWake()
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
            putExtra(MainActivity.EXTRA_FROM_WAKE_WORD, true)
        }
        runCatching { startActivity(intent) }
    }

    /** Lets the user drag the bubble anywhere; a tap (negligible movement) opens Niko. */
    private inner class DragTapListener : View.OnTouchListener {
        private var initialX = 0
        private var initialY = 0
        private var touchX = 0f
        private var touchY = 0f
        private var downAt = 0L
        private val slop = ViewConfiguration.get(this@OverlayService).scaledTouchSlop

        override fun onTouch(v: View, event: MotionEvent): Boolean {
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    downAt = System.currentTimeMillis()
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    // gravity END/BOTTOM: increasing x/y moves the view left/up, so subtract the drag.
                    val newX = (initialX - (event.rawX - touchX)).toInt().coerceAtLeast(0)
                    val newY = (initialY - (event.rawY - touchY)).toInt().coerceAtLeast(0)
                    params.x = newX
                    params.y = newY
                    runCatching { windowManager?.updateViewLayout(v, params) }
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    val moved = Math.hypot(
                        (event.rawX - touchX).toDouble(),
                        (event.rawY - touchY).toDouble(),
                    )
                    val quick = System.currentTimeMillis() - downAt < 300L
                    if (moved < slop && quick) {
                        v.performClick()
                        openNiko()
                    }
                    return true
                }
            }
            return false
        }
    }

    // --- Foreground service ---

    private fun startForegroundSafely(): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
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
        return NotificationCompat.Builder(this, NikoApplication.OVERLAY_CHANNEL)
            .setContentTitle("Niko ekranda")
            .setContentText("Yüzen Niko balonu açık.")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setOngoing(true)
            .setContentIntent(tap)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    private companion object {
        const val NOTIF_ID = 4301
        val IDLE_COLOR = Color.parseColor("#7C4DFF")
        val ACTIVE_COLOR = Color.parseColor("#B388FF")
    }
}
