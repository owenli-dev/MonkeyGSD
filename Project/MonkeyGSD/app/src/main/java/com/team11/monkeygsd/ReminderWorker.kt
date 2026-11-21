package com.team11.monkeygsd

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Worker
import androidx.work.WorkerParameters

/**
 * Posts the "task due soon" notification for one task. It is meant to be
 * scheduled for the task's `reminderDeltaMinutes` before the deadline (see [reminderTimeFor]).
 * Everything it shows comes from its input data, so it needs no database access.
 */
class ReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val taskId = inputData.getInt(KEY_TASK_ID, -1)
        val description = inputData.getString(KEY_DESCRIPTION)
        val dueDate = inputData.getLong(KEY_DUE_DATE, -1L)

        if (taskId == -1 || description == null || dueDate == -1L)
            return Result.failure()

        // Backstop against a backlog of stale reminders: if WorkManager ran this late
        // (e.g. the device was off) and the deadline has already passed, stay silent.
        if (dueDate <= System.currentTimeMillis()) return Result.success()

        // POST_NOTIFICATIONS is a runtime permission only on Android 13 (API 33,
        // TIRAMISU) and above; older versions need no permission to post notifications,
        // so the check is skipped there. Denied permission is not an error: the app
        // just works without reminders.
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            && (
                ContextCompat.checkSelfPermission(
                    applicationContext, Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            )
        )
            return Result.success()

        val manager = NotificationManagerCompat.from(applicationContext)

        // Creating a channel that already exists is a no-op, so this is safe on every run.
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_HIGH)
                .setName("Task reminders")
                .build()
        )

        // Tapping the notification brings the app to the front.
        val openApp = PendingIntent.getActivity(
            applicationContext,
            taskId,
            Intent(applicationContext, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Task due soon: $description")
            .setContentText("Due ${formatDate(dueDate)}")
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()

        // The task id doubles as the notification id,
        // so one task never shows two reminders.
        manager.notify(taskId, notification)
        return Result.success()
    }

    companion object {
        const val KEY_TASK_ID = "taskId"
        const val KEY_DESCRIPTION = "description"
        const val KEY_DUE_DATE = "dueDate"
        const val CHANNEL_ID = "task_reminders"
    }
}
