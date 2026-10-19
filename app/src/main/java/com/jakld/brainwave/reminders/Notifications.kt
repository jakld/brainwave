package com.jakld.brainwave.reminders

import android.Manifest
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
import androidx.core.net.toUri
import com.jakld.brainwave.MainActivity
import com.jakld.brainwave.R
import com.jakld.brainwave.data.db.TaskEntity
import com.jakld.brainwave.domain.Clock
import com.jakld.brainwave.domain.DueState
import com.jakld.brainwave.domain.dueState

object Notifications {
    const val CHANNEL_TASKS = "task_reminders"

    fun ensureChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_TASKS, context.getString(R.string.channel_tasks), NotificationManager.IMPORTANCE_HIGH)
            .apply { description = context.getString(R.string.channel_tasks_description) }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun permitted(context: Context): Boolean =
        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun notificationId(taskId: String) = taskId.hashCode()

    /** Deep link that opens the task in the app. */
    fun taskUri(taskId: String) = "brainwave://task/$taskId".toUri()

    fun showTaskReminder(context: Context, task: TaskEntity, clock: Clock) {
        if (!permitted(context)) return
        val title = when (dueState(task.dueDate, clock.today())) {
            DueState.OVERDUE -> context.getString(R.string.notif_overdue, task.title)
            DueState.TODAY -> context.getString(R.string.notif_due_today, task.title)
            DueState.TOMORROW -> context.getString(R.string.notif_due_tomorrow, task.title)
            else -> task.title
        }
        val body = task.details.ifBlank { context.getString(R.string.notif_body_default) }
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(Intent.ACTION_VIEW, taskUri(task.id), context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL_TASKS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(R.drawable.ic_check, context.getString(R.string.notif_action_done), actionIntent(context, task.id, TaskActionReceiver.ACTION_DONE))
            .addAction(R.drawable.ic_snooze, context.getString(R.string.notif_action_later), actionIntent(context, task.id, TaskActionReceiver.ACTION_SNOOZE))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(notificationId(task.id), n)
        } catch (_: SecurityException) {
            // Permission revoked between the check and the call.
        }
    }

    fun cancel(context: Context, taskId: String) = NotificationManagerCompat.from(context).cancel(notificationId(taskId))

    private fun actionIntent(context: Context, taskId: String, action: String): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, TaskActionReceiver::class.java).setAction(action).setData("brainwave://action/$taskId".toUri())
            .putExtra(ReminderReceiver.EXTRA_TASK_ID, taskId),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
