package com.jakld.brainwave.ui.screens.trash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.jakld.brainwave.domain.Markdown
import com.jakld.brainwave.ui.AppSnackbarHost
import com.jakld.brainwave.ui.Format
import com.jakld.brainwave.ui.LocalSnackbar
import com.jakld.brainwave.ui.components.AppIcon
import com.jakld.brainwave.ui.components.BarIcon
import com.jakld.brainwave.ui.components.BwCard
import com.jakld.brainwave.ui.components.BwTopBar
import com.jakld.brainwave.ui.components.ConfirmDialog
import com.jakld.brainwave.ui.components.EmptyState
import com.jakld.brainwave.ui.components.T
import com.jakld.brainwave.ui.components.W700
import com.jakld.brainwave.ui.components.widthCap
import com.jakld.brainwave.ui.graphViewModel
import com.jakld.brainwave.ui.theme.LocalPalette
import com.jakld.brainwave.ui.theme.Spacing
import com.jakld.brainwave.ui.theme.TypeScale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant

enum class TrashKind { NOTE, IDEA, TASK }

data class TrashItem(val kind: TrashKind, val id: String, val title: String, val preview: String, val deletedAt: Instant)

class TrashViewModel(private val graph: AppGraph) : ViewModel() {
    val items = combine(graph.notes.trash, graph.ideas.trash, graph.tasks.trash) { n, i, t ->
        (
            n.map { TrashItem(TrashKind.NOTE, it.id, it.title, Markdown.plain(it.content), it.deletedAt!!) } +
                i.map { TrashItem(TrashKind.IDEA, it.id, it.title, it.description, it.deletedAt!!) } +
                t.map { TrashItem(TrashKind.TASK, it.id, it.title, it.details, it.deletedAt!!) }
            ).sortedByDescending { it.deletedAt }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun restore(item: TrashItem) = viewModelScope.launch {
        when (item.kind) {
            TrashKind.NOTE -> graph.notes.restore(item.id)
            TrashKind.IDEA -> graph.ideas.restore(item.id)
            TrashKind.TASK -> graph.tasks.restore(item.id)
        }
    }

    fun deleteForever(item: TrashItem) = viewModelScope.launch {
        when (item.kind) {
            TrashKind.NOTE -> graph.notes.deleteForever(item.id)
            TrashKind.IDEA -> graph.ideas.deleteForever(item.id)
            TrashKind.TASK -> graph.tasks.deleteForever(item.id)
        }
    }

    fun empty() = viewModelScope.launch { graph.trash.empty() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(onBack: () -> Unit) {
    val vm = graphViewModel { TrashViewModel(it) }
    val items by vm.items.collectAsStateWithLifecycle()
    val c = LocalPalette.current
    val snackbar = LocalSnackbar.current
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    var confirmEmpty by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<TrashItem?>(null) }
    val restoredMsg = stringResource(R.string.restored)

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        containerColor = c.bg,
        topBar = {
            BwTopBar(stringResource(R.string.trash), onBack = onBack, scrollBehavior = scroll) {
                if (!items.isNullOrEmpty()) BarIcon(R.drawable.ic_delete_sweep, stringResource(R.string.action_empty_trash), { confirmEmpty = true })
            }
        },
        snackbarHost = { AppSnackbarHost() },
    ) { padding ->
        val list = items ?: return@Scaffold
        if (list.isEmpty()) {
            EmptyState(stringResource(R.string.trash_empty_title), Modifier.padding(padding), hint = stringResource(R.string.trash_hint), icon = R.drawable.ic_delete)
            return@Scaffold
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = padding.calculateTopPadding() + Spacing.sm, bottom = padding.calculateBottomPadding() + Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            item(key = "hint") { T(stringResource(R.string.trash_hint), Modifier.widthCap().padding(bottom = Spacing.sm), size = TypeScale.label, color = c.textMuted) }
            items(list, key = { it.kind.name + it.id }) { item ->
                BwCard(Modifier.widthCap().animateItem()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        AppIcon(
                            when (item.kind) {
                                TrashKind.NOTE -> R.drawable.ic_notes
                                TrashKind.IDEA -> R.drawable.ic_lightbulb
                                TrashKind.TASK -> R.drawable.ic_task
                            },
                            color = c.textMuted,
                            size = 18.dp,
                        )
                        Column(Modifier.weight(1f)) {
                            T(item.title.ifBlank { stringResource(R.string.untitled) }, size = TypeScale.body, weight = W700, maxLines = 1)
                            if (item.preview.isNotBlank()) T(item.preview, size = TypeScale.label, color = c.textMuted, maxLines = 2, lineHeight = 19.sp)
                            T(stringResource(R.string.deleted_at, Format.relative(LocalContext.current, item.deletedAt, midSentence = true)), size = TypeScale.caption, color = c.textFaint)
                        }
                        BarIcon(R.drawable.ic_restore, stringResource(R.string.action_restore), {
                            vm.restore(item)
                            snackbar.show(restoredMsg)
                        })
                        BarIcon(R.drawable.ic_delete_forever, stringResource(R.string.action_delete_forever), { confirmDelete = item })
                    }
                }
            }
        }
    }

    if (confirmEmpty) {
        ConfirmDialog(
            title = stringResource(R.string.empty_trash_title),
            message = stringResource(R.string.empty_trash_message),
            confirmLabel = stringResource(R.string.action_empty_trash),
            onConfirm = vm::empty,
            onDismiss = { confirmEmpty = false },
        )
    }
    confirmDelete?.let { item ->
        ConfirmDialog(
            title = stringResource(R.string.delete_forever_title),
            message = stringResource(R.string.delete_forever_message),
            confirmLabel = stringResource(R.string.action_delete_forever),
            onConfirm = { vm.deleteForever(item) },
            onDismiss = { confirmDelete = null },
        )
    }
}
