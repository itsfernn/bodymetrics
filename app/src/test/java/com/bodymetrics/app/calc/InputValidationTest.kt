package com.bodymetrics.app.calc

import com.bodymetrics.app.domain.calc.InputValidation
import com.bodymetrics.app.domain.model.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InputValidationTest {

    private val delta = 0.001

    @Test
    fun `valid metric measurement passes`() {
        val result = InputValidation.validate("80.5", "18.2", "35", UnitSystem.METRIC)
        assertTrue(result.isValid)
        assertEquals(80.5, result.weightKg!!, delta)
        assertEquals(18.2, result.bodyFatPercent!!, delta)
        assertEquals(35.0, result.muscleMassKg!!, delta)
    }

    @Test
    fun `comma decimal separator is accepted`() {
        val result = InputValidation.validate("80,5", "18,2", "", UnitSystem.METRIC)
        assertTrue(result.isValid)
        assertEquals(80.5, result.weightKg!!, delta)
        assertEquals(18.2, result.bodyFatPercent!!, delta)
        assertNull(result.muscleMassKg)
    }

    @Test
    fun `imperial weight is converted to kilograms`() {
        val result = InputValidation.validate("176.4", "", "", UnitSystem.IMPERIAL)
        assertTrue(result.isValid)
        // 176.4 lb ~= 80.01 kg
        assertEquals(80.01, result.weightKg!!, 0.05)
    }

    @Test
    fun `blank weight is rejected`() {
        val result = InputValidation.validate("", "", "", UnitSystem.METRIC)
        assertFalse(result.isValid)
        assertEquals("Please enter a valid weight", result.error)
    }

    @Test
    fun `non numeric weight is rejected`() {
        val result = InputValidation.validate("abc", "", "", UnitSystem.METRIC)
        assertFalse(result.isValid)
    }

    @Test
    fun `negative and zero weight rejected`() {
        assertFalse(InputValidation.validate("-5", "", "", UnitSystem.METRIC).isValid)
        assertFalse(InputValidation.validate("0", "", "", UnitSystem.METRIC).isValid)
    }

    @Test
    fun `out of range weight rejected`() {
        assertFalse(InputValidation.validate("5", "", "", UnitSystem.METRIC).isValid)
        assertFalse(InputValidation.validate("900", "", "", UnitSystem.METRIC).isValid)
    }

    @Test
    fun `body fat above maximum rejected`() {
        val result = InputValidation.validate("80", "80", "", UnitSystem.METRIC)
        assertFalse(result.isValid)
    }

    @Test
    fun `negative body fat rejected`() {
        assertFalse(InputValidation.validate("80", "-2", "", UnitSystem.METRIC).isValid)
    }

    @Test
    fun `muscle mass larger than weight rejected`() {
        val result = InputValidation.validate("80", "", "90", UnitSystem.METRIC)
        assertFalse(result.isValid)
    }

    @Test
    fun `parse weight handles nulls and invalid input`() {
        assertNull(InputValidation.parseWeightKg("", UnitSystem.METRIC))
        assertNull(InputValidation.parseWeightKg("abc", UnitSystem.METRIC))
        assertNull(InputValidation.parseWeightKg("-1", UnitSystem.METRIC))
    }
}
