package com.habital.app.data.notifications

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

class ReminderScheduler(
    private val context: Context,
) {
    private val workManager: WorkManager
        get() = WorkManager.getInstance(context)

    fun scheduleDailyDigest(hour: Int, minute: Int) {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val delayMs = computeNextDelayMillis(safeHour, safeMinute)

        val data = Data.Builder()
            .putInt(KEY_HOUR, safeHour)
            .putInt(KEY_MINUTE, safeMinute)
            .build()

        val request = OneTimeWorkRequestBuilder<HabitReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(data)
            .addTag(TAG_DAILY_DIGEST)
            .build()

        workManager.enqueueUniqueWork(
            UNIQUE_DAILY_DIGEST_WORK,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun cancelDailyDigest() {
        workManager.cancelUniqueWork(UNIQUE_DAILY_DIGEST_WORK)
    }

    fun scheduleHabitReminder(habitId: String, habitTitle: String, hour: Int, minute: Int) {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val delayMs = computeNextDelayMillis(safeHour, safeMinute)

        val data = Data.Builder()
            .putInt(KEY_HOUR, safeHour)
            .putInt(KEY_MINUTE, safeMinute)
            .putString(KEY_HABIT_TITLE, habitTitle)
            .build()

        val request = OneTimeWorkRequestBuilder<HabitReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(data)
            .addTag("habit_reminder_$habitId")
            .build()

        workManager.enqueueUniqueWork(
            "habital_reminder_$habitId",
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun cancelHabitReminder(habitId: String) {
        workManager.cancelUniqueWork("habital_reminder_$habitId")
    }

    private fun computeNextDelayMillis(hour: Int, minute: Int): Long {
        val now = LocalDateTime.now()
        var target = now.toLocalDate().atTime(LocalTime.of(hour, minute))
        if (!target.isAfter(now)) {
            target = target.plusDays(1)
        }
        return Duration.between(now, target).toMillis().coerceAtLeast(1_000L)
    }

    companion object {
        const val UNIQUE_DAILY_DIGEST_WORK = "habital_daily_digest"
        const val TAG_DAILY_DIGEST = "daily_digest"
        const val KEY_HOUR = "hour"
        const val KEY_MINUTE = "minute"
        const val KEY_HABIT_TITLE = "habit_title"
    }
}
