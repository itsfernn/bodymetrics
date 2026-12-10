package com.bodymetrics.app.ui.entry

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bodymetrics.app.data.MeasurementRepository
import com.bodymetrics.app.data.SettingsRepository
import com.bodymetrics.app.domain.calc.BodyComposition
import com.bodymetrics.app.domain.calc.InputValidation
import com.bodymetrics.app.domain.model.BodyMetrics
import com.bodymetrics.app.domain.model.Measurement
import com.bodymetrics.app.domain.model.MeasurementDraft
import com.bodymetrics.app.domain.model.MeasurementSource
import com.bodymetrics.app.domain.model.UnitSystem
import com.bodymetrics.app.domain.model.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

data class EntryForm(
    val date: LocalDate = LocalDate.now(),
    val time: LocalTime = LocalTime.now().withSecond(0).withNano(0),
    val weight: String = "",
    val bodyFat: String = "",
    val muscleMass: String = "",
    val notes: String = "",
)

data class EntryUiState(
    val measurementId: Long? = null,
    val isEditing: Boolean = false,
    val form: EntryForm = EntryForm(),
    val profile: UserProfile = UserProfile(),
    val loaded: Boolean = false,
    val saving: Boolean = false,
    val validationError: String? = null,
    val computedMetrics: BodyMetrics? = null,
    val saveDone: Boolean = false,
    val deleted: Boolean = false,
) {
    val unitSystem: UnitSystem get() = profile.unitSystem
}

private data class EntryMutable(
    val form: EntryForm = EntryForm(),
    val saving: Boolean = false,
    val validationError: String? = null,
    val saveDone: Boolean = false,
    val deleted: Boolean = false,
    val loaded: Boolean = false,
)

class EntryViewModel(
    private val measurementId: Long?,
    private val measurementRepository: MeasurementRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val mutable = MutableStateFlow(EntryMutable(loaded = measurementId == null))
    private val profile = MutableStateFlow(UserProfile())

    init {
        viewModelScope.launch {
            profile.value = settingsRepository.getProfile()
        }
        if (measurementId != null) {
            viewModelScope.launch {
                val measurement = measurementRepository.getById(measurementId)
                if (measurement != null) {
                    val zone = ZoneId.systemDefault()
                    val local = measurement.timestamp.atZone(zone)
                    mutable.value = mutable.value.copy(
                        form = EntryForm(
                            date = local.toLocalDate(),
                            time = local.toLocalTime().withSecond(0).withNano(0),
                            weight = formatInput(measurement.weightKg),
                            bodyFat = measurement.bodyFatPercent?.let(::formatInput).orEmpty(),
                            muscleMass = measurement.muscleMassKg?.let(::formatInput).orEmpty(),
                            notes = measurement.notes.orEmpty(),
                        ),
                    )
                }
                mutable.value = mutable.value.copy(loaded = true)
            }
        }
    }

    val uiState: StateFlow<EntryUiState> =
        combine(mutable, profile) { m, p ->
            EntryUiState(
                measurementId = measurementId,
                isEditing = measurementId != null,
                form = m.form,
                profile = p,
                loaded = m.loaded,
                saving = m.saving,
                validationError = m.validationError,
                computedMetrics = computePreview(m.form, p),
                saveDone = m.saveDone,
                deleted = m.deleted,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = EntryUiState(measurementId = measurementId, isEditing = measurementId != null),
        )

    fun updateForm(transform: (EntryForm) -> EntryForm) {
        mutable.value = mutable.value.copy(
            form = transform(mutable.value.form),
            validationError = null,
        )
    }

    fun save() {
        val f = mutable.value.form
        val validated = InputValidation.validate(
            weightRaw = f.weight,
            bodyFatRaw = f.bodyFat,
            muscleMassRaw = f.muscleMass,
            unit = profile.value.unitSystem,
        )
        if (!validated.isValid) {
            mutable.value = mutable.value.copy(validationError = validated.error)
            return
        }
        val weightKg = validated.weightKg ?: return
        mutable.value = mutable.value.copy(validationError = null, saving = true)
        viewModelScope.launch {
            val timestamp = f.date.atTime(f.time).atZone(ZoneId.systemDefault()).toInstant()
            if (measurementId == null) {
                measurementRepository.add(
                    MeasurementDraft(
                        timestamp = timestamp,
                        weightKg = weightKg,
                        bodyFatPercent = validated.bodyFatPercent,
                        muscleMassKg = validated.muscleMassKg,
                        notes = f.notes.trim().takeIf { it.isNotEmpty() },
                        source = MeasurementSource.MANUAL,
                    )
                )
            } else {
                measurementRepository.update(
                    Measurement(
                        id = measurementId,
                        timestamp = timestamp,
                        weightKg = weightKg,
                        bodyFatPercent = validated.bodyFatPercent,
                        muscleMassKg = validated.muscleMassKg,
                        notes = f.notes.trim().takeIf { it.isNotEmpty() },
                        source = MeasurementSource.MANUAL,
                    )
                )
            }
            mutable.value = mutable.value.copy(saving = false, saveDone = true)
        }
    }

    fun delete() {
        val id = measurementId ?: return
        viewModelScope.launch {
            measurementRepository.delete(id)
            mutable.value = mutable.value.copy(deleted = true)
        }
    }

    private fun computePreview(f: EntryForm, p: UserProfile): BodyMetrics? {
        val weightKg = InputValidation.parseWeightKg(f.weight, p.unitSystem) ?: return null
        val bodyFat = if (f.bodyFat.isBlank()) null else InputValidation.parseNumber(f.bodyFat)
        return BodyComposition.compute(
            Measurement(
                timestamp = Instant.now(),
                weightKg = weightKg,
                bodyFatPercent = bodyFat,
            ),
            p.heightMeters,
        )
    }

    private fun formatInput(value: Double): String =
        if (value == value.toLong().toDouble()) value.toLong().toString()
        else String.format(java.util.Locale.US, "%.1f", value)
}
