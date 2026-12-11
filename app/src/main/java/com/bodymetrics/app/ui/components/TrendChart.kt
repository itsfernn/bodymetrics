package com.bodymetrics.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs

data class BarDatum(
    val label: String,
    val value: Double,
    val display: String,
)

/**
 * Minimal line/trend chart for a short series (weekly/monthly averages).
 * A line does not imply a zero baseline, so real differences are not
 * exaggerated. Each point is labelled with its value.
 */
@Composable
fun SimpleTrendChart(
    points: List<BarDatum>,
    color: Color,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 150.dp,
    emptyLabel: String = "Not enough data yet",
    latestDisplay: String? = null,
) {
    if (points.isEmpty()) {
        EmptyChart(modifier, emptyLabel)
        return
    }

    val n = points.size
    val textMeasurer = rememberTextMeasurer()
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = labelColor)
    val valueStyle = MaterialTheme.typography.labelSmall.copy(color = color)
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = modifier.fillMaxWidth()) {
    if (latestDisplay != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(color),
            )
            Text(
                text = latestDisplay,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(chartHeight + 34.dp)
            .padding(horizontal = 4.dp),
    ) {
        val hPad = 10.dp.toPx()
        val topPad = 20.dp.toPx()
        val bottomPad = 24.dp.toPx()
        val plotW = (size.width - hPad * 2).coerceAtLeast(1f)
        val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

        val values = points.map { it.value }
        val minV = values.minOrNull() ?: 0.0
        val maxV = values.maxOrNull() ?: 1.0
        val span = (maxV - minV).takeIf { it > 0.0001 } ?: 1.0
        val low = minV - span * 0.25
        val high = maxV + span * 0.25

        fun xAt(i: Int): Float =
            if (n == 1) hPad + plotW / 2f else hPad + plotW * i / (n - 1)

        fun yAt(v: Double): Float =
            topPad + plotH * (1f - ((v - low) / (high - low)).toFloat())

        for (g in 0..2) {
            val gy = topPad + plotH * g / 2f
            drawLine(gridColor, Offset(hPad, gy), Offset(hPad + plotW, gy), 1f)
        }

        if (n > 1) {
            val path = smoothPath(
                points = points.mapIndexed { i, p -> Offset(xAt(i), yAt(p.value)) },
                plotHeight = plotH,
            )
            drawPath(
                path = path,
                color = color,
                style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        points.forEachIndexed { i, p ->
            val px = xAt(i)
            val py = yAt(p.value)
            drawCircle(color = color, radius = 3.dp.toPx(), center = Offset(px, py))

            val valueText = textMeasurer.measure(AnnotatedString(p.display), valueStyle)
            drawText(
                textLayoutResult = valueText,
                topLeft = Offset(
                    x = (px - valueText.size.width / 2f)
                        .coerceIn(0f, (size.width - valueText.size.width).coerceAtLeast(0f)),
                    y = (py - valueText.size.height - 5.dp.toPx()).coerceAtLeast(0f),
                ),
            )

            val xText = textMeasurer.measure(AnnotatedString(p.label), labelStyle)
            drawText(
                textLayoutResult = xText,
                topLeft = Offset(
                    x = (px - xText.size.width / 2f)
                        .coerceIn(0f, (size.width - xText.size.width).coerceAtLeast(0f)),
                    y = topPad + plotH + 6.dp.toPx(),
                ),
            )
        }
    }
    }
}

data class TrendPoint(val xIndex: Int, val value: Double)

data class TrendSeries(
    val label: String,
    val color: Color,
    val points: List<TrendPoint>,
    val latestDisplay: String? = null,
)

/**
 * Multi-series line chart sharing one kg scale (e.g. weight + lean + muscle).
 * Each point is labelled with its value; a compact legend shows the latest value.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MultiTrendChart(
    series: List<TrendSeries>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 170.dp,
    valueFormatter: (Double) -> String = { String.format(java.util.Locale.US, "%.1f", it) },
    emptyLabel: String = "Not enough data yet",
) {
    val nonEmpty = series.filter { it.points.isNotEmpty() }
    if (nonEmpty.isEmpty() || labels.size < 2) {
        EmptyChart(modifier, emptyLabel)
        return
    }

    val n = labels.size
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = modifier.fillMaxWidth()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            nonEmpty.forEach { s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(s.color),
                    )
                    Text(
                        text = buildString {
                            append(s.label)
                            s.latestDisplay?.let { append(" ").append(it) }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight + 26.dp)
                .padding(top = 8.dp, start = 4.dp, end = 4.dp),
        ) {
            val hPad = 10.dp.toPx()
            val topPad = 18.dp.toPx()
            val bottomPad = 22.dp.toPx()
            val plotW = (size.width - hPad * 2).coerceAtLeast(1f)
            val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

            val allValues = nonEmpty.flatMap { s -> s.points.map { it.value } }
            val minV = allValues.minOrNull() ?: 0.0
            val maxV = allValues.maxOrNull() ?: 1.0
            val span = (maxV - minV).takeIf { it > 0.0001 } ?: 1.0
            val low = minV - span * 0.2
            val high = maxV + span * 0.2

            fun xAt(i: Int): Float = hPad + plotW * i / (n - 1).toFloat()
            fun yAt(v: Double): Float =
                topPad + plotH * (1f - ((v - low) / (high - low)).toFloat())

            for (g in 0..2) {
                val gy = topPad + plotH * g / 2f
                drawLine(gridColor, Offset(hPad, gy), Offset(hPad + plotW, gy), 1f)
            }

            nonEmpty.forEach { s ->
                val ordered = s.points.sortedBy { it.xIndex }
                if (ordered.size > 1) {
                    val path = smoothPath(
                        points = ordered.map { p -> Offset(xAt(p.xIndex), yAt(p.value)) },
                        plotHeight = plotH,
                    )
                    drawPath(
                        path = path,
                        color = s.color,
                        style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
                val valueStyle = labelStyle.copy(color = s.color)
                ordered.forEach { p ->
                    val px = xAt(p.xIndex)
                    val py = yAt(p.value)
                    drawCircle(s.color, 3.dp.toPx(), Offset(px, py))
                    val text = textMeasurer.measure(
                        AnnotatedString(valueFormatter(p.value)),
                        valueStyle,
                    )
                    drawText(
                        textLayoutResult = text,
                        topLeft = Offset(
                            x = (px - text.size.width / 2f)
                                .coerceIn(0f, (size.width - text.size.width).coerceAtLeast(0f)),
                            y = (py - text.size.height - 4.dp.toPx()).coerceAtLeast(0f),
                        ),
                    )
                }
            }

            val step = if (n <= 6) 1 else kotlin.math.ceil(n / 5.0).toInt()
            labels.forEachIndexed { i, label ->
                if (i % step == 0 || i == n - 1) {
                    val xText = textMeasurer.measure(AnnotatedString(label), labelStyle)
                    drawText(
                        textLayoutResult = xText,
                        topLeft = Offset(
                            x = (xAt(i) - xText.size.width / 2f)
                                .coerceIn(0f, (size.width - xText.size.width).coerceAtLeast(0f)),
                            y = topPad + plotH + 5.dp.toPx(),
                        ),
                    )
                }
            }
        }
    }
}

private fun smoothPath(
    points: List<Offset>,
    plotHeight: Float,
    curvature: Float = 0.5f,
): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    val height = plotHeight.coerceAtLeast(1f)
    for (i in 0 until points.lastIndex) {
        val p1 = points[i]
        val p2 = points[i + 1]
        val xDelta = (4f * abs(p2.y - p1.y) / height)
            .coerceAtMost(1f) * curvature * (p2.x - p1.x)
        path.cubicTo(p1.x + xDelta, p1.y, p2.x - xDelta, p2.y, p2.x, p2.y)
    }
    return path
}

@Composable
private fun EmptyChart(modifier: Modifier, emptyLabel: String) {
    Box(
        modifier = modifier.fillMaxWidth().height(120.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = emptyLabel,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
