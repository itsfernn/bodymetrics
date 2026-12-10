package com.bodymetrics.app.domain.model

/**
 * Where a measurement came from. Kept generic so additional scale
 * manufacturers or import mechanisms can be added without touching
 * the database schema or the calculation layer.
 */
enum class MeasurementSource {
    MANUAL,
    RENPHO,
    OTHER_BLE_SCALE,
    CSV_IMPORT,
    DEMO;

    companion object {
        fun fromRaw(raw: String?): MeasurementSource =
            entries.firstOrNull { it.name == raw } ?: MANUAL
    }
}
