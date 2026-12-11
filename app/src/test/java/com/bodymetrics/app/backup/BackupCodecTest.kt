package com.bodymetrics.app.backup

import com.bodymetrics.app.data.backup.BackupCodec
import com.bodymetrics.app.domain.model.AnalyticsMetric
import com.bodymetrics.app.domain.model.Goals
import com.bodymetrics.app.domain.model.Measurement
import com.bodymetrics.app.domain.model.MeasurementSource
import com.bodymetrics.app.domain.model.ThemeMode
import com.bodymetrics.app.domain.model.UnitSystem
import com.bodymetrics.app.domain.model.UserProfile
import com.bodymetrics.app.domain.model.WeekStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class BackupCodecTest {

    @Test
    fun `backup round trip preserves all data`() {
        val data = BackupCodec.BackupData(
            profile = UserProfile(
                heightCm = 181.5,
                dateOfBirth = LocalDate.of(1990, 5, 17),
                unitSystem = UnitSystem.IMPERIAL,
                weekStart = WeekStart.SUNDAY,
                themeMode = ThemeMode.DARK,
                analyticsOrder = listOf(
                    AnalyticsMetric.BMI,
                    AnalyticsMetric.WEIGHT,
                    AnalyticsMetric.LEAN_MASS,
                ),
                analyticsHidden = setOf(
                    AnalyticsMetric.BODY_FAT,
                    AnalyticsMetric.MUSCLE_MASS,
                ),
            ),
            goals = Goals(
                targetWeightKg = 75.0,
                targetBodyFatPercent = 15.0,
                targetFfmi = 21.0,
                targetDate = LocalDate.of(2027, 1, 1),
            ),
            measurements = listOf(
                Measurement(
                    timestamp = Instant.parse("2024-01-01T08:00:00Z"),
                    weightKg = 80.5,
                    bodyFatPercent = 18.2,
                    muscleMassKg = 35.1,
                    notes = "Backup test",
                    source = MeasurementSource.MANUAL,
                ),
            ),
        )

        val json = BackupCodec.encode(data)
        val decoded = BackupCodec.decode(json).getOrThrow()

        assertEquals(181.5, decoded.profile.heightCm!!, 0.001)
        assertEquals(LocalDate.of(1990, 5, 17), decoded.profile.dateOfBirth)
        assertEquals(UnitSystem.IMPERIAL, decoded.profile.unitSystem)
        assertEquals(WeekStart.SUNDAY, decoded.profile.weekStart)
        assertEquals(ThemeMode.DARK, decoded.profile.themeMode)
        assertEquals(
            listOf(AnalyticsMetric.BMI, AnalyticsMetric.WEIGHT, AnalyticsMetric.LEAN_MASS),
            decoded.profile.analyticsOrder.take(3),
        )
        assertEquals(AnalyticsMetric.entries.size, decoded.profile.analyticsOrder.size)
        assertEquals(
            setOf(AnalyticsMetric.BODY_FAT, AnalyticsMetric.MUSCLE_MASS),
            decoded.profile.analyticsHidden,
        )

        assertEquals(75.0, decoded.goals.targetWeightKg!!, 0.001)
        assertEquals(15.0, decoded.goals.targetBodyFatPercent!!, 0.001)
        assertEquals(21.0, decoded.goals.targetFfmi!!, 0.001)
        assertEquals(LocalDate.of(2027, 1, 1), decoded.goals.targetDate)

        assertEquals(1, decoded.measurements.size)
        val m = decoded.measurements[0]
        assertEquals(Instant.parse("2024-01-01T08:00:00Z"), m.timestamp)
        assertEquals(80.5, m.weightKg, 0.001)
        assertEquals(18.2, m.bodyFatPercent!!, 0.001)
        assertEquals(35.1, m.muscleMassKg!!, 0.001)
        assertEquals("Backup test", m.notes)
    }

    @Test
    fun `invalid backup fails gracefully`() {
        val result = BackupCodec.decode("{ not valid json")
        assertTrue(result.isFailure)
    }

    @Test
    fun `foreign json is rejected`() {
        val result = BackupCodec.decode("""{"hello":"world"}""")
        assertTrue(result.isFailure)
    }
}
