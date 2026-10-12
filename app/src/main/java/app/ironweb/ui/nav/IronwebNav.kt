package app.ironweb.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.ironweb.ui.components.IronIcons
import app.ironweb.ui.day.DayScreen
import app.ironweb.ui.day.DayViewModel
import app.ironweb.ui.editor.EditorScreen
import app.ironweb.ui.editor.EditorViewModel
import app.ironweb.ui.home.HomeScreen
import app.ironweb.ui.home.HomeViewModel
import app.ironweb.ui.ironwebViewModel
import app.ironweb.ui.links.LinksScreen
import app.ironweb.ui.links.LinksViewModel
import app.ironweb.ui.links.PlayerViewModel
import app.ironweb.ui.links.VideoPlayerRoute
import app.ironweb.ui.month.MonthScreen
import app.ironweb.ui.month.MonthViewModel
import app.ironweb.ui.week.WeekScreen
import app.ironweb.ui.week.WeekViewModel
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import java.time.LocalDate
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import app.ironweb.IronwebApp
import app.ironweb.ui.progress.ProgressScreen
import app.ironweb.ui.progress.ProgressText
import app.ironweb.ui.progress.ProgressViewModel
import app.ironweb.ui.settings.SettingsScreen
import app.ironweb.ui.settings.SettingsViewModel

object Routes {
    const val TODAY = "today"
    const val WEEK = "week"
    const val MONTH = "month"
    const val PROGRESS = "progress"
    const val SETTINGS = "settings"
    const val DAY = "day/{epochDay}"
    const val EDITOR = "editor/{blockId}?date={epochDay}&start={start}"
    const val LINKS = "links/{blockId}/{epochDay}"
    const val PLAYER = "player/{linkId}"

    fun day(epochDay: Long) = "day/$epochDay"

    /** [startMinute] prefills a new block's slot; null uses the editor's default. */
    fun editor(blockId: Long, epochDay: Long, startMinute: Int? = null) =
        "editor/$blockId?date=$epochDay" + (startMinute?.let { "&start=$it" } ?: "")

    fun links(blockId: Long, epochDay: Long) = "links/$blockId/$epochDay"
    fun player(linkId: Long) = "player/$linkId"

    fun hidesBars(route: String?) = route?.startsWith("editor/") == true || route?.startsWith("player/") == true
}

private data class TopLevel(val route: String, val label: String, val icon: ImageVector)

private val topLevel = listOf(
    TopLevel(Routes.TODAY, "Today", IronIcons.Today),
    TopLevel(Routes.WEEK, "Week", IronIcons.Week),
    TopLevel(Routes.MONTH, "Month", IronIcons.Month),
    TopLevel(Routes.PROGRESS, "Progress", IronIcons.Progress),
    TopLevel(Routes.SETTINGS, "Settings", IronIcons.Settings),
)

/** Bottom bar under 600dp width, navigation rail at 600dp and wider. */
@Composable
fun IronwebNav(nav: NavHostController = rememberNavController()) {
    val entry by nav.currentBackStackEntryAsState()
    val current = entry?.destination?.route
    val go: (String) -> Unit = { route ->
        nav.navigate(route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    val snackbar = remember { SnackbarHostState() }
    val container = (LocalContext.current.applicationContext as IronwebApp).container
    // Badge unlocks announce themselves on whichever screen is open.
    LaunchedEffect(container) {
        container.repository.newBadges.collect { snackbar.showSnackbar(ProgressText.unlockedMessage(it)) }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth < 600.dp) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbar) },
                bottomBar = {
                    if (!Routes.hidesBars(current)) Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                            topLevel.forEach { t ->
                                NavigationBarItem(
                                    selected = current == t.route,
                                    onClick = { go(t.route) },
                                    icon = { Icon(t.icon, contentDescription = null) },
                                    label = { NavLabel(t.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                )
                            }
                        }
                    }
                },
            ) { padding -> Graph(nav, padding, snackbar) }
        } else {
            Row(Modifier.fillMaxSize()) {
                if (!Routes.hidesBars(current)) NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                    topLevel.forEach { t ->
                        NavigationRailItem(
                            selected = current == t.route,
                            onClick = { go(t.route) },
                            icon = { Icon(t.icon, contentDescription = null) },
                            label = { NavLabel(t.label) },
                            colors = NavigationRailItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
                if (!Routes.hidesBars(current)) VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbar) },
                    contentWindowInsets = if (Routes.hidesBars(current)) ScaffoldDefaults.contentWindowInsets
                    else ScaffoldDefaults.contentWindowInsets.only(WindowInsetsSides.Vertical + WindowInsetsSides.End),
                ) { padding -> Graph(nav, padding, snackbar) }
            }
        }
    }
}

@Composable
private fun Graph(nav: NavHostController, padding: PaddingValues, snackbar: SnackbarHostState) {
    Box(Modifier.fillMaxSize()) {
        RouteGraph(nav, padding, snackbar)
        // Content scrolls edge to edge; keep the status bar legible over it.
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(MaterialTheme.colorScheme.background),
        )
    }
}

