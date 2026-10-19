package com.jakld.brainwave.domain

import java.time.LocalDate

enum class Recurrence { NONE, DAILY, WEEKLY, MONTHLY }

object Recurrences {
    /**
     * The due date of the occurrence after [due], strictly after [today]: resolving an overdue
     * daily task on Wednesday schedules Thursday, not another day in the past (JustNotes did that).
     * Monthly steps keep [anchorDay], so a task on the 31st is due on the 30th in April and the 31st again in May.
     */
    fun next(due: LocalDate, rule: Recurrence, today: LocalDate, anchorDay: Int? = null): LocalDate? {
        if (rule == Recurrence.NONE) return null
        var d = step(due, rule, anchorDay ?: due.dayOfMonth)
        while (!d.isAfter(today)) d = step(d, rule, anchorDay ?: due.dayOfMonth)
        return d
    }

    private fun step(d: LocalDate, rule: Recurrence, anchorDay: Int): LocalDate = when (rule) {
        Recurrence.NONE -> d
        Recurrence.DAILY -> d.plusDays(1)
        Recurrence.WEEKLY -> d.plusWeeks(1)
        Recurrence.MONTHLY -> {
            val m = d.plusMonths(1)
            m.withDayOfMonth(minOf(anchorDay, m.lengthOfMonth()))
        }
    }
}
