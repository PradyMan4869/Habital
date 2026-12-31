package com.habital.app.data.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.WorkManager
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Schedules inexact Doze-safe local reminders using AlarmManager.setAndAllowWhileIdle.
 * Survives app swipe/kill and reboot (via BootReceiver) without SCHEDULE_EXACT_ALARM.
 */
class ReminderScheduler(
    private val context: Context,
) {
    private val alarmManager: AlarmManager
        get() = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun scheduleDailyDigest(hour: Int, minute: Int) {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val triggerAtMs = computeNextTriggerEpochMillis(safeHour, safeMinute)

        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(KEY_HOUR, safeHour)
            putExtra(KEY_MINUTE, safeMinute)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            DAILY_DIGEST_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        scheduleInexactAlarm(triggerAtMs, pendingIntent)
    }

    fun cancelDailyDigest() {
        val intent = Intent(context, ReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            DAILY_DIGEST_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.cancel(pendingIntent)
        runCatching { WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_DAILY_DIGEST_WORK) }
    }

    fun scheduleHabitReminder(habitId: String, habitTitle: String, hour: Int, minute: Int) {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val triggerAtMs = computeNextTriggerEpochMillis(safeHour, safeMinute)

        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(KEY_HOUR, safeHour)
            putExtra(KEY_MINUTE, safeMinute)
            putExtra(KEY_HABIT_TITLE, habitTitle)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            habitId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        scheduleInexactAlarm(triggerAtMs, pendingIntent)
    }

    fun cancelHabitReminder(habitId: String) {
        val intent = Intent(context, ReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            habitId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.cancel(pendingIntent)
        runCatching { WorkManager.getInstance(context).cancelUniqueWork("habital_reminder_$habitId") }
    }

    fun sendTestNotificationNow(): Boolean {
        if (!canPostNotifications()) return false
        postNotification(
            title = "Habital test reminder",
            body = "Local reminders are ready. No internet required.",
            notificationId = TEST_NOTIFICATION_ID,
        )
        return true
    }

    fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun postNotification(title: String, body: String, notificationId: Int) {
        if (!canPostNotifications()) return
        ensureChannel()

        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val contentIntent = launchIntent?.let {
            PendingIntent.getActivity(
                context,
                0,
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        val notification = NotificationCompat.Builder(context, HabitReminderWorker.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .apply {
                if (contentIntent != null) {
                    setContentIntent(contentIntent)
                }
            }
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    private fun scheduleInexactAlarm(triggerAtMs: Long, pendingIntent: PendingIntent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(HabitReminderWorker.CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            HabitReminderWorker.CHANNEL_ID,
            "Daily Expedition Reminders",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Inexact daily reminders to log today's habits."
        }
        manager.createNotificationChannel(channel)
    }

    private fun computeNextTriggerEpochMillis(hour: Int, minute: Int): Long {
        val now = LocalDateTime.now()
        var target = now.toLocalDate().atTime(LocalTime.of(hour, minute))
        if (!target.isAfter(now)) {
            target = target.plusDays(1)
        }
        return target.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    companion object {
        const val UNIQUE_DAILY_DIGEST_WORK = "habital_daily_digest"
        const val TAG_DAILY_DIGEST = "daily_digest"
        const val KEY_HOUR = "hour"
        const val KEY_MINUTE = "minute"
        const val KEY_HABIT_TITLE = "habit_title"
        const val DAILY_DIGEST_REQUEST_CODE = 1001
        const val TEST_NOTIFICATION_ID = 1099
    }
}
