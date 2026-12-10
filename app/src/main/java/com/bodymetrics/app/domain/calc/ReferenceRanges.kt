package com.bodymetrics.app.domain.calc

import com.bodymetrics.app.domain.model.ReferenceSex

/** Visual tone for a range band, mirrored from the Weighline palette. */
enum class RangeTone { COOL, GOOD, WARM, HOT, NEUTRAL }

data class MetricBand(
    val min: Double,
    val max: Double,
    val label: String,
    val tone: RangeTone,
    val description: String,
)

data class MetricRange(
    val value: Double,
    val scaleMin: Double,
    val scaleMax: Double,
    val band: MetricBand,
    val bands: List<MetricBand>,
) {
    /** 0..1 position of the value on the scale. */
    val fraction: Float
        get() = (((value - scaleMin) / (scaleMax - scaleMin)).toFloat()).coerceIn(0f, 1f)
}

/**
 * Interpretation bands for BMI, body fat and FFMI, adapted from the
 * Weighline web app. These are general reference ranges, not medical advice.
 * Body-fat and FFMI bands depend on a reference sex, which is optional.
 */
object ReferenceRanges {

    private fun select(value: Double, bands: List<MetricBand>): MetricBand =
        bands.firstOrNull { value >= it.min && value < it.max } ?: bands.last()

    private val bmiBands = listOf(
        MetricBand(15.0, 18.5, "Underweight", RangeTone.COOL, "Below 18.5 — underweight range."),
        MetricBand(18.5, 25.0, "Healthy weight", RangeTone.GOOD, "18.5–24.9 — healthy weight range."),
        MetricBand(25.0, 30.0, "Overweight", RangeTone.WARM, "25–29.9 — overweight range."),
        MetricBand(30.0, 35.0, "Class 1 obesity", RangeTone.WARM, "30–34.9 — class 1 obesity range."),
        MetricBand(35.0, 40.0, "Class 2 obesity", RangeTone.HOT, "35–39.9 — class 2 obesity range."),
        MetricBand(40.0, 45.0, "Class 3 obesity", RangeTone.HOT, "40+ — class 3 obesity range."),
    )

    private val bodyFatMale = listOf(
        MetricBand(0.0, 6.0, "Very lean", RangeTone.COOL, "Very lean range for men."),
        MetricBand(6.0, 14.0, "Athletic", RangeTone.GOOD, "Athletic range for men."),
        MetricBand(14.0, 18.0, "Fitness", RangeTone.GOOD, "Fitness range for men."),
        MetricBand(18.0, 25.0, "Average", RangeTone.NEUTRAL, "Average range for men."),
        MetricBand(25.0, 50.0, "Above average", RangeTone.WARM, "Above the typical range for men."),
    )

    private val bodyFatFemale = listOf(
        MetricBand(0.0, 14.0, "Very lean", RangeTone.COOL, "Very lean range for women."),
        MetricBand(14.0, 21.0, "Athletic", RangeTone.GOOD, "Athletic range for women."),
        MetricBand(21.0, 25.0, "Fitness", RangeTone.GOOD, "Fitness range for women."),
        MetricBand(25.0, 32.0, "Average", RangeTone.NEUTRAL, "Average range for women."),
        MetricBand(32.0, 50.0, "Above average", RangeTone.WARM, "Above the typical range for women."),
    )

    private val ffmiMale = listOf(
        MetricBand(14.0, 18.0, "Below average", RangeTone.COOL, "Little resistance-training history."),
        MetricBand(18.0, 20.0, "Average", RangeTone.NEUTRAL, "Typical untrained adult."),
        MetricBand(20.0, 22.0, "Above average", RangeTone.GOOD, "Regular lifter, roughly 1–2 years in."),
        MetricBand(22.0, 23.0, "Excellent", RangeTone.GOOD, "Dedicated multi-year training."),
        MetricBand(23.0, 26.0, "Superior", RangeTone.GOOD, "Advanced; near most people's genetic ceiling."),
        MetricBand(26.0, 28.0, "Exceptional", RangeTone.WARM, "Rare naturally."),
        MetricBand(28.0, 32.0, "Very exceptional", RangeTone.HOT, "Almost never seen naturally in research."),
    )

    private val ffmiFemale = listOf(
        MetricBand(12.0, 15.0, "Below average", RangeTone.COOL, "Little resistance-training history."),
        MetricBand(15.0, 17.0, "Average", RangeTone.NEUTRAL, "Typical untrained adult."),
        MetricBand(17.0, 19.0, "Above average", RangeTone.GOOD, "Regular lifter, roughly 1–2 years in."),
        MetricBand(19.0, 21.0, "Excellent", RangeTone.GOOD, "Dedicated multi-year training."),
        MetricBand(21.0, 23.0, "Superior", RangeTone.GOOD, "Advanced; near most people's genetic ceiling."),
        MetricBand(23.0, 27.0, "Exceptional", RangeTone.WARM, "Elite female muscularity."),
    )

    fun bmi(value: Double?): MetricRange? {
        if (value == null) return null
        return MetricRange(value, 15.0, 45.0, select(value, bmiBands), bmiBands)
    }

    fun bodyFat(value: Double?, sex: ReferenceSex?): MetricRange? {
        if (value == null || sex == null) return null
        val bands = if (sex == ReferenceSex.FEMALE) bodyFatFemale else bodyFatMale
        return MetricRange(value, 0.0, 50.0, select(value, bands), bands)
    }

    fun ffmi(value: Double?, sex: ReferenceSex?): MetricRange? {
        if (value == null || sex == null) return null
        val bands = if (sex == ReferenceSex.FEMALE) ffmiFemale else ffmiMale
        return MetricRange(value, bands.first().min, bands.last().max, select(value, bands), bands)
    }
}
