package com.jakld.brainwave.domain

import com.jakld.brainwave.data.db.TaskEntity
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReminderPlannerTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val created = Instant.parse("2026-01-01T00:00:00Z")

    private fun task(
        due: LocalDate? = LocalDate.parse("2026-03-10"),
        time: LocalTime? = null,
        reminderTime: LocalTime? = null,
        dayBefore: Boolean = false,
        enabled: Boolean = true,
        resolved: Boolean = false,
    ) = TaskEntity(
        id = "t", title = "T", details = "", dueDate = due, dueTime = time,
        reminderEnabled = enabled, reminderTime = reminderTime, remindDayBefore = dayBefore,
        resolved = resolved, createdAt = created, updatedAt = created,
    )

    private fun at(s: String) = LocalDateTime.parse(s).atZone(zone).toInstant()
    private val early = at("2026-03-01T00:00")

    private fun plan(t: TaskEntity, defaults: ReminderDefaults = ReminderDefaults(), now: Instant = early) =
        ReminderPlanner.plan(t, defaults, now, zone).map { it.at }

    @Test
    fun defaultTimeOnDueDay() = assertEquals(listOf(at("2026-03-10T09:00")), plan(task()))

    @Test
    fun dueTimeWinsOverDefault() = assertEquals(listOf(at("2026-03-10T14:30")), plan(task(time = LocalTime.of(14, 30))))

    @Test
    fun ownReminderTimeWins() = assertEquals(listOf(at("2026-03-10T07:15")), plan(task(time = LocalTime.of(14, 30), reminderTime = LocalTime.of(7, 15))))

    @Test
    fun dayBefore() = assertEquals(listOf(at("2026-03-09T09:00"), at("2026-03-10T09:00")), plan(task(dayBefore = true)))

    @Test
    fun followUpsUntilElevenPm() {
        val times = plan(task(reminderTime = LocalTime.of(13, 0)), ReminderDefaults(followUpHours = 2))
        assertEquals(listOf(13, 15, 17, 19, 21, 23), times.map { it.atZone(zone).hour })
    }

    @Test
    fun followUpsStopAtMidnight() {
        val times = plan(task(reminderTime = LocalTime.of(22, 0)), ReminderDefaults(followUpHours = 4, followUpUntil = LocalTime.of(23, 59)))
        assertEquals(listOf(at("2026-03-10T22:00")), times)
    }

    @Test
    fun onlyFuture() = assertEquals(listOf(at("2026-03-10T09:00")), plan(task(dayBefore = true), now = at("2026-03-09T12:00")))

    @Test
    fun noneForResolvedDisabledOrUndated() {
        assertTrue(plan(task(resolved = true)).isEmpty())
        assertTrue(plan(task(enabled = false)).isEmpty())
        assertTrue(plan(task(due = null)).isEmpty())
    }

    @Test
    fun snoozeCountsEvenWithoutDate() {
        val t = task(due = null).copy(snoozedUntil = at("2026-03-02T10:00"))
        assertEquals(listOf(at("2026-03-02T10:00")), plan(t))
    }

    @Test
    fun cappedAtSlots() {
        val times = plan(task(reminderTime = LocalTime.of(0, 0), dayBefore = true), ReminderDefaults(followUpHours = 1))
        assertEquals(ReminderPlanner.MAX_SLOTS, times.size)
    }
}
