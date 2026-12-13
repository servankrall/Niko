package com.niko.ai.background

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.niko.ai.NikoApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Re-arms active reminders after a device reboot (Part 10: handle reboot). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != "android.intent.action.QUICKBOOT_POWERON"
        ) {
            return
        }
        val container = (context.applicationContext as? NikoApplication)?.container ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                container.reminderRepository.active().forEach { container.reminderScheduler.schedule(it) }
            } finally {
                pending.finish()
            }
        }
    }
}
