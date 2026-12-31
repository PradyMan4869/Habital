package com.habital.app.data.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.habital.app.data.preferences.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = UserPreferences(appContext).preferences.first()
                if (prefs.notificationsEnabled) {
                    ReminderScheduler(appContext).scheduleDailyDigest(prefs.digestHour, prefs.digestMinute)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
