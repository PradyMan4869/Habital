package com.habital.app.data.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class HabitReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val hour = inputData.getInt(ReminderScheduler.KEY_HOUR, DEFAULT_HOUR)
        val minute = inputData.getInt(ReminderScheduler.KEY_MINUTE, DEFAULT_MINUTE)
        val habitTitle = inputData.getString(ReminderScheduler.KEY_HABIT_TITLE)

        if (canPostNotifications(applicationContext)) {
            ensureChannel(applicationContext)
            val title = if (habitTitle.isNullOrBlank()) {
                "Daily watch check-in"
            } else {
                habitTitle
            }
            val body = if (habitTitle.isNullOrBlank()) {
                "Log today's habits before midnight to strike the boss."
            } else {
                "This habit is ready for today's check-in."
            }
            val launchIntent = applicationContext.packageManager
                .getLaunchIntentForPackage(applicationContext.packageName)
            val contentIntent = launchIntent?.let {
                PendingIntent.getActivity(
                    applicationContext,
                    0,
                    it,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            }

            val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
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

            val notificationId = if (habitTitle.isNullOrBlank()) {
                DIGEST_NOTIFICATION_ID
            } else {
                habitTitle.hashCode()
            }
            runCatching {
                NotificationManagerCompat.from(applicationContext).notify(notificationId, notification)
            }
        }

        if (habitTitle.isNullOrBlank()) {
            ReminderScheduler(applicationContext).scheduleDailyDigest(hour, minute)
        }
        return Result.success()
    }

    private fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Daily Expedition Reminders",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Inexact daily reminders to log today's habits."
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "habital_daily_reminders"
        const val DIGEST_NOTIFICATION_ID = 1001
        const val DEFAULT_HOUR = 20
        const val DEFAULT_MINUTE = 0
    }
}
