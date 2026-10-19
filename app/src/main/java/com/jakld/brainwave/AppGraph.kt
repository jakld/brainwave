package com.jakld.brainwave

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import com.jakld.brainwave.data.backup.BackupService
import com.jakld.brainwave.data.db.BrainwaveDatabase
import com.jakld.brainwave.data.repo.IdeasRepository
import com.jakld.brainwave.data.repo.NotesRepository
import com.jakld.brainwave.data.repo.TaskObserver
import com.jakld.brainwave.data.repo.TasksRepository
import com.jakld.brainwave.data.repo.TrashRepository
import com.jakld.brainwave.data.settings.SettingsRepository
import com.jakld.brainwave.domain.Clock
import com.jakld.brainwave.reminders.Notifications
import com.jakld.brainwave.reminders.ReminderScheduler
import com.jakld.brainwave.widget.TaskWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

private val Context.dataStore by preferencesDataStore(name = "settings")

/** Manual dependency graph (as in easy-total): built once per process in [BrainwaveApp]. */
class AppGraph(
    private val context: Context,
    val db: BrainwaveDatabase = BrainwaveDatabase.create(context),
    val clock: Clock = Clock.System,
) : TaskObserver {
    /** Outlives screens: undo actions and saves that must finish after navigating away. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settings = SettingsRepository(context.dataStore)
    val notes = NotesRepository(db, clock)
    val ideas = IdeasRepository(db, clock)
    val tasks = TasksRepository(db, clock) { this }
    val trash = TrashRepository(db, clock)
    val scheduler = ReminderScheduler(context, clock)
    val backup = BackupService(db, settings, clock)

    init {
        // Reminder defaults changed: every open task's alarms move.
        appScope.launch {
            settings.settings.distinctUntilChangedBy { it.reminderDefaults }.drop(1).collect { rescheduleAll() }
        }
    }

    override suspend fun onTasksChanged(ids: Collection<String>) {
        val defaults = settings.current().reminderDefaults
        for (id in ids) {
            val t = tasks.get(id)
            if (t == null || t.resolved || t.deletedAt != null) {
                scheduler.cancel(id)
                Notifications.cancel(context, id)
            } else {
                scheduler.schedule(t, defaults)
            }
        }
        TaskWidget.refresh(context)
    }

    suspend fun rescheduleAll() {
        val defaults = settings.current().reminderDefaults
        for (t in tasks.open()) scheduler.schedule(t, defaults)
        TaskWidget.refresh(context)
    }
}
