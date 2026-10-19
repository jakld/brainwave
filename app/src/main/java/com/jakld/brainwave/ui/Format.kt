package com.jakld.brainwave.ui

import android.content.Context
import android.text.format.DateFormat
import android.text.format.DateUtils
import com.jakld.brainwave.R
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Locale-aware date and time strings. */
object Format {
    /**
     * "Just now", "3 min. ago", "Yesterday", "12 Mar" — for list cards.
     * [midSentence] lower-cases "Just now" and German phrases ("bearbeitet vor 3 Min."), never English month names.
     */
    fun relative(context: Context, instant: Instant, now: Instant = Instant.now(), midSentence: Boolean = false): String {
        val text = if (now.toEpochMilli() - instant.toEpochMilli() < DateUtils.MINUTE_IN_MILLIS) {
            context.getString(R.string.just_now)
        } else {
            DateUtils.getRelativeTimeSpanString(instant.toEpochMilli(), now.toEpochMilli(), DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE).toString()
        }
        val lower = midSentence && (Locale.getDefault().language == "de" || text == context.getString(R.string.just_now))
        return if (lower) text.replaceFirstChar { it.lowercaseChar() } else text.replaceFirstChar { it.uppercaseChar() }
    }

    /** "Mon, 12 Mar" (year added when it isn't the current one). */
    fun date(d: LocalDate, today: LocalDate = LocalDate.now(), locale: Locale = Locale.getDefault()): String {
        val pattern = DateFormat.getBestDateTimePattern(locale, if (d.year == today.year) "EEEMMMd" else "EEEMMMdyyyy")
        return DateTimeFormatter.ofPattern(pattern, locale).format(d)
    }

    fun longDate(d: LocalDate, locale: Locale = Locale.getDefault()): String =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale).format(d)

    fun time(context: Context, t: LocalTime): String {
        val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
        return DateTimeFormatter.ofPattern(pattern, Locale.getDefault()).format(t)
    }

    fun dateTime(instant: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(Locale.getDefault()).format(instant.atZone(zone))

    /** "Today", "Tomorrow", "Overdue · 3 days", or a date. */
    fun due(context: Context, d: LocalDate, today: LocalDate): String {
        val days = ChronoUnit.DAYS.between(today, d)
        return when {
            days == 0L -> context.getString(R.string.due_today)
            days == 1L -> context.getString(R.string.due_tomorrow)
            days == -1L -> context.getString(R.string.due_yesterday)
            days < 0 -> context.resources.getQuantityString(R.plurals.due_overdue_days, (-days).toInt(), (-days).toInt())
            days < 7 -> DateTimeFormatter.ofPattern("EEEE", Locale.getDefault()).format(d)
            else -> date(d, today)
        }
    }
}
