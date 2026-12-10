package com.bodymetrics.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.bodymetrics.app.ui.AppViewModelProvider
import com.bodymetrics.app.ui.navigation.BodyMetricsApp
import com.bodymetrics.app.ui.settings.SettingsViewModel
import com.bodymetrics.app.ui.theme.BodyMetricsTheme
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settingsViewModel: SettingsViewModel =
                viewModel(factory = AppViewModelProvider.Factory)
            val settingsState by settingsViewModel.uiState.collectAsState()
            BodyMetricsTheme(
                themeMode = settingsState.profile.themeMode,
                useDynamicColor = settingsState.profile.dynamicColor,
            ) {
                BodyMetricsApp()
            }
        }
    }
}
