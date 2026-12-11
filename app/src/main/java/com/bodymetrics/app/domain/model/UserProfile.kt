package com.bodymetrics.app.domain.model

import java.time.DayOfWeek
import java.time.LocalDate

enum class UnitSystem { METRIC, IMPERIAL }

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Optional reference sex used only to select body-fat / FFMI interpretation bands. */
enum class ReferenceSex { MALE, FEMALE }

enum class WeekStart {
    MONDAY, SUNDAY;

    fun toDayOfWeek(): DayOfWeek =
        if (this == MONDAY) DayOfWeek.MONDAY else DayOfWeek.SUNDAY
}

data class UserProfile(
    val heightCm: Double? = null,
    val dateOfBirth: LocalDate? = null,
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    val weekStart: WeekStart = WeekStart.MONDAY,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val referenceSex: ReferenceSex? = null,
    val dynamicColor: Boolean = false,
    val useAdjustedFfmi: Boolean = false,
    val analyticsOrder: List<AnalyticsMetric> = AnalyticsMetric.defaultOrder,
    val analyticsHidden: Set<AnalyticsMetric> = emptySet(),
) {
    val heightMeters: Double? get() = heightCm?.div(100.0)
    val hasHeight: Boolean get() = heightCm != null && heightCm > 0.0
}
