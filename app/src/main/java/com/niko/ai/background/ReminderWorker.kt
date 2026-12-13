package com.niko.ai.background

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.niko.ai.MainActivity
import com.niko.ai.NikoApplication
import com.niko.ai.R
import com.niko.ai.domain.model.RepeatMode
import java.util.concurrent.TimeUnit

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val id = inputData.getLong(KEY_ID, -1L)
        val title = inputData.getString(KEY_TITLE) ?: "Hatırlatıcı"
        val note = inputData.getString(KEY_NOTE) ?: ""

        notify(id, title, note)

        // Update persistence + reschedule repeating reminders.
        val container = (applicationContext as? NikoApplication)?.container
        if (container != null && id > 0) {
            val reminder = container.reminderRepository.get(id)
            if (reminder != null) {
                when (reminder.repeat) {
                    RepeatMode.ONCE -> container.reminderRepository.setCompleted(id, true)
                    RepeatMode.DAILY -> {
                        val next = reminder.copy(
                            triggerAtMillis = reminder.triggerAtMillis + TimeUnit.DAYS.toMillis(1),
                        )
                        container.reminderRepository.update(next)
                        container.reminderScheduler.schedule(next)
                    }
                    RepeatMode.WEEKLY -> {
                        val next = reminder.copy(
                            triggerAtMillis = reminder.triggerAtMillis + TimeUnit.DAYS.toMillis(7),
                        )
                        container.reminderRepository.update(next)
                        container.reminderScheduler.schedule(next)
                    }
                }
            }
        }
        return Result.success()
    }

    private fun notify(id: Long, title: String, note: String) {
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            applicationContext,
            id.toInt(),
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(applicationContext, NikoApplication.REMINDER_CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(note.ifBlank { "Niko hatırlatıyor" })
            .setStyle(NotificationCompat.BigTextStyle().bigText(note.ifBlank { "Niko hatırlatıyor" }))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        runCatching { nm.notify(id.toInt().coerceAtLeast(1), notification) }
    }

    companion object {
        const val KEY_ID = "reminder_id"
        const val KEY_TITLE = "reminder_title"
        const val KEY_NOTE = "reminder_note"
    }
}
