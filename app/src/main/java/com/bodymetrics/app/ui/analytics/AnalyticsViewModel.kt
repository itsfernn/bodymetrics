package com.bodymetrics.app.ui.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bodymetrics.app.data.MeasurementRepository
import com.bodymetrics.app.data.SettingsRepository
import com.bodymetrics.app.domain.calc.Analytics
import com.bodymetrics.app.domain.model.AnalyticsMetric
import com.bodymetrics.app.domain.model.Measurement
import com.bodymetrics.app.domain.model.UserProfile
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class WeekChange(
    val weekStart: LocalDate,
    val avgWeightKg: Double?,
    val avgBodyFat: Double?,
    val avgLeanMassKg: Double?,
    val avgMuscleMassKg: Double?,
    val avgBmi: Double?,
    val avgFfmi: Double?,
    val changeFromPrevious: Double?,
    val count: Int,
)

data class AnalyticsUiState(
    val profile: UserProfile = UserProfile(),
    val weeks: List<WeekChange> = emptyList(),
    val months: List<Analytics.MonthSummary> = emptyList(),
    val currentWeekAverage: Double? = null,
    val previousWeekAverage: Double? = null,
    val weeklyChange: Double? = null,
    val change7Days: Double? = null,
    val monthToDateAverage: Double? = null,
    val lastMonthAverage: Double? = null,
    val monthlyChange: Double? = null,
)

class AnalyticsViewModel(
    private val measurementRepository: MeasurementRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val uiState: StateFlow<AnalyticsUiState> =
        combine(
            settingsRepository.observeProfile(),
            measurementRepository.observeAll(),
        ) { profile, all ->
            buildState(profile, all)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AnalyticsUiState(),
        )

    private fun buildState(profile: UserProfile, all: List<Measurement>): AnalyticsUiState {
        val zone = java.time.ZoneId.systemDefault()
        val summaries = Analytics.weeklyAverages(
            measurements = all,
            weekStart = profile.weekStart,
            zone = zone,
            heightM = profile.heightMeters,
        )
        val weeks: List<WeekChange> = summaries.mapIndexed { index, s ->
            val prev = summaries.getOrNull(index - 1)?.avgWeightKg
            WeekChange(
                weekStart = s.weekStart,
                avgWeightKg = s.avgWeightKg,
                avgBodyFat = s.avgBodyFatPercent,
                avgLeanMassKg = s.avgLeanBodyMassKg,
                avgMuscleMassKg = s.avgMuscleMassKg,
                avgBmi = s.avgBmi,
                avgFfmi = if (profile.useAdjustedFfmi) s.avgAdjustedFfmi else s.avgFfmi,
                changeFromPrevious = s.avgWeightKg?.let { c -> prev?.let { c - it } },
                count = s.count,
            )
        }

        val months = Analytics.monthlyAverages(
            measurements = all,
            zone = zone,
            heightM = profile.heightMeters,
        )
        val today = LocalDate.now(zone)
        val currentMonth = java.time.YearMonth.from(today)
        val lastMonth = currentMonth.minusMonths(1)
        val currentMonthAvg = months.firstOrNull { it.month == currentMonth }?.avgWeightKg
        val lastMonthAvg = months.firstOrNull { it.month == lastMonth }?.avgWeightKg

        return AnalyticsUiState(
            profile = profile,
            weeks = weeks,
            months = months,
            currentWeekAverage = summaries.lastOrNull()?.avgWeightKg,
            previousWeekAverage = summaries.getOrNull(summaries.size - 2)?.avgWeightKg,
            weeklyChange = Analytics.weeklyWeightChange(all, profile.weekStart, zone),
            change7Days = Analytics.changeOverLast7Days(all),
            monthToDateAverage = currentMonthAvg,
            lastMonthAverage = lastMonthAvg,
            monthlyChange = currentMonthAvg?.let { c -> lastMonthAvg?.let { c - it } },
        )
    }

    fun saveAnalyticsLayout(order: List<AnalyticsMetric>, hidden: Set<AnalyticsMetric>) {
        viewModelScope.launch {
            val profile = settingsRepository.getProfile()
            settingsRepository.saveProfile(
                profile.copy(
                    analyticsOrder = AnalyticsMetric.normalizeOrder(order),
                    analyticsHidden = hidden,
                ),
            )
        }
    }
}
