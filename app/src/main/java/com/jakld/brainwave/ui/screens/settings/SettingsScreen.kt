package com.jakld.brainwave.ui.screens.settings

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.jakld.brainwave.BuildConfig
import com.jakld.brainwave.R
import com.jakld.brainwave.data.backup.ImportData
import com.jakld.brainwave.data.backup.ImportMode
import com.jakld.brainwave.data.settings.ThemeMode
import com.jakld.brainwave.reminders.Notifications
import com.jakld.brainwave.ui.AppSnackbarHost
import com.jakld.brainwave.ui.Format
import com.jakld.brainwave.ui.LocalGraph
import com.jakld.brainwave.ui.LocalSettings
import com.jakld.brainwave.ui.LocalSnackbar
import com.jakld.brainwave.ui.components.AppButton
import com.jakld.brainwave.ui.components.AppIcon
import com.jakld.brainwave.ui.components.BwBottomSheet
import com.jakld.brainwave.ui.components.BwTopBar
import com.jakld.brainwave.ui.components.ButtonVariant
import com.jakld.brainwave.ui.components.Chip
import com.jakld.brainwave.ui.components.Group
import com.jakld.brainwave.ui.components.HDivider
import com.jakld.brainwave.ui.components.MonoSwitch
import com.jakld.brainwave.ui.components.SectionLabel
import com.jakld.brainwave.ui.components.SettingsRow
import com.jakld.brainwave.ui.components.SheetHeader
import com.jakld.brainwave.ui.components.T
import com.jakld.brainwave.ui.components.W700
import com.jakld.brainwave.ui.components.openExactAlarmSettings
import com.jakld.brainwave.ui.components.rememberNotificationPermission
import com.jakld.brainwave.ui.components.widthCap
import com.jakld.brainwave.ui.screens.tasks.BwTimePicker
import com.jakld.brainwave.ui.theme.LocalPalette
import com.jakld.brainwave.ui.theme.Spacing
import com.jakld.brainwave.ui.theme.TypeScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onTrash: () -> Unit) {
    val graph = LocalGraph.current
    val s = LocalSettings.current
    val c = LocalPalette.current
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    val permission = rememberNotificationPermission()
    var pickTime by remember { mutableStateOf(false) }
    var importData by remember { mutableStateOf<ImportData?>(null) }

    var permitted by remember { mutableStateOf(Notifications.permitted(context)) }
    var exact by remember { mutableStateOf(graph.scheduler.canScheduleExact()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        permitted = Notifications.permitted(context)
        exact = graph.scheduler.canScheduleExact()
    }

    val exported = stringResource(R.string.backup_exported)
    val failed = stringResource(R.string.backup_failed)
    val unreadable = stringResource(R.string.import_unreadable)
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = runCatching {
                val json = graph.backup.export()
                withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(json.toByteArray()) } }
            }.isSuccess
            snackbar.show(if (ok) exported else failed)
        }
    }
    val parse: (String?) -> Unit = { text ->
        val data = text?.let { runCatching { graph.backup.parse(it) }.getOrNull() }
        if (data == null || data.isEmpty) snackbar.show(unreadable) else importData = data
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }.getOrNull() }
            parse(text)
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        containerColor = c.bg,
        topBar = { BwTopBar(stringResource(R.string.tab_settings), scrollBehavior = scroll) },
        snackbarHost = { AppSnackbarHost() },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .widthCap()
                .padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm, bottom = Spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            SectionLabel(stringResource(R.string.settings_appearance))
            Group {
                ChoiceRow(stringResource(R.string.settings_theme), R.drawable.ic_contrast) {
                    for ((mode, label) in listOf(ThemeMode.SYSTEM to R.string.theme_system, ThemeMode.LIGHT to R.string.theme_light, ThemeMode.DARK to R.string.theme_dark)) {
                        Chip(stringResource(label), s.themeMode == mode, { scope.launch { graph.settings.setTheme(mode) } }, compact = true)
                    }
                }
                HDivider()
                val lang = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-')
                ChoiceRow(stringResource(R.string.settings_language), R.drawable.ic_language) {
                    for ((tag, label) in listOf("" to R.string.language_system, "de" to R.string.language_de, "en" to R.string.language_en)) {
                        Chip(stringResource(label), lang == tag, { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag)) }, compact = true)
                    }
                }
                HDivider()
                SettingsRow(stringResource(R.string.settings_haptics), R.drawable.ic_vibration) {
                    MonoSwitch(s.haptics, { scope.launch { graph.settings.setHaptics(it) } })
                }
            }

            SectionLabel(stringResource(R.string.settings_reminders), Modifier.padding(top = Spacing.lg))
            Group {
                if (permitted) {
                    SettingsRow(stringResource(R.string.settings_notifications), R.drawable.ic_notifications, hint = stringResource(R.string.settings_notifications_on))
                } else {
                    SettingsRow(stringResource(R.string.settings_notifications), R.drawable.ic_notifications_off, hint = stringResource(R.string.settings_notifications_off), destructive = true) {
                        AppButton(stringResource(R.string.action_allow), permission::request, variant = ButtonVariant.Tonal)
                    }
                }
                if (!exact) {
                    HDivider()
                    SettingsRow(
                        stringResource(R.string.settings_exact),
                        R.drawable.ic_alarm,
                        hint = stringResource(R.string.settings_exact_hint),
                        onClick = { openExactAlarmSettings(context) },
                    ) { AppIcon(R.drawable.ic_chevron_right, color = c.textFaint, size = 20.dp) }
                }
                HDivider()
                SettingsRow(stringResource(R.string.settings_reminder_time), R.drawable.ic_schedule, hint = stringResource(R.string.settings_reminder_time_hint), onClick = { pickTime = true }) {
                    T(Format.time(context, s.reminderTime), size = TypeScale.body, weight = W700)
                }
                HDivider()
                SettingsRow(stringResource(R.string.settings_remind_default), R.drawable.ic_notifications) {
                    MonoSwitch(s.remindByDefault, { scope.launch { graph.settings.setRemindByDefault(it) } })
                }
                HDivider()
                SettingsRow(stringResource(R.string.settings_day_before_default), R.drawable.ic_event_upcoming) {
                    MonoSwitch(s.remindDayBeforeByDefault, { scope.launch { graph.settings.setRemindDayBeforeByDefault(it) } })
                }
                HDivider()
                ChoiceRow(stringResource(R.string.settings_follow_up), R.drawable.ic_repeat, hint = stringResource(R.string.settings_follow_up_hint)) {
                    for (h in listOf(0, 1, 2, 3, 4)) {
                        Chip(
                            if (h == 0) stringResource(R.string.off) else stringResource(R.string.hours_short, h),
                            s.followUpHours == h,
                            { scope.launch { graph.settings.setFollowUpHours(h) } },
                            compact = true,
                        )
                    }
                }
            }

            SectionLabel(stringResource(R.string.settings_data), Modifier.padding(top = Spacing.lg))
            Group {
                SettingsRow(stringResource(R.string.backup_export), R.drawable.ic_upload, hint = stringResource(R.string.backup_export_hint), onClick = {
                    exportLauncher.launch("brainwave-${LocalDate.now()}.json")
                })
                HDivider()
                SettingsRow(stringResource(R.string.backup_import), R.drawable.ic_download, hint = stringResource(R.string.backup_import_hint), onClick = {
                    importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                })
                HDivider()
                SettingsRow(stringResource(R.string.import_clipboard), R.drawable.ic_content_paste, hint = stringResource(R.string.import_clipboard_hint), onClick = {
                    parse(clipboardText(context))
                })
                HDivider()
                SettingsRow(stringResource(R.string.trash), R.drawable.ic_delete, onClick = onTrash) {
                    AppIcon(R.drawable.ic_chevron_right, color = c.textFaint, size = 20.dp)
                }
            }

            T(
                stringResource(R.string.settings_footer, BuildConfig.VERSION_NAME),
                Modifier.fillMaxWidth().padding(top = Spacing.xl),
                size = TypeScale.caption,
                color = c.textFaint,
                align = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }

    if (pickTime) {
        BwTimePicker(s.reminderTime, onPick = { scope.launch { graph.settings.setReminderTime(it) } }, onDismiss = { pickTime = false })
    }
    importData?.let { data ->
        ImportSheet(data, onDismiss = { importData = null })
    }
}

