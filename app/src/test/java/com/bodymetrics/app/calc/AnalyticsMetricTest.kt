package com.bodymetrics.app.calc

import com.bodymetrics.app.domain.model.AnalyticsMetric
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalyticsMetricTest {

    @Test
    fun `parse order keeps known metrics and appends missing ones`() {
        val parsed = AnalyticsMetric.parseOrder("BODY_FAT,WEIGHT,UNKNOWN")
        assertEquals(AnalyticsMetric.BODY_FAT, parsed[0])
        assertEquals(AnalyticsMetric.WEIGHT, parsed[1])
        assertEquals(AnalyticsMetric.entries.size, parsed.size)
        assertTrue(parsed.containsAll(AnalyticsMetric.entries))
    }

    @Test
    fun `parse hidden ignores unknown names`() {
        assertEquals(
            setOf(AnalyticsMetric.BMI),
            AnalyticsMetric.parseHidden("BMI,NOT_A_METRIC"),
        )
    }

    @Test
    fun `csv round trip preserves order`() {
        val order = listOf(
            AnalyticsMetric.BMI,
            AnalyticsMetric.WEIGHT,
            AnalyticsMetric.FFMI,
        )
        val parsed = AnalyticsMetric.parseOrder(AnalyticsMetric.toCsv(order))
        assertEquals(order, parsed.take(order.size))
    }
}
