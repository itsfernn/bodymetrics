package com.bodymetrics.app.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bodymetrics.app.data.MeasurementRepository
import com.bodymetrics.app.data.SettingsRepository
import com.bodymetrics.app.domain.calc.BodyComposition
import com.bodymetrics.app.domain.model.Measurement
import com.bodymetrics.app.domain.model.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class HistoryRange(val label: String) {
    ALL("All"),
    WEEK_1("7d"),
    MONTH_1("30d"),
    MONTH_3("90d"),
    YEAR_1("Year"),
    CUSTOM("Custom"),
}

data class HistoryItem(
    val measurement: Measurement,
    val bmi: Double?,
    val ffmi: Double?,
    val leanMassKg: Double?,
    val fatMassKg: Double?,
)

data class HistoryUiState(
    val profile: UserProfile = UserProfile(),
    val range: HistoryRange = HistoryRange.ALL,
    val customStart: LocalDate? = null,
    val customEnd: LocalDate? = null,
    val items: List<HistoryItem> = emptyList(),
    val filteredCount: Int = 0,
    val totalCount: Int = 0,
)

class HistoryViewModel(
    private val measurementRepository: MeasurementRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val range = MutableStateFlow(HistoryRange.ALL)
    private val customStart = MutableStateFlow<LocalDate?>(null)
    private val customEnd = MutableStateFlow<LocalDate?>(null)

    val uiState: StateFlow<HistoryUiState> =
        combine(
            settingsRepository.observeProfile(),
            measurementRepository.observeAll(),
            range,
            customStart,
            customEnd,
        ) { profile, all, r, cs, ce ->
            val zone = ZoneId.systemDefault()
            val start = when (r) {
                HistoryRange.ALL -> null
                HistoryRange.WEEK_1 -> LocalDate.now(zone).minusDays(7)
                HistoryRange.MONTH_1 -> LocalDate.now(zone).minusDays(30)
                HistoryRange.MONTH_3 -> LocalDate.now(zone).minusDays(90)
                HistoryRange.YEAR_1 -> LocalDate.now(zone).withDayOfYear(1)
                HistoryRange.CUSTOM -> cs
            }
            val end = if (r == HistoryRange.CUSTOM) ce else null
            val filtered = all.filter { m ->
                val date = m.timestamp.atZone(zone).toLocalDate()
                (start == null || !date.isBefore(start)) && (end == null || !date.isAfter(end))
            }
            val items = filtered
                .sortedByDescending { it.timestamp }
                .map { m ->
                    val metrics = BodyComposition.compute(m, profile.heightMeters)
                    HistoryItem(
                        measurement = m,
                        bmi = metrics.bmi,
                        ffmi = metrics.ffmi,
                        leanMassKg = metrics.leanBodyMassKg,
                        fatMassKg = metrics.fatMassKg,
                    )
                }
            HistoryUiState(
                profile = profile,
                range = r,
                customStart = cs,
                customEnd = ce,
                items = items,
                filteredCount = items.size,
                totalCount = all.size,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HistoryUiState(),
        )

    fun setRange(newRange: HistoryRange) {
        range.value = newRange
    }

    fun setCustomRange(start: LocalDate?, end: LocalDate?) {
        customStart.value = start
        customEnd.value = end
    }

    fun delete(id: Long) {
        viewModelScope.launch { measurementRepository.delete(id) }
    }
}
