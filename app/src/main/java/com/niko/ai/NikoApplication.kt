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
        createNotificationChannels()
        container.tts.init()
        // Prepare the PDF text-extraction library (used by file analysis).
        runCatching { PDFBoxResourceLoader.init(this) }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                REMINDER_CHANNEL,
                "Hatırlatıcılar",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply { description = "Niko hatırlatıcı bildirimleri" },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                WAKE_WORD_CHANNEL,
                "Uyandırma sözcüğü",
                NotificationManager.IMPORTANCE_LOW,
            ).apply { description = "\"Hey Niko\" dinleme hizmeti çalışırken gösterilir" },
        )
    }

    companion object {
        const val REMINDER_CHANNEL = "niko_reminders"
        const val WAKE_WORD_CHANNEL = "niko_wakeword"
    }
}
