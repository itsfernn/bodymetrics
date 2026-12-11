package com.bodymetrics.app.calc

import com.bodymetrics.app.domain.calc.GoalProgressCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalProgressTest {

    private val delta = 0.001f

    @Test
    fun `weight loss goal progresses from start toward target`() {
        val progress = GoalProgressCalculator.calculate(current = 78.0, target = 75.0, start = 80.0)!!
        assertEquals(0.4f, progress.fraction!!, delta)
        assertFalse(progress.reached)
    }

    @Test
    fun `weight gain goal progresses from start toward target`() {
        val progress = GoalProgressCalculator.calculate(current = 82.0, target = 85.0, start = 80.0)!!
        assertEquals(0.4f, progress.fraction!!, delta)
        assertFalse(progress.reached)
    }

    @Test
    fun `goal within tolerance counts as reached`() {
        val loss = GoalProgressCalculator.calculate(current = 75.02, target = 75.0, start = 80.0)!!
        assertTrue(loss.reached)
        assertEquals(1f, loss.fraction!!, delta)

        val gain = GoalProgressCalculator.calculate(current = 84.97, target = 85.0, start = 80.0)!!
        assertTrue(gain.reached)
    }

    @Test
    fun `goal at or past target is fully complete`() {
        val progress = GoalProgressCalculator.calculate(current = 74.0, target = 75.0, start = 80.0)!!
        assertTrue(progress.reached)
        assertEquals(1f, progress.fraction!!, delta)
    }

    @Test
    fun `missing start weight leaves fraction unknown`() {
        val progress = GoalProgressCalculator.calculate(current = 78.0, target = 75.0, start = null)!!
        assertNull(progress.fraction)
        assertFalse(progress.reached)
    }

    @Test
    fun `target equal to start is reached at the current value`() {
        val progress = GoalProgressCalculator.calculate(current = 75.0, target = 75.0, start = 75.0)!!
        assertTrue(progress.reached)
        assertEquals(1f, progress.fraction!!, delta)
    }

    @Test
    fun `missing current or target yields no progress`() {
        assertNull(GoalProgressCalculator.calculate(current = null, target = 75.0, start = 80.0))
        assertNull(GoalProgressCalculator.calculate(current = 78.0, target = null, start = 80.0))
    }
}
