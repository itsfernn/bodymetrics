package com.bodymetrics.app.domain.calc

import com.bodymetrics.app.domain.model.Measurement
import com.bodymetrics.app.domain.model.WeekStart
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * Analytics over measurement time series.
 *
 * Week bucketing respects the user's configured first day of week
 * (Monday or Sunday) and calendar weeks, not fixed 7-day slices from now.
 */
object Analytics {

    data class WeekSummary(
        val weekStart: LocalDate,
        val avgWeightKg: Double?,
        val avgBodyFatPercent: Double?,
        val avgLeanBodyMassKg: Double?,
        val avgMuscleMassKg: Double?,
        val avgBmi: Double?,
        val avgFfmi: Double?,
        val avgAdjustedFfmi: Double?,
        val count: Int,
    )

    data class MonthSummary(
        val month: YearMonth,
        val avgWeightKg: Double?,
        val avgBodyFatPercent: Double?,
        val avgLeanBodyMassKg: Double?,
        val avgMuscleMassKg: Double?,
        val avgBmi: Double?,
        val avgFfmi: Double?,
        val avgAdjustedFfmi: Double?,
        val count: Int,
    )

    /**
     * Weekly averages for the most recent week that contains data.
     * Used for the dashboard headline numbers so the app always reports
     * week averages rather than a single (possibly noisy) last measurement.
     */
    data class WeeklySnapshot(
        val weekStart: LocalDate? = null,
        val weightKg: Double? = null,
        val bodyFatPercent: Double? = null,
        val leanMassKg: Double? = null,
        val bmi: Double? = null,
        val ffmi: Double? = null,
        val adjustedFfmi: Double? = null,
        val muscleMassKg: Double? = null,
        val count: Int = 0,
    ) {
        val hasData: Boolean get() = weekStart != null
    }

    fun latestWeekSnapshot(
        measurements: List<Measurement>,
        heightM: Double?,
        weekStart: WeekStart = WeekStart.MONDAY,
        zone: ZoneId = ZoneId.systemDefault(),
    ): WeeklySnapshot {
        if (measurements.isEmpty()) return WeeklySnapshot()
        val firstDay = weekStart.toDayOfWeek()
        val grouped = measurements.groupBy { startOfWeek(it.timestamp, firstDay, zone) }
        val lastWeek = grouped.keys.maxOrNull() ?: return WeeklySnapshot()
        val items = grouped[lastWeek].orEmpty()
        if (items.isEmpty()) return WeeklySnapshot()

        val metrics = items.map { BodyComposition.compute(it, heightM) }
        return WeeklySnapshot(
            weekStart = lastWeek,
            weightKg = mean(items.map { it.weightKg }),
            bodyFatPercent = meanNonNull(items.mapNotNull { it.bodyFatPercent }),
            leanMassKg = meanNonNull(metrics.mapNotNull { it.leanBodyMassKg }),
            bmi = meanNonNull(metrics.mapNotNull { it.bmi }),
            ffmi = meanNonNull(metrics.mapNotNull { it.ffmi }),
            adjustedFfmi = meanNonNull(metrics.mapNotNull { it.adjustedFfmi }),
            muscleMassKg = meanNonNull(items.mapNotNull { it.muscleMassKg }),
            count = items.size,
        )
    }

    /** Buckets measurements into calendar weeks and averages each metric. */
    fun weeklyAverages(
        measurements: List<Measurement>,
        weekStart: WeekStart = WeekStart.MONDAY,
        zone: ZoneId = ZoneId.systemDefault(),
        heightM: Double? = null,
    ): List<WeekSummary> {
        val firstDay = weekStart.toDayOfWeek()
        return measurements
            .groupBy { startOfWeek(it.timestamp, firstDay, zone) }
            .map { (week, items) ->
                val metrics = heightM?.let { h -> items.map { BodyComposition.compute(it, h) } }
                WeekSummary(
                    weekStart = week,
                    avgWeightKg = mean(items.map { it.weightKg }),
                    avgBodyFatPercent = meanNonNull(items.mapNotNull { it.bodyFatPercent }),
                    avgLeanBodyMassKg = meanNonNull(items.mapNotNull {
                        leanBodyMassKgOrNull(it)
                    }),
                    avgMuscleMassKg = meanNonNull(items.mapNotNull { it.muscleMassKg }),
                    avgBmi = meanNonNull(metrics.orEmpty().mapNotNull { it.bmi }),
                    avgFfmi = meanNonNull(metrics.orEmpty().mapNotNull { it.ffmi }),
                    avgAdjustedFfmi = meanNonNull(metrics.orEmpty().mapNotNull { it.adjustedFfmi }),
                    count = items.size,
                )
            }
            .sortedBy { it.weekStart }
    }

