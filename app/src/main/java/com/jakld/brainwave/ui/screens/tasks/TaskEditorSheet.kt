package com.jakld.brainwave.ui.screens.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import android.text.format.DateFormat
import com.jakld.brainwave.R
import com.jakld.brainwave.domain.Recurrence
import com.jakld.brainwave.ui.Format
import com.jakld.brainwave.ui.LocalSettings
import com.jakld.brainwave.ui.components.AppButton
import com.jakld.brainwave.ui.components.BarIcon
import com.jakld.brainwave.ui.components.BwBottomSheet
import com.jakld.brainwave.ui.components.BwTextField
import com.jakld.brainwave.ui.components.ButtonVariant
import com.jakld.brainwave.ui.components.Chip
import com.jakld.brainwave.ui.components.Group
import com.jakld.brainwave.ui.components.HDivider
import com.jakld.brainwave.ui.components.MonoSwitch
import com.jakld.brainwave.ui.components.SectionLabel
import com.jakld.brainwave.ui.components.SettingsRow
import com.jakld.brainwave.ui.components.SheetHeader
import com.jakld.brainwave.ui.components.T
import com.jakld.brainwave.ui.components.W600
import com.jakld.brainwave.ui.components.W700
import com.jakld.brainwave.ui.theme.LocalPalette
import com.jakld.brainwave.ui.theme.Spacing
import com.jakld.brainwave.ui.theme.TypeScale
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.temporal.TemporalAdjusters

