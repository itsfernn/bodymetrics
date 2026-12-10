package com.bodymetrics.app.backup

import com.bodymetrics.app.data.backup.CsvCodec
import com.bodymetrics.app.domain.model.Measurement
import com.bodymetrics.app.domain.model.MeasurementSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class CsvCodecTest {

    private fun sample(id: Long, instant: String, weight: Double, fat: Double?, note: String?) =
        Measurement(
            id = id,
            timestamp = Instant.parse(instant),
            weightKg = weight,
            bodyFatPercent = fat,
            notes = note,
            source = MeasurementSource.MANUAL,
        )

    @Test
    fun `round trip preserves measurement data`() {
        val input = listOf(
            sample(1, "2024-01-01T08:00:00Z", 80.5, 18.2, "Morning"),
            sample(2, "2024-01-02T08:00:00Z", 79.8, null, null),
        )
        val csv = CsvCodec.encode(input)
        val parsed = CsvCodec.parse(csv)
        assertEquals(2, parsed.measurements.size)
        assertTrue(parsed.issues.isEmpty())

        val first = parsed.measurements[0]
        assertEquals(Instant.parse("2024-01-01T08:00:00Z"), first.timestamp)
        assertEquals(80.5, first.weightKg, 0.001)
        assertEquals(18.2, first.bodyFatPercent!!, 0.001)
        assertEquals("Morning", first.notes)

        val second = parsed.measurements[1]
        assertNull(second.bodyFatPercent)
        assertNull(second.notes)
    }

    @Test
    fun `notes containing commas and quotes survive`() {
        val note = "Felt good, \"strong\" day"
        val input = listOf(sample(1, "2024-01-01T08:00:00Z", 80.0, 20.0, note))
        val parsed = CsvCodec.parse(CsvCodec.encode(input))
        assertEquals(note, parsed.measurements[0].notes)
    }

    @Test
    fun `source is preserved`() {
        val input = listOf(
            sample(1, "2024-01-01T08:00:00Z", 80.0, 20.0, null)
                .copy(source = MeasurementSource.CSV_IMPORT),
        )
        val parsed = CsvCodec.parse(CsvCodec.encode(input))
        assertEquals(MeasurementSource.CSV_IMPORT, parsed.measurements[0].source)
    }

    @Test
    fun `invalid rows are skipped and reported`() {
        val csv = """
            timestamp,weight_kg,body_fat_percent,muscle_mass_kg,notes,source
            not-a-date,80,20,,,
            2024-01-01T08:00:00Z,not-a-number,20,,,
            2024-01-02T08:00:00Z,79,18,,,MANUAL
        """.trimIndent()
        val parsed = CsvCodec.parse(csv)
        assertEquals(1, parsed.measurements.size)
        assertEquals(79.0, parsed.measurements[0].weightKg, 0.001)
        assertEquals(2, parsed.issues.size)
    }

    @Test
    fun `missing header is reported but rows still parse`() {
        val csv = "2024-01-02T08:00:00Z,79,18,,,MANUAL"
        val parsed = CsvCodec.parse(csv)
        assertEquals(1, parsed.measurements.size)
        assertTrue(parsed.issues.isNotEmpty())
    }

    @Test
    fun `empty input yields an issue`() {
        val parsed = CsvCodec.parse("")
        assertTrue(parsed.measurements.isEmpty())
        assertTrue(parsed.issues.isNotEmpty())
    }
}
