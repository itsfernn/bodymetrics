package com.bodymetrics.app.calc

import com.bodymetrics.app.domain.calc.Analytics
import com.bodymetrics.app.domain.model.Measurement
import com.bodymetrics.app.domain.model.WeekStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class AnalyticsTest {

    private val zone = ZoneId.of("UTC")
    private val delta = 0.001

    private fun measurement(date: String, weight: Double, bodyFat: Double? = null): Measurement {
        val instant = LocalDate.parse(date).atTime(8, 0).atZone(zone).toInstant()
        return Measurement(timestamp = instant, weightKg = weight, bodyFatPercent = bodyFat)
    }

    @Test
    fun `mean returns null for empty list`() {
        assertNull(Analytics.mean(emptyList()))
    }

    @Test
    fun `mean averages values`() {
        assertEquals(81.0, Analytics.mean(listOf(80.0, 82.0))!!, delta)
    }

    @Test
    fun `weekly averages bucket by monday`() {
        val data = listOf(
            measurement("2024-01-01", 80.0, 20.0), // Mon
            measurement("2024-01-03", 82.0, 22.0), // Wed
            measurement("2024-01-07", 83.0, 24.0), // Sun (same ISO week)
            measurement("2024-01-08", 84.0, 26.0), // next Mon
        )
        val weeks = Analytics.weeklyAverages(data, WeekStart.MONDAY, zone)
        assertEquals(2, weeks.size)
        assertEquals(LocalDate.parse("2024-01-01"), weeks[0].weekStart)
        assertEquals(81.6667, weeks[0].avgWeightKg!!, delta)
        assertEquals(22.0, weeks[0].avgBodyFatPercent!!, delta)
        assertEquals(3, weeks[0].count)
        assertEquals(LocalDate.parse("2024-01-08"), weeks[1].weekStart)
        assertEquals(84.0, weeks[1].avgWeightKg!!, delta)
    }

    @Test
    fun `weekly and monthly averages include bmi and ffmi when height is known`() {
        val data = listOf(
            measurement("2024-01-01", 80.0, 20.0),
            measurement("2024-01-03", 82.0, 22.0),
        )
        val week = Analytics.weeklyAverages(
            measurements = data,
            weekStart = WeekStart.MONDAY,
            zone = zone,
            heightM = 1.8,
        ).single()
        assertEquals(25.0, week.avgBmi!!, delta)
        assertEquals(week.avgFfmi!!, week.avgAdjustedFfmi!!, delta)

        val month = Analytics.monthlyAverages(data, zone, heightM = 1.8).single()
        assertEquals(25.0, month.avgBmi!!, delta)
        assertEquals(month.avgFfmi!!, month.avgAdjustedFfmi!!, delta)
    }

    @Test
    fun `weekly averages bucket by sunday`() {
        val data = listOf(
            measurement("2024-01-01", 80.0, 20.0),
            measurement("2024-01-03", 82.0, 22.0),
            measurement("2024-01-07", 83.0, 24.0),
            measurement("2024-01-08", 84.0, 26.0),
        )
        val weeks = Analytics.weeklyAverages(data, WeekStart.SUNDAY, zone)
        // Sunday-start weeks: 2023-12-31 {Jan1, Jan3}, 2024-01-07 {Jan7, Jan8}
        assertEquals(2, weeks.size)
        assertEquals(LocalDate.parse("2023-12-31"), weeks[0].weekStart)
        assertEquals(81.0, weeks[0].avgWeightKg!!, delta)
        assertEquals(2, weeks[0].count)
        assertEquals(LocalDate.parse("2024-01-07"), weeks[1].weekStart)
        assertEquals(83.5, weeks[1].avgWeightKg!!, delta)
        assertEquals(2, weeks[1].count)
    }

    @Test
    fun `weekly weight change compares last two weeks`() {
        val data = listOf(
            measurement("2024-01-01", 80.0),
            measurement("2024-01-08", 84.0),
        )
        val change = Analytics.weeklyWeightChange(data, WeekStart.MONDAY, zone)
        assertEquals(4.0, change!!, delta)
    }

    @Test
    fun `weekly weight change is null with fewer than two weeks`() {
        val data = listOf(measurement("2024-01-01", 80.0))
        assertNull(Analytics.weeklyWeightChange(data, WeekStart.MONDAY, zone))
    }

    @Test
    fun `change over last 7 days uses nearest reference measurement`() {
        val data = listOf(
            measurement("2024-01-04", 72.0),
            measurement("2024-01-11", 70.0),
        )
        val change = Analytics.changeOverLast7Days(data)
        // latest Jan 11 minus reference closest to Jan 4 -> Jan 4
        assertEquals(-2.0, change!!, delta)
    }

    @Test
    fun `change over last 7 days is null without reference`() {
        val data = listOf(
            measurement("2024-01-01", 72.0),
            measurement("2024-03-01", 70.0),
        )
        assertNull(Analytics.changeOverLast7Days(data))
    }

    @Test
    fun `rolling average uses trailing window`() {
        val data = listOf(
            measurement("2024-01-01", 80.0),
            measurement("2024-01-07", 88.0),
        )
        val series = Analytics.rollingAverageSeries(
            measurements = data,
            from = LocalDate.parse("2024-01-01"),
            to = LocalDate.parse("2024-01-07"),
            windowDays = 7,
            zone = zone,
        )
        assertEquals(7, series.size)
        assertEquals(80.0, series.first().value!!, delta)
        // Jan 7 window = Jan 1..Jan 7 -> (80 + 88) / 2
        assertEquals(84.0, series.last().value!!, delta)
    }

    @Test
    fun `rolling average leaves gaps as null`() {
        val data = listOf(measurement("2024-01-01", 80.0))
        val series = Analytics.rollingAverageSeries(
            measurements = data,
            from = LocalDate.parse("2024-01-20"),
            to = LocalDate.parse("2024-01-22"),
            windowDays = 7,
            zone = zone,
        )
        assertEquals(3, series.size)
        assertTrue(series.all { it.value == null })
    }

    @Test
    fun `monthly averages group by calendar month`() {
        val data = listOf(
            measurement("2024-01-05", 80.0, 20.0),
            measurement("2024-01-25", 82.0, 22.0),
            measurement("2024-02-10", 78.0, 18.0),
        )
        val months = Analytics.monthlyAverages(data, zone)
        assertEquals(2, months.size)
        assertEquals(81.0, months[0].avgWeightKg!!, delta)
        assertEquals(21.0, months[0].avgBodyFatPercent!!, delta)
        assertEquals(78.0, months[1].avgWeightKg!!, delta)
    }

    @Test
    fun `start of week uses previous or same day`() {
        val start = Analytics.startOfWeek(LocalDate.parse("2024-01-03"), java.time.DayOfWeek.MONDAY)
        assertEquals(LocalDate.parse("2024-01-01"), start)
    }

    @Test
    fun `latest week snapshot averages the newest week`() {
        val data = listOf(
            measurement("2024-01-01", 80.0, 20.0),
            measurement("2024-01-03", 82.0, 22.0),
            measurement("2024-01-08", 84.0, 24.0),
            measurement("2024-01-09", 86.0, 26.0),
        )
        val snap = Analytics.latestWeekSnapshot(data, heightM = 1.8, weekStart = WeekStart.MONDAY, zone = zone)
        assertEquals(LocalDate.parse("2024-01-08"), snap.weekStart)
        assertEquals(85.0, snap.weightKg!!, delta)
        assertEquals(25.0, snap.bodyFatPercent!!, delta)
        // lean = (84*0.76 + 86*0.74) / 2
        assertEquals(63.74, snap.leanMassKg!!, delta)
        assertEquals(2, snap.count)
        assertTrue(snap.bmi != null)
        assertTrue(snap.ffmi != null)
    }

    @Test
    fun `latest week snapshot is empty without data`() {
        val snap = Analytics.latestWeekSnapshot(emptyList(), 1.8, WeekStart.MONDAY, zone)
        assertFalse(snap.hasData)
        assertNull(snap.weightKg)
    }

    @Test
    fun `latest week snapshot handles missing height`() {
        val data = listOf(measurement("2024-01-01", 80.0, 20.0))
        val snap = Analytics.latestWeekSnapshot(data, heightM = null, weekStart = WeekStart.MONDAY, zone = zone)
        assertNull(snap.bmi)
        assertNull(snap.ffmi)
        assertEquals(80.0, snap.weightKg!!, delta)
        assertEquals(64.0, snap.leanMassKg!!, delta)
    }
}
