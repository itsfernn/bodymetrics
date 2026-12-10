package com.bodymetrics.app.calc

import com.bodymetrics.app.domain.calc.BodyComposition
import com.bodymetrics.app.domain.model.Measurement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class BodyCompositionTest {

    private val delta = 0.001

    @Test
    fun `bmi is weight over height squared`() {
        val bmi = BodyComposition.bmi(weightKg = 80.0, heightM = 1.8)
        assertEquals(24.6913, bmi!!, delta)
    }

    @Test
    fun `bmi returns null for missing or invalid inputs`() {
        assertNull(BodyComposition.bmi(null, 1.8))
        assertNull(BodyComposition.bmi(80.0, null))
        assertNull(BodyComposition.bmi(80.0, 0.0))
        assertNull(BodyComposition.bmi(0.0, 1.8))
        assertNull(BodyComposition.bmi(-5.0, 1.8))
    }

    @Test
    fun `fat mass is weight times body fat percentage`() {
        assertEquals(16.0, BodyComposition.fatMass(80.0, 20.0)!!, delta)
    }

    @Test
    fun `fat mass requires both weight and body fat`() {
        assertNull(BodyComposition.fatMass(80.0, null))
        assertNull(BodyComposition.fatMass(null, 20.0))
        assertNull(BodyComposition.fatMass(80.0, 0.0))
    }

    @Test
    fun `lean body mass subtracts fat mass`() {
        assertEquals(64.0, BodyComposition.leanBodyMass(80.0, 20.0)!!, delta)
    }

    @Test
    fun `lean body mass is null without body fat`() {
        assertNull(BodyComposition.leanBodyMass(80.0, null))
    }

    @Test
    fun `ffmi is lean mass over height squared`() {
        // 64 / 1.8^2 = 19.7531
        assertEquals(19.7531, BodyComposition.ffmi(64.0, 1.8)!!, delta)
    }

    @Test
    fun `adjusted ffmi normalizes to 1_8 metres`() {
        val ffmi = BodyComposition.ffmi(64.0, 1.7)!! // 64 / 2.89 = 22.1453
        val adjusted = BodyComposition.adjustedFfmi(ffmi, 1.7)!!
        // 22.1453 + 6.1 * (1.8 - 1.7) = 22.7553
        assertEquals(22.7553, adjusted, delta)
    }

    @Test
    fun `adjusted ffmi equals ffmi at reference height`() {
        val ffmi = BodyComposition.ffmi(64.0, 1.8)!!
        val adjusted = BodyComposition.adjustedFfmi(ffmi, 1.8)!!
        assertEquals(ffmi, adjusted, delta)
    }

    @Test
    fun `compute derives all metrics when inputs present`() {
        val m = Measurement(
            timestamp = Instant.EPOCH,
            weightKg = 80.0,
            bodyFatPercent = 20.0,
            muscleMassKg = 35.0,
        )
        val metrics = BodyComposition.compute(m, 1.8)
        assertEquals(24.6913, metrics.bmi!!, delta)
        assertEquals(16.0, metrics.fatMassKg!!, delta)
        assertEquals(64.0, metrics.leanBodyMassKg!!, delta)
        assertEquals(19.7531, metrics.ffmi!!, delta)
    }

    @Test
    fun `compute handles missing height gracefully`() {
        val m = Measurement(
            timestamp = Instant.EPOCH,
            weightKg = 80.0,
            bodyFatPercent = 20.0,
        )
        val metrics = BodyComposition.compute(m, null)
        assertNull(metrics.bmi)
        assertNull(metrics.ffmi)
        assertNull(metrics.adjustedFfmi)
        // These do not depend on height.
        assertEquals(16.0, metrics.fatMassKg!!, delta)
        assertEquals(64.0, metrics.leanBodyMassKg!!, delta)
    }

    @Test
    fun `compute handles missing body fat gracefully`() {
        val m = Measurement(timestamp = Instant.EPOCH, weightKg = 80.0)
        val metrics = BodyComposition.compute(m, 1.8)
        assertEquals(24.6913, metrics.bmi!!, delta)
        assertNull(metrics.fatMassKg)
        assertNull(metrics.leanBodyMassKg)
        assertNull(metrics.ffmi)
    }
}