@Composable
private fun RouteGraph(nav: NavHostController, padding: PaddingValues, snackbar: SnackbarHostState) {
    NavHost(nav, startDestination = Routes.TODAY) {
        composable(Routes.TODAY) {
            val vm = ironwebViewModel { HomeViewModel(it.repository, it.settingsStore.settings) }
            HomeScreen(
                vm = vm,
                contentPadding = padding,
                onOpenBlock = { id, day -> nav.navigate(Routes.editor(id, day)) },
                onAddBlock = { day -> nav.navigate(Routes.editor(0, day)) },
                onOpenDay = { day -> nav.navigate(Routes.day(day)) },
                onOpenLinks = { id, day -> nav.navigate(Routes.links(id, day)) },
            )
        }
        composable(Routes.WEEK) {
            val vm = ironwebViewModel { WeekViewModel(it.repository, it.settingsStore.settings) }
            WeekScreen(vm = vm, contentPadding = padding, onOpenDay = { day -> nav.navigate(Routes.day(day)) })
        }
        composable(Routes.MONTH) {
            val vm = ironwebViewModel { MonthViewModel(it.repository, it.settingsStore.settings) }
            MonthScreen(vm = vm, contentPadding = padding, onOpenDay = { day -> nav.navigate(Routes.day(day)) })
        }
        composable(Routes.PROGRESS) {
            val vm = ironwebViewModel { ProgressViewModel(it.repository) }
            ProgressScreen(
                vm = vm,
                contentPadding = padding,
                onOpenToday = {
                    nav.navigate(Routes.TODAY) {
                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
            )
        }
        composable(Routes.SETTINGS) {
            val vm = ironwebViewModel {
                SettingsViewModel(
                    it.repository, it.settingsStore.settings, { t -> it.settingsStore.update(t) },
                    { it.reminderRescheduler.rescheduleAll() },
                )
            }
            SettingsScreen(vm = vm, snackbar = snackbar, contentPadding = padding)
        }
        composable(Routes.DAY, listOf(navArgument("epochDay") { type = NavType.LongType })) { entry ->
            val day = LocalDate.ofEpochDay(entry.arguments?.getLong("epochDay") ?: LocalDate.now().toEpochDay())
            val vm = ironwebViewModel { DayViewModel(it.repository, it.settingsStore.settings, day) }
            DayScreen(
                vm = vm,
                contentPadding = padding,
                onBack = { nav.popBackStack() },
                onOpenEditor = { id, epochDay, start -> nav.navigate(Routes.editor(id, epochDay, start)) },
                onOpenLinks = { id, epochDay -> nav.navigate(Routes.links(id, epochDay)) },
            )
        }
        composable(
            Routes.LINKS,
            listOf(navArgument("blockId") { type = NavType.LongType }, navArgument("epochDay") { type = NavType.LongType }),
        ) { entry ->
            val id = entry.arguments?.getLong("blockId") ?: 0L
            val day = entry.arguments?.getLong("epochDay") ?: LocalDate.now().toEpochDay()
            val vm = ironwebViewModel { LinksViewModel(it.repository, id) }
            LinksScreen(
                vm = vm,
                contentPadding = padding,
                onBack = { nav.popBackStack() },
                onPlay = { linkId -> nav.navigate(Routes.player(linkId)) },
                onEditBlock = { nav.navigate(Routes.editor(id, day)) },
            )
        }
        composable(Routes.PLAYER, listOf(navArgument("linkId") { type = NavType.LongType })) { entry ->
            val linkId = entry.arguments?.getLong("linkId") ?: 0L
            val vm = ironwebViewModel { PlayerViewModel(it.repository, linkId) }
            VideoPlayerRoute(vm = vm, contentPadding = padding, onBack = { nav.popBackStack() })
        }
        composable(
            Routes.EDITOR,
            listOf(
                navArgument("blockId") { type = NavType.LongType },
                navArgument("epochDay") { type = NavType.LongType; defaultValue = LocalDate.now().toEpochDay() },
                navArgument("start") { type = NavType.IntType; defaultValue = -1 },
            ),
        ) { entry ->
            val id = entry.arguments?.getLong("blockId") ?: 0L
            val day = LocalDate.ofEpochDay(entry.arguments?.getLong("epochDay") ?: LocalDate.now().toEpochDay())
            val start = entry.arguments?.getInt("start")?.takeIf { it >= 0 }
            val vm = ironwebViewModel { EditorViewModel(it.repository, it.settingsStore.settings, id, day, start) }
            EditorScreen(vm = vm, contentPadding = padding, onClose = { nav.popBackStack() })
        }
    }
}

/**
 * Nav labels stay on one line and never break inside a word: the label font scale is capped at 1.3x
 * (the icon + label pair has a fixed 64 to 80dp slot), and anything longer is ellipsized whole.
 */
@Composable
private fun NavLabel(text: String) {
    // Screen readers still get the full label from this Text (the item's icon has no description of its own).
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale = minOf(d.fontScale, 1.3f))) {
        Text(text, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}
