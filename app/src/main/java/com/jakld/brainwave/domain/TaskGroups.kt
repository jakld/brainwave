package com.jakld.brainwave.domain

import com.jakld.brainwave.data.db.TaskEntity
import java.time.LocalDate
import java.time.LocalTime

enum class TaskGroup { OVERDUE, TODAY, TOMORROW, UPCOMING, SOMEDAY }

enum class DueState { OVERDUE, TODAY, TOMORROW, LATER, NONE }

fun dueState(due: LocalDate?, today: LocalDate): DueState = when {
    due == null -> DueState.NONE
    due.isBefore(today) -> DueState.OVERDUE
    due == today -> DueState.TODAY
    due == today.plusDays(1) -> DueState.TOMORROW
    else -> DueState.LATER
}

data class GroupedTasks(
    val open: List<Pair<TaskGroup, List<TaskEntity>>>,
    val done: List<TaskEntity>,
) {
    val isEmpty get() = open.isEmpty() && done.isEmpty()
}

/**
 * Open tasks in date buckets (soonest first, then by time and age) and resolved tasks newest first.
 * Empty buckets are left out.
 */
fun groupTasks(tasks: List<TaskEntity>, today: LocalDate): GroupedTasks {
    val (done, open) = tasks.partition { it.resolved }
    val order = compareBy<TaskEntity>({ it.dueDate ?: LocalDate.MAX }, { it.dueTime ?: LocalTime.MAX }, { it.createdAt })
    val byGroup = open.sortedWith(order).groupBy {
        when (dueState(it.dueDate, today)) {
            DueState.OVERDUE -> TaskGroup.OVERDUE
            DueState.TODAY -> TaskGroup.TODAY
            DueState.TOMORROW -> TaskGroup.TOMORROW
            DueState.LATER -> TaskGroup.UPCOMING
            DueState.NONE -> TaskGroup.SOMEDAY
        }
    }
    return GroupedTasks(
        open = TaskGroup.entries.mapNotNull { g -> byGroup[g]?.let { g to it } },
        done = done.sortedByDescending { it.completedAt ?: it.updatedAt },
    )
}
