package com.jakld.brainwave.ui.screens.ideas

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.jakld.brainwave.AppGraph
import com.jakld.brainwave.R
import com.jakld.brainwave.data.db.IdeaWithCount
import com.jakld.brainwave.ui.AppSnackbarHost
import com.jakld.brainwave.ui.Format
import com.jakld.brainwave.ui.LocalHaptics
import com.jakld.brainwave.ui.LocalLaunch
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
import com.jakld.brainwave.ui.copyText
import com.jakld.brainwave.ui.graphViewModel
import com.jakld.brainwave.ui.isScrollingUp
import com.jakld.brainwave.ui.navigation.PendingAction
import com.jakld.brainwave.ui.theme.LocalPalette
import com.jakld.brainwave.ui.theme.Spacing
import com.jakld.brainwave.ui.theme.TypeScale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class IdeasUiState(val loading: Boolean = true, val ideas: List<IdeaWithCount> = emptyList())

class IdeasViewModel(private val graph: AppGraph) : ViewModel() {
    val state: StateFlow<IdeasUiState> = graph.ideas.active.map { IdeasUiState(false, it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), IdeasUiState())

    fun create(title: String, description: String, then: (String) -> Unit) = viewModelScope.launch {
        then(graph.ideas.save(null, title, description).id)
    }

    fun setPinned(id: String, pinned: Boolean) = viewModelScope.launch { graph.ideas.setPinned(id, pinned) }

