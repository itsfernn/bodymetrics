package com.bodymetrics.app.domain.model

import java.time.LocalDate

/**
 * User-configurable goals. All nullable: a goal is only tracked when set.
 * Weight stored in kg internally. [targetDate] is optional and, when set,
 * lets the chart draw a sloped pace line toward the goal.
 */
data class Goals(
    val targetWeightKg: Double? = null,
    val targetBodyFatPercent: Double? = null,
    val targetFfmi: Double? = null,
    val targetDate: LocalDate? = null,
) {
    fun isEmpty(): Boolean =
        targetWeightKg == null && targetBodyFatPercent == null && targetFfmi == null
}
