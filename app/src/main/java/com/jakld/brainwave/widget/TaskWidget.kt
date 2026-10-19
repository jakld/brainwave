package com.jakld.brainwave.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.jakld.brainwave.BrainwaveApp
import com.jakld.brainwave.MainActivity
import com.jakld.brainwave.R
import com.jakld.brainwave.data.db.TaskEntity
import com.jakld.brainwave.domain.DueState
import com.jakld.brainwave.domain.dueState
import com.jakld.brainwave.ui.theme.DarkPalette
import com.jakld.brainwave.ui.theme.LightPalette
import com.jakld.brainwave.ui.theme.Palette
import java.time.LocalDate
import java.time.LocalTime
import androidx.compose.material3.darkColorScheme as m3Dark
import androidx.compose.material3.lightColorScheme as m3Light

private fun Palette.scheme() = if (dark) {
    m3Dark(primary = primary, onPrimary = onPrimary, surface = surface, onSurface = text, onSurfaceVariant = textMuted, background = bg, error = destructive, outline = border)
} else {
    m3Light(primary = primary, onPrimary = onPrimary, surface = surface, onSurface = text, onSurfaceVariant = textMuted, background = bg, error = destructive, outline = border)
}

private val WidgetColors = ColorProviders(light = LightPalette.scheme(), dark = DarkPalette.scheme())

/** Home screen widget: today's and overdue tasks, tick them off in place. */
class TaskWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val graph = (context.applicationContext as BrainwaveApp).graph
        val today = graph.clock.today()
        val tasks = graph.tasks.open()
            .filter { it.dueDate != null && !it.dueDate.isAfter(today) }
            .sortedWith(compareBy<TaskEntity>({ it.dueDate }, { it.dueTime ?: LocalTime.MAX }, { it.createdAt }))
        provideContent {
            GlanceTheme(colors = WidgetColors) { Content(context, tasks, today) }
        }
    }

    @Composable
    private fun Content(context: Context, tasks: List<TaskEntity>, today: LocalDate) {
        val c = GlanceTheme.colors
        Column(
            modifier = GlanceModifier.fillMaxSize().background(c.surface).cornerRadius(16.dp).padding(12.dp),
        ) {
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    context.getString(R.string.widget_title),
                    style = TextStyle(color = c.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                    modifier = GlanceModifier.defaultWeight().clickable(actionStartActivity(openIntent(context, "brainwave://tab/tasks"))),
                )
                Image(
                    provider = ImageProvider(R.drawable.ic_add),
                    contentDescription = context.getString(R.string.action_new_task),
                    colorFilter = ColorFilter.tint(c.onSurface),
                    modifier = GlanceModifier.size(32.dp).padding(4.dp).clickable(actionStartActivity(openIntent(context, "brainwave://new/task"))),
                )
            }
            Spacer(GlanceModifier.height(8.dp))
            if (tasks.isEmpty()) {
                Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(context.getString(R.string.widget_empty), style = TextStyle(color = c.onSurfaceVariant, fontSize = 14.sp))
                }
            } else {
                LazyColumn {
                    items(tasks, itemId = { it.id.hashCode().toLong() }) { t -> TaskRow(context, t, today) }
                }
            }
        }
    }

    @Composable
    private fun TaskRow(context: Context, t: TaskEntity, today: LocalDate) {
        val c = GlanceTheme.colors
        val overdue = dueState(t.dueDate, today) == DueState.OVERDUE
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(vertical = 6.dp)
                .clickable(actionStartActivity(openIntent(context, "brainwave://task/${t.id}"))),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_circle),
                contentDescription = context.getString(R.string.action_complete),
                colorFilter = ColorFilter.tint(c.onSurface),
                modifier = GlanceModifier.size(28.dp).padding(2.dp)
                    .clickable(actionRunCallback<CompleteTaskAction>(actionParametersOf(CompleteTaskAction.taskId to t.id))),
            )
            Spacer(GlanceModifier.width(8.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(t.title, maxLines = 1, style = TextStyle(color = c.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium))
                if (overdue) {
                    Text(context.getString(R.string.due_overdue), style = TextStyle(color = c.error, fontSize = 12.sp, fontWeight = FontWeight.Bold))
                } else if (t.dueTime != null) {
                    Text(t.dueTime.toString(), style = TextStyle(color = c.onSurfaceVariant, fontSize = 12.sp))
                }
            }
        }
    }

    private fun openIntent(context: Context, uri: String) =
        Intent(Intent.ACTION_VIEW, uri.toUri(), context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    companion object {
        suspend fun refresh(context: Context) {
            runCatching { TaskWidget().updateAll(context) }
        }
    }
}

class CompleteTaskAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[taskId] ?: return
        (context.applicationContext as BrainwaveApp).graph.tasks.resolve(id)
    }

    companion object {
        val taskId = ActionParameters.Key<String>("taskId")
    }
}

class TaskWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TaskWidget()
}
