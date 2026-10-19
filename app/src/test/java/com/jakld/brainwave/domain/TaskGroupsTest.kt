package com.jakld.brainwave.domain

import com.jakld.brainwave.data.db.TaskEntity
import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class TaskGroupsTest {
    private val today = LocalDate.parse("2026-03-10")
    private val t0 = Instant.parse("2026-01-01T00:00:00Z")

    private fun task(id: String, due: String?, resolved: Boolean = false, completed: Long = 0) = TaskEntity(
        id = id, title = id, details = "", dueDate = due?.let(LocalDate::parse), resolved = resolved,
        completedAt = if (resolved) t0.plusSeconds(completed) else null, createdAt = t0, updatedAt = t0,
    )

    @Test
    fun groupsAndOrders() {
        val g = groupTasks(
            listOf(
                task("later", "2026-03-20"), task("none", null), task("today", "2026-03-10"),
                task("old", "2026-03-01"), task("older", "2026-02-01"), task("tomorrow", "2026-03-11"),
                task("done1", "2026-03-01", resolved = true, completed = 1), task("done2", null, resolved = true, completed = 2),
            ),
            today,
        )
        assertEquals(
            listOf(
                TaskGroup.OVERDUE to listOf("older", "old"),
                TaskGroup.TODAY to listOf("today"),
                TaskGroup.TOMORROW to listOf("tomorrow"),
                TaskGroup.UPCOMING to listOf("later"),
                TaskGroup.SOMEDAY to listOf("none"),
            ),
            g.open.map { (k, v) -> k to v.map { it.id } },
        )
        assertEquals(listOf("done2", "done1"), g.done.map { it.id })
    }
}
