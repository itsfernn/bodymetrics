package com.bodymetrics.app.ui.entry

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bodymetrics.app.data.MeasurementRepository
import com.bodymetrics.app.data.SettingsRepository
import com.bodymetrics.app.domain.calc.Analytics
import com.bodymetrics.app.domain.calc.BodyComposition
import com.bodymetrics.app.domain.calc.InputValidation
import com.bodymetrics.app.domain.calc.MetricRange
import com.bodymetrics.app.domain.calc.ReferenceRanges
import com.bodymetrics.app.domain.model.Measurement
import com.bodymetrics.app.domain.model.MeasurementDraft
import com.bodymetrics.app.domain.model.MeasurementSource
import com.bodymetrics.app.domain.model.UnitSystem
import com.bodymetrics.app.domain.model.UserProfile
import com.bodymetrics.app.util.Units
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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
    val validationError: String? = null,
    val saveDone: Boolean = false,
    val deleted: Boolean = false,
    val bmiRange: MetricRange? = null,
    val ffmi: Double? = null,
    val ffmiRange: MetricRange? = null,
    val avg7dDeltaKg: Double? = null,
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
    private val measurements = MutableStateFlow<List<Measurement>>(emptyList())
    private var loadedSource: MeasurementSource = MeasurementSource.MANUAL

    init {
        viewModelScope.launch {
            val loadedProfile = settingsRepository.getProfile()
            profile.value = loadedProfile
            if (measurementId != null) {
                val measurement = measurementRepository.getById(measurementId)
                if (measurement != null) {
                    loadedSource = measurement.source
                    val zone = ZoneId.systemDefault()
                    val local = measurement.timestamp.atZone(zone)
                    val unit = loadedProfile.unitSystem
                    mutable.value = mutable.value.copy(
                        form = EntryForm(
                            date = local.toLocalDate(),
                            time = local.toLocalTime().withSecond(0).withNano(0),
                            weight = formatInput(Units.weight(measurement.weightKg, unit)),
                            bodyFat = measurement.bodyFatPercent?.let(::formatInput).orEmpty(),
                            muscleMass = measurement.muscleMassKg
                                ?.let { formatInput(Units.weight(it, unit)) }
                                .orEmpty(),
                            notes = measurement.notes.orEmpty(),
                        ),
                    )
                }
                mutable.value = mutable.value.copy(loaded = true)
            }
        }
        viewModelScope.launch {
            measurements.value = measurementRepository.getAll()
        }
    }

    val uiState: StateFlow<EntryUiState> =
        combine(mutable, profile, measurements) { m, p, all ->
            val form = m.form
            val weightKg = InputValidation.parseWeightKg(form.weight, p.unitSystem)
            val bodyFatPercent = InputValidation.parseNumber(form.bodyFat)?.takeIf { it > 0 }
            val leanMassKg = BodyComposition.leanBodyMass(weightKg, bodyFatPercent)
            val rawFfmi = BodyComposition.ffmi(leanMassKg, p.heightMeters)
            val ffmi = if (p.useAdjustedFfmi) {
                BodyComposition.adjustedFfmi(rawFfmi, p.heightMeters)
            } else {
                rawFfmi
            }
            EntryUiState(
                measurementId = measurementId,
                isEditing = measurementId != null,
                form = form,
                profile = p,
                loaded = m.loaded,
                validationError = m.validationError,
                saveDone = m.saveDone,
                deleted = m.deleted,
                bmiRange = ReferenceRanges.bmi(BodyComposition.bmi(weightKg, p.heightMeters)),
                ffmi = ffmi,
                ffmiRange = ReferenceRanges.ffmi(ffmi, p.referenceSex),
                avg7dDeltaKg = weightDeltaVs7dAverage(weightKg, form, all),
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
        if (mutable.value.saving) return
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
                        source = loadedSource,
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

    /**
     * Entered weight minus the mean of the other measurements in the trailing
     * seven days ending at the entry's timestamp.
     */
    private fun weightDeltaVs7dAverage(
        weightKg: Double?,
        form: EntryForm,
        all: List<Measurement>,
    ): Double? {
        if (weightKg == null) return null
        val end = form.date.atTime(form.time).atZone(ZoneId.systemDefault()).toInstant()
        val start = end.minusSeconds(7 * 24 * 3600L)
        val window = all.filter {
            it.id != measurementId && !it.timestamp.isBefore(start) && !it.timestamp.isAfter(end)
        }
        val average = Analytics.mean(window.map { it.weightKg }) ?: return null
        return weightKg - average
    }

    private fun formatInput(value: Double): String =
        if (value == value.toLong().toDouble()) value.toLong().toString()
        else String.format(java.util.Locale.US, "%.1f", value)
}
