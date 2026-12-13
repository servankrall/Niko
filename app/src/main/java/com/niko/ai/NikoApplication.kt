package com.niko.ai

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.niko.ai.di.AppContainer
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class NikoApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createReminderChannel()
        container.tts.init()
        // Prepare the PDF text-extraction library (used by file analysis).
        runCatching { PDFBoxResourceLoader.init(this) }
    }

    private fun createReminderChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                REMINDER_CHANNEL,
                "Hatırlatıcılar",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Niko hatırlatıcı bildirimleri"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    companion object {
        const val REMINDER_CHANNEL = "niko_reminders"
    }
}
