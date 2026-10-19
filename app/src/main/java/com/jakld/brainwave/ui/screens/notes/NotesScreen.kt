package com.jakld.brainwave.ui.screens.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.jakld.brainwave.AppGraph
import com.jakld.brainwave.R
import com.jakld.brainwave.data.db.NoteEntity
import com.jakld.brainwave.data.settings.NoteSort
import com.jakld.brainwave.domain.Markdown
import com.jakld.brainwave.ui.AppSnackbarHost
import com.jakld.brainwave.ui.Format
import com.jakld.brainwave.ui.LocalHaptics
import com.jakld.brainwave.ui.LocalSnackbar
import com.jakld.brainwave.ui.components.AppIcon
import com.jakld.brainwave.ui.components.BarIcon
import com.jakld.brainwave.ui.components.BwCard
import com.jakld.brainwave.ui.components.BwDropdown
import com.jakld.brainwave.ui.components.BwFab
import com.jakld.brainwave.ui.components.BwTopBar
import com.jakld.brainwave.ui.components.EmptyState
import com.jakld.brainwave.ui.components.MenuItem
import com.jakld.brainwave.ui.components.OverflowMenu
import com.jakld.brainwave.ui.components.PillTag
import com.jakld.brainwave.ui.components.SectionLabel
import com.jakld.brainwave.ui.components.SwipeAction
import com.jakld.brainwave.ui.components.SwipeRow
import com.jakld.brainwave.ui.components.T
import com.jakld.brainwave.ui.components.TagStyle
import com.jakld.brainwave.ui.components.W700
import com.jakld.brainwave.ui.components.pressable
import com.jakld.brainwave.ui.components.widthCap
import com.jakld.brainwave.ui.graphViewModel
import com.jakld.brainwave.ui.isScrollingUp
import com.jakld.brainwave.ui.shareText
import com.jakld.brainwave.ui.theme.LocalPalette
import com.jakld.brainwave.ui.theme.Spacing
import com.jakld.brainwave.ui.theme.TypeScale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NotesUiState(val loading: Boolean = true, val pinned: List<NoteEntity> = emptyList(), val others: List<NoteEntity> = emptyList(), val sort: NoteSort = NoteSort.UPDATED) {
    val isEmpty get() = pinned.isEmpty() && others.isEmpty()
}

class NotesViewModel(private val graph: AppGraph) : ViewModel() {
    val state: StateFlow<NotesUiState> = combine(graph.notes.active, graph.settings.settings) { notes, s ->
        val sorted = when (s.noteSort) {
            NoteSort.UPDATED -> notes.sortedByDescending { it.updatedAt }
            NoteSort.CREATED -> notes.sortedByDescending { it.createdAt }
            NoteSort.TITLE -> notes.sortedBy { displayTitle(it).lowercase() }
        }
        val (pinned, others) = sorted.partition { it.pinned }
        NotesUiState(loading = false, pinned = pinned, others = others, sort = s.noteSort)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotesUiState())

    fun setSort(s: NoteSort) = viewModelScope.launch { graph.settings.setNoteSort(s) }
    fun setPinned(id: String, pinned: Boolean) = viewModelScope.launch { graph.notes.setPinned(id, pinned) }
    fun duplicate(id: String) = viewModelScope.launch { graph.notes.duplicate(id) }
    fun trash(id: String) = graph.appScope.launch { graph.notes.trash(id) }
    fun restore(id: String) = graph.appScope.launch { graph.notes.restore(id) }

