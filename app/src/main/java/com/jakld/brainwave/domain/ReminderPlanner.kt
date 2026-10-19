package com.jakld.brainwave.domain

import com.jakld.brainwave.data.db.TaskEntity
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** The reminder defaults from the settings that the planner needs. */
data class ReminderDefaults(
    /** Used when a task has neither its own reminder time nor a due time. */
    val time: LocalTime = LocalTime.of(9, 0),
    /** Follow-up reminders every N hours after the first one on the due day, until [followUpUntil]. 0 = off. */
    val followUpHours: Int = 0,
    val followUpUntil: LocalTime = LocalTime.of(23, 0),
)

enum class ReminderKind { DAY_BEFORE, DUE, FOLLOW_UP, SNOOZE }

data class PlannedReminder(val at: Instant, val kind: ReminderKind)

object ReminderPlanner {
    /** Upper bound of alarms per task; the scheduler reserves this many slots. */
    const val MAX_SLOTS = 12

    /** The reminder time a task actually uses. */
    fun effectiveTime(task: TaskEntity, defaults: ReminderDefaults): LocalTime = task.reminderTime ?: task.dueTime ?: defaults.time

    /** Every future reminder of [task], soonest first. Resolved, deleted and undated tasks get none (a snooze still counts while open). */
    fun plan(task: TaskEntity, defaults: ReminderDefaults, now: Instant, zone: ZoneId): List<PlannedReminder> {
        if (task.resolved || task.deletedAt != null) return emptyList()
        val out = mutableListOf<PlannedReminder>()
        val due = task.dueDate
        if (due != null && task.reminderEnabled) {
            val time = effectiveTime(task, defaults)
            if (task.remindDayBefore) out += PlannedReminder(due.minusDays(1).atTime(time).atZone(zone).toInstant(), ReminderKind.DAY_BEFORE)
            out += PlannedReminder(due.atTime(time).atZone(zone).toInstant(), ReminderKind.DUE)
            if (defaults.followUpHours > 0) {
                var t = time.plusHours(defaults.followUpHours.toLong())
                var last = time
                // Stop at the cut-off, and when the hours wrap past midnight.
                while (t.isAfter(last) && !t.isAfter(defaults.followUpUntil)) {
                    out += PlannedReminder(due.atTime(t).atZone(zone).toInstant(), ReminderKind.FOLLOW_UP)
                    last = t
                    t = t.plusHours(defaults.followUpHours.toLong())
                }
            }
        }
        task.snoozedUntil?.let { out += PlannedReminder(it, ReminderKind.SNOOZE) }
        return out
            .filter { it.at.isAfter(now) }
            .distinctBy { it.at }
            .sortedBy { it.at }
            .take(MAX_SLOTS)
    }
}
