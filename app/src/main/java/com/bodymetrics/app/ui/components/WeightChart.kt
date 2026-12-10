package com.bodymetrics.app.ui.components

import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import com.bodymetrics.app.domain.model.UnitSystem
import com.bodymetrics.app.domain.calc.GoalPace
import com.bodymetrics.app.ui.dashboard.ChartPoint
import com.bodymetrics.app.ui.theme.GoalColor
import com.bodymetrics.app.util.Units
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisGuidelineComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLabelComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLineComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.continuous
import com.patrykandpatrick.vico.compose.cartesian.layer.dashed
import com.patrykandpatrick.vico.compose.cartesian.layer.point
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.common.component.fixed
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.common.component.shadow
import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.compose.common.insets
import com.patrykandpatrick.vico.compose.common.shape.markerCorneredShape
import com.patrykandpatrick.vico.core.cartesian.CartesianMeasuringContext
import com.patrykandpatrick.vico.core.cartesian.Zoom
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModel
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.core.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import com.patrykandpatrick.vico.core.cartesian.layer.CartesianLayerDimensions
import com.patrykandpatrick.vico.core.cartesian.layer.CartesianLayerMargins
import com.patrykandpatrick.vico.core.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.core.cartesian.marker.CartesianMarker
import com.patrykandpatrick.vico.core.cartesian.marker.DefaultCartesianMarker
import com.patrykandpatrick.vico.core.cartesian.marker.LineCartesianLayerMarkerTarget
import com.patrykandpatrick.vico.core.common.Fill
import com.patrykandpatrick.vico.core.common.LayeredComponent
import com.patrykandpatrick.vico.core.common.component.ShapeComponent
import com.patrykandpatrick.vico.core.common.component.Shadow
import com.patrykandpatrick.vico.core.common.component.TextComponent
import com.patrykandpatrick.vico.core.common.shape.CorneredShape
import java.text.DecimalFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

private const val MARKER_SHADOW_RADIUS_DP = 4f
private const val MARKER_SHADOW_DY_DP = 2f
private const val CLIPPING_FREE_SHADOW_RADIUS_MULTIPLIER = 1.4f

private fun niceStep(raw: Double): Double {
    if (raw <= 0.0 || !raw.isFinite()) return 1.0
    val magnitude = 10.0.pow(floor(log10(raw)))
    val normalized = raw / magnitude
    val nice = when {
        normalized <= 1.0 -> 1.0
        normalized <= 2.0 -> 2.0
        normalized <= 5.0 -> 5.0
        else -> 10.0
    }
    return nice * magnitude
}