    companion object {
        /** The title, or the first line of the content for untitled notes. */
        fun displayTitle(n: NoteEntity): String = n.title.ifBlank { Markdown.plain(n.content).lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(onOpen: (String?) -> Unit, onSearch: () -> Unit, onTrash: () -> Unit) {
    val vm = graphViewModel { NotesViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    val snackbar = LocalSnackbar.current
    val haptics = LocalHaptics.current
    val context = LocalContext.current
    val c = LocalPalette.current

    val deleted = stringResource(R.string.note_trashed)
    val undo = stringResource(R.string.action_undo)
    val trash: (NoteEntity) -> Unit = { n ->
        haptics.confirm()
        vm.trash(n.id)
        snackbar.show(deleted, undo) { vm.restore(n.id) }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        containerColor = c.bg,
        topBar = {
            BwTopBar(stringResource(R.string.tab_notes), scrollBehavior = scroll) {
                BarIcon(R.drawable.ic_search, stringResource(R.string.action_search), onSearch)
                OverflowMenu(
                    listOf(
                        sortItem(R.string.sort_updated, NoteSort.UPDATED, state.sort, vm::setSort),
                        sortItem(R.string.sort_created, NoteSort.CREATED, state.sort, vm::setSort),
                        sortItem(R.string.sort_title, NoteSort.TITLE, state.sort, vm::setSort),
                        MenuItem(stringResource(R.string.trash), R.drawable.ic_delete) { onTrash() },
                    ),
                )
            }
        },
        floatingActionButton = { BwFab(stringResource(R.string.action_new_note), R.drawable.ic_add, list.isScrollingUp()) { onOpen(null) } },
        snackbarHost = { AppSnackbarHost() },
    ) { padding ->
        when {
            state.loading -> Box(Modifier.fillMaxSize())
            state.isEmpty -> EmptyState(
                stringResource(R.string.notes_empty_title),
                Modifier.padding(padding),
                hint = stringResource(R.string.notes_empty_hint),
                icon = R.drawable.ic_notes,
            )
            else -> LazyColumn(
                state = list,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = padding.calculateTopPadding() + Spacing.sm, bottom = padding.calculateBottomPadding() + 88.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                if (state.pinned.isNotEmpty()) {
                    item(key = "h-pinned") { SectionLabel(stringResource(R.string.section_pinned), Modifier.widthCap().padding(top = Spacing.sm, bottom = Spacing.xs)) }
                    items(state.pinned, key = { it.id }) { n ->
                        NoteRow(n, onOpen = { onOpen(n.id) }, onTrash = { trash(n) }, vm = vm, onShare = { shareText(context, n.title, Markdown.plain(n.content)) }, modifier = Modifier.animateItem())
                    }
                    if (state.others.isNotEmpty()) {
                        item(key = "h-others") { SectionLabel(stringResource(R.string.section_other_notes), Modifier.widthCap().padding(top = Spacing.md, bottom = Spacing.xs)) }
                    }
                }
                items(state.others, key = { it.id }) { n ->
                    NoteRow(n, onOpen = { onOpen(n.id) }, onTrash = { trash(n) }, vm = vm, onShare = { shareText(context, n.title, Markdown.plain(n.content)) }, modifier = Modifier.animateItem())
                }
            }
        }
    }
}

@Composable
private fun sortItem(label: Int, sort: NoteSort, current: NoteSort, set: (NoteSort) -> Unit) =
    MenuItem(stringResource(label), if (sort == current) R.drawable.ic_check else R.drawable.ic_sort) { set(sort) }

@Composable
private fun NoteRow(n: NoteEntity, onOpen: () -> Unit, onTrash: () -> Unit, onShare: () -> Unit, vm: NotesViewModel, modifier: Modifier = Modifier) {
    var menu by remember { mutableStateOf(false) }
    val haptics = LocalHaptics.current
    SwipeRow(modifier = modifier.widthCap(), end = SwipeAction(R.drawable.ic_delete, stringResource(R.string.action_delete), destructive = true, onSwipe = onTrash)) {
        Box {
            NoteCard(
                n,
                Modifier.pressable(
                    onClickLabel = stringResource(R.string.action_open),
                    onLongClick = {
                        haptics.longPress()
                        menu = true
                    },
                    onClick = onOpen,
                ),
            )
            BwDropdown(
                expanded = menu,
                onDismiss = { menu = false },
                items = listOf(
                    if (n.pinned) MenuItem(stringResource(R.string.action_unpin), R.drawable.ic_pin_off) { vm.setPinned(n.id, false) }
                    else MenuItem(stringResource(R.string.action_pin), R.drawable.ic_pin) { vm.setPinned(n.id, true) },
                    MenuItem(stringResource(R.string.action_share), R.drawable.ic_share, onClick = onShare),
                    MenuItem(stringResource(R.string.action_duplicate), R.drawable.ic_copy) { vm.duplicate(n.id) },
                    MenuItem(stringResource(R.string.action_delete), R.drawable.ic_delete, destructive = true, onClick = onTrash),
                ),
            )
        }
    }
}

@Composable
fun NoteCard(n: NoteEntity, modifier: Modifier = Modifier) {
    val c = LocalPalette.current
    val title = NotesViewModel.displayTitle(n)
    val preview = remember(n.content, n.title) {
        val plain = Markdown.plain(n.content)
        // Untitled notes show their first line as the title; don't repeat it.
        if (n.title.isBlank()) plain.lineSequence().dropWhile { it.isBlank() }.drop(1).joinToString("\n").trim() else plain
    }
    val progress = remember(n.content) { Markdown.checklistProgress(n.content) }
    BwCard(modifier.fillMaxWidth()) {
        T(title.ifBlank { stringResource(R.string.untitled) }, size = TypeScale.body, weight = W700, maxLines = 2, color = if (title.isBlank()) c.textMuted else c.text)
        if (preview.isNotBlank()) {
            T(preview, modifier = Modifier.padding(top = Spacing.xs), size = TypeScale.label, color = c.textMuted, maxLines = 4, lineHeight = 20.sp)
        }
        Row(Modifier.padding(top = Spacing.sm), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (n.pinned) AppIcon(R.drawable.ic_pin, color = c.textMuted, size = 14.dp, contentDescription = stringResource(R.string.section_pinned))
            T(Format.relative(LocalContext.current, n.updatedAt), size = TypeScale.caption, color = c.textFaint, modifier = Modifier.weight(1f))
            progress?.let { (done, total) ->
                PillTag("$done/$total", style = if (done == total) TagStyle.Strong else TagStyle.Tonal, icon = R.drawable.ic_checklist)
            }
        }
    }
}
