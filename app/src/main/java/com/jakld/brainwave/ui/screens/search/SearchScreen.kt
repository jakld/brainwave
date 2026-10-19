package com.jakld.brainwave.ui.screens.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.jakld.brainwave.AppGraph
import com.jakld.brainwave.R
import com.jakld.brainwave.data.db.IdeaEntity
import com.jakld.brainwave.data.db.NoteEntity
import com.jakld.brainwave.data.db.TaskEntity
import com.jakld.brainwave.domain.Markdown
import com.jakld.brainwave.ui.Format
import com.jakld.brainwave.ui.LocalLaunch
import com.jakld.brainwave.ui.components.AppIcon
import com.jakld.brainwave.ui.components.BarIcon
import com.jakld.brainwave.ui.components.BwCard
import com.jakld.brainwave.ui.components.EmptyState
import com.jakld.brainwave.ui.components.SectionLabel
import com.jakld.brainwave.ui.components.bwFieldColors
import com.jakld.brainwave.ui.components.pressable
import com.jakld.brainwave.ui.components.widthCap
import com.jakld.brainwave.ui.graphViewModel
import com.jakld.brainwave.ui.navigation.PendingAction
import com.jakld.brainwave.ui.screens.notes.NotesViewModel
import com.jakld.brainwave.ui.theme.LocalPalette
import com.jakld.brainwave.ui.theme.Palette
import com.jakld.brainwave.ui.theme.Radius
import com.jakld.brainwave.ui.theme.Spacing
import com.jakld.brainwave.ui.theme.TypeScale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

