package com.bodymetrics.app.ui.components

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import com.bodymetrics.app.domain.calc.GoalPace
import com.bodymetrics.app.domain.model.UnitSystem
import com.bodymetrics.app.ui.dashboard.ChartPoint
import com.bodymetrics.app.util.Units
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisGuidelineComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLabelComponent
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.continuous
import com.patrykandpatrick.vico.compose.cartesian.layer.dashed
import com.patrykandpatrick.vico.compose.cartesian.layer.point
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.compose.common.insets
import com.patrykandpatrick.vico.compose.common.shader.verticalGradient
import com.patrykandpatrick.vico.core.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.core.cartesian.CartesianMeasuringContext
import com.patrykandpatrick.vico.core.cartesian.Zoom
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModel
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.core.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import com.patrykandpatrick.vico.core.cartesian.layer.CartesianLayerDimensions
import com.patrykandpatrick.vico.core.cartesian.layer.CartesianLayerMargins
import com.patrykandpatrick.vico.core.cartesian.layer.HorizontalCartesianLayerMargins
import com.patrykandpatrick.vico.core.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.core.cartesian.marker.CartesianMarker
import com.patrykandpatrick.vico.core.cartesian.marker.CartesianMarkerVisibilityListener
import com.patrykandpatrick.vico.core.cartesian.marker.LineCartesianLayerMarkerTarget
import com.patrykandpatrick.vico.core.common.Fill
import com.patrykandpatrick.vico.core.common.LayeredComponent
import com.patrykandpatrick.vico.core.common.component.Component
import com.patrykandpatrick.vico.core.common.component.ShapeComponent
import com.patrykandpatrick.vico.core.common.component.Shadow
import com.patrykandpatrick.vico.core.common.shape.CorneredShape
import com.patrykandpatrick.vico.core.common.shape.Shape
import com.patrykandpatrick.vico.core.common.shader.ShaderProvider
import java.text.DecimalFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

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

private data class ScrubReadout(
    val date: LocalDate,
    val measurement: Double?,
    val average: Double?,
)

private data class WeightChartData(
    val dateForIndex: List<LocalDate>,
    val rawX: List<Double>,
    val rawY: List<Double>,
    val rollingX: List<Double>,
    val rollingY: List<Double>,
    val paceX: List<Double>,
    val paceY: List<Double>,
    val showPace: Boolean,
    val yStep: Double,
    val rangeMin: Double,
    val rangeMax: Double,
) {
    val hasData: Boolean get() = rawX.isNotEmpty() || rollingX.isNotEmpty()
}

private fun buildWeightChartData(
    points: List<ChartPoint>,
    unit: UnitSystem,
    goalWeightKg: Double?,
    goalDate: LocalDate?,
): WeightChartData {
    val indexByDate = HashMap<LocalDate, Int>(points.size)
    points.forEachIndexed { index, point -> indexByDate[point.date] = index }

    val rawPairs = points.mapNotNull { p -> p.rawWeight?.let { p.date to it } }
    val rollingPairs = points.mapNotNull { p -> p.rollingAvg?.let { p.date to it } }
    val rawX = rawPairs.map { indexByDate.getValue(it.first).toDouble() }
    val rawY = rawPairs.map { (_, weight) -> Units.weight(weight, unit) }
    val rollingX = rollingPairs.map { indexByDate.getValue(it.first).toDouble() }
    val rollingY = rollingPairs.map { (_, weight) -> Units.weight(weight, unit) }

    // Required-pace line across the visible interval: starts at the first
    // measurement's weight and rises/falls at the average daily pace needed to
    // reach the goal by the goal date. The goal value is deliberately NOT added
    // to the Y range, so the data stays readable.
    val goalDisplay = goalWeightKg?.let { Units.weight(it, unit) }
    val anchorIndex = points.indexOfFirst { it.rawWeight != null }
    val paceX = mutableListOf<Double>()
    val paceY = mutableListOf<Double>()
    if (goalDisplay != null && goalDate != null && anchorIndex >= 0 &&
        points.lastIndex > anchorIndex && goalDate.isAfter(points[anchorIndex].date)
    ) {
        val anchorWeight = Units.weight(points[anchorIndex].rawWeight!!, unit)
        GoalPace.line(
            dates = points.map { it.date },
            startIndex = anchorIndex,
            endIndex = points.lastIndex,
            startWeight = anchorWeight,
            goalDate = goalDate,
            goalWeight = goalDisplay,
        ).forEach {
            paceX += it.xIndex.toDouble()
            paceY += it.value
        }
    }
    val showPace = paceX.size >= 2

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

    return WeightChartData(
        dateForIndex = points.map { it.date },
        rawX = rawX,
        rawY = rawY,
        rollingX = rollingX,
        rollingY = rollingY,
        paceX = paceX,
        paceY = paceY,
        showPace = showPace,
        yStep = yStep,
        rangeMin = rangeMin,
        rangeMax = rangeMax,
    )
}

