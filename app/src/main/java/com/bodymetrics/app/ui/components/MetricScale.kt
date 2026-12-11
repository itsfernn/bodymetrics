package com.bodymetrics.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bodymetrics.app.domain.calc.MetricRange
import com.bodymetrics.app.domain.calc.RangeTone
import com.bodymetrics.app.ui.theme.withAdaptiveHue

/** Maps a range tone to a semantic hue derived from the active theme. */
@Composable
fun toneColor(tone: RangeTone): Color {
    val base = MaterialTheme.colorScheme.primary
    return when (tone) {
        RangeTone.COOL -> base.withAdaptiveHue(210f)
        RangeTone.GOOD -> base.withAdaptiveHue(145f)
        RangeTone.NEUTRAL -> base.withAdaptiveHue(280f)
        RangeTone.WARM -> base.withAdaptiveHue(30f)
        RangeTone.HOT -> MaterialTheme.colorScheme.error
    }
}

/**
 * Shared horizontal pill track used by the weight goal and the reference-range
 * metrics. It renders a subtle background track, an optional progress fill or
 * band highlight, and an optional vertical marker.
 */
@Composable
fun StatTrack(
    tone: Color,
    modifier: Modifier = Modifier,
    fraction: Float? = null,
    highlight: ClosedFloatingPointRange<Float>? = null,
    marker: Float? = null,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val markerColor = MaterialTheme.colorScheme.onSurface
    Canvas(modifier = modifier.fillMaxWidth().height(16.dp)) {
        val trackHeight = 8.dp.toPx()
        val top = (size.height - trackHeight) / 2f
        val radius = CornerRadius(trackHeight / 2f)
        drawRoundRect(
            color = trackColor,
            topLeft = Offset(0f, top),
            size = Size(size.width, trackHeight),
            cornerRadius = radius,
        )
        if (fraction != null) {
            drawRoundRect(
                color = tone,
                topLeft = Offset(0f, top),
                size = Size(size.width * fraction.coerceIn(0f, 1f), trackHeight),
                cornerRadius = radius,
            )
        }
        if (highlight != null) {
            val start = size.width * highlight.start.coerceIn(0f, 1f)
            val end = size.width * highlight.endInclusive.coerceIn(0f, 1f)
            drawRoundRect(
                color = tone.copy(alpha = 0.45f),
                topLeft = Offset(start, top),
                size = Size((end - start).coerceAtLeast(0f), trackHeight),
                cornerRadius = radius,
            )
        }
        if (marker != null) {
            val markerWidth = 3.dp.toPx()
            val x = size.width * marker.coerceIn(0f, 1f)
            drawRoundRect(
                color = markerColor,
                topLeft = Offset(x - markerWidth / 2f, 0f),
                size = Size(markerWidth, size.height),
                cornerRadius = CornerRadius(markerWidth / 2f),
            )
        }
    }
}

private fun formatScale(value: Double): String =
    if (value == value.toLong().toDouble()) {
        value.toLong().toString()
    } else {
        String.format(java.util.Locale.US, "%.1f", value)
    }

/**
 * A labelled metric with a tonal range track and a marker at the current
 * value. Shows the band label and a short explanation of the metric.
 */
@Composable
fun MetricScaleRow(
    label: String,
    valueText: String,
    range: MetricRange?,
    modifier: Modifier = Modifier,
    unavailableHint: String? = null,
    hint: String? = null,
) {
    var showHint by remember { mutableStateOf(false) }
    val tone = if (range != null) toneColor(range.band.tone) else null
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (hint != null) {
                    IconButton(onClick = { showHint = true }, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = "About $label",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                if (range != null && tone != null) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = tone.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = range.band.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = tone,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }

        if (range != null) {
            val rangeTone = tone ?: MaterialTheme.colorScheme.primary
            val total = (range.scaleMax - range.scaleMin).coerceAtLeast(0.0001)
            val highlightStart = ((range.band.min - range.scaleMin) / total).toFloat()
            val highlightEnd = ((range.band.max - range.scaleMin) / total).toFloat()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = formatScale(range.scaleMin),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.width(28.dp),
                )
                StatTrack(
                    tone = rangeTone,
                    modifier = Modifier.weight(1f),
                    highlight = highlightStart..highlightEnd,
                    marker = range.fraction,
                )
                Text(
                    text = formatScale(range.scaleMax),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(28.dp),
                )
            }
        } else if (unavailableHint != null) {
            Text(
                text = unavailableHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showHint && hint != null) {
        AlertDialog(
            onDismissRequest = { showHint = false },
            title = { Text(label) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(hint)
                    if (range != null) {
                        Text("Ranges", style = MaterialTheme.typography.titleSmall)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (band in range.bands) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(toneColor(band.tone)),
                                    )
                                    Text(
                                        text = "${formatScale(band.min)}–${formatScale(band.max)}  ${band.label}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(start = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHint = false }) { Text("OK") }
            },
        )
    }
}
