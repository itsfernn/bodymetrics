package com.bodymetrics.app.ui.goals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bodymetrics.app.data.MeasurementRepository
import com.bodymetrics.app.data.SettingsRepository
import com.bodymetrics.app.domain.calc.Analytics
import com.bodymetrics.app.domain.calc.BodyComposition
import com.bodymetrics.app.domain.model.Goals
import com.bodymetrics.app.domain.model.Measurement
import com.bodymetrics.app.domain.model.UserProfile
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.abs

data class GoalProgress(
    val current: Double?,
    val target: Double,
    val start: Double?,
    val progressFraction: Float?,
    val reached: Boolean = false,
)

data class GoalsUiState(
    val profile: UserProfile = UserProfile(),
    val goals: Goals = Goals(),
    val latestWeight: Double? = null,
    val latestBodyFat: Double? = null,
    val latestFfmi: Double? = null,
    val weightProgress: GoalProgress? = null,
    val bodyFatProgress: GoalProgress? = null,
    val ffmiProgress: GoalProgress? = null,
    val firstWeight: Double? = null,
)

class GoalsViewModel(
    private val measurementRepository: MeasurementRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val uiState: StateFlow<GoalsUiState> =
        combine(
            settingsRepository.observeProfile(),
            settingsRepository.observeGoals(),
            measurementRepository.observeAll(),
        ) { profile, goals, all ->
            buildState(profile, goals, all)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = GoalsUiState(),
        )

    private fun buildState(profile: UserProfile, goals: Goals, all: List<Measurement>): GoalsUiState {
        val sorted = all.sortedBy { it.timestamp }
        // Each metric uses its own earliest value as the progress baseline.
        val firstWeight = sorted.firstOrNull()?.weightKg
        val firstBodyFatMeasurement = sorted.firstOrNull { it.bodyFatPercent != null }
        val firstBodyFat = firstBodyFatMeasurement?.bodyFatPercent
        val firstFfmi = firstBodyFatMeasurement?.let {
            BodyComposition.compute(it, profile.heightMeters).ffmi
        }

        // Current values use the most recent week's averages for consistency
        // with the dashboard, rather than a single last reading.
        val snapshot = Analytics.latestWeekSnapshot(
            measurements = sorted,
            heightM = profile.heightMeters,
            weekStart = profile.weekStart,
        )
        val currentWeight = snapshot.weightKg
        val currentBodyFat = snapshot.bodyFatPercent
        val currentFfmi = snapshot.ffmi

        fun progress(current: Double?, target: Double?, start: Double?): GoalProgress? {
            if (target == null || current == null) return null
            val direction = (target - (start ?: current))
            val tolerance = 0.05
            val reached = when {
                direction > 0 -> current >= target - tolerance
                direction < 0 -> current <= target + tolerance
                else -> abs(current - target) <= tolerance
            }
            val fraction = if (start != null && target != start) {
                ((current - start) / (target - start)).toFloat().coerceIn(0f, 1f)
            } else null
            return GoalProgress(
                current = current,
                target = target,
                start = start,
                progressFraction = if (reached) 1f else fraction,
                reached = reached,
            )
        }

        return GoalsUiState(
            profile = profile,
            goals = goals,
            latestWeight = currentWeight,
            latestBodyFat = currentBodyFat,
            latestFfmi = currentFfmi,
            weightProgress = progress(currentWeight, goals.targetWeightKg, firstWeight),
            bodyFatProgress = progress(currentBodyFat, goals.targetBodyFatPercent, firstBodyFat),
            ffmiProgress = progress(currentFfmi, goals.targetFfmi, firstFfmi),
            firstWeight = firstWeight,
        )
    }

    fun saveWeightGoal(valueKg: Double?) {
        viewModelScope.launch {
            val current = settingsRepository.getGoals()
            settingsRepository.saveGoals(current.copy(targetWeightKg = valueKg))
        }
    }

    fun saveBodyFatGoal(value: Double?) {
        viewModelScope.launch {
            val current = settingsRepository.getGoals()
            settingsRepository.saveGoals(current.copy(targetBodyFatPercent = value))
        }
    }

    fun saveFfmiGoal(value: Double?) {
        viewModelScope.launch {
            val current = settingsRepository.getGoals()
            settingsRepository.saveGoals(current.copy(targetFfmi = value))
        }
    }

    fun saveTargetDate(date: java.time.LocalDate?) {
        viewModelScope.launch {
            val current = settingsRepository.getGoals()
            settingsRepository.saveGoals(current.copy(targetDate = date))
        }
    }
}
