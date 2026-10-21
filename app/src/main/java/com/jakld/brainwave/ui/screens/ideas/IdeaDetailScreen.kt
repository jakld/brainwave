package com.jakld.brainwave.ui.screens.ideas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.material3.Text
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextDecoration
import com.jakld.brainwave.domain.IdeaExport
import com.jakld.brainwave.domain.Markdown
import com.jakld.brainwave.domain.ThoughtStatus
import com.jakld.brainwave.ui.components.PillTag
import com.jakld.brainwave.ui.components.TagStyle
import com.jakld.brainwave.ui.copyText
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.jakld.brainwave.AppGraph
import com.jakld.brainwave.R
import com.jakld.brainwave.data.db.IdeaEntity
import com.jakld.brainwave.data.db.ThoughtEntity
import com.jakld.brainwave.ui.AppSnackbarHost
import com.jakld.brainwave.ui.Format
import com.jakld.brainwave.ui.LocalHaptics
import com.jakld.brainwave.ui.LocalSnackbar
import com.jakld.brainwave.ui.components.AppIcon
import com.jakld.brainwave.ui.components.BarIcon
import com.jakld.brainwave.ui.components.BwBottomSheet
import com.jakld.brainwave.ui.components.BwCard
import com.jakld.brainwave.ui.components.BwDropdown
import com.jakld.brainwave.ui.components.BwTextField
import com.jakld.brainwave.ui.components.BwTopBar
import com.jakld.brainwave.ui.components.ConfirmDialog
import com.jakld.brainwave.ui.components.MenuItem
import com.jakld.brainwave.ui.components.OverflowMenu
import com.jakld.brainwave.ui.components.SectionLabel
import com.jakld.brainwave.ui.components.SheetHeader
import com.jakld.brainwave.ui.components.SwipeAction
import com.jakld.brainwave.ui.components.SwipeRow
import com.jakld.brainwave.ui.components.T
import com.jakld.brainwave.ui.components.W800
import com.jakld.brainwave.ui.components.bwFieldColors
import com.jakld.brainwave.ui.components.pressable
import com.jakld.brainwave.ui.components.topHairline
import com.jakld.brainwave.ui.components.widthCap
import com.jakld.brainwave.ui.graphViewModel
import com.jakld.brainwave.ui.shareText
import com.jakld.brainwave.ui.theme.LocalPalette
import com.jakld.brainwave.ui.theme.Radius
import com.jakld.brainwave.ui.theme.Spacing
import com.jakld.brainwave.ui.theme.TypeScale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class IdeaDetailState(val loading: Boolean = true, val idea: IdeaEntity? = null, val thoughts: List<ThoughtEntity> = emptyList())

