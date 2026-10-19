package com.jakld.brainwave.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import com.jakld.brainwave.data.db.TaskEntity
import com.jakld.brainwave.domain.Clock
import com.jakld.brainwave.domain.ReminderDefaults
import com.jakld.brainwave.domain.ReminderKind
import com.jakld.brainwave.domain.ReminderPlanner

/**
 * Turns the planner's reminders into alarms. Every task owns [ReminderPlanner.MAX_SLOTS] alarm slots,
 * told apart by the intent's data URI, so rescheduling a task cancels all of its slots first.
 */
class ReminderScheduler(private val context: Context, private val clock: Clock) {
    private val alarms = context.getSystemService<AlarmManager>()!!

    fun canScheduleExact(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()

    fun schedule(task: TaskEntity, defaults: ReminderDefaults) {
        cancel(task.id)
        val planned = ReminderPlanner.plan(task, defaults, clock.now(), clock.zone())
        planned.forEachIndexed { slot, r ->
            val pi = pendingIntent(task.id, slot, r.kind, PendingIntent.FLAG_UPDATE_CURRENT) ?: return@forEachIndexed
            val at = r.at.toEpochMilli()
            if (canScheduleExact()) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        }
    }

    fun cancel(taskId: String) {
        for (slot in 0 until ReminderPlanner.MAX_SLOTS) {
            pendingIntent(taskId, slot, null, PendingIntent.FLAG_NO_CREATE)?.let {
                alarms.cancel(it)
                it.cancel()
            }
        }
    }

    private fun pendingIntent(taskId: String, slot: Int, kind: ReminderKind?, flags: Int): PendingIntent? {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(ReminderReceiver.ACTION_FIRE)
            .setData("brainwave://reminder/$taskId/$slot".toUri())
            .putExtra(ReminderReceiver.EXTRA_TASK_ID, taskId)
        kind?.let { intent.putExtra(ReminderReceiver.EXTRA_KIND, it.name) }
        return PendingIntent.getBroadcast(context, 0, intent, flags or PendingIntent.FLAG_IMMUTABLE)
    }
}
