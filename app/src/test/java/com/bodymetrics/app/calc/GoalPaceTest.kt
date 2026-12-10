package com.bodymetrics.app.calc

import com.bodymetrics.app.domain.calc.GoalPace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GoalPaceTest {

    private val dates = (1..10).map { LocalDate.of(2024, 1, it) }

    @Test
    fun `line interpolates linearly from start to goal date`() {
        val line = GoalPace.line(
            dates = dates,
            startIndex = 0,
            endIndex = 9,
            startWeight = 80.0,
            goalDate = LocalDate.of(2024, 1, 11),
            goalWeight = 78.0,
        )
        assertEquals(10, line.size)
        assertEquals(80.0, line.first().value, 0.001)
        // At Jan 10 (9 days of a 10-day span): 80 + (78-80)*0.9 = 78.2
        assertEquals(78.2, line.last().value, 0.001)
    }

    @Test
    fun `line is clamped once goal date is reached`() {
        val line = GoalPace.line(
            dates = dates,
            startIndex = 0,
            endIndex = 9,
            startWeight = 80.0,
            goalDate = LocalDate.of(2024, 1, 4),
            goalWeight = 76.0,
        )
        // Values past Jan 4 are clamped to the goal weight.
        assertEquals(76.0, line.last().value, 0.001)
    }

    @Test
    fun `line starts at first index and respects window`() {
        val line = GoalPace.line(
            dates = dates,
            startIndex = 2,
            endIndex = 5,
            startWeight = 80.0,
            goalDate = LocalDate.of(2024, 3, 1),
            goalWeight = 75.0,
        )
        assertEquals(4, line.size)
        assertEquals(2, line.first().xIndex)
        assertEquals(5, line.last().xIndex)
        assertEquals(80.0, line.first().value, 0.001)
    }

    @Test
    fun `line is empty when goal date is not after start`() {
        assertTrue(
            GoalPace.line(dates, 0, 9, 80.0, LocalDate.of(2024, 1, 1), 75.0).isEmpty()
        )
        assertTrue(
            GoalPace.line(dates, 0, 9, 80.0, LocalDate.of(2023, 12, 1), 75.0).isEmpty()
        )
    }

    @Test
    fun `line is empty for invalid indices`() {
        assertTrue(GoalPace.line(dates, -1, 9, 80.0, LocalDate.of(2024, 2, 1), 75.0).isEmpty())
        assertTrue(GoalPace.line(dates, 5, 3, 80.0, LocalDate.of(2024, 2, 1), 75.0).isEmpty())
        assertTrue(GoalPace.line(dates, 0, 20, 80.0, LocalDate.of(2024, 2, 1), 75.0).isEmpty())
    }
}