data class SearchResults(
    val query: String = "",
    val notes: List<NoteEntity> = emptyList(),
    val ideas: List<IdeaEntity> = emptyList(),
    val tasks: List<TaskEntity> = emptyList(),
) {
    val isEmpty get() = notes.isEmpty() && ideas.isEmpty() && tasks.isEmpty()
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(graph: AppGraph) : ViewModel() {
    val query = MutableStateFlow("")

    val results = query.debounce(150).flatMapLatest { q ->
        if (q.isBlank()) {
            flowOf(SearchResults(q))
        } else {
            combine(graph.notes.search(q), graph.ideas.search(q), graph.tasks.search(q)) { n, i, t -> SearchResults(q, n, i, t) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchResults())
}

/** One search over notes, ideas (incl. their thoughts) and tasks, grouped by type, matches highlighted. */
@Composable
fun SearchScreen(onBack: () -> Unit, onOpenNote: (String) -> Unit, onOpenIdea: (String) -> Unit, onOpenTask: (String) -> Unit) {
    val vm = graphViewModel { SearchViewModel(it) }
    val query by vm.query.collectAsStateWithLifecycle()
    val r by vm.results.collectAsStateWithLifecycle()
    val c = LocalPalette.current
    val context = LocalContext.current
    val launch = LocalLaunch.current
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) { focus.requestFocus() }

    Scaffold(
        containerColor = c.bg,
        topBar = {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = Spacing.xs, end = Spacing.lg, top = Spacing.sm, bottom = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BarIcon(R.drawable.ic_arrow_back, stringResource(R.string.action_back), onBack)
                OutlinedTextField(
                    value = query,
                    onValueChange = { vm.query.value = it },
                    modifier = Modifier.weight(1f).focusRequester(focus),
                    placeholder = { androidx.compose.material3.Text(stringResource(R.string.search_hint), color = c.textFaint) },
                    singleLine = true,
                    shape = RoundedCornerShape(Radius.pill),
                    leadingIcon = { AppIcon(R.drawable.ic_search, color = c.textMuted, size = 20.dp) },
                    trailingIcon = if (query.isNotEmpty()) {
                        { BarIcon(R.drawable.ic_close, stringResource(R.string.action_clear), { vm.query.value = "" }) }
                    } else {
                        null
                    },
                    textStyle = TextStyle(fontSize = TypeScale.body, color = c.text),
                    colors = bwFieldColors(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                )
            }
        },
    ) { padding ->
        when {
            query.isBlank() -> EmptyState(stringResource(R.string.search_start), Modifier.padding(padding), hint = stringResource(R.string.search_start_hint), icon = R.drawable.ic_search)
            r.query == query && r.isEmpty -> EmptyState(stringResource(R.string.search_none, query), Modifier.padding(padding), icon = R.drawable.ic_search)
            else -> LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + Spacing.xl),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                if (r.notes.isNotEmpty()) {
                    item(key = "h-notes") { SectionLabel("${stringResource(R.string.tab_notes)} · ${r.notes.size}", Modifier.widthCap().padding(top = Spacing.sm)) }
                    items(r.notes, key = { "n" + it.id }) { n ->
                        ResultCard(R.drawable.ic_notes, NotesViewModel.displayTitle(n).ifBlank { stringResource(R.string.untitled) }, Markdown.plain(n.content), query, c) { onOpenNote(n.id) }
                    }
                }
                if (r.ideas.isNotEmpty()) {
                    item(key = "h-ideas") { SectionLabel("${stringResource(R.string.tab_ideas)} · ${r.ideas.size}", Modifier.widthCap().padding(top = Spacing.md)) }
                    items(r.ideas, key = { "i" + it.id }) { i ->
                        ResultCard(R.drawable.ic_lightbulb, i.title, i.description, query, c) { onOpenIdea(i.id) }
                    }
                }
                if (r.tasks.isNotEmpty()) {
                    item(key = "h-tasks") { SectionLabel("${stringResource(R.string.tab_tasks)} · ${r.tasks.size}", Modifier.widthCap().padding(top = Spacing.md)) }
                    items(r.tasks, key = { "t" + it.id }) { t ->
                        val meta = listOfNotNull(
                            if (t.resolved) stringResource(R.string.section_completed) else null,
                            t.dueDate?.let { Format.due(context, it, java.time.LocalDate.now()) },
                        ).joinToString(" · ")
                        ResultCard(R.drawable.ic_task, t.title, listOf(meta, t.details).filter { it.isNotBlank() }.joinToString("\n"), query, c, strike = t.resolved) {
                            launch.pending.value = PendingAction.OpenTask(t.id)
                            onOpenTask(t.id)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultCard(icon: Int, title: String, body: String, query: String, c: Palette, strike: Boolean = false, onClick: () -> Unit) {
    BwCard(Modifier.widthCap().fillMaxWidth().pressable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            AppIcon(icon, color = c.textMuted, size = 18.dp)
            androidx.compose.material3.Text(
                highlight(title, query, c),
                style = TextStyle(fontSize = TypeScale.body, fontWeight = FontWeight.Bold, color = c.text, textDecoration = if (strike) TextDecoration.LineThrough else null),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val snippet = snippet(body, query)
        if (snippet.isNotBlank()) {
            androidx.compose.material3.Text(
                highlight(snippet, query, c),
                style = TextStyle(fontSize = TypeScale.label, lineHeight = 20.sp, color = c.textMuted),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = Spacing.xs),
            )
        }
    }
}

/** The part of [body] around the first match, so long notes show why they matched. */
private fun snippet(body: String, query: String): String {
    val q = query.trim()
    val i = body.indexOf(q, ignoreCase = true)
    if (q.isEmpty() || i < 60) return body
    val start = body.lastIndexOf(' ', i - 30).takeIf { it >= 0 } ?: (i - 30)
    return "…" + body.substring(start).trimStart()
}

private fun highlight(text: String, query: String, c: Palette): AnnotatedString = buildAnnotatedString {
    val q = query.trim()
    if (q.isEmpty()) {
        append(text)
        return@buildAnnotatedString
    }
    var pos = 0
    while (true) {
        val i = text.indexOf(q, pos, ignoreCase = true)
        if (i < 0) break
        append(text.substring(pos, i))
        withStyle(SpanStyle(background = c.chipSelected, color = c.text, fontWeight = FontWeight.Bold)) { append(text.substring(i, i + q.length)) }
        pos = i + q.length
    }
    append(text.substring(pos))
}
