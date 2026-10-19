package com.jakld.brainwave.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.jakld.brainwave.domain.ReminderDefaults
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalTime

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class NoteSort { UPDATED, CREATED, TITLE }

data class Settings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val haptics: Boolean = true,
    val noteSort: NoteSort = NoteSort.UPDATED,
    val reminderTime: LocalTime = LocalTime.of(9, 0),
    val remindByDefault: Boolean = true,
    val remindDayBeforeByDefault: Boolean = false,
    val followUpHours: Int = 0,
    val showCompleted: Boolean = true,
    /** The rationale before the notification permission prompt was shown once. */
    val notificationRationaleSeen: Boolean = false,
) {
    val reminderDefaults get() = ReminderDefaults(time = reminderTime, followUpHours = followUpHours)
}

class SettingsRepository(private val store: DataStore<Preferences>) {
    private object K {
        val theme = stringPreferencesKey("theme")
        val haptics = booleanPreferencesKey("haptics")
        val noteSort = stringPreferencesKey("note_sort")
        val reminderTime = stringPreferencesKey("reminder_time")
        val remindByDefault = booleanPreferencesKey("remind_by_default")
        val remindDayBefore = booleanPreferencesKey("remind_day_before")
        val followUpHours = intPreferencesKey("follow_up_hours")
        val showCompleted = booleanPreferencesKey("show_completed")
        val rationaleSeen = booleanPreferencesKey("notification_rationale_seen")
    }

    val settings: Flow<Settings> = store.data.map { p ->
        val d = Settings()
        Settings(
            themeMode = p[K.theme]?.let { v -> ThemeMode.entries.firstOrNull { it.name == v } } ?: d.themeMode,
            haptics = p[K.haptics] ?: d.haptics,
            noteSort = p[K.noteSort]?.let { v -> NoteSort.entries.firstOrNull { it.name == v } } ?: d.noteSort,
            reminderTime = p[K.reminderTime]?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: d.reminderTime,
            remindByDefault = p[K.remindByDefault] ?: d.remindByDefault,
            remindDayBeforeByDefault = p[K.remindDayBefore] ?: d.remindDayBeforeByDefault,
            followUpHours = p[K.followUpHours] ?: d.followUpHours,
            showCompleted = p[K.showCompleted] ?: d.showCompleted,
            notificationRationaleSeen = p[K.rationaleSeen] ?: d.notificationRationaleSeen,
        )
    }

    suspend fun current(): Settings = settings.first()

    suspend fun setTheme(v: ThemeMode) = store.edit { it[K.theme] = v.name }
    suspend fun setHaptics(v: Boolean) = store.edit { it[K.haptics] = v }
    suspend fun setNoteSort(v: NoteSort) = store.edit { it[K.noteSort] = v.name }
    suspend fun setReminderTime(v: LocalTime) = store.edit { it[K.reminderTime] = v.toString() }
    suspend fun setRemindByDefault(v: Boolean) = store.edit { it[K.remindByDefault] = v }
    suspend fun setRemindDayBeforeByDefault(v: Boolean) = store.edit { it[K.remindDayBefore] = v }
    suspend fun setFollowUpHours(v: Int) = store.edit { it[K.followUpHours] = v.coerceIn(0, 12) }
    suspend fun setShowCompleted(v: Boolean) = store.edit { it[K.showCompleted] = v }
    suspend fun setNotificationRationaleSeen() = store.edit { it[K.rationaleSeen] = true }

    /** Applies a whole settings object (backup import). */
    suspend fun replace(s: Settings) = store.edit {
        it[K.theme] = s.themeMode.name
        it[K.haptics] = s.haptics
        it[K.noteSort] = s.noteSort.name
        it[K.reminderTime] = s.reminderTime.toString()
        it[K.remindByDefault] = s.remindByDefault
        it[K.remindDayBefore] = s.remindDayBeforeByDefault
        it[K.followUpHours] = s.followUpHours
        it[K.showCompleted] = s.showCompleted
    }
}
