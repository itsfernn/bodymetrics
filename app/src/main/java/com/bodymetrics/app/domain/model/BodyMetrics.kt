package com.bodymetrics.app.domain.model

/**
 * Fully derived body composition snapshot for one measurement,
 * given the user's height. Fields are null when the required
 * inputs are missing or invalid.
 */
data class BodyMetrics(
    val bmi: Double? = null,
    val fatMassKg: Double? = null,
    val leanBodyMassKg: Double? = null,
    val ffmi: Double? = null,
    val adjustedFfmi: Double? = null,
    val ffmiNormalizedToHeightM: Double = 1.8,
)
