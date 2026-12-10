package com.bodymetrics.app.domain.calc

import com.bodymetrics.app.domain.model.BodyMetrics
import com.bodymetrics.app.domain.model.Measurement

/**
 * Pure, unit-testable body composition math.
 *
 * All formulas use kilograms and metres internally.
 * Every function returns null for missing or invalid inputs instead of
 * producing nonsense values.
 */
object BodyComposition {

    /** BMI = weight [kg] / height [m]^2 */
    fun bmi(weightKg: Double?, heightM: Double?): Double? {
        if (weightKg == null || !isValidPositive(weightKg)) return null
        if (heightM == null || !isValidPositive(heightM)) return null
        return weightKg / (heightM * heightM)
    }

    /** Fat mass = weight [kg] x body-fat percentage / 100 */
    fun fatMass(weightKg: Double?, bodyFatPercent: Double?): Double? {
        if (weightKg == null || !isValidPositive(weightKg)) return null
        if (bodyFatPercent == null || !isValidPositive(bodyFatPercent)) return null
        return weightKg * bodyFatPercent / 100.0
    }

    /** Lean body mass = weight [kg] - fat mass [kg] */
    fun leanBodyMass(weightKg: Double?, bodyFatPercent: Double?): Double? {
        val fat = fatMass(weightKg, bodyFatPercent) ?: return null
        val weight = weightKg ?: return null
        val lbm = weight - fat
        return if (lbm > 0) lbm else null
    }

    /** FFMI = lean body mass [kg] / height [m]^2 */
    fun ffmi(leanBodyMassKg: Double?, heightM: Double?): Double? {
        return bmi(leanBodyMassKg, heightM)
    }

    /**
     * Adjusted FFMI normalizes FFMI to a reference height (1.8 m by
     * default), making it comparable between people of different stature.
     * adjusted = FFMI + 6.1 * (1.8 - height [m])
     */
    fun adjustedFfmi(ffmi: Double?, heightM: Double?, referenceHeightM: Double = 1.8): Double? {
        if (ffmi == null || heightM == null) return null
        if (!isValidPositive(heightM)) return null
        return ffmi + 6.1 * (referenceHeightM - heightM)
    }

    /**
     * Computes every derivable metric for one measurement.
     * Returns null entries for anything that cannot be computed.
     *
     * Note: lean body mass is only derived from body-fat percentage.
     * Muscle mass is a separate, narrower metric and is never conflated
     * with lean body mass.
     */
    fun compute(measurement: Measurement, heightM: Double?): BodyMetrics {
        val bmi = bmi(measurement.weightKg, heightM)
        val fat = fatMass(measurement.weightKg, measurement.bodyFatPercent)
        val lbm = leanBodyMass(measurement.weightKg, measurement.bodyFatPercent)
        val ffmi = ffmi(lbm, heightM)
        val adjusted = adjustedFfmi(ffmi, heightM)
        return BodyMetrics(
            bmi = bmi,
            fatMassKg = fat,
            leanBodyMassKg = lbm,
            ffmi = ffmi,
            adjustedFfmi = adjusted,
        )
    }

    private fun isValidPositive(value: Double): Boolean =
        value.isFinite() && value > 0.0
}
