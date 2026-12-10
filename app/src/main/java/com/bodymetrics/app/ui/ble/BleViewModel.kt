package com.bodymetrics.app.ui.ble

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bodymetrics.app.ble.BleConnectionState
import com.bodymetrics.app.ble.DiscoveredScale
import com.bodymetrics.app.ble.RenphoScaleManager
import com.bodymetrics.app.ble.ScaleEvent
import com.bodymetrics.app.data.MeasurementRepository
import com.bodymetrics.app.data.SettingsRepository
import com.bodymetrics.app.domain.model.MeasurementDraft
import com.bodymetrics.app.domain.model.MeasurementSource
import com.bodymetrics.app.domain.model.ReferenceSex
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import kotlin.math.abs

data class BleUiState(
    val connection: BleConnectionState = BleConnectionState.IDLE,
    val devices: List<DiscoveredScale> = emptyList(),
    val connectedName: String? = null,
    val lastReading: ScaleEvent.Reading? = null,
    val message: String? = null,
    val savedCount: Int = 0,
    val lastSavedWeightKg: Double? = null,
    val canCompose: Boolean = false,
)

private data class Transient(
    val reading: ScaleEvent.Reading? = null,
    val message: String? = null,
    val savedCount: Int = 0,
    val lastSavedWeightKg: Double? = null,
)

class BleViewModel(
    private val manager: RenphoScaleManager,
    private val measurementRepository: MeasurementRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val transient = MutableStateFlow(Transient())
    private val canCompose = MutableStateFlow(false)

    private var lastSavedWeight: Double? = null
    private var lastSavedAt = 0L

    val uiState: StateFlow<BleUiState> =
        combine(manager.connection, manager.devices, transient, canCompose) { connection, devices, t, compose ->
            BleUiState(
                connection = connection,
                devices = devices,
                connectedName = manager.connectedDeviceName(),
                lastReading = t.reading,
                message = t.message,
                savedCount = t.savedCount,
                lastSavedWeightKg = t.lastSavedWeightKg,
                canCompose = compose,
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
                    is ScaleEvent.Reading -> {
                        transient.value = transient.value.copy(reading = event)
                        persist(event)
                    }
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

    fun clearMessage() {
        transient.value = transient.value.copy(message = null)
    }

    override fun onCleared() {
        manager.stopScan()
    }

    private suspend fun refreshProfile() {
        val profile = settingsRepository.getProfile()
        val age = profile.dateOfBirth?.let { Period.between(it, LocalDate.now()).years }
        val isMale = when (profile.referenceSex) {
            ReferenceSex.MALE -> true
            ReferenceSex.FEMALE -> false
            null -> null
        }
        manager.setUserProfile(profile.heightCm, age, isMale)
        canCompose.value = profile.hasHeight && age != null && isMale != null
    }

    private fun persist(reading: ScaleEvent.Reading) {
        val now = System.currentTimeMillis()
        val last = lastSavedWeight
        if (last != null && abs(last - reading.weightKg) < 0.05 && now - lastSavedAt < 15_000) {
            return
        }
        lastSavedWeight = reading.weightKg
        lastSavedAt = now
        viewModelScope.launch {
            measurementRepository.add(
                MeasurementDraft(
                    timestamp = Instant.now(),
                    weightKg = reading.weightKg,
                    bodyFatPercent = reading.bodyFatPercent,
                    muscleMassKg = reading.muscleMassKg,
                    notes = null,
                    source = MeasurementSource.RENPHO,
                )
            )
            transient.value = transient.value.copy(
                savedCount = transient.value.savedCount + 1,
                lastSavedWeightKg = reading.weightKg,
            )
        }
    }
}
