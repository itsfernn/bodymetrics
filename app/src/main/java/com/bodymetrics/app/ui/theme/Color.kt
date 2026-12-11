package com.bodymetrics.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * Builds a set of distinct chart colours from a single theme colour. The hue is
 * rotated evenly while the theme's saturation and lightness are preserved, so
 * the palette stays in tune with light, dark, and dynamic colour schemes.
 */
fun adaptiveChartColors(base: Color, count: Int): List<Color> {
    if (count <= 0) return emptyList()
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(base.toArgb(), hsv)
    val saturation = hsv[1].coerceAtLeast(0.45f)
    val value = hsv[2]
    val step = 360f / count
    return List(count) { index ->
        val hue = (hsv[0] + step * index) % 360f
        Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, value)))
    }
}

/** Shifts the hue of this colour while keeping its tonal theme properties. */
fun Color.withAdaptiveHue(hueDegrees: Float, minSaturation: Float = 0.45f): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(toArgb(), hsv)
    hsv[0] = (hueDegrees % 360f + 360f) % 360f
    hsv[1] = hsv[1].coerceAtLeast(minSaturation)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

// Light palette
val TealLight = Color(0xFF0B6E4F)
val OnTealLight = Color(0xFFFFFFFF)
val TealContainerLight = Color(0xFFA8F2CE)
val OnTealContainerLight = Color(0xFF002115)

val BackgroundLight = Color(0xFFF2F6F2)
val SurfaceLight = Color(0xFFFBFDFA)
val OnSurfaceLight = Color(0xFF191C1A)

// Dark palette
val TealDark = Color(0xFF7EE0B8)
val OnTealDark = Color(0xFF00382A)
val TealContainerDark = Color(0xFF00513C)
val OnTealContainerDark = Color(0xFFA8F2CE)

val BackgroundDark = Color(0xFF0A0D0B)
val SurfaceDark = Color(0xFF121614)
val OnSurfaceDark = Color(0xFFE1E4E0)

// Accent colors for charts and badges
val ChartLinePrimary = Color(0xFF0B6E4F)
val ChartLinePrimaryDark = Color(0xFF7EE0B8)
val ChartLineSecondary = Color(0xFF7C8A82)
val ChartLineSecondaryDark = Color(0xFF9AA69F)

val WeightAccent = Color(0xFF0B6E4F)
val FatAccent = Color(0xFFB3622F)
val LeanAccent = Color(0xFF3369B3)
val FfmiAccent = Color(0xFF7B4FA6)
val GoalAccent = Color(0xFF0B6E4F)

val PositiveTrend = Color(0xFF2E7D32)
val NegativeTrend = Color(0xFFC62828)
val PositiveTrendDark = Color(0xFF81C784)
val NegativeTrendDark = Color(0xFFE57373)

// Reference-range tones (mirrors the Weighline palette)
val RangeCool = Color(0xFF4E97D6)
val RangeGood = Color(0xFF2E9E6B)
val RangeWarm = Color(0xFFE0913C)
val RangeHot = Color(0xFFD9534F)
val GoalColor = Color(0xFFE0913C)
