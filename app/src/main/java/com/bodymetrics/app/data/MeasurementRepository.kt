package com.bodymetrics.app.data

import com.bodymetrics.app.data.local.MeasurementDao
import com.bodymetrics.app.data.local.MeasurementEntity
import com.bodymetrics.app.domain.model.Measurement
import com.bodymetrics.app.domain.model.MeasurementDraft
import com.bodymetrics.app.domain.model.MeasurementSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant

/**
 * Single write/read path for measurements, independent of their source.
 * Manual entry, CSV import and future Bluetooth providers all flow
 * through here as [MeasurementDraft]s carrying a [MeasurementSource].
 */
class MeasurementRepository(private val dao: MeasurementDao) {

    fun observeAll(): Flow<List<Measurement>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observeCount(): Flow<Int> = dao.observeCount()

    suspend fun getAll(): List<Measurement> = dao.getAllAsc().map { it.toDomain() }

    suspend fun getById(id: Long): Measurement? = dao.getById(id)?.toDomain()

    suspend fun getBetween(from: Instant, to: Instant): List<Measurement> =
        dao.getBetween(from.toEpochMilli(), to.toEpochMilli()).map { it.toDomain() }

    suspend fun add(draft: MeasurementDraft): Long =
        dao.insert(draft.toEntity(id = 0L))

    suspend fun update(measurement: Measurement) {
        dao.insert(measurement.toEntity())
    }

    suspend fun upsertAll(measurements: List<Measurement>) {
        dao.insertAll(measurements.map { it.toEntity() })
    }

    suspend fun delete(id: Long) {
        dao.getById(id)?.let { dao.delete(it) }
    }

    suspend fun deleteAll() = dao.deleteAll()

    private fun MeasurementEntity.toDomain() = Measurement(
        id = id,
        timestamp = Instant.ofEpochMilli(timestampEpochMillis),
        weightKg = weightKg,
        bodyFatPercent = bodyFatPercent,
        muscleMassKg = muscleMassKg,
        notes = notes,
        source = MeasurementSource.fromRaw(source),
    )

    private fun Measurement.toEntity() = MeasurementEntity(
        id = id,
        timestampEpochMillis = timestamp.toEpochMilli(),
        weightKg = weightKg,
        bodyFatPercent = bodyFatPercent,
        muscleMassKg = muscleMassKg,
        notes = notes,
        source = source.name,
    )

    private fun MeasurementDraft.toEntity(id: Long) = MeasurementEntity(
        id = id,
        timestampEpochMillis = timestamp.toEpochMilli(),
        weightKg = weightKg,
        bodyFatPercent = bodyFatPercent,
        muscleMassKg = muscleMassKg,
        notes = notes,
        source = source.name,
    )
}