class IdeaDetailViewModel(private val graph: AppGraph, val id: String) : ViewModel() {
    val state = combine(graph.ideas.observe(id), graph.ideas.thoughts(id)) { idea, thoughts -> IdeaDetailState(false, idea, thoughts) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), IdeaDetailState())

    fun save(title: String, description: String) = viewModelScope.launch { graph.ideas.save(id, title, description) }
    fun setPinned(p: Boolean) = viewModelScope.launch { graph.ideas.setPinned(id, p) }
    fun addThought(text: String) = viewModelScope.launch { graph.ideas.addThought(id, text) }
    fun editThought(thoughtId: String, text: String) = viewModelScope.launch { graph.ideas.editThought(thoughtId, text) }

    fun deleteThought(thoughtId: String, onDeleted: (ThoughtEntity) -> Unit) = viewModelScope.launch {
        graph.ideas.deleteThought(thoughtId)?.let(onDeleted)
    }

    fun restoreThought(t: ThoughtEntity) = graph.appScope.launch { graph.ideas.restoreThought(t) }
    fun trash() = graph.appScope.launch { graph.ideas.trash(id) }
    fun restore() = graph.appScope.launch { graph.ideas.restore(id) }

    /** Sets the status and reports the previous one, for the undo snackbar. */
    fun setStatus(thoughtId: String, status: ThoughtStatus, onChanged: (ThoughtStatus) -> Unit) = viewModelScope.launch {
        graph.ideas.setThoughtStatus(thoughtId, status)?.let(onChanged)
    }

    fun restoreStatus(thoughtId: String, status: ThoughtStatus) = graph.appScope.launch { graph.ideas.setThoughtStatus(thoughtId, status) }

    fun convert(discardedHeading: String, then: (String) -> Unit) = viewModelScope.launch {
        graph.ideas.convertToNote(id, graph.notes, discardedHeading)?.let(then)
    }

    fun exportText(idea: IdeaEntity, thoughts: List<ThoughtEntity>, discardedHeading: String) =
        IdeaExport.markdown(idea, thoughts, discardedHeading, withTitle = true)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdeaDetailScreen(id: String, onBack: () -> Unit, onOpenNote: (String) -> Unit) {
    val vm = graphViewModel(key = "idea-$id") { IdeaDetailViewModel(it, id) }
    val state by vm.state.collectAsStateWithLifecycle()
    val c = LocalPalette.current
    val snackbar = LocalSnackbar.current
    val haptics = LocalHaptics.current
    val context = LocalContext.current
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    val list = rememberLazyListState()
    var editing by rememberSaveable { mutableStateOf(false) }
    var editThought by remember { mutableStateOf<ThoughtEntity?>(null) }
    var confirmConvert by remember { mutableStateOf(false) }

    // Leaving happens once, whether from Back, delete, convert or the idea vanishing.
    var gone by remember { mutableStateOf(false) }
    val leave = {
        if (!gone) {
            gone = true
            onBack()
        }
    }
    val idea = state.idea
    // Opened from a stale link, or deleted elsewhere.
    LaunchedEffect(state.loading, idea) { if (!state.loading && (idea == null || idea.deletedAt != null)) leave() }
    if (idea == null) return

    // Keep the newest thought in view.
    LaunchedEffect(state.thoughts.size) { if (state.thoughts.isNotEmpty()) list.animateScrollToItem(state.thoughts.size + 1) }

    val undo = stringResource(R.string.action_undo)
    val trashed = stringResource(R.string.idea_trashed)
    val discardedHeading = stringResource(R.string.export_discarded_heading)
    val copied = stringResource(R.string.copied)
    val statusMessages = mapOf(
        ThoughtStatus.OPEN to stringResource(R.string.thought_reopened),
        ThoughtStatus.DONE to stringResource(R.string.thought_done),
        ThoughtStatus.DISCARDED to stringResource(R.string.thought_discarded),
    )
    val setStatus: (ThoughtEntity, ThoughtStatus) -> Unit = { t, status ->
        haptics.tick()
        vm.setStatus(t.id, status) { previous -> snackbar.show(statusMessages.getValue(status), undo) { vm.restoreStatus(t.id, previous) } }
    }
    val thoughtDeleted = stringResource(R.string.thought_deleted)
    val deleteThought: (ThoughtEntity) -> Unit = { t ->
        haptics.confirm()
        vm.deleteThought(t.id) { snackbar.show(thoughtDeleted, undo) { vm.restoreThought(it) } }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        containerColor = c.bg,
        topBar = {
            BwTopBar("", onBack = leave, scrollBehavior = scroll) {
                BarIcon(
                    if (idea.pinned) R.drawable.ic_pin_filled else R.drawable.ic_pin,
                    stringResource(if (idea.pinned) R.string.action_unpin else R.string.action_pin),
                    onClick = { vm.setPinned(!idea.pinned) },
                )
                OverflowMenu(
                    listOf(
                        MenuItem(stringResource(R.string.action_edit), R.drawable.ic_edit) { editing = true },
                        MenuItem(stringResource(R.string.action_copy_text), R.drawable.ic_copy) {
                            if (copyText(context, idea.title, vm.exportText(idea, state.thoughts, discardedHeading))) snackbar.show(copied)
                        },
                        MenuItem(stringResource(R.string.action_share), R.drawable.ic_share) {
                            shareText(context, idea.title, Markdown.plain(vm.exportText(idea, state.thoughts, discardedHeading)))
                        },
                        MenuItem(stringResource(R.string.action_convert_to_note), R.drawable.ic_notes) { confirmConvert = true },
                        MenuItem(stringResource(R.string.action_delete), R.drawable.ic_delete, destructive = true) {
                            haptics.confirm()
                            vm.trash()
                            snackbar.show(trashed, undo) { vm.restore() }
                            leave()
                        },
                    ),
                )
            }
        },
        bottomBar = { Composer(onSend = { vm.addThought(it); haptics.tick() }) },
        snackbarHost = { AppSnackbarHost() },
    ) { padding ->
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            item(key = "header") {
                BwCard(Modifier.widthCap().pressable(onClickLabel = stringResource(R.string.action_edit)) { editing = true }) {
                    T(idea.title, size = TypeScale.title, weight = W800, letterSpacing = (-0.3).sp, lineHeight = 28.sp)
                    if (idea.description.isNotBlank()) {
                        T(idea.description, Modifier.padding(top = Spacing.sm), size = TypeScale.body, color = c.textMuted, lineHeight = 23.sp)
                    }
                    T(
                        stringResource(R.string.created_at, Format.dateTime(idea.createdAt)),
                        Modifier.padding(top = Spacing.md),
                        size = TypeScale.caption,
                        color = c.textFaint,
                    )
                }
            }
            item(key = "label") {
                val open = state.thoughts.count { it.status == ThoughtStatus.OPEN }
                SectionLabel(
                    pluralStringResource(R.plurals.thought_count, state.thoughts.size, state.thoughts.size) +
                        if (open < state.thoughts.size) " · " + pluralStringResource(R.plurals.thought_open_count, open, open) else "",
                    Modifier.widthCap().padding(top = Spacing.lg, bottom = Spacing.xs),
                )
            }
            if (state.thoughts.isEmpty()) {
                item(key = "empty") {
                    T(stringResource(R.string.thoughts_empty), Modifier.widthCap().padding(vertical = Spacing.sm), size = TypeScale.label, color = c.textMuted, lineHeight = 21.sp)
                }
            }
            items(state.thoughts, key = { it.id }) { t ->
                ThoughtRow(
                    t,
                    onEdit = { editThought = t },
                    onDelete = { deleteThought(t) },
                    onStatus = { status -> setStatus(t, status) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }

    if (editing) {
        IdeaSheet(idea.title, idea.description, isNew = false, onDismiss = { editing = false }, onSave = { t, d ->
            editing = false
            vm.save(t, d)
        })
    }
    editThought?.let { t ->
        ThoughtSheet(t.text, onDismiss = { editThought = null }, onSave = {
            editThought = null
            vm.editThought(t.id, it)
        })
    }
    if (confirmConvert) {
        ConfirmDialog(
            title = stringResource(R.string.convert_title),
            message = stringResource(R.string.convert_message),
            confirmLabel = stringResource(R.string.action_convert),
            destructive = false,
            onConfirm = {
                vm.convert(discardedHeading) { noteId ->
                    gone = true
                    onOpenNote(noteId)
                }
            },
            onDismiss = { confirmConvert = false },
        )
    }
}

/** A thought in the timeline. Done ones are struck through, discarded ones faded; both keep their place. */
@Composable
private fun ThoughtRow(t: ThoughtEntity, onEdit: () -> Unit, onDelete: () -> Unit, onStatus: (ThoughtStatus) -> Unit, modifier: Modifier) {
    val c = LocalPalette.current
    val haptics = LocalHaptics.current
    var menu by remember { mutableStateOf(false) }
    val done = t.status == ThoughtStatus.DONE
    val discarded = t.status == ThoughtStatus.DISCARDED
    SwipeRow(
        modifier.widthCap(),
        start = if (t.status == ThoughtStatus.OPEN) {
            SwipeAction(R.drawable.ic_check, stringResource(R.string.thought_mark_done)) { onStatus(ThoughtStatus.DONE) }
        } else {
            SwipeAction(R.drawable.ic_undo, stringResource(R.string.thought_reopen)) { onStatus(ThoughtStatus.OPEN) }
        },
        end = SwipeAction(R.drawable.ic_delete, stringResource(R.string.action_delete), destructive = true, onSwipe = onDelete),
    ) {
        Box {
            BwCard(
                Modifier.fillMaxWidth().pressable(onClickLabel = stringResource(R.string.action_edit), onLongClick = {
                    haptics.longPress()
                    menu = true
                }, onClick = onEdit),
                padding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.md),
            ) {
                Text(
                    t.text,
                    modifier = Modifier.alpha(if (discarded) 0.6f else 1f),
                    style = TextStyle(
                        fontSize = TypeScale.body,
                        lineHeight = 23.sp,
                        color = when {
                            discarded -> c.textFaint
                            done -> c.textMuted
                            else -> c.text
                        },
                        textDecoration = if (done) TextDecoration.LineThrough else null,
                    ),
                )
                // A status change also bumps updatedAt; only real text edits count as "edited".
                val edited = t.updatedAt.isAfter(t.createdAt.plusSeconds(60)) && t.updatedAt != t.statusChangedAt
                Row(Modifier.padding(top = Spacing.xs), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    T(
                        Format.relative(LocalContext.current, t.createdAt) + if (edited) " · " + stringResource(R.string.edited) else "",
                        size = TypeScale.caption,
                        color = c.textFaint,
                    )
                    when (t.status) {
                        ThoughtStatus.DONE -> PillTag(stringResource(R.string.status_done), style = TagStyle.Tonal, icon = R.drawable.ic_check)
                        ThoughtStatus.DISCARDED -> PillTag(stringResource(R.string.status_discarded), style = TagStyle.Outline, icon = R.drawable.ic_block)
                        ThoughtStatus.OPEN -> Unit
                    }
                }
            }
            BwDropdown(
                expanded = menu,
                onDismiss = { menu = false },
                items = listOfNotNull(
                    if (t.status != ThoughtStatus.DONE) MenuItem(stringResource(R.string.thought_mark_done), R.drawable.ic_check) { onStatus(ThoughtStatus.DONE) } else null,
                    if (t.status != ThoughtStatus.DISCARDED) MenuItem(stringResource(R.string.thought_discard), R.drawable.ic_block) { onStatus(ThoughtStatus.DISCARDED) } else null,
                    if (t.status != ThoughtStatus.OPEN) MenuItem(stringResource(R.string.thought_reopen), R.drawable.ic_undo) { onStatus(ThoughtStatus.OPEN) } else null,
                    MenuItem(stringResource(R.string.action_edit), R.drawable.ic_edit, onClick = onEdit),
                    MenuItem(stringResource(R.string.action_delete), R.drawable.ic_delete, destructive = true, onClick = onDelete),
                ),
            )
        }
    }
}

/** Chat-style input pinned above the keyboard: add a thought without opening a dialog. */
@Composable
private fun Composer(onSend: (String) -> Unit) {
    val c = LocalPalette.current
    var text by rememberSaveable { mutableStateOf("") }
    val send = {
        if (text.isNotBlank()) {
            onSend(text)
            text = ""
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .background(c.bar)
            .topHairline(c.border)
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f),
            placeholder = { T(stringResource(R.string.hint_thought), color = c.textFaint) },
            maxLines = 6,
            shape = RoundedCornerShape(Radius.xl),
            textStyle = TextStyle(fontSize = TypeScale.body, color = c.text),
            colors = bwFieldColors(),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        val enabled = text.isNotBlank()
        IconButton(
            onClick = send,
            enabled = enabled,
            modifier = Modifier.padding(bottom = 4.dp).size(48.dp).background(if (enabled) c.primary else c.disabled, CircleShape),
        ) {
            AppIcon(R.drawable.ic_send, color = if (enabled) c.onPrimary else c.textMuted, size = 22.dp, contentDescription = stringResource(R.string.action_add_thought))
        }
    }
}

@Composable
private fun ThoughtSheet(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    BwBottomSheet(onDismiss = onDismiss, dirty = text != initial) { requestDismiss ->
        SheetHeader(stringResource(R.string.thought_edit), onCancel = requestDismiss, onSave = { onSave(text) }, saveEnabled = text.isNotBlank())
        BwTextField(text, { text = it }, minLines = 3)
    }
}