    fun exportText(id: String, discardedHeading: String, then: (String) -> Unit) = viewModelScope.launch {
        graph.ideas.exportText(id, discardedHeading)?.let(then)
    }
    fun trash(id: String) = graph.appScope.launch { graph.ideas.trash(id) }
    fun restore(id: String) = graph.appScope.launch { graph.ideas.restore(id) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdeasScreen(onOpen: (String) -> Unit, onSearch: () -> Unit, onTrash: () -> Unit) {
    val vm = graphViewModel { IdeasViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    val snackbar = LocalSnackbar.current
    val haptics = LocalHaptics.current
    val launch = LocalLaunch.current
    val c = LocalPalette.current
    var creating by rememberSaveable { mutableStateOf(false) }

    // "New idea" from the app shortcut.
    val pending by launch.pending.collectAsStateWithLifecycle()
    LaunchedEffect(pending) {
        if (pending == PendingAction.NewIdea) {
            launch.consume()
            creating = true
        }
    }

    val trashed = stringResource(R.string.idea_trashed)
    val undo = stringResource(R.string.action_undo)
    val trash: (String) -> Unit = { id ->
        haptics.confirm()
        vm.trash(id)
        snackbar.show(trashed, undo) { vm.restore(id) }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        containerColor = c.bg,
        topBar = {
            BwTopBar(stringResource(R.string.tab_ideas), scrollBehavior = scroll) {
                BarIcon(R.drawable.ic_search, stringResource(R.string.action_search), onSearch)
                OverflowMenu(listOf(MenuItem(stringResource(R.string.trash), R.drawable.ic_delete) { onTrash() }))
            }
        },
        floatingActionButton = { BwFab(stringResource(R.string.action_new_idea), R.drawable.ic_add, list.isScrollingUp()) { creating = true } },
        snackbarHost = { AppSnackbarHost() },
    ) { padding ->
        when {
            state.loading -> Box(Modifier.fillMaxSize())
            state.ideas.isEmpty() -> EmptyState(
                stringResource(R.string.ideas_empty_title),
                Modifier.padding(padding),
                hint = stringResource(R.string.ideas_empty_hint),
                icon = R.drawable.ic_lightbulb,
            )
            else -> LazyColumn(
                state = list,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = padding.calculateTopPadding() + Spacing.sm, bottom = padding.calculateBottomPadding() + 88.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                val pinned = state.ideas.filter { it.pinned }
                val others = state.ideas.filterNot { it.pinned }
                if (pinned.isNotEmpty()) {
                    item(key = "h-pinned") { SectionLabel(stringResource(R.string.section_pinned), Modifier.widthCap().padding(top = Spacing.sm, bottom = Spacing.xs)) }
                    items(pinned, key = { it.id }) { IdeaRow(it, onOpen, trash, vm, Modifier.animateItem()) }
                    if (others.isNotEmpty()) {
                        item(key = "h-others") { SectionLabel(stringResource(R.string.section_other_ideas), Modifier.widthCap().padding(top = Spacing.md, bottom = Spacing.xs)) }
                    }
                }
                items(others, key = { it.id }) { IdeaRow(it, onOpen, trash, vm, Modifier.animateItem()) }
            }
        }
    }

    if (creating) {
        IdeaSheet(
            initialTitle = "",
            initialDescription = "",
            isNew = true,
            onDismiss = { creating = false },
            onSave = { t, d ->
                creating = false
                vm.create(t, d, onOpen)
            },
        )
    }
}

@Composable
private fun IdeaRow(idea: IdeaWithCount, onOpen: (String) -> Unit, onTrash: (String) -> Unit, vm: IdeasViewModel, modifier: Modifier) {
    val c = LocalPalette.current
    val haptics = LocalHaptics.current
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val discardedHeading = stringResource(R.string.export_discarded_heading)
    val copied = stringResource(R.string.copied)
    var menu by remember { mutableStateOf(false) }
    SwipeRow(modifier = modifier.widthCap(), end = SwipeAction(R.drawable.ic_delete, stringResource(R.string.action_delete), destructive = true) { onTrash(idea.id) }) {
        Box {
            BwCard(
                Modifier.fillMaxWidth().pressable(
                    onClickLabel = stringResource(R.string.action_open),
                    onLongClick = {
                        haptics.longPress()
                        menu = true
                    },
                ) { onOpen(idea.id) },
            ) {
                T(idea.title, size = TypeScale.body, weight = W700, maxLines = 2)
                if (idea.description.isNotBlank()) {
                    T(idea.description, Modifier.padding(top = Spacing.xs), size = TypeScale.label, color = c.textMuted, maxLines = 2, lineHeight = 20.sp)
                }
                Row(Modifier.padding(top = Spacing.sm), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    if (idea.pinned) AppIcon(R.drawable.ic_pin, color = c.textMuted, size = 14.dp, contentDescription = stringResource(R.string.section_pinned))
                    T(Format.relative(LocalContext.current, idea.updatedAt), size = TypeScale.caption, color = c.textFaint, modifier = Modifier.weight(1f))
                    val open = idea.openThoughtCount
                    PillTag(
                        pluralStringResource(R.plurals.thought_count, idea.thoughtCount, idea.thoughtCount) +
                            if (open < idea.thoughtCount) " · " + pluralStringResource(R.plurals.thought_open_count, open, open) else "",
                        style = if (idea.thoughtCount > 0) TagStyle.Tonal else TagStyle.Outline,
                        icon = R.drawable.ic_chat,
                    )
                }
            }
            BwDropdown(
                expanded = menu,
                onDismiss = { menu = false },
                items = listOf(
                    if (idea.pinned) MenuItem(stringResource(R.string.action_unpin), R.drawable.ic_pin_off) { vm.setPinned(idea.id, false) }
                    else MenuItem(stringResource(R.string.action_pin), R.drawable.ic_pin) { vm.setPinned(idea.id, true) },
                    MenuItem(stringResource(R.string.action_copy_text), R.drawable.ic_copy) {
                        vm.exportText(idea.id, discardedHeading) { if (copyText(context, idea.title, it)) snackbar.show(copied) }
                    },
                    MenuItem(stringResource(R.string.action_delete), R.drawable.ic_delete, destructive = true) { onTrash(idea.id) },
                ),
            )
        }
    }
}
