package com.bodymetrics.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.Icons.Filled
import androidx.compose.ui.graphics.vector.ImageVector

enum class BottomNavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    OVERVIEW("overview", "Overview", Icons.Filled.Home, Icons.Outlined.Home),
    ANALYTICS("analytics", "Analytics", Icons.Filled.Insights, Icons.Outlined.Insights),
    GOALS("goals", "Goals", Icons.Filled.TrackChanges, Icons.Outlined.TrackChanges),
    HISTORY("history", "History", Icons.Filled.History, Icons.Outlined.History),
    SETTINGS("settings", "Settings", Icons.Filled.Settings, Icons.Outlined.Settings),
}

const val ENTRY_ROUTE = "entry"
const val ENTRY_ROUTE_WITH_ID = "entry?measurementId={measurementId}"
const val BLE_ROUTE = "ble"
