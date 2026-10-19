package com.jakld.brainwave.ui.navigation

import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.jakld.brainwave.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.Serializable

// Type-safe routes. Each tab is a nested graph, so it keeps its own back stack.

@Serializable data object NotesTab
@Serializable data object IdeasTab
@Serializable data object TasksTab
@Serializable data object SettingsTab

@Serializable data object NotesList
@Serializable data class NoteEditor(val id: String? = null)
@Serializable data object IdeasList
@Serializable data class IdeaDetail(val id: String)
@Serializable data object TasksList
@Serializable data object SettingsHome
@Serializable data object Trash
@Serializable data object Search

enum class Tab(val graph: Any, val start: Any, @StringRes val label: Int, @DrawableRes val icon: Int, @DrawableRes val iconSelected: Int) {
    NOTES(NotesTab, NotesList, R.string.tab_notes, R.drawable.ic_notes, R.drawable.ic_notes_filled),
    IDEAS(IdeasTab, IdeasList, R.string.tab_ideas, R.drawable.ic_lightbulb, R.drawable.ic_lightbulb_filled),
    TASKS(TasksTab, TasksList, R.string.tab_tasks, R.drawable.ic_task, R.drawable.ic_task_filled),
    SETTINGS(SettingsTab, SettingsHome, R.string.tab_settings, R.drawable.ic_settings, R.drawable.ic_settings_filled),
}

/** Something to do once the target screen is shown: from shortcuts, notifications, the widget, search. */
sealed interface PendingAction {
    data class OpenTask(val id: String) : PendingAction
    data object NewTask : PendingAction
    data object NewIdea : PendingAction
}

/** Launch requests from intents, handed from the activity to the composition. */
class LaunchRequests {
    /** Tab to show (and route to push on it), set by [MainActivity] from deep links. */
    val navigation = MutableStateFlow<Pair<Tab, Any?>?>(null)
    val pending = MutableStateFlow<PendingAction?>(null)

    fun consume(): PendingAction? = pending.value.also { pending.value = null }

    /**
     * brainwave://task/{id}, brainwave://note/{id}, brainwave://idea/{id},
     * brainwave://new/{note|idea|task}, brainwave://tab/{notes|ideas|tasks|settings}
     */
    fun handle(uri: Uri?): Boolean {
        if (uri?.scheme != "brainwave") return false
        val arg = uri.pathSegments.firstOrNull()
        when (uri.host) {
            "task" -> if (arg != null) {
                pending.value = PendingAction.OpenTask(arg)
                navigation.value = Tab.TASKS to null
            }
            "note" -> navigation.value = Tab.NOTES to NoteEditor(arg)
            "idea" -> if (arg != null) navigation.value = Tab.IDEAS to IdeaDetail(arg)
            "new" -> when (arg) {
                "note" -> navigation.value = Tab.NOTES to NoteEditor(null)
                "idea" -> {
                    pending.value = PendingAction.NewIdea
                    navigation.value = Tab.IDEAS to null
                }
                "task" -> {
                    pending.value = PendingAction.NewTask
                    navigation.value = Tab.TASKS to null
                }
            }
            "tab" -> Tab.entries.firstOrNull { it.name.equals(arg, ignoreCase = true) }?.let { navigation.value = it to null }
            else -> return false
        }
        return true
    }
}
