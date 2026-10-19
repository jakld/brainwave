package com.jakld.brainwave.ui.screens.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jakld.brainwave.R
import com.jakld.brainwave.data.db.TaskEntity
import com.jakld.brainwave.domain.DueState
import com.jakld.brainwave.domain.Recurrence
import com.jakld.brainwave.domain.TaskGroup
import com.jakld.brainwave.domain.dueState
import com.jakld.brainwave.reminders.Notifications
import com.jakld.brainwave.ui.AppSnackbarHost
import com.jakld.brainwave.ui.Format
import com.jakld.brainwave.ui.LocalHaptics
import com.jakld.brainwave.ui.LocalLaunch
import com.jakld.brainwave.ui.LocalSnackbar
import com.jakld.brainwave.ui.components.AppButton
import com.jakld.brainwave.ui.components.AppIcon
import com.jakld.brainwave.ui.components.BarIcon
import com.jakld.brainwave.ui.components.BwFab
import com.jakld.brainwave.ui.components.BwTopBar
import com.jakld.brainwave.ui.components.ButtonVariant
import com.jakld.brainwave.ui.components.CheckCircle
import com.jakld.brainwave.ui.components.ConfirmDialog
import com.jakld.brainwave.ui.components.EmptyState
import com.jakld.brainwave.ui.components.MenuItem
import com.jakld.brainwave.ui.components.OverflowMenu
import com.jakld.brainwave.ui.components.PillTag
import com.jakld.brainwave.ui.components.SectionLabel
import com.jakld.brainwave.ui.components.SwipeAction
import com.jakld.brainwave.ui.components.SwipeRow
import com.jakld.brainwave.ui.components.T
import com.jakld.brainwave.ui.components.TagStyle
import com.jakld.brainwave.ui.components.W600
import com.jakld.brainwave.ui.components.W700
import com.jakld.brainwave.ui.components.cardShadow
import com.jakld.brainwave.ui.components.pressable
import com.jakld.brainwave.ui.components.rememberNotificationPermission
import com.jakld.brainwave.ui.components.widthCap
import com.jakld.brainwave.ui.graphViewModel
import com.jakld.brainwave.ui.isScrollingUp
import com.jakld.brainwave.ui.navigation.PendingAction
import com.jakld.brainwave.ui.theme.LocalPalette
import com.jakld.brainwave.ui.theme.Radius
import com.jakld.brainwave.ui.theme.Spacing
import com.jakld.brainwave.ui.theme.TypeScale
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(onSearch: () -> Unit, onTrash: () -> Unit) {
    val vm = graphViewModel { TasksViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    val snackbar = LocalSnackbar.current
    val haptics = LocalHaptics.current
    val launch = LocalLaunch.current
    val context = LocalContext.current
    val c = LocalPalette.current
    val permission = rememberNotificationPermission()
    var confirmClear by remember { mutableStateOf(false) }

    // Re-checked on every resume: the user may have just allowed notifications in the system settings.
    var permitted by remember { mutableStateOf(Notifications.permitted(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { permitted = Notifications.permitted(context) }

    // Notification tap, widget, app shortcut.
    val pending by launch.pending.collectAsStateWithLifecycle()
    LaunchedEffect(pending) {
        when (val p = pending) {
            is PendingAction.OpenTask -> {
                launch.consume()
                vm.openExisting(p.id)
            }
            PendingAction.NewTask -> {
                launch.consume()
                vm.openNew()
            }
            else -> Unit
        }
    }

    val doneMsg = stringResource(R.string.task_done)
    val nextMsg = stringResource(R.string.task_done_next)
    val trashedMsg = stringResource(R.string.task_trashed)
    val clearedMsg = stringResource(R.string.tasks_cleared)
    val undo = stringResource(R.string.action_undo)
    val today = state.today
    val complete: (TaskEntity) -> Unit = { t ->
        haptics.confirm()
        if (t.resolved) {
            vm.reopen(t.id)
        } else {
            vm.resolve(t.id) { r ->
                val msg = r.next?.dueDate?.let { nextMsg.format(Format.due(context, it, today)) } ?: doneMsg
                snackbar.show(msg, undo) { vm.undoResolve(r) }
            }
        }
    }
    val trash: (TaskEntity) -> Unit = { t ->
        haptics.confirm()
        vm.trash(t.id)
        snackbar.show(trashedMsg, undo) { vm.restore(t.id) }
    }
    val needsPermission = !permitted && state.groups.open.any { (_, tasks) -> tasks.any { it.reminderEnabled && it.dueDate != null } }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        containerColor = c.bg,
        topBar = {
            BwTopBar(stringResource(R.string.tab_tasks), scrollBehavior = scroll) {
                BarIcon(R.drawable.ic_search, stringResource(R.string.action_search), onSearch)
                OverflowMenu(
                    listOfNotNull(
                        if (state.showCompleted) MenuItem(stringResource(R.string.action_hide_completed), R.drawable.ic_visibility_off) { vm.setShowCompleted(false) }
                        else MenuItem(stringResource(R.string.action_show_completed), R.drawable.ic_visibility) { vm.setShowCompleted(true) },
                        if (state.groups.done.isNotEmpty()) MenuItem(stringResource(R.string.action_clear_completed), R.drawable.ic_delete_sweep) { confirmClear = true } else null,
                        MenuItem(stringResource(R.string.trash), R.drawable.ic_delete) { onTrash() },
                    ),
                )
            }
        },
        floatingActionButton = { BwFab(stringResource(R.string.action_new_task), R.drawable.ic_add, list.isScrollingUp()) { vm.openNew() } },
        snackbarHost = { AppSnackbarHost() },
    ) { padding ->
        if (state.loading) return@Scaffold
        if (state.groups.isEmpty) {
            EmptyState(stringResource(R.string.tasks_empty_title), Modifier.padding(padding), hint = stringResource(R.string.tasks_empty_hint), icon = R.drawable.ic_task)
            return@Scaffold
        }
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = padding.calculateTopPadding() + Spacing.sm, bottom = padding.calculateBottomPadding() + 88.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            if (needsPermission) {
                item(key = "permission") { PermissionBanner(onAllow = permission::request) }
            }
            if (state.groups.open.isEmpty()) {
                item(key = "all-done") {
                    T(stringResource(R.string.tasks_all_done), Modifier.widthCap().padding(vertical = Spacing.lg), size = TypeScale.body, weight = W600, color = c.textMuted)
                }
            }
            for ((group, tasks) in state.groups.open) {
                item(key = "h-$group") {
                    SectionLabel("${stringResource(group.label)} · ${tasks.size}", Modifier.widthCap().padding(top = Spacing.md, bottom = Spacing.xs).animateItem())
                }
                items(tasks, key = { it.id }) { t ->
                    TaskRow(t, today, onOpen = { vm.openExisting(t.id) }, onComplete = { complete(t) }, onTrash = { trash(t) }, modifier = Modifier.animateItem())
                }
            }
            if (state.groups.done.isNotEmpty()) {
                item(key = "h-done") {
                    Row(
                        Modifier.widthCap().padding(top = Spacing.lg).defaultMinSize(minHeight = 40.dp).pressable(onClickLabel = stringResource(R.string.action_toggle)) {
                            vm.setShowCompleted(!state.showCompleted)
                        }.animateItem(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionLabel("${stringResource(R.string.section_completed)} · ${state.groups.done.size}", Modifier.weight(1f))
                        AppIcon(if (state.showCompleted) R.drawable.ic_expand_less else R.drawable.ic_expand_more, color = c.textMuted, size = 20.dp)
                    }
                }
                if (state.showCompleted) {
                    items(state.groups.done, key = { it.id }) { t ->
                        TaskRow(t, today, onOpen = { vm.openExisting(t.id) }, onComplete = { complete(t) }, onTrash = { trash(t) }, modifier = Modifier.animateItem())
                    }
                }
            }
        }
    }

    vm.editor?.let { e ->
        TaskEditorSheet(
            editor = e,
            onChange = vm::update,
            onDismiss = vm::closeEditor,
            onSave = {
                if (e.draft.reminderEnabled && e.draft.dueDate != null) permission.ensure()
                vm.saveEditor()
            },
            onDelete = e.id?.let { id ->
                {
                    vm.closeEditor()
                    vm.trash(id)
                    snackbar.show(trashedMsg, undo) { vm.restore(id) }
                }
            },
        )
    }

    if (confirmClear) {
        ConfirmDialog(
            title = stringResource(R.string.clear_completed_title),
            message = stringResource(R.string.clear_completed_message),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = { vm.trashResolved { ids -> snackbar.show(clearedMsg, undo) { vm.restoreAll(ids) } } },
            onDismiss = { confirmClear = false },
        )
    }
}

private val TaskGroup.label
    get() = when (this) {
        TaskGroup.OVERDUE -> R.string.group_overdue
        TaskGroup.TODAY -> R.string.group_today
        TaskGroup.TOMORROW -> R.string.group_tomorrow
        TaskGroup.UPCOMING -> R.string.group_upcoming
        TaskGroup.SOMEDAY -> R.string.group_someday
    }

@Composable
private fun PermissionBanner(onAllow: () -> Unit) {
    val c = LocalPalette.current
    val shape = RoundedCornerShape(Radius.md)
    Row(
        Modifier.widthCap().clip(shape).background(c.surface).border(1.dp, c.destructiveBorder, shape).padding(Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        AppIcon(R.drawable.ic_notifications_off, color = c.destructive, size = 22.dp)
        T(stringResource(R.string.permission_banner), Modifier.weight(1f), size = TypeScale.label, lineHeight = 19.sp)
        AppButton(stringResource(R.string.action_allow), onAllow, variant = ButtonVariant.Tonal)
    }
}

@Composable
fun TaskRow(t: TaskEntity, today: LocalDate, onOpen: () -> Unit, onComplete: () -> Unit, onTrash: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalPalette.current
    val context = LocalContext.current
    val state = if (t.resolved) DueState.NONE else dueState(t.dueDate, today)
    val shape = RoundedCornerShape(Radius.md)
    SwipeRow(
        modifier = modifier.widthCap(),
        start = SwipeAction(
            if (t.resolved) R.drawable.ic_undo else R.drawable.ic_check,
            stringResource(if (t.resolved) R.string.action_reopen else R.string.action_complete),
            onSwipe = onComplete,
        ),
        end = SwipeAction(R.drawable.ic_delete, stringResource(R.string.action_delete), destructive = true, onSwipe = onTrash),
        shape = shape,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .cardShadow(shape, c.dark)
                .clip(shape)
                .background(c.surface)
                .border(Dp.Hairline, c.border, shape)
                .pressable(onClickLabel = stringResource(R.string.action_edit), onClick = onOpen),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // easy-total's status strip: red for overdue, strong for today.
            val strip = when (state) {
                DueState.OVERDUE -> c.destructive
                DueState.TODAY -> c.strong
                else -> null
            }
            Box(Modifier.width(4.dp).fillMaxHeight().background(strip ?: c.surface))
            CheckCircle(
                checked = t.resolved,
                onToggle = onComplete,
                contentDescription = stringResource(if (t.resolved) R.string.action_reopen else R.string.action_complete),
            )
            Column(Modifier.weight(1f).padding(top = Spacing.md, bottom = Spacing.md, end = Spacing.lg)) {
                androidx.compose.material3.Text(
                    t.title,
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = TypeScale.body,
                        fontWeight = W600,
                        color = if (t.resolved) c.textMuted else c.text,
                        textDecoration = if (t.resolved) TextDecoration.LineThrough else null,
                    ),
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                if (t.details.isNotBlank() && !t.resolved) {
                    T(t.details, Modifier.padding(top = 2.dp), size = TypeScale.label, color = c.textMuted, maxLines = 1)
                }
                val tags = t.dueDate != null || t.recurrence != Recurrence.NONE || t.resolved
                if (tags) {
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (t.resolved) {
                            t.completedAt?.let { PillTag(Format.relative(context, it), style = TagStyle.Outline, icon = R.drawable.ic_check) }
                        } else if (t.dueDate != null) {
                            val label = Format.due(context, t.dueDate, today) + (t.dueTime?.let { " · " + Format.time(context, it) } ?: "")
                            PillTag(
                                label,
                                style = when (state) {
                                    DueState.OVERDUE -> TagStyle.Danger
                                    DueState.TODAY -> TagStyle.Strong
                                    DueState.TOMORROW -> TagStyle.Tonal
                                    else -> TagStyle.Outline
                                },
                                icon = R.drawable.ic_event,
                            )
                        }
                        if (t.recurrence != Recurrence.NONE && !t.resolved) {
                            PillTag(stringResource(t.recurrence.label), style = TagStyle.Outline, icon = R.drawable.ic_repeat)
                        }
                        if (!t.resolved && t.reminderEnabled && t.dueDate != null) {
                            AppIcon(R.drawable.ic_notifications, color = c.textFaint, size = 15.dp, contentDescription = stringResource(R.string.reminder_on), modifier = Modifier.align(Alignment.CenterVertically))
                        }
                    }
                }
            }
        }
    }
}

val Recurrence.label
    get() = when (this) {
        Recurrence.NONE -> R.string.repeat_none
        Recurrence.DAILY -> R.string.repeat_daily
        Recurrence.WEEKLY -> R.string.repeat_weekly
        Recurrence.MONTHLY -> R.string.repeat_monthly
    }
