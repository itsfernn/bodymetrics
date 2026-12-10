package com.bodymetrics.app.data.backup

import com.bodymetrics.app.domain.model.Measurement
import com.bodymetrics.app.domain.model.MeasurementSource
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.random.Random

/**
 * Generates a realistic, clearly labelled demo data set: ~120 days of
 * morning weigh-ins with a gentle downward trend plus daily noise.
 * Every record is marked as [MeasurementSource.DEMO].
 */
object DemoDataGenerator {

    fun generate(
        days: Int = 120,
        seed: Long = 42,
        startWeightKg: Double = 84.0,
        endWeightKg: Double = 79.2,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<Measurement> {
        val random = Random(seed)
        val today = LocalDate.now(zone)
        val measurements = mutableListOf<Measurement>()
        val stepPerDay = (endWeightKg - startWeightKg) / days.toDouble()

        for (offset in days.toLong() downTo 0) {
            val date = today.minusDays(offset)
            if (date.isAfter(today)) continue
            val baseWeight = startWeightKg + (days - offset) * stepPerDay
            val noise = (random.nextDouble() - 0.5) * 0.9
            val weight = round2(baseWeight + noise)
            val bodyFat = round2(
                22.0 + (offset / days.toDouble()) * (20.2 - 22.0) + (random.nextDouble() - 0.5) * 0.8
            )
            val muscle = round2(weight * (0.42 + (random.nextDouble() - 0.5) * 0.01))
            val time = LocalTime.of(6 + random.nextInt(3), random.nextInt(60))
            val timestamp = date.atTime(time).atZone(zone).toInstant()
            measurements += Measurement(
                timestamp = timestamp,
                weightKg = weight,
                bodyFatPercent = bodyFat,
                muscleMassKg = muscle,
                notes = "Demo data",
                source = MeasurementSource.DEMO,
            )
        }
        return measurements
    }

    private fun round2(value: Double): Double = kotlin.math.round(value * 100) / 100.0
}
