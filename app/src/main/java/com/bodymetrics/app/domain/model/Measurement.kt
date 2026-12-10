package com.bodymetrics.app.domain.model

import java.time.Instant
import java.time.ZoneId

/**
 * A single body measurement. Weight is always stored in kilograms
 * internally; unit conversion happens only at the UI boundary.
 */
data class Measurement(
    val id: Long = 0L,
    val timestamp: Instant,
    val weightKg: Double,
    val bodyFatPercent: Double? = null,
    val muscleMassKg: Double? = null,
    val notes: String? = null,
    val source: MeasurementSource = MeasurementSource.MANUAL,
)

/**
 * A measurement that has not been persisted yet (e.g. incoming data
 * from a future Bluetooth scale provider).
 */
data class MeasurementDraft(
    val timestamp: Instant,
    val weightKg: Double,
    val bodyFatPercent: Double? = null,
    val muscleMassKg: Double? = null,
    val notes: String? = null,
    val source: MeasurementSource = MeasurementSource.MANUAL,
) {
    fun toMeasurement(id: Long = 0L) = Measurement(
        id = id,
        timestamp = timestamp,
        weightKg = weightKg,
        bodyFatPercent = bodyFatPercent,
        muscleMassKg = muscleMassKg,
        notes = notes,
        source = source,
    )
}

fun Instant.toLocalDate(zone: ZoneId = ZoneId.systemDefault()) =
    atZone(zone).toLocalDate()
