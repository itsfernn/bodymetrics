package com.bodymetrics.app.util

import com.bodymetrics.app.domain.model.UnitSystem
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.round

/**
 * Display unit conversion and formatting. All persisted values are
 * metric; conversion happens only here, at the presentation boundary.
 */
object Units {

    const val KG_TO_LB = 2.2046226218

    fun weight(valueKg: Double, unit: UnitSystem): Double =
        if (unit == UnitSystem.IMPERIAL) valueKg * KG_TO_LB else valueKg

    fun weightFromDisplay(value: Double, unit: UnitSystem): Double =
        if (unit == UnitSystem.IMPERIAL) value / KG_TO_LB else value

    fun weightUnitLabel(unit: UnitSystem): String =
        if (unit == UnitSystem.IMPERIAL) "lb" else "kg"

    fun heightUnitLabel(unit: UnitSystem): String =
        if (unit == UnitSystem.IMPERIAL) "ft" else "cm"

    /** 183.0 cm -> "183 cm" or "6 ft 0 in" depending on units. */
    fun heightDisplay(heightCm: Double?, unit: UnitSystem): String? {
        if (heightCm == null || heightCm <= 0) return null
        if (unit == UnitSystem.METRIC) return "${round(heightCm)} cm"
        val totalInches = heightCm / 2.54
        val feet = (totalInches / 12).toInt()
        val inches = round(totalInches % 12).toInt()
        return if (inches == 12) "${feet + 1} ft" else "$feet ft $inches in"
    }

    fun weightDisplay(valueKg: Double, unit: UnitSystem, decimals: Int = 1): String {
        val converted = weight(valueKg, unit)
        return formatNumber(converted, decimals) + " " + weightUnitLabel(unit)
    }

    fun weightDisplayOrDash(valueKg: Double?, unit: UnitSystem, decimals: Int = 1): String =
        valueKg?.let { weightDisplay(it, unit, decimals) } ?: "—"

    /** Converted weight value without the unit suffix, for compact chart labels. */
    fun formatWeightShort(valueKg: Double, unit: UnitSystem, decimals: Int = 1): String =
        formatNumber(weight(valueKg, unit), decimals)

    fun percentDisplay(value: Double?, decimals: Int = 1): String =
        value?.let { "${formatNumber(it, decimals)} %" } ?: "—"

    fun numberDisplay(value: Double?, decimals: Int = 2): String =
        value?.let { formatNumber(it, decimals) } ?: "—"

    fun formatNumber(value: Double, decimals: Int = 1): String =
        String.format(Locale.US, "%.${decimals}f", value)

    fun dateDisplay(date: LocalDate, locale: Locale = Locale.getDefault()): String =
        date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))

    fun dateDisplayShort(date: LocalDate, locale: Locale = Locale.getDefault()): String =
        date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale))
}
