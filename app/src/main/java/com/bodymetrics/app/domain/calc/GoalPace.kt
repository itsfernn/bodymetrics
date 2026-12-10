package com.bodymetrics.app.domain.calc

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Computes the straight-line "pace" from a starting measurement to a goal
 * target date. Values are clamped to the goal once the target date is
 * reached. Pure and unit-testable.
 */
object GoalPace {

    data class PacePoint(val xIndex: Int, val value: Double)

    fun line(
        dates: List<LocalDate>,
        startIndex: Int,
        endIndex: Int,
        startWeight: Double,
        goalDate: LocalDate,
        goalWeight: Double,
    ): List<PacePoint> {
        if (startIndex < 0 || endIndex < startIndex || endIndex >= dates.size) return emptyList()
        val startDate = dates[startIndex]
        if (!goalDate.isAfter(startDate)) return emptyList()
        val totalDays = ChronoUnit.DAYS.between(startDate, goalDate).toDouble().coerceAtLeast(1.0)
        return (startIndex..endIndex).map { i ->
            val elapsed = ChronoUnit.DAYS.between(startDate, dates[i]).toDouble()
            val t = (elapsed / totalDays).coerceIn(0.0, 1.0)
            PacePoint(i, startWeight + (goalWeight - startWeight) * t)
        }
    }
}
