package com.bodymetrics.app.ui.ble

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bodymetrics.app.ble.BleConnectionState
import com.bodymetrics.app.ble.DiscoveredScale
import com.bodymetrics.app.ble.RememberedScale
import com.bodymetrics.app.ble.RenphoScaleManager
import com.bodymetrics.app.ble.ScaleEvent
import com.bodymetrics.app.data.MeasurementRepository
import com.bodymetrics.app.data.SettingsRepository
import com.bodymetrics.app.domain.model.ReferenceSex
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BleUiState(
    val connection: BleConnectionState = BleConnectionState.IDLE,
    val devices: List<DiscoveredScale> = emptyList(),
    val connectedName: String? = null,
    val lastReading: ScaleEvent.Reading? = null,
    val message: String? = null,
    val canCompose: Boolean = false,
    val rememberedScale: RememberedScale? = null,
)

private data class Transient(
    val reading: ScaleEvent.Reading? = null,
    val message: String? = null,
)

class BleViewModel(
    private val manager: RenphoScaleManager,
    private val measurementRepository: MeasurementRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val transient = MutableStateFlow(Transient())
    private val canCompose = MutableStateFlow(false)

    val uiState: StateFlow<BleUiState> =
        combine(
            manager.connection,
            manager.devices,
            manager.remembered,
            transient,
            canCompose,
        ) { connection, devices, remembered, t, compose ->
            BleUiState(
                connection = connection,
                devices = devices,
                connectedName = manager.connectedDeviceName(),
                lastReading = t.reading,
                message = t.message,
                canCompose = compose,
                rememberedScale = remembered,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = BleUiState(),
        )

    init {
        viewModelScope.launch { refreshProfile() }
        viewModelScope.launch {
            manager.events.collect { event ->
                when (event) {
                    is ScaleEvent.Message -> transient.value = transient.value.copy(message = event.text)
                    is ScaleEvent.Reading -> transient.value = transient.value.copy(reading = event)
                }
            }
        }
    }

    fun startScan() {
        viewModelScope.launch {
            refreshProfile()
            manager.startScan()
        }
    }

    fun stopScan() = manager.stopScan()

    fun connect(address: String) {
        viewModelScope.launch {
            refreshProfile()
            manager.connect(address)
        }
    }

    fun disconnect() = manager.disconnect()

    fun forgetSavedScale() {
        manager.disconnect()
        manager.forgetRememberedScale()
    }

    fun clearMessage() {
        transient.value = transient.value.copy(message = null)
    }

    override fun onCleared() {
        manager.stopScan()
    }

    private suspend fun refreshProfile() {
        val profile = settingsRepository.getProfile()
        val isMale = when (profile.referenceSex) {
            ReferenceSex.MALE -> true
            ReferenceSex.FEMALE -> false
            null -> null
        }
        val referenceWeight = measurementRepository.getAll().lastOrNull()?.weightKg
        manager.setUserProfile(profile.heightCm, profile.dateOfBirth, isMale, referenceWeight)
        canCompose.value = profile.hasHeight && profile.dateOfBirth != null && isMale != null
    }
}
