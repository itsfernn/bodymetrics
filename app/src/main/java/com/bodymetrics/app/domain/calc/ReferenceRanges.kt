package com.bodymetrics.app.domain.calc

import com.bodymetrics.app.domain.model.ReferenceSex

/** Visual tone for a range band, mirrored from the Weighline palette. */
enum class RangeTone { COOL, GOOD, WARM, HOT, NEUTRAL }

data class MetricBand(
    val min: Double,
    val max: Double,
    val label: String,
    val tone: RangeTone,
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
 * Weighline web app. These are general reference ranges.
 * Body-fat and FFMI bands depend on a reference sex, which is optional.
 */
object ReferenceRanges {

    private fun select(value: Double, bands: List<MetricBand>): MetricBand =
        bands.firstOrNull { value >= it.min && value < it.max } ?: bands.last()

    private val bmiBands = listOf(
        MetricBand(15.0, 18.5, "Underweight", RangeTone.COOL),
        MetricBand(18.5, 25.0, "Healthy weight", RangeTone.GOOD),
        MetricBand(25.0, 30.0, "Overweight", RangeTone.WARM),
        MetricBand(30.0, 35.0, "Class 1 obesity", RangeTone.WARM),
        MetricBand(35.0, 40.0, "Class 2 obesity", RangeTone.HOT),
        MetricBand(40.0, 45.0, "Class 3 obesity", RangeTone.HOT),
    )

    private val bodyFatMale = listOf(
        MetricBand(0.0, 6.0, "Very lean", RangeTone.COOL),
        MetricBand(6.0, 14.0, "Athletic", RangeTone.GOOD),
        MetricBand(14.0, 18.0, "Fitness", RangeTone.GOOD),
        MetricBand(18.0, 25.0, "Average", RangeTone.NEUTRAL),
        MetricBand(25.0, 50.0, "Above average", RangeTone.WARM),
    )

    private val bodyFatFemale = listOf(
        MetricBand(0.0, 14.0, "Very lean", RangeTone.COOL),
        MetricBand(14.0, 21.0, "Athletic", RangeTone.GOOD),
        MetricBand(21.0, 25.0, "Fitness", RangeTone.GOOD),
        MetricBand(25.0, 32.0, "Average", RangeTone.NEUTRAL),
        MetricBand(32.0, 50.0, "Above average", RangeTone.WARM),
    )

    private val ffmiMale = listOf(
        MetricBand(14.0, 18.0, "Below average", RangeTone.COOL),
        MetricBand(18.0, 20.0, "Average", RangeTone.NEUTRAL),
        MetricBand(20.0, 22.0, "Above average", RangeTone.GOOD),
        MetricBand(22.0, 23.0, "Excellent", RangeTone.GOOD),
        MetricBand(23.0, 26.0, "Superior", RangeTone.GOOD),
        MetricBand(26.0, 28.0, "Exceptional", RangeTone.WARM),
        MetricBand(28.0, 32.0, "Very exceptional", RangeTone.HOT),
    )

    private val ffmiFemale = listOf(
        MetricBand(12.0, 15.0, "Below average", RangeTone.COOL),
        MetricBand(15.0, 17.0, "Average", RangeTone.NEUTRAL),
        MetricBand(17.0, 19.0, "Above average", RangeTone.GOOD),
        MetricBand(19.0, 21.0, "Excellent", RangeTone.GOOD),
        MetricBand(21.0, 23.0, "Superior", RangeTone.GOOD),
        MetricBand(23.0, 27.0, "Exceptional", RangeTone.WARM),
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
