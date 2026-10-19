package com.jakld.brainwave.domain

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RecurrenceTest {
    private fun d(s: String) = LocalDate.parse(s)

    @Test
    fun noneHasNoNext() = assertNull(Recurrences.next(d("2026-03-10"), Recurrence.NONE, d("2026-03-10")))

    @Test
    fun dailyOnTime() = assertEquals(d("2026-03-11"), Recurrences.next(d("2026-03-10"), Recurrence.DAILY, d("2026-03-10")))

    @Test
    fun dailyResolvedEarly() = assertEquals(d("2026-03-11"), Recurrences.next(d("2026-03-10"), Recurrence.DAILY, d("2026-03-08")))

    @Test
    fun overdueDailySkipsToTomorrow() {
        // JustNotes scheduled the 8th here: a new occurrence that was already overdue.
        assertEquals(d("2026-03-11"), Recurrences.next(d("2026-03-07"), Recurrence.DAILY, d("2026-03-10")))
    }

    @Test
    fun overdueWeeklyKeepsWeekday() {
        // Due Monday the 2nd, resolved Wednesday the 11th: next Monday, the 16th.
        assertEquals(d("2026-03-16"), Recurrences.next(d("2026-03-02"), Recurrence.WEEKLY, d("2026-03-11")))
    }

    @Test
    fun monthlyKeepsTheThirtyFirst() {
        val anchor = 31
        val feb = Recurrences.next(d("2026-01-31"), Recurrence.MONTHLY, d("2026-01-31"), anchor)!!
        assertEquals(d("2026-02-28"), feb)
        val mar = Recurrences.next(feb, Recurrence.MONTHLY, feb, anchor)!!
        assertEquals(d("2026-03-31"), mar)
        assertEquals(d("2026-04-30"), Recurrences.next(mar, Recurrence.MONTHLY, mar, anchor))
    }

    @Test
    fun monthlyLeapYear() = assertEquals(d("2028-02-29"), Recurrences.next(d("2028-01-31"), Recurrence.MONTHLY, d("2028-01-31"), 31))
}
