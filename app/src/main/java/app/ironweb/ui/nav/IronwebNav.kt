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
import app.ironweb.ui.home.HomeScreen
import app.ironweb.ui.home.HomeViewModel
import app.ironweb.ui.ironwebViewModel
import java.time.LocalDate

object Routes {
    const val TODAY = "today"
    const val WEEK = "week"
    const val MONTH = "month"
    const val PROGRESS = "progress"
    const val SETTINGS = "settings"
    const val DAY = "day/{epochDay}"
    const val EDITOR = "editor/{blockId}?date={epochDay}"

    fun day(epochDay: Long) = "day/$epochDay"
    fun editor(blockId: Long, epochDay: Long) = "editor/$blockId?date=$epochDay"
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
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth < 600.dp) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                            topLevel.forEach { t ->
                                NavigationBarItem(
                                    selected = current == t.route,
                                    onClick = { go(t.route) },
                                    icon = { Icon(t.icon, contentDescription = null) },
                                    label = { Text(t.label) },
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
            ) { padding -> Graph(nav, padding) }
        } else {
            Row(Modifier.fillMaxSize()) {
                NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                    topLevel.forEach { t ->
                        NavigationRailItem(
                            selected = current == t.route,
                            onClick = { go(t.route) },
                            icon = { Icon(t.icon, contentDescription = null) },
                            label = { Text(t.label) },
                            colors = NavigationRailItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = ScaffoldDefaults.contentWindowInsets
                        .only(WindowInsetsSides.Vertical + WindowInsetsSides.End),
                ) { padding -> Graph(nav, padding) }
            }
        }
    }
}

@Composable
private fun Graph(nav: NavHostController, padding: PaddingValues) {
    Box(Modifier.fillMaxSize()) {
        RouteGraph(nav, padding)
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
private fun RouteGraph(nav: NavHostController, padding: PaddingValues) {
    NavHost(nav, startDestination = Routes.TODAY) {
        composable(Routes.TODAY) {
            val vm = ironwebViewModel { HomeViewModel(it.repository, it.settingsStore.settings) }
            HomeScreen(
                vm = vm,
                contentPadding = padding,
                onOpenBlock = { id, day -> nav.navigate(Routes.editor(id, day)) },
                onAddBlock = { day -> nav.navigate(Routes.editor(0, day)) },
            )
        }
        composable(Routes.WEEK) { Placeholder("Week", padding) }
        composable(Routes.MONTH) { Placeholder("Month", padding) }
        composable(Routes.PROGRESS) { Placeholder("Progress", padding) }
        composable(Routes.SETTINGS) { Placeholder("Settings", padding) }
        composable(Routes.DAY, listOf(navArgument("epochDay") { type = NavType.LongType })) {
            val day = LocalDate.ofEpochDay(it.arguments?.getLong("epochDay") ?: LocalDate.now().toEpochDay())
            Placeholder("Day $day", padding)
        }
        composable(
            Routes.EDITOR,
            listOf(
                navArgument("blockId") { type = NavType.LongType },
                navArgument("epochDay") { type = NavType.LongType; defaultValue = LocalDate.now().toEpochDay() },
            ),
        ) {
            val id = it.arguments?.getLong("blockId") ?: 0L
            Placeholder(if (id == 0L) "New block" else "Edit block", padding)
        }
    }
}

/** Stand-in for screens built by later tasks. */
@Composable
private fun Placeholder(title: String, padding: PaddingValues) {
    Box(
        Modifier
            .fillMaxSize()
            .padding(padding),
        contentAlignment = Alignment.Center,
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    }
}
