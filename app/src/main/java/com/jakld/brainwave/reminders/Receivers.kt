package com.jakld.brainwave.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jakld.brainwave.BrainwaveApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Duration

/** Runs [block] off the main thread while keeping the broadcast alive. */
private fun BroadcastReceiver.async(block: suspend () -> Unit) {
    val pending = goAsync()
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        try {
            block()
        } finally {
            pending.finish()
        }
    }
}

/** An alarm went off: show the reminder if the task is still open. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
        val id = intent.getStringExtra(EXTRA_TASK_ID) ?: return
        val graph = (context.applicationContext as BrainwaveApp).graph
        async {
            val task = graph.tasks.get(id) ?: return@async
            if (task.resolved || task.deletedAt != null) return@async
            Notifications.showTaskReminder(context, task, graph.clock)
        }
    }

    companion object {
        const val ACTION_FIRE = "com.jakld.brainwave.REMINDER"
        const val EXTRA_TASK_ID = "taskId"
        const val EXTRA_KIND = "kind"
    }
}

/** "Done" and "Later" on a reminder notification. */
class TaskActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(ReminderReceiver.EXTRA_TASK_ID) ?: return
        val graph = (context.applicationContext as BrainwaveApp).graph
        Notifications.cancel(context, id)
        async {
            when (intent.action) {
                ACTION_DONE -> graph.tasks.resolve(id)
                ACTION_SNOOZE -> graph.tasks.snooze(id, Duration.ofHours(1))
            }
        }
    }

    companion object {
        const val ACTION_DONE = "com.jakld.brainwave.TASK_DONE"
        const val ACTION_SNOOZE = "com.jakld.brainwave.TASK_SNOOZE"
    }
}

/** Alarms are lost on reboot and go stale on clock or time zone changes: plan them all again. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
            -> RescheduleWorker.enqueue(context)
        }
    }
}
