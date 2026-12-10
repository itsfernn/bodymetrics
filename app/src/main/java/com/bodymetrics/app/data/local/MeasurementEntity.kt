package com.bodymetrics.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "measurements")
data class MeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampEpochMillis: Long,
    val weightKg: Double,
    val bodyFatPercent: Double?,
    val muscleMassKg: Double?,
    val notes: String?,
    val source: String,
)
