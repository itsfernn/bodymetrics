package com.bodymetrics.app.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bodymetrics.app.data.MeasurementRepository
import com.bodymetrics.app.data.SettingsRepository
import com.bodymetrics.app.data.backup.DemoDataGenerator
import com.bodymetrics.app.domain.calc.Analytics
import com.bodymetrics.app.domain.calc.BodyComposition
import com.bodymetrics.app.domain.model.BodyMetrics
import com.bodymetrics.app.domain.model.Goals
import com.bodymetrics.app.domain.model.Measurement
import com.bodymetrics.app.domain.model.MeasurementSource
import com.bodymetrics.app.domain.model.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

enum class ChartRange(val days: Int?) {
    DAYS_7(7), DAYS_30(30), DAYS_90(90), YEAR_1(365), ALL(null);

    companion object {
        fun fromDays(days: Int?): ChartRange = when (days) {
            7 -> DAYS_7
            30 -> DAYS_30
            90 -> DAYS_90
            365 -> YEAR_1
            null -> ALL
            else -> DAYS_30
        }
    }
}

data class DashboardUiState(
    val profile: UserProfile = UserProfile(),
    val goals: Goals = Goals(),
    val latest: Measurement? = null,
    val latestMetrics: BodyMetrics? = null,
    val latestWeight: Double? = null,
    val latestBodyFat: Double? = null,
    val latestLeanMass: Double? = null,
    val latestFfmi: Double? = null,
    val latestBmi: Double? = null,
    val latestMuscleMass: Double? = null,
    val weeklyAverage: Double? = null,
    val weeklyBodyFatAverage: Double? = null,
    val change7Days: Double? = null,
    val chartRange: ChartRange = ChartRange.DAYS_30,
    val chartPoints: List<ChartPoint> = emptyList(),
    val totalCount: Int = 0,
    val hasDemoData: Boolean = false,
    val weightGoalTargetKg: Double? = null,
    val weightGoalCurrentKg: Double? = null,
    val weightGoalProgress: Float? = null,
    val weightGoalReached: Boolean = false,
) {
    val hasHeight: Boolean get() = profile.hasHeight
    val isEmpty: Boolean get() = totalCount == 0
    val hasWeightGoal: Boolean get() = weightGoalTargetKg != null
}

data class ChartPoint(
    val date: LocalDate,
    val rawWeight: Double?,
    val rollingAvg: Double?,
    val sampleCount: Int,
)

class DashboardViewModel(
    private val measurementRepository: MeasurementRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val chartRange = MutableStateFlow(ChartRange.DAYS_30)

    val uiState: StateFlow<DashboardUiState> =
        combine(
            settingsRepository.observeProfile(),
            settingsRepository.observeGoals(),
            measurementRepository.observeAll(),
            chartRange,
        ) { profile, goals, all, range ->
            buildState(profile, goals, all, range, LocalDate.now())
        }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = DashboardUiState(),
            )

    fun setChartRange(range: ChartRange) {
        chartRange.value = range
    }

    private fun buildState(
        profile: UserProfile,
        goals: Goals,
        all: List<Measurement>,
        range: ChartRange,
        today: LocalDate,
    ): DashboardUiState {
        val sorted = all.sortedBy { it.timestamp }
        val latest = sorted.lastOrNull()
        val zone = ZoneId.systemDefault()

        // Headline metrics use the most recent week's averages, not a single
        // (possibly noisy) last measurement.
        val snapshot = Analytics.latestWeekSnapshot(
            measurements = sorted,
            heightM = profile.heightMeters,
            weekStart = profile.weekStart,
            zone = zone,
        )

        val change7 = Analytics.changeOverLast7Days(sorted)

        val chartFrom = range.days?.let { today.minusDays(it.toLong()) }
        val chartPoints = buildChartPoints(sorted, chartFrom, today, zone)

        val firstWeight = sorted.firstOrNull()?.weightKg
        val goalTarget = goals.targetWeightKg
        val goalCurrent = snapshot.weightKg
        val goalReached = if (goalTarget != null && goalCurrent != null) {
            val direction = goalTarget - (firstWeight ?: goalCurrent)
            when {
                direction > 0 -> goalCurrent >= goalTarget - 0.05
                direction < 0 -> goalCurrent <= goalTarget + 0.05
                else -> kotlin.math.abs(goalCurrent - goalTarget) <= 0.05
            }
        } else {
            false
        }
        val goalProgress = if (firstWeight != null && goalTarget != null &&
            goalCurrent != null && goalTarget != firstWeight
        ) {
            ((goalCurrent - firstWeight) / (goalTarget - firstWeight))
                .toFloat().coerceIn(0f, 1f)
        } else if (goalReached) {
            1f
        } else {
            null
        }

        return DashboardUiState(
            profile = profile,
            goals = goals,
            latest = latest,
            latestMetrics = null,
            latestWeight = snapshot.weightKg,
            latestBodyFat = snapshot.bodyFatPercent,
            latestLeanMass = snapshot.leanMassKg,
            latestFfmi = snapshot.ffmi,
            latestBmi = snapshot.bmi,
            latestMuscleMass = snapshot.muscleMassKg,
            weeklyAverage = snapshot.weightKg,
            weeklyBodyFatAverage = snapshot.bodyFatPercent,
            change7Days = change7,
            chartRange = range,
            chartPoints = chartPoints,
            totalCount = all.size,
            hasDemoData = all.any { it.source == MeasurementSource.DEMO },
            weightGoalTargetKg = goalTarget,
            weightGoalCurrentKg = goalCurrent,
            weightGoalProgress = goalProgress,
            weightGoalReached = goalReached,
        )
    }

    fun loadDemoData() {
        viewModelScope.launch {
            val existing = measurementRepository.getAll()
            if (existing.any { it.source == MeasurementSource.DEMO }) return@launch
            measurementRepository.upsertAll(DemoDataGenerator.generate())
        }
    }

    private fun buildChartPoints(
        all: List<Measurement>,
        from: LocalDate?,
        to: LocalDate,
        zone: ZoneId,
    ): List<ChartPoint> {
        val filtered = from?.let { f ->
            all.filter { it.timestamp.atZone(zone).toLocalDate() >= f }
        } ?: all

        val rolling = Analytics.rollingAverageSeries(
            measurements = filtered,
            from = filtered.minOfOrNull { it.timestamp.atZone(zone).toLocalDate() } ?: to,
            to = to,
            windowDays = 7,
            zone = zone,
        )
        val rawByDay = filtered.groupBy { it.timestamp.atZone(zone).toLocalDate() }

        return rolling.map { point ->
            val dayItems = rawByDay[point.date].orEmpty()
            ChartPoint(
                date = point.date,
                rawWeight = dayItems.minOfOrNull { it.weightKg },
                rollingAvg = point.value,
                sampleCount = point.sampleCount,
            )
        }
    }
}