@Composable
fun WeightTrendChart(
    points: List<ChartPoint>,
    unit: UnitSystem,
    lineColor: Color,
    rollingColor: Color,
    goalWeightKg: Double? = null,
    goalDate: LocalDate? = null,
    modifier: Modifier = Modifier,
) {
    val modelProducer = remember { CartesianChartModelProducer() }

    val rawPairs = points.mapNotNull { p ->
        p.rawWeight?.let { p.date to it }
    }
    val rollingPairs = points.mapNotNull { p ->
        p.rollingAvg?.let { p.date to it }
    }

    val dateForIndex = points.map { it.date }
    val rawX = rawPairs.map { (date, _) -> dateForIndex.indexOf(date).toDouble() }
    val rawY = rawPairs.map { (_, w) -> Units.weight(w, unit) }
    val rollingX = rollingPairs.map { (date, _) -> dateForIndex.indexOf(date).toDouble() }
    val rollingY = rollingPairs.map { (_, w) -> Units.weight(w, unit) }
    val goalDisplay = goalWeightKg?.let { Units.weight(it, unit) }

    // Required-pace line across the visible interval: starts at the first
    // measurement's weight and rises/falls at the average daily pace needed to
    // reach the goal by the goal date. The goal value is deliberately NOT added
    // to the Y range, so the data stays readable.
    val anchorIndex = dateForIndex.indices.firstOrNull { points[it].rawWeight != null }
    val endIndex = dateForIndex.lastIndex
    val paceX = mutableListOf<Double>()
    val paceY = mutableListOf<Double>()
    if (goalDisplay != null && goalDate != null && anchorIndex != null && endIndex > anchorIndex) {
        val anchorDate = dateForIndex[anchorIndex]
        if (goalDate.isAfter(anchorDate)) {
            val anchorWeight = Units.weight(points[anchorIndex].rawWeight!!, unit)
            val pace = GoalPace.line(
                dates = dateForIndex,
                startIndex = anchorIndex,
                endIndex = endIndex,
                startWeight = anchorWeight,
                goalDate = goalDate,
                goalWeight = goalDisplay,
            )
            pace.forEach {
                paceX.add(it.xIndex.toDouble())
                paceY.add(it.value)
            }
        }
    }
    val showPace = paceX.size >= 2

    LaunchedEffect(points, unit, goalDisplay, goalDate, showPace) {
        modelProducer.runTransaction {
            if (rawX.isNotEmpty()) {
                lineSeries {
                    series(x = rawX, y = rawY)
                    if (rollingX.isNotEmpty()) series(x = rollingX, y = rollingY)
                    if (showPace) series(x = paceX, y = paceY)
                }
            }
        }
    }

    val weightFormat = DecimalFormat("#,##0.0")

    val allValues = buildList {
        addAll(rawY)
        addAll(rollingY)
        if (showPace) addAll(paceY)
    }
    val rangeDataMin = allValues.minOrNull() ?: 0.0
    val rangeDataMax = allValues.maxOrNull() ?: 1.0
    val span = (rangeDataMax - rangeDataMin).coerceAtLeast(1.0)
    val yStep = niceStep(span / 4.0)
    val rangeMin = (floor(rangeDataMin / yStep) * yStep - yStep).coerceAtLeast(0.0)
    val rangeMax = ceil(rangeDataMax / yStep) * yStep + yStep
    val rangeProvider = remember(rangeMin, rangeMax) {
        CartesianLayerRangeProvider.fixed(minY = rangeMin, maxY = rangeMax)
    }

    val startAxisFormatter = remember(unit) {
        CartesianValueFormatter { _, value, _ ->
            weightFormat.format(value)
        }
    }
    val markerFormatter = remember(points, unit) {
        DefaultCartesianMarker.ValueFormatter { context, targets ->
            val builder = SpannableStringBuilder()
            val lineTarget = targets.firstOrNull() as? LineCartesianLayerMarkerTarget
            if (lineTarget != null && lineTarget.points.isNotEmpty()) {
                val xIndex = lineTarget.points.first().entry.x.toInt()
                val date = dateForIndex.getOrNull(xIndex)
                if (date != null) {
                    builder.append(date.format(DateTimeFormatter.ofPattern("d MMM yyyy")))
                }
                for (point in lineTarget.points) {
                    if (builder.isNotEmpty()) builder.append('\n')
                    builder.append(
                        weightFormat.format(point.entry.y),
                        ForegroundColorSpan(point.color),
                        android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
                    )
                }
            }
            builder
        }
    }

    val marker = rememberChartMarker(markerFormatter)

    val rawLineSpec = LineCartesianLayer.rememberLine(
        fill = LineCartesianLayer.LineFill.single(fill(lineColor)),
        stroke = LineCartesianLayer.LineStroke.continuous(thickness = 2.dp),
        pointProvider = LineCartesianLayer.PointProvider.single(
            LineCartesianLayer.point(
                rememberShapeComponent(fill(lineColor), CorneredShape.Pill),
                size = 4.dp,
            )
        ),
    )
    val rollingLineSpec = LineCartesianLayer.rememberLine(
        fill = LineCartesianLayer.LineFill.single(fill(rollingColor)),
        stroke = LineCartesianLayer.LineStroke.continuous(thickness = 2.5.dp),
    )
    val goalLineSpec = LineCartesianLayer.rememberLine(
        fill = LineCartesianLayer.LineFill.single(fill(GoalColor)),
        stroke = LineCartesianLayer.LineStroke.dashed(
            thickness = 1.6.dp,
            dashLength = 5.dp,
            gapLength = 5.dp,
        ),
    )
    val lineSpecs = buildList {
        add(rawLineSpec)
        add(rollingLineSpec)
        if (showPace) add(goalLineSpec)
    }

    Column(modifier = modifier) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LegendItem(color = lineColor, label = "Measurements")
            LegendItem(color = rollingColor, label = "7-day average")
            if (showPace) {
                LegendItem(color = GoalColor, label = "Goal pace")
            }
        }
        if (rawX.isNotEmpty() || rollingX.isNotEmpty()) {
            Box {
                CartesianChartHost(
                    chart = rememberCartesianChart(
                        rememberLineCartesianLayer(
                            lineProvider = LineCartesianLayer.LineProvider.series(lineSpecs),
                            rangeProvider = rangeProvider,
                        ),
                        startAxis = VerticalAxis.rememberStart(
                            label = rememberAxisLabelComponent(
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            line = rememberAxisLineComponent(
                                fill = fill(MaterialTheme.colorScheme.outlineVariant),
                            ),
                            guideline = rememberAxisGuidelineComponent(
                                fill = fill(MaterialTheme.colorScheme.outlineVariant),
                            ),
                            valueFormatter = startAxisFormatter,
                            itemPlacer = VerticalAxis.ItemPlacer.step(
                                step = { yStep },
                                shiftTopLines = false,
                            ),
                        ),
                        bottomAxis = null,
                        marker = marker,
                    ),
                    modelProducer = modelProducer,
                    animateIn = true,
                    animationSpec = tween(durationMillis = 350),
                    modifier = Modifier.height(260.dp),
                    scrollState = rememberVicoScrollState(scrollEnabled = false),
                    zoomState = rememberVicoZoomState(
                        zoomEnabled = false,
                        initialZoom = Zoom.Content,
                        minZoom = Zoom.Content,
                        maxZoom = Zoom.Content,
                    ),
                )
            }
            ChartDateRange(points = points)
        } else {
            Box(
                modifier = Modifier.height(120.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No data in this range",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ChartDateRange(points: List<ChartPoint>) {
    if (points.isEmpty()) return
    val pattern = if (points.size <= 150) "d MMM yyyy" else "MMM yyyy"
    val formatter = DateTimeFormatter.ofPattern(pattern)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, start = 8.dp, end = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = points.first().date.format(formatter),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = points.last().date.format(formatter),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(modifier = Modifier.size(8.dp)) {
            drawCircle(color = color, radius = size.minDimension / 2)
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

@Composable
private fun rememberChartMarker(
    valueFormatter: DefaultCartesianMarker.ValueFormatter,
): CartesianMarker {
    val labelBackgroundShape = markerCorneredShape(CorneredShape.Corner.Rounded)
    val labelBackground = rememberShapeComponent(
        fill = fill(MaterialTheme.colorScheme.surfaceContainer),
        shape = labelBackgroundShape,
        shadow = shadow(
            radius = MARKER_SHADOW_RADIUS_DP.dp,
            y = MARKER_SHADOW_DY_DP.dp,
        ),
    )
    val label = rememberTextComponent(
        color = MaterialTheme.colorScheme.onSurface,
        textAlignment = Layout.Alignment.ALIGN_CENTER,
        padding = insets(8.dp, 4.dp),
        background = labelBackground,
        minWidth = TextComponent.MinWidth.fixed(40.dp),
    )
    val indicatorFrontComponent =
        rememberShapeComponent(fill(MaterialTheme.colorScheme.surface), CorneredShape.Pill)
    val indicatorCenterComponent = rememberShapeComponent(shape = CorneredShape.Pill)
    val indicatorRearComponent = rememberShapeComponent(shape = CorneredShape.Pill)
    val indicator = LayeredComponent(
        back = indicatorRearComponent,
        front = LayeredComponent(
            back = indicatorCenterComponent,
            front = indicatorFrontComponent,
            padding = insets(5.dp),
        ),
        padding = insets(10.dp),
    )
    return remember(label, valueFormatter, indicator) {
        object : DefaultCartesianMarker(
            label = label,
            valueFormatter = valueFormatter,
            indicator = { color ->
                LayeredComponent(
                    back = ShapeComponent(
                        Fill(ColorUtils.setAlphaComponent(color, 38)),
                        CorneredShape.Pill,
                    ),
                    front = LayeredComponent(
                        back = ShapeComponent(
                            fill = Fill(color),
                            shape = CorneredShape.Pill,
                            shadow = Shadow(radiusDp = 12f, color = color),
                        ),
                        front = indicatorFrontComponent,
                        padding = insets(5.dp),
                    ),
                    padding = insets(10.dp),
                )
            },
            indicatorSizeDp = 36f,
        ) {
            override fun updateLayerMargins(
                context: CartesianMeasuringContext,
                layerMargins: CartesianLayerMargins,
                layerDimensions: CartesianLayerDimensions,
                model: CartesianChartModel,
            ) {
                with(context) {
                    val baseShadowMarginDp =
                        CLIPPING_FREE_SHADOW_RADIUS_MULTIPLIER * MARKER_SHADOW_RADIUS_DP
                    var topMargin = (baseShadowMarginDp - MARKER_SHADOW_DY_DP).pixels
                    var bottomMargin = (baseShadowMarginDp + MARKER_SHADOW_DY_DP).pixels
                    when (labelPosition) {
                        LabelPosition.Top,
                        LabelPosition.AbovePoint -> {
                            topMargin += label.getHeight(context) + tickSizeDp.pixels
                        }
                        LabelPosition.Bottom -> {
                            bottomMargin += label.getHeight(context) + tickSizeDp.pixels
                        }
                        LabelPosition.AroundPoint -> {}
                    }
                    layerMargins.ensureValuesAtLeast(top = topMargin, bottom = bottomMargin)
                }
            }
        }
    }
}
