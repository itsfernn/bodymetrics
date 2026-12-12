package com.bodymetrics.app.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.bodymetrics.app.BodyMetricsApp
import com.bodymetrics.app.ui.analytics.AnalyticsViewModel
import com.bodymetrics.app.ui.ble.BleViewModel
import com.bodymetrics.app.ui.ble.ScaleSessionViewModel
import com.bodymetrics.app.ui.dashboard.DashboardViewModel
import com.bodymetrics.app.ui.entry.EntryViewModel
import com.bodymetrics.app.ui.history.HistoryViewModel
import com.bodymetrics.app.ui.settings.SettingsViewModel
import androidx.lifecycle.createSavedStateHandle

/**
 * Central ViewModel factory wired to the manual DI container.
 * All ViewModels share the same Room-backed repositories.
 */
object AppViewModelProvider {

    val Factory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as BodyMetricsApp
            DashboardViewModel(app.container.measurementRepository, app.container.settingsRepository)
        }
        initializer {
            val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as BodyMetricsApp
            val handle = createSavedStateHandle()
            EntryViewModel(
                measurementId = handle.get<Long>("measurementId")?.takeIf { it > 0 },
                measurementRepository = app.container.measurementRepository,
                settingsRepository = app.container.settingsRepository,
            )
        }
        initializer {
            val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as BodyMetricsApp
            HistoryViewModel(app.container.measurementRepository, app.container.settingsRepository)
        }
        initializer {
            val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as BodyMetricsApp
            AnalyticsViewModel(app.container.measurementRepository, app.container.settingsRepository)
        }
        initializer {
            val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as BodyMetricsApp
            SettingsViewModel(
                app.container.measurementRepository,
                app.container.settingsRepository,
                app.container.bleManager,
            )
        }
        initializer {
            val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as BodyMetricsApp
            BleViewModel(
                app.container.bleManager,
                app.container.measurementRepository,
                app.container.settingsRepository,
            )
        }
        initializer {
            val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as BodyMetricsApp
            ScaleSessionViewModel(
                app.container.bleManager,
                app.container.measurementRepository,
                app.container.settingsRepository,
            )
        }
    }
}