private fun List<CartesianMarker.Target>.toScrubReadout(
    dates: List<LocalDate>,
    averageArgb: Int,
): ScrubReadout? {
    val lineTarget = firstOrNull { it is LineCartesianLayerMarkerTarget }
        as? LineCartesianLayerMarkerTarget
        ?: return null
    if (lineTarget.points.isEmpty()) return null
    val date = dates.getOrNull(lineTarget.points.first().entry.x.toInt()) ?: return null
    var measurement: Double? = null
    var average: Double? = null
    lineTarget.points.forEach { point ->
        when {
            Color(point.color).alpha < 0.05f -> measurement = point.entry.y
            point.color == averageArgb -> average = point.entry.y
        }
    }
    return ScrubReadout(date, measurement, average)
}

@Composable
fun WeightTrendChart(
    points: List<ChartPoint>,
    unit: UnitSystem,
    goalWeightKg: Double? = null,
    goalDate: LocalDate? = null,
    modifier: Modifier = Modifier,
) {
    val modelProducer = remember { CartesianChartModelProducer() }

    val measurementColor = MaterialTheme.colorScheme.tertiary
    val averageColor = MaterialTheme.colorScheme.primary
    val goalColor = MaterialTheme.colorScheme.secondary

    val data = remember(points, unit, goalWeightKg, goalDate) {
        buildWeightChartData(points, unit, goalWeightKg, goalDate)
    }

    LaunchedEffect(data) {
        modelProducer.runTransaction {
            if (data.rawX.isNotEmpty()) {
                lineSeries {
                    series(x = data.rawX, y = data.rawY)
                    if (data.rollingX.isNotEmpty()) series(x = data.rollingX, y = data.rollingY)
                    if (data.showPace) series(x = data.paceX, y = data.paceY)
                }
            }
        }
    }

    val weightFormat = remember { DecimalFormat("#,##0.0") }
    val unitLabel = Units.weightUnitLabel(unit)
    val dateFormatter = remember { DateTimeFormatter.ofPattern("d MMM yyyy") }

    val rangeProvider = remember(data.rangeMin, data.rangeMax) {
        CartesianLayerRangeProvider.fixed(minY = data.rangeMin, maxY = data.rangeMax)
    }

    val startAxisFormatter = remember(unit) {
        CartesianValueFormatter { _, value, _ ->
            weightFormat.format(value)
        }
    }
    val averageArgb = averageColor.toArgb()
    val scrubReadout = remember { mutableStateOf<ScrubReadout?>(null) }
    val scrubListener = remember(data.dateForIndex, averageArgb) {
        object : CartesianMarkerVisibilityListener {
            override fun onShown(
                marker: CartesianMarker,
                targets: List<CartesianMarker.Target>,
            ) {
                scrubReadout.value = targets.toScrubReadout(data.dateForIndex, averageArgb)
            }

            override fun onUpdated(
                marker: CartesianMarker,
                targets: List<CartesianMarker.Target>,
            ) {
                scrubReadout.value = targets.toScrubReadout(data.dateForIndex, averageArgb)
            }

            override fun onHidden(marker: CartesianMarker) {
                scrubReadout.value = null
            }
        }
    }
    val touchMarker = rememberScrubMarker(averageColor)

    val areaShader = remember(averageColor) {
        ShaderProvider.verticalGradient(
            colors = arrayOf(
                averageColor.copy(alpha = 0.30f),
                averageColor.copy(alpha = 0.0f),
            ),
        )
    }
    val measurementPoint = rememberShapeComponent(
        fill = fill(measurementColor.copy(alpha = 0.45f)),
        shape = CorneredShape.Pill,
    )
    val rawLineSpec = LineCartesianLayer.rememberLine(
        fill = LineCartesianLayer.LineFill.single(fill(Color.Transparent)),
        stroke = LineCartesianLayer.LineStroke.continuous(thickness = 0.dp),
        pointProvider = LineCartesianLayer.PointProvider.single(
            LineCartesianLayer.point(measurementPoint, size = 5.dp),
        ),
    )
    val rollingLineSpec = LineCartesianLayer.rememberLine(
        fill = LineCartesianLayer.LineFill.single(fill(averageColor)),
        stroke = LineCartesianLayer.LineStroke.continuous(thickness = 3.dp),
        areaFill = LineCartesianLayer.AreaFill.single(fill(areaShader)),
        pointConnector = LineCartesianLayer.PointConnector.cubic(),
    )
    val goalLineSpec = LineCartesianLayer.rememberLine(
        fill = LineCartesianLayer.LineFill.single(fill(goalColor.copy(alpha = 0.6f))),
        stroke = LineCartesianLayer.LineStroke.dashed(
            thickness = 1.4.dp,
            dashLength = 6.dp,
            gapLength = 5.dp,
        ),
    )
    val lineSpecs = buildList {
        add(rawLineSpec)
        add(rollingLineSpec)
        if (data.showPace) add(goalLineSpec)
    }

    Column(modifier = modifier) {
        val readout = scrubReadout.value
        if (readout != null) {
            ScrubReadoutRow(
                readout = readout,
                measurementColor = measurementColor,
                averageColor = averageColor,
                unitLabel = unitLabel,
                weightFormat = weightFormat,
                dateFormatter = dateFormatter,
            )
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LegendItem(color = measurementColor.copy(alpha = 0.55f), label = "Measurements")
                LegendItem(color = averageColor, label = "7-day average")
                if (data.showPace) {
                    LegendItem(color = goalColor.copy(alpha = 0.6f), label = "Goal pace")
                }
            }
        }
        if (data.hasData) {
            CartesianChartHost(
                chart = rememberCartesianChart(
                    rememberLineCartesianLayer(
                        lineProvider = LineCartesianLayer.LineProvider.series(lineSpecs),
                        rangeProvider = rangeProvider,
                    ),
                    startAxis = VerticalAxis.rememberStart(
                        line = null,
                        label = rememberAxisLabelComponent(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        guideline = rememberAxisGuidelineComponent(
                            fill = fill(
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.16f),
                            ),
                            shape = Shape.Rectangle,
                        ),
                        valueFormatter = startAxisFormatter,
                        itemPlacer = VerticalAxis.ItemPlacer.step(
                            step = { data.yStep },
                            shiftTopLines = false,
                        ),
                    ),
                    bottomAxis = null,
                    marker = touchMarker,
                    markerVisibilityListener = scrubListener,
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
    val formatter = remember(points.size) {
        DateTimeFormatter.ofPattern(if (points.size <= 150) "d MMM yyyy" else "MMM yyyy")
    }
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
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color = color, shape = CircleShape),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

@Composable
private fun ScrubReadoutRow(
    readout: ScrubReadout,
    measurementColor: Color,
    averageColor: Color,
    unitLabel: String,
    weightFormat: DecimalFormat,
    dateFormatter: DateTimeFormatter,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = readout.date.format(dateFormatter),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        readout.measurement?.let {
            LegendItem(
                color = measurementColor.copy(alpha = 0.65f),
                label = "Meas. ${weightFormat.format(it)} $unitLabel",
            )
        }
        readout.average?.let {
            LegendItem(
                color = averageColor,
                label = "Avg ${weightFormat.format(it)} $unitLabel",
            )
        }
    }
}

@Composable
private fun rememberScrubMarker(highlightColor: Color): CartesianMarker {
    val indicatorFrontComponent =
        rememberShapeComponent(fill(MaterialTheme.colorScheme.surface), CorneredShape.Pill)
    val indicatorCenterComponent = rememberShapeComponent(shape = CorneredShape.Pill)
    val indicatorRearComponent = rememberShapeComponent(shape = CorneredShape.Pill)
    val highlightArgb = highlightColor.toArgb()
    val indicatorForColor: (Int) -> Component = remember(
        indicatorFrontComponent,
        indicatorCenterComponent,
        indicatorRearComponent,
    ) {
        { color ->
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
        }
    }
    return remember(indicatorForColor, highlightArgb) {
        ScrubMarker(
            indicatorForColor = indicatorForColor,
            shouldShow = { color -> color == highlightArgb },
            indicatorSizeDp = 36f,
        )
    }
}

private class ScrubMarker(
    private val indicatorForColor: (Int) -> Component,
    private val shouldShow: (Int) -> Boolean,
    private val indicatorSizeDp: Float,
) : CartesianMarker {
    override fun drawUnderLayers(
        context: CartesianDrawingContext,
        targets: List<CartesianMarker.Target>,
    ) = Unit

    override fun drawOverLayers(
        context: CartesianDrawingContext,
        targets: List<CartesianMarker.Target>,
    ) {
        val halfSize = (indicatorSizeDp / 2f) * context.density
        targets.forEach { target ->
            if (target is LineCartesianLayerMarkerTarget) {
                target.points.forEach { point ->
                    if (shouldShow(point.color)) {
                        indicatorForColor(point.color).draw(
                            context,
                            target.canvasX - halfSize,
                            point.canvasY - halfSize,
                            target.canvasX + halfSize,
                            point.canvasY + halfSize,
                        )
                    }
                }
            }
        }
    }

    override fun updateLayerMargins(
        context: CartesianMeasuringContext,
        layerMargins: CartesianLayerMargins,
        layerDimensions: CartesianLayerDimensions,
        model: CartesianChartModel,
    ) = Unit

    override fun updateHorizontalLayerMargins(
        context: CartesianMeasuringContext,
        layerMargins: HorizontalCartesianLayerMargins,
        layerWidth: Float,
        model: CartesianChartModel,
    ) = Unit
}
