package com.bodymetrics.app.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.bodymetrics.app.ui.AppViewModelProvider
import com.bodymetrics.app.ui.analytics.AnalyticsScreen
import com.bodymetrics.app.ui.ble.BleScaleScreen
import com.bodymetrics.app.ui.ble.ScaleSessionViewModel
import com.bodymetrics.app.ui.dashboard.DashboardScreen
import com.bodymetrics.app.ui.entry.EntryScreen
import com.bodymetrics.app.ui.history.HistoryScreen
import com.bodymetrics.app.ui.settings.SettingsScreen

private const val TRANSITION_MS = 260

/** Index of a bottom-navigation route in tab order, or null for non-tab screens. */
private fun tabIndex(route: String?): Int? {
    if (route == null) return null
    val index = BottomNavDestination.entries.indexOfFirst { it.route == route }
    return if (index >= 0) index else null
}

@Composable
fun BodyMetricsApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val currentRoute = currentDestination?.route

    val showBottomBar = currentDestination?.let { dest ->
        BottomNavDestination.entries.any { it.route == dest.route }
    } ?: false
    val showFab = showBottomBar && (currentRoute == BottomNavDestination.OVERVIEW.route ||
        currentRoute == BottomNavDestination.HISTORY.route)

    // Passive listening only while the app is in the foreground on a main tab.
    val scaleSession: ScaleSessionViewModel = viewModel(factory = AppViewModelProvider.Factory)
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    LaunchedEffect(currentRoute, lifecycleState) {
        if (lifecycleState.isAtLeast(Lifecycle.State.RESUMED) && showBottomBar) {
            scaleSession.startListening()
        } else {
            scaleSession.stopListening()
        }
    }
    LaunchedEffect(Unit) {
        scaleSession.savedMeasurementId.collect { id ->
            val route = navController.currentBackStackEntry?.destination?.route
            val onMainTab = route != null && BottomNavDestination.entries.any { it.route == route }
            if (onMainTab) {
                navController.navigate("entry?measurementId=$id") { launchSingleTop = true }
            }
        }
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    BottomNavDestination.entries.forEach { destination ->
                        val selected = currentDestination?.hierarchy?.any {
                            it.route == destination.route
                        } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) destination.selectedIcon
                                    else destination.unselectedIcon,
                                    contentDescription = destination.label,
                                )
                            },
                            label = { Text(destination.label) },
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (showFab) {
                FloatingActionButton(
                    onClick = { navController.navigate(ENTRY_ROUTE) },
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add measurement")
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = BottomNavDestination.OVERVIEW.route,
            modifier = Modifier.padding(innerPadding),
            enterTransition = {
                val from = tabIndex(initialState.destination.route)
                val to = tabIndex(targetState.destination.route)
                val direction =
                    if (from != null && to != null && to < from) {
                        AnimatedContentTransitionScope.SlideDirection.Right
                    } else {
                        AnimatedContentTransitionScope.SlideDirection.Left
                    }
                slideIntoContainer(direction, tween(TRANSITION_MS))
            },
            exitTransition = {
                val from = tabIndex(initialState.destination.route)
                val to = tabIndex(targetState.destination.route)
                val direction =
                    if (from != null && to != null && to > from) {
                        AnimatedContentTransitionScope.SlideDirection.Left
                    } else if (from != null && to != null && to < from) {
                        AnimatedContentTransitionScope.SlideDirection.Right
                    } else {
                        AnimatedContentTransitionScope.SlideDirection.Left
                    }
                slideOutOfContainer(direction, tween(TRANSITION_MS))
            },
            popEnterTransition = {
                slideIntoContainer(
                    AnimatedContentTransitionScope.SlideDirection.Right,
                    tween(TRANSITION_MS),
                )
            },
            popExitTransition = {
                slideOutOfContainer(
                    AnimatedContentTransitionScope.SlideDirection.Right,
                    tween(TRANSITION_MS),
                )
            },
        ) {
            composable(BottomNavDestination.OVERVIEW.route) {
                DashboardScreen(
                    onAddMeasurement = { navController.navigate(ENTRY_ROUTE) },
                    onOpenSettings = {
                        navController.navigate(BottomNavDestination.SETTINGS.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
            composable(BottomNavDestination.ANALYTICS.route) {
                AnalyticsScreen()
            }
            composable(BottomNavDestination.HISTORY.route) {
                HistoryScreen(
                    onEdit = { id -> navController.navigate("entry?measurementId=$id") },
                )
            }
            composable(BottomNavDestination.SETTINGS.route) {
                SettingsScreen(onOpenBleScale = { navController.navigate(BLE_ROUTE) })
            }
            composable(BLE_ROUTE) {
                BleScaleScreen(onDone = { navController.popBackStack() })
            }
            composable(
                route = ENTRY_ROUTE_WITH_ID,
                arguments = listOf(navArgument("measurementId") {
                    type = NavType.LongType
                    defaultValue = -1L
                }),
            ) {
                EntryScreen(onDone = { navController.popBackStack() })
            }
        }
    }
}
