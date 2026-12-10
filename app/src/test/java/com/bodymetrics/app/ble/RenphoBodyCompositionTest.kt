package com.bodymetrics.app.ble

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RenphoBodyCompositionTest {

    @Test
    fun `male body fat matches regression`() {
        val bf = RenphoBodyComposition.bodyFatPercent(
            weightKg = 80.0,
            heightM = 1.8,
            age = 30,
            isMale = true,
            resistanceOhm = 500,
        )
        // bmi 24.6914; 1.524*24.6914 + 0.103*30 - 21.992 - 1 = ~17.73
        assertEquals(17.73, bf, 0.05)
    }

    @Test
    fun `female body fat matches regression`() {
        val bf = RenphoBodyComposition.bodyFatPercent(
            weightKg = 80.0,
            heightM = 1.8,
            age = 30,
            isMale = false,
            resistanceOhm = 500,
        )
        assertEquals(27.37, bf, 0.05)
    }

    @Test
    fun `body fat is clamped to a sane range`() {
        val high = RenphoBodyComposition.bodyFatPercent(200.0, 1.5, 90, true, 300)
        assertTrue(high <= 60.0)
        val low = RenphoBodyComposition.bodyFatPercent(40.0, 2.0, 18, true, 900)
        assertTrue(low >= 1.0)
    }

    @Test
    fun `missing height or impedance yields zero`() {
        assertEquals(0.0, RenphoBodyComposition.bodyFatPercent(80.0, 0.0, 30, true, 500), 0.0001)
        assertEquals(0.0, RenphoBodyComposition.bodyFatPercent(80.0, 1.8, 30, true, 0), 0.0001)
    }

    @Test
    fun `derived metrics are within plausible bounds`() {
        val bf = 20.0
        val water = RenphoBodyComposition.waterPercent(bf, true)
        val muscle = RenphoBodyComposition.skeletalMusclePercent(bf, true)
        val bone = RenphoBodyComposition.boneMassKg(80.0, bf, true)
        val protein = RenphoBodyComposition.proteinPercent(bf, true)
        assertTrue(water in 20.0..80.0)
        assertTrue(muscle in 17.5..70.0)
        assertTrue(bone in 1.0..7.0)
        assertTrue(protein in 5.0..24.0)
    }
}
