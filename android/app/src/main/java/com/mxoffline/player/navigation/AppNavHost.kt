package com.mxoffline.player.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.mxoffline.player.feature.player.PlayerScreen
import com.mxoffline.player.feature.series.SeriesDetailScreen
import com.mxoffline.player.feature.series.SeriesScreen
import com.mxoffline.player.feature.settings.SettingsScreen

@Composable
fun MxOfflineAppShell(
    isInPipMode: Boolean = false,
    onPlayerVisibilityChanged: (Boolean) -> Unit = {},
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val topLevelRoutes = remember { TopLevelDestination.entries.map { it.route }.toSet() }
    val isPlayerRoute = currentDestination?.route == AppRoutes.PLAYER
    val showBottomBar = currentDestination?.route in topLevelRoutes && !isInPipMode

    LaunchedEffect(isPlayerRoute) {
        onPlayerVisibilityChanged(isPlayerRoute)
    }

    fun navigateTopLevel(destination: TopLevelDestination) {
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openPlayer(mediaFileId: Long) {
        navController.navigate(AppRoutes.player(mediaFileId))
    }

    Scaffold(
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
            modifier = if (isPlayerRoute) Modifier else Modifier.padding(innerPadding),
        ) {
            composable(TopLevelDestination.HOME.route) {
                HomeScreen(
                    onNavigateToLibrary = { navigateTopLevel(TopLevelDestination.LIBRARY) },
                    onNavigateToMovies = { navigateTopLevel(TopLevelDestination.MOVIES) },
                    onNavigateToSeries = { navigateTopLevel(TopLevelDestination.SERIES) },
                    onOpenSeriesDetail = { seriesId ->
                        navController.navigate(AppRoutes.seriesDetail(seriesId))
                    },
                    onOpenMedia = { item -> openPlayer(item.mediaFileId) },
                )
            }
            composable(TopLevelDestination.MOVIES.route) {
                MoviesScreen(
                    onNavigateToLibrary = { navigateTopLevel(TopLevelDestination.LIBRARY) },
                    onOpenMedia = { item -> openPlayer(item.mediaFileId) },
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
                    onPlayEpisode = { episode -> openPlayer(episode.mediaFileId) },
                )
            }
            composable(TopLevelDestination.LIBRARY.route) {
                LibraryScreen(
                    onOpenMedia = { item -> openPlayer(item.mediaFileId) },
                )
            }
            composable(TopLevelDestination.SETTINGS.route) {
                SettingsScreen()
            }
            composable(
                route = AppRoutes.PLAYER,
                arguments = listOf(navArgument("mediaFileId") { type = NavType.LongType }),
            ) {
                PlayerScreen(
                    isInPipMode = isInPipMode,
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }
}
