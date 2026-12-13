package com.niko.ai.background

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.niko.ai.domain.model.Reminder
import java.util.concurrent.TimeUnit

/**
 * Schedules reminder notifications with WorkManager (Part 10). WorkManager persists across
 * reboots, so reminders survive restarts; repeating reminders re-schedule themselves when fired.
 */
class ReminderScheduler(context: Context) {

    private val workManager = WorkManager.getInstance(context.applicationContext)

    fun schedule(reminder: Reminder) {
        if (!reminder.enabled || reminder.completed) {
            cancel(reminder.id)
            return
        }
        val delay = (reminder.triggerAtMillis - System.currentTimeMillis()).coerceAtLeast(0)
        val data = Data.Builder()
            .putLong(ReminderWorker.KEY_ID, reminder.id)
            .putString(ReminderWorker.KEY_TITLE, reminder.title)
            .putString(ReminderWorker.KEY_NOTE, reminder.note)
            .build()
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(data)
            .addTag(TAG)
            .build()
        workManager.enqueueUniqueWork(workName(reminder.id), ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel(reminderId: Long) {
        workManager.cancelUniqueWork(workName(reminderId))
    }

    companion object {
        const val TAG = "niko_reminder"
        fun workName(id: Long) = "niko_reminder_$id"
    }
}
