package com.jakld.brainwave.share

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.jakld.brainwave.BrainwaveApp
import com.jakld.brainwave.R
import com.jakld.brainwave.data.backup.ImportData
import com.jakld.brainwave.data.backup.ImportMode
import com.jakld.brainwave.data.repo.TaskDraft
import com.jakld.brainwave.data.settings.ThemeMode
import com.jakld.brainwave.domain.Recurrence
import com.jakld.brainwave.ui.LocalGraph
import com.jakld.brainwave.ui.components.AppButton
import com.jakld.brainwave.ui.components.BwBottomSheet
import com.jakld.brainwave.ui.components.BwCard
import com.jakld.brainwave.ui.components.ButtonVariant
import com.jakld.brainwave.ui.components.T
import com.jakld.brainwave.ui.components.W800
import com.jakld.brainwave.ui.theme.BrainwaveTheme
import com.jakld.brainwave.ui.theme.LocalPalette
import com.jakld.brainwave.ui.theme.Spacing
import com.jakld.brainwave.ui.theme.TypeScale
import kotlinx.coroutines.launch

/**
 * Share target: text from other apps becomes a note, an idea or a task.
 * A shared Brainwave backup or JustNotes export (the old app's "Export data") is offered for import instead.
 */
class ShareActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT), navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        val text = intent.takeIf { it.action == Intent.ACTION_SEND }?.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim().orEmpty()
        if (text.isEmpty()) {
            finish()
            return
        }
        val graph = (application as BrainwaveApp).graph
        val importable = runCatching { graph.backup.parse(text) }.getOrNull()?.takeIf { !it.isEmpty }

        setContent {
            val settings by graph.settings.settings.collectAsStateWithLifecycle(initialValue = null)
            val s = settings ?: return@setContent
            val dark = when (s.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            BrainwaveTheme(dark) {
                CompositionLocalProvider(LocalGraph provides graph) {
                    ShareSheet(text, subject, importable, onDone = ::finish, onSave = ::save)
                }
            }
        }
    }

    private enum class Target { NOTE, IDEA, TASK }

    private fun save(target: Target, title: String, body: String) {
        val graph = (application as BrainwaveApp).graph
        lifecycleScope.launch {
            when (target) {
                Target.NOTE -> graph.notes.create(title, body)
                Target.IDEA -> graph.ideas.save(null, title.ifBlank { body.lineSequence().first().take(80) }, if (title.isBlank()) body.substringAfter('\n', "") else body)
                Target.TASK -> {
                    val s = graph.settings.current()
                    graph.tasks.save(
                        null,
                        TaskDraft(
                            title = title.ifBlank { body.lineSequence().first().take(120) },
                            details = if (title.isBlank()) body.substringAfter('\n', "") else body,
                            dueDate = null, dueTime = null, recurrence = Recurrence.NONE,
                            reminderEnabled = s.remindByDefault, reminderTime = null, remindDayBefore = false,
                        ),
                    )
                }
            }
            Toast.makeText(this@ShareActivity, R.string.share_saved, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    @Composable
    private fun ShareSheet(text: String, subject: String, importable: ImportData?, onDone: () -> Unit, onSave: (Target, String, String) -> Unit) {
        val graph = LocalGraph.current
        val c = LocalPalette.current
        var importing by remember { mutableStateOf(false) }
        BwBottomSheet(onDismiss = onDone) {
            if (importable != null) {
                T(stringResource(if (importable.source == ImportData.Source.JUSTNOTES) R.string.import_title_justnotes else R.string.import_title), size = TypeScale.subtitle, weight = W800)
                T(
                    stringResource(R.string.import_summary, importable.notes.size, importable.ideas.size, importable.thoughts.size, importable.tasks.size),
                    Modifier.padding(vertical = Spacing.md),
                    lineHeight = 23.sp,
                )
                T(stringResource(R.string.import_merge_hint), size = TypeScale.label, color = c.textMuted)
                AppButton(
                    stringResource(R.string.action_import),
                    {
                        if (importing) return@AppButton
                        importing = true
                        lifecycleScope.launch {
                            graph.backup.apply(importable, ImportMode.MERGE)
                            graph.rescheduleAll()
                            Toast.makeText(this@ShareActivity, R.string.import_done, Toast.LENGTH_SHORT).show()
                            finish()
                        }
                    },
                    Modifier.fillMaxWidth().padding(top = Spacing.lg),
                    enabled = !importing,
                    icon = R.drawable.ic_download,
                )
                return@BwBottomSheet
            }
            T(stringResource(R.string.share_title), size = TypeScale.subtitle, weight = W800)
            BwCard(Modifier.fillMaxWidth().padding(vertical = Spacing.md)) {
                if (subject.isNotBlank()) T(subject, size = TypeScale.body, weight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 1)
                T(text, size = TypeScale.label, color = c.textMuted, maxLines = 5, lineHeight = 20.sp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                AppButton(stringResource(R.string.share_as_note), { onSave(Target.NOTE, subject, text) }, Modifier.fillMaxWidth(), icon = R.drawable.ic_notes)
                AppButton(stringResource(R.string.share_as_idea), { onSave(Target.IDEA, subject, text) }, Modifier.fillMaxWidth(), variant = ButtonVariant.Tonal, icon = R.drawable.ic_lightbulb)
                AppButton(stringResource(R.string.share_as_task), { onSave(Target.TASK, subject, text) }, Modifier.fillMaxWidth(), variant = ButtonVariant.Tonal, icon = R.drawable.ic_task)
            }
        }
    }
}