@Composable
fun TaskEditorSheet(editor: TaskEditor, onChange: (com.jakld.brainwave.data.repo.TaskDraft) -> Unit, onDismiss: () -> Unit, onSave: () -> Unit, onDelete: (() -> Unit)?) {
    val context = LocalContext.current
    val settings = LocalSettings.current
    val d = editor.draft
    val today = LocalDate.now()
    var pickDate by remember { mutableStateOf(false) }
    var pickDueTime by remember { mutableStateOf(false) }
    var pickReminderTime by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (editor.id == null) focus.requestFocus() }

    BwBottomSheet(onDismiss = onDismiss, dirty = editor.dirty) { requestDismiss ->
        SheetHeader(
            title = stringResource(if (editor.id == null) R.string.task_new else R.string.task_edit),
            onCancel = requestDismiss,
            onSave = onSave,
            saveEnabled = d.title.isNotBlank(),
        )
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            BwTextField(d.title, { onChange(d.copy(title = it)) }, Modifier.focusRequester(focus), label = stringResource(R.string.field_title), singleLine = true)
            BwTextField(d.details, { onChange(d.copy(details = it)) }, label = stringResource(R.string.field_details), minLines = 2)

            SectionLabel(stringResource(R.string.field_due), Modifier.padding(top = Spacing.sm))
            val nextWeek = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
            val presets = listOf(today, today.plusDays(1), nextWeek)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Chip(stringResource(R.string.due_today), d.dueDate == today, { onChange(d.copy(dueDate = today)) })
                Chip(stringResource(R.string.due_tomorrow), d.dueDate == today.plusDays(1), { onChange(d.copy(dueDate = today.plusDays(1))) })
                Chip(stringResource(R.string.due_next_week), d.dueDate == nextWeek && nextWeek != today.plusDays(1), { onChange(d.copy(dueDate = nextWeek)) })
                val custom = d.dueDate != null && d.dueDate !in presets
                Chip(
                    if (custom) Format.date(d.dueDate, today) else stringResource(R.string.due_pick),
                    custom,
                    { pickDate = true },
                    icon = R.drawable.ic_event,
                )
                Chip(stringResource(R.string.due_none), d.dueDate == null, { onChange(d.copy(dueDate = null, recurrence = Recurrence.NONE)) })
            }

            if (d.dueDate != null) {
                Group {
                    SettingsRow(
                        stringResource(R.string.field_time),
                        R.drawable.ic_schedule,
                        hint = d.dueTime?.let { null } ?: stringResource(R.string.field_time_none),
                        onClick = { pickDueTime = true },
                    ) {
                        if (d.dueTime != null) {
                            T(Format.time(context, d.dueTime), size = TypeScale.body, weight = W700)
                            BarIcon(R.drawable.ic_close, stringResource(R.string.action_clear_time), { onChange(d.copy(dueTime = null)) })
                        }
                    }
                    HDivider()
                    Column(Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        T(stringResource(R.string.field_repeat), size = TypeScale.body, weight = W600)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            for (r in Recurrence.entries) {
                                Chip(stringResource(r.label), d.recurrence == r, { onChange(d.copy(recurrence = r)) }, compact = true)
                            }
                        }
                    }
                }

                SectionLabel(stringResource(R.string.field_reminder), Modifier.padding(top = Spacing.sm))
                Group {
                    SettingsRow(stringResource(R.string.reminder_enabled), R.drawable.ic_notifications) {
                        MonoSwitch(d.reminderEnabled, { onChange(d.copy(reminderEnabled = it)) })
                    }
                    if (d.reminderEnabled) {
                        HDivider()
                        val effective = d.reminderTime ?: d.dueTime ?: settings.reminderTime
                        SettingsRow(
                            stringResource(R.string.reminder_at),
                            R.drawable.ic_schedule,
                            hint = if (d.reminderTime == null) stringResource(R.string.reminder_default_hint) else null,
                            onClick = { pickReminderTime = true },
                        ) {
                            T(Format.time(context, effective), size = TypeScale.body, weight = W700)
                        }
                        HDivider()
                        SettingsRow(stringResource(R.string.reminder_day_before), R.drawable.ic_event_upcoming) {
                            MonoSwitch(d.remindDayBefore, { onChange(d.copy(remindDayBefore = it)) })
                        }
                    }
                }
            }

            if (onDelete != null) {
                AppButton(
                    stringResource(R.string.task_delete),
                    onDelete,
                    Modifier.fillMaxWidth().padding(top = Spacing.md),
                    variant = ButtonVariant.Danger,
                    icon = R.drawable.ic_delete,
                )
            }
        }
    }

    if (pickDate) {
        BwDatePicker(initial = d.dueDate ?: today, onPick = { onChange(d.copy(dueDate = it)) }, onDismiss = { pickDate = false })
    }
    if (pickDueTime) {
        BwTimePicker(initial = d.dueTime ?: LocalTime.of(9, 0), onPick = { onChange(d.copy(dueTime = it)) }, onDismiss = { pickDueTime = false })
    }
    if (pickReminderTime) {
        BwTimePicker(
            initial = d.reminderTime ?: d.dueTime ?: settings.reminderTime,
            onPick = { onChange(d.copy(reminderTime = it)) },
            onDismiss = { pickReminderTime = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BwDatePicker(initial: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val c = LocalPalette.current
    // The M3 date picker works in UTC millis.
    val state = rememberDatePickerState(initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    val colors = DatePickerDefaults.colors(
        containerColor = c.surface,
        selectedDayContainerColor = c.primary,
        selectedDayContentColor = c.onPrimary,
        todayDateBorderColor = c.text,
        todayContentColor = c.text,
        selectedYearContainerColor = c.primary,
        selectedYearContentColor = c.onPrimary,
        currentYearContentColor = c.text,
        dayContentColor = c.text,
        weekdayContentColor = c.textMuted,
        navigationContentColor = c.text,
        titleContentColor = c.textMuted,
        headlineContentColor = c.text,
        subheadContentColor = c.textMuted,
        dividerColor = c.divider,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        colors = colors,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                onDismiss()
            }) { T(stringResource(R.string.action_ok), size = TypeScale.label, weight = W700) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { T(stringResource(R.string.action_cancel), size = TypeScale.label, weight = W600, color = c.textMuted) }
        },
    ) {
        DatePicker(state = state, colors = colors)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BwTimePicker(initial: LocalTime, onPick: (LocalTime) -> Unit, onDismiss: () -> Unit) {
    val c = LocalPalette.current
    val context = LocalContext.current
    val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = DateFormat.is24HourFormat(context))
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        confirmButton = {
            TextButton(onClick = {
                onPick(LocalTime.of(state.hour, state.minute))
                onDismiss()
            }) { T(stringResource(R.string.action_ok), size = TypeScale.label, weight = W700) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { T(stringResource(R.string.action_cancel), size = TypeScale.label, weight = W600, color = c.textMuted) }
        },
        text = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                TimePicker(
                    state = state,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = c.surfaceAlt,
                        selectorColor = c.primary,
                        containerColor = c.surface,
                        clockDialSelectedContentColor = c.onPrimary,
                        clockDialUnselectedContentColor = c.text,
                        periodSelectorSelectedContainerColor = c.chipSelected,
                        periodSelectorBorderColor = c.border,
                        timeSelectorSelectedContainerColor = c.chipSelected,
                        timeSelectorUnselectedContainerColor = c.surfaceAlt,
                        timeSelectorSelectedContentColor = c.onChipSelected,
                        timeSelectorUnselectedContentColor = c.text,
                    ),
                )
            }
        },
    )
}