/** A label row with a wrapping row of compact chips below it. */
@Composable
private fun ChoiceRow(label: String, icon: Int, hint: String? = null, chips: @Composable () -> Unit) {
    Column(Modifier.padding(bottom = Spacing.md)) {
        SettingsRow(label, icon, hint = hint)
        FlowRow(
            Modifier.padding(start = 48.dp, end = Spacing.lg),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) { chips() }
    }
}

@Composable
private fun ImportSheet(data: ImportData, onDismiss: () -> Unit) {
    val graph = LocalGraph.current
    val snackbar = LocalSnackbar.current
    val c = LocalPalette.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(ImportMode.MERGE) }
    val done = stringResource(R.string.import_done)
    BwBottomSheet(onDismiss = onDismiss) { requestDismiss ->
        SheetHeader(
            title = stringResource(if (data.source == ImportData.Source.JUSTNOTES) R.string.import_title_justnotes else R.string.import_title),
            onCancel = requestDismiss,
            saveLabel = stringResource(R.string.action_import),
            saveEnabled = true,
            onSave = {
                graph.appScope.launch {
                    graph.backup.apply(data, mode)
                    graph.rescheduleAll()
                    snackbar.show(done)
                }
                onDismiss()
            },
        )
        T(
            stringResource(R.string.import_summary, data.notes.size, data.ideas.size, data.thoughts.size, data.tasks.size),
            size = TypeScale.body,
            lineHeight = 23.sp,
        )
        SectionLabel(stringResource(R.string.import_mode), Modifier.padding(top = Spacing.lg, bottom = Spacing.sm))
        Group {
            ModeRow(stringResource(R.string.import_merge), stringResource(R.string.import_merge_hint), mode == ImportMode.MERGE) { mode = ImportMode.MERGE }
            HDivider()
            ModeRow(stringResource(R.string.import_replace), stringResource(R.string.import_replace_hint), mode == ImportMode.REPLACE, destructive = true) { mode = ImportMode.REPLACE }
        }
        if (mode == ImportMode.REPLACE) {
            T(stringResource(R.string.import_replace_warning), Modifier.padding(top = Spacing.sm), size = TypeScale.label, color = c.destructive)
        }
    }
}

@Composable
private fun ModeRow(label: String, hint: String, selected: Boolean, destructive: Boolean = false, onClick: () -> Unit) {
    SettingsRow(label, if (selected) R.drawable.ic_radio_checked else R.drawable.ic_circle, hint = hint, destructive = destructive && selected, onClick = onClick)
}

private fun clipboardText(context: Context): String? {
    val cm = context.getSystemService(ClipboardManager::class.java) ?: return null
    return cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
}
