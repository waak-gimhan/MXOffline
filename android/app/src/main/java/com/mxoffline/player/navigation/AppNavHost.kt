package com.mxoffline.player.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mxoffline.player.feature.home.HomeScreen
import com.mxoffline.player.feature.library.LibraryScreen
import com.mxoffline.player.feature.movies.MoviesScreen
import com.mxoffline.player.feature.series.SeriesDetailScreen
import com.mxoffline.player.feature.series.SeriesScreen
import com.mxoffline.player.feature.settings.SettingsScreen
import kotlinx.coroutines.launch

@Composable
fun MxOfflineAppShell() {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val topLevelRoutes = remember { TopLevelDestination.entries.map { it.route }.toSet() }
    val showBottomBar = currentDestination?.route in topLevelRoutes

    fun navigateTopLevel(destination: TopLevelDestination) {
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun showPlayerPendingNotice(title: String) {
        coroutineScope.launch {
            snackbarHostState.showSnackbar("Selected \"$title\" — ExoPlayer opens in Phase 3")
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    TopLevelDestination.entries.forEach { destination ->
                        val selected = currentDestination?.hierarchy?.any {
                            it.route == destination.route
                        } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateTopLevel(destination) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                    contentDescription = destination.label,
                                )
                            },
                            label = { Text(destination.label) },
                            alwaysShowLabel = true,
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopLevelDestination.HOME.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(TopLevelDestination.HOME.route) {
                HomeScreen(
                    onNavigateToLibrary = { navigateTopLevel(TopLevelDestination.LIBRARY) },
                    onNavigateToMovies = { navigateTopLevel(TopLevelDestination.MOVIES) },
                    onNavigateToSeries = { navigateTopLevel(TopLevelDestination.SERIES) },
                    onOpenSeriesDetail = { seriesId ->
                        navController.navigate(AppRoutes.seriesDetail(seriesId))
                    },
                    onOpenMedia = { item -> showPlayerPendingNotice(item.title) },
                )
            }
            composable(TopLevelDestination.MOVIES.route) {
                MoviesScreen(
                    onNavigateToLibrary = { navigateTopLevel(TopLevelDestination.LIBRARY) },
                    onOpenMedia = { item -> showPlayerPendingNotice(item.title) },
                )
            }
            composable(TopLevelDestination.SERIES.route) {
                SeriesScreen(
                    onNavigateToLibrary = { navigateTopLevel(TopLevelDestination.LIBRARY) },
                    onOpenSeriesDetail = { seriesId ->
                        navController.navigate(AppRoutes.seriesDetail(seriesId))
                    },
                )
            }
            composable(
                route = AppRoutes.SERIES_DETAIL,
                arguments = listOf(navArgument("seriesId") { type = NavType.LongType }),
            ) {
                SeriesDetailScreen(
                    onBack = { navController.popBackStack() },
                    onPlayEpisode = { episode -> showPlayerPendingNotice(episode.title) },
                )
            }
            composable(TopLevelDestination.LIBRARY.route) {
                LibraryScreen(
                    onOpenMedia = { item -> showPlayerPendingNotice(item.title) },
                )
            }
            composable(TopLevelDestination.SETTINGS.route) {
                SettingsScreen()
            }
        }
    }
}
