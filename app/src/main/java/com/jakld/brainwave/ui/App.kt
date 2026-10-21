package com.jakld.brainwave.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.SnackbarHostState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.jakld.brainwave.AppGraph
import com.jakld.brainwave.data.settings.Settings
import com.jakld.brainwave.data.settings.ThemeMode
import com.jakld.brainwave.ui.components.AppIcon
import com.jakld.brainwave.ui.components.T
import com.jakld.brainwave.ui.components.W600
import com.jakld.brainwave.ui.components.topHairline
import com.jakld.brainwave.ui.navigation.IdeaDetail
import com.jakld.brainwave.ui.navigation.IdeasList
import com.jakld.brainwave.ui.navigation.IdeasTab
import com.jakld.brainwave.ui.navigation.LaunchRequests
import com.jakld.brainwave.ui.navigation.NoteEditor
import com.jakld.brainwave.ui.navigation.NotesList
import com.jakld.brainwave.ui.navigation.NotesTab
import com.jakld.brainwave.ui.navigation.Search
import com.jakld.brainwave.ui.navigation.SettingsHome
import com.jakld.brainwave.ui.navigation.SettingsTab
import com.jakld.brainwave.ui.navigation.Tab
import com.jakld.brainwave.ui.navigation.TasksList
import com.jakld.brainwave.ui.navigation.TasksTab
import com.jakld.brainwave.ui.navigation.Trash
import com.jakld.brainwave.ui.screens.ideas.IdeaDetailScreen
import com.jakld.brainwave.ui.screens.ideas.IdeasScreen
import com.jakld.brainwave.ui.screens.notes.NoteEditorScreen
import com.jakld.brainwave.ui.screens.notes.NotesScreen
import com.jakld.brainwave.ui.screens.search.SearchScreen
import com.jakld.brainwave.ui.screens.settings.SettingsScreen
import com.jakld.brainwave.ui.screens.tasks.TasksScreen
import com.jakld.brainwave.ui.screens.trash.TrashScreen
import com.jakld.brainwave.ui.theme.BrainwaveTheme
import com.jakld.brainwave.ui.theme.LocalPalette
import com.jakld.brainwave.ui.theme.Radius

val LocalLaunch = staticCompositionLocalOf { LaunchRequests() }
val LocalSettings = staticCompositionLocalOf { Settings() }

@Composable
fun App(graph: AppGraph, launch: LaunchRequests, onReady: () -> Unit, onThemeApplied: (ThemeMode, Boolean) -> Unit) {
    val loaded by graph.settings.settings.collectAsStateWithLifecycle(initialValue = null)
    // The splash screen stays up until the settings are known, so the theme never flashes.
    val settings = loaded ?: return
    LaunchedEffect(Unit) { onReady() }
    val dark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    LaunchedEffect(settings.themeMode, dark) { onThemeApplied(settings.themeMode, dark) }

    BrainwaveTheme(dark) {
        val feedback = LocalHapticFeedback.current
        val hapticsOn by rememberUpdatedState(settings.haptics)
        val haptics = remember(feedback) { Haptics(feedback) { hapticsOn } }
        val scope = rememberCoroutineScope()
        val a11y = LocalAccessibilityManager.current
        val snackbar = remember(a11y) {
            Snackbar(SnackbarHostState(), scope) { ms, hasAction ->
                a11y?.calculateRecommendedTimeoutMillis(ms, containsIcons = false, containsText = true, containsControls = hasAction) ?: ms
            }
        }
        CompositionLocalProvider(
            LocalGraph provides graph,
            LocalSnackbar provides snackbar,
            LocalHaptics provides haptics,
            LocalLaunch provides launch,
            LocalSettings provides settings,
        ) {
            AppNavigation(launch)
        }
    }
}

private val tabRoots = listOf(NotesList::class, IdeasList::class, TasksList::class, SettingsHome::class)

