package com.jakld.brainwave.ui.screens.tasks

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jakld.brainwave.AppGraph
import com.jakld.brainwave.data.db.TaskEntity
import com.jakld.brainwave.data.repo.TaskDraft
import com.jakld.brainwave.data.repo.TasksRepository
import com.jakld.brainwave.domain.GroupedTasks
import com.jakld.brainwave.domain.Recurrence
import com.jakld.brainwave.domain.groupTasks
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class TasksUiState(
    val loading: Boolean = true,
    val groups: GroupedTasks = GroupedTasks(emptyList(), emptyList()),
    val showCompleted: Boolean = true,
    val today: LocalDate = LocalDate.now(),
)

/** The task being edited in the sheet; [original] tells whether there are unsaved changes. */
data class TaskEditor(val id: String?, val draft: TaskDraft, val original: TaskDraft) {
    val dirty get() = draft != original
}

class TasksViewModel(private val graph: AppGraph) : ViewModel() {
    /** Ticks at midnight so "Today"/"Tomorrow" stay right while the app stays open. */
    private val today = flow {
        while (true) {
            val now = graph.clock.now().atZone(graph.clock.zone())
            emit(now.toLocalDate())
            val next = now.toLocalDate().plusDays(1).atStartOfDay(graph.clock.zone())
            delay(java.time.Duration.between(now, next).toMillis() + 1_000)
        }
    }

    val state: StateFlow<TasksUiState> = combine(graph.tasks.active, graph.settings.settings, today) { tasks, s, day ->
        TasksUiState(loading = false, groups = groupTasks(tasks, day), showCompleted = s.showCompleted, today = day)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TasksUiState())

    var editor by mutableStateOf<TaskEditor?>(null)
        private set

    fun openNew() = viewModelScope.launch {
        val s = graph.settings.current()
        val draft = TaskDraft(
            title = "", details = "", dueDate = graph.clock.today(), dueTime = null, recurrence = Recurrence.NONE,
            reminderEnabled = s.remindByDefault, reminderTime = null, remindDayBefore = s.remindDayBeforeByDefault,
        )
        editor = TaskEditor(null, draft, draft)
    }

    fun openExisting(id: String) = viewModelScope.launch {
        val t = graph.tasks.get(id) ?: return@launch
        val draft = t.toDraft()
        editor = TaskEditor(t.id, draft, draft)
    }

    fun update(draft: TaskDraft) {
        editor = editor?.copy(draft = draft)
    }

    fun closeEditor() {
        editor = null
    }

    fun saveEditor() {
        val e = editor ?: return
        if (e.draft.title.isBlank()) return
        editor = null
        graph.appScope.launch { graph.tasks.save(e.id, e.draft) }
    }

    fun resolve(id: String, then: (TasksRepository.Resolved) -> Unit) = viewModelScope.launch {
        graph.tasks.resolve(id)?.let(then)
    }

    fun undoResolve(r: TasksRepository.Resolved) = graph.appScope.launch { graph.tasks.undoResolve(r) }
    fun reopen(id: String) = viewModelScope.launch { graph.tasks.reopen(id) }
    fun trash(id: String) = graph.appScope.launch { graph.tasks.trash(id) }
    fun restore(id: String) = graph.appScope.launch { graph.tasks.restore(id) }
    fun setShowCompleted(v: Boolean) = viewModelScope.launch { graph.settings.setShowCompleted(v) }

    fun trashResolved(then: (List<String>) -> Unit) = viewModelScope.launch { then(graph.tasks.trashResolved()) }
    fun restoreAll(ids: List<String>) = graph.appScope.launch { graph.tasks.restoreAll(ids) }
}

fun TaskEntity.toDraft() = TaskDraft(
    title = title,
    details = details,
    dueDate = dueDate,
    dueTime = dueTime,
    recurrence = recurrence,
    reminderEnabled = reminderEnabled,
    reminderTime = reminderTime,
    remindDayBefore = remindDayBefore,
)
