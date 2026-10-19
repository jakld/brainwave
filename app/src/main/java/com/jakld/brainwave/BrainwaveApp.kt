package com.jakld.brainwave

import android.app.Application
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.net.toUri
import com.jakld.brainwave.reminders.Notifications
import com.jakld.brainwave.reminders.RescheduleWorker

class BrainwaveApp : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
        Notifications.ensureChannel(this)
        publishShortcuts()
        // Catches alarms lost while the app was not running (e.g. after a force stop) and purges old trash.
        RescheduleWorker.enqueue(this)
    }

    /**
     * Long-press shortcuts on the launcher icon. Published from code rather than shortcuts.xml,
     * so they point at the right package in the ".dev" debug build and follow the app language.
     */
    private fun publishShortcuts() {
        fun shortcut(id: String, label: Int, icon: Int, uri: String) = ShortcutInfoCompat.Builder(this, id)
            .setShortLabel(getString(label))
            .setIcon(IconCompat.createWithResource(this, icon))
            .setIntent(Intent(Intent.ACTION_VIEW, uri.toUri(), this, MainActivity::class.java))
            .build()
        ShortcutManagerCompat.setDynamicShortcuts(
            this,
            listOf(
                shortcut("new_task", R.string.shortcut_new_task, R.drawable.ic_shortcut_task, "brainwave://new/task"),
                shortcut("new_idea", R.string.shortcut_new_idea, R.drawable.ic_shortcut_idea, "brainwave://new/idea"),
                shortcut("new_note", R.string.shortcut_new_note, R.drawable.ic_shortcut_note, "brainwave://new/note"),
            ),
        )
    }
}
