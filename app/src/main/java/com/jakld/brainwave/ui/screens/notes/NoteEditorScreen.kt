package com.jakld.brainwave.ui.screens.notes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewModelScope
import com.jakld.brainwave.AppGraph
import com.jakld.brainwave.R
import com.jakld.brainwave.data.db.NoteEntity
import com.jakld.brainwave.domain.Markdown
import com.jakld.brainwave.domain.newId
import com.jakld.brainwave.ui.AppSnackbarHost
import com.jakld.brainwave.ui.Format
import com.jakld.brainwave.ui.LocalHaptics
import com.jakld.brainwave.ui.LocalSnackbar
import com.jakld.brainwave.ui.components.BarIcon
import com.jakld.brainwave.ui.components.BwTopBar
import com.jakld.brainwave.ui.components.MarkdownView
import com.jakld.brainwave.ui.components.MenuItem
import com.jakld.brainwave.ui.components.OverflowMenu
import com.jakld.brainwave.ui.components.T
import com.jakld.brainwave.ui.components.plainFieldColors
import com.jakld.brainwave.ui.components.pressable
import com.jakld.brainwave.ui.components.topHairline
import com.jakld.brainwave.ui.components.widthCap
import com.jakld.brainwave.ui.graphViewModel
import com.jakld.brainwave.ui.shareText
import com.jakld.brainwave.ui.theme.LocalPalette
import com.jakld.brainwave.ui.theme.Spacing
import com.jakld.brainwave.ui.theme.TypeScale
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class NoteEditorViewModel(private val graph: AppGraph, initialId: String?) : ViewModel() {
    /** New notes get their id up front, so every autosave updates the same row. */
    val id: String = initialId ?: newId()
    val isNew = initialId == null

    var title by mutableStateOf(TextFieldValue(""))
    var content by mutableStateOf(TextFieldValue(""))
    var note by mutableStateOf<NoteEntity?>(null)
        private set
    var loaded by mutableStateOf(isNew)
        private set

    /** Preview renders Markdown (and makes checkboxes tappable); existing notes open in it. */
    var preview by mutableStateOf(false)

    private val saveLock = Mutex()
    private var discarded = false
    private var saved = "" to ""

    init {
        if (!isNew) {
            viewModelScope.launch {
                val n = graph.notes.get(id)
                if (n != null) {
                    title = TextFieldValue(n.title)
                    content = TextFieldValue(n.content, TextRange(n.content.length))
                    saved = n.title to n.content
                    preview = n.content.isNotBlank()
                }
                note = n
                loaded = true
                graph.notes.observe(id).collect { note = it }
            }
        }
    }

    val isBlank get() = title.text.isBlank() && content.text.isBlank()

    /** Saves if something changed. Runs on the app scope, so leaving the screen can't cut it off. */
    fun save() {
        if (!loaded || discarded || (title.text to content.text) == saved) return
        graph.appScope.launch { saveLock.withLock { saveNow() } }
    }

    /** Call with [saveLock] held. */
    private suspend fun saveNow() {
        val t = title.text
        val c = content.text
        if ((t to c) == saved) return
        if (t.isBlank() && c.isBlank() && note == null) return
        graph.notes.save(id, t, c)
        saved = t to c
    }

    fun onContentChange(v: TextFieldValue) {
        val cont = Markdown.continueList(content.text, v.text, v.selection.start)
        content = if (cont != null && v.selection.collapsed) TextFieldValue(cont.first, TextRange(cont.second)) else v
    }

    fun toggleLinePrefix(prefix: String) {
        val (text, cursor) = Markdown.toggleLinePrefix(content.text, content.selection.start, prefix)
        content = TextFieldValue(text, TextRange(cursor))
    }

    fun wrap(marker: String) {
        val (text, s, e) = Markdown.wrapSelection(content.text, content.selection.start, content.selection.end, marker)
        content = TextFieldValue(text, TextRange(s, e))
    }

    fun toggleCheck(line: Int) {
        val text = Markdown.toggleCheck(content.text, line)
        content = content.copy(text = text)
        save()
    }

    fun setPinned(p: Boolean) = graph.appScope.launch {
        saveLock.withLock {
            saveNow()
            graph.notes.setPinned(id, p)
        }
    }

    /** Moves the note to the trash. With [saveFirst], pending edits are saved so "Undo" brings back the latest text. */
    fun trash(saveFirst: Boolean = true) {
        discarded = true
        graph.appScope.launch {
            saveLock.withLock {
                if (saveFirst) saveNow()
                graph.notes.trash(id)
            }
        }
    }

    fun restore() = graph.appScope.launch { graph.notes.restore(id) }

    override fun onCleared() {
        save()
    }
}

