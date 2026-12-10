package com.bodymetrics.app.domain.calc

import com.bodymetrics.app.domain.model.UnitSystem

/**
 * Pure input validation for manual measurement entry. Kept free of
 * Android dependencies so it can be unit tested and reused by other
 * entry sources (e.g. a future scale import review screen).
 */
object InputValidation {

    private const val KG_TO_LB = 2.2046226218
    private const val MIN_WEIGHT_KG = 15.0
    private const val MAX_WEIGHT_KG = 500.0
    private const val MAX_BODY_FAT_PERCENT = 75.0

    data class ValidatedMeasurement(
        val weightKg: Double? = null,
        val bodyFatPercent: Double? = null,
        val muscleMassKg: Double? = null,
        val error: String? = null,
    ) {
        val isValid: Boolean get() = error == null
    }

    fun validate(
        weightRaw: String,
        bodyFatRaw: String,
        muscleMassRaw: String,
        unit: UnitSystem,
    ): ValidatedMeasurement {
        val weightKg = parseWeightKg(weightRaw, unit)
            ?: return ValidatedMeasurement(error = "Please enter a valid weight")
        if (weightKg < MIN_WEIGHT_KG || weightKg > MAX_WEIGHT_KG) {
            return ValidatedMeasurement(error = "Weight looks out of range")
        }

        val bodyFat = parseNumber(bodyFatRaw)
        if (bodyFatRaw.isNotBlank()) {
            if (bodyFat == null || bodyFat <= 0 || bodyFat > MAX_BODY_FAT_PERCENT) {
                return ValidatedMeasurement(
                    error = "Body fat must be between 1 and ${MAX_BODY_FAT_PERCENT.toInt()} %"
                )
            }
        }

        var muscleKg: Double? = null
        if (muscleMassRaw.isNotBlank()) {
            val muscleDisplay = parseNumber(muscleMassRaw)
            if (muscleDisplay == null || muscleDisplay <= 0) {
                return ValidatedMeasurement(error = "Muscle mass must be a positive number")
            }
            muscleKg = if (unit == UnitSystem.IMPERIAL) muscleDisplay / KG_TO_LB else muscleDisplay
            if (muscleKg > weightKg) {
                return ValidatedMeasurement(error = "Muscle mass can't exceed total weight")
            }
        }

        return ValidatedMeasurement(
            weightKg = weightKg,
            bodyFatPercent = bodyFat,
            muscleMassKg = muscleKg,
        )
    }

    /** Converts a raw weight string in the given unit to kilograms, or null. */
    fun parseWeightKg(raw: String, unit: UnitSystem): Double? {
        val value = parseNumber(raw) ?: return null
        if (!value.isFinite() || value <= 0) return null
        return if (unit == UnitSystem.IMPERIAL) value / KG_TO_LB else value
    }

    /** Parses an optional decimal that may use a comma as the separator. */
    fun parseNumber(raw: String): Double? =
        raw.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }
}
