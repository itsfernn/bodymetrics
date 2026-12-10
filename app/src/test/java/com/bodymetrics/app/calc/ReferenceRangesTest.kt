package com.bodymetrics.app.calc

import com.bodymetrics.app.domain.calc.MetricRange
import com.bodymetrics.app.domain.calc.RangeTone
import com.bodymetrics.app.domain.calc.ReferenceRanges
import com.bodymetrics.app.domain.model.ReferenceSex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReferenceRangesTest {

    @Test
    fun `bmi selects healthy band`() {
        val range = ReferenceRanges.bmi(22.0)!!
        assertEquals("Healthy weight", range.band.label)
        assertEquals(RangeTone.GOOD, range.band.tone)
    }

    @Test
    fun `bmi selects overweight and obesity bands`() {
        assertEquals("Overweight", ReferenceRanges.bmi(27.0)!!.band.label)
        assertEquals("Class 1 obesity", ReferenceRanges.bmi(31.0)!!.band.label)
        assertEquals(RangeTone.HOT, ReferenceRanges.bmi(41.0)!!.band.tone)
    }

    @Test
    fun `bmi fraction is clamped`() {
        assertTrue(ReferenceRanges.bmi(10.0)!!.fraction == 0f)
        assertTrue(ReferenceRanges.bmi(80.0)!!.fraction == 1f)
    }

    @Test
    fun `body fat requires a reference sex`() {
        assertNull(ReferenceRanges.bodyFat(20.0, null))
    }

    @Test
    fun `body fat bands differ by sex`() {
        // 16% is the fitness range for men but very lean for women.
        assertEquals("Fitness", ReferenceRanges.bodyFat(16.0, ReferenceSex.MALE)!!.band.label)
        assertEquals("Athletic", ReferenceRanges.bodyFat(16.0, ReferenceSex.FEMALE)!!.band.label)
    }

    @Test
    fun `ffmi requires a reference sex`() {
        assertNull(ReferenceRanges.ffmi(21.0, null))
    }

    @Test
    fun `ffmi selects interpretation band`() {
        assertEquals("Average", ReferenceRanges.ffmi(19.0, ReferenceSex.MALE)!!.band.label)
        assertEquals("Above average", ReferenceRanges.ffmi(21.0, ReferenceSex.MALE)!!.band.label)
        assertEquals("Superior", ReferenceRanges.ffmi(24.0, ReferenceSex.MALE)!!.band.label)
        assertEquals("Exceptional", ReferenceRanges.ffmi(25.0, ReferenceSex.FEMALE)!!.band.label)
    }

    @Test
    fun `ffmi scale spans the male band range`() {
        val range = ReferenceRanges.ffmi(22.0, ReferenceSex.MALE)!!
        assertEquals(14.0, range.scaleMin, 0.001)
        assertEquals(32.0, range.scaleMax, 0.001)
    }

    @Test
    fun `null value returns null for bmi`() {
        assertNull(ReferenceRanges.bmi(null))
    }

    @Test
    fun `every band has a description`() {
        val bands: List<MetricRange> = listOfNotNull(
            ReferenceRanges.bmi(22.0),
            ReferenceRanges.bodyFat(20.0, ReferenceSex.MALE),
            ReferenceRanges.bodyFat(20.0, ReferenceSex.FEMALE),
            ReferenceRanges.ffmi(20.0, ReferenceSex.MALE),
            ReferenceRanges.ffmi(20.0, ReferenceSex.FEMALE),
        )
        bands.forEach { range ->
            assertTrue(range.bands.all { it.description.isNotBlank() })
        }
    }
}