@OptIn(ExperimentalMaterial3Api::class, FlowPreview::class)
@Composable
fun NoteEditorScreen(id: String?, onBack: () -> Unit) {
    val vm = graphViewModel(key = "note-$id") { NoteEditorViewModel(it, id) }
    val c = LocalPalette.current
    val snackbar = LocalSnackbar.current
    val haptics = LocalHaptics.current
    val context = LocalContext.current
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    val contentFocus = remember { FocusRequester() }
    var deleting by remember { mutableStateOf(false) }

    // Autosave half a second after typing stops.
    LaunchedEffect(vm) {
        snapshotFlow { vm.title.text to vm.content.text }.drop(1).debounce(500).collect { vm.save() }
    }
    // …and whenever the app goes to the background.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) vm.save() }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    // A new note starts with the keyboard on the body.
    LaunchedEffect(vm.isNew) { if (vm.isNew) contentFocus.requestFocus() }

    val discarded = stringResource(R.string.note_trashed)
    val emptyDiscarded = stringResource(R.string.note_empty_discarded)
    val undo = stringResource(R.string.action_undo)
    val back = {
        if (!deleting) {
            if (vm.isBlank && vm.note != null) {
                // Emptied an existing note: move it to the trash rather than keeping a blank card.
                vm.trash(saveFirst = false)
                snackbar.show(emptyDiscarded, undo) { vm.restore() }
            } else {
                vm.save()
            }
        }
        onBack()
    }
    BackHandler(onBack = back)

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        containerColor = c.bg,
        topBar = {
            BwTopBar("", onBack = back, scrollBehavior = scroll) {
                BarIcon(
                    if (vm.preview) R.drawable.ic_edit else R.drawable.ic_visibility,
                    stringResource(if (vm.preview) R.string.action_edit else R.string.action_preview),
                    onClick = {
                        vm.preview = !vm.preview
                        vm.save()
                    },
                )
                val pinned = vm.note?.pinned == true
                BarIcon(
                    if (pinned) R.drawable.ic_pin_filled else R.drawable.ic_pin,
                    stringResource(if (pinned) R.string.action_unpin else R.string.action_pin),
                    onClick = { vm.setPinned(!pinned) },
                    enabled = !vm.isBlank,
                )
                OverflowMenu(
                    listOf(
                        MenuItem(stringResource(R.string.action_share), R.drawable.ic_share) {
                            shareText(context, vm.title.text, Markdown.plain(vm.content.text))
                        },
                        MenuItem(stringResource(R.string.action_delete), R.drawable.ic_delete, destructive = true) {
                            haptics.confirm()
                            deleting = true
                            vm.trash()
                            snackbar.show(discarded, undo) { vm.restore() }
                            onBack()
                        },
                    ),
                )
            }
        },
        snackbarHost = { AppSnackbarHost() },
        bottomBar = {
            if (!vm.preview) FormatBar(vm)
        },
    ) { padding ->
        if (!vm.loaded) return@Scaffold
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .widthCap()
                .padding(horizontal = Spacing.xs),
        ) {
            val titleStyle = TextStyle(fontSize = TypeScale.title, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp, color = c.text)
            OutlinedTextField(
                value = vm.title,
                onValueChange = { vm.title = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { T(stringResource(R.string.hint_title), size = TypeScale.title, weight = FontWeight.ExtraBold, color = c.textFaint) },
                textStyle = titleStyle,
                colors = plainFieldColors(),
                readOnly = vm.preview,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
            )
            if (vm.preview) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 240.dp)
                        .pressable(onClickLabel = stringResource(R.string.action_edit)) {
                            vm.preview = false
                        }
                        .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
                ) {
                    if (vm.content.text.isBlank()) {
                        T(stringResource(R.string.hint_note), color = c.textFaint)
                    } else {
                        MarkdownView(vm.content.text, onToggle = { line ->
                            haptics.tick()
                            vm.toggleCheck(line)
                        })
                    }
                }
            } else {
                OutlinedTextField(
                    value = vm.content,
                    onValueChange = vm::onContentChange,
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 320.dp).focusRequester(contentFocus),
                    placeholder = { T(stringResource(R.string.hint_note), color = c.textFaint) },
                    textStyle = TextStyle(fontSize = TypeScale.body, lineHeight = 24.sp, color = c.text),
                    colors = plainFieldColors(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
            }
            vm.note?.let { n ->
                T(
                    stringResource(R.string.note_meta, Format.dateTime(n.createdAt), Format.relative(LocalContext.current, n.updatedAt, midSentence = true)),
                    modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.lg),
                    size = TypeScale.caption,
                    color = c.textFaint,
                )
            }
        }
    }
}

/** Formatting shortcuts above the keyboard. */
@Composable
private fun FormatBar(vm: NoteEditorViewModel) {
    val c = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .background(c.bar)
            .topHairline(c.border)
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        BarIcon(R.drawable.ic_checklist, stringResource(R.string.format_checklist), { vm.toggleLinePrefix("- [ ] ") })
        BarIcon(R.drawable.ic_list_bulleted, stringResource(R.string.format_list), { vm.toggleLinePrefix("- ") })
        BarIcon(R.drawable.ic_list_numbered, stringResource(R.string.format_numbered), { vm.toggleLinePrefix("1. ") })
        BarIcon(R.drawable.ic_title, stringResource(R.string.format_heading), { vm.toggleLinePrefix("## ") })
        BarIcon(R.drawable.ic_bold, stringResource(R.string.format_bold), { vm.wrap("**") })
        BarIcon(R.drawable.ic_italic, stringResource(R.string.format_italic), { vm.wrap("_") })
    }
}
