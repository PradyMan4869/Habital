package com.habital.app.data.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val scheduler = ReminderScheduler(context.applicationContext)
        val hour = intent.getIntExtra(ReminderScheduler.KEY_HOUR, HabitReminderWorker.DEFAULT_HOUR)
        val minute = intent.getIntExtra(ReminderScheduler.KEY_MINUTE, HabitReminderWorker.DEFAULT_MINUTE)
        val habitTitle = intent.getStringExtra(ReminderScheduler.KEY_HABIT_TITLE)

        if (habitTitle.isNullOrBlank()) {
            scheduler.postNotification(
                title = "Daily watch check-in",
                body = "Log today's habits before midnight to strike the boss.",
                notificationId = HabitReminderWorker.DIGEST_NOTIFICATION_ID,
            )
            scheduler.scheduleDailyDigest(hour, minute)
        } else {
            scheduler.postNotification(
                title = habitTitle,
                body = "This habit is ready for today's check-in.",
                notificationId = habitTitle.hashCode(),
            )
        }
    }
}