@Composable
private fun AppNavigation(launch: LaunchRequests) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val dest = entry?.destination
    val showBar = dest == null || tabRoots.any { dest.hasRoute(it) }
    val c = LocalPalette.current

    val request by launch.navigation.collectAsStateWithLifecycle()
    LaunchedEffect(request) {
        val (tab, route) = request ?: return@LaunchedEffect
        launch.navigation.value = null
        nav.selectTab(tab)
        if (route != null) nav.navigate(route)
    }

    Scaffold(
        containerColor = c.bg,
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (showBar) {
                NavigationBar(containerColor = c.bar, modifier = Modifier.topHairline(c.border), tonalElevation = 0.dp) {
                    for (tab in Tab.entries) {
                        val selected = dest?.hierarchy?.any { it.hasRoute(tab.graph::class) } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (selected) nav.popBackStack(tab.start, inclusive = false) else nav.selectTab(tab)
                            },
                            icon = { AppIcon(if (selected) tab.iconSelected else tab.icon, color = if (selected) c.text else c.textFaint, size = 24.dp) },
                            label = { T(stringResource(tab.label), size = 11.sp, weight = W600, color = if (selected) c.text else c.textFaint) },
                            colors = NavigationBarItemDefaults.colors(indicatorColor = c.chipSelected),
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = NotesTab,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
            enterTransition = { fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 12 } },
            exitTransition = { fadeOut(tween(160)) },
            popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = { fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { it / 12 } },
        ) {
            navigation<NotesTab>(startDestination = NotesList) {
                composable<NotesList>(enterTransition = { tabEnter() }, exitTransition = { tabExit() }) {
                    NotesScreen(onOpen = { nav.navigate(NoteEditor(it)) }, onSearch = { nav.navigate(Search) }, onTrash = { nav.navigate(Trash) })
                }
                composable<NoteEditor> { NoteEditorScreen(id = it.toRoute<NoteEditor>().id, onBack = { nav.popBackStack() }) }
            }
            navigation<IdeasTab>(startDestination = IdeasList) {
                composable<IdeasList>(enterTransition = { tabEnter() }, exitTransition = { tabExit() }) {
                    IdeasScreen(onOpen = { nav.navigate(IdeaDetail(it)) }, onSearch = { nav.navigate(Search) }, onTrash = { nav.navigate(Trash) })
                }
                composable<IdeaDetail> {
                    IdeaDetailScreen(
                        id = it.toRoute<IdeaDetail>().id,
                        onBack = { nav.popBackStack() },
                        onOpenNote = { noteId ->
                            nav.popBackStack()
                            nav.selectTab(Tab.NOTES)
                            nav.navigate(NoteEditor(noteId))
                        },
                    )
                }
            }
            navigation<TasksTab>(startDestination = TasksList) {
                composable<TasksList>(enterTransition = { tabEnter() }, exitTransition = { tabExit() }) {
                    TasksScreen(onSearch = { nav.navigate(Search) }, onTrash = { nav.navigate(Trash) })
                }
            }
            navigation<SettingsTab>(startDestination = SettingsHome) {
                composable<SettingsHome>(enterTransition = { tabEnter() }, exitTransition = { tabExit() }) {
                    SettingsScreen(onTrash = { nav.navigate(Trash) })
                }
            }
            composable<Search> {
                SearchScreen(
                    onBack = { nav.popBackStack() },
                    onOpenNote = { nav.popBackStack(); nav.selectTab(Tab.NOTES); nav.navigate(NoteEditor(it)) },
                    onOpenIdea = { nav.popBackStack(); nav.selectTab(Tab.IDEAS); nav.navigate(IdeaDetail(it)) },
                    onOpenTask = { nav.popBackStack(); nav.selectTab(Tab.TASKS) },
                )
            }
            composable<Trash> { TrashScreen(onBack = { nav.popBackStack() }) }
        }
    }
}

private fun tabEnter(): EnterTransition = fadeIn(tween(180))
private fun tabExit(): ExitTransition = fadeOut(tween(120))

/** Switches tab, keeping each tab's back stack (the standard bottom navigation pattern). */
private fun NavHostController.selectTab(tab: Tab) {
    navigate(tab.graph) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** The app-wide snackbar, in the easy-total toast look; put into each screen's Scaffold so FABs move up. */
@Composable
fun AppSnackbarHost() {
    val c = LocalPalette.current
    SnackbarHost(LocalSnackbar.current.host) { data ->
        Snackbar(
            snackbarData = data,
            shape = RoundedCornerShape(Radius.md),
            containerColor = c.strong,
            contentColor = c.onStrong,
            actionColor = c.onStrong,
            actionContentColor = c.onStrong,
            dismissActionContentColor = c.onStrong,
        )
    }
}