    fun monthlyAverages(
        measurements: List<Measurement>,
        zone: ZoneId = ZoneId.systemDefault(),
        heightM: Double? = null,
    ): List<MonthSummary> =
        measurements
            .groupBy { YearMonth.from(it.timestamp.atZone(zone)) }
            .map { (month, items) ->
                val metrics = heightM?.let { h -> items.map { BodyComposition.compute(it, h) } }
                MonthSummary(
                    month = month,
                    avgWeightKg = mean(items.map { it.weightKg }),
                    avgBodyFatPercent = meanNonNull(items.mapNotNull { it.bodyFatPercent }),
                    avgLeanBodyMassKg = meanNonNull(items.mapNotNull {
                        leanBodyMassKgOrNull(it)
                    }),
                    avgMuscleMassKg = meanNonNull(items.mapNotNull { it.muscleMassKg }),
                    avgBmi = meanNonNull(metrics.orEmpty().mapNotNull { it.bmi }),
                    avgFfmi = meanNonNull(metrics.orEmpty().mapNotNull { it.ffmi }),
                    avgAdjustedFfmi = meanNonNull(metrics.orEmpty().mapNotNull { it.adjustedFfmi }),
                    count = items.size,
                )
            }
            .sortedBy { it.month }

    /** Weight change of the current (most recent) week vs the previous week. */
    fun weeklyWeightChange(
        measurements: List<Measurement>,
        weekStart: WeekStart = WeekStart.MONDAY,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Double? {
        val weeks = weeklyAverages(measurements, weekStart, zone)
        if (weeks.size < 2) return null
        val current = weeks.last().avgWeightKg ?: return null
        val previous = weeks[weeks.size - 2].avgWeightKg ?: return null
        return current - previous
    }

    /**
     * Weight change over the last 7 days relative to the latest
     * measurement: latest weight minus the weight of the measurement
     * closest to 7 days before it (within a ±2 day window).
     */
    fun changeOverLast7Days(
        measurements: List<Measurement>,
        now: Instant = Instant.now(),
    ): Double? {
        val latest = measurements.maxByOrNull { it.timestamp } ?: return null
        val target = latest.timestamp.minusSeconds(7 * 24 * 3600L)
        val windowStart = target.minusSeconds(2 * 24 * 3600L)
        val windowEnd = target.plusSeconds(2 * 24 * 3600L)
        val reference = measurements
            .filter { it.timestamp >= windowStart && it.timestamp <= windowEnd }
            .minByOrNull { java.time.Duration.between(target, it.timestamp).abs() }
            ?: return null
        return latest.weightKg - reference.weightKg
    }

    /**
     * Daily trailing 7-day rolling averages (including the current day),
     * one value per day of the requested range. Days without data within
     * the window yield null so charts can break the line instead of
     * inventing data.
     */
    data class DailyPoint(
        val date: LocalDate,
        val value: Double?,
        val sampleCount: Int,
    )

    fun rollingAverageSeries(
        measurements: List<Measurement>,
        from: LocalDate,
        to: LocalDate,
        windowDays: Int = 7,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<DailyPoint> {
        if (windowDays < 1) return emptyList()
        val byDay = measurements.groupBy { it.timestamp.atZone(zone).toLocalDate() }
        var date = from
        val out = ArrayList<DailyPoint>(0)
        while (!date.isAfter(to)) {
            val windowStart = date.minusDays((windowDays - 1).toLong())
            val windowItems = ArrayList<Measurement>()
            var d = windowStart
            while (!d.isAfter(date)) {
                byDay[d]?.let { windowItems.addAll(it) }
                d = d.plusDays(1)
            }
            val windowWeights = windowItems.map { it.weightKg }
            out += DailyPoint(
                date = date,
                value = if (windowWeights.isNotEmpty()) mean(windowWeights) else null,
                sampleCount = windowItems.size,
            )
            date = date.plusDays(1)
        }
        return out
    }

    /** Average of the given values; null when the list is empty. */
    fun mean(values: List<Double>): Double? =
        if (values.isEmpty()) null else values.sum() / values.size

    private fun meanNonNull(values: List<Double>): Double? = mean(values)

    private fun leanBodyMassKgOrNull(m: Measurement): Double? =
        if (m.bodyFatPercent != null && m.bodyFatPercent > 0) {
            val fat = m.weightKg * m.bodyFatPercent / 100.0
            val lbm = m.weightKg - fat
            if (lbm > 0) lbm else null
        } else null

    /** Start of the calendar week containing the instant. */
    fun startOfWeek(
        instant: Instant,
        firstDay: DayOfWeek,
        zone: ZoneId = ZoneId.systemDefault(),
    ): LocalDate =
        instant.atZone(zone).toLocalDate().with(TemporalAdjusters.previousOrSame(firstDay))

    fun startOfWeek(date: LocalDate, firstDay: DayOfWeek): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(firstDay))
}
