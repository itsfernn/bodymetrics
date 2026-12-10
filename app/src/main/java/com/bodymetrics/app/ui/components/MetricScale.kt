package com.bodymetrics.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bodymetrics.app.domain.calc.MetricRange
import com.bodymetrics.app.domain.calc.RangeTone
import com.bodymetrics.app.ui.theme.RangeCool
import com.bodymetrics.app.ui.theme.RangeGood
import com.bodymetrics.app.ui.theme.RangeHot
import com.bodymetrics.app.ui.theme.RangeWarm

/** Maps a range tone to a display colour. */
fun toneColor(tone: RangeTone): Color = when (tone) {
    RangeTone.COOL -> RangeCool
    RangeTone.GOOD -> RangeGood
    RangeTone.WARM -> RangeWarm
    RangeTone.HOT -> RangeHot
    RangeTone.NEUTRAL -> Color(0xFF3F9E9A)
}

private fun formatScale(value: Double): String =
    if (value == value.toLong().toDouble()) {
        value.toLong().toString()
    } else {
        String.format(java.util.Locale.US, "%.1f", value)
    }

/**
 * A labelled metric with a coloured reference-band scale and a marker at the
 * current value, inspired by the Weighline web app. Shows the band label and
 * a short description of what the value means.
 */
@Composable
fun MetricScaleRow(
    label: String,
    valueText: String,
    range: MetricRange?,
    modifier: Modifier = Modifier,
    unavailableHint: String? = null,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }

        if (range != null) {
            val tone = toneColor(range.band.tone)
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
            BandScale(range = range)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatScale(range.scaleMin),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = formatScale(range.scaleMax),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = range.band.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (unavailableHint != null) {
            Text(
                text = unavailableHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BandScale(range: MetricRange) {
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth().height(16.dp),
    ) {
        val total = (range.scaleMax - range.scaleMin).toFloat().coerceAtLeast(0.0001f)
        Row(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(99.dp)),
        ) {
            range.bands.forEach { band ->
                val weight = ((band.max - band.min) / total).toFloat().coerceAtLeast(0.0001f)
                Box(
                    modifier = Modifier
                        .weight(weight)
                        .fillMaxHeight()
                        .background(toneColor(band.tone)),
                )
            }
        }
        val markerX = maxWidth * range.fraction
        Box(
            modifier = Modifier
                .offset(x = markerX - 1.dp)
                .width(2.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.onSurface),
        )
    }
}
