package com.bodymetrics.app.domain.source

import com.bodymetrics.app.domain.model.Measurement
import com.bodymetrics.app.domain.model.MeasurementSource
import kotlinx.coroutines.flow.Flow

/**
 * Abstraction for anything that can produce measurements.
 *
 * Manual entry and CSV import already implement this behaviour through
 * [com.bodymetrics.app.data.MeasurementRepository]. Future Bluetooth
 * scale integrations (RENPHO or others) should implement a provider of
 * this shape and feed [MeasurementDraft]s into the repository, keeping
 * BLE code completely separate from the UI and calculation modules.
 */
interface MeasurementSourceProvider {
    val source: MeasurementSource
    fun measurements(): Flow<List<Measurement>>
}
