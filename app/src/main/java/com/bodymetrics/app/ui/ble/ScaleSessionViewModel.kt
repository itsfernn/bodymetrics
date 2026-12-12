package com.bodymetrics.app.ui.ble

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bodymetrics.app.ble.RenphoScaleManager
import com.bodymetrics.app.ble.ScaleEvent
import com.bodymetrics.app.data.MeasurementRepository
import com.bodymetrics.app.data.SettingsRepository
import com.bodymetrics.app.domain.model.MeasurementDraft
import com.bodymetrics.app.domain.model.MeasurementSource
import com.bodymetrics.app.domain.model.ReferenceSex
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import java.time.Instant
import kotlin.math.abs

/**
 * Single writer for scale readings while the app is open. Arms the passive
 * connection to the remembered scale and silently saves each final reading as
 * a RENPHO measurement, emitting its id so the UI can open it for editing.
 */
class ScaleSessionViewModel(
    private val manager: RenphoScaleManager,
    private val measurementRepository: MeasurementRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _savedMeasurementId = MutableSharedFlow<Long>(extraBufferCapacity = 4)
    val savedMeasurementId: SharedFlow<Long> = _savedMeasurementId

    private var listenJob: Job? = null
    private var lastSavedWeight: Double? = null
    private var lastSavedAt = 0L

    init {
        viewModelScope.launch {
            manager.events.collect { event ->
                if (event is ScaleEvent.Reading && event.isFinal) persist(event)
            }
        }
    }

    fun startListening() {
        if (listenJob?.isActive == true) return
        listenJob = viewModelScope.launch {
            refreshProfile()
            manager.startListening()
        }
    }

    fun stopListening() {
        listenJob?.cancel()
        listenJob = null
        manager.stopListening()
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
            val id = measurementRepository.add(
                MeasurementDraft(
                    timestamp = Instant.now(),
                    weightKg = reading.weightKg,
                    bodyFatPercent = reading.bodyFatPercent,
                    muscleMassKg = reading.muscleMassKg,
                    notes = null,
                    source = MeasurementSource.RENPHO,
                )
            )
            _savedMeasurementId.emit(id)
        }
    }
}
