package com.jakld.brainwave.data.db

import androidx.room.TypeConverter
import com.jakld.brainwave.domain.Recurrence
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** Instants as epoch millis; dates and times as ISO strings, which sort correctly as text. */
class Converters {
    @TypeConverter fun instantToLong(v: Instant?): Long? = v?.toEpochMilli()

    @TypeConverter fun longToInstant(v: Long?): Instant? = v?.let(Instant::ofEpochMilli)

    @TypeConverter fun dateToString(v: LocalDate?): String? = v?.toString()

    @TypeConverter fun stringToDate(v: String?): LocalDate? = v?.let(LocalDate::parse)

    @TypeConverter fun timeToString(v: LocalTime?): String? = v?.toString()

    @TypeConverter fun stringToTime(v: String?): LocalTime? = v?.let(LocalTime::parse)

    @TypeConverter fun recurrenceToString(v: Recurrence): String = v.name

    @TypeConverter fun stringToRecurrence(v: String): Recurrence = Recurrence.entries.firstOrNull { it.name == v } ?: Recurrence.NONE
}
